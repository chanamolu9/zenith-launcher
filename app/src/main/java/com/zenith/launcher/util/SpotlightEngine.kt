package com.zenith.launcher.util

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.abs
import kotlin.math.pow

enum class SpotlightKind {
    CALCULATOR,
    CONVERSION,
}

data class SpotlightAnswer(
    val kind: SpotlightKind,
    val title: String,
    val value: String,
    val subtitle: String,
    val copyText: String,
)

/**
 * Pure-Kotlin Spotlight Universal Search engine supporting:
 * - Instant math expressions (+, -, *, /, ^, %, parentheses, decimals, unary +/-)
 * - Instant temperature & unit conversions (F/C, km/mi, lb/kg, cm/in, ft/m, oz/g, L/gal)
 */
object SpotlightEngine {

    private val conversionRegex = Regex(
        pattern = "^\\s*(-?\\d+(?:\\.\\d+)?)\\s*°?\\s*([a-zA-Z]+)\\s+(?:to|in|->|=)\\s*°?\\s*([a-zA-Z]+)\\s*$",
        option = RegexOption.IGNORE_CASE,
    )

    private val numberFormatter = DecimalFormat("#,##0.####", DecimalFormatSymbols(Locale.US))
    private val plainFormatter = DecimalFormat("0.####", DecimalFormatSymbols(Locale.US))

    fun evaluate(rawQuery: String): SpotlightAnswer? {
        val query = rawQuery.trim()
        if (query.length < 2) return null

        // 1. Try unit & temperature conversion first
        tryConversion(query)?.let { return it }

        // 2. Try arithmetic expression (must contain at least one operator so plain numbers like "2026" don't trigger)
        if (query.any { it in "+-*/^%()" } && query.any { it.isDigit() }) {
            tryMath(query)?.let { return it }
        }

        return null
    }

    private fun tryConversion(query: String): SpotlightAnswer? {
        val match = conversionRegex.matchEntire(query) ?: return null
        val value = match.groupValues[1].toDoubleOrNull() ?: return null
        val from = normalizeUnit(match.groupValues[2]) ?: return null
        val to = normalizeUnit(match.groupValues[3]) ?: return null
        if (from == to) return null

        val converted = convert(value, from, to) ?: return null
        val formattedResult = "${formatNumber(converted)} ${unitDisplay(to)}"
        val formattedInput = "${formatNumber(value)} ${unitDisplay(from)}"
        return SpotlightAnswer(
            kind = SpotlightKind.CONVERSION,
            title = "Unit Conversion",
            value = formattedResult,
            subtitle = "$formattedInput = $formattedResult · Tap to copy",
            copyText = plainFormatter.format(converted),
        )
    }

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
        else -> null
    }

    private fun unitDisplay(unit: String): String = when (unit) {
        "f" -> "°F"
        "c" -> "°C"
        "k" -> "K"
        "l" -> "L"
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
            copyText = plainFormatter.format(result),
        )
    }

    private fun formatNumber(value: Double): String {
        val normalized = if (abs(value) < 1e-12) 0.0 else value
        return numberFormatter.format(normalized)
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
