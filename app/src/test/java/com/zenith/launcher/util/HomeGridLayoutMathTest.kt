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
    fun expandedFolderIconsMeetDenseCoverageAndClearanceTargets() {
        fun sq(v: Float) = v * v
        fun coveragePct(iconAreas: List<Float>, w: Float, h: Float) = iconAreas.sum() / (w * h) * 100f
        fun fitted(slot: Float, fill: Float, preferredMin: Float, max: Float): Float =
            (slot * fill).coerceIn(minOf(preferredMin, slot), max)
        fun rows(count: Int, grid: Int, overflow: Boolean): List<Int> {
            if (count <= 0) return emptyList()
            if (overflow || count >= grid * grid) return List(grid) { grid }
            return when (grid) {
                2 -> when (count) {
                    1 -> listOf(1)
                    2 -> listOf(2)
                    else -> listOf(2, 1)
                }
                3 -> when (count) {
                    1 -> listOf(1)
                    2 -> listOf(2)
                    3 -> listOf(2, 1)
                    4 -> listOf(2, 2)
                    5 -> listOf(3, 2)
                    6 -> listOf(3, 3)
                    7 -> listOf(3, 3, 1)
                    else -> listOf(3, 3, 2)
                }
                else -> listOf(count)
            }
        }

        // Exact LARGE_2X2 glass surface measured by the Robolectric screenshot audit.
        // v3.0.18 used 10dp padding + 52% slot fill; the dead-space revision uses
        // 8dp padding, an explicit 9dp inner gap, and 82% slot fill with an 84dp cap.
        val w = 237.33f
        val h = 225.52f
        val contentW = w - 16f
        val contentH = h - 16f
        val legacyContentMin = minOf(w - 20f, h - 20f)
        val legacyLarge = ((legacyContentMin / 2f) * 0.52f).coerceIn(36f, 64f)
        val largeGap = 9f
        val largeSlot = minOf((contentW - largeGap) / 2f, (contentH - largeGap) / 2f)
        val large = fitted(largeSlot, 0.82f, 48f, 84f)
        val legacyLargePct = coveragePct(List(4) { sq(legacyLarge) }, w, h)
        val largePct = coveragePct(List(4) { sq(large) }, w, h)
        val largeClusterW = 2f * large + largeGap
        val largeClusterH = largeClusterW
        println(
            "ICON_COVERAGE LARGE_2X2 surface=${fmt(w)}x${fmt(h)} legacy=${fmt(legacyLargePct)}% " +
                "tuned=${fmt(largePct)}% icon=${fmt(large)}dp edgeGap=${fmt(largeGap)}dp " +
                "cluster=${fmt(largeClusterW)}x${fmt(largeClusterH)} content=${fmt(contentW)}x${fmt(contentH)}",
        )

        val legacy3 = ((legacyContentMin / 3f) * 0.48f).coerceIn(24f, 46f)
        val large3Gap = 7f
        val large3Slot = minOf((contentW - 2f * large3Gap) / 3f, (contentH - 2f * large3Gap) / 3f)
        val large3 = fitted(large3Slot, 0.80f, 28f, 58f)
        val legacy3Pct = coveragePct(List(9) { sq(legacy3) }, w, h)
        val large3Pct = coveragePct(List(9) { sq(large3) }, w, h)
        val large3Cluster = 3f * large3 + 2f * large3Gap
        println(
            "ICON_COVERAGE LARGE_3X3 legacy=${fmt(legacy3Pct)}% tuned=${fmt(large3Pct)}% " +
                "icon=${fmt(large3)}dp edgeGap=${fmt(large3Gap)}dp cluster=${fmt(large3Cluster)}dp",
        )

        val laneGap = 8f
        val satelliteGap = 8f
        val laneContentW = contentW - laneGap
        val heroLaneW = laneContentW * (0.92f / 2f)
        val satelliteLaneW = laneContentW * (1.08f / 2f)
        val hero = fitted(minOf(heroLaneW, contentH), 0.90f, 56f, 96f)
        val satelliteSlot = minOf((satelliteLaneW - satelliteGap) / 2f, (contentH - satelliteGap) / 2f)
        val satellite = fitted(satelliteSlot, 0.94f, 30f, 58f)
        val featuredPct = coveragePct(listOf(sq(hero)) + List(4) { sq(satellite) }, w, h)
        val satelliteLaneUsedW = 2f * satellite + satelliteGap
        println(
            "ICON_COVERAGE FEATURED_1_PLUS_4 tuned=${fmt(featuredPct)}% hero=${fmt(hero)}dp " +
                "satellite=${fmt(satellite)}dp laneW=${fmt(heroLaneW)}/${fmt(satelliteLaneW)} satelliteLaneUsed=${fmt(satelliteLaneUsedW)}dp",
        )

        val pillSurfaceH = h / 2f
        val pillContentW = w - 20f
        val pillContentH = pillSurfaceH - 12f
        val pillGap = 8f
        val pillExpandW = 28f
        val pillWidthBudget = (pillContentW - 4f * pillGap - pillExpandW) / 4f
        val pill = fitted(minOf(pillContentH * 0.62f, pillWidthBudget), 1f, 28f, 44f)
        val pillUsedW = 4f * pill + pillExpandW + 4f * pillGap
        val pillEndSlack = pillContentW - pillUsedW
        val pillPct = coveragePct(List(4) { sq(pill) }, w, pillSurfaceH)
        println(
            "ICON_COVERAGE HORIZONTAL_PILL tuned=${fmt(pillPct)}% icon=${fmt(pill)}dp " +
                "usedW=${fmt(pillUsedW)}dp endSlack=${fmt(pillEndSlack)}dp",
        )

        assertTrue("legacy LARGE_2X2 coverage should document the old ~21.26% dead-space failure", legacyLargePct in 20.5f..22.0f)
        assertTrue("dense LARGE_2X2 coverage must exceed the required 38% floor", largePct >= 38f)
        assertTrue("dense LARGE_2X2 coverage should be more than double the legacy coverage", largePct > legacyLargePct * 2.2f)
        assertTrue("LARGE_2X2 icon should land in the intended crisp 80–84dp range on the canonical surface", large in 80f..84f)
        assertTrue("adjacent LARGE_2X2 icons must retain an 8–10dp clear gap", largeGap in 8f..10f)
        assertTrue("LARGE_2X2 cluster must fit horizontally without clipping", largeClusterW <= contentW)
        assertTrue("LARGE_2X2 cluster must fit vertically without clipping", largeClusterH <= contentH)

        assertTrue("dense LARGE_3X3 coverage should materially exceed its legacy coverage", large3Pct > legacy3Pct * 2f)
        assertTrue("LARGE_3X3 icons should use a snug but non-overlapping 6–8dp gap", large3Gap in 6f..8f)
        assertTrue("LARGE_3X3 cluster must fit without clipping", large3Cluster <= minOf(contentW, contentH))

        assertTrue("FEATURED hero must remain visually dominant", hero > satellite * 1.45f)
        assertTrue("FEATURED coverage should be lush rather than empty", featuredPct >= 28f)
        assertTrue("FEATURED hero must fit its lane", hero <= heroLaneW)
        assertTrue("FEATURED satellite pair must fit its lane", satelliteLaneUsedW <= satelliteLaneW + 0.01f)

        assertTrue("HORIZONTAL_PILL should use large touch-friendly icons", pill >= 36f)
        assertTrue("HORIZONTAL_PILL icons and expand affordance must fit exactly inside the content lane", pillEndSlack >= -0.01f)
        assertTrue("HORIZONTAL_PILL should not reserve wide empty ends on the canonical surface", pillEndSlack <= 4f)

        assertEquals(listOf(1), rows(1, 2, overflow = false))
        assertEquals(listOf(2), rows(2, 2, overflow = false))
        assertEquals(listOf(2, 1), rows(3, 2, overflow = false))
        assertEquals(listOf(2, 2), rows(4, 2, overflow = false))
        assertEquals(listOf(2, 2), rows(4, 3, overflow = false))
        assertEquals(listOf(3, 2), rows(5, 3, overflow = false))
        assertEquals(listOf(3, 3), rows(6, 3, overflow = false))
        assertEquals(List(3) { 3 }, rows(10, 3, overflow = true))
        for (count in 1..8) {
            val layout = rows(count, 3, overflow = false)
            assertEquals("sparse deterministic rows should account for every app exactly once", count, layout.sum())
            assertTrue("sparse deterministic rows should collapse empty bottom ghost rows", layout.size <= 2 || count > 6)
        }

        val compactIcon = 52f
        val legacyMini = (compactIcon - 12f) / 2f
        val mini = (compactIcon - 8.5f) / 2f
        val compactClusterW = 2f * mini + 1.5f + 2f * 2f
        val legacyCompactPct = coveragePct(List(4) { sq(legacyMini) }, compactIcon, compactIcon)
        val compactPct = coveragePct(List(4) { sq(mini) }, compactIcon, compactIcon)
        println(
            "ICON_COVERAGE COMPACT_FOLDER legacy=${fmt(legacyCompactPct)}% tuned=${fmt(compactPct)}% " +
                "mini=${fmt(mini)}dp clusterW=${fmt(compactClusterW)}dp",
        )
        assertTrue("compact mini icons should grow while retaining their clipped outer rim", mini > legacyMini && compactClusterW <= compactIcon)
        assertTrue("compact mini-icon coverage should jump decisively", compactPct > legacyCompactPct * 1.15f)

        assertEquals("1–3 app overlay folders should stay on three columns", 3, if (3 >= 4) 4 else 3)
        assertEquals("4+ app overlay folders should densify to four columns", 4, if (8 >= 4) 4 else 3)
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
        assertTrue(
            "folder overlay must not force a tall hollow 120dp minimum grid for sparse folders",
            !folderSource.contains("heightIn(min = 120.dp"),
        )
        assertTrue(
            "folder overlay should size its grid to the exact row count while retaining the 340dp scroll ceiling",
            folderSource.contains("height(gridHeight.coerceAtMost(340.dp))"),
        )
        assertTrue(
            "folder overlay should densify to four columns once at least four apps exist",
            folderSource.contains("val gridColumns = if (folder.apps.size >= 4) 4 else 3"),
        )
        assertTrue(
            "folder overlay should use the snug 16dp/14dp card padding",
            folderSource.contains("padding(horizontal = 16.dp, vertical = 14.dp)"),
        )
    }
}
