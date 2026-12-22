package io.github.boyocodereview.core.ai

import io.github.boyocodereview.core.models.RuleViolation
import io.github.boyocodereview.core.models.SourceFile
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

/**
 * AI provider that uses the Anthropic Claude API.
 *
 * API docs: https://docs.anthropic.com/en/api/messages
 * Default model: claude-sonnet-4-6
 * Env var: CLAUDE_API_KEY
 */
class ClaudeAiProvider(
    private val apiKey: String,
    private val model: String = "claude-sonnet-4-6"
) : AiProvider {

    override val providerName = "claude"

    override fun analyze(files: List<SourceFile>, projectPath: String): List<RuleViolation> {
        if (apiKey.isBlank()) {
            System.err.println("  [AI] Claude: No API key provided. Set CLAUDE_API_KEY or use --ai-api-key.")
            return emptyList()
        }

        return try {
            val prompt = buildPrompt(files, projectPath)
            val response = callApi(prompt)
            AiResponseParser.parse(response, providerName)
        } catch (e: Exception) {
            System.err.println("  [AI] Claude analysis failed: ${e.message}")
            emptyList()
        }
    }

    private fun callApi(prompt: String): String {
        val url = URL("https://api.anthropic.com/v1/messages")
        val connection = url.openConnection() as HttpURLConnection

        try {
            connection.requestMethod = "POST"
            connection.setRequestProperty("Content-Type", "application/json")
            connection.setRequestProperty("x-api-key", apiKey)
            connection.setRequestProperty("anthropic-version", "2023-06-01")
            connection.connectTimeout = 30_000
            connection.readTimeout = 60_000
            connection.doOutput = true

            val body = """
                {
                  "model": "$model",
                  "max_tokens": 4096,
                  "messages": [
                    {
                      "role": "user",
                      "content": ${escapeJson(prompt)}
                    }
                  ]
                }
            """.trimIndent()

            OutputStreamWriter(connection.outputStream).use { it.write(body) }

            val responseCode = connection.responseCode
            val stream = if (responseCode in 200..299) connection.inputStream else connection.errorStream
            val responseBody = stream.bufferedReader().readText()

            if (responseCode !in 200..299) {
                System.err.println("  [AI] Claude API error $responseCode: $responseBody")
                return "[]"
            }

            // Extract text from Claude's response format: {"content": [{"type": "text", "text": "..."}]}
            return extractTextFromClaudeResponse(responseBody)
        } finally {
            connection.disconnect()
        }
    }

    private fun extractTextFromClaudeResponse(json: String): String {
        val textPattern = Regex(""""text"\s*:\s*"((?:[^"\\]|\\.)*)"""")
        return textPattern.find(json)?.groupValues?.get(1)
            ?.replace("\\n", "\n")
            ?.replace("\\\"", "\"")
            ?.replace("\\\\", "\\")
            ?: "[]"
    }

    private fun buildPrompt(files: List<SourceFile>, projectPath: String): String {
        val fileContents = files.joinToString("\n\n") { file ->
            val lines = file.lines.take(500)
            "=== ${file.relativePath} ===\n${lines.joinToString("\n")}"
        }

        return """You are a senior Android/Kotlin security and code quality reviewer.

Analyze the following source files from project: $projectPath

$fileContents

Review these files for:
1. Security vulnerabilities (injection, insecure crypto, data exposure, etc.)
2. Code quality issues (memory leaks, threading problems, etc.)
3. Android-specific issues (improper context usage, lifecycle problems, etc.)

Return ONLY a JSON array of issues. Each issue must have:
- "file": relative file path
- "line": line number (integer)
- "severity": "error", "warning", or "info"
- "message": concise description of the issue
- "suggestion": how to fix it

If no issues are found, return an empty array: []

Respond with ONLY the JSON array, no other text."""
    }

    private fun escapeJson(s: String): String {
        val escaped = s
            .replace("\\", "\\\\")
            .replace("\"", "\\\"")
            .replace("\n", "\\n")
            .replace("\r", "\\r")
            .replace("\t", "\\t")
        return "\"$escaped\""
    }
}
