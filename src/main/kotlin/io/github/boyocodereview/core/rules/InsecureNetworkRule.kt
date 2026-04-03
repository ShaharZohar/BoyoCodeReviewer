package io.github.boyocodereview.core.rules

import io.github.boyocodereview.core.models.*

/**
 * Rule that detects insecure network practices.
 *
 * Detects:
 * - Plain HTTP URLs (http:// instead of https://)
 * - Disabled or permissive hostname verification
 * - Empty or trust-all TrustManager implementations
 * - Disabled certificate validation
 */
class InsecureNetworkRule : Rule {

    override val id = "security.insecure-network"
    override val name = "Insecure Network"
    override val description = "Detects insecure network practices such as plain HTTP, disabled SSL validation, and permissive TrustManagers"
    override val defaultSeverity = Severity.ERROR
    override val category = Category.SECURITY

    private data class NetworkPattern(
        val regex: Regex,
        val message: String,
        val suggestion: String
    )

    private val patterns = listOf(
        NetworkPattern(
            regex = Regex("""["']http://(?!localhost|127\.0\.0\.1|10\.|192\.168\.|0\.0\.0\.0)[^"']+["']"""),
            message = "Plain HTTP URL transmits data unencrypted",
            suggestion = "Use HTTPS to encrypt traffic in transit"
        ),
        NetworkPattern(
            regex = Regex("""ALLOW_ALL_HOSTNAME_VERIFIER"""),
            message = "ALLOW_ALL_HOSTNAME_VERIFIER disables hostname verification, enabling MITM attacks",
            suggestion = "Use the default HostnameVerifier or implement strict hostname checking"
        ),
        NetworkPattern(
            regex = Regex("""setHostnameVerifier\s*\{[^}]*true\s*\}"""),
            message = "Hostname verifier always returns true, disabling SSL hostname validation",
            suggestion = "Implement proper hostname verification that checks the server certificate"
        ),
        NetworkPattern(
            regex = Regex("""override\s+fun\s+verify\s*\([^)]*\)\s*[=:]?\s*\{?\s*(return\s+)?true\s*\}?"""),
            message = "HostnameVerifier.verify() always returns true, disabling SSL validation",
            suggestion = "Implement proper hostname verification logic"
        ),
        NetworkPattern(
            regex = Regex("""TrustAllCerts|TrustAll|AcceptAllCerts|AllTrustingTrustManager""", RegexOption.IGNORE_CASE),
            message = "Trust-all TrustManager disables SSL certificate validation",
            suggestion = "Use the system default TrustManager or implement proper certificate pinning"
        ),
        NetworkPattern(
            regex = Regex("""setSSLSocketFactory\s*\(.*TrustAll""", RegexOption.IGNORE_CASE),
            message = "SSL socket factory configured to trust all certificates",
            suggestion = "Use proper certificate pinning or the system default TrustManager"
        ),
        NetworkPattern(
            regex = Regex("""override\s+fun\s+checkClientTrusted\s*\([^)]*\)\s*\{?\s*\}"""),
            message = "checkClientTrusted() is empty, accepting any client certificate",
            suggestion = "Implement proper client certificate validation"
        ),
        NetworkPattern(
            regex = Regex("""override\s+fun\s+checkServerTrusted\s*\([^)]*\)\s*\{?\s*\}"""),
            message = "checkServerTrusted() is empty, accepting any server certificate",
            suggestion = "Implement proper server certificate validation or use certificate pinning"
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
