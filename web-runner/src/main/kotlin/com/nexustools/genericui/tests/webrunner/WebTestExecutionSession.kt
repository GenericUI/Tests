package com.nexustools.genericui.tests.webrunner

import com.nexustools.genericui.core.GenericUI
import com.nexustools.genericui.ext.webview.WebViewConfig
import com.nexustools.genericui.ext.webview.swing.SwingAlienNjsWebViewImpl
import com.nexustools.genericui.ext.webview.swing.SwingWebViewExtensionProvider
import com.nexustools.genericui.swing.SwingApplicationImpl
import com.nexustools.genericui.swing.SwingNativeFactory
import com.nexustools.knode.codecs.BinaryObjectCodec
import com.nexustools.knode.jest.dsl.JestTestModifier
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.reporter.JestConsoleReporter
import com.nexustools.knode.jest.reporter.JestJUnitXmlReporter
import com.nexustools.knode.jest.runner.JestRunConfig
import com.nexustools.knode.jest.runner.JestRunReport
import java.awt.BorderLayout
import java.awt.Dimension
import java.awt.GraphicsEnvironment
import java.io.File
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import javax.swing.JFrame
import javax.swing.SwingUtilities

/**
 * Executes a single isolated WebView test run for `--runtime=js|wasmJs` against a staged
 * web distribution using [SwingAlienNjsWebViewImpl], verifying runtime pinning and emitting
 * console + JUnit XML reports.
 */
