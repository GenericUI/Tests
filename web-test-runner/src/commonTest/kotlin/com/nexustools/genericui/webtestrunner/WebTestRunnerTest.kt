package com.nexustools.genericui.webtestrunner

import com.nexustools.genericui.enums.bootstrap.BootstrapType
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

@JestSuite
val webTestRunnerSuite: JestSuiteNode = jestSuite("WebTestRunnerTest") {

    it("handles WebView bidirectional communication functions and events") {
        val controller = WebTestRunnerController()
        val webView = controller.webView

        var pingPayloadReceived = ""
        controller.registerHostFunction("hostPing") { payload ->
            pingPayloadReceived = payload
            "{\"reply\":\"pong\",\"echo\":${payload.ifEmpty { "\"\"" }}}"
        }
        expect(webView.hasCommunicationFunction("hostPing")).toBe(true)
        expect(webView.getCommunicationFunctionNames().contains("hostPing")).toBe(true)

        controller.loadWebHtml(
            """
            <!DOCTYPE html>
            <html>
            <head><title>Bridge Test</title></head>
            <body>
                <div id="bridge-output">idle</div>
                <script>
                    console.log("Bridge test guest initialized");
                    window.genericUi.registerCommunicationFunction("guestMultiply", function(payload) {
                        var num = parseInt(payload, 10) || 0;
                        return String(num * 3);
                    });
                    var res = window.genericUi.callCommunicationFunction("hostPing", "\"hello-host\"");
                    document.getElementById("bridge-output").textContent = res;
                    window.genericUi.postMessage("guest-ready-signal");
                </script>
            </body>
            </html>
            """.trimIndent(),
            baseUrl = "https://genericui.local/index.html"
        )

        expect(pingPayloadReceived).toBe("\"hello-host\"")
        expect(controller.evaluateJs("document.getElementById('bridge-output').textContent"))
            .toBe("{\"reply\":\"pong\",\"echo\":\"hello-host\"}")
        expect(controller.receivedWebMessages.contains("guest-ready-signal")).toBe(true)
        expect(controller.consoleMessages.any { it.message.contains("Bridge test guest initialized") }).toBe(true)

        val multiplied = controller.callGuestFunction("guestMultiply", "14")
        expect(multiplied).toBe("42")

        controller.unregisterHostFunction("hostPing")
        expect(webView.hasCommunicationFunction("hostPing")).toBe(false)
    }

    it("loads full GenericUI web build HTML and executes dynamic script") {
        val controller = WebTestRunnerController()

        controller.loadWebHtml(
            """
            <!DOCTYPE html>
            <html>
            <head>
                <meta charset="UTF-8">
                <title>GenericUI Web App</title>
                <script type="loader-js" src="app.js"></script>
                <link rel="resources" href="resources.json">
            </head>
            <body>
                <genericui:app></genericui:app>
                <script>
                    var loaderTag = document.querySelector('script[type="loader-js"]');
                    var appHost = document.querySelector('genericui:app');
                    if (loaderTag && appHost) {
                        var rootBox = document.createElement('div');
                        rootBox.id = 'genericui-mounted-root';
                        rootBox.className = 'container-fluid';
                        rootBox.textContent = 'Mounted from ' + loaderTag.getAttribute('src');
                        appHost.appendChild(rootBox);
                    }
                </script>
            </body>
            </html>
            """.trimIndent(),
            baseUrl = "file:///app/index.html"
        )

        expect(
            controller.waitForScreenLoad(
                requiredElementIds = listOf("genericui-mounted-root"),
                requiredSelectors = listOf("script[type=\"loader-js\"]", "genericui:app"),
                customPredicateJs = "document.getElementById('genericui-mounted-root').textContent.indexOf('app.js') >= 0"
            )
        ).toBe(true)
    }

    it("bridges guest describe/it/expect and executes WebView tests via JestRunnerEngine") {
        val controller = WebTestRunnerController()

        controller.loadWebHtml(
            """
            <!DOCTYPE html>
            <html>
            <body>
                <button id="counter-btn">Clicks: 0</button>
                <script>
                    var count = 0;
                    var btn = document.getElementById('counter-btn');
                    btn.addEventListener('click', function() {
                        count++;
                        btn.textContent = 'Clicks: ' + count;
                    });

                    describe('CounterButtonSuite', function() {
                        it('starts at zero', function() {
                            expect(document.getElementById('counter-btn').textContent).toBe('Clicks: 0');
                        });

                        it('increments when clicked', function() {
                            document.getElementById('counter-btn').click();
                            expect(document.getElementById('counter-btn').textContent).toBe('Clicks: 1');
                        });
                    });
                </script>
            </body>
            </html>
            """.trimIndent()
        )

        val suiteReport = controller.runRegisteredGuestTests()
        expect(suiteReport.totalCount).toBe(2)
        expect(suiteReport.passedCount).toBe(2)
        expect(suiteReport.failedCount).toBe(0)
        expect(suiteReport.allPassed).toBe(true)

        val inlineResult = controller.executeWebviewTest(
            testName = "Inline click verification",
            script = """
                document.getElementById('counter-btn').click();
                expect(document.getElementById('counter-btn').textContent).toBe('Clicks: 2');
            """.trimIndent()
        )
        expect(inlineResult.passed).toBe(true)
        expect(controller.recordedResults.size).toBe(3)
    }

    it("parses CLI config and formats desktop log and XML report") {
        val cliConfig = WebTestRunnerCliConfig.parse(
            listOf(
                "--web-dist", "build/dist/js/productionExecutable",
                "--entry", "index.html",
                "--filter", "CounterButtonSuite",
                "--log-path", "build/reports/desktop-tests.log",
                "--report-dir", "build/reports",
                "--timeout", "45000",
                "--headless"
            )
        )

        expect(cliConfig.webDistDir).toBe("build/dist/js/productionExecutable")
        expect(cliConfig.entryFile).toBe("index.html")
        expect(cliConfig.resolveLoadUrl()).toBe("build/dist/js/productionExecutable/index.html")
        expect(cliConfig.filterPattern).toBe("CounterButtonSuite")
        expect(cliConfig.logFilePath).toBe("build/reports/desktop-tests.log")
        expect(cliConfig.reportDirPath).toBe("build/reports")
        expect(cliConfig.timeoutMs).toBe(45_000L)
        expect(cliConfig.headless).toBe(true)
        expect(cliConfig.hasTargetToRun).toBe(true)

        val controller = WebTestRunnerController()
        controller.loadWebHtml(
            """
            <!DOCTYPE html>
            <html>
            <body>
                <script>
                    describe('LogWriterSuite', function() {
                        it('passes arithmetic check', function() {
                            expect(2 + 2).toBe(4);
                        });
                    });
                </script>
            </body>
            </html>
            """.trimIndent()
        )
        val report = controller.runRegisteredGuestTests()

        val logWriter = WebTestRunnerLogWriter()
        val interruptedText = logWriter.writeInitialInterruptedMarker(null)
        expect(interruptedText.contains("Status: Tests interupted")).toBe(true)

        val finalLog = logWriter.formatDesktopTestsLog(
            report = report,
            consoleMessages = controller.consoleMessages,
            jsErrors = controller.javaScriptErrors
        )
        expect(finalLog.contains("[PASS] LogWriterSuite > passes arithmetic check")).toBe(true)
        expect(finalLog.contains("SUCCESS: All tests completed cleanly.")).toBe(true)

        val junitXml = logWriter.formatJUnitXml(report)
        expect(junitXml.contains("<testsuite")).toBe(true)
        expect(junitXml.contains("name=\"passes arithmetic check\"")).toBe(true)
    }

    it("updates WebTestRunnerFragment HUD badges on test completion") {
        val fragment = WebTestRunnerFragment()
        expect(fragment.webView).toBeNotNull()
        expect(fragment.currentStatusBadge.text).toBe("Ready")

        fragment.controller.loadWebHtml(
            """
            <!DOCTYPE html>
            <html>
            <body>
                <script>
                    describe('FragmentHudSuite', function() {
                        it('updates HUD badges on pass', function() {
                            expect('genericui').toContain('ui');
                        });
                    });
                </script>
            </body>
            </html>
            """.trimIndent()
        )

        val report = fragment.controller.runRegisteredGuestTests()
        expect(report.allPassed).toBe(true)
        expect(fragment.passedCountBadge.text).toBe("Passed: 1")
        expect(fragment.failedCountBadge.text).toBe("Failed: 0")
        expect(fragment.currentStatusBadge.type).toBe(BootstrapType.SUCCESS)
    }
}
