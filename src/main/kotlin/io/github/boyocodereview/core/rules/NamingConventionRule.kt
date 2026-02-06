package io.github.boyocodereview.core.rules

import io.github.boyocodereview.core.models.*

/**
 * Rule that checks naming conventions for classes, functions, and constants.
 * 
 * Conventions checked:
 * - Classes: PascalCase (e.g., UserRepository)
 * - Functions: camelCase (e.g., getUserById)
 * - Constants: SCREAMING_SNAKE_CASE (e.g., MAX_RETRY_COUNT)
 * 
 * Configuration options:
 * - checkClasses: Enable class naming check (default: true)
 * - checkFunctions: Enable function naming check (default: true)
 * - checkConstants: Enable constant naming check (default: true)
 */
class NamingConventionRule : Rule {
    
    override val id = "naming.convention"
    override val name = "Naming Conventions"
    override val description = "Ensures code follows standard naming conventions (PascalCase for classes, camelCase for functions)"
    override val defaultSeverity = Severity.WARNING
    override val category = Category.NAMING
    
    override fun evaluate(context: RuleContext): List<RuleViolation> {
        val severity = context.config.severity ?: defaultSeverity
        val checkClasses = context.config.getBoolean("checkClasses", true)
        val checkFunctions = context.config.getBoolean("checkFunctions", true)
        val checkConstants = context.config.getBoolean("checkConstants", true)
        
        val violations = mutableListOf<RuleViolation>()
        
        val sourceFiles = context.sourceFiles.filter {
            it.language in listOf(SourceFile.Language.KOTLIN, SourceFile.Language.JAVA)
        }
        
        for (file in sourceFiles) {
            file.lines.forEachIndexed { index, line ->
                val lineNum = index + 1
                
                // Skip comments
                if (line.trim().startsWith("//") || line.trim().startsWith("*")) {
                    return@forEachIndexed
                }
                
                // Check class names
                if (checkClasses) {
                    checkClassName(line, file, lineNum, severity)?.let { violations.add(it) }
                }
                
                // Check function names
                if (checkFunctions) {
                    checkFunctionName(line, file, lineNum, severity)?.let { violations.add(it) }
                }
                
                // Check constant names
                if (checkConstants) {
                    checkConstantName(line, file, lineNum, severity)?.let { violations.add(it) }
                }
            }
        }
        
        return violations
    }
    
    private fun checkClassName(line: String, file: SourceFile, lineNum: Int, severity: Severity): RuleViolation? {
        val classPattern = Regex("""(?:class|interface|object|enum\s+class)\s+(\w+)""")
        val match = classPattern.find(line) ?: return null
        val className = match.groupValues[1]
        
        // PascalCase: starts with uppercase, no underscores
        if (!className.first().isUpperCase() || className.contains("_")) {
            return RuleViolation(
                ruleId = id,
                ruleName = name,
                severity = severity,
                message = "Class name '$className' should be in PascalCase",
                file = file.relativePath,
                line = lineNum,
                snippet = line.trim(),
                suggestion = "Rename to '${toPascalCase(className)}'"
            )
        }
        return null
    }
    
    private fun checkFunctionName(line: String, file: SourceFile, lineNum: Int, severity: Severity): RuleViolation? {
        val functionPattern = Regex("""fun\s+`?(\w+)`?\s*\(""")
        val match = functionPattern.find(line) ?: return null
        val funcName = match.groupValues[1]
        
        // Skip test methods (often use underscores)
        if (file.relativePath.contains("test", ignoreCase = true)) {
            return null
        }
        
        // Skip operators and special methods
        if (funcName in setOf("invoke", "get", "set", "plus", "minus", "times", "div")) {
            return null
        }
        
        // camelCase: starts with lowercase, no underscores (unless it's a test)
        if (funcName.first().isUpperCase() || funcName.contains("_")) {
            return RuleViolation(
                ruleId = id,
                ruleName = name,
                severity = severity,
                message = "Function name '$funcName' should be in camelCase",
                file = file.relativePath,
                line = lineNum,
                snippet = line.trim(),
                suggestion = "Rename to '${toCamelCase(funcName)}'"
            )
        }
        return null
    }
    
    private fun checkConstantName(line: String, file: SourceFile, lineNum: Int, severity: Severity): RuleViolation? {
        // Match const val or static final
        val constPattern = Regex("""(?:const\s+val|static\s+final\s+\w+)\s+(\w+)\s*=""")
        val match = constPattern.find(line) ?: return null
        val constName = match.groupValues[1]
        
        // SCREAMING_SNAKE_CASE: all uppercase with underscores
        if (!constName.all { it.isUpperCase() || it == '_' || it.isDigit() }) {
            return RuleViolation(
                ruleId = id,
                ruleName = name,
                severity = severity,
                message = "Constant name '$constName' should be in SCREAMING_SNAKE_CASE",
                file = file.relativePath,
                line = lineNum,
                snippet = line.trim(),
                suggestion = "Rename to '${toScreamingSnakeCase(constName)}'"
            )
        }
        return null
    }
    
    private fun toPascalCase(name: String): String {
        return name.split("_", "-")
            .joinToString("") { it.lowercase().replaceFirstChar { c -> c.uppercase() } }
    }
    
    private fun toCamelCase(name: String): String {
        val pascal = toPascalCase(name)
        return pascal.replaceFirstChar { it.lowercase() }
    }
    
    private fun toScreamingSnakeCase(name: String): String {
        return name.replace(Regex("([a-z])([A-Z])"), "$1_$2").uppercase()
    }
}
