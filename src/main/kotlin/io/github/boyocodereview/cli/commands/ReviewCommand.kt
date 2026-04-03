package io.github.boyocodereview.cli.commands

import io.github.boyocodereview.cli.output.ConsoleOutput
import io.github.boyocodereview.core.config.AiConfig
import io.github.boyocodereview.core.config.ConfigLoader
import io.github.boyocodereview.core.config.ReviewConfig
import io.github.boyocodereview.core.engine.ReviewEngine
import io.github.boyocodereview.core.models.Severity
import io.github.boyocodereview.core.rules.RuleRegistry
import picocli.CommandLine.*
import java.io.File
import java.util.concurrent.Callable

@Command(
    name = "review",
    description = ["Run code review on an Android/Kotlin project"],
    mixinStandardHelpOptions = true
)
class ReviewCommand : Callable<Int> {

    @Parameters(
        index = "0",
        description = ["Path to the project directory"],
        defaultValue = "."
    )
    lateinit var projectPath: String

    @Option(
        names = ["-c", "--config"],
        description = ["Path to config file (default: .boyocodereview.yml)"]
    )
    var configFile: String? = null

    @Option(
        names = ["-r", "--rules"],
        description = ["Comma-separated list of rules to run"],
        split = ","
    )
    var rules: List<String>? = null

    @Option(
        names = ["-o", "--output"],
        description = ["Output format: console, json, markdown"]
    )
    var outputFormat: String = "console"

    @Option(
        names = ["--fail-on"],
        description = ["Fail on severity: error, warning, info"]
    )
    var failOn: String? = null

    @Option(
        names = ["--coverage-threshold"],
        description = ["Override coverage threshold (0-100)"]
    )
    var coverageThreshold: Double? = null

    @Option(
        names = ["-v", "--verbose"],
        description = ["Enable verbose output"]
    )
    var verbose: Boolean = false

    @Option(
        names = ["--no-color"],
        description = ["Disable colored output"]
    )
    var noColor: Boolean = false

    @Option(
        names = ["--ai-provider"],
        description = ["AI provider for enhanced review: claude, openai, gemini, none"]
    )
    var aiProvider: String? = null

    @Option(
        names = ["--ai-api-key"],
        description = ["API key for the AI provider (or set CLAUDE_API_KEY / OPENAI_API_KEY / GEMINI_API_KEY)"]
    )
    var aiApiKey: String? = null

    @Option(
        names = ["--ai-model"],
        description = ["AI model to use (defaults: claude-sonnet-4-6, gpt-4o, gemini-1.5-pro)"]
    )
    var aiModel: String? = null

    override fun call(): Int {
        ConsoleOutput.setColorsEnabled(!noColor)

        // Resolve project path
        val projectDir = File(projectPath).absoluteFile
        if (!projectDir.exists()) {
            ConsoleOutput.error("Project directory not found: $projectPath")
            return 1
        }

        if (!projectDir.isDirectory) {
            ConsoleOutput.error("Not a directory: $projectPath")
            return 1
        }

        // Load configuration
        val config = try {
            if (configFile != null) {
                ConfigLoader.load(File(configFile!!))
            } else {
                ConfigLoader.loadFromProject(projectDir)
            }
        } catch (e: Exception) {
            ConsoleOutput.error("Failed to load config: ${e.message}")
            return 1
        }

        // Apply overrides
        val effectiveConfig = applyOverrides(config)

        // Get enabled rules count
        val enabledRules = if (rules != null) {
            rules!!.size
        } else {
            RuleRegistry.getAll().count { effectiveConfig.isRuleEnabled(it.id) }
        }

        // Print header
        val configPath = configFile ?: ConfigLoader.getConfigPath(projectDir).let {
            if (it.exists()) it.name else null
        }
        ConsoleOutput.printHeader(projectDir.absolutePath, configPath, enabledRules)

        // Build AI config from CLI overrides (takes priority over file config)
        val aiConfig = buildAiConfig(effectiveConfig)

        // Run review
        val engine = ReviewEngine(effectiveConfig, verbose, aiConfig)
        val result = if (rules != null) {
            engine.reviewWithRules(projectDir, rules!!)
        } else {
            engine.review(projectDir)
        }

        // Output results
        when (outputFormat.lowercase()) {
            "console" -> ConsoleOutput.printResult(result)
            "json" -> printJsonResult(result)
            "markdown" -> printMarkdownResult(result)
            else -> {
                ConsoleOutput.error("Unknown output format: $outputFormat")
                return 1
            }
        }

        // Determine exit code based on failOn severity
        val failOnSeverity = failOn?.let { Severity.fromString(it) }
            ?: effectiveConfig.getFailOnSeverity()

        return when (failOnSeverity) {
            Severity.ERROR -> if (result.errorCount > 0) 1 else 0
            Severity.WARNING -> if (result.errorCount > 0 || result.warningCount > 0) 1 else 0
            Severity.INFO -> if (result.violations.isNotEmpty()) 1 else 0
        }
    }

