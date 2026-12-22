package io.github.boyocodereview.core.ai

import io.github.boyocodereview.core.models.RuleViolation
import io.github.boyocodereview.core.models.SourceFile
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

/**
 * AI provider that uses the Google Gemini API.
 *
 * API docs: https://ai.google.dev/api/generate-content
 * Default model: gemini-1.5-pro
 * Env var: GEMINI_API_KEY
 */
class GeminiAiProvider(
    private val apiKey: String,
    private val model: String = "gemini-1.5-pro"
) : AiProvider {

    override val providerName = "gemini"

    override fun analyze(files: List<SourceFile>, projectPath: String): List<RuleViolation> {
        if (apiKey.isBlank()) {
            System.err.println("  [AI] Gemini: No API key provided. Set GEMINI_API_KEY or use --ai-api-key.")
            return emptyList()
        }

        return try {
            val prompt = buildPrompt(files, projectPath)
            val response = callApi(prompt)
            AiResponseParser.parse(response, providerName)
        } catch (e: Exception) {
            System.err.println("  [AI] Gemini analysis failed: ${e.message}")
            emptyList()
        }
    }

    private fun callApi(prompt: String): String {
        val endpoint = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$apiKey"
        val url = URL(endpoint)
        val connection = url.openConnection() as HttpURLConnection

        try {
            connection.requestMethod = "POST"
            connection.setRequestProperty("Content-Type", "application/json")
            connection.connectTimeout = 30_000
            connection.readTimeout = 60_000
            connection.doOutput = true

            val body = """
                {
                  "contents": [
                    {
                      "parts": [
                        {
                          "text": ${escapeJson(prompt)}
                        }
                      ]
                    }
                  ],
                  "generationConfig": {
                    "maxOutputTokens": 4096
                  }
                }
            """.trimIndent()

            OutputStreamWriter(connection.outputStream).use { it.write(body) }

            val responseCode = connection.responseCode
            val stream = if (responseCode in 200..299) connection.inputStream else connection.errorStream
            val responseBody = stream.bufferedReader().readText()

            if (responseCode !in 200..299) {
                System.err.println("  [AI] Gemini API error $responseCode: $responseBody")
                return "[]"
            }

            return extractTextFromGeminiResponse(responseBody)
        } finally {
            connection.disconnect()
        }
    }

    private fun extractTextFromGeminiResponse(json: String): String {
        // Gemini format: {"candidates":[{"content":{"parts":[{"text":"..."}]}}]}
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
