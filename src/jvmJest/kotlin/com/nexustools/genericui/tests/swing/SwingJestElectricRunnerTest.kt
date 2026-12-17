package com.nexustools.genericui.tests.swing

import com.nexustools.genericui.component.action.Button
import com.nexustools.genericui.component.form.TextField
import com.nexustools.genericui.component.fragment.Fragment
import com.nexustools.genericui.component.fragment.FragmentBundle
import com.nexustools.genericui.component.shell.FragmentApplication
import com.nexustools.genericui.component.shell.Menu
import com.nexustools.genericui.component.shell.MenuBar
import com.nexustools.genericui.component.shell.MenuItem
import com.nexustools.genericui.component.typography.Text
import com.nexustools.genericui.core.GenericUI
import com.nexustools.genericui.enums.system.BackendTarget
import com.nexustools.genericui.image.ImageFormat
import com.nexustools.genericui.image.codec.LibPngCodec
import com.nexustools.genericui.swing.SwingApplicationImpl
import com.nexustools.genericui.swing.SwingNativeFactory
import com.nexustools.genericui.tests.DefaultJestElectricRunnerNativeImpl
import com.nexustools.genericui.tests.JestElectricNativeRegistry
import com.nexustools.genericui.tests.JestElectricRunner
import com.nexustools.genericui.tests.ScreenshotVerificationHelper
import com.nexustools.genericui.tests.createPlatformDefaultJestElectricRunner
import com.nexustools.genericui.threading.GenericUiThreading
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.jestSuite
import java.io.File
import java.nio.file.Files

@JestSuite
val swingJestElectricRunnerSuite: JestSuiteNode = jestSuite("SwingJestElectricRunnerTest") {
    afterEach {
        GenericUiThreading.flushAllQueues()
        SwingApplicationImpl.interactiveSwingGuiEnabled = true
        GenericUI.activeFactory = null
        JestElectricNativeRegistry.resetToDefault()
    }

    it("runs Swing JestElectricRunner suite with SwingNativeFactory and captures PNG screenshots") {
        val swingRunnerImpl = SwingJestElectricBootstrap.install(headless = true)
        try {
            val report = JestElectricRunner.runSuite(
                suiteName = "Swing JestElectricRunner Suite",
                visualOnWindows = false,
                runnerImpl = swingRunnerImpl
            ) {
                it("mounts SwingNativeFactory application and dispatches UI actions") {
                    val appCtrl = launchApp(visualOnWindows = false) {
                        val frag = object : Fragment() {
                            override fun onCreate(savedState: FragmentBundle?) {
                                val label = Text("Swing Idle").apply {
                                    id = "swing-status"
                                }
                                val field = TextField(value = "Initial").apply {
                                    id = "swing-field"
                                }
                                val btn = Button("Apply").apply {
                                    id = "swing-apply-btn"
                                    onClick = {
                                        label.text = "Applied: ${field.value}"
                                    }
                                }
                                addChild(label)
                                addChild(field)
                                addChild(btn)
                            }
                        }
                        FragmentApplication(initialFragment = frag, title = "Swing Test App")
                    }

                    expect(swingRunnerImpl.backendName).toBe("swing-jest-electric")
                    appCtrl.findById("swing-status").assertTextEquals("Swing Idle")
                    appCtrl.findById("swing-field").performTypeText("UpdatedSwingValue")
                    appCtrl.findById("swing-apply-btn").performClick()
                    appCtrl.findById("swing-status").assertTextEquals("Applied: UpdatedSwingValue")
                }

                it("captures genuine Swing headless offscreen screenshots and valid PNG files") {
                    val appCtrl = launchApp(visualOnWindows = false) {
                        ScreenshotVerificationHelper.buildStyledSampleFragmentApp("Swing Headless PNG").apply {
                            val bar = MenuBar().apply {
                                addChild(
                                    Menu("File").apply {
                                        addChild(MenuItem("Export"))
                                    }
                                )
                            }
                            mainWindow.setMenuBar(bar)
                        }
                    }

                    val buffer = appCtrl.captureScreenshot(width = 480, height = 320)
                    val pngBytes = appCtrl.captureScreenshotPng(width = 480, height = 320)
                    ScreenshotVerificationHelper.assertValidNativePngScreenshot(
                        buffer = buffer,
                        pngBytes = pngBytes,
                        expectedW = 480,
                        expectedH = 320,
                        contextLabel = "Swing"
                    )

                    val tmpFile = Files.createTempFile("swing-jest-shot-", ".png").toFile()
                    try {
                        val savedPath = appCtrl.takeScreenshot(tmpFile.absolutePath, width = 480, height = 320)
                        expect(savedPath).toBe(tmpFile.absolutePath.replace('\\', '/'))
                        val diskBytes = File(savedPath!!).readBytes()
                        expect(ScreenshotVerificationHelper.hasPngMagicHeader(diskBytes)).toBe(true)
                        val diskMeta = LibPngCodec.probePngMetadata(diskBytes)
                        expect(diskMeta.format).toBe(ImageFormat.PNG)
                        expect(diskMeta.width).toBe(480)
                        expect(diskMeta.height).toBe(320)
                    } finally {
                        tmpFile.delete()
                    }
                }
            }

            expect(report.allPassed).toBe(true)
        } finally {
            try {
                swingRunnerImpl.closeVisualWindow()
            } catch (e: Exception) {
                System.err.println("[SwingJestElectricRunnerTest] closeVisualWindow failed: ${e.message}")
            }
        }
    }

    it("platform default runner selects SwingJestElectricRunnerNativeImpl on JVM") {
        JestElectricNativeRegistry.resetToDefault()
        val defaultRunner = createPlatformDefaultJestElectricRunner()
        expect(defaultRunner::class).not.toBe(DefaultJestElectricRunnerNativeImpl::class)
        expect(defaultRunner is SwingJestElectricRunnerNativeImpl).toBe(true)
        expect(JestElectricNativeRegistry.current() is SwingJestElectricRunnerNativeImpl).toBe(true)
        expect(defaultRunner.backendTarget).toBe(BackendTarget.Swing)
        expect(GenericUI.activeFactory is SwingNativeFactory).toBe(true)
        expect(GenericUI.activeFactory).toBeNotNull()
    }
}
