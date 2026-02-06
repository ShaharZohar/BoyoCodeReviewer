package io.github.boyocodereview.core.models

/**
 * Represents a single rule violation found during code review.
 */
data class RuleViolation(
    val ruleId: String,
    val ruleName: String,
    val severity: Severity,
    val message: String,
    val file: String? = null,
    val line: Int? = null,
    val column: Int? = null,
    val snippet: String? = null,
    val suggestion: String? = null
) {
    fun format(colors: Boolean = true): String {
        val reset = if (colors) "\u001B[0m" else ""
        val bold = if (colors) "\u001B[1m" else ""
        val dim = if (colors) "\u001B[2m" else ""
        val severityColor = if (colors) severity.color else ""

        return buildString {
            appendLine("$severityColor${severity.symbol} ${severity.name}$reset [$bold$ruleId$reset]")
            appendLine("   $message")
            
            if (file != null) {
                val location = buildString {
                    append(file)
                    if (line != null) {
                        append(":$line")
                        if (column != null) append(":$column")
                    }
                }
                appendLine("   ${dim}📄 $location$reset")
            }
            
            if (snippet != null) {
                appendLine()
                snippet.lines().forEach { line ->
                    appendLine("   $dim$line$reset")
                }
            }
            
            if (suggestion != null) {
                appendLine()
                appendLine("   💡 $suggestion")
            }
        }
    }
}
