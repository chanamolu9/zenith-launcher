package com.zenith.launcher.health.hydration

import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Pure, deterministic, evidence-based hydration target calculation engine.
 *
 * Baseline formula:
 * - Primary: `weightKg * 35 mL` (adjusted slightly for age turnover and athlete lean mass)
 * - Fallback (no weight): NASEM fluid intake averages adjusted for ~20% fluid from food
 * Additive adjustments:
 * - Activity / Health Connect workouts (+350 / +700 / +1000 mL)
 * - Local climate temperature & humidity (+250 / +500 / +750 mL)
 * - Lifestyle modifiers (stress, extra caffeine, outdoor heat, alcohol)
 */
object HydrationCalculator {

    private const val ML_PER_FL_OZ = 29.5735f
    private const val MIN_TARGET_ML = 1500
    private const val MAX_TARGET_ML = 5500

    fun computeAgeYears(
        dobYear: Int,
        dobMonth: Int,
        dobDay: Int,
        ageOverride: Int? = null,
        refYear: Int = Calendar.getInstance().get(Calendar.YEAR),
        refMonth: Int = Calendar.getInstance().get(Calendar.MONTH) + 1,
        refDay: Int = Calendar.getInstance().get(Calendar.DAY_OF_MONTH),
    ): Int? {
        if (ageOverride != null && ageOverride in 5..120) return ageOverride
        if (dobYear !in 1905..refYear || dobMonth !in 1..12 || dobDay !in 1..31) return null
        var age = refYear - dobYear
        if (refMonth < dobMonth || (refMonth == dobMonth && refDay < dobDay)) {
            age -= 1
        }
        return age.takeIf { it in 5..120 }
    }

    fun calculateTarget(
        profile: UserHydrationProfile,
        temperatureC: Double? = null,
        humidityPercent: Int? = null,
        workoutMinutes: Int = 0,
        refYear: Int = Calendar.getInstance().get(Calendar.YEAR),
        refMonth: Int = Calendar.getInstance().get(Calendar.MONTH) + 1,
        refDay: Int = Calendar.getInstance().get(Calendar.DAY_OF_MONTH),
    ): HydrationBreakdown {
        val age = computeAgeYears(
            dobYear = profile.dobYear,
            dobMonth = profile.dobMonth,
            dobDay = profile.dobDay,
            ageOverride = profile.ageOverride,
            refYear = refYear,
            refMonth = refMonth,
            refDay = refDay,
        )

        // 1. Baseline drinking water (excluding ~20% expected from food)
        val rawBase = if (profile.weightKg != null && profile.weightKg in 25f..250f) {
            var ml = profile.weightKg * 35f
            if (profile.sex == BiologicalSex.MALE) ml *= 1.04f
            else if (profile.sex == BiologicalSex.FEMALE) ml *= 0.96f
            if (profile.activityLevel == ActivityLevel.ATHLETE) ml *= 1.06f
            ml
        } else {
            // NASEM total fluid baseline × 0.80 (accounting for ~20% water from food)
            when (profile.sex) {
                BiologicalSex.MALE -> 2960f
                BiologicalSex.FEMALE -> 2160f
                BiologicalSex.UNSPECIFIED -> 2560f
            }
        }

        val ageMultiplier = when {
            age == null -> 1.0f
            age < 18 -> 0.85f
            age >= 65 -> 0.94f
            else -> 1.0f
        }
        val baseMl = roundToNearest50((rawBase * ageMultiplier).roundToInt()).coerceIn(1400, 4000)

        // 2. Activity / Health Connect Workout Bonus
        val activityMl = when {
            workoutMinutes >= 90 -> 1000
            workoutMinutes >= 60 -> 700
            workoutMinutes >= 30 -> 350
            workoutMinutes >= 15 -> 200
            else -> profile.activityLevel.baselineWorkoutBonusMl
        }

        // 3. Weather / Climate Adjustment
        val weatherMl = if (profile.weatherAutoAdjust && temperatureC != null) {
            val humid = (humidityPercent ?: 0) >= 70
            when {
                temperatureC > 32.0 || (temperatureC > 28.0 && humid) -> 750
                temperatureC > 28.0 -> 500
                temperatureC >= 20.0 -> 250
                else -> 0
            }
        } else {
            0
        }

        // 4. Lifestyle Modifiers (Stress, Caffeine, Outdoor Heat, Alcohol)
        val lifestyleMl = profile.activeModifiers.sumOf { it.bonusMl }

        val totalMl = roundToNearest50(baseMl + activityMl + weatherMl + lifestyleMl)
            .coerceIn(MIN_TARGET_ML, MAX_TARGET_ML)

        val parts = buildList {
            add("Base: ${formatVolumeCompact(baseMl, profile.unit)}")
            if (activityMl > 0) add("Activity: +${formatVolumeCompact(activityMl, profile.unit)}")
            if (weatherMl > 0) add("Warm Weather: +${formatVolumeCompact(weatherMl, profile.unit)}")
            if (lifestyleMl > 0) add("Modifiers: +${formatVolumeCompact(lifestyleMl, profile.unit)}")
        }
        val summary = "${parts.joinToString(" + ")} = ${formatVolumeCompact(totalMl, profile.unit)} Target"

        return HydrationBreakdown(
            baseMl = baseMl,
            activityMl = activityMl,
            weatherMl = weatherMl,
            lifestyleMl = lifestyleMl,
            totalTargetMl = totalMl,
            summaryText = summary,
        )
    }

    fun formatVolume(ml: Int, unit: HydrationUnit): String {
        return when (unit) {
            HydrationUnit.METRIC -> if (ml >= 1000) {
                String.format(Locale.US, "%.2f L", ml / 1000f).replace(".00 L", " L").replace("0 L", " L")
            } else {
                "$ml mL"
            }
            HydrationUnit.IMPERIAL -> {
                val oz = (ml / ML_PER_FL_OZ).roundToInt()
                "$oz oz"
            }
        }
    }

    fun formatVolumeCompact(ml: Int, unit: HydrationUnit): String {
        return when (unit) {
            HydrationUnit.METRIC -> if (ml >= 1000) {
                val liters = ml / 1000f
                val formatted = String.format(Locale.US, "%.2f", liters).trimEnd('0').trimEnd('.')
                "$formatted L"
            } else {
                "$ml mL"
            }
            HydrationUnit.IMPERIAL -> "${(ml / ML_PER_FL_OZ).roundToInt()} oz"
        }
    }

    fun kgToLbs(kg: Float): Float = kg * 2.20462f
    fun lbsToKg(lbs: Float): Float = lbs / 2.20462f

    fun formatMinuteOfDay(minuteOfDay: Int, use24HourClock: Boolean): String {
        val norm = ((minuteOfDay % 1440) + 1440) % 1440
        val h = norm / 60
        val m = norm % 60
        return if (use24HourClock) {
            String.format(Locale.US, "%02d:%02d", h, m)
        } else {
            val h12 = when {
                h == 0 -> 12
                h > 12 -> h - 12
                else -> h
            }
            val suffix = if (h < 12) "AM" else "PM"
            String.format(Locale.US, "%d:%02d %s", h12, m, suffix)
        }
    }

    private fun roundToNearest50(value: Int): Int = ((value + 25) / 50) * 50
}
