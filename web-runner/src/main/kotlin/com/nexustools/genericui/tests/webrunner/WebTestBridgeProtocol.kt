package com.nexustools.genericui.tests.webrunner

import com.nexustools.genericui.enums.ui.ThemeMode
import com.nexustools.genericui.ext.webview.WebViewConsoleMessage
import com.nexustools.genericui.ext.webview.swing.SwingAlienNjsWebViewImpl
import com.nexustools.knode.codecs.BinaryObjectCodec
import com.nexustools.knode.codecs.BinaryValue
import com.nexustools.knode.jest.runner.JestRunReport
import com.nexustools.knode.jest.runner.JestTestOutcome
import com.nexustools.knode.jest.runner.JestTestStatus
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.util.Base64
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import javax.imageio.ImageIO

/**
 * Host-side communication protocol bridging `SwingAlienNjsWebViewImpl` and guest
 * `window.genericUiTest` / `window.genericUi.callCommunicationFunction` calls.
 */
class WebTestBridgeProtocol(
    val requestedRuntime: String,
    private val webView: SwingAlienNjsWebViewImpl? = null
) {
    class GuestTestFailureException(
        val errorType: String,
        message: String,
        private val remoteStack: String?
    ) : RuntimeException(message) {
        override fun toString(): String = when {
            remoteStack.isNullOrBlank() -> "$errorType: $message"
            remoteStack.contains(errorType) -> remoteStack
            else -> "$errorType: $message\n$remoteStack"
        }
    }

    val completionLatch: CountDownLatch = CountDownLatch(1)

    private val activeRuntimeRef = AtomicReference<String?>(null)
    private val runtimeMismatchRef = AtomicReference<String?>(null)
    private val runStartedFlag = AtomicBoolean(false)
    private val runCompletedFlag = AtomicBoolean(false)
    private val pageFinishedFlag = AtomicBoolean(false)
    private val expectedSuitesCount = AtomicInteger(0)
    private val expectedTestsCount = AtomicInteger(0)

    private val orderedOutcomeKeys = CopyOnWriteArrayList<String>()
    private val outcomesByKey = ConcurrentHashMap<String, JestTestOutcome>()
    private val uncaughtErrorList = CopyOnWriteArrayList<String>()
    private val consoleMessageList = CopyOnWriteArrayList<WebViewConsoleMessage>()
    private val workerCommandExecutor: ExecutorService = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "web-test-bridge-dispatch").apply { isDaemon = true }
    }

    fun close() {
        workerCommandExecutor.shutdownNow()
    }

    val activeRuntime: String?
        get() = activeRuntimeRef.get()

    val runtimeMismatchError: String?
        get() = runtimeMismatchRef.get()

    val isRunStarted: Boolean
        get() = runStartedFlag.get()

    val isRunCompleted: Boolean
        get() = runCompletedFlag.get()

    val isPageFinished: Boolean
        get() = pageFinishedFlag.get()

    val uncaughtErrors: List<String>
        get() = uncaughtErrorList.toList()

    val consoleMessages: List<WebViewConsoleMessage>
        get() = consoleMessageList.toList()

    val recordedOutcomes: List<JestTestOutcome>
        get() = orderedOutcomeKeys.mapNotNull { outcomesByKey[it] }

    fun installBridgeHandlers() {
        val wv = webView ?: return
        wv.registerCommunicationFunction(CHANNEL_EVENT) { payloadJson ->
            handleEventCall(payloadJson)
        }
        wv.registerCommunicationFunction(CHANNEL_SCREENSHOT) { payloadJson ->
            handleScreenshotCall(payloadJson)
        }
        wv.registerCommunicationFunction(CHANNEL_INPUT) { payloadJson ->
            handleInputCall(payloadJson)
        }
        wv.registerCommunicationFunction(CHANNEL_VIEWPORT) { payloadJson ->
            handleViewportCall(payloadJson)
        }
        wv.registerCommunicationFunction(CHANNEL_THEME) { payloadJson ->
            handleThemeCall(payloadJson)
        }
        wv.registerCommunicationFunction(CHANNEL_RUNTIME) { payloadJson ->
            handleRuntimeCall(payloadJson)
        }
    }

    fun onConsoleMessage(msg: WebViewConsoleMessage) {
        consoleMessageList.add(msg)
    }

    fun onJavaScriptError(error: String) {
        if (error.isNotBlank()) {
            uncaughtErrorList.add(error)
        }
    }

    fun onPageFinished(@Suppress("UNUSED_PARAMETER") url: String) {
        pageFinishedFlag.set(true)
    }

    fun observeActiveRuntime(runtimeValue: String?) {
        val normalized = runtimeValue?.trim()?.takeIf { it.isNotEmpty() } ?: return
        activeRuntimeRef.compareAndSet(null, normalized)
        activeRuntimeRef.set(normalized)
        if (normalized != requestedRuntime) {
            runtimeMismatchRef.compareAndSet(
                null,
                "Runtime mismatch: requested '$requestedRuntime' but active runtime was '$normalized'."
            )
            completionLatch.countDown()
        }
    }

    fun handleRuntimeCall(payloadJson: String): String {
        val json = parseJsonObject(payloadJson)
        val reportedActive = json["activeRuntime"]?.takeIf { !it.isNull }?.asString()?.trim()?.takeIf { it.isNotEmpty() }
        val reportedRequested = json["requestedRuntime"]?.takeIf { !it.isNull }?.asString()?.trim()?.takeIf { it.isNotEmpty() }
        if (reportedRequested != null && reportedRequested != requestedRuntime) {
            runtimeMismatchRef.compareAndSet(
                null,
                "Requested runtime mismatch: expected '$requestedRuntime' but guest reported '$reportedRequested'."
            )
        }
        if (reportedActive != null) {
            observeActiveRuntime(reportedActive)
        }
        val matched = runtimeMismatchRef.get() == null && (reportedActive == null || reportedActive == requestedRuntime)
        return "{\"ok\":true,\"requestedRuntime\":${quoteJson(requestedRuntime)},\"activeRuntime\":${quoteNullableJson(activeRuntime)},\"matched\":$matched}"
    }

    fun handleEventCall(payloadJson: String): String {
        val json = parseJsonObject(payloadJson)
        val eventType = json["type"]?.asString()?.trim().orEmpty()
        json["activeRuntime"]?.takeIf { !it.isNull }?.asString()?.let { observeActiveRuntime(it) }

        when (eventType) {
            "runStart" -> {
                runStartedFlag.set(true)
                val suitesCnt = json["totalSuites"]?.asInt(0) ?: 0
                val testsCnt = json["totalTests"]?.asInt(0) ?: 0
                expectedSuitesCount.set(suitesCnt)
                expectedTestsCount.set(testsCnt)
                println("[web-runner] runStart totalSuites=$suitesCnt totalTests=$testsCnt activeRuntime=${activeRuntime ?: "null"}")
            }
            "suiteStart" -> {
                runStartedFlag.set(true)
            }
            "testStart" -> {
                runStartedFlag.set(true)
            }
            "testResult" -> {
                runStartedFlag.set(true)
                recordTestResult(json)
            }
            "suiteFinish" -> {
                // Suite outcome counts are tracked individually from testResult telemetry.
            }
            "runComplete" -> {
                runStartedFlag.set(true)
                runCompletedFlag.set(true)
                completionLatch.countDown()
            }
            "uncaughtError" -> {
                val msg = json["message"]?.takeIf { !it.isNull }?.asString().orEmpty()
                val stack = json["stack"]?.takeIf { !it.isNull }?.asString().orEmpty()
                val combined = if (stack.isNotBlank() && !stack.contains(msg)) "$msg\n$stack" else (stack.ifBlank { msg })
                if (combined.isNotBlank()) {
                    uncaughtErrorList.add(combined)
                }
            }
        }
        return "{\"ok\":true}"
    }

    private fun recordTestResult(json: BinaryValue) {
        val suiteName = json["suiteName"]?.takeIf { !it.isNull }?.asString()?.ifBlank { "WebSuite" } ?: "WebSuite"
        val testName = json["testName"]?.takeIf { !it.isNull }?.asString()?.ifBlank { "test" } ?: "test"
        val fullName = json["fullName"]?.takeIf { !it.isNull }?.asString()?.ifBlank { "$suiteName > $testName" }
            ?: "$suiteName > $testName"
        val ancestorsRaw = json["ancestors"]?.arrayElements.orEmpty().mapNotNull { it.takeIf { v -> !v.isNull }?.asString() }
        val ancestors = if (ancestorsRaw.isNotEmpty()) ancestorsRaw else listOf(suiteName)

        val statusRaw = json["status"]?.takeIf { !it.isNull }?.asString()?.uppercase().orEmpty()
        val status = when (statusRaw) {
            "PASS", "PASSED" -> JestTestStatus.PASSED
            "FAIL", "FAILED" -> JestTestStatus.FAILED
            "SKIP", "SKIPPED" -> JestTestStatus.SKIPPED
            "TODO" -> JestTestStatus.TODO
            else -> if (json["passed"]?.asBoolean(true) == true) JestTestStatus.PASSED else JestTestStatus.FAILED
        }
        val durationMs = (json["durationMs"]?.asDouble(0.0) ?: 0.0).coerceAtLeast(0.0)
        val errMsg = json["errorMessage"]?.takeIf { !it.isNull }?.asString()?.takeIf { it.isNotBlank() }
        val errType = json["errorType"]?.takeIf { !it.isNull }?.asString()?.takeIf { it.isNotBlank() } ?: "AssertionError"
        val stackTrace = json["stackTrace"]?.takeIf { !it.isNull }?.asString()?.takeIf { it.isNotBlank() }

        val syntheticError = if (status == JestTestStatus.FAILED) {
            GuestTestFailureException(
                errorType = errType,
                message = errMsg ?: "Test '$fullName' failed",
                remoteStack = stackTrace
            )
        } else {
            null
        }

        val outcome = JestTestOutcome(
            suiteName = suiteName,
            testName = testName,
            fullName = fullName,
            ancestors = ancestors,
            status = status,
            durationMs = durationMs,
            error = syntheticError,
            failureMessage = if (status == JestTestStatus.FAILED) (errMsg ?: "Test '$fullName' failed") else null
        )

        val key = "$suiteName::$fullName"
        val prev = outcomesByKey[key]
        if (prev == null) {
            orderedOutcomeKeys.add(key)
            outcomesByKey[key] = outcome
        } else if (prev.failureMessage.isNullOrBlank() || outcome.error != null) {
            outcomesByKey[key] = outcome
        }
    }

    private fun handleScreenshotCall(@Suppress("UNUSED_PARAMETER") payloadJson: String): String {
        val wv = webView ?: return "{\"ok\":false,\"error\":\"WebView unavailable\"}"
        val (w, h) = wv.captureViewportSize()
        val rgba = wv.captureViewportRgba()
        val pngBytes = encodeRgbaToPng(rgba, w, h)
        val b64 = Base64.getEncoder().encodeToString(pngBytes)
        return "{\"ok\":true,\"width\":$w,\"height\":$h,\"byteLength\":${pngBytes.size},\"pngBase64\":${quoteJson(b64)}}"
    }

    private fun handleInputCall(payloadJson: String): String {
        val wv = webView ?: return "{\"ok\":false,\"error\":\"WebView unavailable\"}"
        val json = parseJsonObject(payloadJson)
        val type = json["type"]?.asString()?.lowercase().orEmpty()
        when (type) {
            "pointer" -> {
                val kind = json["kind"]?.asString().orEmpty().ifBlank { "click" }
                val x = (json["x"]?.asDouble(0.0) ?: 0.0).toFloat()
                val y = (json["y"]?.asDouble(0.0) ?: 0.0).toFloat()
                val button = json["button"]?.asInt(0) ?: 0
                // Enqueue off the host IPC reply path: worker JS blocks on RES_BRIDGE_CALL before its loop can handle CMD_* input.
                dispatchWorkerCommand("input.pointer") {
                    if (kind.equals("click", ignoreCase = true)) {
                        wv.workerSession.dispatchPointerEventSmart("down", x, y, button)
                        wv.workerSession.dispatchPointerEventSmart("up", x, y, button)
                    } else {
                        wv.workerSession.dispatchPointerEventSmart(kind, x, y, button)
                    }
                }
            }
            "wheel" -> {
                val x = (json["x"]?.asDouble(0.0) ?: 0.0).toFloat()
                val y = (json["y"]?.asDouble(0.0) ?: 0.0).toFloat()
                val dx = (json["deltaX"]?.asDouble(0.0) ?: 0.0).toFloat()
                val dy = (json["deltaY"]?.asDouble(0.0) ?: 0.0).toFloat()
                dispatchWorkerCommand("input.wheel") {
                    wv.workerSession.dispatchWheelEventSmart(x, y, dx, dy)
                }
            }
            "key" -> {
                val kind = json["kind"]?.asString().orEmpty().ifBlank { "keydown" }
                val key = json["key"]?.asString().orEmpty()
                val code = json["code"]?.asString().orEmpty().ifBlank { key }
                val keyCode = json["keyCode"]?.asInt(0) ?: 0
                val shift = json["shift"]?.asBoolean(false) ?: false
                val ctrl = json["ctrl"]?.asBoolean(false) ?: false
                val alt = json["alt"]?.asBoolean(false) ?: false
                val meta = json["meta"]?.asBoolean(false) ?: false
                val text = json["text"]?.asString().orEmpty()
                dispatchWorkerCommand("input.key") {
                    wv.workerSession.dispatchKeyEventSmart(kind, key, code, keyCode, shift, ctrl, alt, meta, text)
                }
            }
            else -> return "{\"ok\":false,\"error\":\"Unsupported input type '$type'\"}"
        }
        return "{\"ok\":true}"
    }

    private fun dispatchWorkerCommand(actionName: String, block: () -> Unit) {
        workerCommandExecutor.execute {
            try {
                block()
            } catch (ie: InterruptedException) {
                Thread.currentThread().interrupt()
            } catch (e: Exception) {
                System.err.println("[web-runner] $actionName failed: ${e::class.simpleName}: ${e.message}")
            }
        }
    }

    private fun handleViewportCall(payloadJson: String): String {
        val wv = webView ?: return "{\"ok\":false,\"error\":\"WebView unavailable\"}"
        val json = parseJsonObject(payloadJson)
        val w = (json["width"]?.asInt(1024) ?: 1024).coerceAtLeast(1)
        val h = (json["height"]?.asInt(768) ?: 768).coerceAtLeast(1)
        dispatchWorkerCommand("viewport") { wv.resizeViewport(w, h) }
        return "{\"ok\":true,\"width\":$w,\"height\":$h}"
    }

    private fun handleThemeCall(payloadJson: String): String {
        val wv = webView ?: return "{\"ok\":false,\"error\":\"WebView unavailable\"}"
        val json = parseJsonObject(payloadJson)
        val rawTheme = json["theme"]?.asString()?.trim()?.lowercase().orEmpty()
        val mode = when (rawTheme) {
            "dark" -> ThemeMode.DARK
            "light" -> ThemeMode.LIGHT
            else -> ThemeMode.LIGHT
        }
        dispatchWorkerCommand("theme") { wv.setColorScheme(mode) }
        return "{\"ok\":true,\"theme\":${quoteJson(if (mode == ThemeMode.DARK) "dark" else "light")}}"
    }

    fun buildPreloadScript(suiteFilter: String?, perTestTimeoutMs: Long): String {
        val escapedRuntime = quoteJson(requestedRuntime)
        val escapedFilter = quoteNullableJson(suiteFilter)
        return """
            (function (global) {
                "use strict";
                var win = global || window;
                win.__KJEST_DEFER_MAIN_RUNNER__ = true;
                var api = win.genericUiTest = win.genericUiTest || {};
                api.__requestedRuntime = $escapedRuntime;
                api.__suiteFilter = $escapedFilter;
                api.__perTestTimeoutMs = $perTestTimeoutMs;

                function callHost(name, payloadObjOrStr) {
                    var payload = typeof payloadObjOrStr === "string"
                        ? payloadObjOrStr
                        : JSON.stringify(payloadObjOrStr || {});
                    var out = null;
                    if (win.genericUi && typeof win.genericUi.callCommunicationFunction === "function") {
                        var ret = win.genericUi.callCommunicationFunction(name, payload, function (cbRes) {
                            if (cbRes !== undefined && cbRes !== null) {
                                out = String(cbRes);
                            }
                        });
                        if (out === null && ret !== undefined && ret !== null) {
                            out = String(ret);
                        }
                    }
                    return out;
                }

                api.getRequestedRuntime = function () {
                    return api.__requestedRuntime || null;
                };
                api.selectRuntime = function (rt) {
                    api.__requestedRuntime = rt;
                    return callHost("$CHANNEL_RUNTIME", {
                        action: "selectRuntime",
                        requestedRuntime: rt,
                        activeRuntime: api.activeRuntime || null
                    });
                };
                api.setActiveRuntime = function (rt) {
                    api.activeRuntime = rt;
                    return callHost("$CHANNEL_RUNTIME", {
                        action: "activeRuntime",
                        requestedRuntime: api.getRequestedRuntime(),
                        activeRuntime: rt
                    });
                };
                api.getActiveRuntime = function () {
                    return api.activeRuntime || null;
                };

                api.reportRunStart = function (totalSuites, totalTests, runtime) {
                    return callHost("$CHANNEL_EVENT", {
                        type: "runStart",
                        totalSuites: totalSuites || 0,
                        totalTests: totalTests || 0,
                        requestedRuntime: api.getRequestedRuntime(),
                        activeRuntime: runtime || api.getActiveRuntime()
                    });
                };
                api.reportSuiteStart = function (suiteName) {
                    return callHost("$CHANNEL_EVENT", {
                        type: "suiteStart",
                        suiteName: suiteName || "WebSuite",
                        activeRuntime: api.getActiveRuntime()
                    });
                };
                api.reportTestStart = function (suiteName, testName, fullName) {
                    return callHost("$CHANNEL_EVENT", {
                        type: "testStart",
                        suiteName: suiteName || "WebSuite",
                        testName: testName || "",
                        fullName: fullName || ((suiteName || "WebSuite") + " > " + (testName || "")),
                        activeRuntime: api.getActiveRuntime()
                    });
                };
                api.reportTestResult = function (payload) {
                    var obj = Object.assign({}, payload || {}, {
                        type: "testResult",
                        activeRuntime: (payload && payload.activeRuntime) || api.getActiveRuntime()
                    });
                    return callHost("$CHANNEL_EVENT", obj);
                };
                api.reportSuiteFinish = function (payload) {
                    var obj = Object.assign({}, payload || {}, {
                        type: "suiteFinish",
                        activeRuntime: api.getActiveRuntime()
                    });
                    return callHost("$CHANNEL_EVENT", obj);
                };
                api.reportRunComplete = function (payload) {
                    var obj = Object.assign({}, payload || {}, {
                        type: "runComplete",
                        requestedRuntime: api.getRequestedRuntime(),
                        activeRuntime: (payload && payload.activeRuntime) || api.getActiveRuntime()
                    });
                    return callHost("$CHANNEL_EVENT", obj);
                };

                if (typeof api.listSuites !== "function") {
                    api.listSuites = function () { return []; };
                }
                if (typeof api.runSuites !== "function") {
                    api.runSuites = function () {
                        return Promise.reject(new Error("Guest Kotlin test runtime did not register window.genericUiTest.runSuites"));
                    };
                    api.runSuites.__isPreloadStub = true;
                }

                api.captureScreenshot = function (opts) {
                    var raw = callHost("$CHANNEL_SCREENSHOT", typeof opts === "string" ? opts : (opts || {}));
                    try { return raw ? JSON.parse(raw) : null; } catch (_e) { return raw; }
                };
                api.captureScreenshotPng = function (opts) {
                    var s = api.captureScreenshot(opts);
                    return s && s.pngBase64 ? s.pngBase64 : null;
                };
                api.dispatchPointer = function (kind, x, y, button) {
                    return callHost("$CHANNEL_INPUT", { type: "pointer", kind: kind, x: x, y: y, button: button || 0 });
                };
                api.dispatchWheel = function (x, y, deltaX, deltaY) {
                    return callHost("$CHANNEL_INPUT", { type: "wheel", x: x, y: y, deltaX: deltaX, deltaY: deltaY });
                };
                api.dispatchKey = function (kind, key, code, keyCode, shift, ctrl, alt, meta, text) {
                    return callHost("$CHANNEL_INPUT", {
                        type: "key",
                        kind: kind,
                        key: key,
                        code: code || key,
                        keyCode: keyCode || 0,
                        shift: !!shift,
                        ctrl: !!ctrl,
                        alt: !!alt,
                        meta: !!meta,
                        text: text || ""
                    });
                };
                api.resizeViewport = function (width, height) {
                    return callHost("$CHANNEL_VIEWPORT", { width: width, height: height });
                };
                api.setColorScheme = function (theme) {
                    return callHost("$CHANNEL_THEME", { theme: theme });
                };
                api.getDomMetrics = function (selector) {
                    var doc = win.document;
                    var el = (selector && doc && typeof doc.querySelector === "function") ? doc.querySelector(selector) : null;
                    var rect = (el && typeof el.getBoundingClientRect === "function") ? el.getBoundingClientRect() : null;
                    return {
                        innerWidth: win.innerWidth || 0,
                        innerHeight: win.innerHeight || 0,
                        scrollWidth: doc && doc.documentElement ? (doc.documentElement.scrollWidth || 0) : 0,
                        scrollHeight: doc && doc.documentElement ? (doc.documentElement.scrollHeight || 0) : 0,
                        devicePixelRatio: win.devicePixelRatio || 1,
                        readyState: doc ? doc.readyState : "unknown",
                        requestedRuntime: api.getRequestedRuntime(),
                        activeRuntime: api.getActiveRuntime(),
                        element: rect ? { left: rect.left, top: rect.top, width: rect.width, height: rect.height } : null
                    };
                };

                if (!api.__errorHooksInstalled && typeof win.addEventListener === "function") {
                    api.__errorHooksInstalled = true;
                    win.addEventListener("error", function (ev) {
                        var msg = (ev && ev.message) ? String(ev.message) : "Unhandled window error";
                        var stack = (ev && ev.error && ev.error.stack) ? String(ev.error.stack) : msg;
                        callHost("$CHANNEL_EVENT", { type: "uncaughtError", message: msg, stack: stack });
                    });
                    win.addEventListener("unhandledrejection", function (ev) {
                        var reason = ev ? ev.reason : null;
                        var msg = (reason && reason.message) ? String(reason.message) : String(reason || "Unhandled Promise rejection");
                        var stack = (reason && reason.stack) ? String(reason.stack) : msg;
                        callHost("$CHANNEL_EVENT", { type: "uncaughtError", message: msg, stack: stack });
                    });
                }
            })(typeof window !== "undefined" ? window : globalThis);
        """.trimIndent()
    }

    fun buildRunReport(
        startTimeMs: Long,
        durationMs: Double,
        discoveredSuiteCount: Int,
        timedOut: Boolean
    ): JestRunReport {
        val finalOutcomes = recordedOutcomes.toMutableList()
        val observedRuntime = activeRuntime

        if (runtimeMismatchRef.get() != null) {
            val mismatchMsg = runtimeMismatchRef.get()!!
            finalOutcomes.add(
                JestTestOutcome(
                    suiteName = "SwingWebViewTestRunner",
                    testName = "RuntimeVerification",
                    fullName = "SwingWebViewTestRunner > RuntimeVerification",
                    ancestors = listOf("SwingWebViewTestRunner"),
                    status = JestTestStatus.FAILED,
                    durationMs = 0.0,
                    error = GuestTestFailureException("RuntimeMismatchError", mismatchMsg, mismatchMsg),
                    failureMessage = mismatchMsg
                )
            )
        } else if (observedRuntime != requestedRuntime) {
            val mismatchMsg = if (observedRuntime == null) {
                "Requested runtime '$requestedRuntime', but guest did not report an activeRuntime."
            } else {
                "Runtime mismatch: requested '$requestedRuntime' but active runtime was '$observedRuntime'."
            }
            finalOutcomes.add(
                JestTestOutcome(
                    suiteName = "SwingWebViewTestRunner",
                    testName = "RuntimeVerification",
                    fullName = "SwingWebViewTestRunner > RuntimeVerification",
                    ancestors = listOf("SwingWebViewTestRunner"),
                    status = JestTestStatus.FAILED,
                    durationMs = 0.0,
                    error = GuestTestFailureException("RuntimeMismatchError", mismatchMsg, mismatchMsg),
                    failureMessage = mismatchMsg
                )
            )
        }

        if (timedOut && !isRunCompleted) {
            val msg = "Timed out waiting for '$requestedRuntime' WebView test run completion."
            finalOutcomes.add(
                JestTestOutcome(
                    suiteName = "SwingWebViewTestRunner",
                    testName = "GlobalExecutionTimeout",
                    fullName = "SwingWebViewTestRunner > GlobalExecutionTimeout",
                    ancestors = listOf("SwingWebViewTestRunner"),
                    status = JestTestStatus.FAILED,
                    durationMs = durationMs,
                    error = GuestTestFailureException("TimeoutException", msg, msg),
                    failureMessage = msg
                )
            )
        }

        for ((idx, err) in uncaughtErrors.withIndex()) {
            finalOutcomes.add(
                JestTestOutcome(
                    suiteName = "WebViewUncaughtErrors",
                    testName = "UncaughtError_${idx + 1}",
                    fullName = "WebViewUncaughtErrors > UncaughtError_${idx + 1}",
                    ancestors = listOf("WebViewUncaughtErrors"),
                    status = JestTestStatus.FAILED,
                    durationMs = 0.0,
                    error = GuestTestFailureException("UncaughtGuestError", err, err),
                    failureMessage = err
                )
            )
        }

        val executedTestCount = recordedOutcomes.count {
            it.status == JestTestStatus.PASSED || it.status == JestTestStatus.FAILED
        }
        val effectiveSuiteCount = maxOf(discoveredSuiteCount, expectedSuitesCount.get())
        if (executedTestCount == 0 && !timedOut && runtimeMismatchRef.get() == null && uncaughtErrors.isEmpty()) {
            val msg = if (effectiveSuiteCount > 0) {
                "Zero tests executed even though $effectiveSuiteCount suite(s) were registered."
            } else {
                "Zero tests were discovered or executed for '$requestedRuntime' runtime."
            }
            finalOutcomes.add(
                JestTestOutcome(
                    suiteName = "SwingWebViewTestRunner",
                    testName = "ZeroExecutedTestsGuard",
                    fullName = "SwingWebViewTestRunner > ZeroExecutedTestsGuard",
                    ancestors = listOf("SwingWebViewTestRunner"),
                    status = JestTestStatus.FAILED,
                    durationMs = 0.0,
                    error = GuestTestFailureException("ZeroTestsExecutedError", msg, msg),
                    failureMessage = msg
                )
            )
        }

        return JestRunReport(
            outcomes = finalOutcomes,
            durationMs = durationMs.coerceAtLeast(0.0),
            startTimeMs = startTimeMs
        )
    }

    private fun parseJsonObject(payloadJson: String): BinaryValue {
        val trimmed = payloadJson.trim()
        if (trimmed.isEmpty()) return BinaryValue.Null
        return try {
            BinaryObjectCodec.jsonToValue(trimmed)
        } catch (_: Throwable) {
            BinaryValue.Null
        }
    }

    companion object {
        const val CHANNEL_EVENT: String = "genericui.test.event"
        const val CHANNEL_SCREENSHOT: String = "genericui.test.screenshot"
        const val CHANNEL_INPUT: String = "genericui.test.input"
        const val CHANNEL_VIEWPORT: String = "genericui.test.viewport"
        const val CHANNEL_THEME: String = "genericui.test.theme"
        const val CHANNEL_RUNTIME: String = "genericui.test.runtime"

        fun encodeRgbaToPng(rgba: ByteArray, width: Int, height: Int): ByteArray {
            val w = width.coerceAtLeast(1)
            val h = height.coerceAtLeast(1)
            val img = BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB)
            val pixelCount = w * h
            val argb = IntArray(pixelCount)
            val availablePixels = minOf(pixelCount, rgba.size / 4)
            var src = 0
            for (i in 0 until availablePixels) {
                val r = rgba[src].toInt() and 0xFF
                val g = rgba[src + 1].toInt() and 0xFF
                val b = rgba[src + 2].toInt() and 0xFF
                val a = rgba[src + 3].toInt() and 0xFF
                argb[i] = (a shl 24) or (r shl 16) or (g shl 8) or b
                src += 4
            }
            img.setRGB(0, 0, w, h, argb, 0, w)
            val baos = ByteArrayOutputStream()
            ImageIO.write(img, "png", baos)
            return baos.toByteArray()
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
                    else -> sb.append(ch)
                }
            }
            sb.append('"')
            return sb.toString()
        }
    }
}
