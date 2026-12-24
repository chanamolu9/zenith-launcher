package com.zenith.launcher.util

import com.zenith.launcher.data.SettingsCodec
import com.zenith.launcher.model.AppFolder
import com.zenith.launcher.model.AppInfo
import com.zenith.launcher.model.HomeGridItem
import com.zenith.launcher.model.LauncherSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FoldersAndMultiPageTest {

    private fun app(label: String, pkg: String) = AppInfo(
        packageName = pkg,
        activityName = "Main",
        originalLabel = label,
    )

    @Test
    fun folderCodecRoundTripPreservesOrderAndEscapes() {
        val folders = listOf(
            AppFolder(
                id = "f1",
                name = "Banking & Finance",
                appKeys = listOf("com.bofa/Main", "com.chase/Main"),
                onHomePage = true,
            ),
            AppFolder(
                id = "f2",
                name = "Work\\Mail",
                appKeys = listOf("com.outlook/Main"),
                onHomePage = false,
            ),
        )
        val encoded = SettingsCodec.encodeFolders(folders)
        val decoded = SettingsCodec.decodeFolders(encoded)
        assertEquals(folders, decoded)
    }

    @Test
    fun categorizerDetectsBankingAndFitnessSuggestions() {
        val apps = listOf(
            app("BofA", "com.infonow.bofa"),
            app("Banking", "com.chase.sig.android"),
            app("WHOOP", "com.whoop.android"),
            app("SugarWOD", "com.sugarwod.app"),
            app("Clock", "com.google.android.deskclock"),
        )
        val suggestions = AppCategorizer.suggestFolders(apps)
        val banking = suggestions.firstOrNull { it.name == "Banking" }
        val fitness = suggestions.firstOrNull { it.name == "Fitness" }

        assertEquals(listOf("BofA", "Banking"), banking?.apps?.map { it.displayLabel })
        assertEquals(listOf("WHOOP", "SugarWOD"), fitness?.apps?.map { it.displayLabel })
    }

    @Test
    fun projectsHomeFoldersWithoutDuplicatingGroupedAppsAndPaginatesRemainingApps() {
        val apps = (1..30).map { i ->
            app("App %02d".format(i), "com.example.app$i")
        }
        val settings = LauncherSettings(
            homeGridColumns = 4, // 24 items per secondary page
            multiPageHomeEnabled = true,
            favoriteKeys = listOf("com.example.app1/Main", "com.example.app2/Main", "com.example.app3/Main"),
            folders = listOf(
                AppFolder(
                    id = "bank",
                    name = "Banking",
                    appKeys = listOf("com.example.app1/Main", "com.example.app2/Main"),
                    onHomePage = true,
                ),
            ),
        )

        val projected = LauncherStateProjector.project(apps, settings, searchQuery = "")

        // Page 0 should have 1 Banking folder + App 03 (App 01 & 02 are inside Banking, not duplicated)
        assertEquals(2, projected.homePageItems.size)
        assertTrue(projected.homePageItems[0] is HomeGridItem.Folder)
        assertEquals("App 03", (projected.homePageItems[1] as HomeGridItem.App).app.displayLabel)

        // Remaining 27 apps (App 04..App 30) split across 2 secondary pages (20 + 7) to leave room for the Frequent Apps section
        assertEquals(2, projected.secondaryPages.size)
        assertEquals(20, projected.secondaryPages[0].size)
        assertEquals(7, projected.secondaryPages[1].size)
    }
}
