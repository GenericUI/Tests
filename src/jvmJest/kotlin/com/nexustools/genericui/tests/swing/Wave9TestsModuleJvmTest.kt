package com.nexustools.genericui.tests.swing

import com.nexustools.genericui.animation.Animator
import com.nexustools.genericui.component.action.Button
import com.nexustools.genericui.component.layout.ScrollView
import com.nexustools.genericui.component.layout.VStack
import com.nexustools.genericui.component.shell.Application
import com.nexustools.genericui.component.shell.FragmentApplication
import com.nexustools.genericui.component.shell.Menu
import com.nexustools.genericui.component.shell.MenuBar
import com.nexustools.genericui.component.shell.MenuItem
import com.nexustools.genericui.component.shell.SplitPane
import com.nexustools.genericui.component.fragment.Fragment
import com.nexustools.genericui.component.typography.Text
import com.nexustools.genericui.core.GenericUI
import com.nexustools.genericui.core.UiTimerScheduler
import com.nexustools.genericui.swing.SwingApplicationImpl
import com.nexustools.genericui.swing.SwingNativeFactory
import com.nexustools.genericui.tests.DefaultJestElectricRunnerNativeImpl
import com.nexustools.genericui.tests.JestElectricNativeRegistry
import com.nexustools.genericui.tests.JestElectricRunner
import com.nexustools.genericui.threading.GenericUiThreading
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite
import com.nexustools.knode.jest.runner.JestRunConfig
import com.nexustools.knode.jest.runner.JestRunnerEngine
import javax.swing.SwingUtilities

@JestSuite
val wave9TestsModuleJvmSuite: JestSuiteNode = jestSuite("Wave9TestsModuleJvmTest") {

    afterEach {
        Animator.cancelAllAnimations()
        UiTimerScheduler.clearAllTimers()
        GenericUiThreading.flushAllQueues()
        Application.current?.dispose()
        SwingApplicationImpl.interactiveSwingGuiEnabled = false
        JestElectricNativeRegistry.resetToDefault()
        GenericUI.activeFactory = null
    }

    it("covers SwingJestElectricBootstrap.installIfEnabled, SwingJestEnvironment activateRegistry=true, and SwingJestElectricRunnerNativeImpl EDT/ScrollPane/SplitPane/FragmentApplication", timeoutMs = 20_000L) {
        // 1. SwingJestElectricBootstrap.installIfEnabled when not yet SwingJestElectricRunnerNativeImpl, then when already installed
        JestElectricNativeRegistry.register(DefaultJestElectricRunnerNativeImpl())
        val firstInstall = SwingJestElectricBootstrap.installIfEnabled()
        val secondInstall = SwingJestElectricBootstrap.installIfEnabled()
        expect(firstInstall === secondInstall).toBe(true)

        // 2. SwingJestEnvironment with activateRegistry = true and previous activeFactory != null
        GenericUI.initialize(SwingNativeFactory())
        val envActive = SwingJestEnvironment(headless = true, activateRegistry = true)
        val envSuite = JestElectricRunner.suite("W9SwingEnvActive", visualOnWindows = false) {
            it("captures Swing screenshot on EDT with MenuBar, ScrollView, and SplitPane") {
                val app = Application(
                    initialContent = VStack().apply {
                        addChild(
                            ScrollView().apply {
                                addChild(
                                    SplitPane().apply {
                                        setFirstPane(Button("Left"))
                                        setSecondPane(Button("Right"))
                                    }
                                )
                            }
                        )
                    },
                    title = "W9 Swing App"
                ).apply {
                    mainWindow.setMenuBar(MenuBar().apply { addChild(Menu("File").apply { addChild(MenuItem("Exit")) }) })
                }
                val runner = envActive.runnerImpl!!
                runner.launchVisualWindowForApp(app, "W9SwingEnvActive")
                var edtShotSize = 0
                SwingUtilities.invokeAndWait {
                    edtShotSize = runner.captureScreenshot(app, 320, 240)?.bytes?.size ?: 0
                }
                expect(edtShotSize > 0).toBe(true)
                runner.closeVisualWindow()
            }
        }
        val report = JestRunnerEngine(JestRunConfig(colors = false, verbose = false), environments = listOf(envActive)).run(listOf(envSuite))
        expect(report.allPassed).toBe(true)

        // 3. FragmentApplication fallbackRoot path in SwingJestElectricRunnerNativeImpl
        val fragApp = FragmentApplication(
            initialFragment = Fragment().apply { addChild(Text("W9 Fragment App")) },
            title = "W9 Frag"
        )
        val runner = SwingJestElectricRunnerNativeImpl(headless = true)
        runner.ensureBackendInitialized()
        fragApp.run(GenericUI.requireFactory())
        val fragPng = runner.captureScreenshotPng(fragApp, 320, 240)
        expect(fragPng).toBeNotNull()
        runner.closeVisualWindow()
        fragApp.dispose()
    }
}
