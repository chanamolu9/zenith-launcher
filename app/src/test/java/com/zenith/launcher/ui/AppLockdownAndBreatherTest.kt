package com.zenith.launcher.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.zenith.launcher.model.AppInfo
import com.zenith.launcher.model.ThemeMode
import com.zenith.launcher.ui.home.SocialBreathPauseDialog
import com.zenith.launcher.ui.home.TimeLimitReachedDialog
import com.zenith.launcher.ui.theme.ZenithTheme
import com.zenith.launcher.util.SocialMediaTimerEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w412dp-h915dp-xxhdpi")
class AppLockdownAndBreatherTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val instagram = AppInfo(
        packageName = "com.instagram.android",
        activityName = "com.instagram.mainactivity.MainActivity",
        originalLabel = "Instagram",
    )

    @Test
    fun extractPackageNameHandlesPersonalAndWorkKeys() {
        assertEquals(
            "com.instagram.android",
            SocialMediaTimerEngine.extractPackageName("com.instagram.android/com.instagram.Main"),
        )
        assertEquals(
            "com.microsoft.teams",
            SocialMediaTimerEngine.extractPackageName("work:10/com.microsoft.teams/com.microsoft.Teams"),
        )
        assertEquals("", SocialMediaTimerEngine.extractPackageName("   "))
    }

    @Test
    fun hiddenAppsAlwaysSuppressNotificationsEvenWhenTimerIsOff() {
        val suppressed = SocialMediaTimerEngine.resolveSuppressedNotificationPackages(
            hiddenKeys = setOf("com.snapchat.android/Main", "work:10/com.secret.app/Main"),
            dailyUsedSeconds = 0L,
            dailyCapMinutes = 0,
            monitoredPackages = emptySet(),
            socialTimerEnabled = false,
        )
        assertTrue("com.snapchat.android" in suppressed)
        assertTrue("com.secret.app" in suppressed)
        assertFalse("com.instagram.android" in suppressed)
    }

    @Test
    fun cappedOutMonitoredAppsBlockLaunchAndNotifications() {
        val custom = setOf("com.instagram.android", "com.example.game")
        assertFalse(
            SocialMediaTimerEngine.isAppBlockedByDailyCap(
                packageName = "com.example.game",
                dailyUsedSeconds = 1799L,
                dailyCapMinutes = 30,
                customPackages = custom,
            ),
        )
        assertTrue(
            SocialMediaTimerEngine.isAppBlockedByDailyCap(
                packageName = "com.example.game",
                dailyUsedSeconds = 1800L,
                dailyCapMinutes = 30,
                customPackages = custom,
            ),
        )
        val suppressed = SocialMediaTimerEngine.resolveSuppressedNotificationPackages(
            hiddenKeys = emptySet(),
            dailyUsedSeconds = 1800L,
            dailyCapMinutes = 30,
            monitoredPackages = custom,
            socialTimerEnabled = true,
        )
        assertTrue("com.instagram.android" in suppressed)
        assertTrue("com.example.game" in suppressed)
        assertFalse("com.android.dialer" in suppressed)
    }

    @Test
    fun clockRollbackCannotResetDailyUsageAndNoticeRespectsCooldown() {
        assertFalse(SocialMediaTimerEngine.shouldResetUsageForNewDay(currentDayStamp = 2026350, storedDayStamp = 2026359))
        assertFalse(SocialMediaTimerEngine.shouldResetUsageForNewDay(currentDayStamp = 2026359, storedDayStamp = 2026359))
        assertTrue(SocialMediaTimerEngine.shouldResetUsageForNewDay(currentDayStamp = 2026360, storedDayStamp = 2026359))

        assertTrue(SocialMediaTimerEngine.shouldSendLockoutNotice(nowMs = 10_000L, lastNoticeMs = 0L))
        assertFalse(SocialMediaTimerEngine.shouldSendLockoutNotice(nowMs = 20_000L, lastNoticeMs = 10_000L))
        assertTrue(SocialMediaTimerEngine.shouldSendLockoutNotice(nowMs = 45_000L, lastNoticeMs = 10_000L))
    }

    @Test
    fun criticalAppsAreNeverBlockedOrSuppressedEvenInCorruptedConfig() {
        val dynamicProtected = setOf("com.oem.customdialer", "com.oem.alarmclock")
        assertTrue(SocialMediaTimerEngine.isCriticalPackage("com.android.phone"))
        assertTrue(SocialMediaTimerEngine.isCriticalPackage("com.oem.customdialer", dynamicProtected))
        assertFalse(
            SocialMediaTimerEngine.isAppBlockedByDailyCap(
                packageName = "com.android.dialer",
                dailyUsedSeconds = 9999L,
                dailyCapMinutes = 10,
                customPackages = setOf("com.android.dialer", "com.instagram.android"),
                protectedPackages = dynamicProtected,
            ),
        )
        val suppressed = SocialMediaTimerEngine.resolveSuppressedNotificationPackages(
            hiddenKeys = setOf("com.android.phone/Main", "com.oem.alarmclock/Main", "com.instagram.android/Main"),
            dailyUsedSeconds = 9999L,
            dailyCapMinutes = 10,
            monitoredPackages = setOf("com.google.android.dialer", "com.oem.customdialer", "com.instagram.android"),
            protectedPackages = dynamicProtected,
        )
        assertFalse("com.android.phone" in suppressed)
        assertFalse("com.google.android.dialer" in suppressed)
        assertFalse("com.oem.customdialer" in suppressed)
        assertFalse("com.oem.alarmclock" in suppressed)
        assertTrue("com.instagram.android" in suppressed)
    }

    @Test
    fun timeLimitReachedDialogClickThroughWorksAndDismisses() {
        var show by mutableStateOf(true)
        var openedSettings = false
        composeRule.setContent {
            ZenithTheme(themeMode = ThemeMode.DARK, useDynamicColor = false) {
                if (show) {
                    TimeLimitReachedDialog(
                        app = instagram,
                        dailyUsageMinutes = 60,
                        dailyCapMinutes = 60,
                        liquidGlassEnabled = true,
                        onOpenSettings = {
                            openedSettings = true
                            show = false
                        },
                        onDismiss = { show = false },
                    )
                }
            }
        }
        composeRule.onNodeWithText("Time Limit Reached").assertIsDisplayed()
        composeRule.onNodeWithText("Daily limit: 60m of 60m used").assertIsDisplayed()
        composeRule.onNodeWithText("Adjust Limit").performClick()
        composeRule.waitForIdle()
        assertTrue(openedSettings)
        assertFalse(show)
    }

    @Test
    fun breathPauseDialogGatesLaunchUntilCountdownCompletes() {
        composeRule.mainClock.autoAdvance = false
        var continued = false
        var cancelled = false
        composeRule.setContent {
            ZenithTheme(themeMode = ThemeMode.DARK, useDynamicColor = false) {
                SocialBreathPauseDialog(
                    app = instagram,
                    dailyUsageMinutes = 12,
                    dailyCapMinutes = 60,
                    liquidGlassEnabled = true,
                    onContinueToApp = { continued = true },
                    onCancel = { cancelled = true },
                )
            }
        }
        composeRule.mainClock.advanceTimeBy(100L)
        composeRule.onNodeWithText("Take a Breath").assertIsDisplayed()
        composeRule.onNodeWithText("Wait (5s)").assertIsNotEnabled()

        composeRule.mainClock.advanceTimeBy(5_200L)
        composeRule.onNodeWithText("Open Instagram").assertIsEnabled().performClick()
        assertTrue(continued)
        assertFalse(cancelled)
    }
}
