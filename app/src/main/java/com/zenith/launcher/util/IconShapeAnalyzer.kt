package com.zenith.launcher.util

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import kotlin.math.max
import kotlin.math.min

enum class IconContour {
    CIRCLE,
    SQUIRCLE,
    FREEFORM,
}

@Immutable
data class LoadedAppIcon(
    val bitmap: ImageBitmap,
    val contour: IconContour,
    val cornerRadiusFraction: Float,
)

/**
 * Pure-Kotlin alpha-mask geometry analyzer that finds an icon's tight visible bounds
 * and dynamically measures its true contour (circle, rounded square with exact corner
 * radius, or irregular freeform silhouette) so Liquid Glass hugs each icon without
 * stray corners or excess padding.
 */
object IconShapeAnalyzer {

    data class Analysis(
        val cropLeft: Int,
        val cropTop: Int,
        val cropRight: Int,
        val cropBottom: Int,
        val contour: IconContour,
        val cornerRadiusFraction: Float,
    )

    fun analyze(alphas: IntArray, width: Int, height: Int): Analysis {
        if (width <= 0 || height <= 0 || alphas.size < width * height) {
            return Analysis(0, 0, width, height, IconContour.CIRCLE, 0.5f)
        }

        var minX = width
        var minY = height
        var maxX = -1
        var maxY = -1

        for (y in 0 until height) {
            val rowOffset = y * width
            for (x in 0 until width) {
                if (alphas[rowOffset + x] >= 24) {
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                }
            }
        }

        if (maxX <= minX || maxY <= minY) {
            return Analysis(0, 0, width, height, IconContour.FREEFORM, 0f)
        }

        // Expand into a centered square crop tightly wrapping the visible icon
        val contentW = maxX - minX + 1
        val contentH = maxY - minY + 1
        val side = max(contentW, contentH)
        val cx = (minX + maxX) / 2
        val cy = (minY + maxY) / 2
        val cropLeft = (cx - side / 2).coerceIn(0, width - 1)
        val cropTop = (cy - side / 2).coerceIn(0, height - 1)
        val cropRight = min(width, cropLeft + side)
        val cropBottom = min(height, cropTop + side)
        val actualSide = min(cropRight - cropLeft, cropBottom - cropTop).coerceAtLeast(1)

        fun alphaAtFrac(fx: Float, fy: Float): Int {
            val px = (cropLeft + (fx * (actualSide - 1)).toInt()).coerceIn(0, width - 1)
            val py = (cropTop + (fy * (actualSide - 1)).toInt()).coerceIn(0, height - 1)
            return alphas[py * width + px]
        }

        // Check cardinal midpoints slightly inside the edge to see if icon has a solid plate
        val cardinalOpaqueCount = listOf(
            alphaAtFrac(0.5f, 0.07f),
            alphaAtFrac(0.5f, 0.93f),
            alphaAtFrac(0.07f, 0.5f),
            alphaAtFrac(0.93f, 0.5f),
        ).count { it >= 80 }

        if (cardinalOpaqueCount < 3) {
            return Analysis(
                cropLeft = cropLeft,
                cropTop = cropTop,
                cropRight = cropLeft + actualSide,
                cropBottom = cropTop + actualSide,
                contour = IconContour.FREEFORM,
                cornerRadiusFraction = 0f,
            )
        }

        // Walk inward along all 4 diagonals from the crop corners to measure true corner rounding.
        // For a rounded rect with corner radius r = f * side, diagonal inset = f * (1 - 1/sqrt(2)) ≈ 0.2929 * f * side.
        // For a perfect circle (f = 0.5), diagonal inset ≈ 0.1464 * side.
        val maxSteps = (actualSide / 2).coerceAtLeast(1)
        val cornerDirs = listOf(
            Pair(0 to 0, 1 to 1),
            Pair((actualSide - 1) to 0, -1 to 1),
            Pair(0 to (actualSide - 1), 1 to -1),
            Pair((actualSide - 1) to (actualSide - 1), -1 to -1),
        )

        var insetSum = 0f
        for ((start, dir) in cornerDirs) {
            var hitStep = maxSteps
            for (step in 0 until maxSteps) {
                val px = (cropLeft + start.first + dir.first * step).coerceIn(0, width - 1)
                val py = (cropTop + start.second + dir.second * step).coerceIn(0, height - 1)
                if (alphas[py * width + px] >= 64) {
                    hitStep = step
                    break
                }
            }
            insetSum += hitStep.toFloat() / actualSide.toFloat()
        }

        val avgInsetFrac = insetSum / 4f
        val estimatedRadiusFrac = (avgInsetFrac / 0.2929f).coerceIn(0.08f, 0.50f)

        return if (estimatedRadiusFrac >= 0.41f) {
            Analysis(
                cropLeft = cropLeft,
                cropTop = cropTop,
                cropRight = cropLeft + actualSide,
                cropBottom = cropTop + actualSide,
                contour = IconContour.CIRCLE,
                cornerRadiusFraction = 0.50f,
            )
        } else {
            Analysis(
                cropLeft = cropLeft,
                cropTop = cropTop,
                cropRight = cropLeft + actualSide,
                cropBottom = cropTop + actualSide,
                contour = IconContour.SQUIRCLE,
                cornerRadiusFraction = estimatedRadiusFrac.coerceIn(0.14f, 0.36f),
            )
        }
    }
}
