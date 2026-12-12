package com.nexustools.genericui.tests.webrunner

import com.nexustools.knode.codecs.BinaryObjectCodec
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.expect
import com.nexustools.knode.jest.dsl.jestSuite
import com.nexustools.knode.jest.runner.JestRunReport
import com.nexustools.knode.jest.runner.JestTestOutcome
import com.nexustools.knode.jest.runner.JestTestStatus
import java.io.File
import java.nio.file.Files

@JestSuite
val webTestCoverageSummarySuite: JestSuiteNode = jestSuite("WebTestCoverageSummaryTest") {

    it("serializes coverage summary JSON with and without window.__coverage__ snapshot") {
        val report = JestRunReport(
            outcomes = listOf(
                JestTestOutcome(
                    suiteName = "SuiteA",
                    testName = "passes",
                    fullName = "SuiteA > passes",
                    ancestors = listOf("SuiteA"),
                    status = JestTestStatus.PASSED,
                    durationMs = 12.5
                ),
                JestTestOutcome(
                    suiteName = "SuiteB",
                    testName = "fails",
                    fullName = "SuiteB > fails",
                    ancestors = listOf("SuiteB"),
                    status = JestTestStatus.FAILED,
                    durationMs = 4.0,
                    failureMessage = "boom"
                )
            ),
            durationMs = 16.5,
            startTimeMs = 1_700_000_000_000L
        )

        val withCoverageJson = WebTestExecutionSession.buildWebCoverageSummaryJson(
            runtime = "js",
            report = report,
            discoveredSuiteCount = 2,
            activeRuntime = "js",
            runtimeVerified = true,
            rawJsCoverageJson = """{"src/app.js":{"s":{"0":1}}}"""
        )
        val parsedWithCoverage = BinaryObjectCodec.jsonToValue(withCoverageJson)
        expect(parsedWithCoverage["runtime"]?.asString()).toBe("js")
        expect(parsedWithCoverage["activeRuntime"]?.asString()).toBe("js")
        expect(parsedWithCoverage["runtimeVerified"]?.asBoolean()).toBe(true)
        expect(parsedWithCoverage["suiteCount"]?.asInt()).toBe(2)
        expect(parsedWithCoverage["totalCount"]?.asInt()).toBe(2)
        expect(parsedWithCoverage["passedCount"]?.asInt()).toBe(1)
        expect(parsedWithCoverage["failedCount"]?.asInt()).toBe(1)
        expect(parsedWithCoverage["jsCoverage"]?.get("src/app.js")?.get("s")?.get("0")?.asInt()).toBe(1)

        val fallbackJson = WebTestExecutionSession.buildWebCoverageSummaryJson(
            runtime = "wasmJs",
            report = report,
            discoveredSuiteCount = 1,
            activeRuntime = "wasmJs",
            runtimeVerified = true,
            rawJsCoverageJson = "not-valid-json"
        )
        val parsedFallback = BinaryObjectCodec.jsonToValue(fallbackJson)
        expect(parsedFallback["runtime"]?.asString()).toBe("wasmJs")
        expect(parsedFallback["suiteCount"]?.asInt()).toBe(2)
        expect(parsedFallback["jsCoverage"]?.isNull).toBe(true)
    }

    it("writes web-coverage-summary.json when --coverageDir is supplied without altering exit code", timeoutMs = 45_000L) {
        val bundleDir = Files.createTempDirectory("web-runner-cov-bundle").toFile()
        val xmlDir = Files.createTempDirectory("web-runner-cov-xml").toFile()
        val coverageDir = Files.createTempDirectory("web-runner-cov-out").toFile()
        try {
            File(bundleDir, "test-harness.html").writeText(
                """
                <!DOCTYPE html>
                <html>
                <head><meta charset="UTF-8"></head>
                <body>
                  <script>
                    (function () {
                      window.__coverage__ = {
                        "bundle/app.js": { path: "bundle/app.js", s: { "0": 3 } }
                      };
                      var api = window.genericUiTest;
                      api.setActiveRuntime('js');
                      api.reportRunStart(1, 1, 'js');
                      api.reportSuiteStart('CoverageHookSuite');
                      api.reportTestResult({
                        suiteName: 'CoverageHookSuite',
                        testName: 'recordsCoverageSummary',
                        fullName: 'CoverageHookSuite > recordsCoverageSummary',
                        status: 'PASS',
                        durationMs: 3
                      });
                      api.reportRunComplete({ activeRuntime: 'js' });
                    })();
                  </script>
                </body>
                </html>
                """.trimIndent()
            )

            val exitCode = SwingWebViewTestRunnerMain.run(
                arrayOf(
                    "--runtime=js",
                    "--bundleDir=${bundleDir.absolutePath}",
                    "--junitXml=${xmlDir.absolutePath}",
                    "--coverageDir=${coverageDir.absolutePath}",
                    "--globalTimeoutMs=30000"
                )
            )
            expect(exitCode).toBe(0)

            val summaryFile = File(coverageDir, WebTestExecutionSession.COVERAGE_SUMMARY_FILE_NAME)
            expect(summaryFile.isFile).toBe(true)
            val parsed = BinaryObjectCodec.jsonToValue(summaryFile.readText())
            expect(parsed["runtime"]?.asString()).toBe("js")
            expect(parsed["activeRuntime"]?.asString()).toBe("js")
            expect(parsed["runtimeVerified"]?.asBoolean()).toBe(true)
            expect(parsed["suiteCount"]?.asInt()).toBe(1)
            expect(parsed["passedCount"]?.asInt()).toBe(1)
            expect(parsed["failedCount"]?.asInt()).toBe(0)
            expect(parsed["jsCoverage"]?.get("bundle/app.js")?.get("s")?.get("0")?.asInt()).toBe(3)
        } finally {
            bundleDir.deleteRecursively()
            xmlDir.deleteRecursively()
            coverageDir.deleteRecursively()
        }
    }
}
