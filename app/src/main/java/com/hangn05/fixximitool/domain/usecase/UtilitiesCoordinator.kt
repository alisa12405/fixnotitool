package com.hangn05.fixximitool.domain.usecase

import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.LocaleList
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import com.hangn05.fixximitool.data.adb.DebugFlagBackend
import com.hangn05.fixximitool.data.adb.LocalAdbShellEngine
import com.hangn05.fixximitool.data.local.AuditLogDatabase
import com.hangn05.fixximitool.data.local.GuardPreferencesStore
import com.hangn05.fixximitool.domain.model.ArabicFixAppStatus
import com.hangn05.fixximitool.domain.model.ArabicFixAppTarget
import com.hangn05.fixximitool.domain.model.LocalePreset
import com.hangn05.fixximitool.domain.model.MtzSourceType
import com.hangn05.fixximitool.domain.model.MtzThemeMetadata
import com.hangn05.fixximitool.domain.model.SetEditLocaleState
import com.hangn05.fixximitool.domain.model.UtilitiesUiState
import com.hangn05.fixximitool.domain.util.LocaleTagValidator
import com.hangn05.fixximitool.domain.util.MtzThemeInspector
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream

class UtilitiesCoordinator(
    private val context: Context,
    private val shellEngine: LocalAdbShellEngine,
    private val debugBackend: DebugFlagBackend,
    private val prefsStore: GuardPreferencesStore,
    private val auditDb: AuditLogDatabase
) {
    private val mutex = Mutex()

    private val _state = MutableStateFlow(UtilitiesUiState())
    val state: StateFlow<UtilitiesUiState> = _state.asStateFlow()

    suspend fun refreshUtilitiesState(allowAdbQueries: Boolean = true) = withContext(Dispatchers.IO) {
        _state.value = _state.value.copy(isRefreshing = true)
        try {
            val canQueryAdb = allowAdbQueries && shellEngine.isConnected() && !shellEngine.isBusy()

            var currentLocales = debugBackend.readDirectSystemLocales()
                ?.trim()
                ?.takeIf { it.isNotEmpty() && !it.equals("null", ignoreCase = true) }
            if (canQueryAdb) {
                val adbLocaleRes = shellEngine.getSystemLocales()
                if (adbLocaleRes.exitSuccess) {
                    currentLocales = adbLocaleRes.output.trim().takeIf { it.isNotEmpty() }
                }
            }

            val hasSnapshot = prefsStore.hasLocaleSnapshot()
            val snapshotOriginal = prefsStore.getOriginalSystemLocales()
            val preferredPreset = LocalePreset.fromTagOrDefault(prefsStore.getPreferredLocalePreset())
            val effectiveLocales = LocaleList.getDefault().toLanguageTags()

            val setEditState = SetEditLocaleState(
                currentSystemLocales = currentLocales,
                deviceEffectiveLocales = effectiveLocales,
                originalSnapshotLocales = snapshotOriginal,
                hasOriginalSnapshot = hasSnapshot,
                selectedPreset = preferredPreset,
                isVietnameseActive = LocaleTagValidator.isVietnamesePrimary(currentLocales),
                lastCheckedAtMillis = System.currentTimeMillis()
            )

            val pm = context.packageManager
            val arabicStatuses = ArabicFixAppTarget.entries.map { target ->
                val pkgInfo = runCatching {
                    @Suppress("DEPRECATION")
                    pm.getPackageInfo(target.packageName, 0)
                }.getOrNull()

                if (pkgInfo == null) {
                    ArabicFixAppStatus(
                        target = target,
                        isInstalled = false,
                        statusNote = "Chưa cài trên máy (hoặc đã gỡ cho user 0)"
                    )
                } else {
                    var perAppLocale: String? = null
                    if (canQueryAdb) {
                        val res = shellEngine.getAppLocales(target.packageName)
                        if (res.exitSuccess) {
                            perAppLocale = LocalAdbShellEngine.parseAppLocalesOutput(res.output)
                        }
                    } else {
                        perAppLocale = _state.value.arabicApps
                            .firstOrNull { it.target == target }
                            ?.currentPerAppLocale
                    }
                    val enForced = perAppLocale?.lowercase()?.startsWith("en") == true
                    ArabicFixAppStatus(
                        target = target,
                        isInstalled = true,
                        versionName = pkgInfo.versionName,
                        versionCode = pkgInfo.longVersionCode,
                        currentPerAppLocale = perAppLocale,
                        isEnglishForced = enForced,
                        statusNote = when {
                            enForced -> "Đang ép $perAppLocale (An toàn, không bị tiếng Ả Rập)"
                            !perAppLocale.isNullOrBlank() -> "Locale riêng: $perAppLocale"
                            canQueryAdb -> "Đang dùng mặc định hệ thống"
                            else -> "Đã cài v${pkgInfo.versionName ?: "?"}"
                        }
                    )
                }
            }

            val bundledThemes = scanBundledMtzAssets(canQueryAdb)
            val existingUserTheme = _state.value.selectedUserTheme?.let { prev ->
                if (canQueryAdb && prev.isValid) {
                    val staged = shellEngine.getStagedThemeFileSize(prev.sanitizedFileName) == prev.sizeBytes
                    prev.copy(
                        isAlreadyStagedOnDevice = staged,
                        stagedPath = if (staged) "/sdcard/MIUI/theme/${prev.sanitizedFileName}" else prev.stagedPath
                    )
                } else {
                    prev
                }
            }

            val themeManagerInstalled = runCatching {
                pm.getPackageInfo("com.android.thememanager", 0)
                true
            }.getOrDefault(false)

            _state.value = _state.value.copy(
                isRefreshing = false,
                setEditState = setEditState,
                arabicApps = arabicStatuses,
                bundledThemes = bundledThemes,
                selectedUserTheme = existingUserTheme,
                isThemeManagerInstalled = themeManagerInstalled
            )
        } finally {
            if (_state.value.isRefreshing) {
                _state.value = _state.value.copy(isRefreshing = false)
            }
        }
    }

    suspend fun selectLocalePreset(preset: LocalePreset) {
        prefsStore.setPreferredLocalePreset(preset.tag)
        _state.value = _state.value.copy(
            setEditState = _state.value.setEditState.copy(selectedPreset = preset)
        )
    }

    suspend fun applyVietnameseLocale(preset: LocalePreset): Result<String> = mutex.withLock {
        withContext(Dispatchers.IO) {
            val working = "Đang kiểm tra & thiết lập SetEdit ${preset.tag}..."
            _state.value = _state.value.copy(isWorking = true, workingMessage = working)
            try {
                val ready = ensureAdbReady()
                if (ready.isFailure) return@withContext Result.failure(ready.exceptionOrNull()!!)

                val current = readLiveSystemLocales()
                if (LocaleTagValidator.matchesLocaleTag(current, preset.tag)) {
                    auditDb.insert(
                        triggerSource = "UTILITIES",
                        targetPackage = "Settings.System",
                        ruleId = "RULE_SETEDIT_LOCALES",
                        status = "SKIPPED",
                        message = "system_locales đã là '${preset.tag}' từ trước — Bỏ qua."
                    )
                    refreshUtilitiesState(allowAdbQueries = true)
                    return@withContext Result.success("system_locales đã là ${preset.tag} sẵn — Bỏ qua.")
                }

                prefsStore.saveOriginalLocalesSnapshotIfAbsent(current)
                prefsStore.setPreferredLocalePreset(preset.tag)

                val putRes = shellEngine.putSystemLocales(preset.tag)
                if (!putRes.exitSuccess) {
                    val err = putRes.error ?: "Không ghi được Settings.System.system_locales."
                    auditDb.insert(
                        triggerSource = "UTILITIES",
                        targetPackage = "Settings.System",
                        ruleId = "RULE_SETEDIT_LOCALES",
                        status = "FAILED",
                        message = err
                    )
                    return@withContext Result.failure(IllegalStateException(err))
                }

                val readBack = readLiveSystemLocales()
                val verified = LocaleTagValidator.matchesLocaleTag(readBack, preset.tag)
                auditDb.insert(
                    triggerSource = "UTILITIES",
                    targetPackage = "Settings.System",
                    ruleId = "RULE_SETEDIT_LOCALES",
                    status = if (verified) "SUCCESS" else "FAILED",
                    message = if (verified) {
                        "Đã đặt system_locales = ${preset.tag} & verify thành công."
                    } else {
                        "Đã ghi ${preset.tag} nhưng đọc lại ra '${readBack ?: "<trống>"}'."
                    }
                )
                refreshUtilitiesState(allowAdbQueries = true)
                if (verified) {
                    Result.success("Đã áp dụng SetEdit system_locales = ${preset.tag} thành công!")
                } else {
                    Result.failure(IllegalStateException("Ghi xong nhưng không verify được giá trị ${preset.tag}."))
                }
            } finally {
                _state.value = _state.value.copy(isWorking = false, workingMessage = null)
            }
        }
    }

    suspend fun restoreOriginalLocale(): Result<String> = mutex.withLock {
        withContext(Dispatchers.IO) {
            _state.value = _state.value.copy(
                isWorking = true,
                workingMessage = "Đang kiểm tra & khôi phục ngôn ngữ gốc..."
            )
            try {
                val ready = ensureAdbReady()
                if (ready.isFailure) return@withContext Result.failure(ready.exceptionOrNull()!!)

                val hasSnap = prefsStore.hasLocaleSnapshot()
                val original = prefsStore.getOriginalSystemLocales()
                val targetTag = if (hasSnap) original else "en-US"
                val current = readLiveSystemLocales()

                val alreadyAtOriginal = if (targetTag.isNullOrBlank()) {
                    current.isNullOrBlank()
                } else {
                    LocaleTagValidator.matchesLocaleTag(current, targetTag)
                }
                if (alreadyAtOriginal) {
                    auditDb.insert(
                        triggerSource = "UTILITIES",
                        targetPackage = "Settings.System",
                        ruleId = "RULE_SETEDIT_ROLLBACK",
                        status = "SKIPPED",
                        message = "system_locales đã ở giá trị gốc (${targetTag ?: "<trống>"}) — Bỏ qua."
                    )
                    refreshUtilitiesState(allowAdbQueries = true)
                    return@withContext Result.success("Ngôn ngữ hệ thống đã ở giá trị gốc sẵn — Bỏ qua.")
                }

                val res = if (targetTag.isNullOrBlank()) {
                    shellEngine.deleteSystemLocales()
                } else {
                    shellEngine.putSystemLocales(targetTag)
                }

                auditDb.insert(
                    triggerSource = "UTILITIES",
                    targetPackage = "Settings.System",
                    ruleId = "RULE_SETEDIT_ROLLBACK",
                    status = if (res.exitSuccess) "SUCCESS" else "FAILED",
                    message = if (res.exitSuccess) {
                        "Đã khôi phục system_locales về '${targetTag ?: "<trống>"}'."
                    } else {
                        res.error ?: "Lỗi khôi phục system_locales."
                    }
                )
                refreshUtilitiesState(allowAdbQueries = true)
                if (res.exitSuccess) {
                    Result.success("Đã khôi phục ngôn ngữ gốc (${targetTag ?: "Mặc định ROM"}). Khởi động lại máy nếu một số app chưa đổi.")
                } else {
                    Result.failure(IllegalStateException(res.error ?: "Không khôi phục được ngôn ngữ gốc."))
                }
            } finally {
                _state.value = _state.value.copy(isWorking = false, workingMessage = null)
            }
        }
    }

    suspend fun forceEnglishForApps(targets: List<ArabicFixAppTarget>): Result<String> = mutex.withLock {
        withContext(Dispatchers.IO) {
            _state.value = _state.value.copy(
                isWorking = true,
                workingMessage = "Đang kiểm tra & ép Tiếng Anh (en-US) cho app..."
            )
            try {
                val ready = ensureAdbReady()
                if (ready.isFailure) return@withContext Result.failure(ready.exceptionOrNull()!!)

                var applied = 0
                var skipped = 0
                var notInstalled = 0
                val errors = mutableListOf<String>()

                targets.forEach { target ->
                    val installed = runCatching {
                        context.packageManager.getPackageInfo(target.packageName, 0)
                        true
                    }.getOrDefault(false)

                    if (!installed) {
                        notInstalled++
                        auditDb.insert(
                            triggerSource = "UTILITIES",
                            targetPackage = target.packageName,
                            ruleId = "RULE_PER_APP_LOCALE",
                            status = "SKIPPED",
                            message = "${target.displayName} chưa cài trên máy — Bỏ qua."
                        )
                        return@forEach
                    }

                    val currentLocale = LocalAdbShellEngine.parseAppLocalesOutput(
                        shellEngine.getAppLocales(target.packageName).output
                    )
                    if (LocaleTagValidator.matchesLocaleTag(currentLocale, "en-US")) {
                        skipped++
                        auditDb.insert(
                            triggerSource = "UTILITIES",
                            targetPackage = target.packageName,
                            ruleId = "RULE_PER_APP_LOCALE",
                            status = "SKIPPED",
                            message = "${target.displayName} đã đặt sẵn en-US — Bỏ qua."
                        )
                        return@forEach
                    }

                    val setRes = shellEngine.setAppLocales(target.packageName, "en-US")
                    val verifyLocale = LocalAdbShellEngine.parseAppLocalesOutput(
                        shellEngine.getAppLocales(target.packageName).output
                    )
                    if (setRes.exitSuccess && verifyLocale?.lowercase()?.startsWith("en") == true) {
                        shellEngine.forceStopPackage(target.packageName)
                        applied++
                        auditDb.insert(
                            triggerSource = "UTILITIES",
                            targetPackage = target.packageName,
                            ruleId = "RULE_PER_APP_LOCALE",
                            status = "SUCCESS",
                            message = "Đã ép ${target.displayName} sang $verifyLocale và force-stop."
                        )
                    } else {
                        val err = setRes.error ?: "ROM không hỗ trợ đặt locale riêng ($verifyLocale)"
                        errors.add("${target.displayName}: $err")
                        auditDb.insert(
                            triggerSource = "UTILITIES",
                            targetPackage = target.packageName,
                            ruleId = "RULE_PER_APP_LOCALE",
                            status = "FAILED",
                            message = err
                        )
                    }
                }

                refreshUtilitiesState(allowAdbQueries = true)
                if (errors.isNotEmpty() && applied == 0 && skipped == 0) {
                    return@withContext Result.failure(IllegalStateException(errors.joinToString("; ")))
                }

                val summary = when {
                    applied == 0 && skipped > 0 ->
                        "Tất cả $skipped app đã được ép Tiếng Anh sẵn — Bỏ qua."
                    skipped > 0 ->
                        "Đã ép en-US cho $applied app, bỏ qua $skipped app đã đạt sẵn."
                    applied > 0 ->
                        "Đã ép Tiếng Anh (en-US) cho $applied app thành công!"
                    else ->
                        "Không có app nào cần xử lý ($notInstalled app chưa cài)."
                }
                Result.success(summary)
            } finally {
                _state.value = _state.value.copy(isWorking = false, workingMessage = null)
            }
        }
    }

    suspend fun resetAppLocale(target: ArabicFixAppTarget): Result<String> = mutex.withLock {
        withContext(Dispatchers.IO) {
            _state.value = _state.value.copy(
                isWorking = true,
                workingMessage = "Đang trả ${target.displayName} về ngôn ngữ mặc định..."
            )
            try {
                val ready = ensureAdbReady()
                if (ready.isFailure) return@withContext Result.failure(ready.exceptionOrNull()!!)

                val currentLocale = LocalAdbShellEngine.parseAppLocalesOutput(
                    shellEngine.getAppLocales(target.packageName).output
                )
                if (currentLocale.isNullOrBlank()) {
                    auditDb.insert(
                        triggerSource = "UTILITIES",
                        targetPackage = target.packageName,
                        ruleId = "RULE_PER_APP_LOCALE_RESET",
                        status = "SKIPPED",
                        message = "${target.displayName} đã ở ngôn ngữ mặc định hệ thống — Bỏ qua."
                    )
                    refreshUtilitiesState(allowAdbQueries = true)
                    return@withContext Result.success("${target.displayName} đã ở mặc định sẵn — Bỏ qua.")
                }

                val res = shellEngine.setAppLocales(target.packageName, "")
                if (res.exitSuccess) {
                    shellEngine.forceStopPackage(target.packageName)
                }
                auditDb.insert(
                    triggerSource = "UTILITIES",
                    targetPackage = target.packageName,
                    ruleId = "RULE_PER_APP_LOCALE_RESET",
                    status = if (res.exitSuccess) "SUCCESS" else "FAILED",
                    message = if (res.exitSuccess) {
                        "Đã xóa locale riêng của ${target.displayName} và force-stop."
                    } else {
                        res.error ?: "Lỗi đặt lại locale."
                    }
                )
                refreshUtilitiesState(allowAdbQueries = true)
                if (res.exitSuccess) {
                    Result.success("Đã trả ${target.displayName} về ngôn ngữ mặc định.")
                } else {
                    Result.failure(IllegalStateException(res.error ?: "Không xóa được locale riêng."))
                }
            } finally {
                _state.value = _state.value.copy(isWorking = false, workingMessage = null)
            }
        }
    }

    suspend fun installGlobalApkForTarget(
        target: ArabicFixAppTarget,
        apkUri: Uri,
        uninstallCnFirst: Boolean
    ): Result<String> = mutex.withLock {
        withContext(Dispatchers.IO) {
            _state.value = _state.value.copy(
                isWorking = true,
                workingMessage = "Đang kiểm tra tệp APK Global cho ${target.displayName}..."
            )
            val tempDir = File(context.cacheDir, "apk_inspect").apply { mkdirs() }
            val tempApk = File(tempDir, "inspect_${System.currentTimeMillis()}.apk")
            try {
                val ready = ensureAdbReady()
                if (ready.isFailure) return@withContext Result.failure(ready.exceptionOrNull()!!)

                context.contentResolver.openInputStream(apkUri)?.use { input ->
                    tempApk.outputStream().use { output -> input.copyTo(output) }
                } ?: return@withContext Result.failure(IllegalStateException("Không đọc được file APK đã chọn."))

                val pm = context.packageManager
                val archiveInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getPackageArchiveInfo(
                        tempApk.absolutePath,
                        PackageManager.PackageInfoFlags.of(PackageManager.GET_META_DATA.toLong())
                    )
                } else {
                    @Suppress("DEPRECATION")
                    pm.getPackageArchiveInfo(tempApk.absolutePath, PackageManager.GET_META_DATA)
                } ?: return@withContext Result.failure(IllegalStateException("File đã chọn không phải APK Android hợp lệ."))

                if (archiveInfo.packageName != target.packageName) {
                    val msg = "Sai ứng dụng! Bạn chọn APK '${archiveInfo.packageName}' nhưng mục này yêu cầu '${target.packageName}'."
                    auditDb.insert(
                        triggerSource = "UTILITIES",
                        targetPackage = target.packageName,
                        ruleId = "RULE_ARABIC_GLOBAL_APK",
                        status = "FAILED",
                        message = msg
                    )
                    return@withContext Result.failure(IllegalStateException(msg))
                }

                // Pre-check if same version is already installed
                val currentPkg = runCatching {
                    @Suppress("DEPRECATION")
                    pm.getPackageInfo(target.packageName, 0)
                }.getOrNull()
                if (currentPkg != null &&
                    !uninstallCnFirst &&
                    currentPkg.longVersionCode == archiveInfo.longVersionCode
                ) {
                    auditDb.insert(
                        triggerSource = "UTILITIES",
                        targetPackage = target.packageName,
                        ruleId = "RULE_ARABIC_GLOBAL_APK",
                        status = "SKIPPED",
                        message = "${target.displayName} đã cài sẵn phiên bản ${archiveInfo.versionName} (${archiveInfo.longVersionCode}) — Bỏ qua."
                    )
                    return@withContext Result.success("${target.displayName} đã cài sẵn đúng phiên bản v${archiveInfo.versionName ?: "?"} — Bỏ qua.")
                }

                if (uninstallCnFirst && currentPkg != null) {
                    _state.value = _state.value.copy(
                        workingMessage = "Đang gỡ bản CN cũ (giữ dữ liệu) của ${target.displayName}..."
                    )
                    val unRes = shellEngine.uninstallArabicTargetForUser0(target.packageName, keepData = true)
                    if (!unRes.exitSuccess) {
                        val err = unRes.error ?: "Không gỡ được bản CN hiện tại."
                        auditDb.insert(
                            triggerSource = "UTILITIES",
                            targetPackage = target.packageName,
                            ruleId = "RULE_ARABIC_GLOBAL_APK",
                            status = "FAILED",
                            message = err
                        )
                        return@withContext Result.failure(IllegalStateException(err))
                    }
                }

                _state.value = _state.value.copy(
                    workingMessage = "Đang cài đặt APK Global (${archiveInfo.versionName ?: "?"}) qua Local ADB..."
                )
                val installRes = tempApk.inputStream().use { stream ->
                    shellEngine.installApkStream(stream, tempApk.length())
                }
                auditDb.insert(
                    triggerSource = "UTILITIES",
                    targetPackage = target.packageName,
                    ruleId = "RULE_ARABIC_GLOBAL_APK",
                    status = if (installRes.exitSuccess) "SUCCESS" else "FAILED",
                    message = if (installRes.exitSuccess) {
                        "Đã cài APK Global ${target.packageName} v${archiveInfo.versionName ?: "?"}."
                    } else {
                        installRes.error ?: "Lỗi cài APK qua pm install stream."
                    }
                )
                refreshUtilitiesState(allowAdbQueries = true)
                if (installRes.exitSuccess) {
                    Result.success("Đã cài thành công bản Global cho ${target.displayName} (v${archiveInfo.versionName ?: "?"})!")
                } else {
                    Result.failure(
                        IllegalStateException(
                            installRes.error ?: "Cài APK thất bại. Nếu báo INSTALL_FAILED_UPDATE_INCOMPATIBLE, hãy tick chọn 'Gỡ bản CN trước khi cài'."
                        )
                    )
                }
            } finally {
                runCatching { tempApk.delete() }
                _state.value = _state.value.copy(isWorking = false, workingMessage = null)
            }
        }
    }

    suspend fun restoreOriginalSystemApp(target: ArabicFixAppTarget): Result<String> = mutex.withLock {
        withContext(Dispatchers.IO) {
            _state.value = _state.value.copy(
                isWorking = true,
                workingMessage = "Đang kiểm tra & khôi phục bản hệ thống gốc ${target.displayName}..."
            )
            try {
                val ready = ensureAdbReady()
                if (ready.isFailure) return@withContext Result.failure(ready.exceptionOrNull()!!)

                val alreadyInstalled = runCatching {
                    context.packageManager.getPackageInfo(target.packageName, 0)
                    true
                }.getOrDefault(false)

                if (alreadyInstalled) {
                    auditDb.insert(
                        triggerSource = "UTILITIES",
                        targetPackage = target.packageName,
                        ruleId = "RULE_ARABIC_RESTORE_CN",
                        status = "SKIPPED",
                        message = "${target.displayName} hiện đã tồn tại trên máy — Bỏ qua install-existing."
                    )
                    refreshUtilitiesState(allowAdbQueries = true)
                    return@withContext Result.success("${target.displayName} đã có sẵn trên máy — Bỏ qua.")
                }

                val res = shellEngine.restoreArabicTargetSystemPackage(target.packageName)
                auditDb.insert(
                    triggerSource = "UTILITIES",
                    targetPackage = target.packageName,
                    ruleId = "RULE_ARABIC_RESTORE_CN",
                    status = if (res.exitSuccess) "SUCCESS" else "FAILED",
                    message = if (res.exitSuccess) {
                        "Đã khôi phục gói hệ thống gốc ${target.packageName}."
                    } else {
                        res.error ?: "Không khôi phục được gói gốc."
                    }
                )
                refreshUtilitiesState(allowAdbQueries = true)
                if (res.exitSuccess) {
                    Result.success("Đã khôi phục ${target.displayName} bản gốc của hệ thống!")
                } else {
                    Result.failure(IllegalStateException(res.error ?: "Lỗi khôi phục app gốc."))
                }
            } finally {
                _state.value = _state.value.copy(isWorking = false, workingMessage = null)
            }
        }
    }

    suspend fun inspectUserMtz(uri: Uri): Result<MtzThemeMetadata> = withContext(Dispatchers.IO) {
        runCatching {
            val (displayName, queriedSize) = queryDocumentMeta(uri)
            val actualSize = if (queriedSize > 0L) {
                queriedSize
            } else {
                countStreamBytes {
                    context.contentResolver.openInputStream(uri)
                        ?: throw IllegalStateException("Không mở được tệp đã chọn.")
                }
            }

            val inspected = context.contentResolver.openInputStream(uri)?.use { stream ->
                MtzThemeInspector.inspect(
                    inputStream = stream,
                    sourceType = MtzSourceType.USER_DOCUMENT,
                    sourceRef = uri.toString(),
                    fileName = displayName,
                    sizeBytes = actualSize
                )
            } ?: throw IllegalStateException("Không đọc được nội dung tệp .mtz.")

            val canQuery = shellEngine.isConnected() && !shellEngine.isBusy()
            val staged = if (canQuery && inspected.isValid && actualSize > 0L) {
                isMtzStagedInMiuiThemeDir(inspected.sanitizedFileName, actualSize)
            } else {
                false
            }
            val finalMeta = inspected.copy(
                isAlreadyStagedOnDevice = staged,
                stagedPath = if (staged) "/sdcard/MIUI/theme/${inspected.sanitizedFileName}" else null
            )
            _state.value = _state.value.copy(selectedUserTheme = finalMeta)
            finalMeta
        }
    }

    suspend fun stageMtzTheme(metadata: MtzThemeMetadata): Result<Pair<String, Uri?>> = mutex.withLock {
        withContext(Dispatchers.IO) {
            _state.value = _state.value.copy(
                isWorking = true,
                workingMessage = "Đang kiểm tra & đẩy theme ${metadata.sanitizedFileName}..."
            )
            try {
                if (!metadata.isValid) {
                    return@withContext Result.failure(
                        IllegalStateException(metadata.validationMessage ?: "Tệp .mtz không hợp lệ.")
                    )
                }

                val exactSize = if (metadata.sizeBytes > 0L) {
                    metadata.sizeBytes
                } else {
                    countStreamBytes { openMtzStream(metadata) }
                }

                val adbReady = shellEngine.isConnected() || shellEngine.connectTlsAuto(3_000L)
                if (adbReady) {
                    val targetPath = "/sdcard/MIUI/theme/${metadata.sanitizedFileName}"
                    val alreadyStaged = isMtzStagedInMiuiThemeDir(metadata.sanitizedFileName, exactSize)
                    if (alreadyStaged) {
                        prefsStore.setLastStagedThemePath(targetPath)
                        auditDb.insert(
                            triggerSource = "UTILITIES",
                            targetPackage = "com.android.thememanager",
                            ruleId = "RULE_THEME_MTZ_STAGE",
                            status = "SKIPPED",
                            message = "Đã có sẵn '${metadata.title}' trong $targetPath — Bỏ qua chép lại."
                        )
                        updateThemeStagedState(metadata, targetPath)
                        return@withContext Result.success(
                            "Đã có sẵn '${metadata.title}' trong /sdcard/MIUI/theme/ — Bỏ qua chép lại! Mở Chủ đề -> Hồ sơ -> Chủ đề -> Nhập để chọn." to null
                        )
                    }

                    val stageRes = openMtzStream(metadata).use { stream ->
                        shellEngine.stageMtzToMiuiThemeDir(stream, exactSize, metadata.sanitizedFileName)
                    }
                    auditDb.insert(
                        triggerSource = "UTILITIES",
                        targetPackage = "com.android.thememanager",
                        ruleId = "RULE_THEME_MTZ_STAGE",
                        status = if (stageRes.exitSuccess) "SUCCESS" else "FAILED",
                        message = if (stageRes.exitSuccess) {
                            "Đã chép '${metadata.title}' vào $targetPath (${exactSize / 1024} KB)."
                        } else {
                            stageRes.error ?: "Không chép được .mtz vào /sdcard/MIUI/theme/."
                        }
                    )
                    if (!stageRes.exitSuccess) {
                        return@withContext Result.failure(
                            IllegalStateException(stageRes.error ?: "Không chép được tệp .mtz vào /sdcard/MIUI/theme/.")
                        )
                    }

                    prefsStore.setLastStagedThemePath(targetPath)
                    updateThemeStagedState(metadata, targetPath)
                    return@withContext Result.success(
                        "Đã chép '${metadata.title}' vào /sdcard/MIUI/theme/! Mở Chủ đề -> Hồ sơ -> Chủ đề -> Nhập để chọn. (Lưu ý: HyperOS CN cần tài khoản Xiaomi Designer để áp dụng .mtz ngoài)." to null
                    )
                }

                // Fallback when ADB is offline: stage into cache/themes & share via FileProvider
                val themesDir = File(context.cacheDir, "themes").apply { mkdirs() }
                val cachedFile = File(themesDir, metadata.sanitizedFileName)
                if (cachedFile.exists() && cachedFile.length() == exactSize) {
                    auditDb.insert(
                        triggerSource = "UTILITIES",
                        targetPackage = "com.android.thememanager",
                        ruleId = "RULE_THEME_MTZ_CACHE",
                        status = "SKIPPED",
                        message = "Đã chuẩn bị sẵn ${metadata.sanitizedFileName} trong cache — Bỏ qua chép."
                    )
                } else {
                    openMtzStream(metadata).use { input ->
                        cachedFile.outputStream().use { output -> input.copyTo(output) }
                    }
                    auditDb.insert(
                        triggerSource = "UTILITIES",
                        targetPackage = "com.android.thememanager",
                        ruleId = "RULE_THEME_MTZ_CACHE",
                        status = "SUCCESS",
                        message = "Đã chuẩn bị ${metadata.sanitizedFileName} qua FileProvider (ADB đang tắt)."
                    )
                }
                val shareUri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    cachedFile
                )
                Result.success(
                    "Đang gửi ${metadata.sanitizedFileName} sang Theme Manager (Bật Gỡ lỗi nếu muốn chép thẳng vào /sdcard/MIUI/theme)..." to shareUri
                )
            } finally {
                _state.value = _state.value.copy(isWorking = false, workingMessage = null)
            }
        }
    }

    private suspend fun scanBundledMtzAssets(canQueryAdb: Boolean): List<MtzThemeMetadata> {
        val assetFiles = runCatching {
            context.assets.list("themes")
                ?.filter { it.endsWith(".mtz", ignoreCase = true) }
                ?.sorted()
                ?: emptyList()
        }.getOrDefault(emptyList())

        return assetFiles.mapNotNull { fileName ->
            runCatching {
                val exactSize = countStreamBytes { context.assets.open("themes/$fileName") }
                val inspected = context.assets.open("themes/$fileName").use { stream ->
                    MtzThemeInspector.inspect(
                        inputStream = stream,
                        sourceType = MtzSourceType.BUNDLED_ASSET,
                        sourceRef = fileName,
                        fileName = fileName,
                        sizeBytes = exactSize
                    )
                }
                val staged = if (canQueryAdb && inspected.isValid && exactSize > 0L) {
                    isMtzStagedInMiuiThemeDir(inspected.sanitizedFileName, exactSize)
                } else {
                    false
                }
                inspected.copy(
                    isAlreadyStagedOnDevice = staged,
                    stagedPath = if (staged) "/sdcard/MIUI/theme/${inspected.sanitizedFileName}" else null
                )
            }.getOrNull()
        }
    }

    private fun updateThemeStagedState(metadata: MtzThemeMetadata, targetPath: String) {
        val updatedBundled = _state.value.bundledThemes.map { item ->
            if (item.sourceType == metadata.sourceType && item.sourceRef == metadata.sourceRef) {
                item.copy(isAlreadyStagedOnDevice = true, stagedPath = targetPath)
            } else {
                item
            }
        }
        val updatedUser = _state.value.selectedUserTheme?.let { item ->
            if (item.sourceType == metadata.sourceType && item.sourceRef == metadata.sourceRef) {
                item.copy(isAlreadyStagedOnDevice = true, stagedPath = targetPath)
            } else {
                item
            }
        }
        _state.value = _state.value.copy(
            bundledThemes = updatedBundled,
            selectedUserTheme = updatedUser
        )
    }

    private fun openMtzStream(metadata: MtzThemeMetadata): InputStream = when (metadata.sourceType) {
        MtzSourceType.BUNDLED_ASSET -> context.assets.open("themes/${metadata.sourceRef}")
        MtzSourceType.USER_DOCUMENT ->
            context.contentResolver.openInputStream(Uri.parse(metadata.sourceRef))
                ?: throw IllegalStateException("Không mở lại được tệp .mtz đã chọn.")
    }

    private fun queryDocumentMeta(uri: Uri): Pair<String, Long> {
        var name = uri.lastPathSegment?.substringAfterLast('/') ?: "theme.mtz"
        var size = -1L
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (nameIdx >= 0) {
                    cursor.getString(nameIdx)?.takeIf { it.isNotBlank() }?.let { name = it }
                }
                if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                    size = cursor.getLong(sizeIdx)
                }
            }
        }
        return name to size
    }

    private fun countStreamBytes(openStream: () -> InputStream): Long {
        var total = 0L
        val buffer = ByteArray(16 * 1024)
        openStream().use { stream ->
            while (true) {
                val read = stream.read(buffer)
                if (read <= 0) break
                total += read
            }
        }
        return total
    }

    private suspend fun isMtzStagedInMiuiThemeDir(sanitizedFileName: String, exactSize: Long): Boolean =
        shellEngine.getStagedThemeFileSize(sanitizedFileName) == exactSize

    private suspend fun ensureAdbReady(): Result<Unit> {
        if (shellEngine.isConnected() || shellEngine.connectTlsAuto(4_000L)) {
            return Result.success(Unit)
        }
        return Result.failure(
            IllegalStateException(
                "Local ADB chưa kết nối. Hãy nhấn 'Bật lại Gỡ lỗi & Tự kết nối lại' phía trên rồi thử lại."
            )
        )
    }

    private suspend fun readLiveSystemLocales(): String? {
        val adbVal = shellEngine.getSystemLocales().output.trim()
        if (adbVal.isNotEmpty()) return adbVal
        return debugBackend.readDirectSystemLocales()
            ?.trim()
            ?.takeIf { it.isNotEmpty() && !it.equals("null", ignoreCase = true) }
    }
}
