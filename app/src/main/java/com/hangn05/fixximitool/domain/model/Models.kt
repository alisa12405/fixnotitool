package com.hangn05.fixximitool.domain.model

enum class EmbeddedAdbStatus {
    UNPAIRED,
    PAIRING,
    CONNECTED_READY,
    STEALTH_IDLE,
    STEALTH_BURSTING,
    ERROR_SECURITY_SETTINGS
}

data class DiscoveredAdbService(
    val serviceName: String,
    val host: String,
    val port: Int,
    val isPairingService: Boolean
)

data class StealthStatus(
    val devOptionsEnabled: Boolean,
    val adbEnabled: Boolean,
    val adbWifiEnabled: Boolean,
    val hasWriteSecureSettings: Boolean,
    val hasDumpPermission: Boolean,
    val isTlsKeyStored: Boolean
) {
    val isBankingSafe: Boolean
        get() = !devOptionsEnabled && !adbEnabled && !adbWifiEnabled
}

data class BridgeHealthState(
    val isSelfMilletProtected: Boolean,
    val isSelfDozeWhitelisted: Boolean,
    val isBatteryOptimizationIgnored: Boolean,
    val isAutostartConfirmed: Boolean,
    val isRecentsLockConfirmed: Boolean,
    val isForegroundServiceRunning: Boolean,
    val pendingWifiRecovery: Boolean
)

data class DeviceEnvironment(
    val manufacturer: String,
    val model: String,
    val hyperOsVersion: String?,
    val miuiVersion: String?,
    val miuiRegion: String?,
    val isXiaomiDevice: Boolean,
    val isChinaRom: Boolean,
    val isGmsInstalled: Boolean,
    val isGmsEnabled: Boolean,
    val isGsfInstalled: Boolean
)

data class AppInfoItem(
    val packageName: String,
    val appName: String,
    val isCoreGoogleService: Boolean,
    val isRecommendedMessagingOrBank: Boolean,
    val isSensitiveBankingApp: Boolean,
    val isEnabledForGuard: Boolean,
    val milletProtected: Boolean,
    val dozeWhitelisted: Boolean,
    val standbyBucket: String?,
    val notificationsEnabled: Boolean,
    val manualAutostartConfirmed: Boolean
)

data class SystemSnapshot(
    val capturedAtMillis: Long,
    val rawMilletValue: String?,
    val dozeWhitelistedPackages: Set<String>
)

data class GuardConfig(
    val foregroundBridgeEnabled: Boolean = true,
    val autoWatchdogEnabled: Boolean = true,
    val checkIntervalMinutes: Int = 15,
    val autoStealthBurstOnReboot: Boolean = true,
    val bankingForegroundGuardEnabled: Boolean = true
)

data class ManualChecklistState(
    val bridgeAutostartDone: Boolean = false,
    val bridgeBatteryNoRestrictDone: Boolean = false,
    val bridgeRecentsLockDone: Boolean = false,
    val googleBasicServicesDone: Boolean = false,
    val chatAppsAutostartAndBatteryDone: Boolean = false,
    val chatAppsRecentsAndNotiStyleDone: Boolean = false
) {
    val bridgeDoneCount: Int
        get() = listOf(
            bridgeAutostartDone,
            bridgeBatteryNoRestrictDone,
            bridgeRecentsLockDone
        ).count { it }

    val totalDoneCount: Int
        get() = listOf(
            bridgeAutostartDone,
            bridgeBatteryNoRestrictDone,
            bridgeRecentsLockDone,
            googleBasicServicesDone,
            chatAppsAutostartAndBatteryDone,
            chatAppsRecentsAndNotiStyleDone
        ).count { it }
}

data class AuditLogEntry(
    val id: Long = 0,
    val timestampMillis: Long,
    val triggerSource: String,
    val targetPackage: String,
    val ruleId: String,
    val status: String,
    val message: String
)

data class ShellResult(
    val exitSuccess: Boolean,
    val output: String,
    val error: String? = null,
    val isSecurityException: Boolean = false
)

data class LiveSystemAudit(
    val timestampMillis: Long,
    val rawMilletValue: String?,
    val isGmsInMillet: Boolean,
    val isBridgeInMillet: Boolean,
    val gmsPid: String?,
    val dozeWhitelistCount: Int?,
    val isGmsInDozeWhitelist: Boolean?,
    val gmsStandbyBucket: String?,
    val stealthStatus: StealthStatus
)

enum class FixPipelineStepStatus {
    PENDING,
    RUNNING,
    SUCCESS,
    SKIPPED,
    WARNING,
    FAILED
}

data class FixStepItem(
    val id: String,
    val title: String,
    val detail: String = "",
    val status: FixPipelineStepStatus = FixPipelineStepStatus.PENDING
)

data class FixPipelineState(
    val isRunning: Boolean = false,
    val progress: Float = 0f,
    val currentMessage: String = "",
    val steps: List<FixStepItem> = emptyList(),
    val completedSuccessfully: Boolean = false,
    val errorMessage: String? = null
)

enum class AutoCheckAction {
    OPEN_GOOGLE_BASIC,
    OPEN_BATTERY_OPTIMIZATION,
    OPEN_AUTOSTART,
    RUN_FIX,
    OPEN_NOTI_SETTINGS
}

data class AutoCheckItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val isPassed: Boolean,
    val actionLabel: String? = null,
    val actionType: AutoCheckAction? = null
)

data class InAppDiagnosticResult(
    val checkedAtMillis: Long? = null,
    val isChecking: Boolean = false,
    val fcmServerReachable: Boolean? = null,
    val fcmLatencyMs: Long? = null,
    val networkTypeLabel: String = "Chưa kiểm tra",
    val summaryMessage: String = "Nhấn 'Chạy chẩn đoán ngay trong app' để kiểm tra kết nối máy chủ thông báo Google (FCM)."
)
