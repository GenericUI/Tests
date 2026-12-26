package com.nexustools.genericui.tests

import com.nexustools.genericui.geometry.Rect
import com.nexustools.genericui.image.ImageBuffer

/**
 * Deterministic comparison report produced by [ImageBufferVisualDiff].
 */
data class ImageBufferVisualDiffResult(
    val width: Int,
    val height: Int,
    val totalPixels: Int,
    val changedPixels: Int,
    val diffRatio: Double,
    val maxChannelDelta: Int,
    val meanAbsoluteError: Double,
    val boundingBox: Rect?,
    val diffBuffer: ImageBuffer?
) {
    /**
     * `true` when zero pixels exceeded the configured comparison threshold.
     */
    val isIdentical: Boolean
        get() = changedPixels == 0

    /**
     * Returns `true` when [diffRatio] is less than or equal to [maxDiffRatio].
     */
    fun isWithinThreshold(maxDiffRatio: Double): Boolean {
        require(maxDiffRatio in 0.0..1.0) {
            "maxDiffRatio must be in 0.0..1.0, got $maxDiffRatio"
        }
        return diffRatio <= maxDiffRatio
    }

    /**
     * Human-readable summary suitable for assertion failure diagnostics.
     */
    fun formatSummary(): String {
        val boxText = boundingBox?.let { "[${it.x},${it.y},${it.width}x${it.height}]" } ?: "none"
        return "dimensions=${width}x${height}, changed=$changedPixels/$totalPixels, " +
            "diffRatio=$diffRatio, maxChannelDelta=$maxChannelDelta, " +
            "meanAbsError=$meanAbsoluteError, boundingBox=$boxText"
    }
}
