package com.zenith.launcher.health.hydration

import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * Sleep-Safe Adaptive Hydration Pacing & Catch-Up Scheduler:
 * - Active Window: Wake Time -> Bedtime - cutoff (90–150 min before sleep)
 * - Front-Loading Curve: ~65–70% before late afternoon, ~25–30% early evening, sips only in taper zone
 * - Hard Physiological Safety Cap: single-reminder cap at 250–350 mL, max ~750 mL/hour
 * - Never forces dangerous late-day chugging; emits a calm sleep-protecting advisory instead
 */
object HydrationScheduler {

    const val MIN_SINGLE_REMINDER_ML = 150
    const val DEFAULT_SIP_ML = 250
    const val MAX_SINGLE_REMINDER_ML = 350
    const val MAX_SAFE_HOURLY_ML = 750
    const val DEFAULT_INTERVAL_MIN = 75
    const val MIN_INTERVAL_MIN = 45
    const val MAX_INTERVAL_MIN = 90

    fun computeBedtimeCutoffMinute(bedtimeMinutes: Int, cutoffBeforeBedMinutes: Int): Int {
        val clampedCutoff = cutoffBeforeBedMinutes.coerceIn(90, 150)
        return ((bedtimeMinutes - clampedCutoff) % 1440 + 1440) % 1440
    }

