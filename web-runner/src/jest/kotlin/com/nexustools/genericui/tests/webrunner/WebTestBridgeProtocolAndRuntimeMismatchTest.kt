package com.nexustools.genericui.tests.webrunner

import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.expect
import com.nexustools.knode.jest.dsl.jestSuite
import com.nexustools.knode.jest.runner.JestTestStatus
import java.io.File
import java.nio.file.Files

@JestSuite
val webTestBridgeAndRuntimeMismatchSuite: JestSuiteNode = jestSuite("WebTestBridgeProtocolAndRuntimeMismatchTest") {

    it("rejects wasmJs to js runtime mismatch and zero-executed-tests in protocol report") {
        val protocol = WebTestBridgeProtocol(requestedRuntime = "wasmJs")
        protocol.handleRuntimeCall("""{"action":"activeRuntime","requestedRuntime":"wasmJs","activeRuntime":"js"}""")
        expect(protocol.runtimeMismatchError).toBeNotNull()

        val mismatchReport = protocol.buildRunReport(
            startTimeMs = 1_000L,
            durationMs = 25.0,
            discoveredSuiteCount = 1,
            timedOut = false
        )
        expect(mismatchReport.allPassed).toBe(false)
        expect(mismatchReport.outcomes.any {
            it.status == JestTestStatus.FAILED && it.failureMessage.orEmpty().contains("wasmJs")
        }).toBe(true)

        val zeroTestsProtocol = WebTestBridgeProtocol(requestedRuntime = "js")
        zeroTestsProtocol.handleRuntimeCall("""{"action":"activeRuntime","requestedRuntime":"js","activeRuntime":"js"}""")
        zeroTestsProtocol.handleEventCall("""{"type":"runStart","totalSuites":2,"totalTests":3,"activeRuntime":"js"}""")
        zeroTestsProtocol.handleEventCall("""{"type":"runComplete","activeRuntime":"js"}""")
        val zeroReport = zeroTestsProtocol.buildRunReport(
            startTimeMs = 1_000L,
            durationMs = 10.0,
            discoveredSuiteCount = 2,
            timedOut = false
        )
        expect(zeroReport.allPassed).toBe(false)
        expect(zeroReport.outcomes.any { it.testName == "ZeroExecutedTestsGuard" }).toBe(true)
    }

    it("fails SwingWebView execution when wasmJs is requested but guest falls back to js", timeoutMs = 45_000L) {
        val bundleDir = Files.createTempDirectory("web-runner-mismatch-bundle").toFile()
        val xmlDir = Files.createTempDirectory("web-runner-mismatch-xml").toFile()
        try {
            File(bundleDir, "test-harness.html").writeText(
                """
                <!DOCTYPE html>
                <html>
                <head>
                  <meta charset="UTF-8">
                  <script>
                    window.__earlyBridgeOk = Boolean(
                      window.genericUiTest &&
                      window.genericUi &&
                      typeof window.genericUi.callCommunicationFunction === 'function'
                    );
                    window.genericUiTest.setActiveRuntime('js');
                    window.genericUiTest.reportRunStart(1, 1, 'js');
                    window.genericUiTest.reportSuiteStart('FallbackSuite');
                    window.genericUiTest.reportTestResult({
                      suiteName: 'FallbackSuite',
                      testName: 'shouldBeRejectedBecauseJsRanForWasmJs',
                      fullName: 'FallbackSuite > shouldBeRejectedBecauseJsRanForWasmJs',
                      status: 'PASS',
                      durationMs: 1
                    });
                    window.genericUiTest.reportRunComplete({ activeRuntime: 'js' });
                  </script>
                </head>
                <body>fallback</body>
                </html>
                """.trimIndent()
            )

            val exitCode = SwingWebViewTestRunnerMain.run(
                arrayOf(
                    "--runtime=wasmJs",
                    "--bundleDir=${bundleDir.absolutePath}",
                    "--junitXml=${xmlDir.absolutePath}",
                    "--globalTimeoutMs=30000"
                )
            )
            expect(exitCode != 0).toBe(true)

            val resultsXml = File(xmlDir, "TEST-results.xml")
            expect(resultsXml.isFile).toBe(true)
            val xmlContent = resultsXml.readText()
            expect(xmlContent.contains("RuntimeVerification")).toBe(true)
            expect(xmlContent.contains("wasmJs")).toBe(true)
        } finally {
            bundleDir.deleteRecursively()
            xmlDir.deleteRecursively()
        }
    }

    it("executes SwingWebView test session with preload APIs ready at line 1 and emits valid JUnit XML", timeoutMs = 45_000L) {
        val bundleDir = Files.createTempDirectory("web-runner-pass-bundle").toFile()
        val xmlDir = Files.createTempDirectory("web-runner-pass-xml").toFile()
        try {
            File(bundleDir, "test-harness.html").writeText(
                """
                <!DOCTYPE html>
                <html>
                <head>
                  <meta charset="UTF-8">
                  <script>
                    window.__line1HasGenericUiTest = typeof window.genericUiTest === 'object' && window.genericUiTest !== null;
                    window.__line1DeferMainRunner = window.__KJEST_DEFER_MAIN_RUNNER__ === true;
                    window.__line1HasCommFn = typeof window.genericUi === 'object' && typeof window.genericUi.callCommunicationFunction === 'function';
                    window.__line1Requested = window.genericUiTest ? window.genericUiTest.getRequestedRuntime() : null;
                  </script>
                </head>
                <body style="margin:0;background:#101828;color:#f8fafc;">
                  <div id="box" style="width:120px;height:40px;background:#2563eb;">Hello Swing WebView</div>
                  <script>
                    (function () {
                      var api = window.genericUiTest;
                      api.setActiveRuntime('js');
                      api.resizeViewport(800, 600);
                      api.setColorScheme('dark');
                      var png = api.captureScreenshotPng();
                      var metrics = api.getDomMetrics('#box');
                      api.dispatchPointer('click', 20, 20, 0);
                      api.dispatchWheel(20, 20, 0, 12);
                      api.dispatchKey('keydown', 'Enter', 'Enter', 13);

                      var ok = window.__line1HasGenericUiTest &&
                        window.__line1DeferMainRunner &&
                        window.__line1HasCommFn &&
                        window.__line1Requested === 'js' &&
                        api.getActiveRuntime() === 'js' &&
                        typeof png === 'string' && png.length > 16 &&
                        metrics && metrics.activeRuntime === 'js';

                      api.reportRunStart(1, 1, 'js');
                      api.reportSuiteStart('PreloadAndBridgeSuite');
                      api.reportTestResult({
                        suiteName: 'PreloadAndBridgeSuite',
                        testName: 'verifiesPreloadAndHostHelpers',
                        fullName: 'PreloadAndBridgeSuite > verifiesPreloadAndHostHelpers',
                        status: ok ? 'PASS' : 'FAIL',
                        durationMs: 4,
                        errorMessage: ok ? null : 'Preload or bridge verification failed'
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
                    "--perTestTimeoutMs=10000",
                    "--globalTimeoutMs=30000",
                    "--width=800",
                    "--height=600"
                )
            )
            expect(exitCode).toBe(0)

            val combinedXml = File(xmlDir, "TEST-results.xml")
            val suiteXml = File(xmlDir, "TEST-PreloadAndBridgeSuite.xml")
            expect(combinedXml.isFile).toBe(true)
            expect(suiteXml.isFile).toBe(true)
            val combinedText = combinedXml.readText()
            expect(combinedText.contains("PreloadAndBridgeSuite")).toBe(true)
            expect(combinedText.contains("verifiesPreloadAndHostHelpers")).toBe(true)
            expect(combinedText.contains("""failures="0"""")).toBe(true)
        } finally {
            bundleDir.deleteRecursively()
            xmlDir.deleteRecursively()
        }
    }
}
