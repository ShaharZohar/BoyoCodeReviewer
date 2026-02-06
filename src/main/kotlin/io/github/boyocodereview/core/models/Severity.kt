package io.github.boyocodereview.core.models

/**
 * Severity level for rule violations.
 */
enum class Severity(val symbol: String, val color: String) {
    ERROR("❌", "\u001B[31m"),      // Red
    WARNING("⚠️", "\u001B[33m"),    // Yellow
    INFO("ℹ️", "\u001B[36m");       // Cyan

    companion object {
        fun fromString(value: String): Severity {
            return entries.find { it.name.equals(value, ignoreCase = true) } ?: WARNING
        }
    }
}

/**
 * Categories for organizing rules.
 */
enum class Category(val displayName: String) {
    COVERAGE("Code Coverage"),
    NAMING("Naming Conventions"),
    COMPLEXITY("Code Complexity"),
    STYLE("Code Style"),
    SECURITY("Security"),
    ANDROID("Android Specific")
}