    fun buildPlan(
        profile: UserHydrationProfile,
        consumedMl: Int,
        nowMinuteOfDay: Int,
        lastDrinkMinutesAgo: Int? = null,
        lastDrinkAmountMl: Int = 0,
        temperatureC: Double? = null,
        humidityPercent: Int? = null,
        workoutMinutes: Int = 0,
        use24HourClock: Boolean = false,
        skippedCountToday: Int = 0,
        justSkipped: Boolean = false,
        baselineCheckInCompletedToday: Boolean = false,
        refYear: Int = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR),
        refMonth: Int = java.util.Calendar.getInstance().get(java.util.Calendar.MONTH) + 1,
        refDay: Int = java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_MONTH),
    ): DailyHydrationPlan {
        val age = HydrationCalculator.computeAgeYears(
            dobYear = profile.dobYear,
            dobMonth = profile.dobMonth,
            dobDay = profile.dobDay,
            ageOverride = profile.ageOverride,
            refYear = refYear,
            refMonth = refMonth,
            refDay = refDay,
        )
        val breakdown = HydrationCalculator.calculateTarget(
            profile = profile,
            temperatureC = temperatureC,
            humidityPercent = humidityPercent,
            workoutMinutes = workoutMinutes,
            refYear = refYear,
            refMonth = refMonth,
            refDay = refDay,
        )

        val safeConsumed = consumedMl.coerceAtLeast(0)
        val remaining = (breakdown.totalTargetMl - safeConsumed).coerceAtLeast(0)

        val wakeMin = profile.wakeMinutes.coerceIn(0, 1439)
        val cutoffMin = computeBedtimeCutoffMinute(profile.bedtimeMinutes, profile.bedtimeCutoffMinutes)

        // Linearize active window relative to wakeMin (handles bedtimes after midnight cleanly)
        val windowDuration = ((cutoffMin - wakeMin) % 1440 + 1440) % 1440
        val effectiveDuration = windowDuration.coerceAtLeast(180)
        val nowOffsetFromWake = ((nowMinuteOfDay - wakeMin) % 1440 + 1440) % 1440
        val pastCutoff = nowOffsetFromWake >= effectiveDuration

        if (remaining <= 0) {
            return DailyHydrationPlan(
                breakdown = breakdown,
                consumedMl = safeConsumed,
                remainingMl = 0,
                activeWindowStartMin = wakeMin,
                bedtimeCutoffMin = cutoffMin,
                slots = emptyList(),
                nextReminderMinute = null,
                advisoryMessage = "Daily hydration goal reached — just take comfortable sips if thirsty.",
                effectiveAgeYears = age,
                skippedCountToday = skippedCountToday,
                baselineCheckInCompletedToday = baselineCheckInCompletedToday,
                cappedExcessMl = 0,
            )
        }

        if (pastCutoff) {
            val cutoffLabel = HydrationCalculator.formatMinuteOfDay(cutoffMin, use24HourClock)
            return DailyHydrationPlan(
                breakdown = breakdown,
                consumedMl = safeConsumed,
                remainingMl = remaining,
                activeWindowStartMin = wakeMin,
                bedtimeCutoffMin = cutoffMin,
                slots = listOf(
                    ReminderSlot(
                        minuteOfDay = nowMinuteOfDay % 1440,
                        suggestedMl = 100,
                        phaseLabel = "Sleep Taper",
                        isTaperZone = true,
                    ),
                ),
                nextReminderMinute = null,
                advisoryMessage = "Bedtime taper started at $cutoffLabel — stick to small sips only so you sleep undisturbed.",
                effectiveAgeYears = age,
                skippedCountToday = skippedCountToday,
                baselineCheckInCompletedToday = baselineCheckInCompletedToday,
                cappedExcessMl = (remaining - 100).coerceAtLeast(0),
            )
        }

        // Determine earliest next reminder start offset
        val cooldownOffset = when {
            justSkipped -> DEFAULT_INTERVAL_MIN
            lastDrinkMinutesAgo != null && lastDrinkMinutesAgo < 25 -> {
                val baseWait = if (lastDrinkAmountMl >= 450) 80 else 55
                (baseWait - lastDrinkMinutesAgo).coerceAtLeast(25)
            }
            lastDrinkAmountMl >= 450 -> 85
            else -> 30
        }

        val firstReminderOffset = ((profile.firstReminderMinutes - wakeMin) % 1440 + 1440) % 1440
        val beforeFirstCheckIn = !baselineCheckInCompletedToday &&
            firstReminderOffset < effectiveDuration &&
            nowOffsetFromWake < firstReminderOffset

        val startOffset = if (beforeFirstCheckIn) {
            firstReminderOffset
        } else {
            maxOf(0, nowOffsetFromWake + cooldownOffset)
        }
        val remainingActiveMinutes = (effectiveDuration - startOffset).coerceAtLeast(0)

        if (remainingActiveMinutes < 20) {
            val cutoffLabel = HydrationCalculator.formatMinuteOfDay(cutoffMin, use24HourClock)
            val safeFinalSip = remaining.coerceAtMost(DEFAULT_SIP_ML)
            val advisory = if (remaining > MAX_SINGLE_REMINDER_ML) {
                "You're behind today — aim for a calm ${HydrationCalculator.formatVolume(safeFinalSip, profile.unit)} sip before $cutoffLabel rather than chugging late and disrupting sleep."
            } else {
                null
            }
            return DailyHydrationPlan(
                breakdown = breakdown,
                consumedMl = safeConsumed,
                remainingMl = remaining,
                activeWindowStartMin = wakeMin,
                bedtimeCutoffMin = cutoffMin,
                slots = listOf(
                    ReminderSlot(
                        minuteOfDay = (wakeMin + effectiveDuration - 10) % 1440,
                        suggestedMl = safeFinalSip,
                        phaseLabel = "Final Sip",
                        isTaperZone = true,
                    ),
                ),
                nextReminderMinute = (wakeMin + effectiveDuration - 10) % 1440,
                advisoryMessage = advisory,
                effectiveAgeYears = age,
                skippedCountToday = skippedCountToday,
                baselineCheckInCompletedToday = baselineCheckInCompletedToday,
                cappedExcessMl = (remaining - safeFinalSip).coerceAtLeast(0),
            )
        }

        // Compute adaptive spacing (60–90 min normally, tightening down to 45 min only when catching up safely)
        val remainingHours = (remainingActiveMinutes / 60.0).coerceAtLeast(0.5)
        val maxSafeCatchUpMl = (remainingHours * MAX_SAFE_HOURLY_ML).roundToInt()
        val cappedPlanTotalMl = remaining.coerceAtMost(maxSafeCatchUpMl)

        val idealSlotCount = ceil(cappedPlanTotalMl.toDouble() / DEFAULT_SIP_ML.toDouble()).toInt().coerceAtLeast(1)
        val maxSlotsAllowed = ((remainingActiveMinutes / MIN_INTERVAL_MIN) + 1).coerceAtLeast(1)
        val slotCount = idealSlotCount.coerceAtMost(maxSlotsAllowed)
        val spacing = if (slotCount <= 1) {
            DEFAULT_INTERVAL_MIN
        } else {
            (remainingActiveMinutes / slotCount).coerceIn(MIN_INTERVAL_MIN, MAX_INTERVAL_MIN)
        }

        // Front-loading weights: earlier slots get slightly larger sips (up to 350 mL), late slots taper down
        val afternoonSplitOffset = (effectiveDuration * 0.62f).toInt()
        val slotOffsets = List(slotCount) { idx ->
            (startOffset + idx * spacing).coerceAtMost(effectiveDuration)
        }
        val rawWeights = slotOffsets.map { offset ->
            when {
                offset < afternoonSplitOffset -> 1.18f // Front-load morning/midday (~65-70%)
                offset < (effectiveDuration * 0.88f).toInt() -> 0.92f // Early evening (~25-30%)
                else -> 0.72f // Pre-cutoff taper
            }
        }

        val recalc = HydrationCalculator.recalculateAfterSkip(
            remainingTargetMl = remaining,
            remainingIntervalsCount = slotCount,
            remainingActiveMinutes = remainingActiveMinutes,
            unit = profile.unit,
            bedtimeCutoffMinute = cutoffMin,
            use24HourClock = use24HourClock,
            minIntervalMl = MIN_SINGLE_REMINDER_ML,
            maxIntervalMl = MAX_SINGLE_REMINDER_ML,
            maxSafeHourlyMl = MAX_SAFE_HOURLY_ML,
            slotWeights = rawWeights,
        )

        val slots = recalc.perIntervalAmountsMl.mapIndexed { idx, amountMl ->
            val offset = slotOffsets[idx]
            val minuteOfDay = (wakeMin + offset) % 1440
            val phaseLabel = when {
                offset < afternoonSplitOffset -> "Front-Load"
                offset < (effectiveDuration * 0.88f).toInt() -> "Evening Pace"
                else -> "Pre-Bed Taper"
            }
            ReminderSlot(
                minuteOfDay = minuteOfDay,
                suggestedMl = amountMl.coerceAtMost(MAX_SINGLE_REMINDER_ML),
                phaseLabel = phaseLabel,
                isTaperZone = offset >= (effectiveDuration * 0.88f).toInt(),
            )
        }

        return DailyHydrationPlan(
            breakdown = breakdown,
            consumedMl = safeConsumed,
            remainingMl = remaining,
            activeWindowStartMin = wakeMin,
            bedtimeCutoffMin = cutoffMin,
            slots = slots,
            nextReminderMinute = slots.firstOrNull()?.minuteOfDay,
            advisoryMessage = recalc.advisoryMessage,
            effectiveAgeYears = age,
            skippedCountToday = skippedCountToday,
            baselineCheckInCompletedToday = baselineCheckInCompletedToday,
            cappedExcessMl = recalc.cappedExcessMl,
        )
    }
}
