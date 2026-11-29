package com.nexustools.genericui.tests

import com.nexustools.knode.jest.runner.JestTestOutcome
import com.nexustools.knode.jest.runner.JestTestStatus

/**
 * Execution outcome of a single `it(...)` or `test(...)` block run via [JestElectricRunner],
 * backed by `knode:jest`'s [JestTestOutcome].
 */
data class JestTestResult(
    val suitePath: String,
    val testName: String,
    val passed: Boolean,
    val durationMs: Long,
    val failureMessage: String? = null,
    val error: Throwable? = null,
    val status: JestTestStatus = if (passed) JestTestStatus.PASSED else JestTestStatus.FAILED,
    val ancestors: List<String> = emptyList(),
    val retryCount: Int = 0,
    val outcome: JestTestOutcome? = null
) {
    val skipped: Boolean
        get() = status == JestTestStatus.SKIPPED || status == JestTestStatus.TODO

    val fullName: String
        get() = if (suitePath.isBlank()) testName else "$suitePath > $testName"

    companion object {
        fun fromOutcome(outcome: JestTestOutcome): JestTestResult {
            val suitePath = outcome.ancestors.joinToString(" > ")
            return JestTestResult(
                suitePath = suitePath,
                testName = outcome.testName,
                passed = outcome.status == JestTestStatus.PASSED,
                durationMs = outcome.durationMs.toLong().coerceAtLeast(0L),
                failureMessage = outcome.failureMessage,
                error = outcome.error,
                status = outcome.status,
                ancestors = outcome.ancestors,
                retryCount = outcome.retryCount,
                outcome = outcome
            )
        }
    }
}
