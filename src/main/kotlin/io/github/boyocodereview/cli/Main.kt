package io.github.boyocodereview.cli

import io.github.boyocodereview.cli.commands.InitCommand
import io.github.boyocodereview.cli.commands.ReviewCommand
import io.github.boyocodereview.cli.commands.RulesCommand
import io.github.boyocodereview.core.rules.*
import picocli.CommandLine
import picocli.CommandLine.Command
import picocli.CommandLine.Option
import kotlin.system.exitProcess

@Command(
    name = "boyo-review",
    description = ["Code review CLI for Android/Kotlin projects"],
    version = ["boyo-review 1.0.0"],
    mixinStandardHelpOptions = true,
    subcommands = [
        ReviewCommand::class,
        InitCommand::class,
        RulesCommand::class,
        CommandLine.HelpCommand::class
    ]
)
class BoyoCodeReviewerCli : Runnable {

    @Option(names = ["--no-color"], description = ["Disable colored output"])
    var noColor: Boolean = false

    override fun run() {
        // Print banner and help if no subcommand
        printBanner()
        CommandLine(this).usage(System.out)
    }

    companion object {
        fun printBanner() {
            val cyan = "\u001B[36m"
            val reset = "\u001B[0m"
            val bold = "\u001B[1m"

            println("""
                |$cyan╭─────────────────────────────────────────────────────────╮
                |│$bold           BoyoCodeReviewer v1.0.0$reset$cyan                          │
                |│        Code Review for Android Projects               │
                |╰─────────────────────────────────────────────────────────╯$reset
            """.trimMargin())
        }
    }
}

fun main(args: Array<String>) {
    // Register all built-in rules
    registerBuiltInRules()

    val cli = CommandLine(BoyoCodeReviewerCli())
        .setCaseInsensitiveEnumValuesAllowed(true)
        .setExecutionExceptionHandler { ex, _, _ ->
            System.err.println("\u001B[31mError: ${ex.message}\u001B[0m")
            1
        }

    val exitCode = cli.execute(*args)
    exitProcess(exitCode)
}

/**
 * Register all built-in rules with the registry.
 */
private fun registerBuiltInRules() {
    RuleRegistry.register(CodeCoverageRule())
    RuleRegistry.register(MethodLengthRule())
    RuleRegistry.register(NamingConventionRule())
    RuleRegistry.register(HardcodedSecretsRule())
    RuleRegistry.register(TodoRule())
    RuleRegistry.register(EmptyBlockRule())
    // Security module
    RuleRegistry.register(InsecureCryptoRule())
    RuleRegistry.register(InsecureNetworkRule())
    RuleRegistry.register(SqlInjectionRule())
    RuleRegistry.register(InsecureRandomRule())
    RuleRegistry.register(AndroidPermissionsRule())
}
