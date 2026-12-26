package com.zenith.launcher.service

import org.junit.Assert.assertEquals
import org.junit.Test

class BirthdaySmsNormalizationTest {

    @Test
    fun `normalizes contact phone numbers before sending birthday SMS`() {
        assertEquals("5551234567", BirthdayReminderManager.normalizePhoneNumber("(555) 123-4567"))
        assertEquals("+15551234567", BirthdayReminderManager.normalizePhoneNumber("+1 555-123-4567"))
        assertEquals("+919876543210", BirthdayReminderManager.normalizePhoneNumber(" +91 98765 43210 "))
        assertEquals("", BirthdayReminderManager.normalizePhoneNumber(""))
    }

    @Test
    fun `birthday snooze presets include 10 20 30 45 60 min and compute exact trigger times`() {
        assertEquals(listOf(10, 20, 30, 45, 60), BirthdayReminderManager.SNOOZE_PRESET_MINUTES)
        val base = 1_700_000_000_000L
        BirthdayReminderManager.SNOOZE_PRESET_MINUTES.forEach { mins ->
            assertEquals(
                base + mins * 60_000L,
                BirthdayReminderManager.computeSnoozeTriggerMillis(base, mins),
            )
        }
    }
}
