package com.zenith.launcher.util

import androidx.compose.runtime.Immutable
import java.util.Calendar
import java.util.GregorianCalendar
import java.util.Locale
import java.util.TimeZone

@Immutable
data class BirthdayMonthDay(
    val month: Int, // 1..12
    val day: Int,   // 1..31
)

@Immutable
data class ContactBirthday(
    val contactId: String,
    val displayName: String,
    val month: Int,
    val day: Int,
    val phoneNumber: String? = null,
    val email: String? = null,
    val daysUntil: Int = 0,
    val customWishHour: Int? = null,
    val customWishMinute: Int? = null,
    val customWishMessage: String? = null,
    val preferredChannel: String? = null,
    val lastSentYear: Int = 0,
) {
    val isToday: Boolean get() = daysUntil == 0
    fun isSentInYear(year: Int = BirthdayEngine.currentYear()): Boolean = lastSentYear >= year
}

/**
 * Pure-Kotlin birthday parsing, countdown, owner celebration trigger, and
 * wish-time scheduling logic (100% JVM unit-testable).
 */
object BirthdayEngine {

    const val CHANNEL_SMS_AUTO = "sms_auto"

    private val shortMonths = listOf(
        "Jan", "Feb", "Mar", "Apr", "May", "Jun",
        "Jul", "Aug", "Sep", "Oct", "Nov", "Dec",
    )

    private val monthNameMap = mapOf(
        "jan" to 1, "january" to 1,
        "feb" to 2, "february" to 2,
        "mar" to 3, "march" to 3,
        "apr" to 4, "april" to 4,
        "may" to 5,
        "jun" to 6, "june" to 6,
        "jul" to 7, "july" to 7,
        "aug" to 8, "august" to 8,
        "sep" to 9, "sept" to 9, "september" to 9,
        "oct" to 10, "october" to 10,
        "nov" to 11, "november" to 11,
        "dec" to 12, "december" to 12,
    )

    /**
     * Parses common Android Contacts birthday date formats into a normalized [BirthdayMonthDay]:
     * - `YYYY-MM-DD` (e.g. `1994-12-25`)
     * - `--MM-DD` (yearless ISO 8601, e.g. `--12-25`)
     * - `YYYY/MM/DD` or `MM/DD/YYYY` or `MM/DD`
     * - `MMM d, yyyy`, `MMMM d`, `d MMM yyyy` (e.g. `Dec 25, 1994`, `25 December`)
     * - `YYYYMMDD` (e.g. `19941225`)
     */
    fun parseMonthDay(rawDate: String?): BirthdayMonthDay? {
        val raw = rawDate?.trim().orEmpty()
        if (raw.isEmpty()) return null

        // 1. Yearless ISO: --MM-DD
        Regex("^--(\\d{1,2})-(\\d{1,2})$").matchEntire(raw)?.let { m ->
            return validated(m.groupValues[1].toIntOrNull(), m.groupValues[2].toIntOrNull())
        }

        // 2. Standard ISO: YYYY-MM-DD (optionally followed by T...)
        Regex("^(\\d{4})[-/](\\d{1,2})[-/](\\d{1,2})(?:[T\\s].*)?$").matchEntire(raw)?.let { m ->
            return validated(m.groupValues[2].toIntOrNull(), m.groupValues[3].toIntOrNull())
        }

        // 3. Compact 8-digit: YYYYMMDD
        Regex("^(\\d{4})(\\d{2})(\\d{2})$").matchEntire(raw)?.let { m ->
            return validated(m.groupValues[2].toIntOrNull(), m.groupValues[3].toIntOrNull())
        }

        // 4. US slash/dash: MM/DD/YYYY or MM/DD or MM-DD
        Regex("^(\\d{1,2})[-/](\\d{1,2})(?:[-/]\\d{2,4})?$").matchEntire(raw)?.let { m ->
            val first = m.groupValues[1].toIntOrNull()
            val second = m.groupValues[2].toIntOrNull()
            // If first > 12 and second <= 12, interpret as DD/MM
            return if (first != null && second != null && first > 12 && second in 1..12) {
                validated(second, first)
            } else {
                validated(first, second)
            }
        }

        // 5. Named month: "Dec 25, 1994" or "December 25"
        Regex("^([A-Za-z]+)\\.?\\s+(\\d{1,2})(?:,?\\s+\\d{2,4})?$").matchEntire(raw)?.let { m ->
            val month = monthNameMap[m.groupValues[1].lowercase(Locale.US)]
            val day = m.groupValues[2].toIntOrNull()
            return validated(month, day)
        }

        // 6. Day then named month: "25 Dec 1994" or "25 December"
        Regex("^(\\d{1,2})\\s+([A-Za-z]+)\\.?(?:,?\\s+\\d{2,4})?$").matchEntire(raw)?.let { m ->
            val day = m.groupValues[1].toIntOrNull()
            val month = monthNameMap[m.groupValues[2].lowercase(Locale.US)]
            return validated(month, day)
        }

        return null
    }

