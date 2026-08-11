package io.github.boyocodereview.core.rules

import io.github.boyocodereview.core.models.*

/**
 * Rule that detects potential SQL injection vulnerabilities.
 *
 * Detects:
 * - String concatenation in SQL query calls (rawQuery, execSQL, query)
 * - Dynamic SQL string building with variables
 */
class SqlInjectionRule : Rule {

    override val id = "security.sql-injection"
    override val name = "SQL Injection"
    override val description = "Detects potential SQL injection vulnerabilities from string concatenation in database queries"
    override val defaultSeverity = Severity.ERROR
    override val category = Category.SECURITY

    // SQL method calls that accept raw query strings
    private val sqlMethods = listOf(
        "rawQuery", "execSQL", "compileStatement", "query",
        "delete", "update", "insert"
    )

    // Patterns indicating string concatenation inside SQL calls
    private val concatPatterns = listOf(
        // Method call with + concatenation: rawQuery("SELECT * FROM users WHERE id = " + userId)
        Regex("""(?:${sqlMethods.joinToString("|")})\s*\([^)]*["'][^"']*["']\s*\+"""),
        // Method call with string template / interpolation: rawQuery("SELECT * FROM $tableName")
        Regex("""(?:${sqlMethods.joinToString("|")})\s*\([^)]*\$\{?[a-zA-Z_]\w*\}?"""),
        // StringBuilder or string format building SQL
        Regex("""(?:StringBuilder|StringBuffer|String\.format)\s*.*(?:SELECT|INSERT|UPDATE|DELETE|WHERE|FROM)\b""", RegexOption.IGNORE_CASE),
        // Direct variable interpolation in SQL string
        Regex("""["'](?:SELECT|INSERT|UPDATE|DELETE)\b[^"']*["']\s*\+\s*\w""", RegexOption.IGNORE_CASE)
    )

    override fun evaluate(context: RuleContext): List<RuleViolation> {
        val severity = context.config.severity ?: defaultSeverity
        val violations = mutableListOf<RuleViolation>()

        val files = context.sourceFiles.filter {
            it.language in listOf(SourceFile.Language.KOTLIN, SourceFile.Language.JAVA)
        }

        for (file in files) {
            file.lines.forEachIndexed { index, line ->
                val trimmed = line.trim()
                if (trimmed.startsWith("//") || trimmed.startsWith("*")) return@forEachIndexed

                for (pattern in concatPatterns) {
                    if (pattern.containsMatchIn(line)) {
                        violations.add(
                            RuleViolation(
                                ruleId = id,
                                ruleName = name,
                                severity = severity,
                                message = "Potential SQL injection: user-controlled data may be concatenated into SQL query",
                                file = file.relativePath,
                                line = index + 1,
                                snippet = line.trim(),
                                suggestion = "Use parameterized queries with '?' placeholders and selectionArgs instead of string concatenation"
                            )
                        )
                        break
                    }
                }
            }
        }

        return violations
    }
}
