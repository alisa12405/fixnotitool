package com.hangn05.fixximitool.data.adb

import android.Manifest
import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.PowerManager
import android.os.Process
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.hangn05.fixximitool.domain.model.StealthStatus
import com.hangn05.fixximitool.domain.util.MilletListParser
import kotlinx.coroutines.delay

interface DebugFlagBackend {
    fun isDevOptionsEnabled(): Boolean
    fun isAdbEnabled(): Boolean
    fun isAdbWifiEnabled(): Boolean
    fun hasWriteSecureSettings(): Boolean
    fun hasDumpPermission(): Boolean
    fun setDebugFlags(devOptions: Boolean, adb: Boolean, adbWifi: Boolean): Boolean
    fun disableAllDebuggingFlags(): Boolean
    fun disableDeveloperOptions(): Boolean
    fun areExtraDebuggingFlagsClean(): Boolean = true
    fun isWifiConnected(): Boolean
    fun isSensitiveAppInForeground(sensitivePackages: Set<String>): Boolean
    fun tryDirectMilletWrite(mergedCsv: String): Boolean
    fun readDirectMilletValue(): String?
    fun readDirectSystemLocales(): String? = null
}

class AndroidDebugFlagBackend(private val context: Context) : DebugFlagBackend {

    override fun isDevOptionsEnabled(): Boolean =
        Settings.Global.getInt(context.contentResolver, "development_settings_enabled", 0) == 1

    override fun isAdbEnabled(): Boolean =
        Settings.Global.getInt(context.contentResolver, Settings.Global.ADB_ENABLED, 0) == 1

    override fun isAdbWifiEnabled(): Boolean =
        Settings.Global.getInt(context.contentResolver, "adb_wifi_enabled", 0) == 1

    override fun hasWriteSecureSettings(): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.WRITE_SECURE_SETTINGS
        ) == PackageManager.PERMISSION_GRANTED

    override fun hasDumpPermission(): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.DUMP
        ) == PackageManager.PERMISSION_GRANTED

    override fun setDebugFlags(devOptions: Boolean, adb: Boolean, adbWifi: Boolean): Boolean {
        if (!hasWriteSecureSettings()) return false
        return runCatching {
            val cr = context.contentResolver
            if (devOptions) {
                // Enable Developer Options first so AdbService accepts adb_wifi_enabled = 1
                Settings.Global.putInt(cr, "development_settings_enabled", 1)
                Settings.Global.putInt(cr, Settings.Global.ADB_ENABLED, if (adb) 1 else 0)
                Settings.Global.putInt(cr, "adb_wifi_enabled", if (adbWifi) 1 else 0)
            } else {
                Settings.Global.putInt(cr, "adb_wifi_enabled", if (adbWifi) 1 else 0)
                Settings.Global.putInt(cr, Settings.Global.ADB_ENABLED, if (adb) 1 else 0)
                Settings.Global.putInt(cr, "development_settings_enabled", 0)
            }
            true
        }.getOrDefault(false)
    }

    override fun disableAllDebuggingFlags(): Boolean {
        if (!hasWriteSecureSettings()) return false
        val coreOk = runCatching {
            val cr = context.contentResolver
            Settings.Global.putInt(cr, "adb_wifi_enabled", 0)
            Settings.Global.putInt(cr, Settings.Global.ADB_ENABLED, 0)
            true
        }.getOrDefault(false)
        if (!coreOk) return false

        // Best-effort clear auxiliary debugging switches before hiding Developer Options
        runCatching {
            val cr = context.contentResolver
            Settings.Global.putInt(cr, "wait_for_debugger", 0)
            Settings.Global.putString(cr, "debug_app", null)
            Settings.Global.putInt(cr, "debug_view_attributes", 0)
            Settings.Global.putInt(cr, "enable_gpu_debug_layers", 0)
            Settings.Global.putInt(cr, "bugreport_in_power_menu", 0)
            Settings.Global.putInt(cr, "adb_notification_shown", 0)
        }
        runCatching {
            Settings.Secure.putInt(context.contentResolver, "mock_location", 0)
        }
        return true
    }

    override fun disableDeveloperOptions(): Boolean {
        if (!hasWriteSecureSettings()) return false
        return runCatching {
            Settings.Global.putInt(context.contentResolver, "development_settings_enabled", 0)
            true
        }.getOrDefault(false)
    }

    override fun areExtraDebuggingFlagsClean(): Boolean {
        val cr = context.contentResolver
        val waitDbg = runCatching {
            Settings.Global.getInt(cr, "wait_for_debugger", 0)
        }.getOrDefault(0) == 0
        val debugAppRaw = runCatching {
            Settings.Global.getString(cr, "debug_app")
        }.getOrNull()?.trim()
        val debugAppClean = debugAppRaw.isNullOrEmpty() || debugAppRaw.equals("null", ignoreCase = true)
        val viewAttrs = runCatching {
            Settings.Global.getInt(cr, "debug_view_attributes", 0)
        }.getOrDefault(0) == 0
        val gpuLayers = runCatching {
            Settings.Global.getInt(cr, "enable_gpu_debug_layers", 0)
        }.getOrDefault(0) == 0
        val mockLocation = runCatching {
            Settings.Secure.getInt(cr, "mock_location", 0)
        }.getOrDefault(0) == 0
        return waitDbg && debugAppClean && viewAttrs && gpuLayers && mockLocation
    }

    override fun isWifiConnected(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
    }

    override fun isSensitiveAppInForeground(sensitivePackages: Set<String>): Boolean {
        if (sensitivePackages.isEmpty()) return false
        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        if (!pm.isInteractive) return false // Screen off -> safe

        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = appOps.unsafeCheckOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            Process.myUid(),
            context.packageName
        )
        if (mode != AppOpsManager.MODE_ALLOWED) return false

        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val now = System.currentTimeMillis()
        val stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, now - 60_000L, now)
        val latestPkg = stats?.maxByOrNull { it.lastTimeUsed }?.packageName
        return latestPkg != null && sensitivePackages.contains(latestPkg)
    }

    override fun tryDirectMilletWrite(mergedCsv: String): Boolean {
        return runCatching {
            val cr = context.contentResolver
            val ok = Settings.System.putString(cr, "MILLET_NO_RESTRICT_APP", mergedCsv)
            if (!ok) return false
            val verify = Settings.System.getString(cr, "MILLET_NO_RESTRICT_APP")
            MilletListParser.containsAll(verify, MilletListParser.parse(mergedCsv))
        }.getOrDefault(false)
    }

    override fun readDirectMilletValue(): String? = runCatching {
        Settings.System.getString(context.contentResolver, "MILLET_NO_RESTRICT_APP")
    }.getOrNull()

    override fun readDirectSystemLocales(): String? = runCatching {
        Settings.System.getString(context.contentResolver, "system_locales")
    }.getOrNull()
}

