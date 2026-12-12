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
import com.nexustools.genericui.swing.SwingApplicationImpl
import com.nexustools.genericui.tests.DefaultJestElectricRunnerNativeImpl
import com.nexustools.genericui.tests.JestElectricNativeRegistry
import com.nexustools.genericui.threading.GenericUiThreading
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.expect
import com.nexustools.knode.jest.dsl.jestSuite
import java.io.File
import java.nio.file.Files

@JestSuite
val wave12TestsModuleJvmSuite: JestSuiteNode = jestSuite("Wave12TestsModuleJvmTest") {

    afterEach {
        Animator.cancelAllAnimations()
        UiTimerScheduler.clearAllTimers()
        GenericUiThreading.flushAllQueues()
        Application.current?.dispose()
        Application.current = null
        SwingApplicationImpl.interactiveSwingGuiEnabled = false
        System.clearProperty("genericui.appDescriptorClass")
        JestElectricNativeRegistry.resetToDefault()
        GenericUI.activeFactory = null
    }

    it("covers SwingJestElectricRunnerNativeImpl launchVisualWindowForApp, descriptor reflection guards, ScrollView/SplitPane layout, and JestScreenshotHostIo", timeoutMs = 20_000L) {
        val savedFactory = GenericUI.activeFactory
        try {
            val runner = SwingJestElectricRunnerNativeImpl()
            expect(runner.headless).toBe(true)

            // 1. launchVisualWindowForApp with unset descriptor property (derives package descriptor)
            System.clearProperty("genericui.appDescriptorClass")
            val content = VStack().apply {
                addChild(ScrollView().apply { addChild(Text("ScrollItem")) })
                addChild(SplitPane().apply {
                    setFirstPane(Button("PaneA"))
                    setSecondPane(Text("PaneB"))
                })
            }
            val app = Application(initialContent = content, title = "W12 Swing App").apply {
                mainWindow.setMenuBar(MenuBar().apply { addChild(Menu("File").apply { addChild(MenuItem("Quit")) }) })
            }
            runner.launchVisualWindowForApp(app, "W12SwingSuite")
            val shot = runner.captureScreenshot(app, 360, 240)
            expect(shot).toBeNotNull()
            expect(shot!!.width).toBe(360)
            runner.closeVisualWindow()

            // 2. Descriptor reflection NoSuchFieldException & NoSuchMethodException guards
            System.setProperty("genericui.appDescriptorClass", "java.lang.String")
            runner.ensureBackendInitialized()
            System.setProperty("genericui.appDescriptorClass", "com.nexustools.genericui.tests.HeadlessLifecycleMarkerFactory")
            runner.ensureBackendInitialized()

            // 3. DefaultJestElectricRunnerNativeImpl real host writeScreenshotBytes via JestScreenshotHostIo
            val tmpDir = Files.createTempDirectory("w12_swing_shot_").toFile()
            try {
                DefaultJestElectricRunnerNativeImpl.hostWorkingDirectoryProvider = null
                val outPath = File(tmpDir, "nested/w12.png").absolutePath.replace('\\', '/')
                val savedPath = runner.saveScreenshotPng(outPath, app, 200, 140)
                expect(savedPath).toBeNotNull()
                expect(File(savedPath!!).isFile).toBe(true)
            } finally {
                tmpDir.deleteRecursively()
            }
        } finally {
            GenericUI.activeFactory = savedFactory
        }
    }
}
