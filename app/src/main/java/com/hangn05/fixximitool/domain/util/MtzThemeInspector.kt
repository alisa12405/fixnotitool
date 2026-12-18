package com.hangn05.fixximitool.domain.util

import com.hangn05.fixximitool.domain.model.MtzSourceType
import com.hangn05.fixximitool.domain.model.MtzThemeMetadata
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.util.zip.ZipInputStream

/**
 * Pure-Kotlin streaming inspector for HyperOS/MIUI `.mtz` theme archives.
 * Reads directly from ZipInputStream in memory without extracting to disk (immune to Zip Slip).
 */
object MtzThemeInspector {

    private const val MAX_DESCRIPTION_XML_BYTES = 256 * 1024
    private const val SAFE_FILE_NAME_REGEX = "^[a-zA-Z0-9._-]{1,80}\\.mtz$"

    private val KNOWN_MODULE_LABELS = linkedMapOf(
        "framework-res" to "Hệ thống (framework-res)",
        "com.android.settings" to "Cài đặt",
        "com.android.systemui" to "Thanh trạng thái / SystemUI",
        "com.miui.home" to "Màn hình chính",
        "miuisystem" to "MIUI System",
        "com.miui.securitycenter" to "Bảo mật",
        "com.android.contacts" to "Danh bạ",
        "com.android.mms" to "Tin nhắn",
        "icons" to "Biểu tượng (Icons)"
    )

    fun sanitizeFileName(rawName: String): String {
        val base = rawName
            .substringAfterLast('/')
            .substringAfterLast('\\')
            .trim()
        val withoutExt = if (base.endsWith(".mtz", ignoreCase = true)) {
            base.dropLast(4)
        } else {
            base
        }
        val cleaned = withoutExt
            .replace(Regex("[^a-zA-Z0-9._-]"), "_")
            .replace(Regex("_+"), "_")
            .trim('_', '.')
            .ifBlank { "hyperos_theme" }
            .take(76)
        val result = "$cleaned.mtz"
        return if (Regex(SAFE_FILE_NAME_REGEX).matches(result)) result else "hyperos_theme.mtz"
    }

    fun isSafeFileName(fileName: String): Boolean = Regex(SAFE_FILE_NAME_REGEX).matches(fileName)

    fun inspect(
        inputStream: InputStream,
        sourceType: MtzSourceType,
        sourceRef: String,
        fileName: String,
        sizeBytes: Long
    ): MtzThemeMetadata {
        val sanitizedName = sanitizeFileName(fileName)
        var entryCount = 0
        var descriptionXml: String? = null
        val detectedModules = linkedSetOf<String>()
        var measuredSize = sizeBytes

        val result = runCatching {
            var totalCompressedOrRead = 0L
            ZipInputStream(inputStream).use { zis ->
                while (true) {
                    val entry = zis.nextEntry ?: break
                    val name = entry.name ?: ""
                    // Ignore unsafe zip-slip paths defensively
                    if (name.contains("..") || name.startsWith("/") || name.startsWith("\\")) {
                        zis.closeEntry()
                        continue
                    }
                    entryCount++
                    val normalized = name.trimStart('/').lowercase()
                    val topLevel = normalized.substringBefore('/')

                    KNOWN_MODULE_LABELS.forEach { (key, label) ->
                        if (topLevel == key || normalized == key || normalized.startsWith("$key/")) {
                            detectedModules.add(label)
                        }
                    }

                    if (!entry.isDirectory && normalized == "description.xml" && descriptionXml == null) {
                        descriptionXml = readLimitedUtf8(zis, MAX_DESCRIPTION_XML_BYTES)
                    }

                    if (sizeBytes <= 0L && entry.size > 0L) {
                        totalCompressedOrRead += entry.size
                    }
                    zis.closeEntry()
                }
            }
            if (measuredSize <= 0L && totalCompressedOrRead > 0L) {
                measuredSize = totalCompressedOrRead
            }
        }

        if (result.isFailure) {
            return MtzThemeMetadata(
                sourceType = sourceType,
                sourceRef = sourceRef,
                fileName = fileName,
                sanitizedFileName = sanitizedName,
                title = fileName.substringBeforeLast('.').ifBlank { "Theme .mtz" },
                author = "Không rõ",
                uiVersion = "-",
                sizeBytes = measuredSize.coerceAtLeast(0L),
                detectedModules = emptyList(),
                isValid = false,
                validationMessage = "Tệp không phải định dạng nén .mtz/ZIP hợp lệ (${result.exceptionOrNull()?.message ?: "lỗi đọc"})."
            )
        }

        if (entryCount == 0) {
            return MtzThemeMetadata(
                sourceType = sourceType,
                sourceRef = sourceRef,
                fileName = fileName,
                sanitizedFileName = sanitizedName,
                title = fileName.substringBeforeLast('.').ifBlank { "Theme .mtz" },
                author = "Không rõ",
                uiVersion = "-",
                sizeBytes = measuredSize.coerceAtLeast(0L),
                detectedModules = emptyList(),
                isValid = false,
                validationMessage = "File .mtz trống (không chứa dữ liệu theme)."
            )
        }

        val xml = descriptionXml
        val title = xml?.let { extractXmlTag(it, "title") }?.takeIf { it.isNotBlank() }
            ?: fileName.substringBeforeLast('.').ifBlank { "HyperOS Theme" }
        val author = xml?.let {
            extractXmlTag(it, "author") ?: extractXmlTag(it, "designer")
        }?.takeIf { it.isNotBlank() } ?: "Không rõ"
        val uiVersion = xml?.let {
            extractXmlTag(it, "uiVersion") ?: extractXmlTag(it, "version")
        }?.takeIf { it.isNotBlank() } ?: "HyperOS / MIUI"

        val hasDescription = !xml.isNullOrBlank()
        val hasThemeContent = hasDescription || detectedModules.isNotEmpty()
        val validationMsg = when {
            !hasThemeContent -> "Không thấy description.xml hoặc module theme chuẩn bên trong tệp."
            !hasDescription -> "Thiếu description.xml chuẩn, vẫn có thể thử đẩy sang Theme Manager."
            else -> null
        }

        return MtzThemeMetadata(
            sourceType = sourceType,
            sourceRef = sourceRef,
            fileName = fileName,
            sanitizedFileName = sanitizedName,
            title = title,
            author = author,
            uiVersion = uiVersion,
            sizeBytes = measuredSize.coerceAtLeast(0L),
            detectedModules = detectedModules.toList(),
            isValid = hasThemeContent,
            validationMessage = validationMsg
        )
    }

    private fun readLimitedUtf8(input: InputStream, maxBytes: Int): String {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(4096)
        var remaining = maxBytes
        while (remaining > 0) {
            val read = input.read(buffer, 0, minOf(buffer.size, remaining))
            if (read <= 0) break
            out.write(buffer, 0, read)
            remaining -= read
        }
        return out.toString(Charsets.UTF_8.name())
    }

    private fun extractXmlTag(xml: String, tagName: String): String? {
        val regex = Regex(
            "<$tagName\\b[^>]*>(.*?)</$tagName>",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
        )
        val raw = regex.find(xml)?.groupValues?.getOrNull(1)?.trim() ?: return null
        return raw
            .removePrefix("<![CDATA[")
            .removeSuffix("]]>")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&apos;", "'")
            .trim()
    }
}
