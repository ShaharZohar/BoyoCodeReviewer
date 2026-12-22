package io.github.boyocodereview.core.config

import io.github.boyocodereview.core.models.Severity
import io.github.boyocodereview.core.rules.RuleConfig
import kotlinx.serialization.Serializable

/**
 * Main configuration for boyo-review.
 */
@Serializable
data class ReviewConfig(
    val version: Int = 1,
    val failOn: String = "error",
    val output: OutputConfig = OutputConfig(),
    val ai: AiConfig = AiConfig(),
    val rules: Map<String, RuleConfigYaml> = emptyMap()
) {
    fun getFailOnSeverity(): Severity = Severity.fromString(failOn)
    
    fun getRuleConfig(ruleId: String): RuleConfig {
        val yaml = rules[ruleId] ?: return RuleConfig()
        return RuleConfig(
            enabled = yaml.enabled,
            severity = yaml.severity?.let { Severity.fromString(it) },
            options = yaml.options
        )
    }
    
    fun isRuleEnabled(ruleId: String): Boolean {
        return rules[ruleId]?.enabled ?: true
    }
}

@Serializable
data class OutputConfig(
    val format: String = "console",
    val colors: Boolean = true,
    val verbose: Boolean = false
)

/**
 * Configuration for AI-powered code review.
 *
 * Supported providers: claude, openai, gemini, none
 * API keys can also be set via environment variables:
 *   CLAUDE_API_KEY, OPENAI_API_KEY, GEMINI_API_KEY
 *
 * Example YAML:
 *   ai:
 *     provider: claude
 *     model: claude-sonnet-4-6
 *     enabled: true
 *     maxFilesPerRequest: 5
 */
@Serializable
data class AiConfig(
    val provider: String = "none",
    val apiKey: String = "",
    val model: String = "",
    val enabled: Boolean = true,
    val maxFilesPerRequest: Int = 5
) {
    fun isEnabled(): Boolean = enabled && provider.lowercase() != "none"

    fun resolvedApiKey(): String {
        if (apiKey.isNotBlank()) return apiKey
        return when (provider.lowercase()) {
            "claude" -> System.getenv("CLAUDE_API_KEY") ?: ""
            "openai" -> System.getenv("OPENAI_API_KEY") ?: ""
            "gemini" -> System.getenv("GEMINI_API_KEY") ?: ""
            else -> ""
        }
    }

    fun resolvedModel(): String {
        if (model.isNotBlank()) return model
        return when (provider.lowercase()) {
            "claude" -> "claude-sonnet-4-6"
            "openai" -> "gpt-4o"
            "gemini" -> "gemini-1.5-pro"
            else -> ""
        }
    }
}

@Serializable
data class RuleConfigYaml(
    val enabled: Boolean = true,
    val severity: String? = null,
    val threshold: Double? = null,
    val maxLines: Int? = null,
    val options: Map<String, @Serializable(with = AnySerializer::class) Any> = emptyMap()
) {
    // Merge specific fields into options for backward compatibility
    fun toRuleConfig(): RuleConfig {
        val mergedOptions = options.toMutableMap()
        threshold?.let { mergedOptions["threshold"] = it }
        maxLines?.let { mergedOptions["maxLines"] = it }
        
        return RuleConfig(
            enabled = enabled,
            severity = severity?.let { Severity.fromString(it) },
            options = mergedOptions
        )
    }
}

// Custom serializer for Any type
object AnySerializer : kotlinx.serialization.KSerializer<Any> {
    override val descriptor = kotlinx.serialization.descriptors.buildClassSerialDescriptor("Any")
    
    override fun serialize(encoder: kotlinx.serialization.encoding.Encoder, value: Any) {
        when (value) {
            is String -> encoder.encodeString(value)
            is Int -> encoder.encodeInt(value)
            is Long -> encoder.encodeLong(value)
            is Double -> encoder.encodeDouble(value)
            is Boolean -> encoder.encodeBoolean(value)
            else -> encoder.encodeString(value.toString())
        }
    }
    
    override fun deserialize(decoder: kotlinx.serialization.encoding.Decoder): Any {
        return decoder.decodeString()
    }
}
