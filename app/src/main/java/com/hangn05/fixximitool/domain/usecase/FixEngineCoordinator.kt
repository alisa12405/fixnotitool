package com.hangn05.fixximitool.domain.usecase

import android.content.Context
import android.os.PowerManager
import com.hangn05.fixximitool.data.adb.AdbKeyStore
import com.hangn05.fixximitool.data.adb.DebugFlagBackend
import com.hangn05.fixximitool.data.adb.LocalAdbShellEngine
import com.hangn05.fixximitool.data.adb.StealthBurstExecutor
import com.hangn05.fixximitool.data.hyperos.DeviceEnvironmentDetector
import com.hangn05.fixximitool.data.local.AuditLogDatabase
import com.hangn05.fixximitool.data.local.GuardPreferencesStore
import com.hangn05.fixximitool.domain.model.BridgeHealthState
import com.hangn05.fixximitool.domain.model.EmbeddedAdbStatus
import com.hangn05.fixximitool.domain.model.FixPipelineState
import com.hangn05.fixximitool.domain.model.FixPipelineStepStatus
import com.hangn05.fixximitool.domain.model.FixStepItem
import com.hangn05.fixximitool.domain.model.LiveSystemAudit
import com.hangn05.fixximitool.domain.model.SystemSnapshot
import com.hangn05.fixximitool.domain.util.MilletListParser
import com.hangn05.fixximitool.worker.GuardForegroundService
import com.hangn05.fixximitool.worker.WatchdogWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class FixEngineCoordinator(
    private val context: Context,
    private val keyStore: AdbKeyStore,
    private val shellEngine: LocalAdbShellEngine,
    private val debugBackend: DebugFlagBackend,
    private val stealthExecutor: StealthBurstExecutor,
    private val prefsStore: GuardPreferencesStore,
    private val auditDb: AuditLogDatabase
) {
    private val operationMutex = Mutex()

    private val _adbStatus = MutableStateFlow(EmbeddedAdbStatus.UNPAIRED)
    val adbStatus: StateFlow<EmbeddedAdbStatus> = _adbStatus.asStateFlow()

    private val _liveAudit = MutableStateFlow<LiveSystemAudit?>(null)
    val liveAudit: StateFlow<LiveSystemAudit?> = _liveAudit.asStateFlow()

    private val _bridgeHealth = MutableStateFlow(
        BridgeHealthState(
            isSelfMilletProtected = false,
            isSelfDozeWhitelisted = false,
            isBatteryOptimizationIgnored = false,
            isAutostartConfirmed = false,
            isRecentsLockConfirmed = false,
            isForegroundServiceRunning = false,
            pendingWifiRecovery = false
        )
    )
    val bridgeHealth: StateFlow<BridgeHealthState> = _bridgeHealth.asStateFlow()

    private val _pipelineState = MutableStateFlow(FixPipelineState())
    val pipelineState: StateFlow<FixPipelineState> = _pipelineState.asStateFlow()

    fun resetPipelineState() {
        _pipelineState.value = FixPipelineState()
    }

    suspend fun refreshStatuses() {
        val stealth = stealthExecutor.readStealthStatus()
        val connected = shellEngine.isConnected()
        _adbStatus.value = when {
            !keyStore.hasStoredKeys() -> EmbeddedAdbStatus.UNPAIRED
            connected -> EmbeddedAdbStatus.CONNECTED_READY
            stealth.isBankingSafe && stealth.hasWriteSecureSettings -> EmbeddedAdbStatus.STEALTH_IDLE
            else -> EmbeddedAdbStatus.STEALTH_IDLE
        }
        auditLiveState()
        refreshBridgeHealth()
    }

    suspend fun pairAndConnect(
        host: String,
        pairingPort: Int,
        pairingCode: String
    ): Boolean {
        val pairedOk = operationMutex.withLock {
            _adbStatus.value = EmbeddedAdbStatus.PAIRING
            val paired = runCatching {
                shellEngine.pair(host, pairingPort, pairingCode)
            }.onFailure { err ->
                auditDb.insert(
                    triggerSource = "PAIRING",
                    targetPackage = context.packageName,
                    ruleId = "ADB_PAIR",
                    status = "FAILED",
                    message = "Ghép đôi lỗi: ${err.message}"
                )
            }.getOrDefault(false)

            if (!paired) {
                _adbStatus.value = if (keyStore.hasStoredKeys()) {
                    EmbeddedAdbStatus.STEALTH_IDLE
                } else {
                    EmbeddedAdbStatus.UNPAIRED
                }
                return@withLock false
            }

            auditDb.insert(
                triggerSource = "PAIRING",
                targetPackage = context.packageName,
                ruleId = "ADB_PAIR",
                status = "SUCCESS",
                message = "Ghép đôi thành công với $host:$pairingPort"
            )

            val connected = shellEngine.connectTlsAuto()
            _adbStatus.value = if (connected) {
                EmbeddedAdbStatus.CONNECTED_READY
            } else {
                EmbeddedAdbStatus.STEALTH_IDLE
            }
            true
        }
        auditLiveState(allowAdbQueries = false)
        refreshBridgeHealth(allowAdbQueries = false)
        return pairedOk
    }

    suspend fun connectExisting(): Boolean = operationMutex.withLock {
        if (!keyStore.hasStoredKeys()) {
            _adbStatus.value = EmbeddedAdbStatus.UNPAIRED
            return@withLock false
        }
        val ok = shellEngine.connectTlsAuto()
        _adbStatus.value = if (ok) {
            EmbeddedAdbStatus.CONNECTED_READY
        } else {
            EmbeddedAdbStatus.STEALTH_IDLE
        }
        auditLiveState()
        refreshBridgeHealth()
        ok
    }

    suspend fun bootstrapAndApplyAll(triggerSource: String = "MANUAL"): Result<String> {
        val initialSteps = listOf(
            FixStepItem("step_bootstrap", "1. Cấp quyền hệ thống & Chụp Snapshot"),
            FixStepItem("step_bridge", "2. Thiết lập App Cầu Nối (Bridge 24/7)"),
            FixStepItem("step_google", "3. Fix dịch vụ Google (GMS & GSF)"),
            FixStepItem("step_apps", "4. Fix thông báo các ứng dụng đã chọn"),
            FixStepItem("step_verify", "5. Kiểm chứng & Hoàn tất")
        )
        _pipelineState.value = FixPipelineState(
            isRunning = true,
            progress = 0.05f,
            currentMessage = "Đang chuẩn bị kết nối Local ADB...",
            steps = initialSteps
        )

        return operationMutex.withLock {
            withContext(Dispatchers.IO) {
                try {
                    val targets = buildTargetPackages()
                    val alreadyConnected = shellEngine.isConnected() || shellEngine.connectTlsAuto(4_000L)

                    if (alreadyConnected) {
                        _adbStatus.value = EmbeddedAdbStatus.CONNECTED_READY
                        val summary = applyAllRulesOverActiveAdb(triggerSource, targets, trackPipeline = true)
                        auditLiveState()
                        refreshBridgeHealth()
                        return@withContext summary
                    }

                    // If in Stealth mode (Wireless Debugging OFF), perform ephemeral burst if eligible
                    val config = prefsStore.getGuardConfig()
                    val sensitive = prefsStore.getSensitivePackages()
                    _adbStatus.value = EmbeddedAdbStatus.STEALTH_BURSTING
                    val burstResult = stealthExecutor.executeWithStealthBurst(
                        bankingGuardEnabled = config.bankingForegroundGuardEnabled,
                        sensitivePackages = sensitive
                    ) {
                        applyAllRulesOverActiveAdb(triggerSource, targets, trackPipeline = true).getOrThrow()
                    }
                    if (burstResult.isFailure) {
                        val errMsg = burstResult.exceptionOrNull()?.message ?: "Không kết nối được Local ADB."
                        _pipelineState.value = _pipelineState.value.copy(
                            isRunning = false,
                            currentMessage = errMsg,
                            errorMessage = errMsg
                        )
                    }
                    _adbStatus.value = if (stealthExecutor.readStealthStatus().isBankingSafe) {
                        EmbeddedAdbStatus.STEALTH_IDLE
                    } else {
                        EmbeddedAdbStatus.CONNECTED_READY
                    }
                    auditLiveState()
                    refreshBridgeHealth()
                    burstResult
                } catch (t: Throwable) {
                    val errMsg = t.message ?: "Lỗi thực thi không xác định."
                    _pipelineState.value = _pipelineState.value.copy(
                        isRunning = false,
                        currentMessage = errMsg,
                        errorMessage = errMsg
                    )
                    Result.failure(t)
                } finally {
                    if (_pipelineState.value.isRunning) {
                        _pipelineState.value = _pipelineState.value.copy(isRunning = false)
                    }
                }
            }
        }
    }

    suspend fun recoverDrift(triggerSource: String): Boolean = operationMutex.withLock {
        withContext(Dispatchers.IO) {
            val targets = buildTargetPackages()
            val currentMillet = debugBackend.readDirectMilletValue()
            val milletComplete = MilletListParser.containsAll(currentMillet, targets)
            val isBoot = triggerSource == "BOOT_COMPLETED" || triggerSource == "WIFI_RECOVERY"

            if (milletComplete && !isBoot) {
                refreshBridgeHealth()
                return@withContext true
            }

            // Tier 1: Fast Path via ContentResolver (0ms, no Developer Options touched)
            if (!milletComplete && stealthExecutor.tryFastPathMilletWrite(targets)) {
                auditDb.insert(
                    triggerSource = triggerSource,
                    targetPackage = DeviceEnvironmentDetector.PKG_GMS,
                    ruleId = "RULE_MILLET_FAST_PATH",
                    status = "DRIFT_REPAIRED",
                    message = "Đã khôi phục MILLET_NO_RESTRICT_APP tức thì qua Fast Path (0ms, không bật Debug)."
                )
                if (!isBoot) {
                    prefsStore.setPendingWifiRecovery(false)
                    auditLiveState()
                    refreshBridgeHealth()
                    return@withContext true
                }
            }

            // Tier 2: Active ADB or Ephemeral Stealth Burst
            if (shellEngine.isConnected()) {
                val res = applyAllRulesOverActiveAdb(triggerSource, targets)
                prefsStore.setPendingWifiRecovery(false)
                auditLiveState()
                refreshBridgeHealth()
                return@withContext res.isSuccess
            }

            val config = prefsStore.getGuardConfig()
            if (!config.autoStealthBurstOnReboot && isBoot) {
                auditDb.insert(
                    triggerSource = triggerSource,
                    targetPackage = context.packageName,
                    ruleId = "BOOT_RECOVERY",
                    status = "SKIPPED",
                    message = "Tự phục hồi qua Stealth Burst sau reboot đang tắt trong Cài đặt."
                )
                return@withContext false
            }

            val sensitive = prefsStore.getSensitivePackages()
            val (canBurst, reason) = stealthExecutor.canRunStealthBurst(
                bankingGuardEnabled = config.bankingForegroundGuardEnabled,
                sensitivePackages = sensitive
            )
            if (!canBurst) {
                prefsStore.setPendingWifiRecovery(true)
                auditDb.insert(
                    triggerSource = triggerSource,
                    targetPackage = context.packageName,
                    ruleId = "STEALTH_BURST",
                    status = "PENDING",
                    message = reason ?: "Đang chờ điều kiện an toàn / Wi-Fi để phục hồi."
                )
                refreshBridgeHealth()
                return@withContext false
            }

            _adbStatus.value = EmbeddedAdbStatus.STEALTH_BURSTING
            val burst = stealthExecutor.executeWithStealthBurst(
                bankingGuardEnabled = config.bankingForegroundGuardEnabled,
                sensitivePackages = sensitive
            ) {
                applyAllRulesOverActiveAdb(triggerSource, targets).getOrThrow()
            }
            _adbStatus.value = EmbeddedAdbStatus.STEALTH_IDLE

            if (burst.isSuccess) {
                prefsStore.setPendingWifiRecovery(false)
            } else {
                prefsStore.setPendingWifiRecovery(true)
                auditDb.insert(
                    triggerSource = triggerSource,
                    targetPackage = context.packageName,
                    ruleId = "STEALTH_BURST",
                    status = "FAILED",
                    message = "Stealth Burst lỗi: ${burst.exceptionOrNull()?.message}"
                )
            }
            auditLiveState()
            refreshBridgeHealth()
            burst.isSuccess
        }
    }

    suspend fun enterStealthMode(): Result<String> = operationMutex.withLock {
        withContext(Dispatchers.IO) {
            shellEngine.disconnect()
            val res = stealthExecutor.enterStealthMode()
            if (res.isSuccess) {
                _adbStatus.value = EmbeddedAdbStatus.STEALTH_IDLE
                auditDb.insert(
                    triggerSource = "STEALTH_MODE",
                    targetPackage = "Settings.Global",
                    ruleId = "RULE_STEALTH_HIDE_DEBUG",
                    status = "SUCCESS",
                    message = "Đã tắt hoàn toàn adb_wifi_enabled=0, adb_enabled=0, development_settings_enabled=0 (An toàn Ngân hàng / VNeID)."
                )
                auditLiveState()
                Result.success("Đã tắt sạch Gỡ lỗi USB & Tùy chọn nhà phát triển.")
            } else {
                val msg = res.exceptionOrNull()?.message ?: "Lỗi tắt chế độ nhà phát triển"
                auditDb.insert(
                    triggerSource = "STEALTH_MODE",
                    targetPackage = "Settings.Global",
                    ruleId = "RULE_STEALTH_HIDE_DEBUG",
                    status = "FAILED",
                    message = msg
                )
                auditLiveState()
                Result.failure(IllegalStateException(msg))
            }
        }
    }

    suspend fun rollbackFromSnapshot(): Result<String> = operationMutex.withLock {
        withContext(Dispatchers.IO) {
            val snapshot = prefsStore.getSnapshot()
                ?: return@withContext Result.failure(IllegalStateException("Chưa có Snapshot để khôi phục."))

            val config = prefsStore.getGuardConfig()
            val sensitive = prefsStore.getSensitivePackages()

            val rollbackBlock: suspend () -> String = {
                val rawOriginal = snapshot.rawMilletValue ?: ""
                val milletRes = shellEngine.putMilletWhitelist(rawOriginal)
                val currentDoze = LocalAdbShellEngine.parseDeviceIdleWhitelist(
                    shellEngine.getDeviceIdleWhitelist().output
                )
                val addedByUs = buildTargetPackages().filterNot {
                    snapshot.dozeWhitelistedPackages.contains(it)
                }
                addedByUs.forEach { pkg ->
                    if (currentDoze.contains(pkg)) {
                        shellEngine.removeDeviceIdleWhitelist(pkg)
                    }
                }
                if (!milletRes.exitSuccess) {
                    throw IllegalStateException(milletRes.error ?: "Lỗi khôi phục MILLET_NO_RESTRICT_APP")
                }
                prefsStore.clearSnapshot()
                auditDb.insert(
                    triggerSource = "ROLLBACK",
                    targetPackage = "System",
                    ruleId = "ROLLBACK_SNAPSHOT",
                    status = "SUCCESS",
                    message = "Đã khôi phục MILLET_NO_RESTRICT_APP và Doze whitelist về nguyên trạng ban đầu."
                )
                "Đã khôi phục cấu hình gốc từ Snapshot."
            }

            val result = if (shellEngine.isConnected() || shellEngine.connectTlsAuto(3_000L)) {
                runCatching { rollbackBlock() }
            } else {
                _adbStatus.value = EmbeddedAdbStatus.STEALTH_BURSTING
                stealthExecutor.executeWithStealthBurst(
                    bankingGuardEnabled = config.bankingForegroundGuardEnabled,
                    sensitivePackages = sensitive,
                    action = rollbackBlock
                ).also {
                    _adbStatus.value = EmbeddedAdbStatus.STEALTH_IDLE
                }
            }

            auditLiveState()
            refreshBridgeHealth()
            result
        }
    }

    suspend fun auditLiveState(allowAdbQueries: Boolean = true): LiveSystemAudit = withContext(Dispatchers.IO) {
        val stealth = stealthExecutor.readStealthStatus()
        var rawMillet = debugBackend.readDirectMilletValue()
        var gmsPid: String? = null
        var dozeSet: Set<String>? = null
        var gmsBucket: String? = null

        if (allowAdbQueries && shellEngine.isConnected() && !shellEngine.isBusy()) {
            val milletRes = shellEngine.getMilletWhitelist()
            if (milletRes.exitSuccess) rawMillet = milletRes.output
            gmsPid = shellEngine.getPid(DeviceEnvironmentDetector.PKG_GMS).output.takeIf { it.isNotBlank() }
            val dozeRes = shellEngine.getDeviceIdleWhitelist()
            if (dozeRes.exitSuccess) {
                dozeSet = LocalAdbShellEngine.parseDeviceIdleWhitelist(dozeRes.output)
            }
            val bucketRes = shellEngine.getStandbyBucket(DeviceEnvironmentDetector.PKG_GMS)
            if (bucketRes.exitSuccess) gmsBucket = bucketRes.output.trim()
        }

        val parsedMillet = MilletListParser.parse(rawMillet)
        val audit = LiveSystemAudit(
            timestampMillis = System.currentTimeMillis(),
            rawMilletValue = rawMillet,
            isGmsInMillet = parsedMillet.contains(DeviceEnvironmentDetector.PKG_GMS),
            isBridgeInMillet = parsedMillet.contains(context.packageName),
            gmsPid = gmsPid,
            dozeWhitelistCount = dozeSet?.size,
            isGmsInDozeWhitelist = dozeSet?.contains(DeviceEnvironmentDetector.PKG_GMS),
            gmsStandbyBucket = gmsBucket,
            stealthStatus = stealth
        )
        _liveAudit.value = audit
        audit
    }

    suspend fun refreshBridgeHealth(allowAdbQueries: Boolean = true) {
        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        val ignoringBattery = pm.isIgnoringBatteryOptimizations(context.packageName)
        val rawMillet = debugBackend.readDirectMilletValue()
        val selfMillet = MilletListParser.parse(rawMillet).contains(context.packageName)
        val checklist = prefsStore.checklistFlow.first()
        var autostartConfirmed = prefsStore.manualAutostartPackagesFlow.first().contains(context.packageName) ||
            checklist.bridgeAutostartDone

        if (allowAdbQueries && !autostartConfirmed && shellEngine.isConnected() && !shellEngine.isBusy()) {
            if (shellEngine.isAutostart10008Allowed(context.packageName)) {
                prefsStore.markManualAutostartConfirmed(context.packageName, true)
                autostartConfirmed = true
            }
        }
        val pendingWifi = prefsStore.isPendingWifiRecovery()

        _bridgeHealth.value = BridgeHealthState(
            isSelfMilletProtected = selfMillet,
            isSelfDozeWhitelisted = ignoringBattery,
            isBatteryOptimizationIgnored = ignoringBattery,
            isAutostartConfirmed = autostartConfirmed,
            isRecentsLockConfirmed = true,
            isForegroundServiceRunning = GuardForegroundService.isRunning.value,
            pendingWifiRecovery = pendingWifi
        )
    }

    private fun updatePipelineStep(
        stepId: String,
        status: FixPipelineStepStatus,
        detail: String,
        progress: Float,
        currentMessage: String
    ) {
        val updatedSteps = _pipelineState.value.steps.map { step ->
            if (step.id == stepId) step.copy(status = status, detail = detail) else step
        }
        _pipelineState.value = _pipelineState.value.copy(
            progress = progress.coerceIn(0f, 1f),
            currentMessage = currentMessage,
            steps = updatedSteps
        )
    }

    private suspend fun applyAllRulesOverActiveAdb(
        triggerSource: String,
        targets: List<String>,
        trackPipeline: Boolean = false
    ): Result<String> {
        if (trackPipeline) {
            updatePipelineStep(
                stepId = "step_bootstrap",
                status = FixPipelineStepStatus.RUNNING,
                detail = "Đang cấp WRITE_SECURE_SETTINGS & chụp Snapshot...",
                progress = 0.10f,
                currentMessage = "Đang cấp quyền hệ thống & chụp Snapshot..."
            )
        }

        // 1. Self-bootstrap permanent permissions
        val permRes = shellEngine.grantSelfPermissions(context.packageName)
        auditDb.insert(
            triggerSource = triggerSource,
            targetPackage = context.packageName,
            ruleId = "RULE_SELF_BOOTSTRAP",
            status = if (permRes.exitSuccess) "SUCCESS" else "FAILED",
            message = if (permRes.exitSuccess) {
                "Đã tự cấp WRITE_SECURE_SETTINGS & DUMP cho App Cầu Nối."
            } else {
                permRes.error ?: "Không cấp được WRITE_SECURE_SETTINGS."
            }
        )
        if (permRes.isSecurityException) {
            _adbStatus.value = EmbeddedAdbStatus.ERROR_SECURITY_SETTINGS
            val secMsg = "Thiếu quyền 'USB debugging (Security settings)' trong Tùy chọn nhà phát triển."
            if (trackPipeline) {
                updatePipelineStep(
                    stepId = "step_bootstrap",
                    status = FixPipelineStepStatus.FAILED,
                    detail = secMsg,
                    progress = 0.15f,
                    currentMessage = secMsg
                )
                _pipelineState.value = _pipelineState.value.copy(isRunning = false, errorMessage = secMsg)
            }
            return Result.failure(SecurityException(secMsg))
        }

        // 2. Capture snapshot once before first mutation
        val rawBefore = shellEngine.getMilletWhitelist().output.takeIf { it.isNotBlank() }
        val dozeBefore = LocalAdbShellEngine.parseDeviceIdleWhitelist(
            shellEngine.getDeviceIdleWhitelist().output
        )
        prefsStore.saveSnapshotIfAbsent(
            SystemSnapshot(
                capturedAtMillis = System.currentTimeMillis(),
                rawMilletValue = rawBefore,
                dozeWhitelistedPackages = dozeBefore
            )
        )

        if (trackPipeline) {
            updatePipelineStep(
                stepId = "step_bootstrap",
                status = if (permRes.exitSuccess) FixPipelineStepStatus.SUCCESS else FixPipelineStepStatus.WARNING,
                detail = "WRITE_SECURE_SETTINGS & Snapshot đã sẵn sàng",
                progress = 0.20f,
                currentMessage = "Đang thiết lập App Cầu Nối (Bridge 24/7)..."
            )
            updatePipelineStep(
                stepId = "step_bridge",
                status = FixPipelineStepStatus.RUNNING,
                detail = "Đưa FixXimi Tool vào MILLET, Doze & khởi chạy Bridge 24/7...",
                progress = 0.25f,
                currentMessage = "Đang bảo vệ App Cầu Nối (Bridge 24/7)..."
            )
        }

        // 3. Safe Merge MILLET_NO_RESTRICT_APP + Read-after-Write Verify
        val mergedMillet = MilletListParser.merge(rawBefore, targets)
        val putMillet = shellEngine.putMilletWhitelist(mergedMillet)
        if (putMillet.isSecurityException) {
            _adbStatus.value = EmbeddedAdbStatus.ERROR_SECURITY_SETTINGS
            val secMsg = "Bị từ chối ghi MILLET_NO_RESTRICT_APP. Hãy bật 'USB debugging (Security settings)'."
            if (trackPipeline) {
                updatePipelineStep(
                    stepId = "step_bridge",
                    status = FixPipelineStepStatus.FAILED,
                    detail = secMsg,
                    progress = 0.30f,
                    currentMessage = secMsg
                )
                _pipelineState.value = _pipelineState.value.copy(isRunning = false, errorMessage = secMsg)
            }
            return Result.failure(SecurityException(secMsg))
        }
        val readBack = shellEngine.getMilletWhitelist().output
        val milletVerified = MilletListParser.containsAll(readBack, targets)
        auditDb.insert(
            triggerSource = triggerSource,
            targetPackage = "MILLET_NO_RESTRICT_APP",
            ruleId = "RULE_MILLET_WHITELIST",
            status = if (milletVerified) "SUCCESS" else "FAILED",
            message = if (milletVerified) {
                "Đã thêm ${targets.size} gói vào MILLET_NO_RESTRICT_APP & verify thành công."
            } else {
                "Ghi MILLET nhưng Read-after-Write chưa thấy đủ gói (${putMillet.error ?: readBack})."
            }
        )

        // Helper for applying rules to one package
        suspend fun applyPackageRules(pkg: String): Boolean {
            val dozeRes = shellEngine.addDeviceIdleWhitelist(pkg)
            val bucketRes = shellEngine.setStandbyBucketActive(pkg)
            val opsRes = shellEngine.allowBackgroundAppOps(pkg)
            val autostartRes = shellEngine.probeAndAllowMiuiAutostart10008(pkg)
            if (autostartRes.exitSuccess) {
                prefsStore.markManualAutostartConfirmed(pkg, true)
            }
            val allCoreOk = dozeRes.exitSuccess && bucketRes.exitSuccess && opsRes.exitSuccess
            auditDb.insert(
                triggerSource = triggerSource,
                targetPackage = pkg,
                ruleId = "RULE_DOZE_BUCKET_APPOPS",
                status = if (allCoreOk) "SUCCESS" else "PARTIAL",
                message = buildString {
                    append("Doze=${if (dozeRes.exitSuccess) "OK" else "ERR"}, ")
                    append("Bucket=${if (bucketRes.exitSuccess) "active" else "ERR"}, ")
                    append("AppOps=${if (opsRes.exitSuccess) "OK" else "ERR"}, ")
                    append("Autostart10008=${if (autostartRes.exitSuccess) "OK" else "ManualUI"}")
                }
            )
            return allCoreOk
        }

        // Stage 2: Bridge Self-Protection + start GuardForegroundService & Watchdog
        val bridgeOk = applyPackageRules(context.packageName)
        val config = prefsStore.getGuardConfig()
        if (config.foregroundBridgeEnabled && !GuardForegroundService.isRunning.value) {
            runCatching { GuardForegroundService.start(context) }
        }
        if (config.autoWatchdogEnabled) {
            runCatching { WatchdogWorker.schedule(context, config.checkIntervalMinutes) }
        }
        if (trackPipeline) {
            updatePipelineStep(
                stepId = "step_bridge",
                status = if (bridgeOk) FixPipelineStepStatus.SUCCESS else FixPipelineStepStatus.WARNING,
                detail = "Bridge 24/7 đã kích hoạt & miễn trừ nền",
                progress = 0.40f,
                currentMessage = "Đang fix dịch vụ Google (GMS & GSF)..."
            )
            updatePipelineStep(
                stepId = "step_google",
                status = FixPipelineStepStatus.RUNNING,
                detail = "Đang mở khóa GMS / GSF khỏi PowerKeeper & Doze...",
                progress = 0.45f,
                currentMessage = "Đang fix dịch vụ Google (GMS & GSF)..."
            )
        }

        // Stage 3: Google Services (GMS + GSF)
        val googlePackages = targets.filter {
            it == DeviceEnvironmentDetector.PKG_GMS || it == DeviceEnvironmentDetector.PKG_GSF
        }
        var googleOkCount = 0
        googlePackages.forEach { pkg ->
            if (applyPackageRules(pkg)) googleOkCount++
        }
        if (trackPipeline) {
            val googleAllOk = googleOkCount == googlePackages.size && milletVerified
            updatePipelineStep(
                stepId = "step_google",
                status = if (googleAllOk) FixPipelineStepStatus.SUCCESS else FixPipelineStepStatus.WARNING,
                detail = "Đã fix $googleOkCount/${googlePackages.size} dịch vụ Google",
                progress = 0.60f,
                currentMessage = "Đang fix thông báo cho các ứng dụng đã chọn..."
            )
            updatePipelineStep(
                stepId = "step_apps",
                status = FixPipelineStepStatus.RUNNING,
                detail = "Chuẩn bị xử lý các app người dùng...",
                progress = 0.62f,
                currentMessage = "Đang xử lý ứng dụng đã chọn..."
            )
        }

        // Stage 4: Selected User Apps
        val userApps = targets.filter {
            it != context.packageName &&
                it != DeviceEnvironmentDetector.PKG_GMS &&
                it != DeviceEnvironmentDetector.PKG_GSF
        }
        var userOkCount = 0
        val pm = context.packageManager
        userApps.forEachIndexed { index, pkg ->
            val label = runCatching {
                val appInfo = pm.getApplicationInfo(pkg, 0)
                pm.getApplicationLabel(appInfo).toString()
            }.getOrDefault(pkg)

            if (trackPipeline) {
                val fraction = if (userApps.isEmpty()) 0.90f else 0.62f + 0.28f * ((index + 0.5f) / userApps.size)
                updatePipelineStep(
                    stepId = "step_apps",
                    status = FixPipelineStepStatus.RUNNING,
                    detail = "Đang fix ($index/${userApps.size}): $label",
                    progress = fraction,
                    currentMessage = "Đang fix: $label (${index + 1}/${userApps.size})..."
                )
            }
            if (applyPackageRules(pkg)) userOkCount++
        }

        if (trackPipeline) {
            val appsStatus = when {
                userApps.isEmpty() -> FixPipelineStepStatus.SUCCESS
                userOkCount == userApps.size -> FixPipelineStepStatus.SUCCESS
                else -> FixPipelineStepStatus.WARNING
            }
            val appsDetail = if (userApps.isEmpty()) {
                "Không có app bổ sung (chỉ fix Google Core)"
            } else {
                "Đã fix $userOkCount/${userApps.size} ứng dụng"
            }
            updatePipelineStep(
                stepId = "step_apps",
                status = appsStatus,
                detail = appsDetail,
                progress = 0.92f,
                currentMessage = "Đang kiểm chứng kết quả..."
            )
            updatePipelineStep(
                stepId = "step_verify",
                status = FixPipelineStepStatus.RUNNING,
                detail = "Đang đọc kiểm chứng MILLET & trạng thái hệ thống...",
                progress = 0.96f,
                currentMessage = "Đang kiểm chứng hệ thống..."
            )
        }

        val totalOk = (if (bridgeOk) 1 else 0) + googleOkCount + userOkCount
        if (trackPipeline) {
            updatePipelineStep(
                stepId = "step_verify",
                status = if (milletVerified && totalOk == targets.size) {
                    FixPipelineStepStatus.SUCCESS
                } else {
                    FixPipelineStepStatus.WARNING
                },
                detail = "Hoàn tất ($totalOk/${targets.size} gói đạt chuẩn)",
                progress = 1.0f,
                currentMessage = "Hoàn tất Fix thông báo! Có thể tắt Debug để dùng Ngân hàng / VNeID."
            )
            _pipelineState.value = _pipelineState.value.copy(
                isRunning = false,
                completedSuccessfully = milletVerified,
                errorMessage = null
            )
        }

        return if (milletVerified && totalOk == targets.size) {
            Result.success("Đã bảo vệ thành công ${targets.size} gói (Cầu nối + Google + Apps).")
        } else {
            Result.success("Đã áp dụng xong ($totalOk/${targets.size} gói đạt chuẩn đầy đủ). Xem tab Chẩn đoán nếu cần chi tiết.")
        }
    }

    private suspend fun buildTargetPackages(): List<String> {
        val env = DeviceEnvironmentDetector.detect(context)
        val userSelected = prefsStore.getProtectedPackages()
        return buildList {
            add(context.packageName)
            add(DeviceEnvironmentDetector.PKG_GMS)
            if (env.isGsfInstalled) {
                add(DeviceEnvironmentDetector.PKG_GSF)
            }
            addAll(userSelected)
        }.distinct()
    }
}
