package com.zenith.launcher.util

import com.zenith.launcher.model.FocusMode
import com.zenith.launcher.model.LauncherSettings
import java.util.Calendar
import java.util.TimeZone

/**
 * Pure-Kotlin time-of-day scheduler for Automatic Focus Modes.
 * - Weekday work window (Mon–Fri) activates [FocusMode.WORK]
 * - Evening/overnight wind-down window activates [FocusMode.WIND_DOWN]
 * - Outside both windows returns [FocusMode.STANDARD]
 * Supports overnight wrap-around windows (e.g., 22:00 → 07:00).
 */
object AutoFocusScheduler {

    fun scheduledModeFor(
        settings: LauncherSettings,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
    ): FocusMode? {
        if (!settings.autoFocusScheduleEnabled) return null
        val cal = Calendar.getInstance(timeZone).apply { timeInMillis = nowMillis }
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        val dayOfWeek = cal.get(Calendar.DAY_OF_WEEK)
        val isWeekday = dayOfWeek in Calendar.MONDAY..Calendar.FRIDAY

        // Wind-Down takes priority at night
        if (isHourInWindow(hour, settings.windDownStartHour, settings.windDownEndHour)) {
            return FocusMode.WIND_DOWN
        }

        // Work Focus applies on weekdays during configured work hours
        if (isWeekday && isHourInWindow(hour, settings.workFocusStartHour, settings.workFocusEndHour)) {
            return FocusMode.WORK
        }

        return FocusMode.STANDARD
    }

    fun isHourInWindow(hour: Int, startHour: Int, endHour: Int): Boolean {
        val h = hour.coerceIn(0, 23)
        val s = startHour.coerceIn(0, 23)
        val e = endHour.coerceIn(0, 23)
        if (s == e) return false
        return if (s < e) {
            h in s until e
        } else {
            // Overnight wrap-around (e.g. 22 -> 7)
            h >= s || h < e
        }
    }

    fun formatWindow(startHour: Int, endHour: Int, use24Hour: Boolean): String {
        return "${formatHour(startHour, use24Hour)} – ${formatHour(endHour, use24Hour)}"
    }

    fun formatHour(hour: Int, use24Hour: Boolean): String {
        val h = hour.coerceIn(0, 23)
        if (use24Hour) return String.format(java.util.Locale.US, "%02d:00", h)
        val suffix = if (h < 12) "AM" else "PM"
        val h12 = when {
            h == 0 -> 12
            h > 12 -> h - 12
            else -> h
        }
        return "$h12 $suffix"
    }
}
