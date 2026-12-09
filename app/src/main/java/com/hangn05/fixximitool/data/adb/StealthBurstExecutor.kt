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
    fun isWifiConnected(): Boolean
    fun isSensitiveAppInForeground(sensitivePackages: Set<String>): Boolean
    fun tryDirectMilletWrite(mergedCsv: String): Boolean
    fun readDirectMilletValue(): String?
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
            Settings.Global.putInt(cr, "adb_wifi_enabled", if (adbWifi) 1 else 0)
            Settings.Global.putInt(cr, Settings.Global.ADB_ENABLED, if (adb) 1 else 0)
            Settings.Global.putInt(cr, "development_settings_enabled", if (devOptions) 1 else 0)
            true
        }.getOrDefault(false)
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

    fun enterStealthMode(): Result<StealthStatus> {
        if (!backend.hasWriteSecureSettings()) {
            return Result.failure(
                IllegalStateException("Chưa có quyền WRITE_SECURE_SETTINGS. Hãy chạy Bootstrap trước.")
            )
        }
        val written = backend.setDebugFlags(devOptions = false, adb = false, adbWifi = false)
        if (!written) {
            return Result.failure(IllegalStateException("Không thể ghi Settings.Global để tắt Debug."))
        }
        val verified = readStealthStatus()
        return if (verified.isBankingSafe) {
            Result.success(verified)
        } else {
            Result.failure(
                IllegalStateException(
                    "Đã gửi lệnh tắt nhưng cờ hệ thống chưa về 0 " +
                        "(dev=${verified.devOptionsEnabled}, adb=${verified.adbEnabled}, wifi=${verified.adbWifiEnabled})."
                )
            )
        }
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
                runCatching { disconnectLocalAdb() }
                backend.setDebugFlags(devOptions = false, adb = false, adbWifi = false)
            }
        }
    }
}
