package com.zenith.launcher.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class BirthdayEngineTest {

    @Test
    fun `parses all common Android Contacts birthday date formats`() {
        assertEquals(BirthdayMonthDay(12, 25), BirthdayEngine.parseMonthDay("1994-12-25"))
        assertEquals(BirthdayMonthDay(12, 25), BirthdayEngine.parseMonthDay("--12-25"))
        assertEquals(BirthdayMonthDay(7, 4), BirthdayEngine.parseMonthDay("07/04/1990"))
        assertEquals(BirthdayMonthDay(3, 19), BirthdayEngine.parseMonthDay("1992/03/19"))
        assertEquals(BirthdayMonthDay(12, 25), BirthdayEngine.parseMonthDay("Dec 25, 1994"))
        assertEquals(BirthdayMonthDay(12, 25), BirthdayEngine.parseMonthDay("25 December"))
        assertEquals(BirthdayMonthDay(5, 9), BirthdayEngine.parseMonthDay("19880509"))
        assertNull(BirthdayEngine.parseMonthDay(""))
        assertNull(BirthdayEngine.parseMonthDay("not-a-date"))
        assertNull(BirthdayEngine.parseMonthDay("2026-02-31"))
    }

    @Test
    fun `owner birthday celebration triggers on first unlock at or after 00_00 AM and once per year`() {
        val utc = TimeZone.getTimeZone("UTC")

        // 23:59:59 the night before birthday -> must NOT trigger
        val beforeMidnight = Calendar.getInstance(utc).apply {
            set(2026, Calendar.DECEMBER, 24, 23, 59, 59)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        assertFalse(
            BirthdayEngine.shouldTriggerOwnerCelebration(
                ownerMonth = 12,
                ownerDay = 25,
                lastCelebratedYear = 2025,
                nowMillis = beforeMidnight,
                timeZone = utc,
            )
        )

        // 00:00:01 AM on birthday -> MUST trigger on first unlock!
        val justAfterMidnight = Calendar.getInstance(utc).apply {
            set(2026, Calendar.DECEMBER, 25, 0, 0, 1)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        assertTrue(
            BirthdayEngine.shouldTriggerOwnerCelebration(
                ownerMonth = 12,
                ownerDay = 25,
                lastCelebratedYear = 2025,
                nowMillis = justAfterMidnight,
                timeZone = utc,
            )
        )

        // Later same birthday after already celebrated in 2026 -> must NOT trigger again
        val afternoon = Calendar.getInstance(utc).apply {
            set(2026, Calendar.DECEMBER, 25, 14, 30, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        assertFalse(
            BirthdayEngine.shouldTriggerOwnerCelebration(
                ownerMonth = 12,
                ownerDay = 25,
                lastCelebratedYear = 2026,
                nowMillis = afternoon,
                timeZone = utc,
            )
        )

        // Leap-year Feb 29 owner celebrates on Feb 28 in non-leap year 2026
        val feb28 = Calendar.getInstance(utc).apply {
            set(2026, Calendar.FEBRUARY, 28, 7, 15, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        assertTrue(
            BirthdayEngine.shouldTriggerOwnerCelebration(
                ownerMonth = 2,
                ownerDay = 29,
                lastCelebratedYear = 2025,
                nowMillis = feb28,
                timeZone = utc,
            )
        )
    }

    @Test
    fun `contact wish scheduler targets today if time is still ahead and rolls to next year if passed`() {
        val utc = TimeZone.getTimeZone("UTC")
        val birthdayMorning = Calendar.getInstance(utc).apply {
            set(2026, Calendar.DECEMBER, 25, 8, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        // Wish time 10:30 AM is still ahead today -> schedules Dec 25, 2026 10:30
        val sameDayMs = BirthdayEngine.computeNextContactWishTriggerMillis(
            birthdayMonth = 12,
            birthdayDay = 25,
            hour = 10,
            minute = 30,
            nowMillis = birthdayMorning,
            timeZone = utc,
        )
        val sameDayCal = Calendar.getInstance(utc).apply { timeInMillis = sameDayMs }
        assertEquals(2026, sameDayCal.get(Calendar.YEAR))
        assertEquals(Calendar.DECEMBER, sameDayCal.get(Calendar.MONTH))
        assertEquals(25, sameDayCal.get(Calendar.DAY_OF_MONTH))
        assertEquals(10, sameDayCal.get(Calendar.HOUR_OF_DAY))
        assertEquals(30, sameDayCal.get(Calendar.MINUTE))

        // Wish time 7:00 AM already passed today -> schedules Dec 25, 2027 07:00
        val nextYearMs = BirthdayEngine.computeNextContactWishTriggerMillis(
            birthdayMonth = 12,
            birthdayDay = 25,
            hour = 7,
            minute = 0,
            nowMillis = birthdayMorning,
            timeZone = utc,
        )
        val nextYearCal = Calendar.getInstance(utc).apply { timeInMillis = nextYearMs }
        assertEquals(2027, nextYearCal.get(Calendar.YEAR))
        assertEquals(Calendar.DECEMBER, nextYearCal.get(Calendar.MONTH))
        assertEquals(25, nextYearCal.get(Calendar.DAY_OF_MONTH))
        assertEquals(7, nextYearCal.get(Calendar.HOUR_OF_DAY))
    }

    @Test
    fun `computes accurate days until birthday across year boundaries`() {
        val utc = TimeZone.getTimeZone("UTC")
        val dec25 = Calendar.getInstance(utc).apply {
            set(2026, Calendar.DECEMBER, 25, 9, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        assertEquals(0, BirthdayEngine.daysUntilBirthday(12, 25, dec25, utc))
        assertEquals(1, BirthdayEngine.daysUntilBirthday(12, 26, dec25, utc))
        assertEquals(7, BirthdayEngine.daysUntilBirthday(1, 1, dec25, utc))
    }

    @Test
    fun `auto-send evaluation respects scheduled time, phone number, birthday date, and once-per-year guard`() {
        val utc = TimeZone.getTimeZone("UTC")
        val dec25At0041 = Calendar.getInstance(utc).apply {
            set(2026, Calendar.DECEMBER, 25, 0, 41, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        // Scheduled for 12:00 AM on Dec 25, current time is 12:41 AM -> MUST auto-send!
        assertTrue(
            BirthdayEngine.shouldAutoSendNow(
                birthdayMonth = 12,
                birthdayDay = 25,
                phoneNumber = "+15551234567",
                lastSentYear = 2025,
                scheduledHour = 0,
                scheduledMinute = 0,
                nowMillis = dec25At0041,
                timeZone = utc,
            )
        )

        // Scheduled for 9:00 AM on Dec 25, current time is 12:41 AM -> too early, wait!
        assertFalse(
            BirthdayEngine.shouldAutoSendNow(
                birthdayMonth = 12,
                birthdayDay = 25,
                phoneNumber = "+15551234567",
                lastSentYear = 0,
                scheduledHour = 9,
                scheduledMinute = 0,
                nowMillis = dec25At0041,
                timeZone = utc,
            )
        )

        // Already sent in 2026 -> NEVER duplicate!
        assertFalse(
            BirthdayEngine.shouldAutoSendNow(
                birthdayMonth = 12,
                birthdayDay = 25,
                phoneNumber = "+15551234567",
                lastSentYear = 2026,
                scheduledHour = 0,
                scheduledMinute = 0,
                nowMillis = dec25At0041,
                timeZone = utc,
            )
        )

        // Missing phone number -> cannot auto-send SMS
        assertFalse(
            BirthdayEngine.shouldAutoSendNow(
                birthdayMonth = 12,
                birthdayDay = 25,
                phoneNumber = "   ",
                lastSentYear = 0,
                scheduledHour = 0,
                scheduledMinute = 0,
                nowMillis = dec25At0041,
                timeZone = utc,
            )
        )

        // Not their birthday today -> must NOT auto-send
        assertFalse(
            BirthdayEngine.shouldAutoSendNow(
                birthdayMonth = 12,
                birthdayDay = 26,
                phoneNumber = "+15551234567",
                lastSentYear = 0,
                scheduledHour = 0,
                scheduledMinute = 0,
                nowMillis = dec25At0041,
                timeZone = utc,
            )
        )
    }

    @Test
    fun `resolveWishMessage prefers trimmed custom message and falls back to default`() {
        assertEquals(
            "Happy Birthday Rashmita!",
            BirthdayEngine.resolveWishMessage("Rashmita Chanamolu", "  Happy Birthday Rashmita!  "),
        )
        assertEquals(
            BirthdayEngine.defaultBirthdayWishMessage("Rashmita Chanamolu"),
            BirthdayEngine.resolveWishMessage("Rashmita Chanamolu", "   "),
        )
    }

    @Test
    fun `filterUpcomingThisWeek includes only birthdays within the next 7 days`() {
        val contacts = listOf(
            ContactBirthday("1", "Today Friend", 12, 25, phoneNumber = "5551111", daysUntil = 0),
            ContactBirthday("2", "Tomorrow Friend", 12, 26, phoneNumber = "5552222", daysUntil = 1),
            ContactBirthday("3", "Next Week Boundary", 1, 1, phoneNumber = "5553333", daysUntil = 7),
            ContactBirthday("4", "Day Eight Friend", 1, 2, phoneNumber = "5554444", daysUntil = 8),
            ContactBirthday("5", "Far Away Friend", 12, 1, phoneNumber = "5555555", daysUntil = 341),
        )
        val thisWeek = BirthdayEngine.filterUpcomingThisWeek(contacts)
        assertEquals(listOf("1", "2", "3"), thisWeek.map { it.contactId })
    }

    @Test
    fun `shouldAutoSendForContact only sends when contact toggle is explicitly ON`() {
        val utc = TimeZone.getTimeZone("UTC")
        val dec25At0930 = Calendar.getInstance(utc).apply {
            set(2026, Calendar.DECEMBER, 25, 9, 30, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val contact = ContactBirthday("c1", "Rashmita", 12, 25, phoneNumber = "+15551234567", daysUntil = 0)

        // Toggle OFF -> MUST NOT send
        assertFalse(
            BirthdayEngine.shouldAutoSendForContact(
                contact = contact,
                enabledContactIds = emptySet(),
                globalEnabled = true,
                autoSendEnabled = true,
                lastSentYear = 0,
                scheduledHour = 9,
                scheduledMinute = 0,
                nowMillis = dec25At0930,
                timeZone = utc,
            ),
        )

        // Toggle ON & time reached -> MUST send
        assertTrue(
            BirthdayEngine.shouldAutoSendForContact(
                contact = contact,
                enabledContactIds = setOf("c1"),
                globalEnabled = true,
                autoSendEnabled = true,
                lastSentYear = 0,
                scheduledHour = 9,
                scheduledMinute = 0,
                nowMillis = dec25At0930,
                timeZone = utc,
            ),
        )

        // Toggle ON but scheduled time not yet reached -> MUST NOT send early
        assertFalse(
            BirthdayEngine.shouldAutoSendForContact(
                contact = contact,
                enabledContactIds = setOf("c1"),
                globalEnabled = true,
                autoSendEnabled = true,
                lastSentYear = 0,
                scheduledHour = 10,
                scheduledMinute = 0,
                nowMillis = dec25At0930,
                timeZone = utc,
            ),
        )
    }

    @Test
    fun `defaultBirthdayWishMessage rotates to a different draft every year for 12 consecutive years`() {
        val draftsByYear = (2026..2037).map { year ->
            BirthdayEngine.defaultBirthdayWishMessage(
                contactName = "Rashmita Chanamolu",
                year = year,
                contactKey = "contact_42",
            )
        }
        // Every single year in the 12-year cycle must be unique and address Rashmita by first name
        assertEquals(12, draftsByYear.distinct().size)
        assertTrue(draftsByYear.all { it.contains("Rashmita") })
        // Variant offset also rotates cleanly on demand
        val shuffled = BirthdayEngine.defaultBirthdayWishMessage(
            contactName = "Rashmita Chanamolu",
            year = 2026,
            contactKey = "contact_42",
            variantOffset = 1,
        )
        assertEquals(draftsByYear[1], shuffled)
    }
}
