package io.github.boyocodereview.cli.output

import io.github.boyocodereview.core.models.*

/**
 * Console output formatting with colors.
 */
object ConsoleOutput {
    
    // ANSI color codes
    const val RESET = "\u001B[0m"
    const val BOLD = "\u001B[1m"
    const val DIM = "\u001B[2m"
    const val RED = "\u001B[31m"
    const val GREEN = "\u001B[32m"
    const val YELLOW = "\u001B[33m"
    const val BLUE = "\u001B[34m"
    const val CYAN = "\u001B[36m"
    const val WHITE = "\u001B[37m"
    
    private var colorsEnabled = true
    
    fun setColorsEnabled(enabled: Boolean) {
        colorsEnabled = enabled
    }
    
    private fun color(code: String) = if (colorsEnabled) code else ""
    
    /**
     * Print the review result to console.
     */
    fun printResult(result: ReviewResult) {
        printSeparator()
        
        if (result.violations.isEmpty()) {
            println("${color(GREEN)}✅ No issues found!${color(RESET)}")
        } else {
            // Group by severity
            val grouped = result.violations.groupBy { it.severity }
            
            // Print errors first, then warnings, then info
            for (severity in listOf(Severity.ERROR, Severity.WARNING, Severity.INFO)) {
                grouped[severity]?.forEach { violation ->
                    printViolation(violation)
                    printSeparator()
                }
            }
        }
        
        // Summary
        printSummary(result)
    }
    
    /**
     * Print a single violation.
     */
    fun printViolation(violation: RuleViolation) {
        val severityColor = when (violation.severity) {
            Severity.ERROR -> color(RED)
            Severity.WARNING -> color(YELLOW)
            Severity.INFO -> color(CYAN)
        }
        
        println()
        println("$severityColor${violation.severity.symbol} ${violation.severity.name}${color(RESET)} [${color(BOLD)}${violation.ruleId}${color(RESET)}]")
        println("   ${violation.message}")
        
        if (violation.file != null) {
            val location = buildString {
                append(violation.file)
                if (violation.line != null) {
                    append(":${violation.line}")
                    if (violation.column != null) {
                        append(":${violation.column}")
                    }
                }
            }
            println("   ${color(DIM)}📄 $location${color(RESET)}")
        }
        
        if (violation.snippet != null) {
            println()
            violation.snippet.lines().forEach { line ->
                println("   ${color(DIM)}$line${color(RESET)}")
            }
        }
        
        if (violation.suggestion != null) {
            println()
            println("   💡 ${violation.suggestion}")
        }
    }
    
    /**
     * Print summary statistics.
     */
    fun printSummary(result: ReviewResult) {
        println()
        println("${color(BOLD)}📊 Summary${color(RESET)}")
        println("   ├─ Files analyzed: ${result.stats.filesAnalyzed}")
        println("   ├─ Lines of code:  ${result.stats.linesOfCode}")
        println("   ├─ Rules executed: ${result.stats.rulesExecuted}")
        println("   ├─ Errors:   ${color(if (result.errorCount > 0) RED else GREEN)}${result.errorCount}${color(RESET)}")
        println("   ├─ Warnings: ${color(if (result.warningCount > 0) YELLOW else GREEN)}${result.warningCount}${color(RESET)}")
        println("   └─ Info:     ${result.infoCount}")
        println()
        
        val durationSecs = result.duration / 1000.0
        println("   ${color(DIM)}Completed in %.2fs${color(RESET)}".format(durationSecs))
        println()
        
        if (result.passed) {
            println("${color(GREEN)}✅ Review PASSED${color(RESET)}")
        } else {
            println("${color(RED)}❌ Review FAILED (${result.errorCount} error(s) found)${color(RESET)}")
        }
    }
    
    /**
     * Print a horizontal separator.
     */
    fun printSeparator() {
        println("${color(DIM)}${"━".repeat(60)}${color(RESET)}")
    }
    
    /**
     * Print analyzing header.
     */
    fun printHeader(projectPath: String, configPath: String?, rulesCount: Int) {
        println()
        println("📁 Analyzing: ${color(CYAN)}$projectPath${color(RESET)}")
        if (configPath != null) {
            println("⚙️  Config: ${color(DIM)}$configPath${color(RESET)}")
        }
        println("🔍 Rules: ${color(BOLD)}$rulesCount${color(RESET)} enabled")
        println()
    }
    
    /**
     * Print an info message.
     */
    fun info(message: String) {
        println("${color(CYAN)}ℹ️  $message${color(RESET)}")
    }
    
    /**
     * Print a success message.
     */
    fun success(message: String) {
        println("${color(GREEN)}✅ $message${color(RESET)}")
    }
    
    /**
     * Print a warning message.
     */
    fun warning(message: String) {
        println("${color(YELLOW)}⚠️  $message${color(RESET)}")
    }
    
    /**
     * Print an error message.
     */
    fun error(message: String) {
        println("${color(RED)}❌ $message${color(RESET)}")
    }
}
