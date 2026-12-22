package io.github.boyocodereview.core.ai

import io.github.boyocodereview.core.models.RuleViolation
import io.github.boyocodereview.core.models.Severity

/**
 * Parses AI-returned JSON into RuleViolation objects.
 *
 * Expected JSON format from AI:
 * [
 *   {
 *     "file": "src/main/kotlin/Foo.kt",
 *     "line": 42,
 *     "severity": "warning",
 *     "message": "Description of the issue",
 *     "suggestion": "How to fix it"
 *   }
 * ]
 */
object AiResponseParser {

    fun parse(json: String, providerName: String): List<RuleViolation> {
        return try {
            parseViolations(json, providerName)
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun parseViolations(json: String, providerName: String): List<RuleViolation> {
        val violations = mutableListOf<RuleViolation>()

        // Extract the JSON array from the response (AI may wrap it in text)
        val arrayContent = extractJsonArray(json) ?: return emptyList()

        // Simple JSON array parser — avoids pulling in heavy deserialization for this use case
        val items = splitJsonObjects(arrayContent)

        for (item in items) {
            val file = extractString(item, "file")
            val line = extractInt(item, "line")
            val severityStr = extractString(item, "severity") ?: "warning"
            val message = extractString(item, "message") ?: continue
            val suggestion = extractString(item, "suggestion")

            val severity = when (severityStr.lowercase()) {
                "error" -> Severity.ERROR
                "info", "information" -> Severity.INFO
                else -> Severity.WARNING
            }

            violations.add(
                RuleViolation(
                    ruleId = "ai.$providerName.review",
                    ruleName = "AI Review ($providerName)",
                    severity = severity,
                    message = message,
                    file = file,
                    line = line,
                    suggestion = suggestion
                )
            )
        }

        return violations
    }

    /** Extract first JSON array [...] from a string that may contain surrounding text. */
    private fun extractJsonArray(text: String): String? {
        val start = text.indexOf('[')
        val end = text.lastIndexOf(']')
        if (start == -1 || end == -1 || end <= start) return null
        return text.substring(start, end + 1)
    }

    /** Naively split a JSON array string into individual object strings. */
    private fun splitJsonObjects(array: String): List<String> {
        val objects = mutableListOf<String>()
        var depth = 0
        var start = -1

        for (i in array.indices) {
            when (array[i]) {
                '{' -> {
                    if (depth == 0) start = i
                    depth++
                }
                '}' -> {
                    depth--
                    if (depth == 0 && start != -1) {
                        objects.add(array.substring(start, i + 1))
                        start = -1
                    }
                }
            }
        }

        return objects
    }

    private fun extractString(obj: String, key: String): String? {
        val pattern = Regex(""""$key"\s*:\s*"((?:[^"\\]|\\.)*)"""")
        return pattern.find(obj)?.groupValues?.get(1)?.let { unescape(it) }
    }

    private fun extractInt(obj: String, key: String): Int? {
        val pattern = Regex(""""$key"\s*:\s*(\d+)""")
        return pattern.find(obj)?.groupValues?.get(1)?.toIntOrNull()
    }

    private fun unescape(s: String): String =
        s.replace("\\n", "\n").replace("\\t", "\t").replace("\\\"", "\"").replace("\\\\", "\\")
}
