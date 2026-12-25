package com.zenith.launcher.util

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.abs
import kotlin.math.pow

enum class SpotlightKind {
    CALCULATOR,
    CONVERSION,
    TIP,
    PERCENTAGE,
    CURRENCY,
}

data class SpotlightAnswer(
    val kind: SpotlightKind,
    val title: String,
    val value: String,
    val subtitle: String,
    val copyText: String,
)

data class SpotlightSettingShortcut(
    val id: String,
    val title: String,
    val subtitle: String,
    val submenuKey: String,
    val keywords: List<String>,
)

/**
 * Pure-Kotlin Spotlight Universal Search engine supporting:
 * - Instant math expressions (+, -, *, /, ^, %, parentheses, decimals, unary +/-)
 * - Instant tip & percentage calculations ("15% of 85", "tip 20% on 64.50", "20% tip 80")
 * - Instant temperature, unit & reference currency conversions (F/C, km/mi, lb/kg, USD/EUR/GBP/INR/JPY/CAD/AUD)
 * - Instant search across Zenith Settings shortcuts, Quick Notes, and local Contacts
 */
object SpotlightEngine {

    private val conversionRegex = Regex(
        pattern = "^\\s*(-?\\d+(?:\\.\\d+)?)\\s*°?\\s*([a-zA-Z$€£₹¥]+)\\s+(?:to|in|->|=)\\s*°?\\s*([a-zA-Z$€£₹¥]+)\\s*$",
        option = RegexOption.IGNORE_CASE,
    )

    private val percentOfRegex = Regex(
        pattern = "^\\s*(\\d+(?:\\.\\d+)?)\\s*%\\s*(?:of|on)\\s*\\$?\\s*(\\d+(?:\\.\\d+)?)\\s*$",
        option = RegexOption.IGNORE_CASE,
    )

    private val tipRegex = Regex(
        pattern = "^\\s*(?:tip\\s+(\\d+(?:\\.\\d+)?)%?\\s*(?:on|of|for)?\\s*\\$?\\s*(\\d+(?:\\.\\d+)?)|(\\d+(?:\\.\\d+)?)%?\\s+tip\\s*(?:on|of|for)?\\s*\\$?\\s*(\\d+(?:\\.\\d+)?))\\s*$",
        option = RegexOption.IGNORE_CASE,
    )

    private val settingsDirectory: List<SpotlightSettingShortcut> = listOf(
        SpotlightSettingShortcut("look", "Look, Glass & Weather", "Theme, Liquid Glass Studio, icon packs & live weather", "LOOK_GLASS_WEATHER", listOf("theme", "dark", "light", "amoled", "glass", "frost", "weather", "wallpaper", "icon", "pack", "shape", "sky")),
        SpotlightSettingShortcut("home", "Home & App Pages", "Grid rows, columns, font size, smart cards, work profile & badges", "HOME_AND_GRID", listOf("grid", "rows", "columns", "font", "size", "clock", "dock", "badge", "unread", "smart", "calendar", "bluetooth", "work", "profile")),
        SpotlightSettingShortcut("focus", "Focus & Social Timer", "Focus Modes, schedules, social limits & breath pause", "FOCUS_SOCIAL_TIMER", listOf("focus", "work", "wind down", "schedule", "social", "timer", "instagram", "tiktok", "youtube", "limit", "breath", "cap")),
        SpotlightSettingShortcut("gestures", "Gestures & System", "Swipes, double-tap, notifications shade, recents & haptics", "GESTURES_CONTROLS", listOf("gesture", "swipe", "double tap", "notifications", "shade", "recents", "control center", "switcher", "haptics", "accessibility")),
        SpotlightSettingShortcut("notifs", "Notifications & Media", "Unread badges, previews, Now Playing & Spotlight drawer", "NOTIFS_MEDIA_SEARCH", listOf("notification", "unread", "badge", "media", "now playing", "voice", "drawer")),
        SpotlightSettingShortcut("birthdays", "Birthdays & Wishes", "Automatic Birthday SMS, contacts & owner birthday", "BIRTHDAYS", listOf("birthday", "sms", "wish", "contacts", "celebration")),
        SpotlightSettingShortcut("assistant", "Reply & Grammar Assistant", "Context-aware grammar polisher, tone chips & floating bubble", "REPLY_ASSISTANT", listOf("grammar", "polish", "reply", "assistant", "bubble", "gemini", "ai", "chat", "whatsapp", "rewrite")),
        SpotlightSettingShortcut("hydration", "Health & Hydration", "Adaptive water target, sleep-safe reminders & check-ins", "HYDRATION_HEALTH", listOf("water", "hydration", "drink", "health", "sleep", "taper", "reminder", "check-in", "dob")),
        SpotlightSettingShortcut("apps", "Apps, Vault & Hidden", "Biometric App Lock, hidden vault, folders & renames", "APPS_FOLDERS_HIDDEN", listOf("hidden", "vault", "lock", "biometric", "fingerprint", "face", "folder", "rename")),
        SpotlightSettingShortcut("reboot", "Scheduled Reboot & Updates", "Daily restart reminder, OTA updates & JSON backup", "SYSTEM_REBOOT_BACKUP", listOf("reboot", "restart", "power", "schedule", "update", "ota", "version", "backup", "export", "import", "restore")),
    )

