package com.hangn05.fixximitool.domain.util

/**
 * Safe Read-Modify-Write parser & merger for Xiaomi's Settings.System.MILLET_NO_RESTRICT_APP.
 */
object MilletListParser {

    fun parse(rawValue: String?): LinkedHashSet<String> {
        val result = LinkedHashSet<String>()
        if (rawValue.isNullOrBlank() || rawValue.trim().equals("null", ignoreCase = true)) {
            return result
        }
        rawValue.split(",")
            .map { it.trim() }
            .filter { PackageNameValidator.isValid(it) }
            .forEach { result.add(it) }
        return result
    }

    fun merge(
        existingRawValue: String?,
        requiredPackages: Iterable<String>
    ): String {
        val merged = parse(existingRawValue)
        requiredPackages
            .map { it.trim() }
            .filter { PackageNameValidator.isValid(it) }
            .forEach { merged.add(it) }
        return merged.joinToString(",")
    }

    fun containsAll(
        rawValue: String?,
        requiredPackages: Iterable<String>
    ): Boolean {
        val existing = parse(rawValue)
        return requiredPackages
            .map { it.trim() }
            .filter { PackageNameValidator.isValid(it) }
            .all { existing.contains(it) }
    }
}
