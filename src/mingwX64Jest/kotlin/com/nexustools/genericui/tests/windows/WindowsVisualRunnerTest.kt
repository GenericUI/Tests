@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.nexustools.genericui.tests.windows

import com.nexustools.genericui.component.action.Button
import com.nexustools.genericui.component.form.TextField
import com.nexustools.genericui.component.fragment.Fragment
import com.nexustools.genericui.component.fragment.FragmentBundle
import com.nexustools.genericui.component.shell.FragmentApplication
import com.nexustools.genericui.component.typography.Text
import com.nexustools.genericui.core.GenericUI
import com.nexustools.genericui.desktop.core.DesktopNativeWidget
import com.nexustools.genericui.enums.system.BackendTarget
import com.nexustools.genericui.tests.DefaultJestElectricRunnerNativeImpl
import com.nexustools.genericui.tests.JestElectricNativeRegistry
import com.nexustools.genericui.tests.JestElectricRunner
import com.nexustools.genericui.tests.ScreenshotVerificationHelper
import com.nexustools.genericui.tests.createPlatformDefaultJestElectricRunner
import com.nexustools.genericui.windows.Win32NativeWindowHost
import com.nexustools.genericui.windows.WindowsNativeFactory
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite
import kotlinx.cinterop.toKString
import platform.posix.getenv
import platform.posix.remove

/**
 * Self-tests for Windows (`WindowsVisualAppRunnerNativeImpl` and `WindowsJestElectricBootstrap`).
 */
@JestSuite
val windowsVisualRunnerSuite: JestSuiteNode = jestSuite("WindowsVisualRunnerTest") {
    afterEach {
        JestElectricNativeRegistry.resetToDefault()
        GenericUI.activeFactory = null
    }

    it("executes FragmentApplication suite on Windows Win32 visual runner") {
        val runner = WindowsJestElectricBootstrap.install(
            visualWindowEnabled = false,
            stepDelayMs = 8L
        )

        val report = JestElectricRunner.describe(
            suiteName = "Windows Win32 Visual Runner Verification",
            visualOnWindows = false,
            runnerImpl = runner
        ) {
            it("initializes WindowsNativeFactory, runs FragmentApplication, and updates Win32 banner") {
                var submittedName = ""
                val appCtrl = launchApp(visualOnWindows = false) {
                    val fragment = object : Fragment() {
                        override fun onCreate(savedState: FragmentBundle?) {
                            val header = Text("Windows Visual Test Ready").apply {
                                id = "win-header"
                            }
                            val input = TextField(value = "", placeholder = "Canvas Name").apply {
                                id = "win-input"
                            }
                            val btn = Button("Create Canvas").apply {
                                id = "win-create-btn"
                                onClick = {
                                    submittedName = input.value
                                    header.text = "Created: $submittedName"
                                }
                            }
                            addChild(header)
                            addChild(input)
                            addChild(btn)
                        }
                    }
                    FragmentApplication(initialFragment = fragment, title = "Win32 Visual Test")
                }

                expect(runner.backendName).toContain("windows-win32")
                appCtrl.findById("win-header").assertTextEquals("Windows Visual Test Ready")
                appCtrl.findById("win-input").performTypeText("Artwork_01")
                appCtrl.findById("win-create-btn").performClick()

                expect(submittedName).toBe("Artwork_01")
                appCtrl.findById("win-header").assertTextEquals("Created: Artwork_01")
                expect(Win32NativeWindowHost.visualTestMode).toBe(true)
            }

            it("captures genuine Win32 hidden offscreen DIB PNG screenshot") {
                val appCtrl = launchApp(visualOnWindows = false) {
                    ScreenshotVerificationHelper.buildStyledSampleFragmentApp("Win32 Offscreen PNG")
                }
                val buffer = appCtrl.captureScreenshot(width = 480, height = 320)
                val pngBytes = appCtrl.captureScreenshotPng(width = 480, height = 320)
                ScreenshotVerificationHelper.assertValidNativePngScreenshot(
                    buffer = buffer,
                    pngBytes = pngBytes,
                    expectedW = 480,
                    expectedH = 320,
                    contextLabel = "Windows"
                )

                val tempDir = (getenv("TEMP")?.toKString() ?: getenv("TMP")?.toKString() ?: ".")
                    .replace('\\', '/').trimEnd('/')
                val outPath = "$tempDir/genericui_win32_runner_shot.png"
                try {
                    val saved = appCtrl.takeScreenshotPng(outPath, width = 480, height = 320)
                    expect(saved).toBe(outPath)
                } finally {
                    remove(outPath)
                }
            }
        }

        expect(report.allPassed).toBe(true)
    }

    it("platform default runner selects WindowsVisualAppRunnerNativeImpl") {
        JestElectricNativeRegistry.resetToDefault()
        val defaultRunner = createPlatformDefaultJestElectricRunner()
        expect(defaultRunner::class).not.toBe(DefaultJestElectricRunnerNativeImpl::class)
        expect(defaultRunner is WindowsVisualAppRunnerNativeImpl).toBe(true)
        expect(JestElectricNativeRegistry.current() is WindowsVisualAppRunnerNativeImpl).toBe(true)
        expect(defaultRunner.backendTarget).toBe(BackendTarget.Windows)
        expect(GenericUI.activeFactory is WindowsNativeFactory).toBe(true)
    }

    it("tracks VBlank registration, visual-only invalidation, and Win32 frame metrics") {
        val w = DesktopNativeWidget(backendToolkit = "windows-win32", nativeClassName = "canvas")
        var vblankTicks = 0
        val callback: (Double?) -> Unit = { vblankTicks++ }
        w.attributes["vblankDispatch"] = callback
        expect(w in DesktopNativeWidget.activeVBlankWidgetsSnapshot()).toBe(true)

        val initialSubtreeVer = w.subtreeMutationVersion
        val initialGlobalVer = DesktopNativeWidget.globalNonOverlayMutationVersion
        w.notifyTreeInvalidated(visualOnly = true)
        expect(w.subtreeMutationVersion).toBe(initialSubtreeVer)
        expect(DesktopNativeWidget.globalNonOverlayMutationVersion).toBe(initialGlobalVer)

        w.disposed = true
        expect(w !in DesktopNativeWidget.activeVBlankWidgetsSnapshot()).toBe(true)

        Win32NativeWindowHost.resetFrameMetrics()
        val snap = Win32NativeWindowHost.getFrameMetricsSnapshot()
        expect(snap.totalPaints).toBe(0)
        expect(snap.surfaceStageOnlyPaints).toBe(0)
        expect(snap.fullWindowPaints).toBe(0)
    }
}
