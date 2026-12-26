package com.zenith.launcher.util

import com.zenith.launcher.model.AppInfo
import com.zenith.launcher.model.LauncherSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class LauncherStateProjectorTest {

    private val rawApps = listOf(
        AppInfo("com.a", "Main", "Alpha"),
        AppInfo("com.b", "Main", "Beta"),
        AppInfo("com.c", "Main", "Gamma"),
        AppInfo("com.d", "Main", "Delta"),
    )

    @Test
    fun projectsFavoritesInExplicitOrderAndExcludesHiddenApps() {
        val settings = LauncherSettings(
            favoriteKeys = listOf("com.c/Main", "com.a/Main", "com.b/Main"),
            hiddenKeys = setOf("com.b/Main"),
            customLabels = mapOf("com.c/Main" to "Work Hub"),
        )

        val projected = LauncherStateProjector.project(rawApps, settings, searchQuery = "")

        // Beta is hidden so it must not appear in favorites or visible apps
        assertEquals(listOf("Work Hub", "Alpha"), projected.favoriteApps.map { it.displayLabel })
        assertEquals(listOf("Alpha", "Delta", "Work Hub"), projected.visibleApps.map { it.displayLabel })
        assertEquals(listOf("Beta"), projected.hiddenApps.map { it.displayLabel })
        assertEquals(listOf("Work Hub"), projected.renamedApps.map { it.displayLabel })

        // Section index map matches sorted visible apps
        assertEquals(listOf('A', 'D', 'W'), projected.alphabetSections)
        assertEquals(0, projected.sectionStartIndex['A'])
        assertEquals(1, projected.sectionStartIndex['D'])
        assertEquals(2, projected.sectionStartIndex['W'])
    }

    @Test
    fun searchQueryClearsAlphabetScrubberAndFiltersVisibleAppsOnly() {
        val settings = LauncherSettings(
            hiddenKeys = setOf("com.b/Main"),
        )

        val projected = LauncherStateProjector.project(rawApps, settings, searchQuery = "be")
        assertTrue(projected.drawerResults.isEmpty())
        assertTrue(projected.alphabetSections.isEmpty())
    }


    @Test
    fun withSearchResultsReusesBaseProjectionAndOnlyRecomputesDrawerMatches() {
        val settings = LauncherSettings(
            favoriteKeys = listOf("com.c/Main", "com.a/Main"),
        )
        val base = LauncherStateProjector.project(rawApps, settings, searchQuery = "")

        val searched = LauncherStateProjector.withSearchResults(base, "ga")

        assertEquals(base.favoriteApps, searched.favoriteApps)
        assertEquals(base.homePageItems, searched.homePageItems)
        assertEquals(listOf("Gamma"), searched.drawerResults.map { it.app.displayLabel })
        assertTrue(searched.alphabetSections.isEmpty())
        assertSame(base, LauncherStateProjector.withSearchResults(base, ""))
    }

    @Test
    fun projectsRecentAppsInRecencyOrderAndExcludesHiddenApps() {
        val settings = LauncherSettings(
            recentKeys = listOf("com.d/Main", "com.b/Main", "com.a/Main"),
            hiddenKeys = setOf("com.b/Main"),
            customLabels = mapOf("com.d/Main" to "Docs"),
        )

        val projected = LauncherStateProjector.project(rawApps, settings, searchQuery = "")
        assertEquals(listOf("Docs", "Alpha"), projected.recentApps.map { it.displayLabel })
    }
}
