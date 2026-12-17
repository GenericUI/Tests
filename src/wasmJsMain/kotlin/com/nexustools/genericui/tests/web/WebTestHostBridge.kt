@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class, kotlin.ExperimentalStdlibApi::class)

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
import kotlin.JsFun
import kotlin.js.JsAny

@EagerInitialization
private val eagerWasmWebTestRuntimeRegistration: Unit = WebTestHostBridge.ensureGuestRuntimeInstalled()

@JsFun("() => typeof window !== 'undefined' && window !== null")
private external fun wasmHasWindow(): Boolean

@JsFun(
    "() => typeof window !== 'undefined' && typeof window.genericUi === 'object' && " +
        "window.genericUi !== null && typeof window.genericUi.callCommunicationFunction === 'function'"
)
private external fun wasmHasGenericUiHostBridge(): Boolean

@JsFun(
    "(name, payloadJson) => { " +
        "try { " +
        "  if (typeof window !== 'undefined' && window.genericUi && typeof window.genericUi.callCommunicationFunction === 'function') { " +
        "    let cbRes = null; " +
        "    const ret = window.genericUi.callCommunicationFunction(name, payloadJson || '', (v) => { " +
        "      if (v !== undefined && v !== null) cbRes = String(v); " +
        "    }); " +
        "    if (cbRes !== null) return cbRes; " +
        "    if (ret !== undefined && ret !== null) return String(ret); " +
        "  } " +
        "} catch (_e) { if (typeof console !== 'undefined' && console.warn) console.warn('[WebTestHostBridge] comm call failed:', _e); } " +
        "return null; " +
        "}"
)
private external fun wasmCallCommunicationFunction(name: String, payloadJson: String): String?

@JsFun(
    "() => { " +
        "if (typeof window === 'undefined' || !window) return null; " +
        "if (window.genericUiTest && typeof window.genericUiTest.getRequestedRuntime === 'function') { " +
        "  const r = window.genericUiTest.getRequestedRuntime(); " +
        "  if (r) return String(r); " +
        "} " +
        "try { " +
        "  if (window.location && window.location.search) { " +
        "    const p = new URLSearchParams(window.location.search).get('runtime'); " +
        "    if (p) return String(p); " +
        "  } " +
        "} catch (_e) { if (typeof console !== 'undefined' && console.warn) console.warn('[WebTestHostBridge] runtime query param failed:', _e); } " +
        "return null; " +
        "}"
)
private external fun wasmGetRequestedRuntime(): String?

@JsFun(
    "(rt) => { " +
        "if (typeof window !== 'undefined' && window.genericUiTest && typeof window.genericUiTest.selectRuntime === 'function') { " +
        "  window.genericUiTest.selectRuntime(rt); " +
        "} " +
        "}"
)
private external fun wasmSelectRuntime(rt: String)

@JsFun(
    "(sel) => { " +
        "if (typeof window !== 'undefined' && window.genericUiTest && typeof window.genericUiTest.getDomMetrics === 'function') { " +
        "  const m = window.genericUiTest.getDomMetrics(sel); " +
        "  return typeof m === 'string' ? m : JSON.stringify(m); " +
        "} " +
        "return JSON.stringify({ available: false }); " +
        "}"
)
private external fun wasmGetDomMetricsJson(sel: String?): String

@JsFun(
    "(json) => { " +
        "try { const o = JSON.parse(json); return o && o.pngBase64 ? String(o.pngBase64) : null; } " +
        "catch (_e) { return null; } " +
        "}"
)
private external fun wasmExtractPngBase64(json: String): String?

