package io.github.boyocodereview.core.rules

import io.github.boyocodereview.core.models.*

/**
 * Rule that checks code coverage by analyzing test files.
 * 
 * This is a simple implementation that estimates coverage by:
 * 1. Finding all classes/functions in source files
 * 2. Finding test classes/functions that reference them
 * 3. Calculating the ratio of tested vs untested code
 * 
 * Configuration options:
 * - threshold: Minimum coverage percentage (default: 70)
 * - countMethods: Whether to count method-level coverage (default: true)
 * 
 * Example config:
 * ```yaml
 * rules:
 *   coverage.minimum:
 *     enabled: true
 *     threshold: 70
 * ```
 */
class CodeCoverageRule : Rule {
    
    override val id = "coverage.minimum"
    override val name = "Minimum Code Coverage"
    override val description = "Ensures that code has sufficient test coverage by analyzing test files"
    override val defaultSeverity = Severity.ERROR
    override val category = Category.COVERAGE
    
    override fun evaluate(context: RuleContext): List<RuleViolation> {
        val threshold = context.config.getDouble("threshold", 70.0)
        val severity = context.config.severity ?: defaultSeverity
        
        // Get source and test files
        val sourceFiles = context.sourceFiles.filter { 
            it.language in listOf(SourceFile.Language.KOTLIN, SourceFile.Language.JAVA) 
        }
        val testFiles = context.testFiles.filter {
            it.language in listOf(SourceFile.Language.KOTLIN, SourceFile.Language.JAVA)
        }
        
        if (sourceFiles.isEmpty()) {
            return emptyList() // No source files to analyze
        }
        
        // Extract classes and functions from source files
        val sourceElements = sourceFiles.flatMap { extractElements(it) }
        
        if (sourceElements.isEmpty()) {
            return emptyList()
        }
        
        // Extract test references
        val testedElements = testFiles.flatMap { extractTestedElements(it) }.toSet()
        
        // Calculate coverage
        val coveredElements = sourceElements.filter { element ->
            testedElements.any { testRef -> 
                element.name.equals(testRef, ignoreCase = true) ||
                testRef.contains(element.name, ignoreCase = true)
            }
        }
        
        val coveragePercent = (coveredElements.size.toDouble() / sourceElements.size) * 100
        
        val violations = mutableListOf<RuleViolation>()
        
        if (coveragePercent < threshold) {
            // Find uncovered elements for the report
            val uncovered = sourceElements
                .filter { element -> 
                    !testedElements.any { testRef ->
                        element.name.equals(testRef, ignoreCase = true) ||
                        testRef.contains(element.name, ignoreCase = true)
                    }
                }
                .take(5)
            
            violations.add(
                RuleViolation(
                    ruleId = id,
                    ruleName = name,
                    severity = severity,
                    message = "Code coverage is %.1f%%, below threshold of %.1f%%".format(coveragePercent, threshold),
                    suggestion = buildSuggestion(uncovered, testFiles.isEmpty())
                )
            )
        }
        
        return violations
    }
    
    /**
     * Extract class and function names from a source file.
     */
    private fun extractElements(file: SourceFile): List<CodeElement> {
        val elements = mutableListOf<CodeElement>()
        
        // Regex patterns for Kotlin and Java
        val classPattern = Regex("""(?:class|interface|object|enum\s+class)\s+(\w+)""")
        val functionPattern = Regex("""(?:fun|void|public|private|protected)\s+(?:\w+\s+)?(\w+)\s*\(""")
        
        file.lines.forEachIndexed { index, line ->
            // Skip comments
            if (line.trim().startsWith("//") || line.trim().startsWith("*")) {
                return@forEachIndexed
            }
            
            // Find classes
            classPattern.find(line)?.let { match ->
                elements.add(CodeElement(
                    name = match.groupValues[1],
                    type = ElementType.CLASS,
                    file = file.relativePath,
                    line = index + 1
                ))
            }
            
            // Find functions (skip common overrides and generated methods)
            functionPattern.find(line)?.let { match ->
                val name = match.groupValues[1]
                if (!isCommonMethod(name)) {
                    elements.add(CodeElement(
                        name = name,
                        type = ElementType.FUNCTION,
                        file = file.relativePath,
                        line = index + 1
                    ))
                }
            }
        }
        
        return elements
    }
    
