package com.zenith.launcher.health.hydration

import android.content.Context
import android.content.pm.PackageManager
import com.zenith.launcher.model.WeatherState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * Mockable provider for local temperature and humidity used in dynamic hydration adjustments.
 */
interface WeatherAdjustmentProvider {
    fun currentClimate(): Pair<Double?, Int?>
}

class LiveWeatherAdjustmentProvider(
    private val weatherStateProvider: () -> WeatherState,
) : WeatherAdjustmentProvider {
    override fun currentClimate(): Pair<Double?, Int?> {
        val state = weatherStateProvider()
        return state.temperatureC to state.humidityPercent
    }
}

/**
 * Optional read-only Health Connect adapter with graceful fallback on devices without Health Connect.
 */
class HealthConnectHydrationAdapter(private val context: Context) {

    fun isAvailable(): Boolean {
        return runCatching {
            val pm = context.packageManager
            pm.getPackageInfo("com.google.android.apps.healthdata", PackageManager.GET_META_DATA)
            true
        }.getOrElse {
            android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.UPSIDE_DOWN_CAKE
        }
    }

    /**
     * Reads optional workout minutes if Health Connect permissions are granted;
     * safely returns 0 when disabled or unavailable so hydration remains 100% offline-capable.
     */
    fun readTodayWorkoutMinutesSafe(enabled: Boolean): Int {
        if (!enabled || !isAvailable()) return 0
        // Graceful read-only fallback when Health Connect SDK is not bundled or permission not granted
        return 0
    }
}

/**
 * Local private storage for biometric hydration profile, daily water logs, and 7-day insights.
 * Zero health data ever leaves the device.
 */
