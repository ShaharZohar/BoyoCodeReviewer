package io.github.boyocodereview.core.ai

import io.github.boyocodereview.core.models.RuleViolation
import io.github.boyocodereview.core.models.SourceFile
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

/**
 * AI provider that uses the OpenAI API.
 *
 * API docs: https://platform.openai.com/docs/api-reference/chat
 * Default model: gpt-4o
 * Env var: OPENAI_API_KEY
 */
class OpenAiProvider(
    private val apiKey: String,
    private val model: String = "gpt-4o"
) : AiProvider {

    override val providerName = "openai"

    override fun analyze(files: List<SourceFile>, projectPath: String): List<RuleViolation> {
        if (apiKey.isBlank()) {
            System.err.println("  [AI] OpenAI: No API key provided. Set OPENAI_API_KEY or use --ai-api-key.")
            return emptyList()
        }

        return try {
            val prompt = buildPrompt(files, projectPath)
            val response = callApi(prompt)
            AiResponseParser.parse(response, providerName)
        } catch (e: Exception) {
            System.err.println("  [AI] OpenAI analysis failed: ${e.message}")
            emptyList()
        }
    }

    private fun callApi(prompt: String): String {
        val url = URL("https://api.openai.com/v1/chat/completions")
        val connection = url.openConnection() as HttpURLConnection

        try {
            connection.requestMethod = "POST"
            connection.setRequestProperty("Content-Type", "application/json")
            connection.setRequestProperty("Authorization", "Bearer $apiKey")
            connection.connectTimeout = 30_000
            connection.readTimeout = 60_000
            connection.doOutput = true

            val body = """
                {
                  "model": "$model",
                  "max_tokens": 4096,
                  "messages": [
                    {
                      "role": "system",
                      "content": "You are a senior Android/Kotlin security and code quality reviewer. Always respond with only a JSON array."
                    },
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
                System.err.println("  [AI] OpenAI API error $responseCode: $responseBody")
                return "[]"
            }

            return extractTextFromOpenAiResponse(responseBody)
        } finally {
            connection.disconnect()
        }
    }

    private fun extractTextFromOpenAiResponse(json: String): String {
        // OpenAI format: {"choices":[{"message":{"content":"..."}}]}
        val contentPattern = Regex(""""content"\s*:\s*"((?:[^"\\]|\\.)*)"""")
        return contentPattern.find(json)?.groupValues?.get(1)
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

        return """Analyze these Android/Kotlin source files from project: $projectPath

$fileContents

Review for: security vulnerabilities, code quality issues, Android-specific problems.

Return ONLY a JSON array. Each item: {"file":"path","line":N,"severity":"error|warning|info","message":"...","suggestion":"..."}
If no issues found return: []"""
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
