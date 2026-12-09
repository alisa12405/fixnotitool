package com.hangn05.fixximitool.data.adb

import android.content.Context
import com.hangn05.fixximitool.domain.model.ShellResult
import com.hangn05.fixximitool.domain.util.MilletListParser
import com.hangn05.fixximitool.domain.util.PackageNameValidator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.BufferedReader
import java.io.InputStreamReader

/**
 * Allowlist-only privileged command executor running over embedded Local Wireless ADB (UID 2000).
 * Never exposes arbitrary raw shell execution to upper layers.
 */
class LocalAdbShellEngine(
    private val context: Context,
    private val adbManager: FixXimiAdbManager
) {
    private val mutex = Mutex()

    fun isConnected(): Boolean = runCatching { adbManager.isConnected }.getOrDefault(false)

    fun isBusy(): Boolean = mutex.isLocked

    suspend fun pair(host: String, pairingPort: Int, pairingCode: String): Boolean =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                withTimeout(15_000L) {
                    adbManager.pair(host, pairingPort, pairingCode)
                }
            }
        }

    suspend fun connectTlsAuto(timeoutMs: Long = 6_000L): Boolean =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                if (adbManager.isConnected) return@withLock true
                runCatching {
                    adbManager.connectTls(context, timeoutMs)
                }.getOrDefault(false)
            }
        }

    suspend fun connectDirect(host: String, port: Int): Boolean =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                if (adbManager.isConnected) return@withLock true
                runCatching {
                    adbManager.connect(host, port)
                }.getOrDefault(false)
            }
        }

    suspend fun disconnect() = withContext(Dispatchers.IO) {
        mutex.withLock {
            runCatching { adbManager.disconnect() }
        }
    }

    suspend fun grantSelfPermissions(selfPackage: String): ShellResult {
        val pkg = PackageNameValidator.requireValid(selfPackage)
        val r1 = runAllowlistedCommand(
            "pm grant $pkg android.permission.WRITE_SECURE_SETTINGS"
        )
        val r2 = runAllowlistedCommand(
            "pm grant $pkg android.permission.DUMP"
        )
        return ShellResult(
            exitSuccess = r1.exitSuccess && r2.exitSuccess,
            output = listOf(r1.output, r2.output).filter { it.isNotBlank() }.joinToString("\n"),
            error = r1.error ?: r2.error,
            isSecurityException = r1.isSecurityException || r2.isSecurityException
        )
    }

    suspend fun getMilletWhitelist(): ShellResult =
        runAllowlistedCommand("settings get system MILLET_NO_RESTRICT_APP")

    suspend fun putMilletWhitelist(csvPackages: String): ShellResult {
        val valid = PackageNameValidator.filterValid(csvPackages.split(","))
        val sanitized = valid.joinToString(",")
        return runAllowlistedCommand("settings put system MILLET_NO_RESTRICT_APP \"$sanitized\"")
    }

    suspend fun getDeviceIdleWhitelist(): ShellResult =
        runAllowlistedCommand("dumpsys deviceidle whitelist")

    suspend fun addDeviceIdleWhitelist(packageName: String): ShellResult {
        val pkg = PackageNameValidator.requireValid(packageName)
        return runAllowlistedCommand("dumpsys deviceidle whitelist +$pkg")
    }

    suspend fun removeDeviceIdleWhitelist(packageName: String): ShellResult {
        val pkg = PackageNameValidator.requireValid(packageName)
        return runAllowlistedCommand("dumpsys deviceidle whitelist -$pkg")
    }

    suspend fun getStandbyBucket(packageName: String): ShellResult {
        val pkg = PackageNameValidator.requireValid(packageName)
        return runAllowlistedCommand("am get-standby-bucket $pkg")
    }

    suspend fun setStandbyBucketActive(packageName: String): ShellResult {
        val pkg = PackageNameValidator.requireValid(packageName)
        return runAllowlistedCommand("am set-standby-bucket $pkg active")
    }

    suspend fun allowBackgroundAppOps(packageName: String): ShellResult {
        val pkg = PackageNameValidator.requireValid(packageName)
        val ops = listOf("WAKE_LOCK", "RUN_ANY_IN_BACKGROUND", "RUN_IN_BACKGROUND", "START_FOREGROUND")
        val results = ops.map { op ->
            runAllowlistedCommand("cmd appops set $pkg $op allow")
        }
        val firstError = results.firstOrNull { !it.exitSuccess }
        return ShellResult(
            exitSuccess = results.all { it.exitSuccess },
            output = results.joinToString("\n") { it.output }.trim(),
            error = firstError?.error,
            isSecurityException = results.any { it.isSecurityException }
        )
    }

    suspend fun probeAndAllowMiuiAutostart10008(packageName: String): ShellResult {
        val pkg = PackageNameValidator.requireValid(packageName)
        return runAllowlistedCommand("cmd appops set $pkg 10008 allow")
    }

    suspend fun isAutostart10008Allowed(packageName: String): Boolean {
        val pkg = PackageNameValidator.requireValid(packageName)
        val res = runAllowlistedCommand("cmd appops get $pkg 10008")
        if (!res.exitSuccess) return false
        val out = res.output.lowercase()
        return out.contains("allow") && !out.contains("ignore") && !out.contains("deny")
    }

    suspend fun getPid(packageName: String): ShellResult {
        val pkg = PackageNameValidator.requireValid(packageName)
        return runAllowlistedCommand("pidof $pkg")
    }

    private suspend fun runAllowlistedCommand(command: String): ShellResult =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                if (!isConnected()) {
                    return@withLock ShellResult(
                        exitSuccess = false,
                        output = "",
                        error = "Local ADB chưa kết nối."
                    )
                }
                runCatching {
                    coroutineScope {
                        val marker = "__FIXXIMI_RC__"
                        val wrapped = "$command 2>&1; echo \"$marker\$?\""
                        val stream = adbManager.openStream("shell:$wrapped")
                        val timeoutJob = launch {
                            delay(5_000L)
                            runCatching { stream.close() }
                        }
                        try {
                            val reader = BufferedReader(InputStreamReader(stream.openInputStream()))
                            val lines = mutableListOf<String>()
                            while (true) {
                                val line = reader.readLine() ?: break
                                lines.add(line)
                                if (line.contains(marker)) break
                            }
                            val markerLine = lines.lastOrNull { it.contains(marker) }
                            val exitCode = markerLine
                                ?.substringAfter(marker)
                                ?.trim()
                                ?.toIntOrNull()
                                ?: 0
                            val cleanOut = lines
                                .filterNot { it.contains(marker) }
                                .joinToString("\n")
                                .trim()
                            val isSec = cleanOut.contains("SecurityException", ignoreCase = true) ||
                                cleanOut.contains("Permission denial", ignoreCase = true) ||
                                (cleanOut.contains("WRITE_SECURE_SETTINGS", ignoreCase = true) && exitCode != 0)
                            ShellResult(
                                exitSuccess = exitCode == 0 && !isSec,
                                output = cleanOut,
                                error = if (exitCode != 0 || isSec) cleanOut.ifBlank { "Exit code $exitCode" } else null,
                                isSecurityException = isSec
                            )
                        } finally {
                            timeoutJob.cancel()
                            runCatching { stream.close() }
                        }
                    }
                }.getOrElse { throwable ->
                    val msg = throwable.message ?: throwable.javaClass.simpleName
                    ShellResult(
                        exitSuccess = false,
                        output = "",
                        error = msg,
                        isSecurityException = msg.contains("SecurityException", ignoreCase = true)
                    )
                }
            }
        }

    companion object {
        fun parseDeviceIdleWhitelist(rawOutput: String): Set<String> {
            val result = linkedSetOf<String>()
            rawOutput.lineSequence().forEach { line ->
                val parts = line.split(",")
                if (parts.size >= 2) {
                    val pkg = parts[1].trim()
                    if (PackageNameValidator.isValid(pkg)) {
                        result.add(pkg)
                    }
                } else {
                    MilletListParser.parse(line).forEach { result.add(it) }
                }
            }
            return result
        }
    }
}
