package com.zenith.launcher.util

import com.zenith.launcher.model.AppInfo
import com.zenith.launcher.service.ScheduledRebootManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class VoiceAndTimersTest {

    private val sampleApps = listOf(
        AppInfo("com.whatsapp", "Main", "WhatsApp"),
        AppInfo("com.android.chrome", "Main", "Chrome"),
        AppInfo("com.google.android.gm", "Main", "Gmail"),
        AppInfo("com.spotify.music", "Main", "Spotify"),
        AppInfo("com.instagram.android", "Main", "Instagram"),
    )

    @Test
    fun `voice router opens installed apps from explicit and direct speech`() {
        val openCmd = VoiceCommandRouter.route("open WhatsApp", sampleApps)
        assertEquals(VoiceCommand.OpenApp(sampleApps[0]), openCmd)

        val directCmd = VoiceCommandRouter.route("Chrome", sampleApps)
        assertEquals(VoiceCommand.OpenApp(sampleApps[1]), directCmd)

        val fuzzyOpen = VoiceCommandRouter.route("launch Spot", sampleApps)
        assertEquals(VoiceCommand.OpenApp(sampleApps[3]), fuzzyOpen)
    }

    @Test
    fun `voice router routes songs, videos, maps, and web searches cleanly`() {
        assertEquals(
            VoiceCommand.PlayMusic("Blinding Lights"),
            VoiceCommandRouter.route("play song Blinding Lights", sampleApps),
        )
        assertEquals(
            VoiceCommand.PlayMusic("lo-fi hip hop"),
            VoiceCommandRouter.route("play lo-fi hip hop", sampleApps),
        )
        assertEquals(
            VoiceCommand.PlayVideo("Interstellar trailer"),
            VoiceCommandRouter.route("watch Interstellar trailer", sampleApps),
        )
        assertEquals(
            VoiceCommand.PlayVideo("pasta recipe"),
            VoiceCommandRouter.route("YouTube pasta recipe", sampleApps),
        )
        assertEquals(
            VoiceCommand.OpenMaps("Atlanta Airport", navigate = true),
            VoiceCommandRouter.route("navigate to Atlanta Airport", sampleApps),
        )
        assertEquals(
            VoiceCommand.OpenMaps("Starbucks", navigate = false),
            VoiceCommandRouter.route("maps Starbucks", sampleApps),
        )
        assertEquals(
            VoiceCommand.WebSearch("weather tomorrow"),
            VoiceCommandRouter.route("search for weather tomorrow", sampleApps),
        )
        assertEquals(
            VoiceCommand.PopulateSearch("25 * 4"),
            VoiceCommandRouter.route("25 * 4", sampleApps),
        )
    }

    @Test
    fun `scheduled reboot computes next future trigger same-day and next-day`() {
        val utc = TimeZone.getTimeZone("UTC")
        val morning = Calendar.getInstance(utc).apply {
            set(2026, Calendar.DECEMBER, 24, 10, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        // 15:30 is later today
        val sameDayTrigger = ScheduledRebootManager.computeNextTriggerMillis(15, 30, morning, utc)
        val sameDayCal = Calendar.getInstance(utc).apply { timeInMillis = sameDayTrigger }
        assertEquals(24, sameDayCal.get(Calendar.DAY_OF_MONTH))
        assertEquals(15, sameDayCal.get(Calendar.HOUR_OF_DAY))
        assertEquals(30, sameDayCal.get(Calendar.MINUTE))

        // 03:00 already passed today -> rolls over to Dec 25
        val nextDayTrigger = ScheduledRebootManager.computeNextTriggerMillis(3, 0, morning, utc)
        val nextDayCal = Calendar.getInstance(utc).apply { timeInMillis = nextDayTrigger }
        assertEquals(25, nextDayCal.get(Calendar.DAY_OF_MONTH))
        assertEquals(3, nextDayCal.get(Calendar.HOUR_OF_DAY))
        assertEquals(0, nextDayCal.get(Calendar.MINUTE))

        assertEquals("3:00 AM", ScheduledRebootManager.formatScheduleTime(3, 0, use24Hour = false))
        assertEquals("03:00", ScheduledRebootManager.formatScheduleTime(3, 0, use24Hour = true))
        assertEquals("11:45 PM", ScheduledRebootManager.formatScheduleTime(23, 45, use24Hour = false))
    }

    @Test
    fun `social media timer engine detects social apps, supports custom overrides, and ignores overlays`() {
        assertTrue(SocialMediaTimerEngine.isDefaultSocialMediaApp("com.instagram.android"))
        assertTrue(SocialMediaTimerEngine.isDefaultSocialMediaApp("com.zhiliaoapp.musically"))
        assertTrue(SocialMediaTimerEngine.isDefaultSocialMediaApp("com.google.android.youtube"))
        assertFalse(SocialMediaTimerEngine.isDefaultSocialMediaApp("com.google.android.gm"))

        // Auto-detect mode when custom set is empty
        assertTrue(SocialMediaTimerEngine.isMonitoredApp("com.instagram.android", emptySet()))
        assertFalse(SocialMediaTimerEngine.isMonitoredApp("com.android.chrome", emptySet()))

        // Custom selection overrides default list
        val custom = setOf("com.instagram.android", "com.android.chrome")
        assertTrue(SocialMediaTimerEngine.isMonitoredApp("com.android.chrome", custom))
        assertFalse(SocialMediaTimerEngine.isMonitoredApp("com.reddit.frontpage", custom))

        // System UI & keyboards do not interrupt active viewing timers
        assertTrue(SocialMediaTimerEngine.isTransientOverlayPackage("com.android.systemui"))
        assertTrue(SocialMediaTimerEngine.isTransientOverlayPackage("com.google.android.inputmethod.latin"))
        assertFalse(SocialMediaTimerEngine.isTransientOverlayPackage("com.instagram.android"))

        assertEquals("15 min", SocialMediaTimerEngine.formatLimitLabel(15))
        assertEquals("1 hr", SocialMediaTimerEngine.formatLimitLabel(60))
        assertEquals("1 hr 30 min", SocialMediaTimerEngine.formatLimitLabel(90))
    }

    @Test
    fun `all five app label font sizes scale monotonically while keeping grid row height bounded`() {
        val entries = com.zenith.launcher.model.AppLabelFontSize.entries
        assertEquals(5, entries.size)
        // Font sizes strictly increase from Extra Small -> Extra Large
        for (i in 0 until entries.lastIndex) {
            assertTrue(entries[i].compactGridSp < entries[i + 1].compactGridSp)
            assertTrue(entries[i].regularGridSp < entries[i + 1].regularGridSp)
            assertTrue(entries[i].listSp < entries[i + 1].listSp)
            assertTrue(entries[i].drawerSp < entries[i + 1].drawerSp)
        }
        // Compensated icon + spacer + label height stays <= 64dp on compact 4/5-col grids so 6 Home rows & 7 Secondary rows never clip
        entries.forEach { tier ->
            val cellHeight = tier.gridIconSizeDp(compact = true) +
                tier.spacerDp +
                tier.gridLineHeightSp(compact = true) +
                2f
            assertTrue("Cell height $cellHeight exceeded 64dp for ${tier.label}", cellHeight <= 64.0f)

            val frequentHeight = tier.frequentIconSizeDp(compact = false) +
                2f +
                tier.frequentLineHeightSp(compact = false) +
                2f
            assertTrue("Frequent dock height $frequentHeight exceeded 57dp for ${tier.label}", frequentHeight <= 57.0f)
        }
    }

    @Test
    fun `adaptive grid metrics fit every row count and font size inside available viewport without clipping`() {
        val fontSizes = com.zenith.launcher.model.AppLabelFontSize.entries
        // Typical Home grid viewport (470dp) for 4..8 rows
        for (rows in 4..8) {
            for (font in fontSizes) {
                val m = com.zenith.launcher.model.computeAdaptiveGridMetrics(
                    availableHeightDp = 470f,
                    targetRows = rows,
                    compact = true,
                    labelFontSize = font,
                    preferredGapDp = 5f,
                )
                val totalHeight = rows * m.cellHeightDp + (rows - 1) * m.verticalGapDp
                assertTrue(
                    "Home $rows rows with ${font.label} overflowed 470dp (was $totalHeight)",
                    totalHeight <= 466f,
                )
            }
        }
        // Typical Secondary page grid viewport (560dp) for 5..9 rows
        for (rows in 5..9) {
            for (font in fontSizes) {
                val m = com.zenith.launcher.model.computeAdaptiveGridMetrics(
                    availableHeightDp = 560f,
                    targetRows = rows,
                    compact = true,
                    labelFontSize = font,
                    preferredGapDp = 6f,
                )
                val totalHeight = rows * m.cellHeightDp + (rows - 1) * m.verticalGapDp
                assertTrue(
                    "Secondary $rows rows with ${font.label} overflowed 560dp (was $totalHeight)",
                    totalHeight <= 556f,
                )
            }
        }
    }

    @Test
    fun `projector respects custom homeGridRows and secondaryGridRows page capacities`() {
        val apps = (1..50).map { i -> AppInfo("com.app.$i", "Main", "App $i") }
        val settings = com.zenith.launcher.model.LauncherSettings(
            homeGridColumns = 4,
            homeGridRows = 5, // max 20 items on Home
            secondaryGridRows = 6, // 24 items per secondary page
            favoriteKeys = apps.take(22).map { it.componentKey }, // 22 pinned -> 20 on Home, 2 spill to Page 2
        )

        val projected = LauncherStateProjector.project(apps, settings, searchQuery = "")
        assertEquals(20, projected.homePageItems.size)
        // Remaining 30 items (2 home overflow + 28 unpinned) chunked by 24 -> 24 and 6
        assertEquals(2, projected.secondaryPages.size)
        assertEquals(24, projected.secondaryPages[0].size)
        assertEquals(6, projected.secondaryPages[1].size)
    }
}