    private fun validated(month: Int?, day: Int?): BirthdayMonthDay? {
        if (month == null || day == null) return null
        if (month !in 1..12) return null
        val maxDay = maxDaysInMonth(month)
        if (day !in 1..maxDay) return null
        return BirthdayMonthDay(month, day)
    }

    fun maxDaysInMonth(month: Int): Int = when (month) {
        2 -> 29
        4, 6, 9, 11 -> 30
        else -> 31
    }

    fun formatMonthDay(month: Int, day: Int): String {
        val m = month.coerceIn(1, 12)
        val d = day.coerceIn(1, maxDaysInMonth(m))
        return "${shortMonths[m - 1]} $d"
    }

    fun monthName(month: Int): String = shortMonths[(month - 1).coerceIn(0, 11)]

    fun isBirthdayOnDate(
        birthdayMonth: Int,
        birthdayDay: Int,
        todayMonth: Int,
        todayDay: Int,
        todayYear: Int,
    ): Boolean {
        if (birthdayMonth !in 1..12 || birthdayDay !in 1..31) return false
        val effectiveDay = if (birthdayMonth == 2 && birthdayDay == 29 && !isLeapYear(todayYear)) {
            28
        } else {
            birthdayDay
        }
        return birthdayMonth == todayMonth && effectiveDay == todayDay
    }

