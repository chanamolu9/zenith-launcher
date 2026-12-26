package com.zenith.launcher.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.zenith.launcher.R
import com.zenith.launcher.model.ThemeMode
import com.zenith.launcher.service.MediaPlaybackState
import com.zenith.launcher.ui.home.NowPlayingSharedOverlayPill
import com.zenith.launcher.ui.setup.FeatureSetupDialog
import com.zenith.launcher.ui.setup.SetupAccent
import com.zenith.launcher.ui.setup.SetupStepSpec
import com.zenith.launcher.ui.setup.SetupWalkthroughOverlay
import com.zenith.launcher.ui.theme.ZenithTheme
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w412dp-h915dp-xxhdpi")
class SetupWalkthroughTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun captureView(view: View?, name: String) {
        if (view == null || view.width <= 0 || view.height <= 0) return
        val dir = File("build/devin-audit/screenshots").apply { mkdirs() }
        runCatching {
            val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            view.rootView.draw(canvas)
            FileOutputStream(File(dir, "$name.png")).use { out ->
                bmp.compress(Bitmap.CompressFormat.PNG, 92, out)
            }
            bmp.recycle()
        }
    }

    @Test
    fun upgradeWalkthroughShowsAlreadyEnabledAndCompletesCleanly() {
        var hostView: View? = null
        var completed = false
        var skipped = false

        val steps = listOf(
            SetupStepSpec(
                id = "home",
                title = "Home,\nPerfected",
                description = "Make Zenith your default home screen and keep all existing preferences intact.",
                accent = SetupAccent.CYAN_BLUE,
                heroResId = R.drawable.setup_hero_home,
                isEnabled = true,
                isProfileStep = true,
            ),
            SetupStepSpec(
                id = "time",
                title = "Time",
                description = "Daily caps, breathing pauses, and automatic notification lockdown.",
                accent = SetupAccent.LAVENDER_BLUE,
                heroResId = R.drawable.setup_hero_time,
                isEnabled = false,
                actionLabel = "Enable Mindful Limits",
                onAction = {},
            ),
            SetupStepSpec(
                id = "notifications",
                title = "Live\nNotifications",
                description = "Unread dots, 999+ badges, Now Playing, and hidden-app blocking.",
                accent = SetupAccent.ELECTRIC_BLUE,
                heroResId = R.drawable.setup_hero_notifications,
                isEnabled = true,
            ),
        )

        composeRule.setContent {
            ZenithTheme(themeMode = ThemeMode.AMOLED, useDynamicColor = false) {
                hostView = LocalView.current
                Box(modifier = Modifier.fillMaxSize()) {
                    SetupWalkthroughOverlay(
                        steps = steps,
                        initialName = "Alex",
                        initialMonth = 5,
                        initialDay = 12,
                        initialBirthYear = 1995,
                        isUpgradeWalkthrough = true,
                        onSaveProfile = { _, _, _, _ -> },
                        onComplete = { completed = true },
                        onSkip = { skipped = true },
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Your settings are preserved").assertIsDisplayed()
        composeRule.onNodeWithText("Already Enabled").assertIsDisplayed()
        captureView(hostView, "16_setup_walkthrough_home")

        composeRule.onNodeWithText("Continue").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Time").assertIsDisplayed()
        captureView(hostView, "17_setup_walkthrough_time")

        composeRule.onNodeWithText("Next").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Done").performClick()
        assertTrue(completed)
        assertFalse(skipped)
    }

    @Test
    fun featureSetupDialogConfirmsAndDismisses() {
        var confirmed = false
        var dismissed = false
        composeRule.setContent {
            ZenithTheme(themeMode = ThemeMode.AMOLED, useDynamicColor = false) {
                FeatureSetupDialog(
                    spec = SetupStepSpec(
                        id = "acc",
                        title = "Accessibility Service",
                        description = "Optional permission for gestures, app limits, and reply polish.",
                        accent = SetupAccent.CYAN_BLUE,
                        heroResId = R.drawable.setup_hero_privacy,
                        actionLabel = "Agree & Open Settings",
                    ),
                    onConfirm = { confirmed = true },
                    onDismiss = { dismissed = true },
                )
            }
        }
        composeRule.onNodeWithText("Accessibility Service").assertIsDisplayed()
        composeRule.onNodeWithText("Agree & Open Settings").performClick()
        assertTrue(confirmed)
        assertFalse(dismissed)
    }

    @Test
    fun lightThemeSetupCapturesReadableContrastAndDarkGlassHeroCard() {
        var hostView: View? = null
        composeRule.setContent {
            ZenithTheme(themeMode = ThemeMode.LIGHT, useDynamicColor = false) {
                hostView = LocalView.current
                SetupWalkthroughOverlay(
                    steps = listOf(
                        SetupStepSpec(
                            id = "home",
                            title = "Home,\nPerfected",
                            description = "Make Zenith your default home screen and keep all preferences intact.",
                            accent = SetupAccent.CYAN_BLUE,
                            heroResId = R.drawable.setup_hero_home,
                            isEnabled = true,
                            isProfileStep = true,
                        ),
                    ),
                    initialName = "Alex",
                    initialMonth = 5,
                    initialDay = 12,
                    initialBirthYear = 1995,
                    isUpgradeWalkthrough = true,
                    onSaveProfile = { _, _, _, _ -> },
                    onComplete = {},
                    onSkip = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Already Enabled").assertIsDisplayed()
        captureView(hostView, "18_setup_walkthrough_light_home")
    }

    @OptIn(ExperimentalSharedTransitionApi::class)
    @Test
    fun nowPlayingSharedOverlayExpandsAndCollapsesDirectly() {
        var expanded by mutableStateOf(false)
        val media = MediaPlaybackState(
            packageName = "com.spotify.music",
            title = "Night Drive",
            artist = "Zenith Radio",
            isPlaying = true,
            durationMs = 180_000L,
            positionMs = 45_000L,
        )
        composeRule.setContent {
            ZenithTheme(themeMode = ThemeMode.DARK, useDynamicColor = false) {
                SharedTransitionLayout(modifier = Modifier.fillMaxSize()) {
                    NowPlayingSharedOverlayPill(
                        media = media,
                        expanded = expanded,
                        liquidGlassEnabled = true,
                        onExpandedChange = { expanded = it },
                        onOpenMediaApp = {},
                        onPrevious = {},
                        onTogglePlayPause = {},
                        onNext = {},
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Night Drive").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Expand player").performClick()
        composeRule.waitForIdle()
        assertTrue(expanded)
        composeRule.onNodeWithContentDescription("Collapse player").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertFalse(expanded)
    }
}
