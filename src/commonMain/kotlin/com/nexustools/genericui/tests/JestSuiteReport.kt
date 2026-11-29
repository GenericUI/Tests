package com.nexustools.genericui.tests

import com.nexustools.genericui.enums.system.BackendTarget
import com.nexustools.knode.jest.runner.JestRunReport
import com.nexustools.knode.jest.runner.JestTestStatus

/**
 * Aggregated report produced by `JestElectricRunner.runSuite` / `describe`, wrapping
 * `knode:jest`'s [JestRunReport].
 */
data class JestSuiteReport(
    val suiteName: String,
    val results: List<JestTestResult>,
    val totalCount: Int = results.size,
    val passedCount: Int = results.count { it.passed },
    val failedCount: Int = results.count { !it.passed && !it.skipped },
    val skippedCount: Int = results.count { it.skipped },
    val todoCount: Int = results.count { it.status == JestTestStatus.TODO },
    val allPassed: Boolean = results.none { !it.passed && !it.skipped },
    val backendName: String = "",
    val backendTarget: BackendTarget? = null,
    val knodeReport: JestRunReport? = null
) {
    fun formatSummary(): String = buildString {
        appendLine("JestElectric Suite: $suiteName ($passedCount/$totalCount passed, $failedCount failed, $skippedCount skipped)")
        for (res in results) {
            val badge = when (res.status) {
                JestTestStatus.PASSED -> "PASS"
                JestTestStatus.SKIPPED -> "SKIP"
                JestTestStatus.TODO -> "TODO"
                JestTestStatus.FAILED -> "FAIL"
            }
            appendLine("  [$badge] ${res.fullName} (${res.durationMs}ms)")
            if (!res.passed && !res.skipped && !res.failureMessage.isNullOrBlank()) {
                appendLine("         ${res.failureMessage}")
            }
        }
    }

    /**
     * Throws an [AssertionError] summarizing any failing test in [results].
     */
    fun assertAllPassed() {
        if (!allPassed) {
            val failedSummary = results.filter { !it.passed && !it.skipped }.joinToString("\n\n") { res ->
                val err = res.error
                val trace = err?.stackTraceToString()
                    ?: res.failureMessage
                    ?: "Unknown test failure"
                "FAILED: ${res.fullName}\n$trace"
            }
            throw AssertionError("JestElectric suite '$suiteName' had $failedCount failure(s):\n$failedSummary")
        }
    }

    companion object {
        fun fromRunReport(
            suiteName: String,
            runReport: JestRunReport,
            backendName: String = "",
            backendTarget: BackendTarget? = null
        ): JestSuiteReport {
            val outcomes = runReport.outcomes
            val mapped = outcomes.map { JestTestResult.fromOutcome(it) }
            val passed = outcomes.count { it.status == JestTestStatus.PASSED }
            val failed = outcomes.count { it.status == JestTestStatus.FAILED }
            val skipped = outcomes.count { it.status == JestTestStatus.SKIPPED || it.status == JestTestStatus.TODO }
            val todos = outcomes.count { it.status == JestTestStatus.TODO }
            return JestSuiteReport(
                suiteName = suiteName,
                results = mapped,
                totalCount = outcomes.size,
                passedCount = passed,
                failedCount = failed,
                skippedCount = skipped,
                todoCount = todos,
                allPassed = runReport.allPassed && failed == 0,
                backendName = backendName,
                backendTarget = backendTarget,
                knodeReport = runReport
            )
        }
    }
}
