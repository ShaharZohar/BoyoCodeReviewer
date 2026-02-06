package io.github.boyocodereview.core.rules

import io.github.boyocodereview.core.models.*

/**
 * Base interface for all review rules.
 * 
 * Developers can select which rules to enable in their configuration.
 */
interface Rule {
    /** Unique identifier for the rule (e.g., "coverage.minimum") */
    val id: String
    
    /** Human-readable name */
    val name: String
    
    /** Detailed description of what this rule checks */
    val description: String
    
    /** Default severity level */
    val defaultSeverity: Severity
    
    /** Rule category for organization */
    val category: Category
    
    /**
     * Evaluate the rule against the given context.
     * 
     * @param context Contains project info, source files, and config
     * @return List of violations found (empty if passed)
     */
    fun evaluate(context: RuleContext): List<RuleViolation>
}

/**
 * Context provided to rules during evaluation.
 */
data class RuleContext(
    val projectPath: String,
    val sourceFiles: List<SourceFile>,
    val testFiles: List<SourceFile>,
    val config: RuleConfig
)

/**
 * Configuration for a specific rule.
 */
data class RuleConfig(
    val enabled: Boolean = true,
    val severity: Severity? = null,
    val options: Map<String, Any> = emptyMap()
) {
    fun getInt(key: String, default: Int): Int {
        return (options[key] as? Number)?.toInt() ?: default
    }
    
    fun getDouble(key: String, default: Double): Double {
        return (options[key] as? Number)?.toDouble() ?: default
    }
    
    fun getString(key: String, default: String): String {
        return options[key]?.toString() ?: default
    }
    
    fun getBoolean(key: String, default: Boolean): Boolean {
        return options[key] as? Boolean ?: default
    }
    
    fun getStringList(key: String, default: List<String>): List<String> {
        @Suppress("UNCHECKED_CAST")
        return options[key] as? List<String> ?: default
    }
}
