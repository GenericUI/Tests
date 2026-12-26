package com.nexustools.genericui.tests

import com.nexustools.genericui.geometry.Rect
import com.nexustools.genericui.image.ImageBuffer
import com.nexustools.genericui.image.PixelFormat
import com.nexustools.genericui.style.color.RgbaColor
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Deterministic pixel-by-pixel and perceptual image buffer comparison helper
 * for visual regression testing across all GenericUI targets.
 */
object ImageBufferVisualDiff {

    private const val MAX_REDMEAN_DISTANCE = 764.8333151739666

    /**
     * Compares [expected] and [actual] pixel-by-pixel (or perceptually using redmean color distance
     * when [perceptualDeltaThreshold] is greater than `0.0`).
     *
     * Throws [IllegalArgumentException] when image dimensions differ or tolerances are negative.
     */
    fun compare(
        expected: ImageBuffer,
        actual: ImageBuffer,
        channelTolerance: Int = 0,
        perceptualDeltaThreshold: Double = 0.0,
        includeAlpha: Boolean = true,
        generateDiffBuffer: Boolean = false
    ): ImageBufferVisualDiffResult {
        require(expected.width == actual.width && expected.height == actual.height) {
            "ImageBuffer dimension mismatch: expected ${expected.width}x${expected.height}, " +
                "actual ${actual.width}x${actual.height}"
        }
        require(channelTolerance >= 0) {
            "channelTolerance must be >= 0, got $channelTolerance"
        }
        require(perceptualDeltaThreshold >= 0.0) {
            "perceptualDeltaThreshold must be >= 0.0, got $perceptualDeltaThreshold"
        }

        val width = expected.width
        val height = expected.height
        val totalPixels = width * height
        val diffBuffer = if (generateDiffBuffer) {
            ImageBuffer(width, height, PixelFormat.RGBA_8888)
        } else {
            null
        }

        var changedPixels = 0
        var maxChannelDelta = 0
        var totalAbsError = 0L
        var minX = width
        var minY = height
        var maxX = -1
        var maxY = -1
        val channelCount = if (includeAlpha) 4 else 3
        val usePerceptual = perceptualDeltaThreshold > 0.0

        for (y in 0 until height) {
            for (x in 0 until width) {
                val e = expected.getPixel(x, y)
                val a = actual.getPixel(x, y)
                val dr = abs(e.r - a.r)
                val dg = abs(e.g - a.g)
                val db = abs(e.b - a.b)
                val da = if (includeAlpha) abs(e.a - a.a) else 0

                val pixelMaxDelta = max(max(dr, dg), max(db, da))
                if (pixelMaxDelta > maxChannelDelta) {
                    maxChannelDelta = pixelMaxDelta
                }
                totalAbsError += dr + dg + db + da

                val differs = if (pixelMaxDelta <= channelTolerance) {
                    false
                } else if (usePerceptual) {
                    computeNormalizedPerceptualDelta(e, a, includeAlpha) > perceptualDeltaThreshold
                } else {
                    true
                }

                if (differs) {
                    changedPixels++
                    if (x < minX) minX = x
                    if (y < minY) minY = y
                    if (x > maxX) maxX = x
                    if (y > maxY) maxY = y

                    if (diffBuffer != null) {
                        val intensity = (pixelMaxDelta / 255f).coerceIn(0.25f, 1f)
                        diffBuffer.setPixel(
                            x,
                            y,
                            RgbaColor(
                                r = 255,
                                g = ((1f - intensity) * 60f).toInt().coerceIn(0, 255),
                                b = (intensity * 180f).toInt().coerceIn(0, 255),
                                a = 255
                            )
                        )
                    }
                } else if (diffBuffer != null) {
                    val lum = ((e.r * 77 + e.g * 150 + e.b * 29) shr 8)
                    val dimmed = (lum * 0.25f).toInt().coerceIn(0, 255)
                    diffBuffer.setPixel(x, y, RgbaColor(dimmed, dimmed, dimmed, 255))
                }
            }
        }

        val boundingBox = if (changedPixels > 0) {
            Rect(minX, minY, (maxX - minX) + 1, (maxY - minY) + 1)
        } else {
            null
        }
        val diffRatio = if (totalPixels > 0) changedPixels.toDouble() / totalPixels.toDouble() else 0.0
        val totalChannels = totalPixels.toDouble() * channelCount.toDouble()
        val meanAbsoluteError = if (totalChannels > 0.0) totalAbsError.toDouble() / totalChannels else 0.0

        return ImageBufferVisualDiffResult(
            width = width,
            height = height,
            totalPixels = totalPixels,
            changedPixels = changedPixels,
            diffRatio = diffRatio,
            maxChannelDelta = maxChannelDelta,
            meanAbsoluteError = meanAbsoluteError,
            boundingBox = boundingBox,
            diffBuffer = diffBuffer
        )
    }

