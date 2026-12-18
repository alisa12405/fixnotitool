package com.hangn05.fixximitool.domain.util

/**
 * Validates and compares BCP-47 locale tag lists (e.g. "vi-VN", "vi-VN,en-US")
 * to guarantee zero shell injection before passing to `settings` or `cmd locale`.
 */
object LocaleTagValidator {

    private val LOCALE_LIST_REGEX = Regex(
        "^[a-zA-Z]{2,3}(-[a-zA-Z0-9]{2,8})*(,[a-zA-Z]{2,3}(-[a-zA-Z0-9]{2,8})*)*$"
    )

    fun isValid(raw: String): Boolean {
        val trimmed = raw.trim()
        if (trimmed.isEmpty() || trimmed.length > 64) return false
        return LOCALE_LIST_REGEX.matches(trimmed)
    }

    fun requireValid(raw: String): String {
        val trimmed = raw.trim()
        require(isValid(trimmed)) {
            "Định dạng mã ngôn ngữ (BCP-47) không hợp lệ: $raw"
        }
        return trimmed
    }

    fun parseTags(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        val trimmed = raw.trim()
        if (trimmed.equals("null", ignoreCase = true)) return emptyList()
        return trimmed.split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
    }

    fun normalize(raw: String?): String {
        val tags = parseTags(raw)
        return tags.joinToString(",") { it.lowercase() }
    }

    fun isVietnamesePrimary(raw: String?): Boolean {
        val firstTag = parseTags(raw).firstOrNull()?.lowercase() ?: return false
        return firstTag == "vi" || firstTag.startsWith("vi-")
    }

    fun matchesLocaleTag(current: String?, expected: String): Boolean {
        val normCurrent = normalize(current)
        val normExpected = normalize(expected)
        return normCurrent.isNotEmpty() && normCurrent == normExpected
    }
}
