package com.nexustools.genericui.tests.android

import com.nexustools.genericui.android.AndroidBitmapImageCodecImpl
import com.nexustools.genericui.android.AndroidImageImpl
import com.nexustools.genericui.android.AndroidNativeFactory
import com.nexustools.genericui.android.AndroidStyledButtonImpl
import com.nexustools.genericui.component.action.Button
import com.nexustools.genericui.component.action.styled.StyledButton
import com.nexustools.genericui.component.form.TextField
import com.nexustools.genericui.component.fragment.Fragment
import com.nexustools.genericui.component.fragment.FragmentBundle
import com.nexustools.genericui.component.layout.styled.StyledContainer
import com.nexustools.genericui.component.media.Image
import com.nexustools.genericui.component.shell.FragmentApplication
import com.nexustools.genericui.component.typography.Text
import com.nexustools.genericui.core.GenericUI
import com.nexustools.genericui.enums.system.BackendTarget
import com.nexustools.genericui.image.ImageBuffer
import com.nexustools.genericui.image.ImageColorSpace
import com.nexustools.genericui.image.ImageDecodeOptions
import com.nexustools.genericui.image.ImageEncodeOptions
import com.nexustools.genericui.image.ImageFormat
import com.nexustools.genericui.image.ImageSource
import com.nexustools.genericui.image.PixelFormat
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.genericui.style.css.CssFilter
import com.nexustools.genericui.style.css.CssLength
import com.nexustools.genericui.tests.DefaultJestElectricRunnerNativeImpl
import com.nexustools.genericui.tests.JestElectricNativeRegistry
import com.nexustools.genericui.tests.JestElectricRunner
import com.nexustools.genericui.tests.ScreenshotVerificationHelper
import com.nexustools.genericui.tests.createPlatformDefaultJestElectricRunner
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import org.robolectric.RuntimeEnvironment

/**
 * Host `knode:jest` self-test for the Android Robolectric sandbox
 * (`RobolectricJestSandbox` + `AndroidRobolectricRunnerNativeImpl` + `JestElectricRobolectricTestBase`).
 */
