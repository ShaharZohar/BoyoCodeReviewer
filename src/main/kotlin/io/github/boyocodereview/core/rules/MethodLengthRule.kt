package io.github.boyocodereview.core.rules

import io.github.boyocodereview.core.models.*

/**
 * Rule that checks for methods that are too long.
 * 
 * Long methods are harder to read, test, and maintain.
 * 
 * Configuration options:
 * - maxLines: Maximum lines per method (default: 50)
 * - excludeComments: Exclude comment lines from count (default: true)
 */
class MethodLengthRule : Rule {
    
    override val id = "complexity.method-length"
    override val name = "Method Length"
    override val description = "Ensures methods don't exceed maximum line count for better readability"
    override val defaultSeverity = Severity.WARNING
    override val category = Category.COMPLEXITY
    
    override fun evaluate(context: RuleContext): List<RuleViolation> {
        val maxLines = context.config.getInt("maxLines", 50)
        val excludeComments = context.config.getBoolean("excludeComments", true)
        val severity = context.config.severity ?: defaultSeverity
        
        val violations = mutableListOf<RuleViolation>()
        
        val sourceFiles = context.sourceFiles.filter {
            it.language in listOf(SourceFile.Language.KOTLIN, SourceFile.Language.JAVA)
        }
        
        for (file in sourceFiles) {
            val methods = extractMethods(file)
            
            for (method in methods) {
                val lineCount = if (excludeComments) {
                    method.lines.count { line ->
                        val trimmed = line.trim()
                        trimmed.isNotEmpty() && 
                        !trimmed.startsWith("//") && 
                        !trimmed.startsWith("*") &&
                        !trimmed.startsWith("/*")
                    }
                } else {
                    method.lines.size
                }
                
                if (lineCount > maxLines) {
                    violations.add(
                        RuleViolation(
                            ruleId = id,
                            ruleName = name,
                            severity = severity,
                            message = "Method '${method.name}' has $lineCount lines, exceeds maximum of $maxLines",
                            file = file.relativePath,
                            line = method.startLine,
                            snippet = method.lines.take(3).joinToString("\n") + "\n   ...",
                            suggestion = "Consider extracting logic into smaller, focused methods"
                        )
                    )
                }
            }
        }
        
        return violations
    }
    
    private fun extractMethods(file: SourceFile): List<MethodInfo> {
        val methods = mutableListOf<MethodInfo>()
        var currentMethod: MutableMethodInfo? = null
        var braceCount = 0
        var inMethod = false
        
        // Pattern to match function/method declarations
        val methodPattern = Regex("""(?:fun|(?:public|private|protected)\s+(?:static\s+)?(?:\w+\s+)?)\s*(\w+)\s*\([^)]*\)""")
        
        file.lines.forEachIndexed { index, line ->
            val lineNum = index + 1
            
            // Check for method start
            if (!inMethod) {
                val match = methodPattern.find(line)
                if (match != null) {
                    val name = match.groupValues[1]
                    if (!isConstructor(name, file) && line.contains("{")) {
                        currentMethod = MutableMethodInfo(name, lineNum)
                        braceCount = line.count { it == '{' } - line.count { it == '}' }
                        inMethod = braceCount > 0
                        currentMethod?.lines?.add(line)
                    } else if (!isConstructor(name, file)) {
                        currentMethod = MutableMethodInfo(name, lineNum)
                        currentMethod?.lines?.add(line)
                    }
                }
            } else {
                currentMethod?.lines?.add(line)
                braceCount += line.count { it == '{' } - line.count { it == '}' }
                
                if (braceCount <= 0) {
                    currentMethod?.let { 
                        methods.add(MethodInfo(it.name, it.startLine, it.lines.toList()))
                    }
                    currentMethod = null
                    inMethod = false
                    braceCount = 0
                }
            }
        }
        
        return methods
    }
    
    private fun isConstructor(name: String, file: SourceFile): Boolean {
        // In Kotlin, constructor is called "init" or class name
        // In Java, constructor is the class name
        val classNamePattern = Regex("""class\s+$name""")
        return name == "init" || file.content.contains(classNamePattern)
    }
    
    private data class MethodInfo(
        val name: String,
        val startLine: Int,
        val lines: List<String>
    )
    
    private data class MutableMethodInfo(
        val name: String,
        val startLine: Int,
        val lines: MutableList<String> = mutableListOf()
    )
}
