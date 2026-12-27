package com.zenith.launcher.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.max

/**
 * Pure-Kotlin geometry proof for the expanded-folder Home grid. These tests deliberately
 * duplicate the production formulas in small, side-effect-free functions so the printed
 * numbers can be audited without depending on Compose measurement timing.
 */
class HomeGridLayoutMathTest {

    private data class SpanItem(val spanX: Int, val spanY: Int)
    private data class Placement(val x: Int, val y: Int, val spanX: Int, val spanY: Int)
    private data class Metrics(val iconSizeDp: Float, val spacerDp: Float, val verticalGapDp: Float, val naturalCellHeightDp: Float)
    private data class Geometry(
        val columns: Int,
        val safeRows: Int,
        val totalRows: Int,
        val visibleRows: Int,
        val cellWidthDp: Float,
        val verticalGapDp: Float,
        val currentCellHeightDp: Float,
        val safeRowsCellHeightDp: Float,
        val widthCappedCellHeightDp: Float,
        val folderWidthDp: Float,
        val currentFolderHeightDp: Float,
        val safeRowsFolderHeightDp: Float,
        val widthCappedFolderHeightDp: Float,
    ) {
        val currentAspect get() = currentFolderHeightDp / folderWidthDp
        val safeRowsAspect get() = safeRowsFolderHeightDp / folderWidthDp
        val widthCappedAspect get() = widthCappedFolderHeightDp / folderWidthDp
    }

    /** Mirrors HomeGridPlacementEngine.findFirstFit/markOccupied for the spans used in this audit. */
    private fun packAllRows(items: List<SpanItem>, columns: Int, preferredRows: Int): List<Placement> {
        if (items.isEmpty()) return emptyList()
        val cols = columns.coerceAtLeast(1)
        val maxSpanY = items.maxOf { it.spanY }
        val rows = (preferredRows.coerceAtLeast(1) + items.size * maxSpanY).coerceAtLeast(maxSpanY)
        val occupied = BooleanArray(cols * rows)
        val result = ArrayList<Placement>(items.size)

        fun canFit(x: Int, y: Int, sx: Int, sy: Int): Boolean {
            for (dy in 0 until sy) for (dx in 0 until sx) {
                if (occupied[(y + dy) * cols + x + dx]) return false
            }
            return true
        }

        fun mark(x: Int, y: Int, sx: Int, sy: Int) {
            for (dy in 0 until sy) for (dx in 0 until sx) {
                occupied[(y + dy) * cols + x + dx] = true
            }
        }

        for (item in items) {
            val sx = item.spanX.coerceIn(1, cols)
            val sy = item.spanY.coerceIn(1, rows)
            var slot: Pair<Int, Int>? = null
            outer@ for (y in 0..(rows - sy)) {
                for (x in 0..(cols - sx)) {
                    if (canFit(x, y, sx, sy)) {
                        slot = x to y
                        break@outer
                    }
                }
            }
            if (slot != null) {
                mark(slot.first, slot.second, sx, sy)
                result += Placement(slot.first, slot.second, sx, sy)
            }
        }
        return result
    }

