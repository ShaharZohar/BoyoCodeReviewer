package io.github.boyocodereview.core.rules

import io.github.boyocodereview.core.models.*

/**
 * Rule that finds TODO, FIXME, HACK, and XXX comments in code.
 * 
 * These markers often indicate incomplete or problematic code
 * that should be addressed before release.
 * 
 * Configuration options:
 * - markers: List of markers to search for (default: TODO, FIXME, HACK, XXX)
 * - maxAge: Warn if older than N days (based on git, not implemented yet)
 */
class TodoRule : Rule {
    
    override val id = "style.todo-comments"
    override val name = "TODO Comments"
    override val description = "Finds TODO, FIXME, HACK, and other task markers in code"
    override val defaultSeverity = Severity.INFO
    override val category = Category.STYLE
    
    private val defaultMarkers = listOf("TODO", "FIXME", "HACK", "XXX", "BUG")
    
    override fun evaluate(context: RuleContext): List<RuleViolation> {
        val markers = context.config.getStringList("markers", defaultMarkers)
        val severity = context.config.severity ?: defaultSeverity
        
        val pattern = Regex(
            """(${markers.joinToString("|")})\s*:?\s*(.*)""",
            RegexOption.IGNORE_CASE
        )
        
        val violations = mutableListOf<RuleViolation>()
        
        for (file in context.sourceFiles) {
            file.lines.forEachIndexed { index, line ->
                pattern.find(line)?.let { match ->
                    val marker = match.groupValues[1].uppercase()
                    val message = match.groupValues[2].trim()
                    
                    violations.add(
                        RuleViolation(
                            ruleId = id,
                            ruleName = name,
                            severity = when (marker) {
                                "FIXME", "BUG" -> Severity.WARNING
                                "HACK", "XXX" -> Severity.WARNING
                                else -> severity
                            },
                            message = "$marker: ${message.ifEmpty { "(no description)" }}",
                            file = file.relativePath,
                            line = index + 1,
                            snippet = line.trim(),
                            suggestion = "Address this $marker comment before release"
                        )
                    )
                }
            }
        }
        
        return violations
    }
}
