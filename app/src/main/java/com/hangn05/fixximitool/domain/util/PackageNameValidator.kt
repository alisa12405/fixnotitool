package com.hangn05.fixximitool.domain.util

object PackageNameValidator {
    private val PACKAGE_REGEX = Regex("^[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z0-9_]+)+$")

    fun isValid(packageName: String): Boolean {
        if (packageName.isBlank() || packageName.length > 256) return false
        return PACKAGE_REGEX.matches(packageName)
    }

    fun requireValid(packageName: String): String {
        val trimmed = packageName.trim()
        require(isValid(trimmed)) { "Invalid Android package name: $packageName" }
        return trimmed
    }

    fun filterValid(packages: Iterable<String>): List<String> =
        packages.map { it.trim() }.filter { isValid(it) }.distinct()
}