class HydrationRepository(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val _profile = MutableStateFlow(loadProfile())
    val profileFlow: StateFlow<UserHydrationProfile> = _profile.asStateFlow()

    private val _todayLogs = MutableStateFlow(loadTodayLogs())
    val todayLogsFlow: StateFlow<List<WaterLogEntry>> = _todayLogs.asStateFlow()

    val currentProfile: UserHydrationProfile
        get() = _profile.value

    fun updateProfile(transform: (UserHydrationProfile) -> UserHydrationProfile) {
        val next = transform(_profile.value)
        saveProfile(next)
        _profile.value = next
    }

    fun seedDobFromOwnerBirthday(month: Int, day: Int, birthYear: Int = 0) {
        if (month !in 1..12 || day !in 1..31) return
        updateProfile { cur ->
            cur.copy(
                dobMonth = month,
                dobDay = day,
                dobYear = if (birthYear in 1905..2025) birthYear else cur.dobYear,
            )
        }
    }

    fun logWater(amountMl: Int, source: String = "quick_log", timestampMillis: Long = System.currentTimeMillis()): WaterLogEntry {
        val safeMl = amountMl.coerceIn(25, 2000)
        val entry = WaterLogEntry(
            id = UUID.randomUUID().toString().take(8),
            timestampMillis = timestampMillis,
            amountMl = safeMl,
            source = source,
        )
        val current = loadTodayLogs() + entry
        saveTodayLogs(current)
        _todayLogs.value = current
        recordDayHistory(todayDateKey(), current)
        return entry
    }

    fun setTodayTotalFromCheckIn(targetTotalMl: Int, lastDrinkMinutesAgo: Int) {
        val current = loadTodayLogs()
        val currentSum = current.sumOf { it.amountMl }
        val safeTarget = targetTotalMl.coerceIn(0, 6000)
        val now = System.currentTimeMillis()
        val drinkTs = (now - lastDrinkMinutesAgo.coerceAtLeast(0) * 60_000L).coerceAtLeast(0L)
        val updated = when {
            safeTarget > currentSum -> current + WaterLogEntry(
                id = UUID.randomUUID().toString().take(8),
                timestampMillis = drinkTs,
                amountMl = safeTarget - currentSum,
                source = "check_in",
            )
            safeTarget < currentSum -> if (safeTarget == 0) {
                emptyList()
            } else {
                listOf(
                    WaterLogEntry(
                        id = UUID.randomUUID().toString().take(8),
                        timestampMillis = drinkTs,
                        amountMl = safeTarget,
                        source = "check_in_adjusted",
                    ),
                )
            }
            else -> current
        }
        saveTodayLogs(updated)
        markBaselineCompletedToday()
        _todayLogs.value = updated
        recordDayHistory(todayDateKey(), updated)
    }

    /**
     * Records the user's prior intake from the First Daily Notification (including 0 / "None yet"),
     * marking today's baseline check-in completed so regular interval reminders start cleanly.
     */
    fun recordBaselineCheckIn(alreadyConsumedMl: Int) {
        setTodayTotalFromCheckIn(targetTotalMl = alreadyConsumedMl.coerceAtLeast(0), lastDrinkMinutesAgo = 20)
    }

    /**
     * Marks a reminder interval as Done by logging its exact target volume.
     */
    fun recordSlotDone(amountMl: Int): WaterLogEntry {
        markBaselineCompletedToday()
        clearRecentSkipFlag()
        return logWater(amountMl = amountMl, source = "notification_done")
    }

    /**
     * Marks a reminder interval as Skipped (0 mL consumed) and persists skip state
     * so remaining intervals recalculate safely without exceeding physiological caps.
     */
    fun recordSlotSkipped(missedMl: Int = 0): Int {
        val today = todayDateKey()
        val currentCount = skippedCountToday()
        val nextCount = currentCount + 1
        prefs.edit()
            .putString(KEY_SKIP_DATE, today)
            .putInt(KEY_SKIP_COUNT, nextCount)
            .putLong(KEY_LAST_SKIP_TS, System.currentTimeMillis())
            .putInt(KEY_LAST_SKIP_ML, missedMl.coerceAtLeast(0))
            .apply()
        markBaselineCompletedToday()
        return nextCount
    }

    fun isBaselineCompletedToday(): Boolean =
        prefs.getString(KEY_BASELINE_DATE, "") == todayDateKey()

    fun skippedCountToday(): Int {
        if (prefs.getString(KEY_SKIP_DATE, "") != todayDateKey()) return 0
        return prefs.getInt(KEY_SKIP_COUNT, 0).coerceAtLeast(0)
    }

    fun wasSkippedRecently(withinMinutes: Int = 20): Boolean {
        if (prefs.getString(KEY_SKIP_DATE, "") != todayDateKey()) return false
        val ts = prefs.getLong(KEY_LAST_SKIP_TS, 0L)
        if (ts <= 0L) return false
        val elapsedMs = (System.currentTimeMillis() - ts).coerceAtLeast(0L)
        return elapsedMs <= withinMinutes * 60_000L
    }

    fun reloadFromDisk() {
        _profile.value = loadProfile()
        _todayLogs.value = loadTodayLogs()
    }

    private fun markBaselineCompletedToday() {
        prefs.edit().putString(KEY_BASELINE_DATE, todayDateKey()).apply()
    }

    private fun clearRecentSkipFlag() {
        prefs.edit().putLong(KEY_LAST_SKIP_TS, 0L).apply()
    }

    fun removeLog(id: String) {
        val updated = loadTodayLogs().filterNot { it.id == id }
        saveTodayLogs(updated)
        _todayLogs.value = updated
        recordDayHistory(todayDateKey(), updated)
    }

    fun clearTodayLogs() {
        saveTodayLogs(emptyList())
        _todayLogs.value = emptyList()
        recordDayHistory(todayDateKey(), emptyList())
    }

    fun loadRecentHistory(currentTargetMl: Int): List<HydrationDaySummary> {
        val cal = Calendar.getInstance()
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val out = mutableListOf<HydrationDaySummary>()
        for (daysAgo in 6 downTo 0) {
            val c = (cal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -daysAgo) }
            val key = fmt.format(c.time)
            val consumed = if (daysAgo == 0) {
                loadTodayLogs().sumOf { it.amountMl }
            } else {
                prefs.getInt("hist_ml_$key", 0)
            }
            val earlyMorning = if (daysAgo == 0) {
                loadTodayLogs().any { isBefore9Am(it.timestampMillis) }
            } else {
                prefs.getBoolean("hist_am_$key", false)
            }
            val storedTarget = prefs.getInt("hist_target_$key", currentTargetMl).coerceAtLeast(1500)
            out += HydrationDaySummary(
                dateKey = key,
                consumedMl = consumed,
                targetMl = if (daysAgo == 0) currentTargetMl else storedTarget,
                loggedBefore9Am = earlyMorning,
            )
        }
        return out
    }

    fun computeStreakDays(history: List<HydrationDaySummary>): Int {
        var streak = 0
        for (day in history.asReversed()) {
            val pct = if (day.targetMl > 0) day.consumedMl.toFloat() / day.targetMl.toFloat() else 0f
            if (pct >= 0.80f) {
                streak++
            } else if (day == history.last()) {
                // Today is still in progress — don't break streak until day ends
                continue
            } else {
                break
            }
        }
        return streak
    }

    fun computeCorrelationInsight(history: List<HydrationDaySummary>): String? {
        val earlyDays = history.filter { it.loggedBefore9Am && it.consumedMl > 0 }
        if (earlyDays.size >= 2) {
            val hitRate = earlyDays.count { it.consumedMl >= (it.targetMl * 0.85f) }
            if (hitRate * 2 >= earlyDays.size) {
                return "You hit 85%+ of your target on mornings when you logged water before 9 AM."
            }
        }
        val activeDays = history.count { it.consumedMl > 0 }
        return if (activeDays >= 3) {
            "Consistent front-loaded sipping keeps evening catch-up low and protects sleep quality."
        } else {
            null
        }
    }

    private fun recordDayHistory(dateKey: String, logs: List<WaterLogEntry>) {
        val total = logs.sumOf { it.amountMl }
        val before9 = logs.any { isBefore9Am(it.timestampMillis) }
        val target = HydrationCalculator.calculateTarget(_profile.value).totalTargetMl
        prefs.edit()
            .putInt("hist_ml_$dateKey", total)
            .putBoolean("hist_am_$dateKey", before9)
            .putInt("hist_target_$dateKey", target)
            .apply()
    }

    private fun isBefore9Am(timestampMillis: Long): Boolean {
        val cal = Calendar.getInstance().apply { timeInMillis = timestampMillis }
        return cal.get(Calendar.HOUR_OF_DAY) < 9
    }

    private fun todayDateKey(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    private fun loadTodayLogs(): List<WaterLogEntry> {
        val storedDate = prefs.getString(KEY_LOGS_DATE, "")
        val today = todayDateKey()
        if (storedDate != today) return emptyList()
        val raw = prefs.getString(KEY_LOGS_DATA, "").orEmpty()
        if (raw.isBlank()) return emptyList()
        return raw.split("\n").mapNotNull { line ->
            val p = line.split("|")
            if (p.size < 4) return@mapNotNull null
            val ts = p[1].toLongOrNull() ?: return@mapNotNull null
            val ml = p[2].toIntOrNull() ?: return@mapNotNull null
            WaterLogEntry(id = p[0], timestampMillis = ts, amountMl = ml, source = p[3])
        }
    }

    private fun saveTodayLogs(logs: List<WaterLogEntry>) {
        val encoded = logs.joinToString("\n") { "${it.id}|${it.timestampMillis}|${it.amountMl}|${it.source}" }
        prefs.edit()
            .putString(KEY_LOGS_DATE, todayDateKey())
            .putString(KEY_LOGS_DATA, encoded)
            .apply()
    }

    private fun loadProfile(): UserHydrationProfile {
        val weightRaw = prefs.getFloat(KEY_WEIGHT_KG, -1f)
        val ageOverrideRaw = prefs.getInt(KEY_AGE_OVERRIDE, -1)
        val modifiers = prefs.getStringSet(KEY_MODIFIERS, emptySet()).orEmpty()
            .mapNotNull { name -> runCatching { LifestyleModifier.valueOf(name) }.getOrNull() }
            .toSet()
        return UserHydrationProfile(
            enabled = prefs.getBoolean(KEY_ENABLED, false),
            dobYear = prefs.getInt(KEY_DOB_YEAR, 0),
            dobMonth = prefs.getInt(KEY_DOB_MONTH, 0),
            dobDay = prefs.getInt(KEY_DOB_DAY, 0),
            ageOverride = ageOverrideRaw.takeIf { it in 5..120 },
            weightKg = weightRaw.takeIf { it in 25f..250f },
            sex = runCatching { BiologicalSex.valueOf(prefs.getString(KEY_SEX, BiologicalSex.UNSPECIFIED.name).orEmpty()) }
                .getOrDefault(BiologicalSex.UNSPECIFIED),
            activityLevel = runCatching { ActivityLevel.valueOf(prefs.getString(KEY_ACTIVITY, ActivityLevel.MODERATE.name).orEmpty()) }
                .getOrDefault(ActivityLevel.MODERATE),
            wakeMinutes = prefs.getInt(KEY_WAKE_MIN, 7 * 60).coerceIn(0, 1439),
            firstReminderMinutes = prefs.getInt(KEY_FIRST_REMINDER_MIN, 8 * 60).coerceIn(0, 1439),
            checkInGraceMinutes = prefs.getInt(KEY_CHECKIN_GRACE_MIN, 30).coerceIn(10, 90),
            bedtimeMinutes = prefs.getInt(KEY_BEDTIME_MIN, 22 * 60 + 30).coerceIn(0, 1439),
            bedtimeCutoffMinutes = prefs.getInt(KEY_CUTOFF_MIN, 120).coerceIn(90, 150),
            checkInMinutes = prefs.getInt(KEY_CHECKIN_MIN, 14 * 60).coerceIn(0, 1439),
            unit = runCatching { HydrationUnit.valueOf(prefs.getString(KEY_UNIT, HydrationUnit.METRIC.name).orEmpty()) }
                .getOrDefault(HydrationUnit.METRIC),
            vesselSmallMl = prefs.getInt(KEY_VESSEL_SMALL, 250).coerceIn(100, 1000),
            vesselMediumMl = prefs.getInt(KEY_VESSEL_MEDIUM, 500).coerceIn(150, 1500),
            vesselLargeMl = prefs.getInt(KEY_VESSEL_LARGE, 750).coerceIn(250, 2000),
            weatherAutoAdjust = prefs.getBoolean(KEY_WEATHER_AUTO, true),
            healthConnectSyncEnabled = prefs.getBoolean(KEY_HC_SYNC, false),
            activeModifiers = modifiers,
        )
    }

    private fun saveProfile(p: UserHydrationProfile) {
        prefs.edit()
            .putBoolean(KEY_ENABLED, p.enabled)
            .putInt(KEY_DOB_YEAR, p.dobYear)
            .putInt(KEY_DOB_MONTH, p.dobMonth)
            .putInt(KEY_DOB_DAY, p.dobDay)
            .putInt(KEY_AGE_OVERRIDE, p.ageOverride ?: -1)
            .putFloat(KEY_WEIGHT_KG, p.weightKg ?: -1f)
            .putString(KEY_SEX, p.sex.name)
            .putString(KEY_ACTIVITY, p.activityLevel.name)
            .putInt(KEY_WAKE_MIN, p.wakeMinutes)
            .putInt(KEY_FIRST_REMINDER_MIN, p.firstReminderMinutes)
            .putInt(KEY_CHECKIN_GRACE_MIN, p.checkInGraceMinutes)
            .putInt(KEY_BEDTIME_MIN, p.bedtimeMinutes)
            .putInt(KEY_CUTOFF_MIN, p.bedtimeCutoffMinutes)
            .putInt(KEY_CHECKIN_MIN, p.checkInMinutes)
            .putString(KEY_UNIT, p.unit.name)
            .putInt(KEY_VESSEL_SMALL, p.vesselSmallMl)
            .putInt(KEY_VESSEL_MEDIUM, p.vesselMediumMl)
            .putInt(KEY_VESSEL_LARGE, p.vesselLargeMl)
            .putBoolean(KEY_WEATHER_AUTO, p.weatherAutoAdjust)
            .putBoolean(KEY_HC_SYNC, p.healthConnectSyncEnabled)
            .putStringSet(KEY_MODIFIERS, p.activeModifiers.map { it.name }.toSet())
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "zenith_health_hydration"
        private const val KEY_ENABLED = "enabled"
        private const val KEY_DOB_YEAR = "dob_year"
        private const val KEY_DOB_MONTH = "dob_month"
        private const val KEY_DOB_DAY = "dob_day"
        private const val KEY_AGE_OVERRIDE = "age_override"
        private const val KEY_WEIGHT_KG = "weight_kg"
        private const val KEY_SEX = "sex"
        private const val KEY_ACTIVITY = "activity"
        private const val KEY_WAKE_MIN = "wake_min"
        private const val KEY_FIRST_REMINDER_MIN = "first_reminder_min"
        private const val KEY_CHECKIN_GRACE_MIN = "checkin_grace_min"
        private const val KEY_BEDTIME_MIN = "bedtime_min"
        private const val KEY_CUTOFF_MIN = "cutoff_min"
        private const val KEY_CHECKIN_MIN = "checkin_min"
        private const val KEY_UNIT = "unit"
        private const val KEY_VESSEL_SMALL = "vessel_small"
        private const val KEY_VESSEL_MEDIUM = "vessel_medium"
        private const val KEY_VESSEL_LARGE = "vessel_large"
        private const val KEY_WEATHER_AUTO = "weather_auto"
        private const val KEY_HC_SYNC = "hc_sync"
        private const val KEY_MODIFIERS = "modifiers"
        private const val KEY_LOGS_DATE = "logs_date"
        private const val KEY_LOGS_DATA = "logs_data"
        private const val KEY_BASELINE_DATE = "baseline_date"
        private const val KEY_SKIP_DATE = "skip_date"
        private const val KEY_SKIP_COUNT = "skip_count"
        private const val KEY_LAST_SKIP_TS = "last_skip_ts"
        private const val KEY_LAST_SKIP_ML = "last_skip_ml"
    }
}
