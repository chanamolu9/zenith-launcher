package com.zenith.launcher.util

import com.zenith.launcher.data.LauncherBackupCodec
import com.zenith.launcher.data.OpenMeteoParser
import com.zenith.launcher.model.AppFolder
import com.zenith.launcher.model.AppInfo
import com.zenith.launcher.model.ClockStyle
import com.zenith.launcher.model.FocusMode
import com.zenith.launcher.model.GlassIconStyle
import com.zenith.launcher.model.LauncherSettings
import com.zenith.launcher.model.QuickNote
import com.zenith.launcher.model.ThemeMode
import com.zenith.launcher.model.WeatherCondition
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ZenithV2FeaturesTest {

    @Test
    fun `parses extended Open-Meteo current hourly and 5-day daily forecast`() {
        val sampleJson = """
            {
              "current": {
                "time": "2026-12-24T14:00",
                "temperature_2m": 5.2,
                "relative_humidity_2m": 82,
                "apparent_temperature": 2.8,
                "weather_code": 61,
                "is_day": 1,
                "wind_speed_10m": 16.5
              },
              "hourly": {
                "time": [
                  "2026-12-24T13:00",
                  "2026-12-24T14:00",
                  "2026-12-24T15:00",
                  "2026-12-24T16:00"
                ],
                "temperature_2m": [4.9, 5.2, 5.8, 4.1],
                "weather_code": [3, 61, 61, 2],
                "is_day": [1, 1, 1, 1]
              },
              "daily": {
                "time": ["2026-12-24", "2026-12-25", "2026-12-26"],
                "weather_code": [61, 71, 0],
                "temperature_2m_max": [7.5, 2.0, 6.0],
                "temperature_2m_min": [1.5, -2.5, 0.5],
                "sunrise": ["2026-12-24T07:45", "2026-12-25T07:46", "2026-12-26T07:46"],
                "sunset": ["2026-12-24T16:32", "2026-12-25T16:33", "2026-12-26T16:34"]
              }
            }
        """.trimIndent()

        val forecast = OpenMeteoParser.parseForecast(sampleJson)
        assertNotNull(forecast)
        assertEquals(5.2, forecast!!.current.temperatureC, 0.01)
        assertEquals(82, forecast.current.humidityPercent)
        assertEquals(2.8, forecast.current.apparentTempC!!, 0.01)
        assertEquals("7:45 AM", forecast.sunriseLabel)
        assertEquals("4:32 PM", forecast.sunsetLabel)
        assertEquals(7.5, forecast.todayHighC!!, 0.01)
        assertEquals(1.5, forecast.todayLowC!!, 0.01)

        // Hourly should start at 14:00 ("Now") and skip 13:00
        assertEquals(3, forecast.hourly.size)
        assertEquals("Now", forecast.hourly[0].hourLabel)
        assertEquals(WeatherCondition.RAIN, forecast.hourly[0].condition)
        assertEquals("3p", forecast.hourly[1].hourLabel)

        // Daily outlook
        assertEquals(3, forecast.daily.size)
        assertEquals("Today", forecast.daily[0].dayLabel)
        assertEquals(WeatherCondition.SNOW, forecast.daily[1].condition)
        assertEquals(WeatherCondition.CLEAR_DAY, forecast.daily[2].condition)
    }

    @Test
    fun `focus mode mutes distracting categories on home but keeps them searchable`() {
        val apps = listOf(
            AppInfo("com.google.android.gm", "Main", "Gmail"),
            AppInfo("com.instagram.android", "Main", "Instagram"),
            AppInfo("com.spotify.music", "Main", "Spotify"),
            AppInfo("com.chase.sig.android", "Main", "Chase"),
        )
        val settings = LauncherSettings(
            activeFocusMode = FocusMode.WORK,
            favoriteKeys = apps.map { it.componentKey },
        )

        val homeProjected = LauncherStateProjector.project(apps, settings, searchQuery = "")
        // Work Focus hides Social (Instagram) and Media (Spotify)
        assertEquals(2, homeProjected.focusHiddenCount)
        val homeLabels = homeProjected.favoriteApps.map { it.displayLabel }
        assertTrue("Gmail" in homeLabels)
        assertTrue("Chase" in homeLabels)
        assertTrue("Instagram" !in homeLabels)
        assertTrue("Spotify" !in homeLabels)

        // Explicit search in Drawer still locates muted apps for urgent access
        val searched = LauncherStateProjector.project(apps, settings, searchQuery = "inst")
        assertEquals(1, searched.drawerResults.size)
        assertEquals("Instagram", searched.drawerResults.first().app.displayLabel)
    }

    @Test
    fun `suggests smart folder name when grouping two related apps`() {
        val chase = AppInfo("com.chase.sig.android", "Main", "Chase")
        val bofa = AppInfo("com.infonow.bofa", "Main", "Bank of America")
        assertEquals("Banking", AppCategorizer.suggestNameForPair(chase, bofa))
    }

    @Test
    fun `backup codec round-trips complete launcher settings and rejects invalid json`() {
        val original = LauncherSettings(
            themeMode = ThemeMode.DARK,
            glassIconStyle = GlassIconStyle.FROSTED_GLASS,
            tiltEffectsEnabled = false,
            clockStyle = ClockStyle.EDITORIAL,
            homeGridColumns = 5,
            homeGridRows = 5,
            secondaryGridRows = 8,
            appLabelFontSize = com.zenith.launcher.model.AppLabelFontSize.EXTRA_LARGE,
            activeFocusMode = FocusMode.WORK,
            showNotificationPreviews = false,
            showVoiceMicOnDock = false,
            controlCenterEnabled = false,
            customAppSwitcherEnabled = false,
            gestureHapticsEnabled = false,
            dailyRebootEnabled = true,
            dailyRebootHour = 4,
            dailyRebootMinute = 30,
            socialTimerEnabled = true,
            socialTimerLimitMinutes = 20,
            socialTimerPackages = setOf("com.instagram.android", "com.google.android.youtube"),
            contactBirthdaysEnabled = true,
            birthdayWishHour = 8,
            birthdayWishMinute = 15,
            contactBirthdayWishTimes = mapOf("c42" to "0:0"),
            ownerBirthdayMonth = 12,
            ownerBirthdayDay = 25,
            ownerName = "Alex",
            autoCheckUpdates = false,
            favoriteKeys = listOf("com.a/Main", "com.b/Main"),
            launchCounts = mapOf("com.a/Main" to 12, "com.b/Main" to 5),
            hiddenKeys = setOf("com.hidden/Main"),
            customLabels = mapOf("com.a/Main" to "Work \"Mail\""),
            homeOrderKeys = listOf("folder:f1", "app:com.a/Main"),
            secondaryOrderKeys = listOf("app:com.c/Main"),
            folders = listOf(
                AppFolder(id = "f1", name = "Banking & Finance", appKeys = listOf("com.chase/Main", "com.bofa/Main"), onHomePage = true),
            ),
            quickNotes = listOf(
                QuickNote(id = "n1", text = "Ship v2.0.0\nTest on phone", completed = true, createdAtMillis = 123456L),
            ),
        )

        val json = LauncherBackupCodec.exportToJson(original)
        val restored = LauncherBackupCodec.importFromJson(json)
        assertNotNull(restored)
        assertEquals(original, restored)

        assertNull(LauncherBackupCodec.importFromJson("{ \"unrelated\": true }"))
        assertNull(LauncherBackupCodec.importFromJson("not valid json"))
    }

    @Test
    fun `projects most frequently used apps ranked by launch count with recency tiebreak and backfill`() {
        val apps = listOf(
            AppInfo("com.maps", "Main", "Maps"),
            AppInfo("com.chrome", "Main", "Chrome"),
            AppInfo("com.whatsapp", "Main", "WhatsApp"),
            AppInfo("com.gmail", "Main", "Gmail"),
            AppInfo("com.spotify", "Main", "Spotify"),
            AppInfo("com.phone", "Main", "Phone"),
        )
        val settings = LauncherSettings(
            homeGridColumns = 4,
            favoriteKeys = listOf("com.phone/Main", "com.maps/Main"),
            recentKeys = listOf("com.chrome/Main", "com.gmail/Main"),
            launchCounts = mapOf(
                "com.whatsapp/Main" to 15,
                "com.gmail/Main" to 6,
                "com.chrome/Main" to 6,
            ),
        )

        val projected = LauncherStateProjector.project(apps, settings, searchQuery = "")
        // WhatsApp (15), Chrome (6, more recent than Gmail), Gmail (6), Phone (backfilled from favorites)
        assertEquals(
            listOf("WhatsApp", "Chrome", "Gmail", "Phone"),
            projected.frequentApps.map { it.displayLabel },
        )

        // Under Work Focus, Social (WhatsApp) is muted from the frequent section too
        val workProjected = LauncherStateProjector.project(
            apps,
            settings.copy(activeFocusMode = FocusMode.WORK),
            searchQuery = "",
        )
        assertTrue("WhatsApp" !in workProjected.frequentApps.map { it.displayLabel })
        assertEquals("Chrome", workProjected.frequentApps.first().displayLabel)
    }
}
