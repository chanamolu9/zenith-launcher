package com.zenith.launcher.service

import android.Manifest
import android.accessibilityservice.AccessibilityService
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.zenith.launcher.R
import com.zenith.launcher.util.SocialMediaTimerEngine
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Calendar

/**
 * Coordinates continuous foreground viewing timers AND daily cumulative usage tracking
 * for monitored social media apps.
 * Runs inside [ZenithAccessibilityService] using package-name window-state changes only
 * (zero screen-content reading) and exits to Home when the session or daily cap expires.
 */
object SocialMediaTimerCoordinator {

    const val EXTRA_BREATH_PAUSE_PKG = "com.zenith.launcher.extra.BREATH_PAUSE_PKG"
    const val EXTRA_BLOCKED_LIMIT_PKG = "com.zenith.launcher.extra.BLOCKED_LIMIT_PKG"

    private const val PREFS_NAME = "zenith_social_timer_mirror"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_BREATH_PAUSE_ENABLED = "breath_pause_enabled"
    private const val KEY_LIMIT_MINUTES = "limit_minutes"
    private const val KEY_DAILY_CAP_MINUTES = "daily_cap_minutes"
    private const val KEY_EXPLICITLY_EMPTY = "explicitly_empty"
    private const val KEY_PACKAGES = "packages"
    private const val KEY_HIDDEN_KEYS = "hidden_keys"
    private const val KEY_USAGE_DAY = "usage_day"
    private const val KEY_USAGE_SECONDS = "usage_seconds"
    private const val KEY_ACTIVE_PKG = "active_pkg"
    private const val KEY_ACTIVE_START_ELAPSED_MS = "active_start_elapsed_ms"
    private const val KEY_ACTIVE_DEADLINE_ELAPSED_MS = "active_deadline_elapsed_ms"
    private const val KEY_ACTIVE_HIT_DAILY_CAP = "active_hit_daily_cap"
    private const val CHANNEL_ID = "zenith_social_timer"
    private const val WARNING_NOTIFICATION_ID = 4220
    private const val CLOSED_NOTIFICATION_ID = 4221

    private val mainHandler = Handler(Looper.getMainLooper())
    private var activePackage: String? = null
    private var activeSessionStartedElapsedMs: Long = 0L
    private var activeWarningRunnable: Runnable? = null
    private var activeExpireRunnable: Runnable? = null
    @Volatile private var approvedBreathPausePackage: String? = null
    @Volatile private var approvedBreathPauseAtElapsedMs: Long = 0L
    @Volatile private var lastInterceptNoticeElapsedMs: Long = 0L

    fun markBreathPauseApproved(packageName: String) {
        approvedBreathPausePackage = packageName.trim()
        approvedBreathPauseAtElapsedMs = SystemClock.elapsedRealtime()
    }

    private fun consumeBreathPauseApproval(packageName: String): Boolean {
        val now = SystemClock.elapsedRealtime()
        val valid = SocialMediaTimerEngine.isBreathPauseApprovalValid(
            approvedPackage = approvedBreathPausePackage,
            approvedAtElapsedMs = approvedBreathPauseAtElapsedMs,
            targetPackage = packageName,
            nowElapsedMs = now,
        )
        if (valid) {
            approvedBreathPausePackage = null
            approvedBreathPauseAtElapsedMs = 0L
        }
        return valid
    }

