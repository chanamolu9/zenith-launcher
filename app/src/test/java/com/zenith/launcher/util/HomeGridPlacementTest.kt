package com.zenith.launcher.util

import com.zenith.launcher.data.LauncherBackupCodec
import com.zenith.launcher.data.SettingsCodec
import com.zenith.launcher.model.AppFolder
import com.zenith.launcher.model.AppInfo
import com.zenith.launcher.model.FolderAppearance
import com.zenith.launcher.model.FolderGlassTier
import com.zenith.launcher.model.FolderShape
import com.zenith.launcher.model.FolderStyle
import com.zenith.launcher.model.HomeGridItem
import com.zenith.launcher.model.LauncherSettings
import com.zenith.launcher.model.ResolvedFolder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeGridPlacementTest {

    private fun app(id: String) = HomeGridItem.App(
        AppInfo(
            packageName = "com.example.$id",
            activityName = "MainActivity",
            originalLabel = id.uppercase(),
        ),
    )

    private fun folder(id: String, style: FolderStyle, appCount: Int = 1) = HomeGridItem.Folder(
        ResolvedFolder(
            id = id,
            name = id,
            apps = (1..appCount).map { app("${id}_$it").app },
            onHomePage = true,
            appearance = FolderAppearance(style = style),
        ),
    )

    private fun assertNoOverlap(placements: List<HomeGridPlacement>) {
        val seen = mutableSetOf<Pair<Int, Int>>()
        for (p in placements) {
            for (dy in 0 until p.spanY) {
                for (dx in 0 until p.spanX) {
                    val cell = (p.x + dx) to (p.y + dy)
                    assertTrue("Overlapping cell $cell for ${p.stableKey}", seen.add(cell))
                }
            }
        }
    }

    @Test
    fun `exact 1x1 packing matches row major order`() {
        val items = (1..8).map { app("a$it") }
        val result = HomeGridPlacementEngine.packSinglePage(items, columns = 4, rows = 2)
        assertTrue(result.overflow.isEmpty())
        assertEquals(8, result.placements.size)
        assertEquals(0 to 0, result.placements[0].x to result.placements[0].y)
        assertEquals(3 to 0, result.placements[3].x to result.placements[3].y)
        assertEquals(0 to 1, result.placements[4].x to result.placements[4].y)
        assertNoOverlap(result.placements)
    }

    @Test
    fun `density first backfills 1x1 apps beside 2x2 folder`() {
        val items = listOf(
            folder("work", FolderStyle.LARGE_2X2),
            app("a1"),
            app("a2"),
            app("a3"),
            app("a4"),
        )
        val result = HomeGridPlacementEngine.packSinglePage(items, columns = 4, rows = 2)
        assertTrue(result.overflow.isEmpty())
        assertEquals(0 to 0, result.placements[0].x to result.placements[0].y)
        assertEquals(2 to 2, result.placements[0].spanX to result.placements[0].spanY)
        assertEquals(2 to 0, result.placements[1].x to result.placements[1].y)
        assertEquals(3 to 0, result.placements[2].x to result.placements[2].y)
        assertEquals(2 to 1, result.placements[3].x to result.placements[3].y)
        assertEquals(3 to 1, result.placements[4].x to result.placements[4].y)
        assertNoOverlap(result.placements)
    }

    @Test
    fun `wide horizontal pill advances row when only 1 column remains and backfills gap`() {
        val items = listOf(
            app("a1"),
            app("a2"),
            app("a3"),
            folder("social", FolderStyle.HORIZONTAL_PILL),
            app("a4"),
        )
        val result = HomeGridPlacementEngine.packSinglePage(items, columns = 4, rows = 2)
        assertTrue(result.overflow.isEmpty())
        val pill = result.placements.first { it.stableKey == "folder:social" }
        val a4 = result.placements.first { it.stableKey == "app:com.example.a4/MainActivity" }
        assertEquals(0 to 1, pill.x to pill.y)
        assertEquals(3 to 0, a4.x to a4.y) // backfilled the remaining slot on row 0
        assertNoOverlap(result.placements)
    }

    @Test
    fun `overflowing 2x2 folder moves to next page while 1x1 apps fill remaining row`() {
        val items = listOf(
            app("a1"),
            app("a2"),
            app("a3"),
            app("a4"),
            app("a5"),
            folder("big", FolderStyle.LARGE_2X2),
            app("a6"),
            app("a7"),
            app("a8"),
        )
        val pages = HomeGridPlacementEngine.paginate(items, columns = 4, rows = 2)
        assertEquals(2, pages.size)
        // Page 0 gets all 8 1x1 apps (full!)
        assertEquals(8, pages[0].size)
        assertFalse(pages[0].any { it.stableKey == "folder:big" })
        // Page 1 holds the 2x2 folder
        assertEquals(listOf("folder:big"), pages[1].map { it.stableKey })
    }

    @Test
    fun `sidecar folder appearances codec round trips and handles malformed enums`() {
        val input = mapOf(
            "f1" to FolderAppearance(
                style = FolderStyle.FEATURED_1_PLUS_4,
                shape = FolderShape.SHEET,
                glassTier = FolderGlassTier.SUBTLE,
                tintArgb = 0xFF38BDF8.toInt(),
                showLabel = false,
                showUnreadBadge = true,
                directLaunchEnabled = true,
            ),
        )
        val encoded = SettingsCodec.encodeFolderAppearances(input)
        val decoded = SettingsCodec.decodeFolderAppearances(encoded)
        assertEquals(input, decoded)

        // Core 4-field folder codec stays strictly downgrade-compatible
        val folders = listOf(
            AppFolder(id = "f1", name = "Work", appKeys = listOf("a/b"), onHomePage = true),
        )
        val decodedFolders = SettingsCodec.decodeFolders(SettingsCodec.encodeFolders(folders))
        assertEquals(1, decodedFolders.size)
        assertEquals(FolderAppearance(), decodedFolders[0].appearance)
    }

    @Test
    fun `backup codec round trips folder appearance and defaults older backups`() {
        val appearance = FolderAppearance(
            style = FolderStyle.LARGE_3X3,
            shape = FolderShape.PILL,
            glassTier = FolderGlassTier.PROMINENT,
            tintArgb = 0xFF9AC5FF.toInt(),
            showLabel = true,
            showUnreadBadge = false,
            directLaunchEnabled = true,
        )
        val settings = LauncherSettings(
            folders = listOf(
                AppFolder(
                    id = "f-work",
                    name = "Work",
                    appKeys = listOf("com.slack/Main", "com.gmail/Main"),
                    onHomePage = false,
                    appearance = appearance,
                ),
            ),
        )
        val json = LauncherBackupCodec.exportToJson(settings)
        val restored = LauncherBackupCodec.importFromJson(json)!!
        assertEquals(appearance, restored.folders.single().appearance)
        assertFalse(restored.folders.single().onHomePage)

        // Legacy folder JSON without "appearance" defaults cleanly
        val legacyJson = """{"zenithBackupVersion": 2, "folders": [{"id": "old", "name": "Old", "onHomePage": true, "appKeys": ["x/y"]}]}"""
        val legacyRestored = LauncherBackupCodec.importFromJson(legacyJson)!!
        assertEquals(FolderAppearance(), legacyRestored.folders.single().appearance)
    }

    @Test
    fun `folder footprints keep the proportions of their icon layout`() {
        fun spans(style: FolderStyle, rows: Int = 6, apps: Int = 9) = (3..5).map { cols ->
            HomeGridPlacementEngine.spanFor(folder("f", style, apps), columns = cols, maxRows = rows)
        }
        assertEquals(listOf(1 to 1, 1 to 1, 1 to 1), spans(FolderStyle.COMPACT_2X2))
        assertEquals(listOf(2 to 2, 2 to 2, 2 to 2), spans(FolderStyle.LARGE_2X2))
        assertEquals(listOf(2 to 2, 2 to 2, 3 to 2), spans(FolderStyle.FEATURED_1_PLUS_4))
        assertEquals(listOf(2 to 2, 2 to 2, 3 to 3), spans(FolderStyle.LARGE_3X3))
        assertEquals(listOf(2 to 2, 2 to 2, 2 to 2), spans(FolderStyle.LARGE_3X3, rows = 4))
        assertEquals(listOf(2 to 2, 2 to 2, 2 to 2), spans(FolderStyle.LARGE_3X3, apps = 3))
    }

    @Test
    fun `rendered page uses the same spans as pagination on short grids`() {
        val items = listOf(folder("tools", FolderStyle.LARGE_3X3, appCount = 9)) + (1..8).map { app("a$it") }
        for (cols in 3..5) {
            for (rows in 4..9) {
                val page = HomeGridPlacementEngine.packSinglePage(items, cols, rows)
                val rendered = HomeGridPlacementEngine.packAllRows(page.placements.map { it.item }, cols, rows)
                assertEquals("${cols}x$rows", page.placements, rendered)
            }
        }
    }

    @Test
    fun `every style resolves on degenerate grids`() {
        for (style in FolderStyle.entries) {
            assertEquals(1 to 1, HomeGridPlacementEngine.spanFor(folder("f", style, 9), columns = 1, maxRows = 1))
        }
    }

    @Test
    fun `horizontal pill widens with columns but never fills the row`() {
        val pill = folder("social", FolderStyle.HORIZONTAL_PILL)
        assertEquals(2 to 1, HomeGridPlacementEngine.spanFor(pill, columns = 3, maxRows = 6))
        assertEquals(3 to 1, HomeGridPlacementEngine.spanFor(pill, columns = 4, maxRows = 6))
        assertEquals(3 to 1, HomeGridPlacementEngine.spanFor(pill, columns = 5, maxRows = 6))
        assertTrue(HomeGridPlacementEngine.spanFor(pill, columns = 3, maxRows = 6).first < 3)
    }

    @Test
    fun `seeded invariant holds across all styles columns and rows`() {
        val rng = java.util.Random(42L)
        val styles = FolderStyle.entries
        for (cols in 3..5) {
            for (rows in 4..9) {
                val items = mutableListOf<HomeGridItem>()
                repeat(6) { i -> items += folder("f_${cols}_${rows}_$i", styles[rng.nextInt(styles.size)]) }
                repeat(18) { i -> items += app("a_${cols}_${rows}_$i") }
                items.shuffle(rng)

                val pages = HomeGridPlacementEngine.paginate(items, columns = cols, rows = rows)
                val paginatedKeys = pages.flatten().map { it.stableKey }
                assertEquals("No item lost or duplicated for ${cols}x$rows", items.size, paginatedKeys.size)
                assertEquals(items.map { it.stableKey }.toSet(), paginatedKeys.toSet())

                val packedAll = HomeGridPlacementEngine.packAllRows(items, columns = cols, preferredRows = rows)
                assertEquals(items.size, packedAll.size)
                assertNoOverlap(packedAll)
                for (p in packedAll) {
                    assertTrue("Out of bounds x=${p.x}, spanX=${p.spanX}, cols=$cols", p.x >= 0 && p.x + p.spanX <= cols)
                    assertTrue("Negative y=${p.y}", p.y >= 0)
                }
                // Deterministic output
                assertEquals(packedAll, HomeGridPlacementEngine.packAllRows(items, columns = cols, preferredRows = rows))
            }
        }
    }
}
