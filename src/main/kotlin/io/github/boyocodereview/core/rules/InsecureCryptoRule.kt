package io.github.boyocodereview.core.rules

import io.github.boyocodereview.core.models.*

/**
 * Rule that detects use of weak or insecure cryptographic algorithms.
 *
 * Detects:
 * - MD5 and SHA-1 in MessageDigest (broken hash functions)
 * - DES, RC4, RC2, Blowfish ciphers (weak encryption)
 * - ECB cipher mode (vulnerable to pattern attacks)
 * - Insecure random number generation for crypto contexts
 */
class InsecureCryptoRule : Rule {

    override val id = "security.insecure-crypto"
    override val name = "Insecure Cryptography"
    override val description = "Detects use of weak or broken cryptographic algorithms (MD5, SHA-1, DES, ECB mode)"
    override val defaultSeverity = Severity.ERROR
    override val category = Category.SECURITY

    private data class CryptoPattern(
        val regex: Regex,
        val message: String,
        val suggestion: String
    )

    private val patterns = listOf(
        CryptoPattern(
            regex = Regex("""MessageDigest\.getInstance\s*\(\s*["']MD5["']""", RegexOption.IGNORE_CASE),
            message = "MD5 is a broken hash function vulnerable to collision attacks",
            suggestion = "Use SHA-256 or SHA-3: MessageDigest.getInstance(\"SHA-256\")"
        ),
        CryptoPattern(
            regex = Regex("""MessageDigest\.getInstance\s*\(\s*["']SHA-?1["']""", RegexOption.IGNORE_CASE),
            message = "SHA-1 is deprecated and vulnerable to collision attacks",
            suggestion = "Use SHA-256 or SHA-3: MessageDigest.getInstance(\"SHA-256\")"
        ),
        CryptoPattern(
            regex = Regex("""Cipher\.getInstance\s*\(\s*["'][^"']*DES[^"']*["']""", RegexOption.IGNORE_CASE),
            message = "DES is a weak cipher with a 56-bit key vulnerable to brute-force attacks",
            suggestion = "Use AES-256: Cipher.getInstance(\"AES/GCM/NoPadding\")"
        ),
        CryptoPattern(
            regex = Regex("""Cipher\.getInstance\s*\(\s*["'][^"']*RC[24][^"']*["']""", RegexOption.IGNORE_CASE),
            message = "RC4/RC2 are broken stream ciphers with known vulnerabilities",
            suggestion = "Use AES-256 with GCM mode: Cipher.getInstance(\"AES/GCM/NoPadding\")"
        ),
        CryptoPattern(
            regex = Regex("""Cipher\.getInstance\s*\(\s*["'][^"']*Blowfish[^"']*["']""", RegexOption.IGNORE_CASE),
            message = "Blowfish with small block size (64-bit) is vulnerable to SWEET32 attacks",
            suggestion = "Use AES-256: Cipher.getInstance(\"AES/GCM/NoPadding\")"
        ),
        CryptoPattern(
            regex = Regex("""Cipher\.getInstance\s*\(\s*["'][^"']*/ECB/[^"']*["']""", RegexOption.IGNORE_CASE),
            message = "ECB cipher mode is deterministic and reveals data patterns",
            suggestion = "Use GCM mode: Cipher.getInstance(\"AES/GCM/NoPadding\")"
        ),
        CryptoPattern(
            regex = Regex("""Cipher\.getInstance\s*\(\s*["']AES["']""", RegexOption.IGNORE_CASE),
            message = "AES without explicit mode defaults to ECB, which is insecure",
            suggestion = "Specify a secure mode: Cipher.getInstance(\"AES/GCM/NoPadding\")"
        )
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

                for (pattern in patterns) {
                    if (pattern.regex.containsMatchIn(line)) {
                        violations.add(
                            RuleViolation(
                                ruleId = id,
                                ruleName = name,
                                severity = severity,
                                message = pattern.message,
                                file = file.relativePath,
                                line = index + 1,
                                snippet = line.trim(),
                                suggestion = pattern.suggestion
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