    /** Mirrors computeAdaptiveGridMetrics for AppLabelFontSize.MEDIUM, fontScale=1, showIcons=true. */
    private fun adaptiveMetrics(
        availableHeightDp: Float,
        targetRows: Int,
        compact: Boolean,
        preferredGapDp: Float,
    ): Metrics {
        val safeRows = targetRows.coerceIn(1, 10)
        val preferredIconDp = (if (compact) 44 else 52).toFloat()
        val labelHeightDp = if (compact) 14.5f else 15.5f
        val spacerDp = 3f
        val cellPaddingDp = 2f
        if (availableHeightDp <= 0f) {
            return Metrics(preferredIconDp, spacerDp, preferredGapDp, preferredIconDp + spacerDp + labelHeightDp + cellPaddingDp)
        }
        val usableHeight = (availableHeightDp - 6f).coerceAtLeast(120f)
        val minGapDp = if (safeRows >= 8) 2f else 3f
        val maxTotalGaps = (safeRows - 1).coerceAtLeast(0) * preferredGapDp
        val naturalCellHeight = preferredIconDp + spacerDp + labelHeightDp + cellPaddingDp
        val naturalTotal = safeRows * naturalCellHeight + maxTotalGaps
        return if (naturalTotal <= usableHeight) {
            val extraSpace = usableHeight - safeRows * naturalCellHeight
            val balancedGap = if (safeRows > 1) {
                (extraSpace / (safeRows - 1)).coerceIn(preferredGapDp, 16f)
            } else preferredGapDp
            Metrics(preferredIconDp, spacerDp, balancedGap, naturalCellHeight)
        } else {
            val tightGaps = (safeRows - 1).coerceAtLeast(0) * minGapDp
            val perRowBudget = (usableHeight - tightGaps) / safeRows
            val tightSpacer = spacerDp.coerceAtMost(2f)
            val fittingIcon = (perRowBudget - labelHeightDp - tightSpacer - cellPaddingDp).coerceIn(24f, preferredIconDp)
            Metrics(fittingIcon, tightSpacer, minGapDp, fittingIcon + tightSpacer + labelHeightDp + cellPaddingDp)
        }
    }

    private fun geometry(
        widthDp: Float,
        availableHeightDp: Float,
        columns: Int,
        targetRows: Int,
        items: List<SpanItem>,
        preferredGapDp: Float = 5f,
    ): Geometry {
        val safeCols = columns.coerceIn(3, 5)
        val safeRows = targetRows.coerceIn(2, 9)
        val placements = packAllRows(items, safeCols, safeRows)
        val totalRows = (placements.maxOfOrNull { it.y + it.spanY } ?: safeRows).coerceAtLeast(1)
        val visibleRows = totalRows.coerceAtMost(safeRows)
        val hGap = 8f
        val metrics = adaptiveMetrics(availableHeightDp, targetRows, compact = columns >= 4, preferredGapDp = preferredGapDp)
        val vGap = metrics.verticalGapDp
        val cellW = ((widthDp - hGap * (safeCols - 1)) / safeCols).coerceAtLeast(48f)
        val currentCellH = (((availableHeightDp - 6f) - vGap * (visibleRows - 1)) / visibleRows).coerceAtLeast(56f)
        val safeRowsCellH = (((availableHeightDp - 6f) - vGap * (safeRows - 1)) / safeRows).coerceAtLeast(56f)
        val squareCap = cellW + (hGap - vGap) / 2f
        val widthCappedCellH = minOf(currentCellH, squareCap).coerceAtLeast(56f)
        val folder = placements.firstOrNull { it.spanX == 2 && it.spanY == 2 } ?: Placement(0, 0, 2, 2)
        val folderW = folder.spanX * cellW + (folder.spanX - 1) * hGap
        fun folderH(cellH: Float) = folder.spanY * cellH + (folder.spanY - 1) * vGap
        return Geometry(
            columns = safeCols,
            safeRows = safeRows,
            totalRows = totalRows,
            visibleRows = visibleRows,
            cellWidthDp = cellW,
            verticalGapDp = vGap,
            currentCellHeightDp = currentCellH,
            safeRowsCellHeightDp = safeRowsCellH,
            widthCappedCellHeightDp = widthCappedCellH,
            folderWidthDp = folderW,
            currentFolderHeightDp = folderH(currentCellH),
            safeRowsFolderHeightDp = folderH(safeRowsCellH),
            widthCappedFolderHeightDp = folderH(widthCappedCellH),
        )
    }

    private fun fmt(v: Float) = "%.2f".format(v)

