package io.github.boyocodereview.core.models

import java.io.File

/**
 * Represents a source file to be analyzed.
 */
data class SourceFile(
    val file: File,
    val relativePath: String,
    val content: String,
    val lines: List<String>,
    val language: Language
) {
    val lineCount: Int get() = lines.size
    val name: String get() = file.name
    val extension: String get() = file.extension

    enum class Language {
        KOTLIN, JAVA, XML, UNKNOWN
    }

    companion object {
        fun from(file: File, basePath: File): SourceFile {
            val content = file.readText()
            val relativePath = file.relativeTo(basePath).path
            val language = when (file.extension.lowercase()) {
                "kt", "kts" -> Language.KOTLIN
                "java" -> Language.JAVA
                "xml" -> Language.XML
                else -> Language.UNKNOWN
            }
            return SourceFile(
                file = file,
                relativePath = relativePath,
                content = content,
                lines = content.lines(),
                language = language
            )
        }
    }
}
