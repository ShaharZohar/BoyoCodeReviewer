package io.github.boyocodereview.core.engine

import io.github.boyocodereview.core.ai.AiProviderFactory
import io.github.boyocodereview.core.config.AiConfig
import io.github.boyocodereview.core.config.ReviewConfig
import io.github.boyocodereview.core.models.*
import io.github.boyocodereview.core.rules.*
import java.io.File

/**
 * Main review engine that orchestrates the code review process.
 */
class ReviewEngine(
    private val config: ReviewConfig,
    private val verbose: Boolean = false,
    private val aiConfigOverride: AiConfig? = null
) {
    private val effectiveAiConfig: AiConfig get() = aiConfigOverride ?: config.ai
    /**
     * Run code review on the given project path.
     */
    fun review(projectPath: File): ReviewResult {
        val startTime = System.currentTimeMillis()

        // Scan project
        val scanner = ProjectScanner(projectPath)
        val sourceFiles = scanner.scanSourceFiles()
        val testFiles = scanner.scanTestFiles()

        if (verbose) {
            println("  Found ${sourceFiles.size} source files")
            println("  Found ${testFiles.size} test files")
        }

        // Get enabled rules
        val enabledRules = RuleRegistry.getAll().filter { rule ->
            config.isRuleEnabled(rule.id)
        }

        if (verbose) {
            println("  Running ${enabledRules.size} rules")
        }

        // Run each rule
        val allViolations = mutableListOf<RuleViolation>()

        for (rule in enabledRules) {
            if (verbose) {
                println("    Checking: ${rule.name}")
            }

            val ruleConfig = config.getRuleConfig(rule.id)
            val context = RuleContext(
                projectPath = projectPath.absolutePath,
                sourceFiles = sourceFiles,
                testFiles = testFiles,
                config = ruleConfig
            )

            try {
                val violations = rule.evaluate(context)
                allViolations.addAll(violations)

                if (verbose && violations.isNotEmpty()) {
                    println("      Found ${violations.size} issue(s)")
                }
            } catch (e: Exception) {
                System.err.println("    Error in rule ${rule.id}: ${e.message}")
            }
        }

        // Run AI analysis if configured
        val aiViolations = runAiAnalysis(sourceFiles, projectPath.absolutePath)
        allViolations.addAll(aiViolations)

        val duration = System.currentTimeMillis() - startTime

        return ReviewResult(
            projectPath = projectPath.absolutePath,
            violations = allViolations,
            stats = ReviewStats(
                filesAnalyzed = sourceFiles.size + testFiles.size,
                linesOfCode = sourceFiles.sumOf { it.lineCount },
                rulesExecuted = enabledRules.size,
                testFilesFound = testFiles.size,
                sourceFilesFound = sourceFiles.size
            ),
            duration = duration
        )
    }

    /**
     * Run review with specific rules only.
     */
    fun reviewWithRules(projectPath: File, ruleIds: List<String>): ReviewResult {
        val startTime = System.currentTimeMillis()

        val scanner = ProjectScanner(projectPath)
        val sourceFiles = scanner.scanSourceFiles()
        val testFiles = scanner.scanTestFiles()

        val selectedRules = ruleIds.mapNotNull { id ->
            RuleRegistry.get(id).also {
                if (it == null) {
                    System.err.println("Warning: Unknown rule '$id'")
                }
            }
        }

        val allViolations = mutableListOf<RuleViolation>()

        for (rule in selectedRules) {
            val ruleConfig = config.getRuleConfig(rule.id)
            val context = RuleContext(
                projectPath = projectPath.absolutePath,
                sourceFiles = sourceFiles,
                testFiles = testFiles,
                config = ruleConfig
            )

            try {
                allViolations.addAll(rule.evaluate(context))
            } catch (e: Exception) {
                System.err.println("Error in rule ${rule.id}: ${e.message}")
            }
        }

        val duration = System.currentTimeMillis() - startTime

        return ReviewResult(
            projectPath = projectPath.absolutePath,
            violations = allViolations,
            stats = ReviewStats(
                filesAnalyzed = sourceFiles.size + testFiles.size,
                linesOfCode = sourceFiles.sumOf { it.lineCount },
                rulesExecuted = selectedRules.size,
                testFilesFound = testFiles.size,
                sourceFilesFound = sourceFiles.size
            ),
            duration = duration
        )
    }

    private fun runAiAnalysis(sourceFiles: List<io.github.boyocodereview.core.models.SourceFile>, projectPath: String): List<io.github.boyocodereview.core.models.RuleViolation> {
        val aiConfig = effectiveAiConfig
        if (!aiConfig.isEnabled()) return emptyList()

        val provider = AiProviderFactory.create(aiConfig) ?: return emptyList()

        if (verbose) {
            println("  Running AI analysis with ${aiConfig.provider} (${aiConfig.resolvedModel()})")
        }

        val filesToAnalyze = sourceFiles
            .filter { it.language in listOf(io.github.boyocodereview.core.models.SourceFile.Language.KOTLIN, io.github.boyocodereview.core.models.SourceFile.Language.JAVA) }
            .take(aiConfig.maxFilesPerRequest)

        if (filesToAnalyze.isEmpty()) return emptyList()

        val violations = provider.analyze(filesToAnalyze, projectPath)

        if (verbose && violations.isNotEmpty()) {
            println("      AI found ${violations.size} issue(s)")
        }

        return violations
    }
}