    /**
     * Returns true when the phone owner's birthday matches today's local date
     * (any time >= 00:00:00 AM on their birthday) and hasn't been celebrated yet this year.
     */
    fun shouldTriggerOwnerCelebration(
        ownerMonth: Int,
        ownerDay: Int,
        lastCelebratedYear: Int,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
    ): Boolean {
        if (ownerMonth !in 1..12 || ownerDay !in 1..31) return false
        val cal = Calendar.getInstance(timeZone).apply { timeInMillis = nowMillis }
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH) + 1
        val day = cal.get(Calendar.DAY_OF_MONTH)
        if (lastCelebratedYear >= year) return false
        return isBirthdayOnDate(ownerMonth, ownerDay, month, day, year)
    }

    fun currentYear(
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
    ): Int = Calendar.getInstance(timeZone).apply { timeInMillis = nowMillis }.get(Calendar.YEAR)

    /**
     * Days until the next occurrence of [birthdayMonth]/[birthdayDay] (0 = today, 1 = tomorrow, ...).
     */
    fun daysUntilBirthday(
        birthdayMonth: Int,
        birthdayDay: Int,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
    ): Int {
        val today = Calendar.getInstance(timeZone).apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val year = today.get(Calendar.YEAR)
        val next = buildBirthdayCalendar(year, birthdayMonth, birthdayDay, 0, 0, timeZone)
        if (next.timeInMillis < today.timeInMillis) {
            val nextYear = buildBirthdayCalendar(year + 1, birthdayMonth, birthdayDay, 0, 0, timeZone)
            return ((nextYear.timeInMillis - today.timeInMillis + 43_200_000L) / 86_400_000L).toInt()
        }
        return ((next.timeInMillis - today.timeInMillis + 43_200_000L) / 86_400_000L).toInt()
    }

    /**
     * Computes the next future trigger timestamp for wishing a specific contact on their birthday
     * at [hour]:[minute]. If today is their birthday and [hour]:[minute] hasn't passed yet, returns
     * today at [hour]:[minute]; otherwise returns next year's birthday at [hour]:[minute].
     */
    fun computeNextContactWishTriggerMillis(
        birthdayMonth: Int,
        birthdayDay: Int,
        hour: Int,
        minute: Int,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
    ): Long {
        val safeHour = hour.coerceIn(0, 23)
        val safeMinute = minute.coerceIn(0, 59)
        val nowCal = Calendar.getInstance(timeZone).apply { timeInMillis = nowMillis }
        val year = nowCal.get(Calendar.YEAR)
        val candidate = buildBirthdayCalendar(year, birthdayMonth, birthdayDay, safeHour, safeMinute, timeZone)
        return if (candidate.timeInMillis > nowMillis) {
            candidate.timeInMillis
        } else {
            buildBirthdayCalendar(year + 1, birthdayMonth, birthdayDay, safeHour, safeMinute, timeZone).timeInMillis
        }
    }

    val YEARLY_WISH_TEMPLATES: List<String> = listOf(
        "Happy Birthday, {name}! \uD83C\uDF82\uD83C\uDF89 Wishing you an amazing year ahead filled with happiness, good health, and great memories!",
        "Wishing you the happiest of birthdays, {name}! \uD83C\uDF88✨ Hope today brings lots of laughter, love, and everything that makes you smile.",
        "Happy Birthday, {name}! \uD83E\uDD73 May this new chapter bring exciting adventures, peaceful days, and big wins your way.",
        "Cheers to another wonderful trip around the sun, {name}! \uD83C\uDF89\uD83C\uDF1F Wishing you joy, success, and a fantastic celebration today.",
        "Happy Birthday, {name}! \uD83C\uDF82\uD83D\uDC9B Hope your day is as bright and thoughtful as you are — enjoy every moment!",
        "Sending you warm birthday wishes, {name}! \uD83C\uDF81\uD83C\uDF8A May the year ahead be full of good surprises and unforgettable moments.",
        "Happy Birthday, {name}! \uD83C\uDF1F\uD83C\uDF89 Wishing you endless reasons to celebrate today and all year long.",
        "Have a truly wonderful birthday, {name}! \uD83C\uDF82✨ Here's to great health, new milestones, and plenty of happy memories ahead.",
        "Happy Birthday, {name}! \uD83C\uDF88\uD83C\uDF89 Hope you get spoiled today and kick off your best year yet!",
        "Wishing you a joyful birthday, {name}! \uD83E\uDD73\uD83D\uDCAB May every month ahead bring fresh energy, laughter, and fulfillment.",
        "Happy Birthday, {name}! \uD83C\uDF82\uD83C\uDF08 So grateful to celebrate another year of you — hope your day is extraordinary!",
        "Warmest birthday wishes to you, {name}! \uD83C\uDF89✨ May this year bring everything you've been hoping for and more.",
    )

    /**
     * Generates a fresh Birthday wish draft that automatically changes every calendar year
     * for each contact (cycling through 12 distinct templates so consecutive years never repeat).
     */
    fun defaultBirthdayWishMessage(
        contactName: String,
        year: Int = currentYear(),
        contactKey: String = contactName,
        variantOffset: Int = 0,
    ): String {
        val firstName = contactName.trim().substringBefore(" ").ifEmpty { "friend" }
        val stableSeed = (contactKey.trim().lowercase(Locale.US).hashCode() and 0x7FFFFFFF)
        val index = Math.floorMod(stableSeed + year + variantOffset, YEARLY_WISH_TEMPLATES.size)
        return YEARLY_WISH_TEMPLATES[index].replace("{name}", firstName)
    }

    fun resolveWishMessage(
        contactName: String,
        customMessage: String?,
        year: Int = currentYear(),
        contactKey: String = contactName,
    ): String = customMessage?.trim()?.takeIf { it.isNotEmpty() }
        ?: defaultBirthdayWishMessage(contactName = contactName, year = year, contactKey = contactKey)

    /**
     * Pure-Kotlin evaluation of whether a contact's birthday wish should be auto-sent right now:
     * - Today matches the contact's birthday (respecting Feb 29 -> Feb 28 in non-leap years)
     * - Contact has a non-blank phone number
     * - Wish has NOT already been sent in the current calendar year (prevents duplicates)
     * - Current local time is at or after the contact's scheduled wish hour:minute
     */
    fun shouldAutoSendNow(
        birthdayMonth: Int,
        birthdayDay: Int,
        phoneNumber: String?,
        lastSentYear: Int,
        scheduledHour: Int,
        scheduledMinute: Int,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
    ): Boolean {
        if (phoneNumber.isNullOrBlank()) return false
        val cal = Calendar.getInstance(timeZone).apply { timeInMillis = nowMillis }
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH) + 1
        val day = cal.get(Calendar.DAY_OF_MONTH)
        if (lastSentYear >= year) return false
        if (!isBirthdayOnDate(birthdayMonth, birthdayDay, month, day, year)) return false

        val nowMinutes = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        val targetMinutes = scheduledHour.coerceIn(0, 23) * 60 + scheduledMinute.coerceIn(0, 59)
        return nowMinutes >= targetMinutes
    }

    fun formatCountdownBadge(daysUntil: Int): String = when (daysUntil) {
        0 -> "Today!"
        1 -> "Tomorrow"
        else -> "In $daysUntil days"
    }

    private fun buildBirthdayCalendar(
        year: Int,
        month: Int,
        day: Int,
        hour: Int,
        minute: Int,
        timeZone: TimeZone,
    ): Calendar {
        val safeMonth = month.coerceIn(1, 12)
        val effectiveDay = if (safeMonth == 2 && day == 29 && !isLeapYear(year)) {
            28
        } else {
            day.coerceIn(1, maxDaysInMonth(safeMonth))
        }
        return Calendar.getInstance(timeZone).apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, safeMonth - 1)
            set(Calendar.DAY_OF_MONTH, effectiveDay)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
    }

    fun filterUpcomingThisWeek(
        contacts: List<ContactBirthday>,
        windowDays: Int = 7,
    ): List<ContactBirthday> {
        val safeWindow = windowDays.coerceAtLeast(0)
        return contacts.filter { it.daysUntil in 0..safeWindow }
    }

    fun shouldAutoSendForContact(
        contact: ContactBirthday,
        enabledContactIds: Set<String>,
        globalEnabled: Boolean,
        autoSendEnabled: Boolean,
        lastSentYear: Int,
        scheduledHour: Int,
        scheduledMinute: Int,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
    ): Boolean {
        if (!globalEnabled || !autoSendEnabled) return false
        if (contact.contactId !in enabledContactIds) return false
        return shouldAutoSendNow(
            birthdayMonth = contact.month,
            birthdayDay = contact.day,
            phoneNumber = contact.phoneNumber,
            lastSentYear = lastSentYear,
            scheduledHour = scheduledHour,
            scheduledMinute = scheduledMinute,
            nowMillis = nowMillis,
            timeZone = timeZone,
        )
    }

    private fun isLeapYear(year: Int): Boolean = GregorianCalendar().isLeapYear(year)
}
