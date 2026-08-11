package io.github.boyocodereview.core.ai

import io.github.boyocodereview.core.config.AiConfig

/**
 * Creates the appropriate AiProvider based on configuration.
 */
object AiProviderFactory {

    fun create(config: AiConfig): AiProvider? {
        if (!config.isEnabled()) return null

        val apiKey = config.resolvedApiKey()
        val model = config.resolvedModel()

        return when (config.provider.lowercase()) {
            "claude" -> ClaudeAiProvider(apiKey, model)
            "openai" -> OpenAiProvider(apiKey, model)
            "gemini" -> GeminiAiProvider(apiKey, model)
            else -> {
                System.err.println("  [AI] Unknown provider '${config.provider}'. Supported: claude, openai, gemini")
                null
            }
        }
    }
}