@JsFun(
    "(activeRt, listSuitesJsonFn, runSuitesFn) => { " +
        "if (typeof window === 'undefined' || !window) return; " +
        "const win = window; " +
        "const api = win.genericUiTest = win.genericUiTest || {}; " +
        "const comm = (name, payload) => { " +
        "  let out = null; " +
        "  if (win.genericUi && typeof win.genericUi.callCommunicationFunction === 'function') { " +
        "    const ret = win.genericUi.callCommunicationFunction(name, payload || '', (v) => { " +
        "      if (v !== undefined && v !== null) out = String(v); " +
        "    }); " +
        "    if (out === null && ret !== undefined && ret !== null) out = String(ret); " +
        "  } " +
        "  return out; " +
        "}; " +
        "if (typeof api.getRequestedRuntime !== 'function') { " +
        "  api.getRequestedRuntime = () => { " +
        "    if (api.__requestedRuntime) return api.__requestedRuntime; " +
        "    try { if (win.location && win.location.search) return new URLSearchParams(win.location.search).get('runtime'); } catch (_e) { if (typeof console !== 'undefined' && console.warn) console.warn('[WebTestHostBridge] URLSearchParams read failed:', _e); } " +
        "    return null; " +
        "  }; " +
        "} " +
        "if (typeof api.selectRuntime !== 'function') { " +
        "  api.selectRuntime = (req) => { " +
        "    api.__requestedRuntime = req; " +
        "    return comm('genericui.test.runtime', JSON.stringify({ action: 'selectRuntime', requestedRuntime: req, activeRuntime: api.activeRuntime || null })); " +
        "  }; " +
        "} " +
        "if (typeof api.setActiveRuntime !== 'function') { " +
        "  api.setActiveRuntime = (active) => { " +
        "    api.activeRuntime = active; " +
        "    return comm('genericui.test.runtime', JSON.stringify({ action: 'activeRuntime', requestedRuntime: api.getRequestedRuntime(), activeRuntime: active })); " +
        "  }; " +
        "} " +
        "if (typeof api.getActiveRuntime !== 'function') { " +
        "  api.getActiveRuntime = () => api.activeRuntime || null; " +
        "} " +
        "api.setActiveRuntime(activeRt); " +
        "api.listSuites = () => { " +
        "  try { return JSON.parse(listSuitesJsonFn()); } catch (_e) { return []; } " +
        "}; " +
        "api.runSuites = (filterPattern, perTestTimeoutMs) => { " +
        "  if (api.__activeRunPromise) return api.__activeRunPromise; " +
        "  let res, rej; " +
        "  const p = new Promise((r, j) => { res = r; rej = j; }); " +
        "  const deferred = { promise: p, resolve: res, reject: rej }; " +
        "  api.__activeRunPromise = p; " +
        "  const f = (filterPattern === undefined || filterPattern === null) ? '' : String(filterPattern); " +
        "  const t = (typeof perTestTimeoutMs === 'number' && isFinite(perTestTimeoutMs) && perTestTimeoutMs > 0) ? perTestTimeoutMs : 15000; " +
        "  try { runSuitesFn(f, t, deferred); } catch (e) { api.__activeRunPromise = null; rej(e); } " +
        "  return p; " +
        "}; " +
        "if (typeof api.captureScreenshot !== 'function') { " +
        "  api.captureScreenshot = (opts) => { " +
        "    const raw = comm('genericui.test.screenshot', typeof opts === 'string' ? opts : JSON.stringify(opts || {})); " +
        "    try { return raw ? JSON.parse(raw) : null; } catch (_e) { return raw; } " +
        "  }; " +
        "} " +
        "if (typeof api.captureScreenshotPng !== 'function') { " +
        "  api.captureScreenshotPng = (opts) => { " +
        "    const s = api.captureScreenshot(opts); " +
        "    return s && s.pngBase64 ? s.pngBase64 : null; " +
        "  }; " +
        "} " +
        "if (typeof api.dispatchPointer !== 'function') { " +
        "  api.dispatchPointer = (kind, x, y, button) => comm('genericui.test.input', JSON.stringify({ type: 'pointer', kind: kind, x: x, y: y, button: button || 0 })); " +
        "} " +
        "if (typeof api.dispatchWheel !== 'function') { " +
        "  api.dispatchWheel = (x, y, deltaX, deltaY) => comm('genericui.test.input', JSON.stringify({ type: 'wheel', x: x, y: y, deltaX: deltaX, deltaY: deltaY })); " +
        "} " +
        "if (typeof api.dispatchKey !== 'function') { " +
        "  api.dispatchKey = (kind, key, code, keyCode, shift, ctrl, alt, meta, text) => comm('genericui.test.input', JSON.stringify({ type: 'key', kind: kind, key: key, code: code || key, keyCode: keyCode || 0, shift: !!shift, ctrl: !!ctrl, alt: !!alt, meta: !!meta, text: text || '' })); " +
        "} " +
        "if (typeof api.resizeViewport !== 'function') { " +
        "  api.resizeViewport = (width, height) => comm('genericui.test.viewport', JSON.stringify({ width: width, height: height })); " +
        "} " +
        "if (typeof api.setColorScheme !== 'function') { " +
        "  api.setColorScheme = (theme) => comm('genericui.test.theme', JSON.stringify({ theme: theme })); " +
        "} " +
        "if (typeof api.getDomMetrics !== 'function') { " +
        "  api.getDomMetrics = (selector) => { " +
        "    const doc = win.document; " +
        "    const el = (selector && doc && typeof doc.querySelector === 'function') ? doc.querySelector(selector) : null; " +
        "    const rect = (el && typeof el.getBoundingClientRect === 'function') ? el.getBoundingClientRect() : null; " +
        "    return { " +
        "      innerWidth: win.innerWidth || 0, " +
        "      innerHeight: win.innerHeight || 0, " +
        "      scrollWidth: doc && doc.documentElement ? (doc.documentElement.scrollWidth || 0) : 0, " +
        "      scrollHeight: doc && doc.documentElement ? (doc.documentElement.scrollHeight || 0) : 0, " +
        "      devicePixelRatio: win.devicePixelRatio || 1, " +
        "      readyState: doc ? doc.readyState : 'unknown', " +
        "      requestedRuntime: api.getRequestedRuntime(), " +
        "      activeRuntime: api.getActiveRuntime(), " +
        "      element: rect ? { left: rect.left, top: rect.top, width: rect.width, height: rect.height } : null " +
        "    }; " +
        "  }; " +
        "} " +
        "}"
)
private external fun wasmInstallGenericUiTestBindings(
    activeRt: String,
    listSuitesJsonFn: () -> String,
    runSuitesFn: (String, Double, JsAny) -> Unit
)

