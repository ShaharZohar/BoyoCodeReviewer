package io.github.boyocodereview.core.rules

import io.github.boyocodereview.core.models.*

/**
 * Rule that detects empty code blocks (catch, if, else, etc.).
 * 
 * Empty blocks often indicate:
 * - Unfinished implementation
 * - Swallowed exceptions
 * - Dead code
 * 
 * Configuration options:
 * - allowEmptyCatch: Allow empty catch blocks with comment (default: false)
 */
class EmptyBlockRule : Rule {
    
    override val id = "style.empty-blocks"
    override val name = "Empty Code Blocks"
    override val description = "Detects empty code blocks like empty catch, if, else blocks"
    override val defaultSeverity = Severity.WARNING
    override val category = Category.STYLE
    
    override fun evaluate(context: RuleContext): List<RuleViolation> {
        val allowEmptyCatch = context.config.getBoolean("allowEmptyCatch", false)
        val severity = context.config.severity ?: defaultSeverity
        
        val violations = mutableListOf<RuleViolation>()
        
        val sourceFiles = context.sourceFiles.filter {
            it.language in listOf(SourceFile.Language.KOTLIN, SourceFile.Language.JAVA)
        }
        
        for (file in sourceFiles) {
            val blocks = findEmptyBlocks(file)
            
            for (block in blocks) {
                // Skip empty catch if allowed and has comment
                if (allowEmptyCatch && block.type == "catch" && block.hasComment) {
                    continue
                }
                
                violations.add(
                    RuleViolation(
                        ruleId = id,
                        ruleName = name,
                        severity = if (block.type == "catch") Severity.ERROR else severity,
                        message = "Empty ${block.type} block",
                        file = file.relativePath,
                        line = block.line,
                        snippet = block.snippet,
                        suggestion = when (block.type) {
                            "catch" -> "Handle the exception or add a comment explaining why it's ignored"
                            "if", "else" -> "Add implementation or remove the empty block"
                            else -> "Add implementation or remove the empty block"
                        }
                    )
                )
            }
        }
        
        return violations
    }
    
    private fun findEmptyBlocks(file: SourceFile): List<EmptyBlock> {
        val blocks = mutableListOf<EmptyBlock>()
        
        // Patterns for block starts
        val blockPatterns = listOf(
            "catch" to Regex("""catch\s*\([^)]*\)\s*\{"""),
            "if" to Regex("""if\s*\([^)]*\)\s*\{"""),
            "else" to Regex("""else\s*\{"""),
            "try" to Regex("""try\s*\{"""),
            "finally" to Regex("""finally\s*\{"""),
            "when" to Regex("""when\s*(?:\([^)]*\))?\s*\{"""),
        )
        
        var i = 0
        while (i < file.lines.size) {
            val line = file.lines[i]
            
            for ((blockType, pattern) in blockPatterns) {
                if (pattern.containsMatchIn(line)) {
                    // Check if block is empty
                    val (isEmpty, endLine, hasComment) = isBlockEmpty(file.lines, i)
                    
                    if (isEmpty) {
                        val snippet = file.lines.subList(i, minOf(endLine + 1, file.lines.size))
                            .joinToString("\n")
                        
                        blocks.add(EmptyBlock(
                            type = blockType,
                            line = i + 1,
                            snippet = snippet,
                            hasComment = hasComment
                        ))
                    }
                }
            }
            i++
        }
        
        return blocks
    }
    
    private fun isBlockEmpty(lines: List<String>, startIndex: Int): Triple<Boolean, Int, Boolean> {
        var braceCount = 0
        var foundOpen = false
        var hasComment = false
        var hasCode = false
        var endIndex = startIndex
        
        for (i in startIndex until lines.size) {
            val line = lines[i]
            
            for (char in line) {
                when (char) {
                    '{' -> {
                        braceCount++
                        foundOpen = true
                    }
                    '}' -> {
                        braceCount--
                        if (foundOpen && braceCount == 0) {
                            endIndex = i
                            return Triple(!hasCode, endIndex, hasComment)
                        }
                    }
                }
            }
            
            // Check for content between braces
            if (foundOpen && braceCount > 0) {
                val trimmed = line.trim()
                if (trimmed.startsWith("//") || trimmed.startsWith("*")) {
                    hasComment = true
                } else if (trimmed.isNotEmpty() && !trimmed.startsWith("{") && !trimmed.startsWith("}")) {
                    hasCode = true
                }
            }
        }
        
        return Triple(false, endIndex, hasComment)
    }
    
    private data class EmptyBlock(
        val type: String,
        val line: Int,
        val snippet: String,
        val hasComment: Boolean
    )
}
