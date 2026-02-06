package io.github.boyocodereview.cli.commands

import io.github.boyocodereview.cli.output.ConsoleOutput
import io.github.boyocodereview.core.config.ConfigLoader
import io.github.boyocodereview.core.config.ConfigPreset
import picocli.CommandLine.*
import java.io.File
import java.util.concurrent.Callable

@Command(
    name = "init",
    description = ["Initialize boyo-review configuration in the project"],
    mixinStandardHelpOptions = true
)
class InitCommand : Callable<Int> {

    @Parameters(
        index = "0",
        description = ["Path to the project directory"],
        defaultValue = "."
    )
    lateinit var projectPath: String

    @Option(
        names = ["--preset"],
        description = ["Configuration preset: android, library, minimal"]
    )
    var preset: String = "android"

    @Option(
        names = ["-f", "--force"],
        description = ["Overwrite existing config file"]
    )
    var force: Boolean = false

    @Option(
        names = ["--no-color"],
        description = ["Disable colored output"]
    )
    var noColor: Boolean = false

    override fun call(): Int {
        ConsoleOutput.setColorsEnabled(!noColor)

        val projectDir = File(projectPath).absoluteFile
        if (!projectDir.exists()) {
            ConsoleOutput.error("Directory not found: $projectPath")
            return 1
        }

        if (!projectDir.isDirectory) {
            ConsoleOutput.error("Not a directory: $projectPath")
            return 1
        }

        // Check for existing config
        val existingConfig = ConfigLoader.getConfigPath(projectDir)
        if (existingConfig.exists() && !force) {
            ConsoleOutput.error("Config file already exists: ${existingConfig.name}")
            ConsoleOutput.info("Use --force to overwrite")
            return 1
        }

        // Determine preset
        val configPreset = when (preset.lowercase()) {
            "android" -> ConfigPreset.ANDROID
            "library" -> ConfigPreset.LIBRARY
            "minimal" -> ConfigPreset.MINIMAL
            else -> {
                ConsoleOutput.error("Unknown preset: $preset")
                ConsoleOutput.info("Available presets: android, library, minimal")
                return 1
            }
        }

        // Create config file
        try {
            val configFile = ConfigLoader.createDefault(projectDir, configPreset)
            ConsoleOutput.success("Created ${configFile.name}")
            println()
            println("Configuration initialized with '$preset' preset.")
            println()
            println("Next steps:")
            println("  1. Review and customize .boyocodereview.yml")
            println("  2. Run: boyo-review review .")
            println()
        } catch (e: Exception) {
            ConsoleOutput.error("Failed to create config: ${e.message}")
            return 1
        }

        return 0
    }
}