class WebTestExecutionSession(
    private val options: WebTestCliOptions
) {
    data class SessionResult(
        val report: JestRunReport,
        val exitCode: Int,
        val runtimeVerified: Boolean,
        val junitXmlFiles: List<File>,
        val coverageSummaryFile: File? = null
    )

    fun run(): SessionResult {
        val bundleDir = File(options.bundleDir)
        require(bundleDir.exists() && bundleDir.isDirectory) {
            "Bundle directory does not exist: ${bundleDir.absolutePath}"
        }
        val harnessFile = File(bundleDir, "test-harness.html")
        require(harnessFile.isFile) {
            "Missing test-harness.html in bundle directory: ${harnessFile.absolutePath}"
        }

        val junitDir = File(options.junitXmlDir).apply { mkdirs() }
        val startTimeMs = System.currentTimeMillis()
        val startNanos = System.nanoTime()

        val prevFactory = GenericUI.activeFactory
        val prevInteractiveSwing = SwingApplicationImpl.interactiveSwingGuiEnabled
        var frame: JFrame? = null
        var webView: SwingAlienNjsWebViewImpl? = null
        var server: WebTestStaticHttpServer? = null

        var activeProtocol = WebTestBridgeProtocol(requestedRuntime = options.runtime)

        try {
            server = WebTestStaticHttpServer(bundleDir).also { it.start() }

            GenericUI.initialize(SwingNativeFactory())
            SwingWebViewExtensionProvider.install()

            if (options.visual) {
                if (GraphicsEnvironment.isHeadless()) {
                    throw IllegalStateException("--visual requested, but GraphicsEnvironment is headless")
                }
                SwingApplicationImpl.interactiveSwingGuiEnabled = true
            } else {
                SwingApplicationImpl.interactiveSwingGuiEnabled = false
            }

            val config = WebViewConfig(
                enableJavaScript = true,
                domStorageEnabled = true,
                allowFileAccess = false,
                initialViewportWidth = options.width,
                initialViewportHeight = options.height
            )
            val impl = SwingAlienNjsWebViewImpl(config)
            webView = impl

            val boundProtocol = WebTestBridgeProtocol(requestedRuntime = options.runtime, webView = impl)
            activeProtocol = boundProtocol
            boundProtocol.installBridgeHandlers()
            impl.setOnConsoleMessage { msg ->
                boundProtocol.onConsoleMessage(msg)
                println("[webview:${msg.level}] ${msg.message}")
            }
            impl.setOnJavaScriptError { err ->
                boundProtocol.onJavaScriptError(err)
                System.err.println("[webview:error] $err")
            }
            impl.setOnPageFinished { url ->
                boundProtocol.onPageFinished(url)
            }
            impl.addUserScript(boundProtocol.buildPreloadScript(options.suiteFilter, options.perTestTimeoutMs))

            if (options.visual) {
                val createdFrame = AtomicReference<JFrame?>()
                SwingUtilities.invokeAndWait {
                    val f = JFrame("GenericUI Web Test Runner [${options.runtime}]")
                    f.defaultCloseOperation = JFrame.DISPOSE_ON_CLOSE
                    f.layout = BorderLayout()
                    impl.nativeWidget.preferredSize = Dimension(options.width, options.height)
                    f.add(impl.nativeWidget, BorderLayout.CENTER)
                    f.pack()
                    f.setLocationRelativeTo(null)
                    f.isVisible = true
                    createdFrame.set(f)
                }
                frame = createdFrame.get()
            }

            val targetUrl = buildTargetUrl(server.baseUrl, options)
            impl.loadUrl(targetUrl)

            val deadlineNanos = System.nanoTime() + options.globalTimeoutMs * 1_000_000L
            var hostTriggeredSuites = false
            var activeObservedAtNanos = 0L

            while (System.nanoTime() < deadlineNanos) {
                if (boundProtocol.completionLatch.await(50L, TimeUnit.MILLISECONDS)) {
                    break
                }

                // Periodically probe activeRuntime in case guest initialized without calling runtime bridge
                if (boundProtocol.activeRuntime == null) {
                    val loaderErr = evalJsWithTimeout(
                        impl,
                        "typeof window !== 'undefined' && window.__GENERICUI_LOADER_ERROR__ ? String(window.__GENERICUI_LOADER_ERROR__) : ''"
                    )
                    if (!loaderErr.isNullOrBlank()) {
                        boundProtocol.onJavaScriptError(loaderErr)
                        break
                    }
                    val activeRaw = evalJsWithTimeout(
                        impl,
                        "typeof window !== 'undefined' && window.genericUiTest && typeof window.genericUiTest.getActiveRuntime === 'function' ? (window.genericUiTest.getActiveRuntime() || '') : ''"
                    )
                    if (!activeRaw.isNullOrBlank()) {
                        boundProtocol.observeActiveRuntime(activeRaw)
                    }
                }

                if (boundProtocol.runtimeMismatchError != null) {
                    break
                }

                val currentActive = boundProtocol.activeRuntime
                if (currentActive == options.runtime && !boundProtocol.isRunStarted && !hostTriggeredSuites) {
                    val loaderStatus = evalJsWithTimeout(
                        impl,
                        """(function() {
                            if (window.__GENERICUI_LOADER_ERROR__) return 'ERROR:' + String(window.__GENERICUI_LOADER_ERROR__);
                            var hasLoader = Boolean(typeof document !== 'undefined' && document.getElementById('genericui-loader-script'));
                            if (hasLoader && !window.__GENERICUI_LOADER_READY__) return 'LOADING';
                            return hasLoader ? 'LOADER_READY' : 'NO_LOADER';
                        })()"""
                    ) ?: "LOADING"
                    if (loaderStatus.startsWith("ERROR:")) {
                        boundProtocol.onJavaScriptError(loaderStatus.removePrefix("ERROR:"))
                        break
                    }
                    if (loaderStatus != "LOADING") {
                        if (activeObservedAtNanos == 0L) {
                            activeObservedAtNanos = System.nanoTime()
                        }
                        val readyToTrigger = loaderStatus == "LOADER_READY" ||
                            System.nanoTime() - activeObservedAtNanos >= 250_000_000L
                        if (readyToTrigger) {
                            val filterLiteral = options.suiteFilter?.let { quoteJsString(it) } ?: "null"
                            val triggerStatus = evalJsWithTimeout(
                                impl,
                                "(function() { if (typeof window !== 'undefined' && window.genericUiTest && typeof window.genericUiTest.runSuites === 'function' && !window.genericUiTest.runSuites.__isPreloadStub) { setTimeout(function() { window.genericUiTest.runSuites($filterLiteral, ${options.perTestTimeoutMs}); }, 60); return 'TRIGGERED'; } return 'WAIT'; })()"
                            )
                            if (triggerStatus == "TRIGGERED") {
                                hostTriggeredSuites = true
                                println("[web-runner] activeRuntime='$currentActive' loader='$loaderStatus' -> triggered runSuites")
                            }
                        }
                    }
                }

                if (!impl.workerSession.isLoading()) {
                    try {
                        impl.workerSession.tickAnimation(16f)
                    } catch (e: Exception) {
                        System.err.println("[web-runner] tickAnimation failed: ${e::class.simpleName}: ${e.message}")
                    }
                }
                if (options.visual) {
                    SwingUtilities.invokeLater { frame?.repaint() }
                }
            }

            val timedOut = !boundProtocol.isRunCompleted && boundProtocol.runtimeMismatchError == null
            val discoveredSuiteCount = if (timedOut) {
                0
            } else {
                try {
                    queryDiscoveredSuiteCount(impl)
                } catch (e: Exception) {
                    System.err.println("[web-runner] queryDiscoveredSuiteCount failed: ${e::class.simpleName}: ${e.message}")
                    0
                }
            }
            val rawJsCoverageJson = if (options.coverageDir != null) {
                try {
                    queryJsCoverageJson(impl)
                } catch (e: Exception) {
                    System.err.println("[web-runner] queryJsCoverageJson failed: ${e::class.simpleName}: ${e.message}")
                    null
                }
            } else {
                null
            }
            val elapsedMs = (System.nanoTime() - startNanos).coerceAtLeast(0L).toDouble() / 1_000_000.0
            val report = boundProtocol.buildRunReport(
                startTimeMs = startTimeMs,
                durationMs = elapsedMs,
                discoveredSuiteCount = discoveredSuiteCount,
                timedOut = timedOut
            )

            emitReports(report, junitDir)
            val xmlFiles = collectEmittedXmlFiles(junitDir)
            val runtimeVerified = boundProtocol.activeRuntime == options.runtime && boundProtocol.runtimeMismatchError == null
            val exitCode = if (report.allPassed && runtimeVerified && xmlFiles.isNotEmpty()) 0 else 1
            val coverageSummaryFile = writeCoverageSummarySafe(
                coverageDir = options.coverageDir,
                report = report,
                discoveredSuiteCount = discoveredSuiteCount,
                activeRuntime = boundProtocol.activeRuntime,
                runtimeVerified = runtimeVerified,
                rawJsCoverageJson = rawJsCoverageJson
            )

            return SessionResult(
                report = report,
                exitCode = exitCode,
                runtimeVerified = runtimeVerified,
                junitXmlFiles = xmlFiles,
                coverageSummaryFile = coverageSummaryFile
            )
        } catch (t: Throwable) {
            val elapsedMs = (System.nanoTime() - startNanos).coerceAtLeast(0L).toDouble() / 1_000_000.0
            activeProtocol.onJavaScriptError(t.message ?: t::class.simpleName ?: "SessionExecutionError")
            val report = activeProtocol.buildRunReport(
                startTimeMs = startTimeMs,
                durationMs = elapsedMs,
                discoveredSuiteCount = 0,
                timedOut = false
            )
            emitReports(report, junitDir)
            val xmlFiles = collectEmittedXmlFiles(junitDir)
            val coverageSummaryFile = writeCoverageSummarySafe(
                coverageDir = options.coverageDir,
                report = report,
                discoveredSuiteCount = 0,
                activeRuntime = activeProtocol.activeRuntime,
                runtimeVerified = false,
                rawJsCoverageJson = null
            )
            return SessionResult(
                report = report,
                exitCode = 1,
                runtimeVerified = false,
                junitXmlFiles = xmlFiles,
                coverageSummaryFile = coverageSummaryFile
            )
        } finally {
            closeSafely("activeProtocol") { activeProtocol.close() }
            closeSafely("webView") { webView?.dispose() }
            if (frame != null) {
                closeSafely("frame") { SwingUtilities.invokeAndWait { frame.dispose() } }
            }
            closeSafely("server") { server?.close() }
            SwingApplicationImpl.interactiveSwingGuiEnabled = prevInteractiveSwing
            if (prevFactory != null) {
                GenericUI.initialize(prevFactory)
            } else {
                GenericUI.activeFactory = null
            }
        }
    }

    private fun closeSafely(label: String, action: () -> Unit) {
        try {
            action()
        } catch (ie: InterruptedException) {
            Thread.currentThread().interrupt()
            System.err.println("[web-runner] Cleanup interrupted for $label: ${ie.message}")
        } catch (e: Exception) {
            System.err.println("[web-runner] Cleanup failed for $label: ${e::class.simpleName}: ${e.message}")
        }
    }

    private fun writeCoverageSummarySafe(
        coverageDir: String?,
        report: JestRunReport,
        discoveredSuiteCount: Int,
        activeRuntime: String?,
        runtimeVerified: Boolean,
        rawJsCoverageJson: String?
    ): File? {
        val dirPath = coverageDir ?: return null
        return try {
            writeWebCoverageSummary(
                coverageDirPath = dirPath,
                runtime = options.runtime,
                report = report,
                discoveredSuiteCount = discoveredSuiteCount,
                activeRuntime = activeRuntime,
                runtimeVerified = runtimeVerified,
                rawJsCoverageJson = rawJsCoverageJson
            )
        } catch (e: Exception) {
            System.err.println("[web-runner] writeWebCoverageSummary failed: ${e::class.simpleName}: ${e.message}")
            null
        }
    }

    private fun emitReports(report: JestRunReport, junitDir: File) {
        val consoleConfig = JestRunConfig(verbose = true, colors = false)
        val consoleReporter = JestConsoleReporter(consoleConfig)
        val bySuite = report.outcomes.groupBy { it.suiteName }
        for ((suiteName, suiteOutcomes) in bySuite) {
            val node = JestSuiteNode(suiteName, JestTestModifier.NORMAL, null, null)
            consoleReporter.onSuiteComplete(node, suiteOutcomes)
        }
        consoleReporter.onRunComplete(report)

        val combinedXml = File(junitDir, "TEST-results.xml")
        val xmlReporter = JestJUnitXmlReporter(
            outputFile = combinedXml.absolutePath,
            perSuiteOutputDir = junitDir.absolutePath
        )
        xmlReporter.onRunComplete(report)
    }

    private fun collectEmittedXmlFiles(junitDir: File): List<File> =
        junitDir.listFiles()
            ?.filter { it.isFile && it.name.startsWith("TEST-") && it.name.endsWith(".xml") && it.length() > 0L }
            ?.sortedBy { it.name }
            ?: emptyList()

    private fun queryDiscoveredSuiteCount(webView: SwingAlienNjsWebViewImpl): Int {
        val raw = evalJsWithTimeout(
            webView,
            "typeof window !== 'undefined' && window.genericUiTest && typeof window.genericUiTest.listSuites === 'function' ? JSON.stringify(window.genericUiTest.listSuites()) : '[]'"
        ) ?: return 0
        return try {
            val parsed = BinaryObjectCodec.jsonToValue(raw)
            if (parsed.isArray) parsed.arrayElements.size else 0
        } catch (_: Throwable) {
            0
        }
    }

    private fun queryJsCoverageJson(webView: SwingAlienNjsWebViewImpl): String? {
        val raw = evalJsWithTimeout(
            webView,
            "(function() { try { if (typeof window !== 'undefined' && window.__coverage__ && typeof window.__coverage__ === 'object') { return JSON.stringify(window.__coverage__); } } catch (_e) { if (typeof console !== 'undefined' && console.warn) console.warn('[web-runner] coverage read failed:', _e); } return ''; })()"
        ) ?: return null
        return raw.trim().takeIf { it.isNotEmpty() }
    }

    private fun evalJsWithTimeout(
        webView: SwingAlienNjsWebViewImpl,
        script: String,
        timeoutMs: Long = 3_000L
    ): String? {
        val latch = CountDownLatch(1)
        val result = AtomicReference<String?>(null)
        return try {
            webView.evaluateJavascript(script) { value ->
                result.set(value)
                latch.countDown()
            }
            latch.await(timeoutMs, TimeUnit.MILLISECONDS)
            result.get()
        } catch (_: Throwable) {
            null
        }
    }

    companion object {
        const val COVERAGE_SUMMARY_FILE_NAME: String = "web-coverage-summary.json"

        fun writeWebCoverageSummary(
            coverageDirPath: String,
            runtime: String,
            report: JestRunReport,
            discoveredSuiteCount: Int,
            activeRuntime: String?,
            runtimeVerified: Boolean,
            rawJsCoverageJson: String?
        ): File {
            val coverageDir = File(coverageDirPath).apply { mkdirs() }
            val outFile = File(coverageDir, COVERAGE_SUMMARY_FILE_NAME)
            val json = buildWebCoverageSummaryJson(
                runtime = runtime,
                report = report,
                discoveredSuiteCount = discoveredSuiteCount,
                activeRuntime = activeRuntime,
                runtimeVerified = runtimeVerified,
                rawJsCoverageJson = rawJsCoverageJson
            )
            outFile.writeText(json, StandardCharsets.UTF_8)
            return outFile
        }

        fun buildWebCoverageSummaryJson(
            runtime: String,
            report: JestRunReport,
            discoveredSuiteCount: Int,
            activeRuntime: String?,
            runtimeVerified: Boolean,
            rawJsCoverageJson: String?
        ): String {
            val effectiveSuiteCount = maxOf(discoveredSuiteCount, report.suiteCount)
            val validatedJsCoverage = rawJsCoverageJson
                ?.trim()
                ?.takeIf { it.startsWith("{") || it.startsWith("[") }
                ?.takeIf { candidate ->
                    try {
                        val parsed = BinaryObjectCodec.jsonToValue(candidate)
                        !parsed.isNull
                    } catch (_: Throwable) {
                        false
                    }
                }
            val activeRuntimeJson = activeRuntime?.let { quoteJsString(it) } ?: "null"
            val jsCoverageJson = validatedJsCoverage ?: "null"
            return buildString {
                appendLine("{")
                appendLine("  \"runtime\": ${quoteJsString(runtime)},")
                appendLine("  \"activeRuntime\": $activeRuntimeJson,")
                appendLine("  \"runtimeVerified\": $runtimeVerified,")
                appendLine("  \"suiteCount\": $effectiveSuiteCount,")
                appendLine("  \"totalCount\": ${report.totalCount},")
                appendLine("  \"passedCount\": ${report.passedCount},")
                appendLine("  \"failedCount\": ${report.failedCount},")
                appendLine("  \"skippedCount\": ${report.skippedCount},")
                appendLine("  \"durationMs\": ${report.durationMs},")
                appendLine("  \"jsCoverage\": $jsCoverageJson")
                appendLine("}")
            }
        }

        fun buildTargetUrl(baseUrl: String, options: WebTestCliOptions): String {
            val enc = StandardCharsets.UTF_8.name()
            val sb = StringBuilder(baseUrl.trimEnd('/'))
            sb.append("/test-harness.html?runtime=").append(URLEncoder.encode(options.runtime, enc))
            sb.append("&perTestTimeoutMs=").append(options.perTestTimeoutMs)
            options.suiteFilter?.let { filter ->
                sb.append("&suiteFilter=").append(URLEncoder.encode(filter, enc))
            }
            return sb.toString()
        }

        private fun quoteJsString(value: String): String = buildString {
            append('"')
            for (ch in value) {
                when (ch) {
                    '\\' -> append("\\\\")
                    '"' -> append("\\\"")
                    '\n' -> append("\\n")
                    '\r' -> append("\\r")
                    '\t' -> append("\\t")
                    else -> append(ch)
                }
            }
            append('"')
        }
    }
}
