package io.github.boyocodereview.cli.commands

import io.github.boyocodereview.cli.output.ConsoleOutput
import io.github.boyocodereview.core.models.Category
import io.github.boyocodereview.core.rules.RuleRegistry
import picocli.CommandLine.*
import java.util.concurrent.Callable

@Command(
    name = "rules",
    description = ["List and inspect available rules"],
    mixinStandardHelpOptions = true,
    subcommands = [
        RulesCommand.ListRulesCommand::class,
        RulesCommand.InfoCommand::class
    ]
)
class RulesCommand : Callable<Int> {

    override fun call(): Int {
        // Default to list
        return ListRulesCommand().call()
    }

    @Command(
        name = "list",
        description = ["List all available rules"],
        mixinStandardHelpOptions = true
    )
    class ListRulesCommand : Callable<Int> {

        @Option(
            names = ["-v", "--verbose"],
            description = ["Show detailed rule information"]
        )
        var verbose: Boolean = false

        @Option(
            names = ["--category"],
            description = ["Filter by category"]
        )
        var category: String? = null

        @Option(
            names = ["--no-color"],
            description = ["Disable colored output"]
        )
        var noColor: Boolean = false

        override fun call(): Int {
            ConsoleOutput.setColorsEnabled(!noColor)

            val rules = if (category != null) {
                val cat = Category.entries.find { 
                    it.name.equals(category, ignoreCase = true) 
                }
                if (cat == null) {
                    ConsoleOutput.error("Unknown category: $category")
                    ConsoleOutput.info("Available categories: ${Category.entries.joinToString { it.name.lowercase() }}")
                    return 1
                }
                RuleRegistry.getByCategory(cat)
            } else {
                RuleRegistry.getAll()
            }

            if (rules.isEmpty()) {
                ConsoleOutput.info("No rules found")
                return 0
            }

            println()
            println("${ConsoleOutput.BOLD}Available Rules (${rules.size})${ConsoleOutput.RESET}")
            println()

            // Group by category
            val grouped = rules.groupBy { it.category }

            for ((cat, catRules) in grouped.entries.sortedBy { it.key.ordinal }) {
                println("${ConsoleOutput.CYAN}${cat.displayName}${ConsoleOutput.RESET}")
                println()

                for (rule in catRules.sortedBy { it.id }) {
                    val severityColor = when (rule.defaultSeverity.name) {
                        "ERROR" -> ConsoleOutput.RED
                        "WARNING" -> ConsoleOutput.YELLOW
                        else -> ConsoleOutput.CYAN
                    }

                    println("  ${ConsoleOutput.BOLD}${rule.id}${ConsoleOutput.RESET}")
                    println("    ${rule.name}")
                    
                    if (verbose) {
                        println("    ${ConsoleOutput.DIM}${rule.description}${ConsoleOutput.RESET}")
                        println("    Severity: $severityColor${rule.defaultSeverity}${ConsoleOutput.RESET}")
                    }
                    println()
                }
            }

            return 0
        }
    }

    @Command(
        name = "info",
        description = ["Show detailed information about a rule"],
        mixinStandardHelpOptions = true
    )
    class InfoCommand : Callable<Int> {

        @Parameters(
            index = "0",
            description = ["Rule ID (e.g., coverage.minimum)"]
        )
        lateinit var ruleId: String

        @Option(
            names = ["--no-color"],
            description = ["Disable colored output"]
        )
        var noColor: Boolean = false

        override fun call(): Int {
            ConsoleOutput.setColorsEnabled(!noColor)

            val rule = RuleRegistry.get(ruleId)
            if (rule == null) {
                ConsoleOutput.error("Unknown rule: $ruleId")
                println()
                println("Available rules:")
                RuleRegistry.getAllIds().sorted().forEach { id ->
                    println("  - $id")
                }
                return 1
            }

            val severityColor = when (rule.defaultSeverity.name) {
                "ERROR" -> ConsoleOutput.RED
                "WARNING" -> ConsoleOutput.YELLOW
                else -> ConsoleOutput.CYAN
            }

            println()
            println("${ConsoleOutput.BOLD}${rule.id}${ConsoleOutput.RESET}")
            println()
            println("  Name:        ${rule.name}")
            println("  Category:    ${rule.category.displayName}")
            println("  Severity:    $severityColor${rule.defaultSeverity}${ConsoleOutput.RESET}")
            println()
            println("  ${ConsoleOutput.DIM}Description:${ConsoleOutput.RESET}")
            println("  ${rule.description}")
            println()
            
            // Show example config
            println("  ${ConsoleOutput.DIM}Example configuration:${ConsoleOutput.RESET}")
            println()
            println("  ${ConsoleOutput.CYAN}rules:${ConsoleOutput.RESET}")
            println("    ${ConsoleOutput.CYAN}${rule.id}:${ConsoleOutput.RESET}")
            println("      enabled: true")
            println("      severity: ${rule.defaultSeverity.name.lowercase()}")
            
            // Add rule-specific options hints
            when {
                rule.id.contains("coverage") -> {
                    println("      threshold: 70.0")
                }
                rule.id.contains("method-length") -> {
                    println("      maxLines: 50")
                    println("      excludeComments: true")
                }
                rule.id.contains("naming") -> {
                    println("      checkClasses: true")
                    println("      checkFunctions: true")
                    println("      checkConstants: true")
                }
                rule.id.contains("secrets") -> {
                    println("      minLength: 8")
                }
                rule.id.contains("todo") -> {
                    println("      markers:")
                    println("        - TODO")
                    println("        - FIXME")
                }
                rule.id.contains("empty-blocks") -> {
                    println("      allowEmptyCatch: false")
                }
            }
            println()

            return 0
        }
    }
}