@JestSuite
val androidRunnerSuite: JestSuiteNode = RobolectricJestSandbox.suite(
    name = "AndroidRunnerTest",
    body = object : JestElectricRobolectricTestBase() {
        override fun defineRobolectricSuite() {
            it("mounts FragmentApplication with AndroidNativeFactory, real Android Views, Database, Bitmap codec, and PNG screenshots") {
                expect(androidRunnerImpl.usesRobolectricSandbox).toBe(true)
                expect(androidRunnerImpl.backendTarget).toBe(BackendTarget.Android)
                expect(androidRunnerImpl.backendName).toBe("android-robolectric")
                expect(GenericUI.activeFactory is AndroidNativeFactory).toBe(true)
                expect(RuntimeEnvironment.getApplication()).toBeNotNull()
                expect(JestElectricNativeRegistry.current() is AndroidRobolectricRunnerNativeImpl).toBe(true)

                val report = describeRobolectricSuite("Android Host JestElectricRunner Suite") {
                    it("mounts FragmentApplication with AndroidNativeFactory, real Android Views, and drives interactions") {
                        var overlayRef: StyledContainer? = null
                        var buttonRef: StyledButton? = null
                        var fragRef: Fragment? = null
                        val appCtrl = launchApp(visualOnWindows = false) {
                            val frag = object : Fragment() {
                                override fun onCreate(savedState: FragmentBundle?) {
                                    fragRef = this
                                    val label = Text("Android Idle").apply { id = "android-status" }
                                    val input = TextField(value = "").apply { id = "android-input" }
                                    val btn = Button("Submit").apply {
                                        id = "android-submit-btn"
                                        onClick = { label.text = "Android:${input.value}" }
                                    }
                                    val glassOverlay = StyledContainer().apply {
                                        id = "android-glass-overlay"
                                        style.backgroundColor = RgbaColor(18, 18, 22, 160)
                                        style.backdropFilter = CssFilter.blur(CssLength.px(6))
                                    }
                                    val styledBtn = StyledButton("No Blur").apply {
                                        id = "android-styled-btn"
                                        style.backdropFilter = CssFilter.blur(CssLength.px(6))
                                    }
                                    overlayRef = glassOverlay
                                    buttonRef = styledBtn
                                    addChild(label)
                                    addChild(input)
                                    addChild(btn)
                                    addChild(glassOverlay)
                                    addChild(styledBtn)
                                }
                            }
                            FragmentApplication(initialFragment = frag, title = "Android Host Test")
                        }

                        val rootView = androidRunnerImpl.materializeAndroidViewHierarchy(appCtrl.app)
                        expect(rootView).toBeNotNull(); if (rootView == null) throw AssertionError("Expected rootView to be non-null")
                        expect(rootView!!.isAttachedToWindow).toBe(true)
                        expect(androidRunnerImpl.renderHostedAndroidBitmap()?.width ?: 0).toBeGreaterThan(0)

                        val overlaySpec = overlayRef!!.resolveVisualSpec()
                        expect(overlaySpec.backdropBlurPx).toBe(6f)
                        val styledBtnImpl = buttonRef!!.ensureNativeImpl() as? AndroidStyledButtonImpl
                        expect(styledBtnImpl).toBeNotNull(); if (styledBtnImpl == null) throw AssertionError("Expected styledBtnImpl to be non-null")
                        expect(styledBtnImpl!!.resolveCurrentVisuals().backdropBlurPx).toBe(6f)

                        appCtrl.findById("android-input").performTypeText("Material")
                        appCtrl.findById("android-submit-btn").performClick()
                        appCtrl.findById("android-status").assertTextEquals("Android:Material")

                        val thumbImg = Image(
                            src = "http://127.0.0.1:1/nonexistent.png"
                        ).apply {
                            style.width = CssLength.px(36)
                            style.height = CssLength.px(36)
                        }
                        fragRef!!.addChild(thumbImg)
                        val thumbImpl = thumbImg.ensureNativeImpl() as AndroidImageImpl
                        val (decodeW, decodeH) = thumbImpl.getResolvedDecodeTargetDimensions()
                        expect(decodeW in 64..256 && decodeH in 64..256).toBe(true)
                        fragRef!!.removeChild(thumbImg)
                        thumbImg.dispose()

                        val dbImpl = com.nexustools.genericui.android.AndroidDatabaseNativeImpl(
                            databaseName = "runner_test_db",
                            filePath = ":memory:",
                            context = RuntimeEnvironment.getApplication()
                        )
                        try {
                            val schema = com.nexustools.genericui.util.db.DatabaseTableSchema(
                                tableName = "test_items",
                                columns = listOf(
                                    com.nexustools.genericui.util.db.DatabaseColumnSpec(
                                        "itemType",
                                        com.nexustools.genericui.util.db.DatabaseColumnType.STRING
                                    ),
                                    com.nexustools.genericui.util.db.DatabaseColumnSpec(
                                        "count",
                                        com.nexustools.genericui.util.db.DatabaseColumnType.INT64
                                    )
                                )
                            )
                            expect(dbImpl.defineTable(schema)).toBe(true)
                            expect(dbImpl.defineTable(schema)).toBe(true)
                            val inserted = dbImpl.putRecord(
                                "test_items",
                                com.nexustools.genericui.util.db.DatabaseRecord(key = "k1")
                                    .withString("itemType", "show")
                                    .withLong("count", 42L)
                            )
                            expect(inserted).toBe(true)
                            val rows = dbImpl.query(
                                com.nexustools.genericui.util.db.DatabaseQuery.from("test_items")
                            )
                            expect(rows.size).toBe(1)
                            expect(rows.first().getString("itemType")).toBe("show")
                            expect(rows.first().getLong("count")).toBe(42L)
                        } finally {
                            dbImpl.dispose()
                        }
                    }

                    it("scales unpremultiplied translucent PNGs in AndroidBitmapImageCodecImpl without falling back to full resolution") {
                        val codec = AndroidBitmapImageCodecImpl(RuntimeEnvironment.getApplication())
                        val srcW = 256
                        val srcH = 256
                        val srcBytes = ByteArray(srcW * srcH * 4)
                        var i = 0
                        while (i < srcBytes.size) {
                            srcBytes[i] = 200.toByte()
                            srcBytes[i + 1] = 100.toByte()
                            srcBytes[i + 2] = 50.toByte()
                            srcBytes[i + 3] = 128.toByte()
                            i += 4
                        }
                        val srcBuf = ImageBuffer(
                            width = srcW,
                            height = srcH,
                            pixelFormat = PixelFormat.RGBA_8888,
                            colorSpace = ImageColorSpace.SRGB,
                            bytes = srcBytes
                        )
                        val pngBytes = codec.encode(
                            srcBuf,
                            ImageEncodeOptions(format = ImageFormat.PNG)
                        )
                        expect(pngBytes).toBeNotNull(); if (pngBytes == null) throw AssertionError("Expected pngBytes to be non-null")
                        val decoded = codec.decode(
                            ImageSource.fromBytes(pngBytes!!),
                            ImageDecodeOptions(
                                targetWidth = 32,
                                targetHeight = 32,
                                premultiplyAlpha = false
                            )
                        )
                        expect(decoded).toBeNotNull(); if (decoded == null) throw AssertionError("Expected decoded to be non-null")
                        expect(decoded!!.width).toBe(32)
                        expect(decoded.height).toBe(32)
                    }

                    it("captures genuine Android View Bitmap and PNG via captureScreenshot and captureScreenshotPng") {
                        val appCtrl = launchApp(visualOnWindows = false) {
                            ScreenshotVerificationHelper.buildStyledSampleFragmentApp("Android View PNG")
                        }
                        val buffer = appCtrl.captureScreenshot(width = 360, height = 640)
                        val pngBytes = appCtrl.captureScreenshotPng(width = 360, height = 640)
                        ScreenshotVerificationHelper.assertValidNativePngScreenshot(
                            buffer = buffer,
                            pngBytes = pngBytes,
                            expectedW = 360,
                            expectedH = 640,
                            contextLabel = "Android"
                        )
                    }
                }

                expect(report.allPassed).toBe(true)

                JestElectricNativeRegistry.resetToDefault()
                val autoRunner = JestElectricNativeRegistry.current()
                expect(autoRunner::class).not.toBe(DefaultJestElectricRunnerNativeImpl::class)
                expect(autoRunner is AndroidRobolectricRunnerNativeImpl).toBe(true)
                expect(createPlatformDefaultJestElectricRunner() is AndroidRobolectricRunnerNativeImpl).toBe(true)
                val autoReport = JestElectricRunner.runSuite("Auto Robolectric Sandbox Dispatch") {
                    it("automatically uses Robolectric sandbox backend on Android") {
                        expect(JestElectricNativeRegistry.current().backendTarget).toBe(BackendTarget.Android)
                    }
                }
                expect(autoReport.allPassed).toBe(true)
            }
        }
    }
)
