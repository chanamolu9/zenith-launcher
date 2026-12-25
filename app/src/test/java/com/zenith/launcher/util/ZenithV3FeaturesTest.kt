package com.zenith.launcher.util

import com.zenith.launcher.data.LauncherBackupCodec
import com.zenith.launcher.model.AppIconShape
import com.zenith.launcher.model.AppInfo
import com.zenith.launcher.model.FocusMode
import com.zenith.launcher.model.LauncherSettings
import com.zenith.launcher.model.QuickNote
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import java.util.Calendar
import java.util.TimeZone

class ZenithV3FeaturesTest {

    @Test
    fun `spotlight evaluates tip percentage currency notes and settings shortcuts`() {
        val tip = SpotlightEngine.evaluate("tip 20% on 80")
        assertNotNull(tip)
        assertEquals(SpotlightKind.TIP, tip!!.kind)
        assertEquals("96", tip.copyText)

        val pct = SpotlightEngine.evaluate("15% of 200")
        assertNotNull(pct)
        assertEquals(SpotlightKind.PERCENTAGE, pct!!.kind)
        assertEquals("30", pct.copyText)

        val fx = SpotlightEngine.evaluate("100 usd to eur")
        assertNotNull(fx)
        assertEquals(SpotlightKind.CURRENCY, fx!!.kind)

        val notes = listOf(
            QuickNote(id = "1", text = "Buy oat milk", completed = false, pinned = true),
            QuickNote(id = "2", text = "Call dentist", completed = false, pinned = false),
        )
        val foundNotes = SpotlightEngine.searchNotes("milk", notes)
        assertEquals(1, foundNotes.size)
        assertEquals("1", foundNotes.first().id)

        val foundSettings = SpotlightEngine.searchSettings("hydration")
        assertTrue(foundSettings.any { it.submenuKey == "HYDRATION_HEALTH" })

        val assistantSettings = SpotlightEngine.searchSettings("grammar")
        assertTrue(assistantSettings.any { it.submenuKey == "REPLY_ASSISTANT" })
    }

    @Test
    fun `auto focus scheduler handles weekday work hours overnight wind-down and weekends`() {
        val tz = TimeZone.getTimeZone("UTC")
        val settings = LauncherSettings(
            autoFocusScheduleEnabled = true,
            workFocusStartHour = 9,
            workFocusEndHour = 17,
            windDownStartHour = 22,
            windDownEndHour = 7,
        )

        // Wednesday 11:00 UTC -> WORK
        val wedWork = Calendar.getInstance(tz).apply {
            set(2026, Calendar.JULY, 1, 11, 0, 0)
        }.timeInMillis
        assertEquals(FocusMode.WORK, AutoFocusScheduler.scheduledModeFor(settings, wedWork, tz))

        // Wednesday 23:30 UTC -> WIND_DOWN
        val wedNight = Calendar.getInstance(tz).apply {
            set(2026, Calendar.JULY, 1, 23, 30, 0)
        }.timeInMillis
        assertEquals(FocusMode.WIND_DOWN, AutoFocusScheduler.scheduledModeFor(settings, wedNight, tz))

        // Thursday 03:00 UTC -> still WIND_DOWN (overnight wrap-around!)
        val thuEarly = Calendar.getInstance(tz).apply {
            set(2026, Calendar.JULY, 2, 3, 0, 0)
        }.timeInMillis
        assertEquals(FocusMode.WIND_DOWN, AutoFocusScheduler.scheduledModeFor(settings, thuEarly, tz))

        // Saturday 11:00 UTC -> STANDARD (weekends don't trigger Work mode)
        val satMorning = Calendar.getInstance(tz).apply {
            set(2026, Calendar.JULY, 4, 11, 0, 0)
        }.timeInMillis
        assertEquals(FocusMode.STANDARD, AutoFocusScheduler.scheduledModeFor(settings, satMorning, tz))
    }

    @Test
    fun `work profile apps get distinct componentKey and respect showWorkProfileApps toggle`() {
        val personalTeams = AppInfo(
            packageName = "com.microsoft.teams",
            activityName = ".MainActivity",
            originalLabel = "Teams",
            isWorkProfile = false,
            userSerialNumber = 0L,
        )
        val workTeams = AppInfo(
            packageName = "com.microsoft.teams",
            activityName = ".MainActivity",
            originalLabel = "Teams",
            isWorkProfile = true,
            userSerialNumber = 10L,
        )
        assertTrue(personalTeams.componentKey != workTeams.componentKey)
        assertTrue(workTeams.componentKey.startsWith("work:10/"))

        val withWork = LauncherStateProjector.project(
            rawApps = listOf(personalTeams, workTeams),
            settings = LauncherSettings(showWorkProfileApps = true),
            searchQuery = "",
        )
        assertTrue(withWork.hasWorkProfileApps)
        assertEquals(2, withWork.visibleApps.size)

        val withoutWork = LauncherStateProjector.project(
            rawApps = listOf(personalTeams, workTeams),
            settings = LauncherSettings(showWorkProfileApps = false),
            searchQuery = "",
        )
        assertTrue(withoutWork.hasWorkProfileApps)
        assertEquals(1, withoutWork.visibleApps.size)
        assertFalse(withoutWork.visibleApps.first().isWorkProfile)
    }

