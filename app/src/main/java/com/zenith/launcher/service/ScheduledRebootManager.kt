package com.zenith.launcher.service

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.zenith.launcher.MainActivity
import com.zenith.launcher.R
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/**
 * Pure-Kotlin scheduling math and Android AlarmManager coordinator for Zenith's
 * Daily Scheduled Reboot prompt.
 *
 * Note on Android OS security: non-system/unrooted apps are blocked by Android from
 * silently invoking a hardware reboot. At the user's chosen time each day, Zenith posts
 * a high-priority 1-tap "Open Restart Menu" notification that launches Android's native
 * Power/Restart dialog via [ZenithAccessibilityService.openPowerDialog].
 */
object ScheduledRebootManager {

    const val ACTION_DAILY_REBOOT_TRIGGER = "com.zenith.launcher.ACTION_DAILY_REBOOT_TRIGGER"
    const val EXTRA_OPEN_POWER_DIALOG = "com.zenith.launcher.EXTRA_OPEN_POWER_DIALOG"

    private const val PREFS_NAME = "zenith_reboot_schedule_mirror"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_HOUR = "hour"
    private const val KEY_MINUTE = "minute"
    private const val ALARM_REQUEST_CODE = 4209
    private const val NOTIFICATION_ID = 4210
    private const val CHANNEL_ID = "zenith_daily_reboot"

    /**
     * Computes the next future epoch millisecond matching [hour]:[minute] in [timeZone].
     * Always advances to tomorrow if today's slot is <= [nowMillis].
     */
    fun computeNextTriggerMillis(
        hour: Int,
        minute: Int,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
    ): Long {
        val safeHour = hour.coerceIn(0, 23)
        val safeMinute = minute.coerceIn(0, 59)
        val cal = Calendar.getInstance(timeZone).apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, safeHour)
            set(Calendar.MINUTE, safeMinute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= nowMillis) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        return cal.timeInMillis
    }

    fun formatScheduleTime(hour: Int, minute: Int, use24Hour: Boolean): String {
        val safeHour = hour.coerceIn(0, 23)
        val safeMinute = minute.coerceIn(0, 59)
        return if (use24Hour) {
            String.format(Locale.US, "%02d:%02d", safeHour, safeMinute)
        } else {
            val suffix = if (safeHour < 12) "AM" else "PM"
            val h12 = when {
                safeHour == 0 -> 12
                safeHour > 12 -> safeHour - 12
                else -> safeHour
            }
            String.format(Locale.US, "%d:%02d %s", h12, safeMinute, suffix)
        }
    }

    fun syncSchedule(context: Context, enabled: Boolean, hour: Int, minute: Int) {
        val appCtx = context.applicationContext
        val safeHour = hour.coerceIn(0, 23)
        val safeMinute = minute.coerceIn(0, 59)

        appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_ENABLED, enabled)
            .putInt(KEY_HOUR, safeHour)
            .putInt(KEY_MINUTE, safeMinute)
            .apply()

        if (enabled) {
            scheduleNextAlarm(appCtx, safeHour, safeMinute)
        } else {
            cancelAlarm(appCtx)
        }
    }

    internal fun restoreScheduleFromMirror(context: Context) {
        val appCtx = context.applicationContext
        val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (!prefs.getBoolean(KEY_ENABLED, false)) return
        val hour = prefs.getInt(KEY_HOUR, 3)
        val minute = prefs.getInt(KEY_MINUTE, 0)
        scheduleNextAlarm(appCtx, hour, minute)
    }

    internal fun scheduleNextAlarm(context: Context, hour: Int, minute: Int) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val triggerAtMillis = computeNextTriggerMillis(hour, minute)
        val pendingIntent = buildAlarmPendingIntent(context)

        runCatching {
            val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                alarmManager.canScheduleExactAlarms()
            } else {
                true
            }
            if (canExact) {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent,
                )
            } else {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent,
                )
            }
        }
    }

    private fun cancelAlarm(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        runCatching {
            alarmManager.cancel(buildAlarmPendingIntent(context))
        }
    }

    private fun buildAlarmPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, ScheduledRebootReceiver::class.java).apply {
            action = ACTION_DAILY_REBOOT_TRIGGER
        }
        return PendingIntent.getBroadcast(
            context,
            ALARM_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    internal fun showRebootPromptNotification(context: Context) {
        ensureNotificationChannel(context)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        val openPowerIntent = Intent(context, MainActivity::class.java).apply {
            action = Intent.ACTION_MAIN
            addCategory(Intent.CATEGORY_HOME)
            putExtra(EXTRA_OPEN_POWER_DIALOG, true)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        val contentPending = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID,
            openPowerIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Scheduled Daily Reboot")
            .setContentText("Tap to open Android's Restart menu now.")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(contentPending)
            .addAction(0, "Open Restart Menu", contentPending)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
        }
    }

    private fun ensureNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Daily Reboot Schedule",
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = "Daily 1-tap reminder to restart your device at your scheduled time."
            }
            nm.createNotificationChannel(channel)
        }
    }
}

class ScheduledRebootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        when (intent?.action) {
            Intent.ACTION_BOOT_COMPLETED -> {
                ScheduledRebootManager.restoreScheduleFromMirror(context)
            }
            ScheduledRebootManager.ACTION_DAILY_REBOOT_TRIGGER -> {
                // Re-arm for tomorrow first so the daily cycle never stops
                ScheduledRebootManager.restoreScheduleFromMirror(context)
                ScheduledRebootManager.showRebootPromptNotification(context)
            }
        }
    }
}
