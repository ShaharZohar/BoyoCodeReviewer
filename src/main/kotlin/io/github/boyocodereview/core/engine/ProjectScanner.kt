package io.github.boyocodereview.core.engine

import io.github.boyocodereview.core.models.SourceFile
import java.io.File

/**
 * Scans a project directory to find source and test files.
 */
class ProjectScanner(
    private val basePath: File
) {
    private val sourceDirectories = listOf(
        "src/main/kotlin",
        "src/main/java",
        "app/src/main/kotlin",
        "app/src/main/java"
    )

    private val testDirectories = listOf(
        "src/test/kotlin",
        "src/test/java",
        "src/androidTest/kotlin",
        "src/androidTest/java",
        "app/src/test/kotlin",
        "app/src/test/java",
        "app/src/androidTest/kotlin",
        "app/src/androidTest/java"
    )

    private val excludedDirs = setOf(
        "build", ".gradle", ".idea", "node_modules",
        ".git", "out", "target", "bin"
    )

    private val sourceExtensions = setOf("kt", "java", "xml")

    /**
     * Scan and return all source files.
     */
    fun scanSourceFiles(): List<SourceFile> {
        val files = mutableListOf<SourceFile>()

        // Try specific source directories first
        for (srcDir in sourceDirectories) {
            val dir = File(basePath, srcDir)
            if (dir.exists() && dir.isDirectory) {
                files.addAll(scanDirectory(dir))
            }
        }

        // If no specific dirs found, scan from base (but exclude test dirs)
        if (files.isEmpty()) {
            files.addAll(scanDirectory(basePath, excludeTest = true))
        }

        return files
    }

    /**
     * Scan and return all test files.
     */
    fun scanTestFiles(): List<SourceFile> {
        val files = mutableListOf<SourceFile>()

        for (testDir in testDirectories) {
            val dir = File(basePath, testDir)
            if (dir.exists() && dir.isDirectory) {
                files.addAll(scanDirectory(dir))
            }
        }

        return files
    }

    /**
     * Scan a directory recursively for source files.
     */
    private fun scanDirectory(dir: File, excludeTest: Boolean = false): List<SourceFile> {
        val files = mutableListOf<SourceFile>()

        dir.walkTopDown()
            .filter { it.isFile }
            .filter { it.extension.lowercase() in sourceExtensions }
            .filter { file ->
                // Check if any parent directory is excluded
                var parent = file.parentFile
                while (parent != null && parent != basePath) {
                    if (parent.name in excludedDirs) return@filter false
                    if (excludeTest && isTestDirectory(parent)) return@filter false
                    parent = parent.parentFile
                }
                true
            }
            .forEach { file ->
                try {
                    files.add(SourceFile.from(file, basePath))
                } catch (e: Exception) {
                    // Skip files that can't be read
                    System.err.println("Warning: Could not read file ${file.path}: ${e.message}")
                }
            }

        return files
    }

    private fun isTestDirectory(dir: File): Boolean {
        val path = dir.absolutePath.lowercase()
        return path.contains("/test/") || 
               path.contains("/androidtest/") ||
               path.endsWith("/test") ||
               path.endsWith("/androidtest")
    }

    /**
     * Get project statistics.
     */
    fun getStats(): ProjectStats {
        val sourceFiles = scanSourceFiles()
        val testFiles = scanTestFiles()

        return ProjectStats(
            sourceFileCount = sourceFiles.size,
            testFileCount = testFiles.size,
            kotlinFileCount = sourceFiles.count { it.language == SourceFile.Language.KOTLIN },
            javaFileCount = sourceFiles.count { it.language == SourceFile.Language.JAVA },
            xmlFileCount = sourceFiles.count { it.language == SourceFile.Language.XML },
            totalLinesOfCode = sourceFiles.sumOf { it.lineCount }
        )
    }

    data class ProjectStats(
        val sourceFileCount: Int,
        val testFileCount: Int,
        val kotlinFileCount: Int,
        val javaFileCount: Int,
        val xmlFileCount: Int,
        val totalLinesOfCode: Int
    )
}