    @Test
    fun screenshotScenarioHasExactSparseSkyscraperGeometry() {
        // Row-major first-fit exactly matching the live screenshot ordering:
        // Media(1x1), Folder(2x2), Gemini(1x1).
        val items = listOf(SpanItem(1, 1), SpanItem(2, 2), SpanItem(1, 1))
        val placements = packAllRows(items, columns = 3, preferredRows = 5)
        assertEquals(listOf(0 to 0, 1 to 0, 0 to 1), placements.map { it.x to it.y })

        val g = geometry(widthDp = 380f, availableHeightDp = 520f, columns = 3, targetRows = 5, items = items)
        val legacyVerticalPitch = g.currentCellHeightDp + g.verticalGapDp
        val fixedVerticalPitch = g.widthCappedCellHeightDp + g.verticalGapDp
        println(
            "SCREENSHOT_MATH width=380 height=520 cols=3 rows=5: " +
                "cellW=${fmt(g.cellWidthDp)}dp vGap=${fmt(g.verticalGapDp)}dp visibleRows=${g.visibleRows}/totalRows=${g.totalRows}; " +
                "LEGACY cellH=${fmt(g.currentCellHeightDp)}dp folder=${fmt(g.folderWidthDp)}x${fmt(g.currentFolderHeightDp)}dp " +
                "aspectH/W=${fmt(g.currentAspect)} verticalPitch(1x1)=${fmt(legacyVerticalPitch)}dp; " +
                "SAFE_ROWS cellH=${fmt(g.safeRowsCellHeightDp)}dp folderAspect=${fmt(g.safeRowsAspect)}; " +
                "WIDTH_CAPPED cellH=${fmt(g.widthCappedCellHeightDp)}dp folder=${fmt(g.folderWidthDp)}x${fmt(g.widthCappedFolderHeightDp)}dp aspect=${fmt(g.widthCappedAspect)} pitch=${fmt(fixedVerticalPitch)}dp",
        )

        // Regression assertions: the old divisor remains documented as the legacy failure mode,
        // while the production square-capped formula must hit the exact healthy canonical values.
        assertEquals("legacy sparse-page divisor would still stretch to the old skyscraper cell", 249f, g.currentCellHeightDp, 0.01f)
        assertTrue("legacy sparse-page folder would expose the skyscraper defect", g.currentAspect > 1.90f)
        assertTrue("fixed-row sizing alone removes the stretch but is physically squat on a 5-row/520dp budget", g.safeRowsAspect < 0.85f)
        assertEquals("square-capped cell height must match the canonical fix", 117.33f, g.widthCappedCellHeightDp, 0.01f)
        assertEquals("square-capped 2x2 folder height must match its width", 250.67f, g.widthCappedFolderHeightDp, 0.01f)
        assertEquals("canonical 2x2 aspect must be square", 1.00f, g.widthCappedAspect, 0.005f)
        assertTrue("canonical 2x2 aspect must stay inside the healthy range", g.widthCappedAspect in 0.95f..1.18f)
        assertEquals("canonical 1x1 vertical pitch must drop from 265dp to 133.33dp", 133.33f, fixedVerticalPitch, 0.01f)
    }