    fun evaluate(rawQuery: String): SpotlightAnswer? {
        val query = rawQuery.trim()
        if (query.length < 2) return null

        // 1. Tip calculator ("tip 20% on 64.50" / "18% tip 90")
        tryTip(query)?.let { return it }

        // 2. Percentage math ("15% of 240")
        tryPercentOf(query)?.let { return it }

        // 3. Unit, temperature & currency conversion
        tryConversion(query)?.let { return it }

        // 4. Arithmetic expression (must contain at least one operator so plain numbers like "2026" don't trigger)
        if (query.any { it in "+-*/^%()" } && query.any { it.isDigit() }) {
            tryMath(query)?.let { return it }
        }

        return null
    }

    fun searchSettings(rawQuery: String, limit: Int = 3): List<SpotlightSettingShortcut> {
        val q = rawQuery.trim().lowercase(Locale.US)
        if (q.length < 2) return emptyList()
        return settingsDirectory
            .mapNotNull { item ->
                val score = when {
                    item.title.lowercase(Locale.US).startsWith(q) -> 100
                    item.title.lowercase(Locale.US).contains(q) -> 80
                    item.keywords.any { it == q } -> 75
                    item.keywords.any { it.startsWith(q) } -> 60
                    item.subtitle.lowercase(Locale.US).contains(q) -> 40
                    else -> 0
                }
                if (score > 0) item to score else null
            }
            .sortedByDescending { it.second }
            .take(limit)
            .map { it.first }
    }

    fun searchNotes(
        rawQuery: String,
        notes: List<com.zenith.launcher.model.QuickNote>,
        limit: Int = 3,
    ): List<com.zenith.launcher.model.QuickNote> {
        val q = rawQuery.trim().lowercase(Locale.US)
        if (q.length < 2 || notes.isEmpty()) return emptyList()
        return notes
            .filter { it.text.lowercase(Locale.US).contains(q) }
            .sortedWith(compareBy<com.zenith.launcher.model.QuickNote> { it.completed }.thenByDescending { it.pinned })
            .take(limit)
    }

    fun searchContacts(
        rawQuery: String,
        contacts: List<com.zenith.launcher.data.SpotlightContact>,
        limit: Int = 3,
    ): List<com.zenith.launcher.data.SpotlightContact> {
        val q = rawQuery.trim().lowercase(Locale.US)
        if (q.length < 2 || contacts.isEmpty()) return emptyList()
        val digitsOnly = q.filter { it.isDigit() }
        return contacts
            .mapNotNull { contact ->
                val name = contact.displayName.lowercase(Locale.US)
                val phoneDigits = contact.phoneNumber.filter { it.isDigit() }
                val score = when {
                    name == q -> 100
                    name.startsWith(q) -> 85
                    name.split(" ").any { it.startsWith(q) } -> 75
                    name.contains(q) -> 60
                    digitsOnly.length >= 3 && phoneDigits.contains(digitsOnly) -> 55
                    else -> 0
                }
                if (score > 0) contact to score else null
            }
            .sortedByDescending { it.second }
            .take(limit)
            .map { it.first }
    }

    private fun tryTip(query: String): SpotlightAnswer? {
        val match = tipRegex.matchEntire(query) ?: return null
        val pct = (match.groupValues[1].ifEmpty { match.groupValues[3] }).toDoubleOrNull() ?: return null
        val bill = (match.groupValues[2].ifEmpty { match.groupValues[4] }).toDoubleOrNull() ?: return null
        if (pct < 0.0 || bill <= 0.0) return null
        val tipAmount = bill * (pct / 100.0)
        val total = bill + tipAmount
        val tipFormatted = formatCurrency(tipAmount)
        val totalFormatted = formatCurrency(total)
        return SpotlightAnswer(
            kind = SpotlightKind.TIP,
            title = "Tip Calculator (${formatNumber(pct)}%)",
            value = "Tip $tipFormatted · Total $totalFormatted",
            subtitle = "Bill ${formatCurrency(bill)} + ${formatNumber(pct)}% tip · Tap to copy total",
            copyText = formatPlain(total),
        )
    }

