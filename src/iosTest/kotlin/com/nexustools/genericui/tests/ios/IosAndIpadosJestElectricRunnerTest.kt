package com.nexustools.genericui.tests.ios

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
import com.nexustools.genericui.ios.IosNativeFactory
import com.nexustools.genericui.ipados.IpadosMenuBarBridge
import com.nexustools.genericui.ipados.IpadosNativeFactory
import com.nexustools.genericui.ipados.IpadosWindowImpl
import com.nexustools.genericui.tests.DefaultJestElectricRunnerNativeImpl
import com.nexustools.genericui.tests.JestElectricNativeRegistry
import com.nexustools.genericui.tests.JestElectricRunner
import com.nexustools.genericui.tests.ScreenshotVerificationHelper
import com.nexustools.genericui.tests.createPlatformDefaultJestElectricRunner
import com.nexustools.genericui.tests.ipados.IpadosJestElectricBootstrap
import com.nexustools.genericui.tests.ipados.IpadosJestElectricRunnerNativeImpl
import com.nexustools.genericui.window.TitleBar
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

/**
 * Self-tests for Apple UIKit test runners covering BOTH [BackendTarget.IOS] (`IosNativeFactory`)
 * and [BackendTarget.IPadOS] (`IpadosNativeFactory`).
 */
@JestSuite
val iosAndIpadosJestElectricRunnerSuite: JestSuiteNode = jestSuite("IosAndIpadosJestElectricRunnerTest") {
    afterEach {
        IpadosMenuBarBridge.registerAndRebuild(null)
        JestElectricNativeRegistry.resetToDefault()
        GenericUI.activeFactory = null
    }

    it("executes iOS and iPadOS bootstraps and multi-target UIKit runner suites") {
        val iosRunner = IosJestElectricBootstrap.install()
        expect(iosRunner.backendTarget).toBe(BackendTarget.IOS)
        expect(iosRunner.backendName).toBe("ios-uikit")
        expect(GenericUI.activeFactory?.backendTarget).toBe(BackendTarget.IOS)
        expect(GenericUI.activeFactory is IosNativeFactory).toBe(true)
        expect(JestElectricNativeRegistry.forTarget(BackendTarget.IPadOS) is IpadosJestElectricRunnerNativeImpl).toBe(true)

        val ipadosRunner = IpadosJestElectricBootstrap.install()
        expect(ipadosRunner.backendTarget).toBe(BackendTarget.IPadOS)
        expect(ipadosRunner.backendName).toBe("ipados-uikit")
        expect(GenericUI.activeFactory?.backendTarget).toBe(BackendTarget.IPadOS)
        expect(GenericUI.activeFactory is IpadosNativeFactory).toBe(true)
        expect(JestElectricNativeRegistry.forTarget(BackendTarget.IOS) is IosJestElectricRunnerNativeImpl).toBe(true)

        val reports = JestElectricRunner.runSuiteAcrossTargets(
            suiteName = "Apple UIKit Verification",
            targets = listOf(BackendTarget.IOS, BackendTarget.IPadOS),
            visualOnWindows = false
        ) {
            it("mounts FragmentApplication with target-accurate NativeFactory and UI interactions") {
                val activeFactory = GenericUI.requireFactory()
                val isIpados = activeFactory.backendTarget == BackendTarget.IPadOS
                val appCtrl = launchApp(visualOnWindows = false) {
                    val frag = object : Fragment() {
                        override fun onCreate(savedState: FragmentBundle?) {
                            val titleText = Text("Idle").apply { id = "apple-status" }
                            val input = TextField(value = "", placeholder = "Workspace").apply {
                                id = "apple-input"
                            }
                            val applyBtn = Button("Apply").apply {
                                id = "apple-apply-btn"
                                onClick = {
                                    titleText.text = "${activeFactory.backendName}:${input.value}"
                                }
                            }
                            addChild(titleText)
                            addChild(input)
                            addChild(applyBtn)
                        }
                    }
                    FragmentApplication(initialFragment = frag, title = "Apple Target Test").apply {
                        if (isIpados) {
                            mainWindow.setTitleBar(
                                TitleBar().apply {
                                    addLeading(Button("Sidebar").apply { id = "ipados-sidebar-btn" })
                                }
                            )
                            mainWindow.setMenuBar(
                                MenuBar().apply {
                                    addChild(
                                        Menu("File").apply {
                                            addChild(MenuItem("New Window"))
                                        }
                                    )
                                }
                            )
                        }
                    }
                }

                appCtrl.findById("apple-input").performTypeText("Canvas")
                appCtrl.findById("apple-apply-btn").performClick()
                appCtrl.findById("apple-status").assertTextEquals("${activeFactory.backendName}:Canvas")

                if (isIpados) {
                    expect(activeFactory.supportsMultipleWindows).toBe(true)
                    expect(activeFactory.supportsSystemMenuBar).toBe(true)
                    expect(appCtrl.app.mainWindow.titleCapabilities).toBe(IpadosWindowImpl.DEFAULT_TITLE_CAPABILITIES)
                    expect(IpadosMenuBarBridge.lastBuiltMenus.isNotEmpty()).toBe(true)
                } else {
                    expect(activeFactory.supportsMultipleWindows).toBe(false)
                    expect(activeFactory.supportsSystemMenuBar).toBe(false)
                }
            }

            it("captures genuine UIKit CALayer PNG screenshots on iOS and iPadOS") {
                val activeFactory = GenericUI.requireFactory()
                val appCtrl = launchApp(visualOnWindows = false) {
                    ScreenshotVerificationHelper.buildStyledSampleFragmentApp("UIKit ${activeFactory.backendName}")
                }
                val buffer = appCtrl.captureScreenshot(width = 390, height = 844)
                val pngBytes = appCtrl.captureScreenshotPng(width = 390, height = 844)
                ScreenshotVerificationHelper.assertValidNativePngScreenshot(
                    buffer = buffer,
                    pngBytes = pngBytes,
                    expectedW = 390,
                    expectedH = 844,
                    contextLabel = activeFactory.backendName
                )
            }
        }

        expect(reports.size).toBe(2)
        expect(reports.getValue(BackendTarget.IOS).allPassed).toBe(true)
        expect(reports.getValue(BackendTarget.IPadOS).allPassed).toBe(true)
    }

    it("platform default runner selects IosJestElectricRunnerNativeImpl") {
        JestElectricNativeRegistry.resetToDefault()
        val defaultRunner = createPlatformDefaultJestElectricRunner()
        expect(defaultRunner::class).not.toBe(DefaultJestElectricRunnerNativeImpl::class)
        expect(defaultRunner is IosJestElectricRunnerNativeImpl).toBe(true)
        expect(JestElectricNativeRegistry.current() is IosJestElectricRunnerNativeImpl).toBe(true)
        expect(defaultRunner.backendTarget).toBe(BackendTarget.IOS)
        expect(GenericUI.activeFactory is IosNativeFactory).toBe(true)
    }
}
