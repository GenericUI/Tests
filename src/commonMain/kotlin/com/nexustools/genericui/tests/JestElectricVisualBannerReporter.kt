package com.nexustools.genericui.tests

import com.nexustools.knode.jest.dsl.JestTestCase
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.reporter.JestReporter
import com.nexustools.knode.jest.runner.JestRunConfig
import com.nexustools.knode.jest.runner.JestRunReport
import com.nexustools.knode.jest.runner.JestTestOutcome
import com.nexustools.knode.jest.runner.JestTestStatus

/**
 * `knode:jest` [JestReporter] bridging suite/test lifecycle updates onto [JestElectricRunnerNativeImpl]
 * visual status banners (e.g. Win32 window title/HUD, Swing test banner).
 */
class JestElectricVisualBannerReporter(
    private val runnerImpl: JestElectricRunnerNativeImpl
) : JestReporter {

    override fun onRunStart(totalSuites: Int, totalTests: Int, config: JestRunConfig) {
        runnerImpl.updateVisualTestBanner("Suite Start", "RUNNING ($totalTests tests)")
    }

    override fun onSuiteStart(suite: JestSuiteNode) {
        runnerImpl.updateVisualTestBanner(suite.name, "SUITE")
    }

    override fun onTestStart(test: JestTestCase) {
        runnerImpl.updateVisualTestBanner(test.fullName, "RUNNING")
    }

    override fun onTestComplete(outcome: JestTestOutcome) {
        val status = when (outcome.status) {
            JestTestStatus.PASSED -> "PASS"
            JestTestStatus.FAILED -> "FAIL"
            JestTestStatus.SKIPPED -> "SKIP"
            JestTestStatus.TODO -> "TODO"
        }
        runnerImpl.updateVisualTestBanner(outcome.fullName, status)
    }

    override fun onSuiteComplete(suite: JestSuiteNode, outcomes: List<JestTestOutcome>) {
        val failed = outcomes.count { it.status == JestTestStatus.FAILED }
        val bannerStatus = if (failed == 0) "SUITE PASS" else "SUITE FAIL ($failed)"
        runnerImpl.updateVisualTestBanner(suite.name, bannerStatus)
    }

    override fun onRunComplete(report: JestRunReport) {
        val status = if (report.allPassed) "DONE PASS" else "DONE FAIL (${report.failedCount})"
        runnerImpl.updateVisualTestBanner("JestElectric Run", status)
    }
}