    private fun openZenithWithExtra(service: AccessibilityService, extraKey: String, packageName: String) {
        service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)
        runCatching {
            val intent = android.content.Intent(service, com.zenith.launcher.MainActivity::class.java).apply {
                addFlags(
                    android.content.Intent.FLAG_ACTIVITY_NEW_TASK or
                        android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP or
                        android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP,
                )
                putExtra(extraKey, packageName)
            }
            service.startActivity(intent)
        }
    }

    private val _closedEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val closedEvents: SharedFlow<String> = _closedEvents.asSharedFlow()

    private val _dailyUsageSeconds = MutableStateFlow(0L)
    val dailyUsageSeconds: StateFlow<Long> = _dailyUsageSeconds.asStateFlow()

    fun syncSettings(
        context: Context,
        enabled: Boolean,
        limitMinutes: Int,
        customPackages: Set<String>,
        dailyCapMinutes: Int = 0,
        explicitlyEmpty: Boolean = false,
        hiddenKeys: Set<String> = emptySet(),
        breathPauseEnabled: Boolean = false,
    ) {
        val appCtx = context.applicationContext
        val safeMinutes = limitMinutes.coerceIn(1, 240)
        val safeDailyCap = dailyCapMinutes.coerceIn(0, 360)
        val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putBoolean(KEY_ENABLED, enabled)
            .putBoolean(KEY_BREATH_PAUSE_ENABLED, breathPauseEnabled)
            .putInt(KEY_LIMIT_MINUTES, safeMinutes)
            .putInt(KEY_DAILY_CAP_MINUTES, safeDailyCap)
            .putBoolean(KEY_EXPLICITLY_EMPTY, explicitlyEmpty)
            .putStringSet(KEY_PACKAGES, customPackages.toSet())
            .putStringSet(KEY_HIDDEN_KEYS, hiddenKeys.toSet())
            .apply()

        _dailyUsageSeconds.value = readDailyUsageSeconds(prefs)

        if (!enabled) {
            clearActiveSession(appCtx)
        }
        ZenithNotificationListenerService.syncSuppressedPackages(
            getSuppressedNotificationPackages(appCtx),
        )
    }

    /**
     * Dynamically resolves critical dialer, SMS, alarm, telephony, and emergency packages
     * that must never be hidden or time-limited, merged with static fallback seeds.
     */
    fun resolveProtectedPackages(context: Context): Set<String> {
        val appCtx = context.applicationContext
        val protected = SocialMediaTimerEngine.criticalSystemPackages.toMutableSet()
        runCatching {
            val tm = appCtx.getSystemService(Context.TELECOM_SERVICE) as? android.telecom.TelecomManager
            tm?.defaultDialerPackage?.takeIf { it.isNotBlank() }?.let { protected += it }
        }
        runCatching {
            android.provider.Telephony.Sms.getDefaultSmsPackage(appCtx)
                ?.takeIf { it.isNotBlank() }
                ?.let { protected += it }
        }
        runCatching {
            val alarmIntent = android.content.Intent(android.provider.AlarmClock.ACTION_SET_ALARM)
            appCtx.packageManager.queryIntentActivities(alarmIntent, 0).forEach { ri ->
                ri.activityInfo?.packageName?.takeIf { it.isNotBlank() }?.let { protected += it }
            }
        }
        return protected
    }

    fun getSuppressedNotificationPackages(context: Context): Set<String> {
        val appCtx = context.applicationContext
        val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val enabled = prefs.getBoolean(KEY_ENABLED, false)
        val dailyCapMinutes = prefs.getInt(KEY_DAILY_CAP_MINUTES, 0).coerceIn(0, 360)
        val explicitlyEmpty = prefs.getBoolean(KEY_EXPLICITLY_EMPTY, false)
        val customPackages = prefs.getStringSet(KEY_PACKAGES, emptySet()).orEmpty()
        val hiddenKeys = prefs.getStringSet(KEY_HIDDEN_KEYS, emptySet()).orEmpty()
        val usedSeconds = readDailyUsageSeconds(prefs)
        return SocialMediaTimerEngine.resolveSuppressedNotificationPackages(
            hiddenKeys = hiddenKeys,
            dailyUsedSeconds = usedSeconds,
            dailyCapMinutes = dailyCapMinutes,
            monitoredPackages = customPackages,
            explicitlyEmpty = explicitlyEmpty,
            socialTimerEnabled = enabled,
            protectedPackages = resolveProtectedPackages(appCtx),
        )
    }

    /**
     * Reconciles any active social-timer session persisted before process death or deep Doze,
     * committing elapsed time safely with a single monotonic clock (`elapsedRealtime()`).
     */
    internal fun reconcilePersistedSession(service: AccessibilityService) {
        val prefs = service.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val persistedPkg = prefs.getString(KEY_ACTIVE_PKG, null)?.takeIf { it.isNotBlank() } ?: return
        val startMs = prefs.getLong(KEY_ACTIVE_START_ELAPSED_MS, 0L)
        val deadlineMs = prefs.getLong(KEY_ACTIVE_DEADLINE_ELAPSED_MS, 0L)
        val nowMs = SystemClock.elapsedRealtime()
        if (startMs <= 0L || nowMs < startMs) {
            // Device rebooted (elapsedRealtime reset) — discard stale monotonic session cleanly.
            clearPersistedSession(prefs)
            return
        }
        val hitCapPersisted = prefs.getBoolean(KEY_ACTIVE_HIT_DAILY_CAP, false)
        val elapsedSec = ((minOf(nowMs, if (deadlineMs > startMs) deadlineMs else nowMs) - startMs) / 1000L)
            .coerceIn(0L, 4L * 3600L)
        if (elapsedSec > 0L) {
            addDailyUsageSeconds(service.applicationContext, elapsedSec)
        }
        clearPersistedSession(prefs)
        if (!isScreenInteractive(service)) {
            cancelNotifications(service)
            return
        }
        if (deadlineMs > startMs && nowMs >= deadlineMs) {
            cancelNotifications(service)
            ZenithNotificationListenerService.syncSuppressedPackages(
                getSuppressedNotificationPackages(service),
            )
            service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)
        } else if (deadlineMs > nowMs) {
            // Resume strictly with the remaining duration instead of resetting to a full session.
            val remainingMs = (deadlineMs - nowMs).coerceAtLeast(1000L)
            val limitMinutes = prefs.getInt(KEY_LIMIT_MINUTES, 15).coerceIn(1, 240)
            val dailyCapMinutes = prefs.getInt(KEY_DAILY_CAP_MINUTES, 0).coerceIn(0, 360)
            val appLabel = resolveAppLabel(service, persistedPkg)
            scheduleActiveSession(
                service = service,
                prefs = prefs,
                pkg = persistedPkg,
                appLabel = appLabel,
                effectiveLimitMs = remainingMs,
                limitMinutes = limitMinutes,
                dailyCapMinutes = dailyCapMinutes,
                hitDailyCap = hitCapPersisted,
            )
        } else {
            onForegroundPackageChanged(service, persistedPkg)
        }
    }

    fun refreshDailyUsage(context: Context) {
        val appCtx = context.applicationContext
        val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        _dailyUsageSeconds.value = readDailyUsageSeconds(prefs)
        ZenithNotificationListenerService.syncSuppressedPackages(
            getSuppressedNotificationPackages(appCtx),
        )
    }

    internal fun onForegroundPackageChanged(service: AccessibilityService, rawPackage: String?) {
        val pkg = rawPackage?.trim().orEmpty()
        if (pkg.isEmpty() || SocialMediaTimerEngine.isTransientOverlayPackage(pkg)) {
            return
        }

        val prefs = service.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val enabled = prefs.getBoolean(KEY_ENABLED, false)
        val breathPauseEnabled = prefs.getBoolean(KEY_BREATH_PAUSE_ENABLED, false)
        if (!enabled && !breathPauseEnabled) {
            clearActiveSession(service)
            return
        }

        val limitMinutes = prefs.getInt(KEY_LIMIT_MINUTES, 15).coerceIn(1, 240)
        val dailyCapMinutes = prefs.getInt(KEY_DAILY_CAP_MINUTES, 0).coerceIn(0, 360)
        val explicitlyEmpty = prefs.getBoolean(KEY_EXPLICITLY_EMPTY, false)
        val customPackages = prefs.getStringSet(KEY_PACKAGES, emptySet()).orEmpty()

        // Leaving a social app or opening a critical app commits elapsed session seconds & resets countdown
        val protectedPkgs = resolveProtectedPackages(service)
        if (pkg == service.packageName ||
            SocialMediaTimerEngine.isCriticalPackage(pkg, protectedPkgs) ||
            !SocialMediaTimerEngine.isMonitoredApp(pkg, customPackages, explicitlyEmpty)
        ) {
            clearActiveSession(service)
            return
        }

        // Still inside the same social media app: keep existing countdown running
        if (pkg == activePackage && activeExpireRunnable != null) {
            return
        }

        clearActiveSession(service)

        val usedTodaySec = readDailyUsageSeconds(prefs)
        val appLabel = resolveAppLabel(service, pkg)

        if (!isScreenInteractive(service)) {
            clearActiveSession(context = null)
            return
        }

        // If daily cumulative cap is already reached, immediately send user home & show limit dialog
        if (enabled && SocialMediaTimerEngine.isDailyCapReached(usedTodaySec, dailyCapMinutes)) {
            cancelNotifications(service)
            ZenithNotificationListenerService.syncSuppressedPackages(
                getSuppressedNotificationPackages(service),
            )
            openZenithWithExtra(service, EXTRA_BLOCKED_LIMIT_PKG, pkg)
            val capText = SocialMediaTimerEngine.formatLimitLabel(dailyCapMinutes)
            val msg = "Daily limit reached ($capText) — $appLabel and its notifications are locked until midnight"
            _closedEvents.tryEmit(msg)
            return
        }

        // Enforce Quick Breather even when a monitored app is opened via a system-shade notification
        // or external shortcut (outside Zenith's launcher grid).
        if (breathPauseEnabled && !consumeBreathPauseApproval(pkg)) {
            val nowMs = SystemClock.elapsedRealtime()
            if (SocialMediaTimerEngine.shouldSendLockoutNotice(nowMs, lastInterceptNoticeElapsedMs, cooldownMs = 1_500L)) {
                lastInterceptNoticeElapsedMs = nowMs
                openZenithWithExtra(service, EXTRA_BREATH_PAUSE_PKG, pkg)
            } else {
                service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)
            }
            return
        }

        if (!enabled) {
            return
        }

        val sessionLimitMs = limitMinutes * 60_000L
        val remainingDailyMs = if (dailyCapMinutes > 0) {
            SocialMediaTimerEngine.remainingDailySeconds(usedTodaySec, dailyCapMinutes) * 1000L
        } else {
            Long.MAX_VALUE
        }
        val effectiveLimitMs = minOf(sessionLimitMs, remainingDailyMs).coerceAtLeast(1000L)
        val hitDailyCap = dailyCapMinutes > 0 && remainingDailyMs <= sessionLimitMs
        scheduleActiveSession(
            service = service,
            prefs = prefs,
            pkg = pkg,
            appLabel = appLabel,
            effectiveLimitMs = effectiveLimitMs,
            limitMinutes = limitMinutes,
            dailyCapMinutes = dailyCapMinutes,
            hitDailyCap = hitDailyCap,
        )
    }

    private fun scheduleActiveSession(
        service: AccessibilityService,
        prefs: android.content.SharedPreferences,
        pkg: String,
        appLabel: String,
        effectiveLimitMs: Long,
        limitMinutes: Int,
        dailyCapMinutes: Int,
        hitDailyCap: Boolean,
    ) {
        activePackage = pkg
        val startedMs = SystemClock.elapsedRealtime()
        activeSessionStartedElapsedMs = startedMs
        prefs.edit()
            .putString(KEY_ACTIVE_PKG, pkg)
            .putLong(KEY_ACTIVE_START_ELAPSED_MS, startedMs)
            .putLong(KEY_ACTIVE_DEADLINE_ELAPSED_MS, startedMs + effectiveLimitMs)
            .putBoolean(KEY_ACTIVE_HIT_DAILY_CAP, hitDailyCap)
            .apply()

        if (effectiveLimitMs >= 180_000L) {
            val warningRunnable = Runnable {
                if (activePackage == pkg && isScreenInteractive(service)) {
                    val label = if (hitDailyCap) {
                        "${SocialMediaTimerEngine.formatLimitLabel(dailyCapMinutes)} daily cap"
                    } else {
                        "${SocialMediaTimerEngine.formatLimitLabel(limitMinutes)} limit"
                    }
                    postNotification(
                        context = service,
                        notificationId = WARNING_NOTIFICATION_ID,
                        title = "1 minute left in $appLabel",
                        body = "Zenith will close $appLabel in 1 minute ($label).",
                        timeoutAfterMs = 60_000L,
                    )
                }
            }
            activeWarningRunnable = warningRunnable
            mainHandler.postDelayed(warningRunnable, effectiveLimitMs - 60_000L)
        }

        val expireRunnable = Runnable {
            if (activePackage == pkg) {
                if (!isScreenInteractive(service)) {
                    // Screen was locked while in the app — clear session & notification without counting idle lock time
                    clearActiveSession(context = service, commitUsage = false)
                    return@Runnable
                }
                clearActiveSession(service)
                if (hitDailyCap) {
                    ZenithNotificationListenerService.syncSuppressedPackages(
                        getSuppressedNotificationPackages(service),
                    )
                }
                service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)
                val limitText = if (hitDailyCap) {
                    "${SocialMediaTimerEngine.formatLimitLabel(dailyCapMinutes)} daily cap"
                } else {
                    "${SocialMediaTimerEngine.formatLimitLabel(limitMinutes)} limit"
                }
                val message = if (hitDailyCap) {
                    "Time's up — $appLabel and its notifications are locked until midnight ($limitText)"
                } else {
                    "Time's up — closed $appLabel ($limitText)"
                }
                _closedEvents.tryEmit(message)
            }
        }
        activeExpireRunnable = expireRunnable
        mainHandler.postDelayed(expireRunnable, effectiveLimitMs)
    }

    fun cancelNotifications(context: Context) {
        val nm = NotificationManagerCompat.from(context.applicationContext)
        runCatching {
            nm.cancel(WARNING_NOTIFICATION_ID)
            nm.cancel(CLOSED_NOTIFICATION_ID)
        }
    }

    internal fun clearActiveSession(context: Context? = null, commitUsage: Boolean = true) {
        if (commitUsage && context != null && activePackage != null && activeSessionStartedElapsedMs > 0L) {
            val elapsedSec = ((SystemClock.elapsedRealtime() - activeSessionStartedElapsedMs) / 1000L)
                .coerceIn(0L, 4L * 3600L)
            if (elapsedSec > 0L) {
                addDailyUsageSeconds(context.applicationContext, elapsedSec)
            }
        }
        if (context != null) {
            cancelNotifications(context)
            clearPersistedSession(context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE))
        }
        activeWarningRunnable?.let { mainHandler.removeCallbacks(it) }
        activeExpireRunnable?.let { mainHandler.removeCallbacks(it) }
        activeWarningRunnable = null
        activeExpireRunnable = null
        activePackage = null
        activeSessionStartedElapsedMs = 0L
    }

    private fun clearPersistedSession(prefs: android.content.SharedPreferences) {
        prefs.edit()
            .remove(KEY_ACTIVE_PKG)
            .remove(KEY_ACTIVE_START_ELAPSED_MS)
            .remove(KEY_ACTIVE_DEADLINE_ELAPSED_MS)
            .remove(KEY_ACTIVE_HIT_DAILY_CAP)
            .apply()
    }

    private fun isScreenInteractive(context: Context): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return true
        return pm.isInteractive
    }

    private fun todayDayStamp(): Int {
        val cal = Calendar.getInstance()
        return cal.get(Calendar.YEAR) * 1000 + cal.get(Calendar.DAY_OF_YEAR)
    }

    private fun readDailyUsageSeconds(prefs: android.content.SharedPreferences): Long {
        val today = todayDayStamp()
        val storedDay = prefs.getInt(KEY_USAGE_DAY, -1)
        // Only reset when the clock moves FORWARD to a genuinely new day (blocks rollback bypass!)
        if (SocialMediaTimerEngine.shouldResetUsageForNewDay(today, storedDay)) return 0L
        return prefs.getLong(KEY_USAGE_SECONDS, 0L).coerceAtLeast(0L)
    }

    private fun addDailyUsageSeconds(context: Context, deltaSec: Long) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val today = todayDayStamp()
        val storedDay = prefs.getInt(KEY_USAGE_DAY, -1)
        val effectiveDay = maxOf(today, storedDay)
        val current = readDailyUsageSeconds(prefs)
        val updated = current + deltaSec
        prefs.edit()
            .putInt(KEY_USAGE_DAY, effectiveDay)
            .putLong(KEY_USAGE_SECONDS, updated)
            .apply()
        _dailyUsageSeconds.value = updated
        ZenithNotificationListenerService.syncSuppressedPackages(
            getSuppressedNotificationPackages(context),
        )
    }

    private fun resolveAppLabel(context: Context, packageName: String): String {
        return runCatching {
            val info = context.packageManager.getApplicationInfo(packageName, 0)
            context.packageManager.getApplicationLabel(info).toString().trim()
        }.getOrNull()?.takeIf { it.isNotEmpty() } ?: packageName.substringAfterLast('.')
    }

    private fun postNotification(
        context: Context,
        notificationId: Int,
        title: String,
        body: String,
        timeoutAfterMs: Long = 0L,
    ) {
        ensureChannel(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
        if (timeoutAfterMs > 0L) {
            builder.setTimeoutAfter(timeoutAfterMs)
        }
        val notification = builder.build()
        runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        }
    }

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Social Media Timer",
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = "Alerts when a monitored social media app approaches or reaches its viewing limit."
            }
            nm.createNotificationChannel(channel)
        }
    }
}
