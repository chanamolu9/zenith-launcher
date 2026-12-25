package com.zenith.launcher.health.hydration

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HydrationEngineTest {

    @Test
    fun `computes accurate age from DOB before and after birthday in reference year`() {
        // Born July 15, 1995 -> on June 1, 2026 is 30; on Aug 1, 2026 is 31
        val beforeBday = HydrationCalculator.computeAgeYears(
            dobYear = 1995,
            dobMonth = 7,
            dobDay = 15,
            refYear = 2026,
            refMonth = 6,
            refDay = 1,
        )
        val afterBday = HydrationCalculator.computeAgeYears(
            dobYear = 1995,
            dobMonth = 7,
            dobDay = 15,
            refYear = 2026,
            refMonth = 8,
            refDay = 1,
        )
        assertEquals(30, beforeBday)
        assertEquals(31, afterBday)

        // Direct age override takes precedence over DOB
        val overrideAge = HydrationCalculator.computeAgeYears(
            dobYear = 1995,
            dobMonth = 7,
            dobDay = 15,
            ageOverride = 28,
            refYear = 2026,
            refMonth = 8,
            refDay = 1,
        )
        assertEquals(28, overrideAge)
    }

    @Test
    fun `calculates transparent target with weight activity weather and lifestyle modifiers`() {
        val profile = UserHydrationProfile(
            enabled = true,
            dobYear = 1995,
            dobMonth = 4,
            dobDay = 10,
            weightKg = 70f,
            sex = BiologicalSex.UNSPECIFIED,
            activityLevel = ActivityLevel.SEDENTARY,
            weatherAutoAdjust = true,
            activeModifiers = setOf(LifestyleModifier.HIGH_STRESS, LifestyleModifier.EXTRA_CAFFEINE),
            unit = HydrationUnit.METRIC,
        )

        val breakdown = HydrationCalculator.calculateTarget(
            profile = profile,
            temperatureC = 25.0, // warm -> +250 mL
            humidityPercent = 50,
            workoutMinutes = 65, // 60+ min -> +700 mL
            refYear = 2026,
            refMonth = 7,
            refDay = 1,
        )

        // Base: 70 * 35 = 2450 mL, Activity: +700, Warm Weather: +250, Modifiers: +400 -> 3800 mL
        assertEquals(2450, breakdown.baseMl)
        assertEquals(700, breakdown.activityMl)
        assertEquals(250, breakdown.weatherMl)
        assertEquals(400, breakdown.lifestyleMl)
        assertEquals(3800, breakdown.totalTargetMl)
        assertTrue(breakdown.summaryText.contains("Base:"))
        assertTrue(breakdown.summaryText.contains("Activity:"))
        assertTrue(breakdown.summaryText.contains("Warm Weather:"))
        assertTrue(breakdown.summaryText.contains("Modifiers:"))
    }

    @Test
    fun `uses NASEM fallback baseline when weight is omitted and applies older-adult adjustment`() {
        val adultProfile = UserHydrationProfile(
            ageOverride = 35,
            weightKg = null,
            sex = BiologicalSex.FEMALE,
            activityLevel = ActivityLevel.SEDENTARY,
            weatherAutoAdjust = false,
        )
        val seniorProfile = adultProfile.copy(ageOverride = 70)

        val adult = HydrationCalculator.calculateTarget(adultProfile)
        val senior = HydrationCalculator.calculateTarget(seniorProfile)

        assertTrue(adult.baseMl in 2100..2200)
        assertTrue(senior.baseMl < adult.baseMl)
    }

    @Test
    fun `bedtime taper cutoff stops active reminders after cutoff and emits calm sleep advisory`() {
        val profile = UserHydrationProfile(
            enabled = true,
            weightKg = 70f,
            wakeMinutes = 7 * 60,        // 7:00 AM
            bedtimeMinutes = 22 * 60 + 30, // 10:30 PM
            bedtimeCutoffMinutes = 120,  // 8:30 PM cutoff
            weatherAutoAdjust = false,
        )
        // Check cutoff math (including post-midnight wrap-around)
        assertEquals(20 * 60 + 30, HydrationScheduler.computeBedtimeCutoffMinute(22 * 60 + 30, 120))
        assertEquals(22 * 60 + 30, HydrationScheduler.computeBedtimeCutoffMinute(30, 120)) // 12:30 AM bed -> 10:30 PM cutoff

        // At 9:15 PM (past 8:30 PM cutoff) with water still remaining -> taper zone, no aggressive reminders
        val latePlan = HydrationScheduler.buildPlan(
            profile = profile,
            consumedMl = 1200,
            nowMinuteOfDay = 21 * 60 + 15,
        )
        assertNull(latePlan.nextReminderMinute)
        assertNotNull(latePlan.advisoryMessage)
        assertTrue(latePlan.advisoryMessage!!.contains("taper", ignoreCase = true))
        assertTrue(latePlan.slots.all { it.isTaperZone && it.suggestedMl <= 150 })
    }

    @Test
    fun `safety cap prevents dangerous late-day chugging when user is far behind at check-in`() {
        val profile = UserHydrationProfile(
            enabled = true,
            weightKg = 80f, // base 2800 + moderate 350 = 3150 mL
            activityLevel = ActivityLevel.MODERATE,
            wakeMinutes = 7 * 60,
            bedtimeMinutes = 22 * 60, // 10:00 PM
            bedtimeCutoffMinutes = 120, // 8:00 PM cutoff
            weatherAutoAdjust = false,
        )

        // At 6:00 PM (only 2 hours left before 8:00 PM cutoff) user has only had 400 mL (2750 mL behind!)
        val catchUpPlan = HydrationScheduler.buildPlan(
            profile = profile,
            consumedMl = 400,
            nowMinuteOfDay = 18 * 60,
            lastDrinkMinutesAgo = 90,
        )

        // Every single reminder MUST stay strictly <= 350 mL
        assertTrue(catchUpPlan.slots.isNotEmpty())
        assertTrue(catchUpPlan.slots.all { it.suggestedMl <= HydrationScheduler.MAX_SINGLE_REMINDER_ML })
        // Total scheduled volume must never exceed safe hourly physiological rate (~750 mL/hr)
        val totalScheduled = catchUpPlan.slots.sumOf { it.suggestedMl }
        assertTrue(totalScheduled <= 1600)
        // Calm advisory warning against chugging must be emitted
        assertNotNull(catchUpPlan.advisoryMessage)
        assertTrue(catchUpPlan.advisoryMessage!!.contains("behind", ignoreCase = true))
    }

    @Test
    fun `large recent drink pushes back next reminder interval and goal met clears reminders`() {
        val profile = UserHydrationProfile(
            enabled = true,
            weightKg = 70f,
            wakeMinutes = 7 * 60,
            bedtimeMinutes = 22 * 60,
            bedtimeCutoffMinutes = 120,
            weatherAutoAdjust = false,
        )

        val afterSmallDrink = HydrationScheduler.buildPlan(
            profile = profile,
            consumedMl = 500,
            nowMinuteOfDay = 10 * 60,
            lastDrinkMinutesAgo = 5,
            lastDrinkAmountMl = 250,
        )
        val afterLargeDrink = HydrationScheduler.buildPlan(
            profile = profile,
            consumedMl = 750,
            nowMinuteOfDay = 10 * 60,
            lastDrinkMinutesAgo = 5,
            lastDrinkAmountMl = 500,
        )
        assertNotNull(afterSmallDrink.nextReminderMinute)
        assertNotNull(afterLargeDrink.nextReminderMinute)
        assertTrue(afterLargeDrink.nextReminderMinute!! > afterSmallDrink.nextReminderMinute!!)

        // Goal already reached -> no more reminders
        val donePlan = HydrationScheduler.buildPlan(
            profile = profile,
            consumedMl = 4000,
            nowMinuteOfDay = 14 * 60,
        )
        assertEquals(0, donePlan.remainingMl)
        assertNull(donePlan.nextReminderMinute)
        assertTrue(donePlan.slots.isEmpty())
    }

    private val baseProfile = UserHydrationProfile(
        enabled = true,
        weightKg = 70f,
        activityLevel = ActivityLevel.SEDENTARY,
        wakeMinutes = 7 * 60,
        bedtimeMinutes = 22 * 60 + 30,
        bedtimeCutoffMinutes = 120,
        weatherAutoAdjust = false,
    )

    @Test
    fun `baseline check-in subtracts already consumed water from the daily goal`() {
        val result = HydrationCalculator.calculateRemainingTarget(
            profile = baseProfile,
            alreadyConsumedTodayMl = 500,
            remainingIntervalsCount = 8,
            remainingActiveMinutes = 10 * 60,
        )
        assertEquals(500, result.alreadyConsumedMl)
        assertEquals(result.breakdown.totalTargetMl - 500, result.remainingTargetMl)
        assertTrue(result.perIntervalAmountsMl.isNotEmpty())
        assertTrue(result.perIntervalAmountsMl.all { it in 150..350 })

        // Consuming more than the goal leaves nothing remaining.
        val over = HydrationCalculator.calculateRemainingTarget(
            profile = baseProfile,
            alreadyConsumedTodayMl = 10_000,
            remainingIntervalsCount = 8,
            remainingActiveMinutes = 10 * 60,
        )
        assertEquals(0, over.remainingTargetMl)
    }

    @Test
    fun `done lowers remaining water while skip delays next reminder and tracks skips`() {
        val base = HydrationScheduler.buildPlan(
            profile = baseProfile,
            consumedMl = 800,
            nowMinuteOfDay = 11 * 60,
            lastDrinkMinutesAgo = 60,
            baselineCheckInCompletedToday = true,
        )
        val slot = base.slots.first().suggestedMl
        val afterDone = HydrationScheduler.buildPlan(
            profile = baseProfile,
            consumedMl = 800 + slot,
            nowMinuteOfDay = 11 * 60,
            lastDrinkMinutesAgo = 0,
            lastDrinkAmountMl = slot,
            baselineCheckInCompletedToday = true,
        )
        assertTrue(afterDone.remainingMl < base.remainingMl)

        val afterSkip = HydrationScheduler.buildPlan(
            profile = baseProfile,
            consumedMl = 800,
            nowMinuteOfDay = 11 * 60,
            lastDrinkMinutesAgo = 60,
            skippedCountToday = 1,
            justSkipped = true,
            baselineCheckInCompletedToday = true,
        )
        assertEquals(1, afterSkip.skippedCountToday)
        assertEquals(base.remainingMl, afterSkip.remainingMl)
        assertNotNull(afterSkip.nextReminderMinute)
        assertNotNull(base.nextReminderMinute)
        assertTrue(afterSkip.nextReminderMinute!! >= base.nextReminderMinute!!)
        assertTrue(afterSkip.nextReminderMinute!! >= 11 * 60 + 75)
        assertTrue(afterSkip.slots.all { it.suggestedMl <= 350 })
    }

    @Test
    fun `consecutive skips never exceed healthy per-reminder or hourly caps`() {
        var remaining = 2400
        var intervals = 8
        var minutes = 8 * 60
        repeat(5) {
            val result = HydrationCalculator.recalculateAfterSkip(
                remainingTargetMl = remaining,
                remainingIntervalsCount = intervals,
                remainingActiveMinutes = minutes,
            )
            assertTrue(result.perIntervalAmountsMl.all { it in 150..350 })
            assertTrue(result.totalScheduledMl <= intervals * 350)
            val hours = (minutes / 60f).coerceAtLeast(1f)
            assertTrue(result.totalScheduledMl <= (hours * 750).toInt())
            // Skipped slot: nothing drunk, one less interval, ~an hour less time.
            intervals -= 1
            minutes -= 75
        }
        val final = HydrationCalculator.recalculateAfterSkip(
            remainingTargetMl = remaining,
            remainingIntervalsCount = 2,
            remainingActiveMinutes = 120,
        )
        assertTrue(final.wasCapped)
        assertTrue(final.cappedExcessMl > 0)
        assertNotNull(final.advisoryMessage)
        assertTrue(final.advisoryMessage!!.contains("behind", ignoreCase = true))
        remaining = 0
        val none = HydrationCalculator.recalculateAfterSkip(
            remainingTargetMl = remaining,
            remainingIntervalsCount = 3,
            remainingActiveMinutes = 180,
        )
        assertEquals(0, none.totalScheduledMl)
    }

    @Test
    fun `parses baseline check-in replies in ml oz litres and none`() {
        assertEquals(0, HydrationCalculator.parseVolumeInputToMl("0", HydrationUnit.METRIC))
        assertEquals(0, HydrationCalculator.parseVolumeInputToMl("None yet", HydrationUnit.METRIC))
        assertEquals(250, HydrationCalculator.parseVolumeInputToMl("250", HydrationUnit.METRIC))
        assertEquals(1500, HydrationCalculator.parseVolumeInputToMl("1.5 L", HydrationUnit.METRIC))
        val eightOz = HydrationCalculator.parseVolumeInputToMl("8", HydrationUnit.IMPERIAL)!!
        assertTrue(eightOz in 230..240)
        val sixteenOz = HydrationCalculator.parseVolumeInputToMl("16 oz", HydrationUnit.METRIC)!!
        assertTrue(sixteenOz in 465..480)
        assertNull(HydrationCalculator.parseVolumeInputToMl("", HydrationUnit.METRIC))
        assertNull(HydrationCalculator.parseVolumeInputToMl("lots", HydrationUnit.METRIC))
    }

    @Test
    fun `first reminder waits for configured time before baseline check-in`() {
        val profile = baseProfile.copy(firstReminderMinutes = 8 * 60)
        val early = HydrationScheduler.buildPlan(
            profile = profile,
            consumedMl = 0,
            nowMinuteOfDay = 7 * 60 + 10,
            baselineCheckInCompletedToday = false,
        )
        assertNotNull(early.nextReminderMinute)
        assertTrue(early.nextReminderMinute!! >= 8 * 60)
    }
}
