package com.nexustools.genericui.tests.swing

import com.nexustools.genericui.animation.Animator
import com.nexustools.genericui.component.action.Button
import com.nexustools.genericui.component.layout.ScrollView
import com.nexustools.genericui.component.layout.VStack
import com.nexustools.genericui.component.shell.Application
import com.nexustools.genericui.component.shell.SplitPane
import com.nexustools.genericui.core.GenericUI
import com.nexustools.genericui.core.UiTimerScheduler
import com.nexustools.genericui.enums.system.BackendTarget
import com.nexustools.genericui.swing.SwingApplicationImpl
import com.nexustools.genericui.threading.GenericUiThreading
import com.nexustools.genericui.tests.DefaultJestElectricRunnerNativeImpl
import com.nexustools.genericui.tests.JestElectricNativeRegistry
import com.nexustools.genericui.tests.JestElectricRunner
import com.nexustools.genericui.tests.JestScreenshotHostIo
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite
import com.nexustools.knode.jest.runner.JestRunConfig
import com.nexustools.knode.jest.runner.JestRunnerEngine
import java.io.File
import java.nio.file.Files

@JestSuite
val jestElectricJvmCoverageSuite: JestSuiteNode = jestSuite("JestElectricJvmCoverageTest") {

    afterEach {
        Animator.cancelAllAnimations()
        UiTimerScheduler.clearAllTimers()
        GenericUiThreading.flushAllQueues()
        Application.current?.dispose()
        SwingApplicationImpl.interactiveSwingGuiEnabled = false
        JestElectricNativeRegistry.resetToDefault()
        GenericUI.activeFactory = null
    }

    it("covers SwingJestEnvironment setup/teardown, JestElectricRunner synchronous entry points, and JestScreenshotHostIo", timeoutMs = 20_000L) {
        val env = SwingJestEnvironment(headless = true, activateRegistry = false)
        expect(env.name).toEqual("swing-headless")
        val swingSuite = JestElectricRunner.suite("SwingEnvSuite", visualOnWindows = false) {
            it("renders inside SwingJestEnvironment") {
                val app = Application(
                    initialContent = VStack().apply {
                        addChild(
                            ScrollView().apply {
                                addChild(
                                    SplitPane().apply {
                                        setFirstPane(VStack().apply { addChild(Button("Left").apply { id = "left-btn" }) })
                                        setSecondPane(VStack().apply { addChild(Button("Right").apply { id = "right-btn" }) })
                                    }
                                )
                            }
                        )
                    },
                    title = "Swing Env App"
                )
                val ctrl = launchApp(visualOnWindows = false) { app }
                val png = ctrl.captureScreenshotPng(320, 240)
                expect(png).toBeNotNull()
                expect(png!!.size).toBeGreaterThan(8)
            }
        }
        val engine = JestRunnerEngine(
            config = JestRunConfig(colors = false, verbose = false),
            environments = listOf(env)
        )
        val envReport = engine.run(listOf(swingSuite))
        expect(envReport.allPassed).toBe(true)

        // Synchronous describe / runVisualAppTestMain / runSuiteForTarget / runSuiteAcrossTargets
        var syncRuns = 0
        val descReport = JestElectricRunner.describe(
            "SyncDescribe",
            visualOnWindows = false,
            runnerImpl = DefaultJestElectricRunnerNativeImpl()
        ) {
            it("sync test") {
                syncRuns += 1
                expect(syncRuns).toEqual(1)
            }
        }
        expect(descReport.allPassed).toBe(true)
        expect(syncRuns).toEqual(1)

        var headlessRuns = 0
        val mainReport = JestElectricRunner.runVisualAppTestMain(
            suiteName = "VisualMainHeadless",
            args = arrayOf("--headless")
        ) {
            it("headless cli arg") {
                headlessRuns += 1
                expect(headlessRuns).toEqual(1)
            }
        }
        expect(mainReport.allPassed).toBe(true)
        expect(headlessRuns).toEqual(1)

        JestElectricNativeRegistry.registerTarget(BackendTarget.Swing, SwingJestElectricRunnerNativeImpl(headless = true))
        val targetReports = JestElectricRunner.runSuiteAcrossTargets(
            suiteName = "SyncTargetSuite",
            targets = listOf(BackendTarget.Swing),
            visualOnWindows = false
        ) {
            it("runs on Swing target") {
                expect(GenericUI.activeFactory?.backendTarget).toEqual(BackendTarget.Swing)
            }
        }
        expect(targetReports[BackendTarget.Swing]?.allPassed).toBe(true)

        // JestScreenshotHostIo & DefaultJestElectricRunnerNativeImpl JPEG/PNG save paths
        val tmpDir = Files.createTempDirectory("jest-shot-io-").toFile()
        try {
            expect(JestScreenshotHostIo.currentWorkingDirectory().isNotEmpty()).toBe(true)
            expect(JestScreenshotHostIo.pathExists(tmpDir.absolutePath)).toBe(true)
            val subDir = File(tmpDir, "nested/shots")
            expect(JestScreenshotHostIo.mkdirs(subDir.absolutePath)).toBe(true)
            val outFile = File(subDir, "test.jpg")
            expect(JestScreenshotHostIo.writeBytes(outFile.absolutePath, byteArrayOf(1, 2, 3, 4))).toBe(true)

            val runner = SwingJestElectricRunnerNativeImpl(headless = true)
            val app = Application(initialContent = VStack().apply { addChild(Button("Shot")) }, title = "ShotApp")
            try {
                val jpgSaved = runner.saveScreenshotJpeg(File(tmpDir, "shot_no_ext").absolutePath, app, quality = 85, width = 320, height = 240)
                expect(jpgSaved).toBeNotNull()
                expect(File(jpgSaved!!).exists()).toBe(true)

                val pngSaved = runner.saveScreenshotPng(File(tmpDir, "shot_png").absolutePath, app, width = 320, height = 240)
                expect(pngSaved).toBeNotNull()
                expect(File(pngSaved!!).exists()).toBe(true)
            } finally {
                runner.closeVisualWindow()
                app.dispose()
            }
        } finally {
            tmpDir.deleteRecursively()
        }
    }
}
