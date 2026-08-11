package io.github.boyocodereview.core.rules

import io.github.boyocodereview.core.models.*

/**
 * Rule that detects use of insecure random number generation in security-sensitive contexts.
 *
 * java.util.Random and Math.random() use a linear congruential generator which is
 * predictable. For security-sensitive operations (tokens, salts, keys, passwords),
 * SecureRandom must be used instead.
 */
class InsecureRandomRule : Rule {

    override val id = "security.insecure-random"
    override val name = "Insecure Random"
    override val description = "Detects use of java.util.Random or Math.random() in security-sensitive contexts where SecureRandom is required"
    override val defaultSeverity = Severity.WARNING
    override val category = Category.SECURITY

    // Keywords that suggest a security-sensitive context on the same or nearby line
    private val sensitiveKeywords = listOf(
        "password", "passwd", "token", "secret", "key", "salt",
        "nonce", "iv", "seed", "auth", "credential", "otp", "pin",
        "session", "csrf", "hash"
    )

    private val insecureRandomPatterns = listOf(
        Regex("""(?<![Ss]ecure)Random\s*\(\s*\)"""),     // new Random() but not SecureRandom()
        Regex("""Math\.random\s*\(\s*\)"""),              // Math.random()
        Regex("""java\.util\.Random""")                   // fully qualified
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

                for (pattern in insecureRandomPatterns) {
                    if (!pattern.containsMatchIn(line)) continue

                    // Check surrounding context (3 lines before and after) for security-sensitive keywords
                    val contextStart = maxOf(0, index - 3)
                    val contextEnd = minOf(file.lines.size - 1, index + 3)
                    val contextLines = file.lines.subList(contextStart, contextEnd + 1)
                    val contextText = contextLines.joinToString(" ").lowercase()

                    val isSecurityContext = sensitiveKeywords.any { keyword ->
                        contextText.contains(keyword)
                    }

                    if (isSecurityContext) {
                        violations.add(
                            RuleViolation(
                                ruleId = id,
                                ruleName = name,
                                severity = severity,
                                message = "Predictable random number generator used in security-sensitive context",
                                file = file.relativePath,
                                line = index + 1,
                                snippet = line.trim(),
                                suggestion = "Use SecureRandom instead: val random = java.security.SecureRandom()"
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
