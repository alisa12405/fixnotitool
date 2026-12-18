package com.hangn05.fixximitool.data.adb

import android.content.Context
import com.hangn05.fixximitool.domain.model.ShellResult
import com.hangn05.fixximitool.domain.util.LocaleTagValidator
import com.hangn05.fixximitool.domain.util.MilletListParser
import com.hangn05.fixximitool.domain.util.MtzThemeInspector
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
import java.io.InputStream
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
        val rUid10008 = runAllowlistedCommand("cmd appops set --uid $pkg 10008 allow")
        val rPkg10008 = runAllowlistedCommand("cmd appops set $pkg 10008 allow")
        // Secondary background launch (10022), lockscreen display (10020), background pop-up (10021)
        runAllowlistedCommand("cmd appops set $pkg 10022 allow")
        runAllowlistedCommand("cmd appops set $pkg 10020 allow")
        runAllowlistedCommand("cmd appops set $pkg 10021 allow")
        return ShellResult(
            exitSuccess = rPkg10008.exitSuccess || rUid10008.exitSuccess,
            output = listOf(rUid10008.output, rPkg10008.output).filter { it.isNotBlank() }.joinToString("\n"),
            error = rPkg10008.error ?: rUid10008.error,
            isSecurityException = rPkg10008.isSecurityException || rUid10008.isSecurityException
        )
    }

    suspend fun isAutostart10008Allowed(packageName: String): Boolean {
        val pkg = PackageNameValidator.requireValid(packageName)
        val res10008 = runAllowlistedCommand("cmd appops get $pkg 10008")
        if (!res10008.exitSuccess) return false
        val out10008 = res10008.output.lowercase()
        val ok10008 = out10008.contains("allow") && !out10008.contains("ignore") && !out10008.contains("deny")
        if (!ok10008) return false

        val res10022 = runAllowlistedCommand("cmd appops get $pkg 10022")
        val out10022 = res10022.output.lowercase()
        return !res10022.exitSuccess || (!out10022.contains("ignore") && !out10022.contains("deny"))
    }

    suspend fun areNotificationsAllowed(packageName: String): Boolean {
        val pkg = PackageNameValidator.requireValid(packageName)
        val res = runAllowlistedCommand("cmd appops get $pkg POST_NOTIFICATION")
        if (!res.exitSuccess) return false
        val out = res.output.lowercase()
        return out.contains("allow") && !out.contains("ignore") && !out.contains("deny")
    }

    suspend fun enableAppNotifications(packageName: String): ShellResult {
        val pkg = PackageNameValidator.requireValid(packageName)
        // Best-effort runtime permission grant on Android 13+ (some legacy apps may not declare it)
        val grantRes = runAllowlistedCommand("pm grant $pkg android.permission.POST_NOTIFICATIONS")
        val uidRes = runAllowlistedCommand("cmd appops set --uid $pkg POST_NOTIFICATION allow")
        val pkgRes = runAllowlistedCommand("cmd appops set $pkg POST_NOTIFICATION allow")
        return ShellResult(
            exitSuccess = uidRes.exitSuccess && pkgRes.exitSuccess,
            output = listOf(grantRes.output, uidRes.output, pkgRes.output).filter { it.isNotBlank() }.joinToString("\n"),
            error = uidRes.error ?: pkgRes.error,
            isSecurityException = grantRes.isSecurityException || uidRes.isSecurityException || pkgRes.isSecurityException
        )
    }

    suspend fun getPid(packageName: String): ShellResult {
        val pkg = PackageNameValidator.requireValid(packageName)
        return runAllowlistedCommand("pidof $pkg")
    }

    suspend fun areBackgroundAppOpsAllowed(packageName: String): Boolean {
        val pkg = PackageNameValidator.requireValid(packageName)
        val res = runAllowlistedCommand("cmd appops get $pkg")
        if (!res.exitSuccess) return false
        val lines = res.output.lines()
        val requiredOps = listOf("WAKE_LOCK", "RUN_ANY_IN_BACKGROUND", "RUN_IN_BACKGROUND", "START_FOREGROUND")
        return requiredOps.all { op ->
            val opLine = lines.firstOrNull { it.contains(op, ignoreCase = true) } ?: return@all false
            val lower = opLine.lowercase()
            lower.contains("allow") && !lower.contains("ignore") && !lower.contains("deny")
        }
    }

    suspend fun getSystemLocales(): ShellResult {
        val res = runAllowlistedCommand("settings get system system_locales")
        val cleaned = if (res.output.trim().equals("null", ignoreCase = true)) "" else res.output.trim()
        return res.copy(output = cleaned)
    }

    suspend fun putSystemLocales(localesTag: String): ShellResult {
        val valid = LocaleTagValidator.requireValid(localesTag)
        return runAllowlistedCommand("settings put system system_locales \"$valid\"")
    }

    suspend fun deleteSystemLocales(): ShellResult =
        runAllowlistedCommand("settings delete system system_locales")

    suspend fun getAppLocales(packageName: String): ShellResult {
        val pkg = PackageNameValidator.requireValid(packageName)
        return runAllowlistedCommand("cmd locale get-app-locales $pkg --user current")
    }

    suspend fun setAppLocales(packageName: String, localeTag: String): ShellResult {
        val pkg = PackageNameValidator.requireValid(packageName)
        return if (localeTag.isBlank()) {
            runAllowlistedCommand("cmd locale set-app-locales $pkg --user current --locales \"\"")
        } else {
            val valid = LocaleTagValidator.requireValid(localeTag)
            runAllowlistedCommand("cmd locale set-app-locales $pkg --user current --locales \"$valid\"")
        }
    }

    suspend fun forceStopPackage(packageName: String): ShellResult {
        val pkg = PackageNameValidator.requireValid(packageName)
        return runAllowlistedCommand("am force-stop $pkg")
    }

    suspend fun uninstallArabicTargetForUser0(packageName: String, keepData: Boolean = true): ShellResult {
        val pkg = requireAllowedArabicFixPackage(packageName)
        val flag = if (keepData) "-k " else ""
        return runAllowlistedCommand("pm uninstall $flag--user 0 $pkg")
    }

    suspend fun restoreArabicTargetSystemPackage(packageName: String): ShellResult {
        val pkg = requireAllowedArabicFixPackage(packageName)
        return runAllowlistedCommand("cmd package install-existing $pkg")
    }

    suspend fun getStagedThemeFileSize(sanitizedFileName: String): Long? {
        require(MtzThemeInspector.isSafeFileName(sanitizedFileName)) {
            "Tên file theme không hợp lệ: $sanitizedFileName"
        }
        val res = runAllowlistedCommand(
            "stat -c %s \"/sdcard/MIUI/theme/$sanitizedFileName\" 2>/dev/null || wc -c < \"/sdcard/MIUI/theme/$sanitizedFileName\" 2>/dev/null"
        )
        if (!res.exitSuccess) return null
        return res.output.trim().lineSequence().firstOrNull()?.trim()?.toLongOrNull()?.takeIf { it > 0L }
    }

    suspend fun getThemeManagerContentFileSize(localId: String): Long? {
        if (!Regex(UUID_REGEX).matches(localId)) return null
        val path = "$THEME_MANAGER_DATA_DIR/content/theme/$localId.mrc"
        val res = runAllowlistedCommand("stat -c %s \"$path\" 2>/dev/null || wc -c < \"$path\" 2>/dev/null")
        if (!res.exitSuccess) return null
        return res.output.trim().lineSequence().firstOrNull()?.trim()?.toLongOrNull()?.takeIf { it > 0L }
    }

    suspend fun isThemeManagerMetaPresent(localId: String): Boolean {
        if (!Regex(UUID_REGEX).matches(localId)) return false
        val path = "$THEME_MANAGER_DATA_DIR/meta/theme/$localId.mrm"
        val res = runAllowlistedCommand("stat -c %s \"$path\" 2>/dev/null || wc -c < \"$path\" 2>/dev/null")
        val size = res.output.trim().lineSequence().firstOrNull()?.trim()?.toLongOrNull() ?: 0L
        return res.exitSuccess && size > 20L
    }

    suspend fun streamFileToThemeManagerData(
        inputStream: InputStream,
        sizeBytes: Long,
        relativePath: String
    ): ShellResult {
        val allowed = ALLOWED_THEME_DATA_REL_PATTERNS.any { it.matches(relativePath) }
        if (!allowed) {
            return ShellResult(
                exitSuccess = false,
                output = "",
                error = "Đường dẫn theme .data không hợp lệ: $relativePath"
            )
        }
        val cleanRel = relativePath.trimStart('/')
        val fullPath = "$THEME_MANAGER_DATA_DIR/$cleanRel"
        val remoteDir = fullPath.substringBeforeLast('/')
        return streamExactFileToPath(inputStream, sizeBytes, remoteDir, fullPath)
    }

    suspend fun installApkStream(inputStream: InputStream, sizeBytes: Long): ShellResult =
        withContext(Dispatchers.IO) {
            if (sizeBytes <= 0L) {
                return@withContext ShellResult(
                    exitSuccess = false,
                    output = "",
                    error = "Kích thước file APK không hợp lệ ($sizeBytes)."
                )
            }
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
                        val stream = adbManager.openStream("exec:pm install -r -d -S $sizeBytes")
                        val timeoutJob = launch {
                            delay(60_000L)
                            runCatching { stream.close() }
                        }
                        try {
                            stream.openOutputStream().let { out ->
                                copyExactBytes(inputStream, out, sizeBytes)
                                out.flush()
                            }
                            val reader = BufferedReader(InputStreamReader(stream.openInputStream()))
                            val lines = mutableListOf<String>()
                            while (true) {
                                val line = reader.readLine() ?: break
                                lines.add(line)
                                if (line.contains("Success", ignoreCase = true) ||
                                    line.contains("Failure", ignoreCase = true)
                                ) {
                                    break
                                }
                            }
                            val output = lines.joinToString("\n").trim()
                            val success = output.contains("Success", ignoreCase = true)
                            ShellResult(
                                exitSuccess = success,
                                output = output,
                                error = if (success) null else output.ifBlank { "Không nhận được phản hồi cài đặt APK." },
                                isSecurityException = output.contains("SecurityException", ignoreCase = true)
                            )
                        } finally {
                            timeoutJob.cancel()
                            runCatching { stream.close() }
                        }
                    }
                }.getOrElse { throwable ->
                    ShellResult(
                        exitSuccess = false,
                        output = "",
                        error = throwable.message ?: throwable.javaClass.simpleName
                    )
                }
            }
        }

    suspend fun stageMtzToMiuiThemeDir(
        inputStream: InputStream,
        sizeBytes: Long,
        sanitizedFileName: String
    ): ShellResult {
        if (!MtzThemeInspector.isSafeFileName(sanitizedFileName)) {
            return ShellResult(
                exitSuccess = false,
                output = "",
                error = "Tên tệp .mtz không hợp lệ: $sanitizedFileName"
            )
        }
        val remoteDir = "/sdcard/MIUI/theme"
        val fullPath = "$remoteDir/$sanitizedFileName"
        val streamResult = streamExactFileToPath(inputStream, sizeBytes, remoteDir, fullPath)
        if (!streamResult.exitSuccess) return streamResult

        val remoteSize = getStagedThemeFileSize(sanitizedFileName)
        return if (remoteSize == sizeBytes) {
            ShellResult(exitSuccess = true, output = fullPath)
        } else {
            ShellResult(
                exitSuccess = false,
                output = streamResult.output,
                error = "Đã ghi sang $fullPath nhưng kích thước chưa khớp ($remoteSize / $sizeBytes)."
            )
        }
    }

    private suspend fun streamExactFileToPath(
        inputStream: InputStream,
        sizeBytes: Long,
        remoteDir: String,
        fullRemotePath: String
    ): ShellResult = withContext(Dispatchers.IO) {
        if (sizeBytes <= 0L) {
            return@withContext ShellResult(
                exitSuccess = false,
                output = "",
                error = "Kích thước tệp truyền qua ADB không hợp lệ ($sizeBytes)."
            )
        }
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
                    val remoteCmd = "exec:sh -c 'mkdir -p \"$remoteDir\" && head -c $sizeBytes > \"$fullRemotePath\" && echo ${marker}0'"
                    val stream = adbManager.openStream(remoteCmd)
                    val timeoutJob = launch {
                        delay(30_000L)
                        runCatching { stream.close() }
                    }
                    try {
                        stream.openOutputStream().let { out ->
                            copyExactBytes(inputStream, out, sizeBytes)
                            out.flush()
                        }
                        val reader = BufferedReader(InputStreamReader(stream.openInputStream()))
                        val lines = mutableListOf<String>()
                        while (true) {
                            val line = reader.readLine() ?: break
                            lines.add(line)
                            if (line.contains(marker)) break
                        }
                        val cleanOut = lines.filterNot { it.contains(marker) }.joinToString("\n").trim()
                        val markerOk = lines.any { it.contains(marker) }
                        ShellResult(
                            exitSuccess = markerOk,
                            output = cleanOut,
                            error = if (markerOk) null else cleanOut.ifBlank { "Lỗi chép tệp qua ADB stream." }
                        )
                    } finally {
                        timeoutJob.cancel()
                        runCatching { stream.close() }
                    }
                }
            }.getOrElse { throwable ->
                ShellResult(
                    exitSuccess = false,
                    output = "",
                    error = throwable.message ?: throwable.javaClass.simpleName
                )
            }
        }
    }

    private fun copyExactBytes(source: InputStream, dest: java.io.OutputStream, totalBytes: Long) {
        val buffer = ByteArray(32 * 1024)
        var remaining = totalBytes
        while (remaining > 0L) {
            val toRead = minOf(buffer.size.toLong(), remaining).toInt()
            val read = source.read(buffer, 0, toRead)
            if (read <= 0) break
            dest.write(buffer, 0, read)
            remaining -= read
        }
        if (remaining != 0L) {
            throw IllegalStateException("Nguồn stream kết thúc sớm (còn thiếu $remaining bytes).")
        }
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
        private const val THEME_MANAGER_DATA_DIR =
            "/sdcard/Android/data/com.android.thememanager/files/MIUI/theme/.data"
        private const val UUID_REGEX = "^[a-f0-9-]{36}$"

        private val ALLOWED_THEME_DATA_REL_PATTERNS = listOf(
            Regex("^content/theme/[a-f0-9-]{36}\\.mrc$"),
            Regex("^meta/theme/[a-f0-9-]{36}\\.mrm$"),
            Regex("^preview/theme/[a-f0-9-]{36}/preview_[a-z0-9_]+\\.(jpg|png)$")
        )

        val ALLOWED_ARABIC_FIX_PACKAGES: Set<String> = setOf(
            "com.miui.weather2",
            "com.miui.gallery"
        )

        fun requireAllowedArabicFixPackage(packageName: String): String {
            val valid = PackageNameValidator.requireValid(packageName)
            require(ALLOWED_ARABIC_FIX_PACKAGES.contains(valid)) {
                "Từ chối thao tác gỡ/khôi phục vì gói '$valid' không thuộc danh sách cho phép ($ALLOWED_ARABIC_FIX_PACKAGES)."
            }
            return valid
        }

        fun parseAppLocalesOutput(rawOutput: String): String? {
            val trimmed = rawOutput.trim()
            if (trimmed.isBlank()) return null
            val bracketContent = Regex("\\[(.*?)\\]").find(trimmed)?.groupValues?.getOrNull(1)?.trim()
            if (bracketContent != null) {
                return bracketContent.takeIf { it.isNotEmpty() && !it.equals("null", ignoreCase = true) }
            }
            if (trimmed.equals("[]", ignoreCase = true) || trimmed.equals("null", ignoreCase = true)) {
                return null
            }
            return trimmed.takeIf { LocaleTagValidator.isValid(it) }
        }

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
