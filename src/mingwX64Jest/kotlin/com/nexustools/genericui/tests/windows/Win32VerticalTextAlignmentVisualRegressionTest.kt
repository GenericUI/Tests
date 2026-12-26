@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.nexustools.genericui.tests.windows

import com.nexustools.genericui.component.action.Button
import com.nexustools.genericui.component.form.NumberField
import com.nexustools.genericui.component.form.Switch
import com.nexustools.genericui.component.form.TextField
import com.nexustools.genericui.component.fragment.Fragment
import com.nexustools.genericui.component.fragment.FragmentBundle
import com.nexustools.genericui.component.layout.HStack
import com.nexustools.genericui.component.layout.VStack
import com.nexustools.genericui.component.shell.FragmentApplication
import com.nexustools.genericui.component.typography.Badge
import com.nexustools.genericui.component.typography.Label
import com.nexustools.genericui.core.GenericUI
import com.nexustools.genericui.enums.bootstrap.AlignItems
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.genericui.style.css.CssEdgeLengths
import com.nexustools.genericui.style.css.CssLength
import com.nexustools.genericui.tests.JestElectricNativeRegistry
import com.nexustools.genericui.tests.JestElectricRunner
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

/**
 * Visual regression tests for Win32 `Static` label vertical centering / padding insets
 * and single-line `TextField` / `NumberField` vertical alignment.
 */
@JestSuite
val win32VerticalTextAlignmentVisualRegressionSuite: JestSuiteNode = jestSuite("Win32VerticalTextAlignmentVisualRegressionTest") {
    afterEach {
        JestElectricNativeRegistry.resetToDefault()
        GenericUI.activeFactory = null
    }

    it("renders Win32 Static labels and single-line inputs with proper padding and vertical centering") {
        val runner = WindowsJestElectricBootstrap.install(
            visualWindowEnabled = false,
            stepDelayMs = 8L
        )

        val report = JestElectricRunner.describe(
            suiteName = "Win32 Vertical Text Alignment Visual Verification",
            visualOnWindows = false,
            runnerImpl = runner
        ) {
            it("captures dark layout with centered labels, padded header, TextField, and NumberField") {
                val appCtrl = launchApp(visualOnWindows = false) {
                    val fragment = object : Fragment() {
                        override fun onCreate(savedState: FragmentBundle?) {
                            val root = VStack().apply {
                                id = "align-root"
                                style.apply {
                                    backgroundColor = RgbaColor.fromHex("#10131A")
                                    padding = CssEdgeLengths.px(12)
                                    gap = CssLength.px(12)
                                    width = CssLength.px(520)
                                }
                            }

                            val row = HStack().apply {
                                id = "align-row"
                                bootstrap.alignItems = AlignItems.CENTER
                                style.apply {
                                    backgroundColor = RgbaColor.fromHex("#181B24")
                                    height = CssLength.px(44)
                                    paddingLeft = CssLength.px(12)
                                    paddingRight = CssLength.px(12)
                                    gap = CssLength.px(10)
                                }
                            }
                            val statusLabel = Label("Status").apply {
                                id = "status-label"
                                style.apply {
                                    color = RgbaColor.fromHex("#F0F4F8")
                                }
                            }
                            val badge = Badge("Connected").apply {
                                id = "status-badge"
                            }
                            val actionBtn = Button("Action").apply {
                                id = "action-btn"
                            }
                            val gpuSwitch = Switch(label = "Enable GPU", checked = true).apply {
                                id = "gpu-switch"
                            }
                            row.addChild(statusLabel)
                            row.addChild(badge)
                            row.addChild(actionBtn)
                            row.addChild(gpuSwitch)

                            val paddedHeader = Label("Padded Header").apply {
                                id = "padded-header"
                                style.apply {
                                    backgroundColor = RgbaColor.fromHex("#181B24")
                                    color = RgbaColor.fromHex("#F0F4F8")
                                    paddingTop = CssLength.px(10)
                                    paddingBottom = CssLength.px(10)
                                    paddingLeft = CssLength.px(14)
                                    paddingRight = CssLength.px(14)
                                    height = CssLength.px(44)
                                }
                            }

                            val pathField = TextField(value = "C:\\ProgramData\\ffmpeg.exe").apply {
                                id = "path-field"
                                style.apply {
                                    height = CssLength.px(32)
                                    width = CssLength.px(360)
                                }
                            }

                            val numberField = NumberField(numericValue = 42.0).apply {
                                id = "number-field"
                                style.apply {
                                    height = CssLength.px(32)
                                    width = CssLength.px(120)
                                }
                            }

                            root.addChild(row)
                            root.addChild(paddedHeader)
                            root.addChild(pathField)
                            root.addChild(numberField)
                            addChild(root)
                        }
                    }
                    FragmentApplication(initialFragment = fragment, title = "Win32 Text Alignment Test")
                }

                val shot = requireNotNull(appCtrl.captureScreenshot(width = 560, height = 280)) {
                    "Expected non-null Win32 screenshot buffer"
                }
                expect(shot.width).toBe(560)
                expect(shot.height).toBe(280)
                expect(shot.bytes.isNotEmpty()).toBe(true)

                // Verify top padding band of screenshot stays dark background (no clipped bright ink pinned at y=0..2)
                var brightTopEdgePixels = 0
                for (y in 0..2) {
                    for (x in 0 until shot.width) {
                        val px = shot.getPixel(x, y)
                        if (px.r > 180 && px.g > 180 && px.b > 180) {
                            brightTopEdgePixels++
                        }
                    }
                }
                expect(brightTopEdgePixels).toBe(0)

                // Verify rendered text controls are present and retain expected text/values
                appCtrl.findById("status-label").assertTextEquals("Status")
                appCtrl.findById("padded-header").assertTextEquals("Padded Header")
                appCtrl.findById("path-field").assertTextEquals("C:\\ProgramData\\ffmpeg.exe")
                appCtrl.findById("number-field").assertTextEquals("42")
            }
        }

        expect(report.allPassed).toBe(true)
    }
}
