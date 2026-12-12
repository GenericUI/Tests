package com.nexustools.genericui.tests.web

import com.nexustools.genericui.component.shell.Application
import com.nexustools.genericui.core.GenericUI
import com.nexustools.genericui.enums.system.BackendTarget
import com.nexustools.genericui.enums.ui.ThemeMode
import com.nexustools.genericui.geometry.Size
import com.nexustools.genericui.tests.DefaultJestElectricRunnerNativeImpl
import com.nexustools.genericui.tests.JestSuiteReport
import com.nexustools.genericui.tests.JestTestResult
import com.nexustools.genericui.web.WebApplicationImpl
import com.nexustools.genericui.web.WebBrowserDomBridge
import com.nexustools.genericui.web.WebNativeFactory
import com.nexustools.genericui.web.WebWindowImpl
import com.nexustools.knode.KNode

/**
 * Web HTML5 DOM runner implementation of `JestElectricRunnerNativeImpl`.
 *
 * Automatically forwards suite and test execution lifecycle events to the host
 * GenericUI `WebView` communication functions (`window.genericUi.call(...)`) when
 * running inside the GenericUI Web Test Runner.
 */
class WebJestElectricRunnerNativeImpl : DefaultJestElectricRunnerNativeImpl() {

    private var activeSuiteName: String = ""
    private val activeSuiteResults = ArrayList<JestTestResult>()

    override val backendTarget: BackendTarget
        get() = BackendTarget.Web

    override val backendName: String
        get() = "web-dom"

    override fun ensureBackendInitialized() {
        if (GenericUI.activeFactory?.backendTarget != BackendTarget.Web) {
            GenericUI.initialize(WebNativeFactory())
        }
    }

    override fun launchVisualWindowForApp(app: Application, suiteName: String) {
        if (suiteName.isNotBlank() && suiteName != activeSuiteName) {
            onSuiteStart(suiteName)
        }
        super.launchVisualWindowForApp(app, suiteName)
    }

    override fun updateVisualTestBanner(testName: String, status: String) {
        super.updateVisualTestBanner(testName, status)
        val sep = testName.lastIndexOf(" > ")
        val suitePath = if (sep >= 0) testName.substring(0, sep) else activeSuiteName.ifEmpty { "WebSuite" }
        val leafName = if (sep >= 0) testName.substring(sep + 3) else testName
        if (activeSuiteName.isEmpty() && suitePath.isNotEmpty()) {
            onSuiteStart(suitePath)
        }
        when (status.uppercase()) {
            "RUNNING" -> onTestStart(suitePath, leafName)
            "PASS" -> onTestFinish(
                JestTestResult(
                    suitePath = suitePath,
                    testName = leafName,
                    passed = true,
                    durationMs = 1L
                )
            )
            "FAIL" -> onTestFinish(
                JestTestResult(
                    suitePath = suitePath,
                    testName = leafName,
                    passed = false,
                    durationMs = 1L,
                    failureMessage = "Test '$testName' failed"
                )
            )
        }
    }

    override fun closeVisualWindow() {
        if (activeSuiteName.isNotEmpty() || activeSuiteResults.isNotEmpty()) {
            val report = JestSuiteReport(
                suiteName = activeSuiteName.ifEmpty { "WebSuite" },
                results = activeSuiteResults.toList()
            )
            onSuiteFinish(report)
            activeSuiteName = ""
            activeSuiteResults.clear()
        }
        super.closeVisualWindow()
    }

    override fun configureDisplay(
        widthPx: Int,
        heightPx: Int,
        densityDpi: Int,
        darkMode: Boolean?
    ) {
        val targetW = widthPx.coerceAtLeast(1)
        val targetH = heightPx.coerceAtLeast(1)
        WebWindowImpl.activeWindow?.setWindowSize(Size(targetW, targetH))
        if (darkMode != null) {
            val mode = if (darkMode) ThemeMode.DARK else ThemeMode.LIGHT
            val bsTheme = if (darkMode) "dark" else "light"
            WebApplicationImpl.activeApplication?.setThemeMode(mode)
            WebBrowserDomBridge.syncBootstrapTheme(bsTheme)
            WebBrowserDomBridge.setDocumentTheme(bsTheme)
        }
        super.configureDisplay(targetW, targetH, densityDpi, darkMode)
    }

    override fun saveScreenshotPng(
        outputPath: String,
        app: Application?,
        width: Int,
        height: Int
    ): String? {
        if (!canPersistScreenshotBytes()) {
            pumpUiEvents(16L)
            return null
        }
        return super.saveScreenshotPng(outputPath, app, width, height)
    }

    override fun saveScreenshotJpeg(
        outputPath: String,
        app: Application?,
        quality: Int,
        width: Int,
        height: Int
    ): String? {
        if (!canPersistScreenshotBytes()) {
            pumpUiEvents(16L)
            return null
        }
        return super.saveScreenshotJpeg(outputPath, app, quality, width, height)
    }

    private fun canPersistScreenshotBytes(): Boolean {
        if (hostWriteBytesHook != null) return true
        if (WebBrowserDomBridge.isBrowserEnvironment || WebTestHostBridge.isHostBridgeAvailable) {
            return false
        }
        return try {
            KNode.fs.existsSync(".")
            true
        } catch (_: Throwable) {
            false
        }
    }

    fun onSuiteStart(suiteName: String) {
        activeSuiteName = suiteName
        activeSuiteResults.clear()
        WebTestHostBridge.notifySuiteStart(suiteName)
    }

    fun onTestStart(suitePath: String, testName: String) {
        WebTestHostBridge.notifyTestStart(suitePath, testName)
    }

    fun onTestFinish(result: JestTestResult) {
        activeSuiteResults.add(result)
        WebTestHostBridge.notifyTestFinish(result)
    }

    fun onSuiteFinish(report: JestSuiteReport) {
        WebTestHostBridge.notifySuiteFinish(report)
    }
}
