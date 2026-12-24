package com.zenith.launcher.util

import com.zenith.launcher.model.AppInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FuzzyMatcherTest {

    private fun app(
        label: String,
        pkg: String = "com.example.${label.lowercase().replace(" ", "")}",
        customLabel: String? = null,
        isFavorite: Boolean = false,
    ) = AppInfo(
        packageName = pkg,
        activityName = "$pkg.MainActivity",
        originalLabel = label,
        customLabel = customLabel,
        isFavorite = isFavorite,
    )

    @Test
    fun emptyQueryReturnsAlphabeticallySortedApps() {
        val apps = listOf(app("Spotify"), app("Calendar"), app("Maps"))
        val results = FuzzyMatcher.filterAndRank(apps, "")
        assertEquals(listOf("Calendar", "Maps", "Spotify"), results.map { it.app.displayLabel })
    }

    @Test
    fun exactAndPrefixMatchesRankAboveSubstrings() {
        val apps = listOf(
            app("Super Maps"),
            app("Maps"),
            app("Maps Go"),
        )
        val results = FuzzyMatcher.filterAndRank(apps, "maps")
        assertEquals("Maps", results[0].app.displayLabel)
        assertEquals("Maps Go", results[1].app.displayLabel)
        assertEquals("Super Maps", results[2].app.displayLabel)
    }

    @Test
    fun acronymMatchesCamelCaseAndMultiWordApps() {
        val apps = listOf(
            app("YouTube"),
            app("Google Maps"),
            app("WhatsApp"),
            app("Settings"),
        )
        val ytResults = FuzzyMatcher.filterAndRank(apps, "yt")
        assertEquals("YouTube", ytResults.first().app.displayLabel)
        assertEquals(listOf(0, 3), ytResults.first().matchedIndices)

        val gmResults = FuzzyMatcher.filterAndRank(apps, "gm")
        assertEquals("Google Maps", gmResults.first().app.displayLabel)
        assertEquals(listOf(0, 7), gmResults.first().matchedIndices)
    }

    @Test
    fun subsequenceFuzzyMatchingFindsAppsWithSkippedLetters() {
        val apps = listOf(app("Telegram"), app("Settings"), app("Camera"))
        val results = FuzzyMatcher.filterAndRank(apps, "tlgm")
        assertEquals(1, results.size)
        assertEquals("Telegram", results.first().app.displayLabel)
        assertEquals(listOf(0, 2, 4, 7), results.first().matchedIndices)
    }

    @Test
    fun matchesOriginalLabelWhenAppIsRenamed() {
        val apps = listOf(
            app(label = "Instagram", customLabel = "Photos Feed"),
            app(label = "Camera"),
        )
        val byCustom = FuzzyMatcher.filterAndRank(apps, "photos")
        assertEquals("Photos Feed", byCustom.first().app.displayLabel)

        val byOriginal = FuzzyMatcher.filterAndRank(apps, "insta")
        assertEquals("Photos Feed", byOriginal.first().app.displayLabel)
    }

    @Test
    fun nonMatchingQueryReturnsEmptyList() {
        val apps = listOf(app("Calendar"), app("Clock"), app("Contacts"))
        val results = FuzzyMatcher.filterAndRank(apps, "zzz")
        assertTrue(results.isEmpty())
    }

    @Test
    fun sectionForLabelBucketsLettersAndSymbols() {
        assertEquals('A', FuzzyMatcher.sectionForLabel("Alarm"))
        assertEquals('Z', FuzzyMatcher.sectionForLabel("zenith"))
        assertEquals('#', FuzzyMatcher.sectionForLabel("1Password"))
        assertEquals('#', FuzzyMatcher.sectionForLabel("  "))
    }
}