    private fun tryPercentOf(query: String): SpotlightAnswer? {
        val match = percentOfRegex.matchEntire(query) ?: return null
        val pct = match.groupValues[1].toDoubleOrNull() ?: return null
        val base = match.groupValues[2].toDoubleOrNull() ?: return null
        val result = base * (pct / 100.0)
        val display = formatNumber(result)
        return SpotlightAnswer(
            kind = SpotlightKind.PERCENTAGE,
            title = "Percentage",
            value = "= $display",
            subtitle = "${formatNumber(pct)}% of ${formatNumber(base)} · Tap to copy",
            copyText = formatPlain(result),
        )
    }

    private fun tryConversion(query: String): SpotlightAnswer? {
        val match = conversionRegex.matchEntire(query) ?: return null
        val value = match.groupValues[1].toDoubleOrNull() ?: return null
        val from = normalizeUnit(match.groupValues[2]) ?: return null
        val to = normalizeUnit(match.groupValues[3]) ?: return null
        if (from == to) return null

        val converted = convert(value, from, to) ?: return null
        val isCurrency = from in currencyToUsd && to in currencyToUsd
        val formattedResult = "${formatNumber(converted)} ${unitDisplay(to)}"
        val formattedInput = "${formatNumber(value)} ${unitDisplay(from)}"
        return SpotlightAnswer(
            kind = if (isCurrency) SpotlightKind.CURRENCY else SpotlightKind.CONVERSION,
            title = if (isCurrency) "Currency Estimate" else "Unit Conversion",
            value = formattedResult,
            subtitle = if (isCurrency) {
                "$formattedInput ≈ $formattedResult (offline ref) · Tap to copy"
            } else {
                "$formattedInput = $formattedResult · Tap to copy"
            },
            copyText = formatPlain(converted),
        )
    }

    // Approximate offline reference rates relative to 1 USD for instant zero-network estimates
    private val currencyToUsd = mapOf(
        "usd" to 1.0,
        "eur" to 1.08,
        "gbp" to 1.27,
        "inr" to 0.0118,
        "cad" to 0.72,
        "aud" to 0.65,
        "jpy" to 0.0065,
    )

    private fun normalizeUnit(raw: String): String? = when (raw.lowercase(Locale.US)) {
        "f", "fahrenheit" -> "f"
        "c", "celsius", "centigrade" -> "c"
        "k", "kelvin" -> "k"
        "km", "kilometer", "kilometers", "kilometre", "kilometres" -> "km"
        "mi", "mile", "miles" -> "mi"
        "m", "meter", "meters", "metre", "metres" -> "m"
        "ft", "foot", "feet" -> "ft"
        "cm", "centimeter", "centimeters" -> "cm"
        "in", "inch", "inches" -> "in"
        "kg", "kilogram", "kilograms", "kilo", "kilos" -> "kg"
        "lb", "lbs", "pound", "pounds" -> "lb"
        "g", "gram", "grams" -> "g"
        "oz", "ounce", "ounces" -> "oz"
        "l", "liter", "liters", "litre", "litres" -> "l"
        "gal", "gallon", "gallons" -> "gal"
        "usd", "$", "dollar", "dollars" -> "usd"
        "eur", "€", "euro", "euros" -> "eur"
        "gbp", "£", "sterling" -> "gbp"
        "inr", "₹", "rupee", "rupees" -> "inr"
        "cad" -> "cad"
        "aud" -> "aud"
        "jpy", "¥", "yen" -> "jpy"
        else -> null
    }

    private fun unitDisplay(unit: String): String = when (unit) {
        "f" -> "°F"
        "c" -> "°C"
        "k" -> "K"
        "l" -> "L"
        "usd", "eur", "gbp", "inr", "cad", "aud", "jpy" -> unit.uppercase(Locale.US)
        else -> unit
    }

    private fun convert(value: Double, from: String, to: String): Double? {
        // Temperature
        if (from in setOf("f", "c", "k") && to in setOf("f", "c", "k")) {
            val c = when (from) {
                "c" -> value
                "f" -> (value - 32.0) * 5.0 / 9.0
                "k" -> value - 273.15
                else -> return null
            }
            return when (to) {
                "c" -> c
                "f" -> c * 9.0 / 5.0 + 32.0
                "k" -> c + 273.15
                else -> null
            }
        }

        // Currency (offline reference rates)
        if (from in currencyToUsd && to in currencyToUsd) {
            return value * currencyToUsd.getValue(from) / currencyToUsd.getValue(to)
        }

        // Length (base: meters)
        val lengthToMeters = mapOf(
            "m" to 1.0,
            "km" to 1000.0,
            "mi" to 1609.344,
            "ft" to 0.3048,
            "cm" to 0.01,
            "in" to 0.0254,
        )
        if (from in lengthToMeters && to in lengthToMeters) {
            return value * lengthToMeters.getValue(from) / lengthToMeters.getValue(to)
        }

        // Mass (base: grams)
        val massToGrams = mapOf(
            "g" to 1.0,
            "kg" to 1000.0,
            "lb" to 453.59237,
            "oz" to 28.349523125,
        )
        if (from in massToGrams && to in massToGrams) {
            return value * massToGrams.getValue(from) / massToGrams.getValue(to)
        }

        // Volume (base: liters)
        val volumeToLiters = mapOf(
            "l" to 1.0,
            "gal" to 3.785411784,
        )
        if (from in volumeToLiters && to in volumeToLiters) {
            return value * volumeToLiters.getValue(from) / volumeToLiters.getValue(to)
        }

        return null
    }

