package com.nexustools.genericui.tests.swing

import com.nexustools.genericui.animation.Animator
import com.nexustools.genericui.component.action.Button
import com.nexustools.genericui.component.layout.ScrollView
import com.nexustools.genericui.component.layout.VStack
import com.nexustools.genericui.component.shell.Application
import com.nexustools.genericui.component.shell.Menu
import com.nexustools.genericui.component.shell.MenuBar
import com.nexustools.genericui.component.shell.MenuItem
import com.nexustools.genericui.component.shell.SplitPane
import com.nexustools.genericui.component.typography.Text
import com.nexustools.genericui.core.GenericUI
import com.nexustools.genericui.core.UiTimerScheduler
import com.nexustools.genericui.enums.system.BackendTarget
import com.nexustools.genericui.enums.ui.ThemeMode
import com.nexustools.genericui.swing.SwingApplicationImpl
import com.nexustools.genericui.swing.SwingNativeFactory
import com.nexustools.genericui.tests.JestElectricNativeRegistry
import com.nexustools.genericui.tests.JestElectricRunner
import com.nexustools.genericui.threading.GenericUiThreading
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

@JestSuite
val wave11TestsModuleJvmSuite: JestSuiteNode = jestSuite("Wave11TestsModuleJvmTest") {

    afterEach {
        Animator.cancelAllAnimations()
        UiTimerScheduler.clearAllTimers()
        GenericUiThreading.flushAllQueues()
        Application.current?.dispose()
        SwingApplicationImpl.interactiveSwingGuiEnabled = false
        System.clearProperty("genericui.appDescriptorClass")
        JestElectricNativeRegistry.resetToDefault()
        GenericUI.activeFactory = null
    }

    it("covers SwingJestElectricRunnerNativeImpl fallback dimensions, dark theme, PNG bytes, descriptor guard, and async target runner", timeoutMs = 20_000L) {
        val runner = SwingJestElectricRunnerNativeImpl(headless = true)
        System.setProperty("genericui.appDescriptorClass", "com.nexustools.genericui.nonexistent.MissingDescriptor")
        runner.ensureBackendInitialized()

        // Null app when activeApp == null and Application.current == null
        Application.current = null
        expect(runner.captureScreenshot(null, 320, 240)).toBeNull()
        expect(runner.captureScreenshotPng(null, 320, 240)).toBeNull()

        // Dark theme + ScrollView + SplitPane + MenuBar + zero width/height fallback
        GenericUI.initialize(SwingNativeFactory())
        val darkApp = Application(
            initialContent = VStack().apply {
                addChild(
                    ScrollView().apply {
                        addChild(
                            SplitPane().apply {
                                setFirstPane(Button("First"))
                                setSecondPane(Text("Second"))
                            }
                        )
                    }
                )
            },
            title = "W11 Dark Swing"
        ).apply {
            setThemeMode(ThemeMode.DARK)
            mainWindow.setMenuBar(MenuBar().apply { addChild(Menu("View").apply { addChild(MenuItem("Zoom")) }) })
        }

        val fallbackSizeShot = runner.captureScreenshot(darkApp, 0, 0)
        expect(fallbackSizeShot).toBeNotNull()
        expect(fallbackSizeShot!!.width > 0).toBe(true)

        val pngBytes = runner.captureScreenshotPng(darkApp, 320, 240)
        expect(pngBytes).toBeNotNull()
        expect(pngBytes!!.size > 16).toBe(true)

        // runSuiteForTargetAsync & runSuiteAcrossTargetsAsync on Swing
        JestElectricNativeRegistry.registerTarget(BackendTarget.Swing, runner)
        val asyncTargetReport = JestElectricRunner.runSuiteForTargetAsync(
            suiteName = "W11SwingAsyncTarget",
            target = BackendTarget.Swing,
            visualOnWindows = false
        ) {
            it("runs inside Swing async target") {
                expect(1 + 1).toBe(2)
            }
        }
        expect(asyncTargetReport.allPassed).toBe(true)

        var acrossRuns = 0
        val asyncAcross = JestElectricRunner.runSuiteAcrossTargetsAsync(
            suiteName = "W11SwingAcrossAsync",
            targets = listOf(BackendTarget.Swing),
            visualOnWindows = false
        ) {
            it("runs across Swing async target") {
                acrossRuns += 1
                expect(acrossRuns).toEqual(1)
            }
        }
        expect(asyncAcross[BackendTarget.Swing]?.allPassed).toBe(true)
        expect(acrossRuns).toEqual(1)
        runner.closeVisualWindow()
    }
}