    @Test
    fun `social media timer honors explicitlyEmpty list instead of silently re-enabling defaults`() {
        // Default behavior (explicitlyEmpty = false, custom = empty) -> monitors Instagram
        assertTrue(
            SocialMediaTimerEngine.isMonitoredApp(
                packageName = "com.instagram.android",
                customPackages = emptySet(),
                explicitlyEmpty = false,
            )
        )
        // User explicitly toggled all apps off -> does NOT silently re-monitor defaults!
        assertFalse(
            SocialMediaTimerEngine.isMonitoredApp(
                packageName = "com.instagram.android",
                customPackages = emptySet(),
                explicitlyEmpty = true,
            )
        )
    }

    @Test
    fun niagaraWaveFormsSmoothGaussianPeakAndAdaptsToKeyboardHeight() {
        val centerScale = ZenithUxMath.prominentWaveScale(distance = 0f, isCenter = true)
        val neighborScale = ZenithUxMath.prominentWaveScale(distance = 1f, isCenter = false)
        assertTrue("Center letter should be prominently larger", centerScale > neighborScale && centerScale >= 2.0f)

        val centerShift = ZenithUxMath.prominentWaveShiftPx(distance = 0f, maxShiftPx = 200f, isCenter = true)
        val neighborShift = ZenithUxMath.prominentWaveShiftPx(distance = 1f, maxShiftPx = 200f, isCenter = false)
        val farShift = ZenithUxMath.prominentWaveShiftPx(distance = 5f, maxShiftPx = 200f, isCenter = false)
        // True Niagara arc: active letter peaks farthest left, neighbors taper smoothly back toward edge
        assertTrue("Center shift ($centerShift) must peak farthest left than neighbor ($neighborShift)", abs(centerShift) > abs(neighborShift))
        assertTrue("Wave should decay cleanly at distance", abs(farShift) < abs(neighborShift))

        // Compact keyboard height scales font down and increases display stride so labels never collide
        val normalFont = ZenithUxMath.niagaraLetterFontSp(availableHeightDp = 620f, sectionCount = 24)
        val imeFont = ZenithUxMath.niagaraLetterFontSp(availableHeightDp = 220f, sectionCount = 24)
        assertTrue("Keyboard font ($imeFont) should be smaller than normal ($normalFont)", imeFont < normalFont)
        assertEquals(1, ZenithUxMath.niagaraDisplayStep(availableHeightDp = 620f, sectionCount = 24))
        assertTrue(ZenithUxMath.niagaraDisplayStep(availableHeightDp = 220f, sectionCount = 24) >= 2)
    }

    @Test
    fun `backup codec v3 preserves new studio biometric focus and work profile settings`() {
        val original = LauncherSettings(
            glassFrostLevel = 1.25f,
            dynamicSkyAccent = false,
            appIconShape = AppIconShape.SQUIRCLE,
            iconPackPackage = "com.example.iconpack",
            showUnreadBadgeCount = true,
            showSmartGlassCard = false,
            showWorkProfileApps = false,
            onboardingCompleted = true,
            showHydrationHomeCard = false,
            lockedAppPackages = setOf("com.whatsapp/.Home"),
            lockHiddenVault = true,
            autoFocusScheduleEnabled = true,
            workFocusStartHour = 8,
            workFocusEndHour = 18,
            socialTimerDailyCapMinutes = 90,
            socialTimerBreathPauseEnabled = true,
            socialTimerExplicitlyEmpty = true,
            birthdayDefaultChannel = "com.whatsapp",
            contactBirthdayChannels = mapOf("c42" to "org.telegram.messenger"),
            quickNotes = listOf(
                QuickNote(id = "n1", text = "Ship v3.0.0", completed = false, createdAtMillis = 123456L, pinned = true)
            ),
        )
        val json = LauncherBackupCodec.exportToJson(original)
        val restored = LauncherBackupCodec.importFromJson(json)
        assertNotNull(restored)
        assertEquals(1.25f, restored!!.glassFrostLevel, 0.001f)
        assertFalse(restored.dynamicSkyAccent)
        assertEquals(AppIconShape.SQUIRCLE, restored.appIconShape)
        assertEquals("com.example.iconpack", restored.iconPackPackage)
        assertTrue(restored.showUnreadBadgeCount)
        assertFalse(restored.showSmartGlassCard)
        assertFalse(restored.showWorkProfileApps)
        assertTrue(restored.onboardingCompleted)
        assertFalse(restored.showHydrationHomeCard)
        assertEquals(setOf("com.whatsapp/.Home"), restored.lockedAppPackages)
        assertTrue(restored.lockHiddenVault)
        assertTrue(restored.autoFocusScheduleEnabled)
        assertEquals(8, restored.workFocusStartHour)
        assertEquals(18, restored.workFocusEndHour)
        assertEquals(90, restored.socialTimerDailyCapMinutes)
        assertTrue(restored.socialTimerBreathPauseEnabled)
        assertTrue(restored.socialTimerExplicitlyEmpty)
        assertEquals("com.whatsapp", restored.birthdayDefaultChannel)
        assertEquals(mapOf("c42" to "org.telegram.messenger"), restored.contactBirthdayChannels)
        assertTrue(restored.quickNotes.first().pinned)
    }
}
