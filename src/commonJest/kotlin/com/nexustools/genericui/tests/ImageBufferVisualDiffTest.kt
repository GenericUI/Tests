package com.nexustools.genericui.tests

import com.nexustools.genericui.geometry.Rect
import com.nexustools.genericui.image.ImageBuffer
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

@JestSuite
val imageBufferVisualDiffSuite: JestSuiteNode = jestSuite("ImageBufferVisualDiffTest") {

    it("reports identical result for matching buffers") {
        val a = ImageBuffer(16, 16).fill(RgbaColor(40, 80, 120, 255))
        val b = a.copy()

        val result = ImageBufferVisualDiff.compareExact(a, b, generateDiffBuffer = true)
        JestElectricRunner.expect(result.isIdentical).toBe(true)
        JestElectricRunner.expect(result.changedPixels).toBe(0)
        JestElectricRunner.expect(result.diffRatio).toBe(0.0)
        JestElectricRunner.expect(result.maxChannelDelta).toBe(0)
        JestElectricRunner.expect(result.meanAbsoluteError).toBe(0.0)
        JestElectricRunner.expect(result.boundingBox).toBeNull()
        JestElectricRunner.expect(result.diffBuffer != null).toBe(true)
        JestElectricRunner.expect(result.isWithinThreshold(0.0)).toBe(true)
    }

    it("computes exact changed pixel count, diffRatio, boundingBox, and diff heatmap") {
        val expected = ImageBuffer(10, 10).fill(RgbaColor(20, 20, 20, 255))
        val actual = expected.copy()
        actual.setPixel(2, 3, RgbaColor(220, 20, 20, 255))
        actual.setPixel(5, 6, RgbaColor(20, 220, 20, 255))

        val result = ImageBufferVisualDiff.compareExact(expected, actual, generateDiffBuffer = true)
        JestElectricRunner.expect(result.isIdentical).toBe(false)
        JestElectricRunner.expect(result.width).toBe(10)
        JestElectricRunner.expect(result.height).toBe(10)
        JestElectricRunner.expect(result.totalPixels).toBe(100)
        JestElectricRunner.expect(result.changedPixels).toBe(2)
        JestElectricRunner.expect(result.diffRatio).toBe(0.02)
        JestElectricRunner.expect(result.maxChannelDelta).toBe(200)
        JestElectricRunner.expect(result.boundingBox).toEqual(Rect(2, 3, 4, 4))
        JestElectricRunner.expect(result.isWithinThreshold(0.02)).toBe(true)
        JestElectricRunner.expect(result.isWithinThreshold(0.01)).toBe(false)

        val diffBuf = result.diffBuffer
            ?: throw AssertionError("Expected non-null diffBuffer when generateDiffBuffer=true")
        // Changed pixel is highlighted bright red
        JestElectricRunner.expect(diffBuf.getPixel(2, 3).r).toBe(255)
        // Unchanged pixel is dimmed grayscale
        val unchanged = diffBuf.getPixel(0, 0)
        JestElectricRunner.expect(unchanged.r < 30 && unchanged.g < 30 && unchanged.b < 30).toBe(true)
    }

    it("respects channelTolerance and perceptualDeltaThreshold") {
        val expected = ImageBuffer(8, 8).fill(RgbaColor(100, 100, 100, 255))
        val slightlyDifferent = expected.copy()
        slightlyDifferent.setPixel(4, 4, RgbaColor(102, 101, 100, 255))

        // Fails exact comparison
        val exact = ImageBufferVisualDiff.compareExact(expected, slightlyDifferent)
        JestElectricRunner.expect(exact.changedPixels).toBe(1)

        // Passes channel tolerance of 2
        val tolerant = ImageBufferVisualDiff.compare(expected, slightlyDifferent, channelTolerance = 2)
        JestElectricRunner.expect(tolerant.isIdentical).toBe(true)

        // Passes perceptual threshold
        val perceptual = ImageBufferVisualDiff.comparePerceptual(
            expected = expected,
            actual = slightlyDifferent,
            threshold = 0.02,
            channelTolerance = 0
        )
        JestElectricRunner.expect(perceptual.isIdentical).toBe(true)
    }

    it("supports ignoring alpha differences when includeAlpha is false") {
        val expected = ImageBuffer(4, 4).fill(RgbaColor(90, 90, 90, 255))
        val actual = ImageBuffer(4, 4).fill(RgbaColor(90, 90, 90, 128))

        val withAlpha = ImageBufferVisualDiff.compare(expected, actual, includeAlpha = true)
        JestElectricRunner.expect(withAlpha.changedPixels).toBe(16)

        val rgbOnly = ImageBufferVisualDiff.compare(expected, actual, includeAlpha = false)
        JestElectricRunner.expect(rgbOnly.isIdentical).toBe(true)
    }

    it("throws on dimension mismatch, negative tolerances, and failed assertMatches") {
        val small = ImageBuffer(4, 4).fill(RgbaColor.BLACK)
        val large = ImageBuffer(8, 4).fill(RgbaColor.BLACK)
        val white = ImageBuffer(4, 4).fill(RgbaColor.WHITE)

        expect { ImageBufferVisualDiff.compare(small, large) }.toThrow()
        expect { ImageBufferVisualDiff.compare(small, small, channelTolerance = -1) }.toThrow()
        expect { ImageBufferVisualDiff.compare(small, small, perceptualDeltaThreshold = -0.1) }.toThrow()
        expect {
            ImageBufferVisualDiff.assertMatches(
                expected = small,
                actual = white,
                maxDiffRatio = 0.05,
                contextLabel = "ContrastMismatchTest"
            )
        }.toThrow()

        val summary = ImageBufferVisualDiff.compareExact(small, white).formatSummary()
        JestElectricRunner.expect(summary.contains("changed=16/16")).toBe(true)
        JestElectricRunner.expect(summary.contains("boundingBox=[0,0,4x4]")).toBe(true)
    }
}
