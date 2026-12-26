package com.zenith.launcher.ui

import com.zenith.launcher.model.QuickNote
import com.zenith.launcher.util.SpotlightEngine
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchAutoLaunchGuardTest {

    private fun eligible(
        autoLaunchEnabled: Boolean = true,
        activeOverlay: ActiveOverlay = ActiveOverlay.APP_DRAWER,
        isComposing: Boolean = false,
        query: String = "camera",
        spotlightAnswer: com.zenith.launcher.util.SpotlightAnswer? = null,
        spotlightSettings: List<com.zenith.launcher.util.SpotlightSettingShortcut> = emptyList(),
        spotlightNotes: List<QuickNote> = emptyList(),
        spotlightContacts: List<com.zenith.launcher.data.SpotlightContact> = emptyList(),
    ) = shouldScheduleSearchAutoLaunch(
        autoLaunchEnabled = autoLaunchEnabled,
        activeOverlay = activeOverlay,
        isComposing = isComposing,
        query = query,
        spotlightAnswer = spotlightAnswer,
        spotlightSettings = spotlightSettings,
        spotlightNotes = spotlightNotes,
        spotlightContacts = spotlightContacts,
    )

    @Test
    fun autoLaunchIsEligibleOnlyForSettledDrawerAppQueries() {
        assertTrue(eligible())
        assertFalse(eligible(autoLaunchEnabled = false))
        assertFalse(eligible(activeOverlay = ActiveOverlay.HOME))
        assertFalse(eligible(activeOverlay = ActiveOverlay.SETTINGS))
        assertFalse(eligible(query = "c"))
        assertFalse(eligible(query = "   "))
    }

    @Test
    fun autoLaunchNeverFiresDuringImeComposition() {
        assertFalse(eligible(isComposing = true))
    }

    @Test
    fun autoLaunchIsSuppressedForSpotlightMathSettingsAndNotes() {
        val math = SpotlightEngine.evaluate("2+2")
        assertTrue(math != null)
        assertFalse(eligible(query = "2+2", spotlightAnswer = math))

        val settingsHit = SpotlightEngine.searchSettings("hydration").firstOrNull()
        assertTrue(settingsHit != null)
        assertFalse(
            eligible(
                query = "hydration",
                spotlightSettings = listOfNotNull(settingsHit),
            ),
        )

        assertFalse(
            eligible(
                query = "milk",
                spotlightNotes = listOf(QuickNote(id = "n1", text = "buy milk")),
            ),
        )
    }
    @Test
    fun autoLaunchIsSuppressedWhenContactResultsMakeSearchAmbiguous() {
        assertFalse(
            eligible(
                query = "mom",
                spotlightContacts = listOf(
                    com.zenith.launcher.data.SpotlightContact(
                        id = "1",
                        displayName = "Mom",
                        phoneNumber = "5550100",
                    ),
                ),
            ),
        )
    }


}
