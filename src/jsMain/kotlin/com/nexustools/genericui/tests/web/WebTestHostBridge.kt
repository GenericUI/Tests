@file:OptIn(kotlin.ExperimentalStdlibApi::class)

package com.nexustools.genericui.tests.web

import com.nexustools.genericui.tests.JestSuiteReport
import com.nexustools.genericui.tests.JestTestResult
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.JestSuiteRegistry
import com.nexustools.knode.jest.dsl.JestTestCase
import com.nexustools.knode.jest.dsl.JestTestContext
import com.nexustools.knode.jest.reporter.JestConsoleReporter
import com.nexustools.knode.jest.reporter.JestReporter
import com.nexustools.knode.jest.runner.JestEnvironment
import com.nexustools.knode.jest.runner.JestRunConfig
import com.nexustools.knode.jest.runner.JestRunReport
import com.nexustools.knode.jest.runner.JestRunnerEngine
import com.nexustools.knode.jest.runner.JestTestOutcome
import com.nexustools.knode.jest.runner.JestTestStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@EagerInitialization
private val eagerJsWebTestRuntimeRegistration: Unit = WebTestHostBridge.ensureGuestRuntimeInstalled()

internal actual object WebTestHostBridge {

    const val ACTIVE_RUNTIME: String = "js"

    private var guestRuntimeInstalled: Boolean = false
    private val activeTestConsoleBuffer = StringBuilder()

    actual val isHostBridgeAvailable: Boolean
        get() = js(
            "typeof window !== 'undefined' && typeof window.genericUi === 'object' && " +
                "window.genericUi !== null && typeof window.genericUi.callCommunicationFunction === 'function'"
        ) as Boolean

    init {
        ensureGuestRuntimeInstalled()
    }

    actual fun ensureGuestRuntimeInstalled() {
        if (guestRuntimeInstalled) return
        guestRuntimeInstalled = true
        val hasWindow = js("typeof window !== 'undefined' && window !== null") as Boolean
        if (!hasWindow) return

        val listSuitesProvider: () -> dynamic = {
            buildSuitesJsArray()
        }
        val runSuitesProvider: (dynamic, dynamic) -> dynamic = { rawFilter, rawTimeout ->
            val filter = if (rawFilter == null || rawFilter === js("undefined")) {
                null
            } else {
                rawFilter.toString().trim().takeIf { it.isNotEmpty() }
            }
            val timeoutMs = (rawTimeout as? Number)?.toLong()?.takeIf { it > 0L } ?: 15_000L
            runRegisteredSuitesAsPromise(filter, timeoutMs)
        }

        installWindowGenericUiTestBindings(
            activeRt = ACTIVE_RUNTIME,
            listSuitesFn = listSuitesProvider,
            runSuitesFn = runSuitesProvider
        )
    }

    fun reportRunStart(totalSuites: Int, totalTests: Int) {
        val payload = buildString {
            append('{')
            append("\"type\":\"runStart\",")
            append("\"totalSuites\":").append(totalSuites).append(',')
            append("\"totalTests\":").append(totalTests).append(',')
            append("\"requestedRuntime\":").append(quoteNullableJson(getRequestedRuntime())).append(',')
            append("\"activeRuntime\":").append(quoteJson(ACTIVE_RUNTIME))
            append('}')
        }
        callHostCommunication("genericui.test.event", payload)
    }

    actual fun notifySuiteStart(suiteName: String) {
        val payload = buildString {
            append('{')
            append("\"type\":\"suiteStart\",")
            append("\"suiteName\":").append(quoteJson(suiteName)).append(',')
            append("\"activeRuntime\":").append(quoteJson(ACTIVE_RUNTIME))
            append('}')
        }
        callHostCommunication("genericui.test.event", payload)
    }

    actual fun notifyTestStart(suitePath: String, testName: String) {
        activeTestConsoleBuffer.clear()
        val fullName = if (suitePath.isBlank()) testName else "$suitePath > $testName"
        val payload = buildString {
            append('{')
            append("\"type\":\"testStart\",")
            append("\"suiteName\":").append(quoteJson(suitePath)).append(',')
            append("\"testName\":").append(quoteJson(testName)).append(',')
            append("\"fullName\":").append(quoteJson(fullName)).append(',')
            append("\"activeRuntime\":").append(quoteJson(ACTIVE_RUNTIME))
            append('}')
        }
        callHostCommunication("genericui.test.event", payload)
    }

    actual fun notifyTestFinish(result: JestTestResult) {
        val statusStr = when (result.status) {
            JestTestStatus.PASSED -> "PASS"
            JestTestStatus.FAILED -> "FAIL"
            JestTestStatus.SKIPPED, JestTestStatus.TODO -> "SKIP"
        }
        val errMsg = result.failureMessage ?: result.error?.message
        val errType = result.error?.let { it::class.simpleName }
            ?: if (result.status == JestTestStatus.FAILED) "AssertionError" else null
        val stack = result.error?.stackTraceToString()
        val consoleOut = activeTestConsoleBuffer.toString().takeIf { it.isNotEmpty() }
        activeTestConsoleBuffer.clear()
        val payload = buildTestResultJson(
            suiteName = result.suitePath,
            testName = result.testName,
            fullName = result.fullName,
            ancestors = result.ancestors,
            status = statusStr,
            durationMs = result.durationMs,
            errorMessage = errMsg,
            errorType = errType,
            stackTrace = stack,
            consoleOutput = consoleOut
        )
        callHostCommunication("genericui.test.event", payload)
    }

    fun reportOutcome(outcome: JestTestOutcome, consoleOutput: String?) {
        val statusStr = when (outcome.status) {
            JestTestStatus.PASSED -> "PASS"
            JestTestStatus.FAILED -> "FAIL"
            JestTestStatus.SKIPPED, JestTestStatus.TODO -> "SKIP"
        }
        val errMsg = outcome.failureMessage ?: outcome.error?.message
        val errType = outcome.error?.let { it::class.simpleName }
            ?: if (outcome.status == JestTestStatus.FAILED) "AssertionError" else null
        val stack = outcome.error?.stackTraceToString()
        val payload = buildTestResultJson(
            suiteName = outcome.suiteName,
            testName = outcome.testName,
            fullName = outcome.fullName,
            ancestors = outcome.ancestors,
            status = statusStr,
            durationMs = outcome.durationMs.toLong().coerceAtLeast(0L),
            errorMessage = errMsg,
            errorType = errType,
            stackTrace = stack,
            consoleOutput = consoleOutput
        )
        callHostCommunication("genericui.test.event", payload)
    }

    actual fun notifySuiteFinish(report: JestSuiteReport) {
        val payload = buildString {
            append('{')
            append("\"type\":\"suiteFinish\",")
            append("\"suiteName\":").append(quoteJson(report.suiteName)).append(',')
            append("\"totalCount\":").append(report.totalCount).append(',')
            append("\"passedCount\":").append(report.passedCount).append(',')
            append("\"failedCount\":").append(report.failedCount).append(',')
            append("\"skippedCount\":").append(report.skippedCount).append(',')
            append("\"activeRuntime\":").append(quoteJson(ACTIVE_RUNTIME))
            append('}')
        }
        callHostCommunication("genericui.test.event", payload)
    }

    fun reportRunComplete(report: JestRunReport) {
        val payload = buildString {
            append('{')
            append("\"type\":\"runComplete\",")
            append("\"totalCount\":").append(report.totalCount).append(',')
            append("\"passedCount\":").append(report.passedCount).append(',')
            append("\"failedCount\":").append(report.failedCount).append(',')
            append("\"skippedCount\":").append(report.skippedCount + report.todoCount).append(',')
            append("\"durationMs\":").append(report.durationMs.toLong().coerceAtLeast(0L)).append(',')
            append("\"allPassed\":").append(report.allPassed).append(',')
            append("\"requestedRuntime\":").append(quoteNullableJson(getRequestedRuntime())).append(',')
            append("\"activeRuntime\":").append(quoteJson(ACTIVE_RUNTIME))
            append('}')
        }
        callHostCommunication("genericui.test.event", payload)
    }

    fun appendConsoleCapture(line: String) {
        if (activeTestConsoleBuffer.length < 16384) {
            if (activeTestConsoleBuffer.isNotEmpty()) activeTestConsoleBuffer.append('\n')
            activeTestConsoleBuffer.append(line)
        }
    }

    fun getRequestedRuntime(): String? {
        val raw = js(
            "(function() {" +
                "if (typeof window === 'undefined' || !window) return null;" +
                "if (window.genericUiTest && typeof window.genericUiTest.getRequestedRuntime === 'function') {" +
                "  var r = window.genericUiTest.getRequestedRuntime();" +
                "  if (r) return String(r);" +
                "}" +
                "if (window.location && window.location.search) {" +
                "  var p = new URLSearchParams(window.location.search).get('runtime');" +
                "  if (p) return String(p);" +
                "}" +
                "return null;" +
                "})()"
        )
        return if (raw == null || raw === js("undefined")) null else raw.toString()
    }

    fun selectRuntime(runtime: String): Boolean {
        if (runtime != "js" && runtime != "wasmJs") return false
        js(
            "(function(rt) {" +
                "if (typeof window !== 'undefined' && window.genericUiTest && typeof window.genericUiTest.selectRuntime === 'function') {" +
                "  window.genericUiTest.selectRuntime(rt);" +
                "}" +
                "})"
        )(runtime)
        return runtime == ACTIVE_RUNTIME
    }

    fun callHostCommunication(name: String, payloadJson: String): String? {
        if (!isHostBridgeAvailable) return null
        return try {
            var callbackValue: String? = null
            val win: dynamic = js("window")
            val ret: dynamic = win.genericUi.callCommunicationFunction(
                name,
                payloadJson,
                { res: dynamic ->
                    if (res != null && res !== js("undefined")) {
                        callbackValue = res.toString()
                    }
                }
            )
            callbackValue ?: if (ret != null && ret !== js("undefined")) ret.toString() else null
        } catch (_: Throwable) {
            null
        }
    }

    fun getDomMetricsJson(selector: String? = null): String {
        val res = js(
            "(function(sel) {" +
                "if (typeof window !== 'undefined' && window.genericUiTest && typeof window.genericUiTest.getDomMetrics === 'function') {" +
                "  var m = window.genericUiTest.getDomMetrics(sel);" +
                "  return typeof m === 'string' ? m : JSON.stringify(m);" +
                "}" +
                "return JSON.stringify({ available: false });" +
                "})"
        )(selector)
        return res?.toString() ?: "{}"
    }

    private fun buildSuitesJsArray(): dynamic {
        val arr: dynamic = js("([])")
        for (suite in JestSuiteRegistry.all()) {
            val item: dynamic = js("({})")
            item.name = suite.name
            item.testCount = suite.countTests()
            item.filePath = suite.resolveFilePath()
            arr.push(item)
        }
        return arr
    }

    private fun runRegisteredSuitesAsPromise(filterPattern: String?, perTestTimeoutMs: Long): dynamic {
        val suites = JestSuiteRegistry.all()
        val deferred: dynamic = js(
            "(function() {" +
                "var res, rej;" +
                "var p = new Promise(function(r, j) { res = r; rej = j; });" +
                "return { promise: p, resolve: res, reject: rej };" +
                "})()"
        )
        CoroutineScope(Dispatchers.Default).launch {
            try {
                WebJestElectricBootstrap.installIfEnabled()
                val config = JestRunConfig(
                    testNamePattern = filterPattern,
                    timeoutMs = perTestTimeoutMs,
                    colors = false,
                    verbose = true
                )
                val telemetryReporter = WebJsTelemetryReporter()
                val consoleReporter = JestConsoleReporter(config)
                val report = JestRunnerEngine.runSuites(
                    suites = suites,
                    config = config,
                    reporters = listOf(consoleReporter, telemetryReporter),
                    environments = listOf(WebMacrotaskYieldEnvironment())
                )
                val summary: dynamic = js("({})")
                summary.status = if (report.allPassed) "PASSED" else "FAILED"
                summary.total = report.totalCount
                summary.passed = report.passedCount
                summary.failed = report.failedCount
                summary.skipped = report.skippedCount + report.todoCount
                summary.durationMs = report.durationMs
                summary.activeRuntime = ACTIVE_RUNTIME
                summary.requestedRuntime = getRequestedRuntime()
                clearActiveRunPromise()
                deferred.resolve(summary)
            } catch (t: Throwable) {
                clearActiveRunPromise()
                val msg = t.message ?: t::class.simpleName ?: "WebJsTestExecutionError"
                deferred.reject(js("new Error")(msg))
            }
        }
        return deferred.promise
    }

    private class WebMacrotaskYieldEnvironment : JestEnvironment {
        override val name: String = "web-macrotask-yield"

        override suspend fun setupTest(context: JestTestContext) {
            delay(25L)
        }

        override suspend fun teardownTest(context: JestTestContext, outcome: JestTestOutcome?) {
            delay(25L)
        }
    }

    private fun clearActiveRunPromise() {
        js(
            "if (typeof window !== 'undefined' && window.genericUiTest) { window.genericUiTest.__activeRunPromise = null; }"
        )
    }

    private fun installWindowGenericUiTestBindings(
        activeRt: String,
        listSuitesFn: () -> dynamic,
        runSuitesFn: (dynamic, dynamic) -> dynamic
    ) {
        val installer: (String, () -> dynamic, (dynamic, dynamic) -> dynamic) -> Unit = js(
            "(function(rt, listFn, runFn) {" +
                "var win = window;" +
                "var api = win.genericUiTest = win.genericUiTest || {};" +
                "var comm = function(name, payload) {" +
                "  var out = null;" +
                "  if (win.genericUi && typeof win.genericUi.callCommunicationFunction === 'function') {" +
                "    var ret = win.genericUi.callCommunicationFunction(name, payload || '', function(v) {" +
                "      if (v !== undefined && v !== null) out = String(v);" +
                "    });" +
                "    if (out === null && ret !== undefined && ret !== null) out = String(ret);" +
                "  }" +
                "  return out;" +
                "};" +
                "if (typeof api.getRequestedRuntime !== 'function') {" +
                "  api.getRequestedRuntime = function() {" +
                "    if (api.__requestedRuntime) return api.__requestedRuntime;" +
                "    try { if (win.location && win.location.search) return new URLSearchParams(win.location.search).get('runtime'); } catch (_e) { if (typeof console !== 'undefined' && console.warn) console.warn('[WebTestHostBridge] URLSearchParams read failed:', _e); }" +
                "    return null;" +
                "  };" +
                "}" +
                "if (typeof api.selectRuntime !== 'function') {" +
                "  api.selectRuntime = function(req) {" +
                "    api.__requestedRuntime = req;" +
                "    return comm('genericui.test.runtime', JSON.stringify({ action: 'selectRuntime', requestedRuntime: req, activeRuntime: api.activeRuntime || null }));" +
                "  };" +
                "}" +
                "if (typeof api.setActiveRuntime !== 'function') {" +
                "  api.setActiveRuntime = function(active) {" +
                "    api.activeRuntime = active;" +
                "    return comm('genericui.test.runtime', JSON.stringify({ action: 'activeRuntime', requestedRuntime: api.getRequestedRuntime(), activeRuntime: active }));" +
                "  };" +
                "}" +
                "if (typeof api.getActiveRuntime !== 'function') {" +
                "  api.getActiveRuntime = function() { return api.activeRuntime || null; };" +
                "}" +
                "api.setActiveRuntime(rt);" +
                "api.listSuites = listFn;" +
                "api.runSuites = function(filterPattern, perTestTimeoutMs) {" +
                "  if (api.__activeRunPromise) return api.__activeRunPromise;" +
                "  var p = runFn(filterPattern, perTestTimeoutMs);" +
                "  api.__activeRunPromise = p;" +
                "  return p;" +
                "};" +
                "if (typeof api.captureScreenshot !== 'function') {" +
                "  api.captureScreenshot = function(opts) {" +
                "    var raw = comm('genericui.test.screenshot', typeof opts === 'string' ? opts : JSON.stringify(opts || {}));" +
                "    try { return raw ? JSON.parse(raw) : null; } catch (_e) { return raw; }" +
                "  };" +
                "}" +
                "if (typeof api.captureScreenshotPng !== 'function') {" +
                "  api.captureScreenshotPng = function(opts) {" +
                "    var s = api.captureScreenshot(opts);" +
                "    return s && s.pngBase64 ? s.pngBase64 : null;" +
                "  };" +
                "}" +
                "if (typeof api.dispatchPointer !== 'function') {" +
                "  api.dispatchPointer = function(kind, x, y, button) {" +
                "    return comm('genericui.test.input', JSON.stringify({ type: 'pointer', kind: kind, x: x, y: y, button: button || 0 }));" +
                "  };" +
                "}" +
                "if (typeof api.dispatchWheel !== 'function') {" +
                "  api.dispatchWheel = function(x, y, deltaX, deltaY) {" +
                "    return comm('genericui.test.input', JSON.stringify({ type: 'wheel', x: x, y: y, deltaX: deltaX, deltaY: deltaY }));" +
                "  };" +
                "}" +
                "if (typeof api.dispatchKey !== 'function') {" +
                "  api.dispatchKey = function(kind, key, code, keyCode, shift, ctrl, alt, meta, text) {" +
                "    return comm('genericui.test.input', JSON.stringify({ type: 'key', kind: kind, key: key, code: code || key, keyCode: keyCode || 0, shift: !!shift, ctrl: !!ctrl, alt: !!alt, meta: !!meta, text: text || '' }));" +
                "  };" +
                "}" +
                "if (typeof api.resizeViewport !== 'function') {" +
                "  api.resizeViewport = function(width, height) {" +
                "    return comm('genericui.test.viewport', JSON.stringify({ width: width, height: height }));" +
                "  };" +
                "}" +
                "if (typeof api.setColorScheme !== 'function') {" +
                "  api.setColorScheme = function(theme) {" +
                "    return comm('genericui.test.theme', JSON.stringify({ theme: theme }));" +
                "  };" +
                "}" +
                "if (typeof api.getDomMetrics !== 'function') {" +
                "  api.getDomMetrics = function(selector) {" +
                "    var doc = win.document;" +
                "    var el = (selector && doc && typeof doc.querySelector === 'function') ? doc.querySelector(selector) : null;" +
                "    var rect = (el && typeof el.getBoundingClientRect === 'function') ? el.getBoundingClientRect() : null;" +
                "    return {" +
                "      innerWidth: win.innerWidth || 0," +
                "      innerHeight: win.innerHeight || 0," +
                "      scrollWidth: doc && doc.documentElement ? (doc.documentElement.scrollWidth || 0) : 0," +
                "      scrollHeight: doc && doc.documentElement ? (doc.documentElement.scrollHeight || 0) : 0," +
                "      devicePixelRatio: win.devicePixelRatio || 1," +
                "      readyState: doc ? doc.readyState : 'unknown'," +
                "      requestedRuntime: api.getRequestedRuntime()," +
                "      activeRuntime: api.getActiveRuntime()," +
                "      element: rect ? { left: rect.left, top: rect.top, width: rect.width, height: rect.height } : null" +
                "    };" +
                "  };" +
                "}" +
                "})"
        )
        installer(activeRt, listSuitesFn, runSuitesFn)
    }

    private fun buildTestResultJson(
        suiteName: String,
        testName: String,
        fullName: String,
        ancestors: List<String>,
        status: String,
        durationMs: Long,
        errorMessage: String?,
        errorType: String?,
        stackTrace: String?,
        consoleOutput: String?
    ): String = buildString {
        append('{')
        append("\"type\":\"testResult\",")
        append("\"suiteName\":").append(quoteJson(suiteName)).append(',')
        append("\"testName\":").append(quoteJson(testName)).append(',')
        append("\"fullName\":").append(quoteJson(fullName)).append(',')
        append("\"ancestors\":[")
        ancestors.forEachIndexed { idx, anc ->
            if (idx > 0) append(',')
            append(quoteJson(anc))
        }
        append("],")
        append("\"status\":").append(quoteJson(status)).append(',')
        append("\"durationMs\":").append(durationMs).append(',')
        append("\"errorMessage\":").append(quoteNullableJson(errorMessage)).append(',')
        append("\"errorType\":").append(quoteNullableJson(errorType)).append(',')
        append("\"stackTrace\":").append(quoteNullableJson(stackTrace)).append(',')
        append("\"consoleOutput\":").append(quoteNullableJson(consoleOutput)).append(',')
        append("\"activeRuntime\":").append(quoteJson(ACTIVE_RUNTIME))
        append('}')
    }

    private fun quoteNullableJson(value: String?): String =
        if (value == null) "null" else quoteJson(value)

    private fun quoteJson(value: String): String {
        val sb = StringBuilder("\"")
        for (ch in value) {
            when (ch) {
                '\\' -> sb.append("\\\\")
                '"' -> sb.append("\\\"")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                '\b' -> sb.append("\\b")
                '\u000C' -> sb.append("\\f")
                else -> if (ch.code < 0x20) {
                    sb.append("\\u").append(ch.code.toString(16).padStart(4, '0'))
                } else {
                    sb.append(ch)
                }
            }
        }
        sb.append('"')
        return sb.toString()
    }

    private class WebJsTelemetryReporter : JestReporter {
        override fun onRunStart(totalSuites: Int, totalTests: Int, config: JestRunConfig) {
            reportRunStart(totalSuites, totalTests)
        }

        override fun onSuiteStart(suite: JestSuiteNode) {
            notifySuiteStart(suite.name)
        }

        override fun onTestStart(test: JestTestCase) {
            notifyTestStart(test.ancestors.joinToString(" > "), test.name)
        }

        override fun onTestComplete(outcome: JestTestOutcome) {
            val consoleOut = activeTestConsoleBuffer.toString().takeIf { it.isNotEmpty() }
            activeTestConsoleBuffer.clear()
            reportOutcome(outcome, consoleOut)
        }

        override fun onSuiteComplete(suite: JestSuiteNode, outcomes: List<JestTestOutcome>) {
            val report = JestSuiteReport(
                suiteName = suite.name,
                results = outcomes.map { JestTestResult.fromOutcome(it) }
            )
            notifySuiteFinish(report)
        }

        override fun onRunComplete(report: JestRunReport) {
            reportRunComplete(report)
        }
    }
}
