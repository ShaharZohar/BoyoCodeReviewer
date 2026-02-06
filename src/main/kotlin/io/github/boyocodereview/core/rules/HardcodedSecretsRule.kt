package io.github.boyocodereview.core.rules

import io.github.boyocodereview.core.models.*

/**
 * Rule that detects hardcoded secrets, API keys, and passwords.
 * 
 * Security best practice is to store secrets in:
 * - BuildConfig (from local.properties)
 * - Environment variables
 * - Secure storage
 * 
 * Configuration options:
 * - patterns: Additional patterns to search for (default: common secret patterns)
 * - minLength: Minimum length for potential secrets (default: 8)
 */
class HardcodedSecretsRule : Rule {
    
    override val id = "security.hardcoded-secrets"
    override val name = "Hardcoded Secrets"
    override val description = "Detects potential hardcoded secrets, API keys, and passwords in source code"
    override val defaultSeverity = Severity.ERROR
    override val category = Category.SECURITY
    
    // Common patterns that indicate secrets
    private val defaultPatterns = listOf(
        """api[_\-]?key\s*=\s*["']([^"']+)["']""",
        """api[_\-]?secret\s*=\s*["']([^"']+)["']""",
        """password\s*=\s*["']([^"']+)["']""",
        """passwd\s*=\s*["']([^"']+)["']""",
        """secret\s*=\s*["']([^"']+)["']""",
        """token\s*=\s*["']([^"']+)["']""",
        """auth[_\-]?token\s*=\s*["']([^"']+)["']""",
        """private[_\-]?key\s*=\s*["']([^"']+)["']""",
        """client[_\-]?secret\s*=\s*["']([^"']+)["']""",
        """access[_\-]?key\s*=\s*["']([^"']+)["']""",
        """["']sk[_\-][a-zA-Z0-9]{20,}["']""",  // Stripe-like keys
        """["']pk[_\-][a-zA-Z0-9]{20,}["']""",  // Public keys
        """["']AIza[a-zA-Z0-9_-]{35}["']""",    // Google API keys
        """["'][a-f0-9]{32}["']""",              // MD5-like hashes (potential API keys)
        """Bearer\s+[a-zA-Z0-9_\-\.]+""",        // Bearer tokens
    )
    
    override fun evaluate(context: RuleContext): List<RuleViolation> {
        val minLength = context.config.getInt("minLength", 8)
        val additionalPatterns = context.config.getStringList("patterns", emptyList())
        val severity = context.config.severity ?: defaultSeverity
        
        val allPatterns = (defaultPatterns + additionalPatterns).map { 
            Regex(it, RegexOption.IGNORE_CASE) 
        }
        
        val violations = mutableListOf<RuleViolation>()
        
        val sourceFiles = context.sourceFiles.filter {
            it.language in listOf(SourceFile.Language.KOTLIN, SourceFile.Language.JAVA)
        }
        
        for (file in sourceFiles) {
            // Skip test files and build config
            if (file.relativePath.contains("test", ignoreCase = true) ||
                file.name == "BuildConfig.java" ||
                file.name == "BuildConfig.kt") {
                continue
            }
            
            file.lines.forEachIndexed { index, line ->
                val lineNum = index + 1
                
                // Skip comments
                if (line.trim().startsWith("//") || line.trim().startsWith("*")) {
                    return@forEachIndexed
                }
                
                for (pattern in allPatterns) {
                    pattern.find(line)?.let { match ->
                        val potentialSecret = match.groupValues.getOrElse(1) { match.value }
                        
                        // Filter out obvious non-secrets
                        if (isLikelySecret(potentialSecret, minLength)) {
                            val maskedValue = maskSecret(potentialSecret)
                            
                            violations.add(
                                RuleViolation(
                                    ruleId = id,
                                    ruleName = name,
                                    severity = severity,
                                    message = "Potential hardcoded secret detected",
                                    file = file.relativePath,
                                    line = lineNum,
                                    snippet = maskLineSecrets(line),
                                    suggestion = "Move secrets to local.properties or BuildConfig. Value: $maskedValue"
                                )
                            )
                        }
                    }
                }
            }
        }
        
        return violations.distinctBy { "${it.file}:${it.line}" }
    }
    
    private fun isLikelySecret(value: String, minLength: Int): Boolean {
        // Too short to be a secret
        if (value.length < minLength) return false
        
        // Common false positives
        val falsePositives = setOf(
            "password", "secret", "token", "key", "api_key",
            "your_api_key", "your_secret", "enter_password",
            "placeholder", "example", "test", "dummy", "sample",
            "xxx", "yyy", "zzz", "abc", "123"
        )
        
        if (value.lowercase() in falsePositives) return false
        
        // Likely a placeholder
        if (value.contains("your_", ignoreCase = true) ||
            value.contains("enter_", ignoreCase = true) ||
            value.contains("placeholder", ignoreCase = true) ||
            value.all { it == 'x' || it == 'X' }) {
            return false
        }
        
        // Has some entropy (not all same character)
        if (value.toSet().size < 4) return false
        
        return true
    }
    
    private fun maskSecret(secret: String): String {
        if (secret.length <= 4) return "****"
        return secret.take(2) + "*".repeat(secret.length - 4) + secret.takeLast(2)
    }
    
    private fun maskLineSecrets(line: String): String {
        var masked = line
        val stringPattern = Regex("""["']([^"']{8,})["']""")
        
        stringPattern.findAll(line).forEach { match ->
            val original = match.value
            val content = match.groupValues[1]
            if (isLikelySecret(content, 8)) {
                masked = masked.replace(original, "\"${maskSecret(content)}\"")
            }
        }
        
        return masked
    }
}