    /**
     * Strict zero-tolerance pixel-by-pixel comparison.
     */
    fun compareExact(
        expected: ImageBuffer,
        actual: ImageBuffer,
        generateDiffBuffer: Boolean = false
    ): ImageBufferVisualDiffResult = compare(
        expected = expected,
        actual = actual,
        channelTolerance = 0,
        perceptualDeltaThreshold = 0.0,
        includeAlpha = true,
        generateDiffBuffer = generateDiffBuffer
    )

    /**
     * Perceptual comparison using normalized redmean color distance.
     */
    fun comparePerceptual(
        expected: ImageBuffer,
        actual: ImageBuffer,
        threshold: Double = 0.02,
        channelTolerance: Int = 2,
        generateDiffBuffer: Boolean = false
    ): ImageBufferVisualDiffResult = compare(
        expected = expected,
        actual = actual,
        channelTolerance = channelTolerance,
        perceptualDeltaThreshold = threshold,
        includeAlpha = true,
        generateDiffBuffer = generateDiffBuffer
    )

    /**
     * Compares [expected] and [actual] and throws [AssertionError] with a diagnostic summary
     * if [ImageBufferVisualDiffResult.diffRatio] exceeds [maxDiffRatio].
     */
    fun assertMatches(
        expected: ImageBuffer,
        actual: ImageBuffer,
        maxDiffRatio: Double = 0.0,
        channelTolerance: Int = 0,
        perceptualDeltaThreshold: Double = 0.0,
        contextLabel: String = "ImageBufferVisualDiff"
    ): ImageBufferVisualDiffResult {
        val result = compare(
            expected = expected,
            actual = actual,
            channelTolerance = channelTolerance,
            perceptualDeltaThreshold = perceptualDeltaThreshold,
            includeAlpha = true,
            generateDiffBuffer = false
        )
        if (!result.isWithinThreshold(maxDiffRatio)) {
            throw AssertionError(
                "$contextLabel failed (maxDiffRatio=$maxDiffRatio): ${result.formatSummary()}"
            )
        }
        return result
    }

    private fun computeNormalizedPerceptualDelta(
        expected: RgbaColor,
        actual: RgbaColor,
        includeAlpha: Boolean
    ): Double {
        val rMean = (expected.r + actual.r) * 0.5
        val dr = (expected.r - actual.r).toDouble()
        val dg = (expected.g - actual.g).toDouble()
        val db = (expected.b - actual.b).toDouble()
        val rWeight = 2.0 + rMean / 256.0
        val gWeight = 4.0
        val bWeight = 2.0 + (255.0 - rMean) / 256.0
        val rgbDist = sqrt(rWeight * dr * dr + gWeight * dg * dg + bWeight * db * db) / MAX_REDMEAN_DISTANCE
        if (!includeAlpha) {
            return rgbDist.coerceIn(0.0, 1.0)
        }
        val alphaDist = abs(expected.a - actual.a) / 255.0
        return max(min(rgbDist, 1.0), alphaDist)
    }
}
