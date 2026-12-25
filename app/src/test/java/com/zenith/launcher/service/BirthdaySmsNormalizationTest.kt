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
}