@JsFun(
    "(deferred, summaryJson) => { " +
        "if (typeof window !== 'undefined' && window.genericUiTest) { window.genericUiTest.__activeRunPromise = null; } " +
        "try { deferred.resolve(JSON.parse(summaryJson)); } catch (_e) { deferred.resolve(summaryJson); } " +
        "}"
)
private external fun wasmResolveDeferredJson(deferred: JsAny, summaryJson: String)

@JsFun(
    "(deferred, errMsg) => { " +
        "if (typeof window !== 'undefined' && window.genericUiTest) { window.genericUiTest.__activeRunPromise = null; } " +
        "deferred.reject(new Error(errMsg)); " +
        "}"
)
private external fun wasmRejectDeferred(deferred: JsAny, errMsg: String)

internal actual object WebTestHostBridge {

    const val ACTIVE_RUNTIME: String = "wasmJs"

    private var guestRuntimeInstalled: Boolean = false
    private val activeTestConsoleBuffer = StringBuilder()

    actual val isHostBridgeAvailable: Boolean
        get() = wasmHasGenericUiHostBridge()

    init {
        ensureGuestRuntimeInstalled()
    }

    actual fun ensureGuestRuntimeInstalled() {
        if (guestRuntimeInstalled) return
        guestRuntimeInstalled = true
        if (!wasmHasWindow()) return

        wasmInstallGenericUiTestBindings(
            activeRt = ACTIVE_RUNTIME,
            listSuitesJsonFn = { buildSuitesJson() },
            runSuitesFn = { filterStr, timeoutDouble, deferred ->
                val filter = filterStr.trim().takeIf { it.isNotEmpty() }
                val timeoutMs = timeoutDouble.toLong().takeIf { it > 0L } ?: 15_000L
                runRegisteredSuites(filter, timeoutMs, deferred)
            }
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

    fun getRequestedRuntime(): String? = wasmGetRequestedRuntime()

    fun selectRuntime(runtime: String): Boolean {
        if (runtime != "js" && runtime != "wasmJs") return false
        wasmSelectRuntime(runtime)
        return runtime == ACTIVE_RUNTIME
    }

    fun callHostCommunication(name: String, payloadJson: String): String? {
        if (!isHostBridgeAvailable) return null
        return wasmCallCommunicationFunction(name, payloadJson)
    }

    fun extractPngBase64(json: String): String? = wasmExtractPngBase64(json)

    fun getDomMetricsJson(selector: String? = null): String = wasmGetDomMetricsJson(selector)

    private fun buildSuitesJson(): String = buildString {
        append('[')
        val suites = JestSuiteRegistry.all()
        suites.forEachIndexed { idx, suite ->
            if (idx > 0) append(',')
            append('{')
            append("\"name\":").append(quoteJson(suite.name)).append(',')
            append("\"testCount\":").append(suite.countTests()).append(',')
            append("\"filePath\":").append(quoteNullableJson(suite.resolveFilePath()))
            append('}')
        }
        append(']')
    }

    private fun runRegisteredSuites(filterPattern: String?, perTestTimeoutMs: Long, deferred: JsAny) {
        val suites = JestSuiteRegistry.all()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                WebJestElectricBootstrap.installIfEnabled()
                val config = JestRunConfig(
                    testNamePattern = filterPattern,
                    timeoutMs = perTestTimeoutMs,
                    colors = false,
                    verbose = true
                )
                val telemetryReporter = WebWasmTelemetryReporter()
                val consoleReporter = JestConsoleReporter(config)
                val report = JestRunnerEngine.runSuites(
                    suites = suites,
                    config = config,
                    reporters = listOf(consoleReporter, telemetryReporter),
                    environments = listOf(WebMacrotaskYieldEnvironment())
                )
                val summaryJson = buildString {
                    append('{')
                    append("\"status\":").append(quoteJson(if (report.allPassed) "PASSED" else "FAILED")).append(',')
                    append("\"total\":").append(report.totalCount).append(',')
                    append("\"passed\":").append(report.passedCount).append(',')
                    append("\"failed\":").append(report.failedCount).append(',')
                    append("\"skipped\":").append(report.skippedCount + report.todoCount).append(',')
                    append("\"durationMs\":").append(report.durationMs).append(',')
                    append("\"activeRuntime\":").append(quoteJson(ACTIVE_RUNTIME)).append(',')
                    append("\"requestedRuntime\":").append(quoteNullableJson(getRequestedRuntime()))
                    append('}')
                }
                wasmResolveDeferredJson(deferred, summaryJson)
            } catch (t: Throwable) {
                val msg = t.message ?: t::class.simpleName ?: "WebWasmTestExecutionError"
                wasmRejectDeferred(deferred, msg)
            }
        }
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

    private class WebMacrotaskYieldEnvironment : JestEnvironment {
        override val name: String = "web-macrotask-yield"

        override suspend fun setupTest(context: JestTestContext) {
            delay(25L)
        }

        override suspend fun teardownTest(context: JestTestContext, outcome: JestTestOutcome?) {
            delay(25L)
        }
    }

    private class WebWasmTelemetryReporter : JestReporter {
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