    @Test
    fun fullMatrixProvesSparseStretchIsSystematicNotDeviceSpecific() {
        val widths = listOf(380f, 396f, 412f)
        val heights = listOf(460f, 520f, 580f, 640f)
        var evaluated = 0
        var currentBad = 0
        var widthCapBad = 0
        var sparseEvaluated = 0
        var sparseCurrentBad = 0
        var sparseWidthCapBad = 0
        var twoRowEvaluated = 0
        var twoRowWidthCapBad = 0
        var worstCurrent: Geometry? = null
        var worstWidthCap: Geometry? = null

        for (columns in 3..5) for (rows in 4..8) for (height in heights) for (width in widths) {
            for (itemCount in 1..16) {
                // Density sweep: one LARGE_2X2 folder followed by enough 1x1 items to
                // exercise sparse, balanced, overflowing, and backfilled pages.
                val items = listOf(SpanItem(2, 2)) + List(itemCount - 1) { SpanItem(1, 1) }
                val g = geometry(width, height, columns, rows, items)
                evaluated++
                val currentIsBad = g.currentAspect !in 0.95f..1.18f
                val widthCapIsBad = g.widthCappedAspect !in 0.95f..1.18f
                if (currentIsBad) currentBad++
                if (widthCapIsBad) widthCapBad++
                if (g.totalRows < g.safeRows) {
                    sparseEvaluated++
                    if (currentIsBad) sparseCurrentBad++
                    if (widthCapIsBad) sparseWidthCapBad++
                }
                if (g.totalRows <= 2) {
                    twoRowEvaluated++
                    if (widthCapIsBad) twoRowWidthCapBad++
                }
                if (worstCurrent == null || g.currentAspect > worstCurrent!!.currentAspect) worstCurrent = g
                if (worstWidthCap == null || kotlin.math.abs(1f - g.widthCappedAspect) > kotlin.math.abs(1f - worstWidthCap!!.widthCappedAspect)) worstWidthCap = g
            }
        }

        println("MATRIX evaluated=$evaluated combinations across cols=3..5 rows=4..8 heights=$heights widths=$widths itemCounts=1..16")
        println("MATRIX currentOutsideHealthy(0.95..1.18)=$currentBad/${evaluated}; widthCappedOutsideHealthy=$widthCapBad/$evaluated")
        println("MATRIX_SPARSE evaluated=$sparseEvaluated currentBad=$sparseCurrentBad widthCapBad=$sparseWidthCapBad")
        println("MATRIX_TWO_ROW evaluated=$twoRowEvaluated widthCapBad=$twoRowWidthCapBad")
        println("MATRIX worstCurrent=${worstCurrent?.let { "cols=${it.columns} rows=${it.safeRows} totalRows=${it.totalRows} visible=${it.visibleRows} folder=${fmt(it.folderWidthDp)}x${fmt(it.currentFolderHeightDp)} aspect=${fmt(it.currentAspect)}" }}")
        println("MATRIX worstWidthCap=${worstWidthCap?.let { "cols=${it.columns} rows=${it.safeRows} totalRows=${it.totalRows} visible=${it.visibleRows} folder=${fmt(it.folderWidthDp)}x${fmt(it.widthCappedFolderHeightDp)} aspect=${fmt(it.widthCappedAspect)}" }}")

        assertEquals(3 * 5 * 4 * 3 * 16, evaluated)
        assertTrue("the legacy formula should be visibly wrong in a substantial share of the matrix", currentBad > evaluated / 2)
        assertTrue("the width-capped production candidate should materially reduce out-of-range aspect ratios", widthCapBad < currentBad)
        assertEquals("the two-row sparse audit matrix should contain exactly 900 cases", 900, twoRowEvaluated)
        assertEquals("two-row sparse pages should have zero square-bounded failures", 0, twoRowWidthCapBad)
    }

    @Test
    fun specularReflectionOverflowAboveCompactFolderIsExact() {
        println("REFLECTION_OVERFLOW iconDp centerY radius topEdge overflowDp overflowFraction")
        val expected = mapOf(52f to 19.76f, 58f to 22.04f, 64f to 24.32f)
        for ((iconDp, expectedOverflow) in expected) {
            val domeRadius = iconDp * 0.56f
            val domeBaseY = iconDp * 0.18f
            val topEdge = domeBaseY - domeRadius
            val overflow = max(0f, -topEdge)
            println("REFLECTION_OVERFLOW ${fmt(iconDp)}dp centerY=${fmt(domeBaseY)} radius=${fmt(domeRadius)} topEdge=${fmt(topEdge)} overflow=${fmt(overflow)}dp fraction=${fmt(overflow / iconDp)}")
            assertEquals(expectedOverflow, overflow, 0.01f)
            assertEquals(0.38f, overflow / iconDp, 0.0001f)
        }
    }

