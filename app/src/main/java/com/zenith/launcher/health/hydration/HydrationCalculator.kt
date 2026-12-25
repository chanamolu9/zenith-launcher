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

    const val MIN_INTERVAL_ML = 150
    const val MAX_INTERVAL_ML = 350
    const val MAX_SAFE_HOURLY_ML = 750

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

    /**
     * Subtracts [alreadyConsumedTodayMl] from the personalized daily hydration goal and computes
     * safe per-interval amounts across [remainingIntervalsCount] intervals within [remainingActiveMinutes].
     */
    fun calculateRemainingTarget(
        profile: UserHydrationProfile,
        alreadyConsumedTodayMl: Int,
        remainingIntervalsCount: Int,
        remainingActiveMinutes: Int,
        temperatureC: Double? = null,
        humidityPercent: Int? = null,
        workoutMinutes: Int = 0,
        minIntervalMl: Int = MIN_INTERVAL_ML,
        maxIntervalMl: Int = MAX_INTERVAL_ML,
        maxSafeHourlyMl: Int = MAX_SAFE_HOURLY_ML,
        refYear: Int = Calendar.getInstance().get(Calendar.YEAR),
        refMonth: Int = Calendar.getInstance().get(Calendar.MONTH) + 1,
        refDay: Int = Calendar.getInstance().get(Calendar.DAY_OF_MONTH),
    ): RemainingHydrationTarget {
        val breakdown = calculateTarget(
            profile = profile,
            temperatureC = temperatureC,
            humidityPercent = humidityPercent,
            workoutMinutes = workoutMinutes,
            refYear = refYear,
            refMonth = refMonth,
            refDay = refDay,
        )
        val safeConsumed = alreadyConsumedTodayMl.coerceAtLeast(0)
        val remaining = (breakdown.totalTargetMl - safeConsumed).coerceAtLeast(0)
        if (remaining == 0 || remainingIntervalsCount <= 0 || remainingActiveMinutes <= 0) {
            return RemainingHydrationTarget(
                breakdown = breakdown,
                alreadyConsumedMl = safeConsumed,
                remainingTargetMl = remaining,
                perIntervalAmountsMl = emptyList(),
                cappedExcessMl = remaining,
                wasCapped = remaining > 0,
            )
        }
        val recalc = recalculateAfterSkip(
            remainingTargetMl = remaining,
            remainingIntervalsCount = remainingIntervalsCount,
            remainingActiveMinutes = remainingActiveMinutes,
            unit = profile.unit,
            bedtimeCutoffMinute = HydrationScheduler.computeBedtimeCutoffMinute(
                profile.bedtimeMinutes,
                profile.bedtimeCutoffMinutes,
            ),
            minIntervalMl = minIntervalMl,
            maxIntervalMl = maxIntervalMl,
            maxSafeHourlyMl = maxSafeHourlyMl,
        )
        return RemainingHydrationTarget(
            breakdown = breakdown,
            alreadyConsumedMl = safeConsumed,
            remainingTargetMl = remaining,
            perIntervalAmountsMl = recalc.perIntervalAmountsMl,
            cappedExcessMl = recalc.cappedExcessMl,
            wasCapped = recalc.wasCapped,
        )
    }

    /**
     * Safely redistributes [remainingTargetMl] (including any skipped slot volumes) across
     * [remainingIntervalsCount] remaining reminders before sleep cutoff while enforcing strict
     * physiological per-serving ([minIntervalMl]..[maxIntervalMl]) and hourly ([maxSafeHourlyMl]) guardrails.
     *
     * Any excess that would exceed healthy limits is gracefully trimmed rather than prompting unsafe chugging.
     */
    fun recalculateAfterSkip(
        remainingTargetMl: Int,
        remainingIntervalsCount: Int,
        remainingActiveMinutes: Int,
        unit: HydrationUnit = HydrationUnit.METRIC,
        bedtimeCutoffMinute: Int = 20 * 60 + 30,
        use24HourClock: Boolean = false,
        minIntervalMl: Int = MIN_INTERVAL_ML,
        maxIntervalMl: Int = MAX_INTERVAL_ML,
        maxSafeHourlyMl: Int = MAX_SAFE_HOURLY_ML,
        slotWeights: List<Float>? = null,
    ): SkipRecalculationResult {
        val safeRemaining = remainingTargetMl.coerceAtLeast(0)
        val safeMin = minIntervalMl.coerceIn(50, maxIntervalMl)
        val safeMax = maxIntervalMl.coerceAtLeast(safeMin)
        if (safeRemaining == 0 || remainingIntervalsCount <= 0 || remainingActiveMinutes <= 0) {
            val cutoffLabel = formatMinuteOfDay(bedtimeCutoffMinute, use24HourClock)
            val advisory = if (safeRemaining > 0) {
                "You're behind today — stick to small comfortable sips before $cutoffLabel rather than chugging late."
            } else {
                null
            }
            return SkipRecalculationResult(
                perIntervalAmountsMl = emptyList(),
                totalScheduledMl = 0,
                cappedExcessMl = safeRemaining,
                wasCapped = safeRemaining > 0,
                advisoryMessage = advisory,
            )
        }

        // 1. Apply strict physiological hourly limit AND per-slot maximum cap
        val remainingHours = (remainingActiveMinutes / 60.0).coerceAtLeast(0.25)
        val maxByHourlyRate = (remainingHours * maxSafeHourlyMl).roundToInt()
        val maxBySlotCaps = remainingIntervalsCount * safeMax
        val safeTotalCap = minOf(maxByHourlyRate, maxBySlotCaps).coerceAtLeast(0)
        val schedulableTotal = safeRemaining.coerceAtMost(safeTotalCap)
        val wasCapped = safeRemaining > safeTotalCap
        val cappedExcess = (safeRemaining - schedulableTotal).coerceAtLeast(0)

        if (schedulableTotal <= 0) {
            return SkipRecalculationResult(
                perIntervalAmountsMl = emptyList(),
                totalScheduledMl = 0,
                cappedExcessMl = safeRemaining,
                wasCapped = true,
                advisoryMessage = "Bedtime taper is near — take gentle sips only so sleep stays undisturbed.",
            )
        }

        // 2. Distribute schedulableTotal across intervals honoring front-loading weights & strict caps
        val weights = if (slotWeights != null && slotWeights.size == remainingIntervalsCount) {
            slotWeights.map { it.coerceAtLeast(0.1f) }
        } else {
            List(remainingIntervalsCount) { idx ->
                // Mild front-loading & evening taper when weights not supplied explicitly
                val pos = if (remainingIntervalsCount == 1) 0f else idx.toFloat() / (remainingIntervalsCount - 1)
                when {
                    pos < 0.60f -> 1.12f
                    pos < 0.85f -> 0.95f
                    else -> 0.78f
                }
            }
        }

        val perSlot = IntArray(remainingIntervalsCount)
        if (schedulableTotal <= safeMin) {
            perSlot[0] = schedulableTotal.coerceAtMost(safeMax)
            val list = listOf(perSlot[0])
            val actualExcess = (safeRemaining - list.sum()).coerceAtLeast(0)
            return SkipRecalculationResult(
                perIntervalAmountsMl = list,
                totalScheduledMl = list.sum(),
                cappedExcessMl = actualExcess,
                wasCapped = wasCapped || actualExcess > 0,
                advisoryMessage = buildCappedAdvisoryIfNeeded(
                    wasCapped = wasCapped,
                    unit = unit,
                    safeMax = safeMax,
                    bedtimeCutoffMinute = bedtimeCutoffMinute,
                    use24HourClock = use24HourClock,
                ),
            )
        }

        val activeCount = minOf(
            remainingIntervalsCount,
            (schedulableTotal / safeMin).coerceAtLeast(1),
        )
        val activeWeights = weights.take(activeCount)
        val weightSum = activeWeights.sum().coerceAtLeast(0.1f)

        var allocated = 0
        for (i in 0 until activeCount) {
            val remainingSlotsAfter = activeCount - 1 - i
            val reserveForRest = remainingSlotsAfter * safeMin
            val maxAllowedHere = minOf(safeMax, (schedulableTotal - allocated - reserveForRest).coerceAtLeast(safeMin))
            val ideal = (schedulableTotal * (activeWeights[i] / weightSum)).roundToInt()
            val rounded = roundToNearest25(ideal).coerceIn(safeMin, maxAllowedHere.coerceAtLeast(safeMin))
            perSlot[i] = rounded.coerceAtMost(safeMax)
            allocated += perSlot[i]
        }

        // Reconcile rounding drift without ever breaching [safeMin..safeMax] or safeTotalCap
        var diff = schedulableTotal - allocated
        var guard = 0
        while (diff >= 25 && guard < activeCount * 10) {
            var progressed = false
            for (i in 0 until activeCount) {
                if (diff < 25) break
                val room = safeMax - perSlot[i]
                if (room >= 25) {
                    val add = minOf(25, room)
                    perSlot[i] += add
                    diff -= add
                    progressed = true
                }
            }
            if (!progressed) break
            guard++
        }
        while (diff <= -25 && guard < activeCount * 20) {
            var progressed = false
            for (i in activeCount - 1 downTo 0) {
                if (diff > -25) break
                val reducible = perSlot[i] - safeMin
                if (reducible >= 25) {
                    val sub = minOf(25, reducible)
                    perSlot[i] -= sub
                    diff += sub
                    progressed = true
                }
            }
            if (!progressed) break
            guard++
        }

        val finalList = perSlot.take(activeCount).filter { it > 0 }.map { it.coerceAtMost(safeMax) }
        val totalScheduled = finalList.sum()
        val finalExcess = (safeRemaining - totalScheduled).coerceAtLeast(0)
        val effectiveCapped = wasCapped || finalExcess > safeMin

        return SkipRecalculationResult(
            perIntervalAmountsMl = finalList,
            totalScheduledMl = totalScheduled,
            cappedExcessMl = finalExcess,
            wasCapped = effectiveCapped,
            advisoryMessage = buildCappedAdvisoryIfNeeded(
                wasCapped = effectiveCapped,
                unit = unit,
                safeMax = safeMax,
                bedtimeCutoffMinute = bedtimeCutoffMinute,
                use24HourClock = use24HourClock,
            ),
        )
    }

    private fun buildCappedAdvisoryIfNeeded(
        wasCapped: Boolean,
        unit: HydrationUnit,
        safeMax: Int,
        bedtimeCutoffMinute: Int,
        use24HourClock: Boolean,
    ): String? {
        if (!wasCapped) return null
        val cutoffLabel = formatMinuteOfDay(bedtimeCutoffMinute, use24HourClock)
        val capLabel = formatVolume(safeMax.coerceAtMost(250), unit)
        return "You're behind today — reminders are capped safely at steady $capLabel–${formatVolume(safeMax, unit)} servings until $cutoffLabel rather than chugging late and disrupting sleep."
    }

    /**
     * Parses inline notification reply text (e.g., "0", "none", "500", "500ml", "16 oz", "1.5 L")
     * into milliliters using the user's preferred [defaultUnit] when no explicit unit is typed.
     */
    fun parseVolumeInputToMl(raw: String, defaultUnit: HydrationUnit): Int? {
        val trimmed = raw.trim().lowercase(Locale.US)
        if (trimmed.isEmpty()) return null
        if (trimmed in setOf("0", "none", "none yet", "nothing", "zero", "no")) return 0

        val match = Regex("""(\d+(?:\.\d+)?)""").find(trimmed) ?: return null
        val number = match.groupValues[1].toFloatOrNull() ?: return null
        if (number < 0f) return null
        if (number == 0f) return 0

        val ml = when {
            trimmed.contains("oz") -> number * ML_PER_FL_OZ
            trimmed.contains("cup") -> number * 236.588f
            trimmed.contains("ml") -> number
            trimmed.endsWith("l") || trimmed.contains("liter") || trimmed.contains("litre") -> number * 1000f
            defaultUnit == HydrationUnit.IMPERIAL -> number * ML_PER_FL_OZ
            else -> number
        }
        return ml.roundToInt().coerceIn(0, 6000)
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

    fun flOzToMl(oz: Float): Int = (oz * ML_PER_FL_OZ).roundToInt().coerceAtLeast(0)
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
    private fun roundToNearest25(value: Int): Int = ((value + 12) / 25) * 25
}