    private fun tryMath(raw: String): SpotlightAnswer? {
        val cleaned = raw
            .replace("×", "*")
            .replace("÷", "/")
            .replace(",", "")
            .trim()
        if (cleaned.any { it !in "0123456789.+-*/^%() " }) return null

        val parser = MathParser(cleaned)
        val result = parser.parse() ?: return null
        if (result.isNaN() || result.isInfinite()) return null

        val display = formatNumber(result)
        return SpotlightAnswer(
            kind = SpotlightKind.CALCULATOR,
            title = "Calculator",
            value = "= $display",
            subtitle = "$raw · Tap to copy",
            copyText = formatPlain(result),
        )
    }

    private fun formatNumber(value: Double): String {
        val normalized = if (abs(value) < 1e-12) 0.0 else value
        return DecimalFormat("#,##0.####", DecimalFormatSymbols(Locale.US)).format(normalized)
    }

    private fun formatPlain(value: Double): String {
        val normalized = if (abs(value) < 1e-12) 0.0 else value
        return DecimalFormat("0.####", DecimalFormatSymbols(Locale.US)).format(normalized)
    }

    private fun formatCurrency(value: Double): String {
        val normalized = if (abs(value) < 1e-12) 0.0 else value
        return "$" + DecimalFormat("#,##0.00", DecimalFormatSymbols(Locale.US)).format(normalized)
    }

    /**
     * Recursive-descent expression parser:
     * expr   := term (('+' | '-') term)*
     * term   := power (('*' | '/' | '%') power)*
     * power  := unary ('^' power)?
     * unary  := ('+' | '-') unary | primary
     * primary:= NUMBER | '(' expr ')'
     */
    private class MathParser(private val input: String) {
        private var pos = 0

        fun parse(): Double? {
            val value = parseExpr() ?: return null
            skipWhitespace()
            return if (pos == input.length) value else null
        }

        private fun skipWhitespace() {
            while (pos < input.length && input[pos] == ' ') pos++
        }

        private fun parseExpr(): Double? {
            var left = parseTerm() ?: return null
            while (true) {
                skipWhitespace()
                if (pos >= input.length) break
                val op = input[pos]
                if (op != '+' && op != '-') break
                pos++
                val right = parseTerm() ?: return null
                left = if (op == '+') left + right else left - right
            }
            return left
        }

        private fun parseTerm(): Double? {
            var left = parsePower() ?: return null
            while (true) {
                skipWhitespace()
                if (pos >= input.length) break
                val op = input[pos]
                if (op != '*' && op != '/' && op != '%') break
                pos++
                val right = parsePower() ?: return null
                left = when (op) {
                    '*' -> left * right
                    '/' -> if (right == 0.0) return null else left / right
                    '%' -> if (right == 0.0) return null else left % right
                    else -> return null
                }
            }
            return left
        }

        private fun parsePower(): Double? {
            val base = parseUnary() ?: return null
            skipWhitespace()
            if (pos < input.length && input[pos] == '^') {
                pos++
                val exp = parsePower() ?: return null
                return base.pow(exp)
            }
            return base
        }

        private fun parseUnary(): Double? {
            skipWhitespace()
            if (pos >= input.length) return null
            return when (input[pos]) {
                '+' -> {
                    pos++
                    parseUnary()
                }
                '-' -> {
                    pos++
                    parseUnary()?.let { -it }
                }
                else -> parsePrimary()
            }
        }

        private fun parsePrimary(): Double? {
            skipWhitespace()
            if (pos >= input.length) return null
            if (input[pos] == '(') {
                pos++
                val inner = parseExpr() ?: return null
                skipWhitespace()
                if (pos >= input.length || input[pos] != ')') return null
                pos++
                return inner
            }
            val start = pos
            var hasDot = false
            while (pos < input.length) {
                val ch = input[pos]
                if (ch.isDigit()) {
                    pos++
                } else if (ch == '.' && !hasDot) {
                    hasDot = true
                    pos++
                } else {
                    break
                }
            }
            if (pos == start) return null
            return input.substring(start, pos).toDoubleOrNull()
        }
    }
}