/**
 * Manages Banking/VNeID Stealth Mode and 2-Tier Non-Root Recovery (Fast Path + Ephemeral Stealth Burst).
 */
class StealthBurstExecutor(
    private val backend: DebugFlagBackend,
    private val hasStoredKeys: () -> Boolean,
    private val connectLocalAdb: suspend () -> Boolean,
    private val disconnectLocalAdb: suspend () -> Unit
) {

    fun readStealthStatus(): StealthStatus = StealthStatus(
        devOptionsEnabled = backend.isDevOptionsEnabled(),
        adbEnabled = backend.isAdbEnabled(),
        adbWifiEnabled = backend.isAdbWifiEnabled(),
        hasWriteSecureSettings = backend.hasWriteSecureSettings(),
        hasDumpPermission = backend.hasDumpPermission(),
        isTlsKeyStored = hasStoredKeys()
    )

    fun isFullyBankingSafe(): Boolean =
        readStealthStatus().isBankingSafe && backend.areExtraDebuggingFlagsClean()

    suspend fun enterStealthMode(): Result<StealthStatus> {
        if (!backend.hasWriteSecureSettings()) {
            return Result.failure(
                IllegalStateException("Chưa có quyền WRITE_SECURE_SETTINGS. Hãy chạy Bootstrap trước.")
            )
        }
        return shutdownDebuggingThenDeveloperOptions()
    }

    private suspend fun shutdownDebuggingThenDeveloperOptions(): Result<StealthStatus> {
        repeat(2) {
            // Phase 1: Turn off ALL debugging flags first while development_settings_enabled stays untouched
            runCatching { disconnectLocalAdb() }
            if (!backend.disableAllDebuggingFlags()) {
                return Result.failure(IllegalStateException("Không thể ghi Settings.Global để tắt toàn bộ Gỡ lỗi."))
            }
            delay(250L)

            var polls = 0
            while ((backend.isAdbWifiEnabled() || backend.isAdbEnabled()) && polls < 8) {
                backend.disableAllDebuggingFlags()
                delay(200L)
                polls++
            }
            if (!backend.isAdbWifiEnabled() && !backend.isAdbEnabled()) {
                // Allow adbd / AdbService a settle window before hiding Developer Options
                delay(300L)
            }

            // Phase 2: Disable Developer Options only AFTER debugging flags are confirmed 0
            if (!backend.disableDeveloperOptions()) {
                return Result.failure(IllegalStateException("Đã tắt Gỡ lỗi nhưng không ghi được development_settings_enabled=0."))
            }
            delay(350L)

            val verified = readStealthStatus()
            if (verified.isBankingSafe) {
                return Result.success(verified)
            }
        }

        val finalStatus = readStealthStatus()
        return Result.failure(
            IllegalStateException(
                "Đã gửi lệnh tắt 2 bước nhưng cờ hệ thống chưa về 0 " +
                    "(dev=${finalStatus.devOptionsEnabled}, adb=${finalStatus.adbEnabled}, wifi=${finalStatus.adbWifiEnabled})."
            )
        )
    }

    fun tryFastPathMilletWrite(requiredPackages: Iterable<String>): Boolean {
        val current = backend.readDirectMilletValue()
        if (MilletListParser.containsAll(current, requiredPackages)) return true
        val merged = MilletListParser.merge(current, requiredPackages)
        return backend.tryDirectMilletWrite(merged)
    }

    fun canRunStealthBurst(
        bankingGuardEnabled: Boolean,
        sensitivePackages: Set<String>
    ): Pair<Boolean, String?> {
        if (!backend.hasWriteSecureSettings()) {
            return false to "Thiếu WRITE_SECURE_SETTINGS."
        }
        if (!hasStoredKeys()) {
            return false to "Chưa ghép đôi chứng chỉ TLS."
        }
        if (!backend.isWifiConnected()) {
            return false to "Đang chờ kết nối Wi-Fi để bật Wireless ADB."
        }
        if (bankingGuardEnabled && backend.isSensitiveAppInForeground(sensitivePackages)) {
            return false to "Đang mở app Ngân hàng/VNeID, tạm hoãn Stealth Burst để đảm bảo an toàn."
        }
        return true to null
    }

    /**
     * Enables temporary Wireless ADB (keeping USB debugging OFF), connects via loopback,
     * runs [action], and guarantees in finally that all 3 debug flags are turned back OFF.
     */
    suspend fun <T> executeWithStealthBurst(
        bankingGuardEnabled: Boolean,
        sensitivePackages: Set<String>,
        action: suspend () -> T
    ): Result<T> {
        val (allowed, reason) = canRunStealthBurst(bankingGuardEnabled, sensitivePackages)
        if (!allowed) {
            return Result.failure(IllegalStateException(reason ?: "Không đủ điều kiện Stealth Burst."))
        }

        val wasAlreadyBankingSafe = readStealthStatus().isBankingSafe
        var enabledTemporaryAdb = false

        return try {
            if (wasAlreadyBankingSafe || !backend.isAdbWifiEnabled()) {
                val ok = backend.setDebugFlags(devOptions = true, adb = false, adbWifi = true)
                if (!ok) {
                    return Result.failure(IllegalStateException("Không thể bật tạm Wireless Debugging."))
                }
                enabledTemporaryAdb = true
                // Allow adbd a short window to publish its mDNS TLS port
                delay(1_200L)
            }

            val connected = connectLocalAdb()
            if (!connected) {
                return Result.failure(IllegalStateException("Không kết nối được Local ADB trong Stealth Burst."))
            }

            Result.success(action())
        } catch (t: Throwable) {
            Result.failure(t)
        } finally {
            if (enabledTemporaryAdb || wasAlreadyBankingSafe) {
                shutdownDebuggingThenDeveloperOptions()
            }
        }
    }

    /**
     * Explicitly re-enables Developer Options + USB/Wireless ADB and reconnects Local ADB,
     * keeping Debug flags ON so the user can perform multiple operations until turning Stealth Mode on.
     */
    suspend fun enableDebugAndReconnect(enableUsbAdb: Boolean = true): Result<StealthStatus> {
        if (!backend.hasWriteSecureSettings()) {
            return Result.failure(
                IllegalStateException("Chưa có quyền WRITE_SECURE_SETTINGS. Cần ghép đôi 1 lần trước.")
            )
        }
        if (!hasStoredKeys()) {
            return Result.failure(
                IllegalStateException("Chưa có chứng chỉ ghép đôi TLS. Hãy kết nối bằng mã PIN ở bước 1.")
            )
        }
        if (!backend.isWifiConnected()) {
            return Result.failure(
                IllegalStateException("Cần kết nối Wi-Fi để bật lại Gỡ lỗi không dây (Wireless Debugging).")
            )
        }
        val written = backend.setDebugFlags(
            devOptions = true,
            adb = enableUsbAdb,
            adbWifi = true
        )
        if (!written) {
            return Result.failure(
                IllegalStateException("Không ghi được cờ bật lại Gỡ lỗi qua Settings.Global.")
            )
        }
        delay(1_500L)
        val connected = connectLocalAdb()
        val verified = readStealthStatus()
        return if (connected) {
            Result.success(verified)
        } else {
            Result.failure(
                IllegalStateException(
                    "Đã bật lại Gỡ lỗi (Dev=1, WiFi_ADB=${if (verified.adbWifiEnabled) "1" else "0"}) nhưng chưa tự nối được cổng ADB. Hãy nhấn 'Kết nối lại' hoặc kiểm tra Wi-Fi."
                )
            )
        }
    }
}
