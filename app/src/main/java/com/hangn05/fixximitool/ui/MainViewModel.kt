package com.hangn05.fixximitool.ui

import android.app.Application
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.hangn05.fixximitool.FixXimiApp
import com.hangn05.fixximitool.MainActivity
import com.hangn05.fixximitool.R
import com.hangn05.fixximitool.data.adb.PairingNotificationHelper
import com.hangn05.fixximitool.data.hyperos.DeviceEnvironmentDetector
import com.hangn05.fixximitool.domain.model.AppInfoItem
import com.hangn05.fixximitool.domain.model.ArabicFixAppTarget
import com.hangn05.fixximitool.domain.model.AuditLogEntry
import com.hangn05.fixximitool.domain.model.AutoCheckAction
import com.hangn05.fixximitool.domain.model.AutoCheckItem
import com.hangn05.fixximitool.domain.model.BridgeHealthState
import com.hangn05.fixximitool.domain.model.DeviceEnvironment
import com.hangn05.fixximitool.domain.model.DiscoveredAdbService
import com.hangn05.fixximitool.domain.model.EmbeddedAdbStatus
import com.hangn05.fixximitool.domain.model.FixPipelineState
import com.hangn05.fixximitool.domain.model.GuardConfig
import com.hangn05.fixximitool.domain.model.InAppDiagnosticResult
import com.hangn05.fixximitool.domain.model.LiveSystemAudit
import com.hangn05.fixximitool.domain.model.LocalePreset
import com.hangn05.fixximitool.domain.model.MtzThemeMetadata
import com.hangn05.fixximitool.domain.model.SystemSnapshot
import com.hangn05.fixximitool.domain.model.UtilitiesUiState
import com.hangn05.fixximitool.worker.GuardForegroundService
import com.hangn05.fixximitool.worker.WatchdogWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.InetSocketAddress
import java.net.Socket
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class MainUiState(
    val isBusy: Boolean = false,
    val environment: DeviceEnvironment,
    val adbStatus: EmbeddedAdbStatus = EmbeddedAdbStatus.UNPAIRED,
    val isWaitingForPin: Boolean = false,
    val discoveredPairingService: DiscoveredAdbService? = null,
    val liveAudit: LiveSystemAudit? = null,
    val bridgeHealth: BridgeHealthState,
    val pipelineState: FixPipelineState = FixPipelineState(),
    val autoChecks: List<AutoCheckItem> = emptyList(),
    val inAppDiagnostic: InAppDiagnosticResult = InAppDiagnosticResult(),
    val guardConfig: GuardConfig = GuardConfig(),
    val snapshot: SystemSnapshot? = null,
    val selectedUserAppCount: Int = 0,
    val apps: List<AppInfoItem> = emptyList(),
    val logs: List<AuditLogEntry> = emptyList(),
    val utilities: UtilitiesUiState = UtilitiesUiState(),
    val showSecuritySettingsGuideDialog: Boolean = false
) {
    val isConnectedOrReady: Boolean
        get() = adbStatus == EmbeddedAdbStatus.CONNECTED_READY ||
            adbStatus == EmbeddedAdbStatus.STEALTH_IDLE ||
            adbStatus == EmbeddedAdbStatus.STEALTH_BURSTING ||
            liveAudit?.stealthStatus?.isTlsKeyStored == true

    val passedAutoCheckCount: Int
        get() = autoChecks.count { it.isPassed }
}

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as FixXimiApp
    private val container = app.container
    private val coordinator = container.fixEngineCoordinator
    private val utilitiesCoordinator = container.utilitiesCoordinator
    private val prefs = container.prefsStore

    private val _uiState = MutableStateFlow(
        MainUiState(
            environment = DeviceEnvironmentDetector.detect(app),
            bridgeHealth = coordinator.bridgeHealth.value
        )
    )
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<String>()
    val events: SharedFlow<String> = _events.asSharedFlow()

    init {
        observeState()
        observePairingDiscovery()
        refreshAll()
    }

    private fun observeState() {
        viewModelScope.launch {
            combine(
                coordinator.adbStatus,
                coordinator.liveAudit,
                coordinator.bridgeHealth,
                coordinator.pipelineState,
                prefs.guardConfigFlow
            ) { adbStatus, audit, bridge, pipeline, config ->
                listOf(adbStatus, audit, bridge, pipeline, config)
            }.collectLatest { values ->
                val adbStatus = values[0] as EmbeddedAdbStatus
                val audit = values[1] as LiveSystemAudit?
                val bridge = values[2] as BridgeHealthState
                val pipeline = values[3] as FixPipelineState
                val config = values[4] as GuardConfig

                val currentEnv = _uiState.value.environment
                val checks = buildAutoChecks(currentEnv, audit, bridge)
                val waitingPin = if (adbStatus == EmbeddedAdbStatus.CONNECTED_READY) {
                    false
                } else {
                    _uiState.value.isWaitingForPin
                }

                _uiState.value = _uiState.value.copy(
                    adbStatus = adbStatus,
                    isWaitingForPin = waitingPin,
                    liveAudit = audit,
                    bridgeHealth = bridge,
                    pipelineState = pipeline,
                    autoChecks = checks,
                    guardConfig = config
                )
            }
        }

        viewModelScope.launch {
            combine(
                prefs.protectedPackagesFlow,
                prefs.sensitivePackagesFlow,
                prefs.manualAutostartPackagesFlow,
                prefs.snapshotFlow,
                container.auditDb.logsFlow
            ) { protected, sensitive, manualAuto, snapshot, logs ->
                listOf(protected, sensitive, manualAuto, snapshot, logs)
            }.collectLatest { values ->
                @Suppress("UNCHECKED_CAST")
                val protected = values[0] as Set<String>
                @Suppress("UNCHECKED_CAST")
                val sensitive = values[1] as Set<String>
                @Suppress("UNCHECKED_CAST")
                val manualAuto = values[2] as Set<String>
                val snapshot = values[3] as SystemSnapshot?
                @Suppress("UNCHECKED_CAST")
                val logs = values[4] as List<AuditLogEntry>

                val audit = _uiState.value.liveAudit
                val apps = withContext(Dispatchers.IO) {
                    container.appInventoryRepository.loadInstalledApps(
                        rawMilletValue = audit?.rawMilletValue,
                        dozeWhitelisted = emptySet(),
                        protectedPackages = protected,
                        sensitivePackages = sensitive,
                        manualAutostartConfirmed = manualAuto
                    )
                }

                val installedCount = apps.count { !it.isCoreGoogleService && it.isEnabledForGuard }
                _uiState.value = _uiState.value.copy(
                    snapshot = snapshot,
                    selectedUserAppCount = installedCount,
                    apps = apps,
                    logs = logs
                )
            }
        }

        viewModelScope.launch {
            utilitiesCoordinator.state.collectLatest { utilState ->
                _uiState.value = _uiState.value.copy(utilities = utilState)
            }
        }
    }

    private fun observePairingDiscovery() {
        viewModelScope.launch {
            container.adbMdnsDiscovery.pairingService.collectLatest { service ->
                _uiState.value = _uiState.value.copy(discoveredPairingService = service)
                if (service != null) {
                    PairingNotificationHelper.showPairingInputNotification(app, service.port)
                }
            }
        }
    }

    private fun buildAutoChecks(
        env: DeviceEnvironment,
        audit: LiveSystemAudit?,
        bridge: BridgeHealthState
    ): List<AutoCheckItem> {
        val notiEnabled = NotificationManagerCompat.from(app).areNotificationsEnabled()
        val gmsReady = env.isGmsInstalled && env.isGmsEnabled
        val milletReady = audit?.isGmsInMillet == true && audit.isBridgeInMillet
        val bridgeAlive = bridge.isForegroundServiceRunning && notiEnabled

        return listOf(
            AutoCheckItem(
                id = "check_gms",
                title = "Google Play Services (GMS)",
                subtitle = if (gmsReady) "Đã cài đặt và đang bật" else "Chưa bật Google Basic Services",
                isPassed = gmsReady,
                actionLabel = if (gmsReady) null else "Bật",
                actionType = AutoCheckAction.OPEN_GOOGLE_BASIC
            ),
            AutoCheckItem(
                id = "check_battery",
                title = "Pin App Cầu Nối: Không hạn chế",
                subtitle = if (bridge.isBatteryOptimizationIgnored) "Đã tắt tối ưu pin" else "Cần cho phép chạy nền không hạn chế",
                isPassed = bridge.isBatteryOptimizationIgnored,
                actionLabel = if (bridge.isBatteryOptimizationIgnored) null else "Cấp",
                actionType = AutoCheckAction.OPEN_BATTERY_OPTIMIZATION
            ),
            AutoCheckItem(
                id = "check_autostart",
                title = "Tự khởi chạy (Autostart)",
                subtitle = if (bridge.isAutostartConfirmed) "App Cầu Nối tự chạy sau reboot" else "Bật Autostart trong Cài đặt HyperOS",
                isPassed = bridge.isAutostartConfirmed,
                actionLabel = if (bridge.isAutostartConfirmed) null else "Mở",
                actionType = AutoCheckAction.OPEN_AUTOSTART
            ),
            AutoCheckItem(
                id = "check_millet",
                title = "Whitelist MILLET (GMS & Cầu nối)",
                subtitle = if (milletReady) "Đã miễn trừ đóng băng nền" else "Chạy 'Bắt đầu thực hiện' để ghi MILLET",
                isPassed = milletReady,
                actionLabel = if (milletReady) null else "Fix",
                actionType = AutoCheckAction.RUN_FIX
            ),
            AutoCheckItem(
                id = "check_bridge_247",
                title = "Cầu nối 24/7 (Chạy nền không cần khóa đa nhiệm)",
                subtitle = if (bridgeAlive) "Dịch vụ cầu nối đang hoạt động liên tục" else "Cần bật thông báo & dịch vụ nền",
                isPassed = bridgeAlive,
                actionLabel = if (bridgeAlive) null else "Mở",
                actionType = AutoCheckAction.OPEN_NOTI_SETTINGS
            )
        )
    }

    fun refreshAll() {
        viewModelScope.launch {
            val env = DeviceEnvironmentDetector.detect(app)
            _uiState.value = _uiState.value.copy(environment = env)
            coordinator.refreshStatuses()
            utilitiesCoordinator.refreshUtilitiesState(allowAdbQueries = true)
            _uiState.value = _uiState.value.copy(
                autoChecks = buildAutoChecks(
                    env,
                    coordinator.liveAudit.value,
                    coordinator.bridgeHealth.value
                )
            )
            reloadAppsOnly()
        }
    }

    private suspend fun reloadAppsOnly() {
        val protected = prefs.getProtectedPackages()
        val sensitive = prefs.getSensitivePackages()
        val audit = coordinator.liveAudit.value
        val apps = withContext(Dispatchers.IO) {
            container.appInventoryRepository.loadInstalledApps(
                rawMilletValue = audit?.rawMilletValue,
                dozeWhitelisted = emptySet(),
                protectedPackages = protected,
                sensitivePackages = sensitive,
                manualAutostartConfirmed = emptySet()
            )
        }
        val installedCount = apps.count { !it.isCoreGoogleService && it.isEnabledForGuard }
        _uiState.value = _uiState.value.copy(
            selectedUserAppCount = installedCount,
            apps = apps
        )
    }

    fun startPinPairingFlow() {
        _uiState.value = _uiState.value.copy(isWaitingForPin = true)
        container.adbMdnsDiscovery.startPairingDiscovery()
        PairingNotificationHelper.showPairingInputNotification(
            app,
            container.adbMdnsDiscovery.pairingService.value?.port
        )
        viewModelScope.launch {
            _events.emit("Đang bật dò tìm Wireless ADB... Hãy kéo thanh thông báo để nhập mã PIN 6 số.")
        }
    }

    fun cancelPinWaiting() {
        _uiState.value = _uiState.value.copy(isWaitingForPin = false)
        container.adbMdnsDiscovery.stopPairingDiscovery()
        PairingNotificationHelper.dismiss(app)
    }

    fun pairManual(host: String, port: Int, code: String) {
        viewModelScope.launch {
            setBusy(true)
            val ok = coordinator.pairAndConnect(host.trim(), port, code.trim())
            setBusy(false)
            if (ok) {
                _uiState.value = _uiState.value.copy(isWaitingForPin = false)
                container.adbMdnsDiscovery.stopPairingDiscovery()
                PairingNotificationHelper.dismiss(app)
                _events.emit("Kết nối thành công! Hãy nhấn Bắt đầu thực hiện.")
            } else {
                _events.emit("Ghép đôi thất bại. Kiểm tra lại IP, Port và mã 6 số.")
            }
        }
    }

    fun connectExisting() {
        viewModelScope.launch {
            setBusy(true)
            val ok = coordinator.connectExisting()
            if (ok) {
                utilitiesCoordinator.refreshUtilitiesState(allowAdbQueries = true)
            }
            setBusy(false)
            _events.emit(
                if (ok) "Đã kết nối lại Local ADB (UID 2000)."
                else "Không tìm thấy cổng Wireless ADB đang bật."
            )
        }
    }

    fun enableAndReconnectWirelessAdb() {
        viewModelScope.launch {
            setBusy(true)
            val res = coordinator.enableAndReconnectWirelessAdb()
            if (res.isSuccess) {
                utilitiesCoordinator.refreshUtilitiesState(allowAdbQueries = true)
            }
            setBusy(false)
            _events.emit(
                res.getOrElse { it.message ?: "Không thể bật lại Gỡ lỗi & kết nối lại." }
            )
        }
    }

    fun runBootstrapAndFixAll() {
        viewModelScope.launch {
            setBusy(true)
            val res = coordinator.bootstrapAndApplyAll("MANUAL")
            setBusy(false)
            if (res.isSuccess) {
                val config = prefs.getGuardConfig()
                if (config.foregroundBridgeEnabled &&
                    container.debugBackend.hasWriteSecureSettings() &&
                    !GuardForegroundService.isRunning.value
                ) {
                    runCatching { GuardForegroundService.start(app) }
                    coordinator.refreshBridgeHealth()
                }
                _events.emit(res.getOrNull() ?: "Đã hoàn tất Fix thông báo.")
            } else {
                val ex = res.exceptionOrNull()
                if (ex is SecurityException) {
                    _uiState.value = _uiState.value.copy(showSecuritySettingsGuideDialog = true)
                }
                _events.emit(ex?.message ?: "Lỗi khi áp dụng Fix.")
            }
        }
    }

    fun dismissSecurityGuideDialog() {
        _uiState.value = _uiState.value.copy(showSecuritySettingsGuideDialog = false)
    }

    fun enterStealthMode() {
        viewModelScope.launch {
            setBusy(true)
            val res = coordinator.enterStealthMode()
            utilitiesCoordinator.refreshUtilitiesState(allowAdbQueries = false)
            setBusy(false)
            _events.emit(
                res.getOrElse { it.message ?: "Không thể tắt chế độ nhà phát triển." }
            )
        }
    }

    // --- Tab Tiện ích Actions ---

    fun refreshUtilities() {
        viewModelScope.launch {
            utilitiesCoordinator.refreshUtilitiesState(allowAdbQueries = true)
        }
    }

    fun selectLocalePreset(preset: LocalePreset) {
        viewModelScope.launch {
            utilitiesCoordinator.selectLocalePreset(preset)
        }
    }

    fun applyVietnameseLocale() {
        viewModelScope.launch {
            setBusy(true)
            val preset = _uiState.value.utilities.setEditState.selectedPreset
            val res = utilitiesCoordinator.applyVietnameseLocale(preset)
            setBusy(false)
            _events.emit(res.getOrElse { it.message ?: "Lỗi áp dụng SetEdit vi-VN." })
        }
    }

    fun restoreOriginalLocale() {
        viewModelScope.launch {
            setBusy(true)
            val res = utilitiesCoordinator.restoreOriginalLocale()
            setBusy(false)
            _events.emit(res.getOrElse { it.message ?: "Lỗi khôi phục ngôn ngữ gốc." })
        }
    }

    fun forceEnglishArabicApps(targets: List<ArabicFixAppTarget> = ArabicFixAppTarget.entries) {
        viewModelScope.launch {
            setBusy(true)
            val res = utilitiesCoordinator.forceEnglishForApps(targets)
            setBusy(false)
            _events.emit(res.getOrElse { it.message ?: "Lỗi ép Tiếng Anh (en-US)." })
        }
    }

    fun resetArabicAppLocale(target: ArabicFixAppTarget) {
        viewModelScope.launch {
            setBusy(true)
            val res = utilitiesCoordinator.resetAppLocale(target)
            setBusy(false)
            _events.emit(res.getOrElse { it.message ?: "Lỗi trả về ngôn ngữ mặc định." })
        }
    }

    fun installGlobalApk(target: ArabicFixAppTarget, uri: Uri, uninstallCnFirst: Boolean) {
        viewModelScope.launch {
            setBusy(true)
            val res = utilitiesCoordinator.installGlobalApkForTarget(target, uri, uninstallCnFirst)
            setBusy(false)
            _events.emit(res.getOrElse { it.message ?: "Lỗi cài APK Global." })
        }
    }

    fun restoreOriginalArabicApp(target: ArabicFixAppTarget) {
        viewModelScope.launch {
            setBusy(true)
            val res = utilitiesCoordinator.restoreOriginalSystemApp(target)
            setBusy(false)
            _events.emit(res.getOrElse { it.message ?: "Lỗi khôi phục app gốc." })
        }
    }

    fun inspectUserMtzTheme(uri: Uri) {
        viewModelScope.launch {
            setBusy(true)
            val res = utilitiesCoordinator.inspectUserMtz(uri)
            setBusy(false)
            res.onSuccess { meta ->
                _events.emit(
                    if (meta.isValid) "Đã đọc theme '${meta.title}' (${meta.sanitizedFileName})."
                    else meta.validationMessage ?: "Tệp .mtz không hợp lệ."
                )
            }.onFailure { err ->
                _events.emit(err.message ?: "Không đọc được file .mtz.")
            }
        }
    }

    fun stageMtzTheme(metadata: MtzThemeMetadata, onReadyToOpen: (Uri?) -> Unit) {
        viewModelScope.launch {
            setBusy(true)
            val res = utilitiesCoordinator.stageMtzTheme(metadata)
            setBusy(false)
            res.onSuccess { (msg, shareUri) ->
                _events.emit(msg)
                onReadyToOpen(shareUri)
            }.onFailure { err ->
                _events.emit(err.message ?: "Không đẩy được tệp .mtz.")
            }
        }
    }

    fun rollbackFromSnapshot() {
        viewModelScope.launch {
            setBusy(true)
            val res = coordinator.rollbackFromSnapshot()
            coordinator.resetPipelineState()
            setBusy(false)
            _events.emit(res.getOrElse { it.message ?: "Lỗi Rollback." })
        }
    }

    fun resetAdbKeys() {
        viewModelScope.launch {
            container.shellEngine.disconnect()
            container.adbKeyStore.clearKeys()
            coordinator.resetPipelineState()
            coordinator.refreshStatuses()
            utilitiesCoordinator.refreshUtilitiesState(allowAdbQueries = true)
            _uiState.value = _uiState.value.copy(isWaitingForPin = false)
            _events.emit("Đã xóa chứng chỉ ghép đôi TLS cũ.")
        }
    }

    fun toggleAppGuard(packageName: String, enabled: Boolean) {
        viewModelScope.launch {
            prefs.setAppProtected(packageName, enabled)
        }
    }

    fun toggleSensitiveApp(packageName: String, sensitive: Boolean) {
        viewModelScope.launch {
            prefs.setAppSensitive(packageName, sensitive)
            _events.emit(
                if (sensitive) "Đã thêm $packageName vào Banking Foreground Guard."
                else "Đã gỡ $packageName khỏi Banking Foreground Guard."
            )
        }
    }

    fun toggleBridgeService(enabled: Boolean) {
        viewModelScope.launch {
            prefs.updateGuardConfig { it.copy(foregroundBridgeEnabled = enabled) }
            if (enabled) {
                runCatching { GuardForegroundService.start(app) }
            } else {
                GuardForegroundService.stop(app)
            }
            coordinator.refreshBridgeHealth()
        }
    }

    fun updateGuardConfig(transform: (GuardConfig) -> GuardConfig) {
        viewModelScope.launch {
            prefs.updateGuardConfig(transform)
            val updated = prefs.getGuardConfig()
            if (updated.autoWatchdogEnabled) {
                WatchdogWorker.schedule(app, updated.checkIntervalMinutes)
            } else {
                WatchdogWorker.cancel(app)
            }
        }
    }

    fun clearLogs() {
        viewModelScope.launch(Dispatchers.IO) {
            container.auditDb.clearAll()
        }
    }

    fun runInAppDiagnostics() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                inAppDiagnostic = _uiState.value.inAppDiagnostic.copy(
                    isChecking = true,
                    summaryMessage = "Đang kiểm tra trạng thái hệ thống & kết nối tới Google FCM..."
                )
            )
            refreshAll()

            val diag = withContext(Dispatchers.IO) {
                val cm = app.getSystemService(ConnectivityManager::class.java)
                val net = cm.activeNetwork
                val caps = net?.let { cm.getNetworkCapabilities(it) }
                val networkLabel = when {
                    caps == null -> "Không có mạng"
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Dữ liệu di động (4G/5G)"
                    else -> "Mạng khác"
                }

                var reachable = false
                var latencyMs: Long? = null
                var errorDetail: String? = null
                val start = System.currentTimeMillis()
                runCatching {
                    Socket().use { socket ->
                        socket.connect(InetSocketAddress("mtalk.google.com", 5228), 4_000)
                        latencyMs = (System.currentTimeMillis() - start).coerceAtLeast(1L)
                        reachable = true
                    }
                }.onFailure { err ->
                    errorDetail = err.message ?: err.javaClass.simpleName
                }

                val summary = if (reachable) {
                    "Kết nối tới máy chủ thông báo Google FCM thông suốt (${latencyMs}ms qua $networkLabel)."
                } else {
                    "Không kết nối được tới máy chủ FCM cổng 5228 qua $networkLabel (${errorDetail ?: "Timeout"})."
                }

                container.auditDb.insert(
                    triggerSource = "IN_APP_DIAG",
                    targetPackage = "mtalk.google.com:5228",
                    ruleId = "FCM_SOCKET_PROBE",
                    status = if (reachable) "SUCCESS" else "FAILED",
                    message = summary
                )

                InAppDiagnosticResult(
                    checkedAtMillis = System.currentTimeMillis(),
                    isChecking = false,
                    fcmServerReachable = reachable,
                    fcmLatencyMs = latencyMs,
                    networkTypeLabel = networkLabel,
                    summaryMessage = summary
                )
            }

            _uiState.value = _uiState.value.copy(inAppDiagnostic = diag)
            _events.emit(diag.summaryMessage)
        }
    }

    fun sendTestNotification() {
        if (!NotificationManagerCompat.from(app).areNotificationsEnabled()) {
            viewModelScope.launch {
                _events.emit("Ứng dụng chưa được cấp quyền Thông báo. Hãy bật thông báo trong Cài đặt.")
            }
            return
        }
        val openIntent = Intent(app, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            app,
            3001,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(app, FixXimiApp.CHANNEL_TEST_NOTI)
            .setSmallIcon(R.drawable.ic_stat_shield)
            .setContentTitle("FixXimi Tool — Kiểm tra thông báo thành công")
            .setContentText("Thông báo nổi và âm thanh trên thiết bị đang hoạt động bình thường.")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        app.getSystemService(NotificationManager::class.java).notify(3001, notification)
        viewModelScope.launch {
            _events.emit("Đã bắn thông báo thử nghiệm! Hãy kiểm tra thanh trạng thái.")
        }
    }

    fun exportDiagnosticsLogFile(onReady: (Uri) -> Unit) {
        viewModelScope.launch {
            val report = buildDiagnosticsReportText()
            val uri = withContext(Dispatchers.IO) {
                runCatching {
                    val dir = File(app.cacheDir, "logs").apply { mkdirs() }
                    val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
                    val file = File(dir, "fixximi_diagnostics_$stamp.txt")
                    file.writeText(report, Charsets.UTF_8)
                    FileProvider.getUriForFile(app, "${app.packageName}.fileprovider", file)
                }.getOrNull()
            }
            if (uri != null) {
                onReady(uri)
            } else {
                _events.emit("Không thể tạo file log để xuất.")
            }
        }
    }

    fun copyDiagnosticsReportToClipboard() {
        val report = buildDiagnosticsReportText()
        val cm = app.getSystemService(ClipboardManager::class.java)
        cm.setPrimaryClip(ClipData.newPlainText("FixXimi Tool Diagnostics", report))
        viewModelScope.launch {
            _events.emit("Đã sao chép toàn bộ báo cáo chẩn đoán vào Clipboard.")
        }
    }

    private fun buildDiagnosticsReportText(): String {
        val state = _uiState.value
        val stealth = state.liveAudit?.stealthStatus
        val diag = state.inAppDiagnostic
        val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
        return buildString {
            appendLine("=== FixXimi Tool Diagnostics Report ===")
            appendLine("Exported At: ${fmt.format(Date())}")
            appendLine("Device: ${state.environment.manufacturer} ${state.environment.model}")
            appendLine("OS: ${state.environment.hyperOsVersion ?: state.environment.miuiVersion ?: "Android ${android.os.Build.VERSION.RELEASE}"} (Region: ${state.environment.miuiRegion ?: "Standard"})")
            appendLine("GMS Installed: ${state.environment.isGmsInstalled}, Enabled: ${state.environment.isGmsEnabled}, GSF: ${state.environment.isGsfInstalled}")
            appendLine("ADB Status: ${state.adbStatus}")
            appendLine("Debug Flags: dev=${stealth?.devOptionsEnabled}, adb=${stealth?.adbEnabled}, wifi=${stealth?.adbWifiEnabled}")
            appendLine("Permissions: WRITE_SECURE_SETTINGS=${stealth?.hasWriteSecureSettings}, DUMP=${stealth?.hasDumpPermission}, TLS_KEY=${stealth?.isTlsKeyStored}")
            appendLine("Bridge 24/7: Running=${state.bridgeHealth.isForegroundServiceRunning}, BatteryIgnored=${state.bridgeHealth.isBatteryOptimizationIgnored}, Autostart=${state.bridgeHealth.isAutostartConfirmed}, PendingWifi=${state.bridgeHealth.pendingWifiRecovery}")
            appendLine("In-App FCM Check: reachable=${diag.fcmServerReachable}, latencyMs=${diag.fcmLatencyMs}, network=${diag.networkTypeLabel}")
            appendLine("GMS in MILLET: ${state.liveAudit?.isGmsInMillet}, Bridge in MILLET: ${state.liveAudit?.isBridgeInMillet}, GMS PID: ${state.liveAudit?.gmsPid}, Bucket: ${state.liveAudit?.gmsStandbyBucket}")
            appendLine("MILLET_NO_RESTRICT_APP: ${state.liveAudit?.rawMilletValue ?: "<empty>"}")
            val util = state.utilities
            appendLine("System Locales (SetEdit): ${util.setEditState.currentSystemLocales ?: "<empty>"} | Effective: ${util.setEditState.deviceEffectiveLocales} | Snapshot: ${util.setEditState.originalSnapshotLocales ?: "<none>"}")
            util.arabicApps.forEach { appItem ->
                appendLine("Arabic Target ${appItem.target.packageName}: installed=${appItem.isInstalled}, ver=${appItem.versionName ?: "-"}, perAppLocale=${appItem.currentPerAppLocale ?: "<default>"}")
            }
            appendLine("--- Activity Logs (${state.logs.size}) ---")
            state.logs.forEach { log ->
                appendLine("${fmt.format(Date(log.timestampMillis))} [${log.triggerSource}][${log.status}] ${log.ruleId} (${log.targetPackage}): ${log.message}")
            }
        }
    }

    fun emitMessage(message: String) {
        viewModelScope.launch {
            _events.emit(message)
        }
    }

    private fun setBusy(busy: Boolean) {
        _uiState.value = _uiState.value.copy(isBusy = busy)
    }
}