    private fun applyOverrides(config: ReviewConfig): ReviewConfig {
        // For now, we don't mutate config - just use command line overrides
        // Coverage threshold override would require more complex config manipulation
        return config
    }

    private fun buildAiConfig(config: ReviewConfig): AiConfig? {
        // If no AI flags provided, use config file settings as-is
        if (aiProvider == null && aiApiKey == null && aiModel == null) return null

        val base = config.ai
        return AiConfig(
            provider = aiProvider ?: base.provider,
            apiKey = aiApiKey ?: base.apiKey,
            model = aiModel ?: base.model,
            enabled = base.enabled,
            maxFilesPerRequest = base.maxFilesPerRequest
        )
    }

    private fun printJsonResult(result: io.github.boyocodereview.core.models.ReviewResult) {
        val json = buildString {
            appendLine("{")
            appendLine("""  "projectPath": "${result.projectPath}",""")
            appendLine("""  "passed": ${result.passed},""")
            appendLine("""  "duration": ${result.duration},""")
            appendLine("""  "stats": {""")
            appendLine("""    "filesAnalyzed": ${result.stats.filesAnalyzed},""")
            appendLine("""    "linesOfCode": ${result.stats.linesOfCode},""")
            appendLine("""    "rulesExecuted": ${result.stats.rulesExecuted},""")
            appendLine("""    "errors": ${result.errorCount},""")
            appendLine("""    "warnings": ${result.warningCount},""")
            appendLine("""    "info": ${result.infoCount}""")
            appendLine("  },")
            appendLine("""  "violations": [""")
            
            result.violations.forEachIndexed { index, v ->
                val comma = if (index < result.violations.size - 1) "," else ""
                appendLine("""    {""")
                appendLine("""      "ruleId": "${v.ruleId}",""")
                appendLine("""      "severity": "${v.severity}",""")
                appendLine("""      "message": "${v.message.replace("\"", "\\\"")}",""")
                appendLine("""      "file": ${v.file?.let { "\"$it\"" } ?: "null"},""")
                appendLine("""      "line": ${v.line ?: "null"}""")
                appendLine("""    }$comma""")
            }
            
            appendLine("  ]")
            appendLine("}")
        }
        println(json)
    }

    private fun printMarkdownResult(result: io.github.boyocodereview.core.models.ReviewResult) {
        println("# Code Review Report")
        println()
        println("**Project:** `${result.projectPath}`")
        println()
        println("## Summary")
        println()
        println("| Metric | Value |")
        println("|--------|-------|")
        println("| Files Analyzed | ${result.stats.filesAnalyzed} |")
        println("| Lines of Code | ${result.stats.linesOfCode} |")
        println("| Rules Executed | ${result.stats.rulesExecuted} |")
        println("| Errors | ${result.errorCount} |")
        println("| Warnings | ${result.warningCount} |")
        println("| Info | ${result.infoCount} |")
        println()
        
        if (result.violations.isNotEmpty()) {
            println("## Issues")
            println()
            
            for (severity in listOf(Severity.ERROR, Severity.WARNING, Severity.INFO)) {
                val issues = result.violations.filter { it.severity == severity }
                if (issues.isNotEmpty()) {
                    println("### ${severity.symbol} ${severity.name}s (${issues.size})")
                    println()
                    
                    for (v in issues) {
                        println("- **${v.ruleId}**: ${v.message}")
                        if (v.file != null) {
                            println("  - Location: `${v.file}:${v.line ?: ""}`")
                        }
                        if (v.suggestion != null) {
                            println("  - 💡 ${v.suggestion}")
                        }
                        println()
                    }
                }
            }
        }
        
        println("---")
        println()
        println(if (result.passed) "✅ **Review PASSED**" else "❌ **Review FAILED**")
    }
}
