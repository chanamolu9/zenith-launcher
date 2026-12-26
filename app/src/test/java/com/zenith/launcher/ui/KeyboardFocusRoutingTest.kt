package com.zenith.launcher.ui

import androidx.compose.ui.test.junit4.createComposeRule
import com.zenith.launcher.ui.ActiveOverlay
import com.zenith.launcher.model.ThemeMode
import com.zenith.launcher.ui.drawer.AppDrawerScreen
import com.zenith.launcher.ui.theme.ZenithTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w412dp-h915dp-420dpi")
class KeyboardFocusRoutingTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun drawerConsumesFocusRequestOnlyWhenActive() {
        var consumedCount = 0
        composeRule.setContent {
            ZenithTheme(themeMode = ThemeMode.DARK, useDynamicColor = false) {
                AppDrawerScreen(
                    uiState = LauncherUiState(
                        activeOverlay = ActiveOverlay.APP_DRAWER,
                        focusSearchOnDrawerOpen = true,
                    ),
                    loadAppIcon = { null },
                    onSearchQueryChange = {},
                    onLaunchTopMatch = {},
                    onAppClick = { _, _ -> },
                    onAppLongClick = {},
                    onWebSearch = {},
                    onPlayStoreSearch = {},
                    onCopySpotlightAnswer = {},
                    onClearFocusMode = {},
                    onVoiceSearchClick = {},
                    onOpenSettings = {},
                    onOpenAppSwitcher = {},
                    onDismiss = {},
                    onConsumeFocusSearch = { consumedCount += 1 },
                )
            }
        }
        composeRule.mainClock.advanceTimeBy(100L)
        composeRule.waitForIdle()
        assertEquals("Drawer should consume focus flag once when active", 1, consumedCount)
    }

    @Test
    fun inactiveDrawerDoesNotConsumeOrStealFocus() {
        var consumedCount = 0
        composeRule.setContent {
            ZenithTheme(themeMode = ThemeMode.DARK, useDynamicColor = false) {
                AppDrawerScreen(
                    uiState = LauncherUiState(
                        activeOverlay = ActiveOverlay.SETTINGS,
                        focusSearchOnDrawerOpen = true,
                    ),
                    loadAppIcon = { null },
                    onSearchQueryChange = {},
                    onLaunchTopMatch = {},
                    onAppClick = { _, _ -> },
                    onAppLongClick = {},
                    onWebSearch = {},
                    onPlayStoreSearch = {},
                    onCopySpotlightAnswer = {},
                    onClearFocusMode = {},
                    onVoiceSearchClick = {},
                    onOpenSettings = {},
                    onOpenAppSwitcher = {},
                    onDismiss = {},
                    onConsumeFocusSearch = { consumedCount += 1 },
                )
            }
        }
        composeRule.mainClock.advanceTimeBy(100L)
        composeRule.waitForIdle()
        assertEquals("Inactive drawer must not steal focus or consume request", 0, consumedCount)
    }
}
