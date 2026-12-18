package com.hangn05.fixximitool.domain.util

import java.util.UUID

/**
 * Generates deterministic UUIDs and HyperOS Theme Manager `.mrm` metadata JSON
 * without relying on `org.json.JSONObject`, keeping unit tests pure JVM.
 */
object HyperOsThemeMrmBuilder {

    fun deterministicLocalId(sanitizedFileName: String): String {
        return UUID.nameUUIDFromBytes(
            "fixximi-theme:$sanitizedFileName".toByteArray(Charsets.UTF_8)
        ).toString()
    }

    fun buildThemeMrmJson(
        localId: String,
        sanitizedFileName: String,
        title: String,
        author: String,
        designer: String,
        uiVersion: String,
        sizeBytes: Long,
        sha1Hex: String,
        previewFileNames: List<String>,
        updatedTimeMillis: Long = System.currentTimeMillis()
    ): String {
        val baseDir = "/storage/emulated/0/Android/data/com.android.thememanager/files/MIUI/theme/.data"
        val downloadPath = "/storage/emulated/0/MIUI/theme/$sanitizedFileName"
        val metaPath = "$baseDir/meta/theme/$localId.mrm"
        val contentPath = "$baseDir/content/theme/$localId.mrc"
        val previewBase = "$baseDir/preview/theme/$localId"
        val platformInt = uiVersion.toIntOrNull() ?: 17

        val previewsJson = previewFileNames.joinToString(",\n      ") { name ->
            "\"${escapeJson("$previewBase/$name")}\""
        }
        val firstThumb = previewFileNames.firstOrNull()
        val thumbJson = if (firstThumb != null) {
            "\"${escapeJson("$previewBase/$firstThumb")}\""
        } else {
            ""
        }

        return buildString {
            appendLine("{")
            appendLine("  \"localId\": \"${escapeJson(localId)}\",")
            appendLine("  \"onlineId\": null,")
            appendLine("  \"assemblyId\": null,")
            appendLine("  \"productId\": null,")
            appendLine("  \"downloadPath\": \"${escapeJson(downloadPath)}\",")
            appendLine("  \"metaPath\": \"${escapeJson(metaPath)}\",")
            appendLine("  \"contentPath\": \"${escapeJson(contentPath)}\",")
            appendLine("  \"rightsPath\": null,")
            appendLine("  \"onlinePath\": null,")
            appendLine("  \"status\": 1,")
            appendLine("  \"hash\": \"${escapeJson(sha1Hex)}\",")
            appendLine("  \"platform\": $platformInt,")
            appendLine("  \"size\": $sizeBytes,")
            appendLine("  \"updatedTime\": $updatedTimeMillis,")
            appendLine("  \"version\": \"99999\",")
            appendLine("  \"title\": \"${escapeJson(title)}\",")
            appendLine("  \"description\": \"Việt hóa HyperOS\",")
            appendLine("  \"author\": \"${escapeJson(author)}\",")
            appendLine("  \"designer\": \"${escapeJson(designer)}\",")
            appendLine("  \"titles\": {")
            appendLine("    \"vi_VN\": \"${escapeJson(title)}\",")
            appendLine("    \"en_US\": \"${escapeJson(title)}\",")
            appendLine("    \"fallback\": \"${escapeJson(title)}\"")
            appendLine("  },")
            appendLine("  \"authors\": {")
            appendLine("    \"fallback\": \"${escapeJson(author)}\"")
            appendLine("  },")
            appendLine("  \"designers\": {")
            appendLine("    \"fallback\": \"${escapeJson(designer)}\"")
            appendLine("  },")
            appendLine("  \"builtInThumbnails\": {")
            appendLine("    \"fallback\": [${if (thumbJson.isNotEmpty()) "\n      $thumbJson\n    " else ""}]")
            appendLine("  },")
            appendLine("  \"builtInPreviews\": {")
            appendLine("    \"fallback\": [${if (previewsJson.isNotEmpty()) "\n      $previewsJson\n    " else ""}]")
            appendLine("  },")
            appendLine("  \"thumbnails\": [],")
            appendLine("  \"previews\": [],")
            appendLine("  \"parentResources\": [],")
            appendLine("  \"subResources\": [],")
            appendLine("  \"extraMeta\": {},")
            appendLine("  \"price\": -1,")
            appendLine("  \"isBackUpVersion\": false,")
            appendLine("  \"themeType\": 0,")
            appendLine("  \"isThirdParties\": false")
            append("}")
        }
    }

    private fun escapeJson(value: String): String {
        val sb = StringBuilder(value.length + 8)
        for (ch in value) {
            when (ch) {
                '\\' -> sb.append("\\\\")
                '"' -> sb.append("\\\"")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                '\b' -> sb.append("\\b")
                '\u000C' -> sb.append("\\f")
                else -> {
                    if (ch.code < 0x20) {
                        sb.append("\\u%04x".format(ch.code))
                    } else {
                        sb.append(ch)
                    }
                }
            }
        }
        return sb.toString()
    }
}