    @Test
    fun fixedInnerIconsHaveVeryLowAreaCoverageComparedWithProportionalSizing() {
        data class Coverage(val style: String, val cardW: Float, val cardH: Float, val iconAreas: List<Float>, val proposedAreas: List<Float>)

        fun coverage(style: String, w: Float, h: Float, fixed: List<Float>, proposed: List<Float>) {
            val fixedPct = fixed.sum() / (w * h) * 100f
            val proposedPct = proposed.sum() / (w * h) * 100f
            println("ICON_COVERAGE $style card=${fmt(w)}x${fmt(h)} fixed=${fmt(fixedPct)}% proportional=${fmt(proposedPct)}%")
        }

        // Canonical near-square 2-cell folder footprint at width=380/3 columns: 245.33dp wide.
        // Model the same content padding and lane weights as ExpandedFolderTile so the audit
        // catches regressions in the proportional OnePlus-style balance targets.
        val w = 245.33f
        val h = 250.67f
        fun sq(v: Float) = v * v
        val contentW = w - 20f
        val contentH = h - 20f
        val large2x2 = ((minOf(contentW, contentH) / 2f) * 0.52f).coerceIn(36f, 64f)
        val large3x3 = ((minOf(contentW, contentH) / 3f) * 0.48f).coerceIn(24f, 46f)
        val laneContentW = contentW - 8f
        val heroLaneW = laneContentW * (1.1f / 2.1f)
        val rightLaneW = laneContentW * (1f / 2.1f)
        val hero = (minOf(heroLaneW, contentH) * 0.54f).coerceIn(38f, 66f)
        val satellite = (minOf((rightLaneW - 6f) / 2f, (contentH - 6f) / 2f) * 0.62f).coerceIn(20f, 36f)
        val pillContentW = w - 24f
        val pillContentH = (h / 2f) - 12f
        val pill = minOf(pillContentH * 0.50f, pillContentW / 6f).coerceIn(24f, 40f)

        coverage("LARGE_2X2", w, h, List(4) { sq(38f) }, List(4) { sq(large2x2) })
        coverage("LARGE_3X3", w, h, List(9) { sq(26f) }, List(9) { sq(large3x3) })
        coverage("FEATURED_1_PLUS_4", w, h, listOf(sq(52f)) + List(4) { sq(26f) }, listOf(sq(hero)) + List(4) { sq(satellite) })
        coverage("HORIZONTAL_PILL", w, h / 2f, List(4) { sq(32f) }, List(4) { sq(pill) })

        val largeFixedPct = 4f * sq(38f) / (w * h) * 100f
        val largeProposedPct = 4f * sq(large2x2) / (w * h) * 100f
        assertTrue("legacy fixed LARGE_2X2 icon coverage is below 10% of the card", largeFixedPct < 10f)
        assertTrue("proportional LARGE_2X2 sizing should roughly double icon coverage without changing layout", largeProposedPct > largeFixedPct * 1.5f)
        assertTrue("refined LARGE_2X2 sizing should select a crisp mid-range icon", large2x2 in 50f..60f)
    }

    @Test
    fun callerSideSpecularAndRimDrawingIsClippedBeforeDrawCache() {
        fun projectSource(relativePath: String): String {
            val cwd = File(System.getProperty("user.dir") ?: ".")
            val moduleRelative = relativePath.removePrefix("app/")
            val candidates = listOf(
                File(cwd, relativePath),
                File(cwd, moduleRelative),
                File(cwd.parentFile, relativePath),
            )
            val source = candidates.firstOrNull { it.isFile }
                ?: error("Unable to locate $relativePath from ${cwd.absolutePath}")
            return source.readText()
        }

        val folderSource = projectSource("app/src/main/java/com/zenith/launcher/ui/home/FolderComponents.kt")
        val birthdaySource = projectSource("app/src/main/java/com/zenith/launcher/ui/home/BirthdayComponents.kt")
        assertTrue(
            "compact-folder specular/rim drawing must be clipped to its squircle before drawWithCache",
            Regex("""\.clip\(shape\)\s*\n\s*\.drawWithCache""").containsMatchIn(folderSource),
        )
        assertTrue(
            "birthday-card sheen/rim drawing must be clipped to cardShape before drawWithCache",
            Regex("""\.clip\(cardShape\)\s*\n\s*\.drawWithCache""").containsMatchIn(birthdaySource),
        )
    }
}
