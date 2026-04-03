package io.github.boyocodereview.core.ai

import io.github.boyocodereview.core.models.RuleViolation
import io.github.boyocodereview.core.models.SourceFile

/**
 * Abstraction for AI-powered code review providers.
 *
 * Implementations make HTTP calls to the respective AI API and parse
 * the response into a list of RuleViolation objects.
 */
interface AiProvider {
    val providerName: String

    /**
     * Analyze source files and return a list of violations found by the AI.
     * Implementations must not throw — return an empty list on failure.
     */
    fun analyze(files: List<SourceFile>, projectPath: String): List<RuleViolation>
}
