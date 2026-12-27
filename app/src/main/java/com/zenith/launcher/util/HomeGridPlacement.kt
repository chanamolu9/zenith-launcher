package com.zenith.launcher.util

import androidx.compose.runtime.Immutable
import com.zenith.launcher.model.FolderStyle
import com.zenith.launcher.model.HomeGridItem

/**
 * Computed grid placement for a single app or variable-span folder on a launcher page.
 * Produced identically for layout rendering and pagination so pages never desync or overlap.
 */
@Immutable
data class HomeGridPlacement(
    val item: HomeGridItem,
    val x: Int,
    val y: Int,
    val spanX: Int,
    val spanY: Int,
) {
    val stableKey: String get() = item.stableKey
}

/**
 * Result of packing a pool of items onto a single bounded page grid using
 * density-first first-fit placement (backfilling smaller 1×1 apps beside large folders).
 */
@Immutable
data class SinglePagePackResult(
    val placements: List<HomeGridPlacement>,
    val overflow: List<HomeGridItem>,
)

object HomeGridPlacementEngine {

    fun spanFor(item: HomeGridItem, columns: Int, maxRows: Int = Int.MAX_VALUE): Pair<Int, Int> {
        val safeCols = columns.coerceAtLeast(1)
        val safeRows = maxRows.coerceAtLeast(1)
        return when (item) {
            is HomeGridItem.App -> 1 to 1
            is HomeGridItem.Folder -> {
                val style = item.folder.appearance.style
                folderSpan(style, item.folder.apps.size, safeCols, safeRows)
            }
        }
    }

    /**
     * Resolves a folder's cell footprint for the live grid. Spans are computed (never stored)
     * so folders reflow when grid density changes. Each footprint keeps the proportions of its
     * icon layout, so a folder only grows when the extra cells enlarge its icons.
     */
    fun folderSpan(
        style: FolderStyle,
        appCount: Int,
        columns: Int,
        rows: Int,
    ): Pair<Int, Int> {
        // ~Half a row: 3 cols -> 2, 4 cols -> 2, 5 cols -> 3.
        val halfRow = (columns + 1) / 2
        val (spanX, spanY) = when (style) {
            FolderStyle.COMPACT_2X2 -> 1 to 1
            FolderStyle.LARGE_2X2 -> 2 to 2
            FolderStyle.LARGE_3X3 -> if (halfRow >= 3 && rows >= 5 && appCount > 4) 3 to 3 else 2 to 2
            FolderStyle.FEATURED_1_PLUS_4 -> maxOf(halfRow, 2) to 2
            FolderStyle.HORIZONTAL_PILL -> maxOf(columns * 3 / 4, 2) to 1
        }
        return spanX.coerceAtMost(columns) to spanY.coerceAtMost(rows)
    }

    /**
     * Packs [items] onto one [columns] x [rows] page using density-first first-fit.
     * Any item that cannot fit without overlapping is returned in [SinglePagePackResult.overflow]
     * while subsequent smaller items still backfill open gaps on the page.
     */
    fun packSinglePage(
        items: List<HomeGridItem>,
        columns: Int,
        rows: Int,
    ): SinglePagePackResult = pack(items, columns, rows, spanRows = rows)

    /** [spanRows] is the visible row budget used to size folders; [rows] is the packing height. */
    private fun pack(
        items: List<HomeGridItem>,
        columns: Int,
        rows: Int,
        spanRows: Int,
    ): SinglePagePackResult {
        val cols = columns.coerceAtLeast(1)
        val safeRows = rows.coerceAtLeast(1)
        val occupied = BooleanArray(cols * safeRows)
        val placements = ArrayList<HomeGridPlacement>(items.size)
        val overflow = ArrayList<HomeGridItem>()

        for (item in items) {
            val (spanX, spanY) = spanFor(item, cols, spanRows)
            val slot = findFirstFit(occupied, cols, safeRows, spanX, spanY)
            if (slot != null) {
                val (cx, cy) = slot
                markOccupied(occupied, cols, cx, cy, spanX, spanY)
                placements += HomeGridPlacement(item = item, x = cx, y = cy, spanX = spanX, spanY = spanY)
            } else {
                overflow += item
            }
        }

        return SinglePagePackResult(placements = placements, overflow = overflow)
    }

    /**
     * Packs every item in [items] into an unbounded vertical grid of [columns] width
     * (density-first first-fit), ensuring no item is ever silently dropped even when
     * multi-page mode is off or overflow exceeds [preferredRows].
     */
    fun packAllRows(
        items: List<HomeGridItem>,
        columns: Int,
        preferredRows: Int = 6,
    ): List<HomeGridPlacement> {
        if (items.isEmpty()) return emptyList()
        val cols = columns.coerceAtLeast(1)
        val maxSpanY = items.maxOfOrNull { spanFor(it, cols, preferredRows).second } ?: 1
        val totalRowsBudget = (preferredRows.coerceAtLeast(1) + items.size * maxSpanY).coerceAtLeast(maxSpanY)
        return pack(items, cols, rows = totalRowsBudget, spanRows = preferredRows).placements
    }

    /**
     * Splits [items] across as many [columns] x [rows] pages as needed using
     * density-first first-fit placement across each page.
     */
    fun paginate(
        items: List<HomeGridItem>,
        columns: Int,
        rows: Int,
    ): List<List<HomeGridItem>> {
        if (items.isEmpty()) return emptyList()
        val pages = mutableListOf<List<HomeGridItem>>()
        var remaining = items
        while (remaining.isNotEmpty()) {
            val result = packSinglePage(remaining, columns, rows)
            if (result.placements.isEmpty()) {
                // Safety valve: never infinite-loop on invalid dimensions
                pages += remaining.take(1)
                remaining = remaining.drop(1)
            } else {
                pages += result.placements.map { it.item }
                remaining = result.overflow
            }
        }
        return pages
    }

    /**
     * Finds the earliest (row-major) top-left cell where a [spanX] x [spanY] rectangle fits.
     */
    private fun findFirstFit(
        occupied: BooleanArray,
        cols: Int,
        rows: Int,
        spanX: Int,
        spanY: Int,
    ): Pair<Int, Int>? {
        val maxY = rows - spanY
        val maxX = cols - spanX
        if (maxY < 0 || maxX < 0) return null
        for (y in 0..maxY) {
            for (x in 0..maxX) {
                if (canFit(occupied, cols, x, y, spanX, spanY)) {
                    return x to y
                }
            }
        }
        return null
    }

    private fun canFit(
        occupied: BooleanArray,
        cols: Int,
        startX: Int,
        startY: Int,
        spanX: Int,
        spanY: Int,
    ): Boolean {
        for (dy in 0 until spanY) {
            val rowOffset = (startY + dy) * cols
            for (dx in 0 until spanX) {
                if (occupied[rowOffset + startX + dx]) return false
            }
        }
        return true
    }

    private fun markOccupied(
        occupied: BooleanArray,
        cols: Int,
        startX: Int,
        startY: Int,
        spanX: Int,
        spanY: Int,
    ) {
        for (dy in 0 until spanY) {
            val rowOffset = (startY + dy) * cols
            for (dx in 0 until spanX) {
                occupied[rowOffset + startX + dx] = true
            }
        }
    }
}
