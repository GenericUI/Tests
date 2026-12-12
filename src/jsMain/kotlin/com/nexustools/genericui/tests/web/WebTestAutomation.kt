package com.nexustools.genericui.tests.web

/**
 * Public JS-IR WebView automation and runtime-verification helpers backed by `window.genericUiTest`
 * and `window.genericUi.callCommunicationFunction`.
 */
object WebTestAutomation {
    val activeRuntime: String
        get() = WebTestHostBridge.ACTIVE_RUNTIME

    val isHostBridgeAvailable: Boolean
        get() = WebTestHostBridge.isHostBridgeAvailable

    fun ensureInstalled() {
        WebTestHostBridge.ensureGuestRuntimeInstalled()
    }

    fun getRequestedRuntime(): String? = WebTestHostBridge.getRequestedRuntime()

    fun selectRuntime(runtime: String): Boolean = WebTestHostBridge.selectRuntime(runtime)

    fun captureScreenshot(optionsJson: String = "{}"): String? =
        WebTestHostBridge.callHostCommunication("genericui.test.screenshot", optionsJson)

    fun captureScreenshotPng(optionsJson: String = "{}"): String? {
        val raw = captureScreenshot(optionsJson) ?: return null
        val png: dynamic = js(
            "(function(txt) { try { var o = JSON.parse(txt); return o && o.pngBase64 ? String(o.pngBase64) : null; } catch (_e) { return null; } })"
        )(raw)
        return if (png == null || png === js("undefined")) null else png.toString()
    }

    fun dispatchPointer(kind: String, x: Float, y: Float, button: Int = 0): String? {
        val payload = "{\"type\":\"pointer\",\"kind\":${quote(kind)},\"x\":$x,\"y\":$y,\"button\":$button}"
        return WebTestHostBridge.callHostCommunication("genericui.test.input", payload)
    }

    fun dispatchWheel(x: Float, y: Float, deltaX: Float, deltaY: Float): String? {
        val payload = "{\"type\":\"wheel\",\"x\":$x,\"y\":$y,\"deltaX\":$deltaX,\"deltaY\":$deltaY}"
        return WebTestHostBridge.callHostCommunication("genericui.test.input", payload)
    }

    fun dispatchKey(
        kind: String,
        key: String,
        code: String = key,
        keyCode: Int = 0,
        shift: Boolean = false,
        ctrl: Boolean = false,
        alt: Boolean = false,
        meta: Boolean = false,
        text: String = ""
    ): String? {
        val payload = buildString {
            append("{\"type\":\"key\",")
            append("\"kind\":").append(quote(kind)).append(',')
            append("\"key\":").append(quote(key)).append(',')
            append("\"code\":").append(quote(code)).append(',')
            append("\"keyCode\":").append(keyCode).append(',')
            append("\"shift\":").append(shift).append(',')
            append("\"ctrl\":").append(ctrl).append(',')
            append("\"alt\":").append(alt).append(',')
            append("\"meta\":").append(meta).append(',')
            append("\"text\":").append(quote(text))
            append('}')
        }
        return WebTestHostBridge.callHostCommunication("genericui.test.input", payload)
    }

    fun resizeViewport(width: Int, height: Int): String? =
        WebTestHostBridge.callHostCommunication("genericui.test.viewport", "{\"width\":$width,\"height\":$height}")

    fun setColorScheme(theme: String): String? =
        WebTestHostBridge.callHostCommunication("genericui.test.theme", "{\"theme\":${quote(theme)}}")

    fun getDomMetrics(selector: String? = null): String =
        WebTestHostBridge.getDomMetricsJson(selector)

    private fun quote(value: String): String = buildString {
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
