package com.nexustools.genericui.tests

import com.nexustools.genericui.component.shell.Application
import com.nexustools.genericui.core.AbstractComponent
import com.nexustools.genericui.core.Disposable
import com.nexustools.genericui.enums.system.BackendTarget

/**
 * Platform-native runner bridge for `JestElectricRunner`.
 *
 * Each GenericUI target backend (`Windows`, `MacOS`, `Gtk`, `Kde`, `Swing`,
 * `Android`, `IOS`, `IPadOS`, `Web`) provides a concrete implementation of this interface.
 *
 * On Windows, the implementation launches the actual Win32 window via
 * `Win32NativeWindowHost` with `visualTestMode = true`, renders a live visual test banner
 * in the window titlebar, pumps the Win32 message queue between interactions, and performs
 * automated interactions directly against the live GUI.
 */
interface JestElectricRunnerNativeImpl : Disposable {

    /**
     * Identifier for the active native backend (for example `"windows-win32-visual"`, `"swing-jest-electric"`, `"android-robolectric"`, `"ipados-uikit"`).
     */
    val backendName: String

    /**
     * Associated [BackendTarget] for this runner implementation, or `null` for generic headless runners.
     */
    val backendTarget: BackendTarget?
        get() = null

    /**
     * Returns `true` when an interactive visual native window is currently open on screen.
     */
    val isVisualWindowActive: Boolean

    /**
     * Ensures the underlying `GenericUI` `NativeFactory` and platform toolkit are initialized.
     */
    fun ensureBackendInitialized()

    /**
     * Launches the given [app] for testing.
     * On Windows (when visual mode is enabled), this creates and displays the real
     * Win32 native window on screen so the developer can watch the automated test run live.
     */
    fun launchVisualWindowForApp(app: Application, suiteName: String)

    /**
     * Updates the visual test status banner (for example in the Win32 titlebar or overlay)
     * with the currently executing [testName] and [status].
     */
    fun updateVisualTestBanner(testName: String, status: String)

    /**
     * Pumps pending UI/window events and advances CSS/layout transitions by [durationMs].
     */
    fun pumpUiEvents(durationMs: Long = 32L)

    /**
     * Dispatches a native + logical click event to [component].
     */
    fun performNativeClick(component: AbstractComponent): Boolean

    /**
     * Dispatches a native + logical hover state change to [component].
     */
    fun performNativeHover(component: AbstractComponent): Boolean

    /**
     * Dispatches a native + logical focus event to [component].
     */
    fun performNativeFocus(component: AbstractComponent): Boolean

    /**
     * Types [text] into a text-input [component] (`TextField` / `TextArea`) and fires change callbacks.
     */
    fun performNativeTypeText(component: AbstractComponent, text: String): Boolean

    /**
     * Invokes a top-level menu item matching [menuTitle] -> [itemLabel] on [app].
     */
    fun performNativeMenuClick(app: Application, menuTitle: String, itemLabel: String): Boolean

    /**
     * Closes any active visual native window opened during the test session.
     */
    fun closeVisualWindow()

    /**
     * Returns `true` when screenshot capture is supported by this runner implementation.
     */
    val isScreenshotSupported: Boolean
        get() = true

    /**
     * Captures a rendered screenshot of [app] (or the active application) as an [com.nexustools.genericui.image.ImageBuffer].
     */
    fun captureScreenshot(
        app: Application? = null,
        width: Int = 1280,
        height: Int = 800
    ): com.nexustools.genericui.image.ImageBuffer? = null

    /**
     * Captures a rendered screenshot of [app] (or the active application) encoded as PNG bytes.
     */
    fun captureScreenshotPng(
        app: Application? = null,
        width: Int = 1280,
        height: Int = 800
    ): ByteArray? = null

    /**
     * Captures a rendered screenshot of [app] (or the active application) and saves it as a standard
     * PNG file at [outputPath] (or under `examples/screenshots/` when relative).
     */
    fun saveScreenshotPng(
        outputPath: String,
        app: Application? = null,
        width: Int = 1280,
        height: Int = 800
    ): String? = null

    /**
     * Captures a rendered screenshot of [app] (or the active application) and saves it as a standard
     * Baseline DCT + Huffman JFIF/JPEG file at [outputPath] (or under `examples/screenshots/` when relative).
     */
    fun saveScreenshotJpeg(
        outputPath: String,
        app: Application? = null,
        quality: Int = 90,
        width: Int = 1280,
        height: Int = 800
    ): String? = null

    /**
     * Returns the [RoboElectricPlatformBridge] when running under Android `RoboElectricRunner`,
     * or `null` on all non-Android backends.
     */
    val roboElectricPlatformBridge: RoboElectricPlatformBridge?
        get() = null

    /**
     * Configures the active platform display/viewport dimensions, pixel density, and optional
     * light/dark appearance mode for the current test run.
     */
    fun configureDisplay(
        widthPx: Int,
        heightPx: Int,
        densityDpi: Int = 160,
        darkMode: Boolean? = null
    ) {}

    /**
     * Resets transient per-test platform state (e.g., Android Robolectric shadows and main `Looper`
     * queue) at the end of each test case.
     */
    fun resetPerTestState() {}

    override fun dispose() {
        closeVisualWindow()
    }
}
