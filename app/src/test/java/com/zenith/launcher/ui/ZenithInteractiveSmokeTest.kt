package com.zenith.launcher.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.zenith.launcher.model.ClockStyle
import com.zenith.launcher.model.DeviceStatus
import com.zenith.launcher.model.GestureAction
import com.zenith.launcher.model.HomeAlignment
import com.zenith.launcher.model.LauncherSettings
import com.zenith.launcher.model.QuickNote
import com.zenith.launcher.model.ThemeMode
import com.zenith.launcher.model.WeatherBackdropMode
import com.zenith.launcher.model.WeatherState
import com.zenith.launcher.service.MediaPlaybackState
import com.zenith.launcher.ui.home.ClockWidget
import com.zenith.launcher.ui.home.NowPlayingGlassPill
import com.zenith.launcher.ui.notes.QuickNotesScreen
import com.zenith.launcher.ui.settings.SettingsSubmenu
import com.zenith.launcher.ui.theme.ZenithTheme
import com.zenith.launcher.util.SpotlightEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Interactive Robolectric + Compose UI smoke suite allowing any developer or AI agent
 * (without needing a physical device or Android Emulator) to mount, click through,
 * and verify Zenith Launcher's key screens and interactions.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w412dp-h915dp-420dpi")
class ZenithInteractiveSmokeTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun clockAndDateClickTargetsTriggerClockAndCalendarActions() {
        var clockClicks = 0
        var dateClicks = 0
        var weatherClicks = 0
        val fixedMillis = 1798185600000L // deterministic timestamp

        composeRule.setContent {
            ZenithTheme(themeMode = ThemeMode.AMOLED, useDynamicColor = false) {
                ClockWidget(
                    deviceStatus = DeviceStatus(
                        currentTimeMillis = fixedMillis,
                        batteryPercent = 82,
                        isCharging = false,
                    ),
                    weatherState = WeatherState(),
                    weatherMode = WeatherBackdropMode.CLEAR_NIGHT,
                    useFahrenheit = true,
                    clockStyle = ClockStyle.MINIMAL,
                    use24HourClock = false,
                    showDate = true,
                    liquidGlassEnabled = true,
                    alignment = HomeAlignment.START,
                    onClockClick = { clockClicks++ },
                    onDateClick = { dateClicks++ },
                    onWeatherClick = { weatherClicks++ },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        // Verify Weather, Clock & Date all respond to real pointer clicks (Weather first to catch ordering regressions)
        composeRule.onNodeWithText("Clear Night", substring = true).performClick()
        assertEquals(1, weatherClicks)
        composeRule.onNodeWithText(":", substring = true).performClick()
        assertEquals(1, clockClicks)
        composeRule.onNodeWithText(",", substring = true).performClick()
        assertEquals(1, dateClicks)
    }

    @Test
    fun nowPlayingPillExpandsSmoothlyAndExposesTransportControls() {
        var playPauseClicks = 0
        var nextClicks = 0
        var prevClicks = 0

        composeRule.setContent {
            ZenithTheme(themeMode = ThemeMode.DARK, useDynamicColor = false) {
                NowPlayingGlassPill(
                    media = MediaPlaybackState(
                        packageName = "com.spotify.music",
                        title = "Beast Mode",
                        artist = "Anirudh Ravichander",
                        isPlaying = true,
                        durationMs = 210_000L,
                        positionMs = 45_000L,
                        positionUpdatedAtMs = 0L,
                    ),
                    liquidGlassEnabled = true,
                    onOpenMediaApp = {},
                    onPrevious = { prevClicks++ },
                    onTogglePlayPause = { playPauseClicks++ },
                    onNext = { nextClicks++ },
                )
            }
        }

        // Compact mode shows title, artist & Pause button
        composeRule.onNodeWithText("Beast Mode").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Pause").performClick()
        assertEquals(1, playPauseClicks)

        // Expand pill and verify Skip Next / Skip Previous appear
        composeRule.onNodeWithContentDescription("Expand player").performClick()
        composeRule.mainClock.advanceTimeBy(300L)
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Next track").performClick()
        composeRule.onNodeWithContentDescription("Previous track").performClick()
        assertEquals(1, nextClicks)
        assertEquals(1, prevClicks)
    }

    @Test
    fun quickNotesDisplaysTimestampsAndAllowsToggle() {
        var toggledId: String? = null
        val notes = listOf(
            QuickNote(id = "n1", text = "Test Zenith v3.0.1", completed = false, createdAtMillis = System.currentTimeMillis()),
            QuickNote(id = "n2", text = "Check Settings frost", completed = true, createdAtMillis = System.currentTimeMillis()),
        )

        composeRule.setContent {
            ZenithTheme(themeMode = ThemeMode.DARK, useDynamicColor = false) {
                QuickNotesScreen(
                    notes = notes,
                    liquidGlassEnabled = true,
                    use24HourClock = false,
                    onAddNote = {},
                    onToggleNote = { toggledId = it },
                    onEditNote = { _, _ -> },
                    onTogglePinNote = {},
                    onDeleteNote = {},
                    onClearCompleted = {},
                    onRestoreNotes = {},
                    onVoiceNoteClick = {},
                    onBack = {},
                )
            }
        }

        composeRule.onNodeWithText("Quick Notes").assertIsDisplayed()
        composeRule.onNodeWithText("Test Zenith v3.0.1").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Mark Test Zenith v3.0.1 complete").performClick()
        assertTrue("Expected note n1 to be toggled, got $toggledId", toggledId == "n1")
        // Clicking the note body opens the inline Edit dialog
        composeRule.onNodeWithText("Test Zenith v3.0.1").performClick()
        composeRule.onNodeWithText("Edit Note").assertIsDisplayed()
    }

    @Test
    fun nativeSystemLabelsAndDefaultsAreConsistent() {
        assertEquals(GestureAction.NOTIFICATIONS, LauncherSettings().swipeDownAction)
        assertEquals("Notifications Shade", GestureAction.CONTROL_CENTER.label)
        assertEquals("Recents", GestureAction.APP_SWITCHER.label)
        assertEquals("Gestures & System", SettingsSubmenu.GESTURES_CONTROLS.title)
        val recentsHits = SpotlightEngine.searchSettings("recents")
        assertTrue("Expected Gestures & System shortcut for 'recents'", recentsHits.any { it.title == "Gestures & System" })
        val shadeHits = SpotlightEngine.searchSettings("shade")
        assertTrue("Expected Gestures & System shortcut for 'shade'", shadeHits.any { it.title == "Gestures & System" })
    }
}
