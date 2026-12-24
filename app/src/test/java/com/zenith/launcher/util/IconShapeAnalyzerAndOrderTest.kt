package com.zenith.launcher.util

import com.zenith.launcher.model.AppFolder
import com.zenith.launcher.model.AppInfo
import com.zenith.launcher.model.LauncherSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot

class IconShapeAnalyzerAndOrderTest {

    @Test
    fun detectsCircularIconWithTransparentPaddingAndTightCrops() {
        val size = 100
        val alphas = IntArray(size * size)
        val cx = 50f
        val cy = 50f
        val radius = 36f // leaves 14px transparent padding around circle
        for (y in 0 until size) {
            for (x in 0 until size) {
                if (hypot(x - cx, y - cy) <= radius) {
                    alphas[y * size + x] = 255
                }
            }
        }

        val analysis = IconShapeAnalyzer.analyze(alphas, size, size)
        assertEquals(IconContour.CIRCLE, analysis.contour)
        assertTrue("Expected tight crop smaller than original", (analysis.cropRight - analysis.cropLeft) <= 76)
    }

    @Test
    fun detectsRoundedSquareIconAndMeasuresCornerRadius() {
        val size = 100
        val alphas = IntArray(size * size)
        val pad = 10
        val side = 80
        val r = 18f // ~22.5% corner radius
        for (y in pad until pad + side) {
            for (x in pad until pad + side) {
                val lx = x - pad
                val ly = y - pad
                val inside = when {
                    lx < r && ly < r -> hypot(lx - r, ly - r) <= r
                    lx > side - 1 - r && ly < r -> hypot(lx - (side - 1 - r), ly - r) <= r
                    lx < r && ly > side - 1 - r -> hypot(lx - r, ly - (side - 1 - r)) <= r
                    lx > side - 1 - r && ly > side - 1 - r -> hypot(lx - (side - 1 - r), ly - (side - 1 - r)) <= r
                    else -> true
                }
                if (inside) alphas[y * size + x] = 255
            }
        }

        val analysis = IconShapeAnalyzer.analyze(alphas, size, size)
        assertEquals(IconContour.SQUIRCLE, analysis.contour)
        assertTrue(
            "Expected measured radius near 0.22, got ${analysis.cornerRadiusFraction}",
            analysis.cornerRadiusFraction in 0.16f..0.30f,
        )
    }

    @Test
    fun respectsPersistedHomeDragOrderAcrossAppsAndFolders() {
        val apps = listOf(
            AppInfo("com.a", "Main", "Alpha"),
            AppInfo("com.b", "Main", "Beta"),
            AppInfo("com.c", "Main", "Gamma"),
        )
        val settings = LauncherSettings(
            favoriteKeys = listOf("com.a/Main", "com.b/Main", "com.c/Main"),
            folders = listOf(AppFolder("bank", "Banking", listOf("com.a/Main"), onHomePage = true)),
            homeOrderKeys = listOf("app:com.c/Main", "folder:bank", "app:com.b/Main"),
        )

        val projected = LauncherStateProjector.project(apps, settings, searchQuery = "")
        assertEquals(
            listOf("app:com.c/Main", "folder:bank", "app:com.b/Main"),
            projected.homePageItems.map { it.stableKey },
        )
    }
}
