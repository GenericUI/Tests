package com.nexustools.genericui.tests

import com.nexustools.genericui.component.action.Button
import com.nexustools.genericui.component.fragment.Fragment
import com.nexustools.genericui.component.fragment.FragmentBundle
import com.nexustools.genericui.component.layout.VStack
import com.nexustools.genericui.component.layout.styled.StyledContainer
import com.nexustools.genericui.component.shell.FragmentApplication
import com.nexustools.genericui.component.typography.Heading
import com.nexustools.genericui.component.typography.Text
import com.nexustools.genericui.enums.bootstrap.BootstrapType
import com.nexustools.genericui.image.ImageBuffer
import com.nexustools.genericui.image.ImageFormat
import com.nexustools.genericui.image.codec.LibPngCodec
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.genericui.style.css.CssCornerRadii
import com.nexustools.genericui.style.css.CssEdgeLengths
import com.nexustools.genericui.style.css.CssLength

/**
 * Shared test utilities for verifying native screenshot buffers and encoded PNG outputs
 * across `commonTest` and platform test suites using `knode:jest` assertions.
 */
internal object ScreenshotVerificationHelper {

    fun buildStyledSampleFragmentApp(
        title: String,
        statusId: String = "screenshot-status",
        buttonId: String = "screenshot-btn"
    ): FragmentApplication {
        val frag = object : Fragment() {
            override fun onCreate(savedState: FragmentBundle?) {
                val card = StyledContainer().apply {
                    style.backgroundColor = RgbaColor(30, 41, 59)
                    style.borderColor = RgbaColor(96, 165, 250)
                    style.borderWidth = CssEdgeLengths.px(2f)
                    style.borderRadius = CssCornerRadii.px(12f)
                    style.paddingLeft = CssLength.px(16)
                    style.paddingRight = CssLength.px(16)
                    style.paddingTop = CssLength.px(14)
                    style.paddingBottom = CssLength.px(14)

                    addChild(
                        VStack(gapPx = 8).apply {
                            addChild(Heading(title, level = 2))
                            addChild(
                                Text("Native Backend Render Verification").apply {
                                    id = statusId
                                }
                            )
                            addChild(
                                Button("Primary Action", type = BootstrapType.PRIMARY).apply {
                                    id = buttonId
                                }
                            )
                        }
                    )
                }
                addChild(card)
            }
        }
        return FragmentApplication(initialFragment = frag, title = title)
    }

    fun hasPngMagicHeader(bytes: ByteArray): Boolean {
        if (bytes.size < 24) return false
        return (bytes[0].toInt() and 0xFF) == 0x89 &&
            bytes[1] == 'P'.code.toByte() &&
            bytes[2] == 'N'.code.toByte() &&
            bytes[3] == 'G'.code.toByte() &&
            (bytes[4].toInt() and 0xFF) == 0x0D &&
            (bytes[5].toInt() and 0xFF) == 0x0A &&
            (bytes[6].toInt() and 0xFF) == 0x1A &&
            (bytes[7].toInt() and 0xFF) == 0x0A
    }

    fun assertHasNonUniformPixels(buffer: ImageBuffer, contextLabel: String) {
        val bytes = buffer.bytes
        if (bytes.size < buffer.width * buffer.height * 4) {
            throw AssertionError("$contextLabel: pixel buffer too small")
        }
        val r0 = bytes[0]
        val g0 = bytes[1]
        val b0 = bytes[2]
        var hasVariation = false
        var i = 4
        while (i + 2 < bytes.size) {
            if (bytes[i] != r0 || bytes[i + 1] != g0 || bytes[i + 2] != b0) {
                hasVariation = true
                break
            }
            i += 4
        }
        if (!hasVariation) {
            throw AssertionError("$contextLabel: expected rendered screenshot to contain non-uniform pixels")
        }
    }

    fun assertValidNativePngScreenshot(
        buffer: ImageBuffer?,
        pngBytes: ByteArray?,
        expectedW: Int,
        expectedH: Int,
        contextLabel: String
    ) {
        val nonNullBuffer = buffer
            ?: throw AssertionError("$contextLabel: captureScreenshot returned null")
        JestElectricRunner.expect(nonNullBuffer.width).toBe(expectedW)
        JestElectricRunner.expect(nonNullBuffer.height).toBe(expectedH)
        assertHasNonUniformPixels(nonNullBuffer, contextLabel)

        val nonNullPng = pngBytes
            ?: throw AssertionError("$contextLabel: captureScreenshotPng returned null")
        if (nonNullPng.size <= 64) {
            throw AssertionError("$contextLabel: PNG byte payload too small (${nonNullPng.size})")
        }
        if (!hasPngMagicHeader(nonNullPng)) {
            throw AssertionError("$contextLabel: invalid PNG magic header")
        }

        val metadata = LibPngCodec.probePngMetadata(nonNullPng)
        JestElectricRunner.expect(metadata.format).toBe(ImageFormat.PNG)
        JestElectricRunner.expect(metadata.width).toBe(expectedW)
        JestElectricRunner.expect(metadata.height).toBe(expectedH)
    }
}
