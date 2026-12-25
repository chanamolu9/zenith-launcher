package com.zenith.launcher.health.hydration

import androidx.compose.runtime.Immutable

enum class BiologicalSex(val label: String) {
    UNSPECIFIED("Prefer not to say"),
    FEMALE("Female"),
    MALE("Male"),
}

enum class ActivityLevel(
    val label: String,
    val description: String,
    val baselineWorkoutBonusMl: Int,
) {
    SEDENTARY("Sedentary", "Desk work, light movement", 0),
    LIGHT("Light", "Daily walking or light activity", 200),
    MODERATE("Moderate", "30–60 min moderate exercise", 350),
    ACTIVE("Active", "60+ min active training", 700),
    ATHLETE("Athlete", "Heavy / endurance training", 1000),
}

enum class HydrationUnit(val label: String) {
    METRIC("Metric (mL / L)"),
    IMPERIAL("Imperial (oz)"),
}

enum class LifestyleModifier(
    val label: String,
    val bonusMl: Int,
) {
    HIGH_STRESS("High Stress Day", 200),
    EXTRA_CAFFEINE("Extra Caffeine", 200),
    OUTDOOR_HEAT("Outdoor Heat", 350),
    ALCOHOL("Alcohol", 250),
}

@Immutable
data class UserHydrationProfile(
    val enabled: Boolean = false,
    val dobYear: Int = 0,
    val dobMonth: Int = 0,
    val dobDay: Int = 0,
    val ageOverride: Int? = null,
    val weightKg: Float? = null,
    val sex: BiologicalSex = BiologicalSex.UNSPECIFIED,
    val activityLevel: ActivityLevel = ActivityLevel.MODERATE,
    val wakeMinutes: Int = 7 * 60,
    val firstReminderMinutes: Int = 8 * 60,
    val checkInGraceMinutes: Int = 30,
    val bedtimeMinutes: Int = 22 * 60 + 30,
    val bedtimeCutoffMinutes: Int = 120,
    val checkInMinutes: Int = 14 * 60,
    val unit: HydrationUnit = HydrationUnit.METRIC,
    val vesselSmallMl: Int = 250,
    val vesselMediumMl: Int = 500,
    val vesselLargeMl: Int = 750,
    val weatherAutoAdjust: Boolean = true,
    val healthConnectSyncEnabled: Boolean = false,
    val activeModifiers: Set<LifestyleModifier> = emptySet(),
)

@Immutable
data class WaterLogEntry(
    val id: String,
    val timestampMillis: Long,
    val amountMl: Int,
    val source: String = "manual",
)

@Immutable
data class HydrationBreakdown(
    val baseMl: Int,
    val activityMl: Int,
    val weatherMl: Int,
    val lifestyleMl: Int,
    val totalTargetMl: Int,
    val summaryText: String,
)

@Immutable
data class ReminderSlot(
    val minuteOfDay: Int,
    val suggestedMl: Int,
    val phaseLabel: String,
    val isTaperZone: Boolean = false,
)

@Immutable
data class RemainingHydrationTarget(
    val breakdown: HydrationBreakdown,
    val alreadyConsumedMl: Int,
    val remainingTargetMl: Int,
    val perIntervalAmountsMl: List<Int>,
    val cappedExcessMl: Int = 0,
    val wasCapped: Boolean = false,
)

@Immutable
data class SkipRecalculationResult(
    val perIntervalAmountsMl: List<Int>,
    val totalScheduledMl: Int,
    val cappedExcessMl: Int,
    val wasCapped: Boolean,
    val advisoryMessage: String? = null,
)

@Immutable
data class DailyHydrationPlan(
    val breakdown: HydrationBreakdown,
    val consumedMl: Int,
    val remainingMl: Int,
    val activeWindowStartMin: Int,
    val bedtimeCutoffMin: Int,
    val slots: List<ReminderSlot>,
    val nextReminderMinute: Int?,
    val advisoryMessage: String?,
    val effectiveAgeYears: Int?,
    val skippedCountToday: Int = 0,
    val baselineCheckInCompletedToday: Boolean = false,
    val cappedExcessMl: Int = 0,
) {
    val progressFraction: Float
        get() = if (breakdown.totalTargetMl <= 0) 0f
        else (consumedMl.toFloat() / breakdown.totalTargetMl.toFloat()).coerceIn(0f, 1f)

    val nextSuggestedMl: Int?
        get() = slots.firstOrNull()?.suggestedMl
}

@Immutable
data class HydrationDaySummary(
    val dateKey: String,
    val consumedMl: Int,
    val targetMl: Int,
    val loggedBefore9Am: Boolean,
)

@Immutable
data class HydrationUiSnapshot(
    val profile: UserHydrationProfile = UserHydrationProfile(),
    val todayLogs: List<WaterLogEntry> = emptyList(),
    val plan: DailyHydrationPlan = HydrationScheduler.buildPlan(
        profile = UserHydrationProfile(),
        consumedMl = 0,
        nowMinuteOfDay = 9 * 60,
        lastDrinkMinutesAgo = null,
        temperatureC = null,
        humidityPercent = null,
        workoutMinutes = 0,
    ),
    val recentHistory: List<HydrationDaySummary> = emptyList(),
    val streakDays: Int = 0,
    val correlationInsight: String? = null,
    val healthConnectAvailable: Boolean = false,
    val skippedCountToday: Int = 0,
    val baselineCheckInCompletedToday: Boolean = false,
)
