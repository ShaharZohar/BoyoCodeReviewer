package io.github.boyocodereview.core.models

/**
 * Result of a complete code review.
 */
data class ReviewResult(
    val projectPath: String,
    val violations: List<RuleViolation>,
    val stats: ReviewStats,
    val duration: Long
) {
    val passed: Boolean
        get() = violations.none { it.severity == Severity.ERROR }

    val errorCount: Int
        get() = violations.count { it.severity == Severity.ERROR }

    val warningCount: Int
        get() = violations.count { it.severity == Severity.WARNING }

    val infoCount: Int
        get() = violations.count { it.severity == Severity.INFO }
}

/**
 * Statistics about the reviewed code.
 */
data class ReviewStats(
    val filesAnalyzed: Int,
    val linesOfCode: Int,
    val rulesExecuted: Int,
    val testFilesFound: Int = 0,
    val sourceFilesFound: Int = 0,
    val coveragePercent: Double? = null
)