    /**
     * Extract references to classes/functions from test files.
     */
    private fun extractTestedElements(testFile: SourceFile): List<String> {
        val references = mutableListOf<String>()
        
        // Look for test method names that reference source classes/methods
        val testMethodPattern = Regex("""@Test|fun\s+\`?(\w+)""")
        val instantiationPattern = Regex("""(\w+)\s*\(""")
        val methodCallPattern = Regex("""\.(\w+)\s*\(""")
        
        testFile.lines.forEach { line ->
            // Find test method names
            testMethodPattern.findAll(line).forEach { match ->
                match.groupValues.getOrNull(1)?.let { name ->
                    if (name.isNotEmpty()) {
                        references.add(name)
                        // Also extract the subject being tested from test name
                        // e.g., "testUserRepository" -> "UserRepository"
                        extractTestSubject(name)?.let { references.add(it) }
                    }
                }
            }
            
            // Find class instantiations
            instantiationPattern.findAll(line).forEach { match ->
                val name = match.groupValues[1]
                if (name.first().isUpperCase() && !isCommonClass(name)) {
                    references.add(name)
                }
            }
            
            // Find method calls
            methodCallPattern.findAll(line).forEach { match ->
                val name = match.groupValues[1]
                if (!isCommonMethod(name)) {
                    references.add(name)
                }
            }
        }
        
        return references.distinct()
    }
    
    /**
     * Extract the subject being tested from a test method name.
     */
    private fun extractTestSubject(testName: String): String? {
        // Common patterns: test_UserRepository_returns, testUserRepository, `user repository works`
        val patterns = listOf(
            Regex("""test[_\s]*(\w+)""", RegexOption.IGNORE_CASE),
            Regex("""(\w+)[_\s]*test""", RegexOption.IGNORE_CASE),
            Regex("""should[_\s]*(\w+)""", RegexOption.IGNORE_CASE)
        )
        
        for (pattern in patterns) {
            pattern.find(testName)?.groupValues?.getOrNull(1)?.let { 
                if (it.length > 2) return it 
            }
        }
        return null
    }
    
    private fun isCommonMethod(name: String): Boolean {
        return name in setOf(
            "toString", "hashCode", "equals", "clone", "finalize",
            "onCreate", "onStart", "onResume", "onPause", "onStop", "onDestroy",
            "onCreateView", "onViewCreated", "onDestroyView",
            "get", "set", "is", "has", "main", "init"
        )
    }
    
    private fun isCommonClass(name: String): Boolean {
        return name in setOf(
            "String", "Int", "Long", "Double", "Float", "Boolean",
            "List", "Set", "Map", "Array", "Any", "Unit",
            "Context", "Intent", "Bundle", "View"
        )
    }
    
    private fun buildSuggestion(uncovered: List<CodeElement>, noTests: Boolean): String {
        return buildString {
            if (noTests) {
                appendLine("No test files found. Create test files in src/test/ directory.")
            } else if (uncovered.isNotEmpty()) {
                appendLine("Elements without test coverage:")
                uncovered.forEach { element ->
                    appendLine("  • ${element.type.name.lowercase()}: ${element.name} (${element.file}:${element.line})")
                }
            }
            appendLine("Add unit tests to improve coverage.")
        }
    }
    
    private data class CodeElement(
        val name: String,
        val type: ElementType,
        val file: String,
        val line: Int
    )
    
    private enum class ElementType {
        CLASS, FUNCTION
    }
}
