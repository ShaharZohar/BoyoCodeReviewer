package io.github.boyocodereview.core.config

import com.charleskorn.kaml.Yaml
import com.charleskorn.kaml.YamlConfiguration
import java.io.File

/**
 * Loads and parses configuration files.
 */
object ConfigLoader {
    
    private val yaml = Yaml(
        configuration = YamlConfiguration(
            strictMode = false
        )
    )
    
    private val defaultConfigNames = listOf(
        ".boyocodereview.yml",
        ".boyocodereview.yaml",
        "boyocodereview.yml",
        "boyocodereview.yaml"
    )
    
    /**
     * Load configuration from the given file.
     */
    fun load(configFile: File): ReviewConfig {
        if (!configFile.exists()) {
            throw IllegalArgumentException("Config file not found: ${configFile.path}")
        }
        
        return try {
            val content = configFile.readText()
            yaml.decodeFromString(ReviewConfig.serializer(), content)
        } catch (e: Exception) {
            throw IllegalArgumentException("Failed to parse config file: ${e.message}")
        }
    }
    
    /**
     * Find and load configuration from the project directory.
     * Falls back to default configuration if no file found.
     */
    fun loadFromProject(projectDir: File): ReviewConfig {
        // Look for config file in project directory
        for (name in defaultConfigNames) {
            val configFile = File(projectDir, name)
            if (configFile.exists()) {
                return load(configFile)
            }
        }
        
        // Return default configuration
        return ReviewConfig()
    }
    
    /**
     * Create a default configuration file.
     */
    fun createDefault(targetDir: File, preset: ConfigPreset = ConfigPreset.ANDROID): File {
        val configFile = File(targetDir, ".boyocodereview.yml")
        configFile.writeText(preset.content)
        return configFile
    }
    
    /**
     * Get the path where config would be created/found.
     */
    fun getConfigPath(projectDir: File): File {
        for (name in defaultConfigNames) {
            val configFile = File(projectDir, name)
            if (configFile.exists()) {
                return configFile
            }
        }
        return File(projectDir, defaultConfigNames.first())
    }
}

/**
 * Preset configurations for different project types.
 */
enum class ConfigPreset(val content: String) {
    ANDROID("""
        # BoyoCodeReviewer Configuration
        # Documentation: https://github.com/example/boyo-review
        
        version: 1
        
        # Fail the review if issues of this severity or higher are found
        # Options: error, warning, info
        failOn: error
        
        # Output settings
        output:
          format: console  # console, json, html, markdown
          colors: true
          verbose: false
        
        # Rule configurations
        rules:
          # Code coverage threshold
          coverage.minimum:
            enabled: true
            severity: error
            threshold: 70.0
        
          # Method length limits
          complexity.method-length:
            enabled: true
            severity: warning
            maxLines: 50
            excludeComments: true
        
          # Naming conventions
          naming.convention:
            enabled: true
            severity: warning
            checkClasses: true
            checkFunctions: true
            checkConstants: true
        
          # Security: detect hardcoded secrets
          security.hardcoded-secrets:
            enabled: true
            severity: error
            minLength: 8
        
          # Style: TODO comments
          style.todo-comments:
            enabled: true
            severity: info
            markers:
              - TODO
              - FIXME
              - HACK
              - XXX
        
          # Style: empty blocks
          style.empty-blocks:
            enabled: true
            severity: warning
            allowEmptyCatch: false
    """.trimIndent()),
    
    LIBRARY("""
        # BoyoCodeReviewer Configuration for Libraries
        
        version: 1
        failOn: error
        
        output:
          format: console
          colors: true
          verbose: false
        
        rules:
          coverage.minimum:
            enabled: true
            severity: error
            threshold: 80.0  # Higher threshold for libraries
        
          complexity.method-length:
            enabled: true
            severity: warning
            maxLines: 40
        
          naming.convention:
            enabled: true
            severity: error  # Stricter for public APIs
        
          security.hardcoded-secrets:
            enabled: true
            severity: error
        
          style.todo-comments:
            enabled: true
            severity: warning  # Stricter for libraries
        
          style.empty-blocks:
            enabled: true
            severity: error
    """.trimIndent()),
    
    MINIMAL("""
        # Minimal BoyoCodeReviewer Configuration
        
        version: 1
        failOn: error
        
        output:
          format: console
          colors: true
        
        rules:
          security.hardcoded-secrets:
            enabled: true
            severity: error
        
          style.empty-blocks:
            enabled: true
            severity: warning
    """.trimIndent())
}
