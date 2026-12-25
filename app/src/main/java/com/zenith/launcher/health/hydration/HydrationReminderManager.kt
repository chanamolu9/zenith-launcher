package com.zenith.launcher.health.hydration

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
import androidx.core.content.ContextCompat
import com.zenith.launcher.MainActivity
import java.util.Calendar

/**
 * Schedules sleep-safe interval reminders & the user's Daily Check-In prompt via AlarmManager
 * and renders actionable notifications with inline `Log 250 mL`, `Log 500 mL`, and `Snooze 20m` buttons.
 */
object HydrationReminderManager {

    const val CHANNEL_ID = "zenith_hydration_reminders"
    const val ACTION_INTERVAL = "com.zenith.launcher.ACTION_HYDRATION_INTERVAL"
    const val ACTION_CHECKIN = "com.zenith.launcher.ACTION_HYDRATION_CHECKIN"
    const val ACTION_QUICK_LOG = "com.zenith.launcher.ACTION_HYDRATION_QUICK_LOG"
    const val ACTION_SNOOZE = "com.zenith.launcher.ACTION_HYDRATION_SNOOZE"

    const val EXTRA_LOG_ML = "extra_log_ml"
    const val EXTRA_OPEN_HYDRATION_CHECKIN = "extra_open_hydration_checkin"

    private const val REQ_INTERVAL = 4401
    private const val REQ_CHECKIN = 4402
    private const val REQ_LOG_SMALL = 4403
    private const val REQ_LOG_MED = 4404
    private const val REQ_SNOOZE = 4405
    private const val NOTIF_ID_INTERVAL = 4410
    private const val NOTIF_ID_CHECKIN = 4411

    fun syncSchedules(context: Context, profile: UserHydrationProfile, plan: DailyHydrationPlan) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        if (!profile.enabled) {
            cancelAll(context)
            return
        }
        ensureChannel(context)

        // 1. Next active interval reminder (respecting bedtime taper cutoff!)
        val nextMin = plan.nextReminderMinute
        if (nextMin != null && plan.remainingMl > 0) {
            val triggerAt = nextOccurrenceMillis(nextMin)
            scheduleAlarm(context, am, triggerAt, buildReceiverIntent(context, ACTION_INTERVAL, REQ_INTERVAL))
        } else {
            am.cancel(buildReceiverIntent(context, ACTION_INTERVAL, REQ_INTERVAL))
        }

        // 2. Daily Check-In prompt at user's exact configured time
        val checkInAt = nextOccurrenceMillis(profile.checkInMinutes)
        scheduleAlarm(context, am, checkInAt, buildReceiverIntent(context, ACTION_CHECKIN, REQ_CHECKIN))
    }

    fun scheduleSnooze(context: Context, minutes: Int = 20) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val triggerAt = System.currentTimeMillis() + minutes * 60_000L
        scheduleAlarm(context, am, triggerAt, buildReceiverIntent(context, ACTION_INTERVAL, REQ_INTERVAL))
    }

    fun cancelAll(context: Context) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        am.cancel(buildReceiverIntent(context, ACTION_INTERVAL, REQ_INTERVAL))
        am.cancel(buildReceiverIntent(context, ACTION_CHECKIN, REQ_CHECKIN))
    }

    fun postIntervalNotification(context: Context, profile: UserHydrationProfile, plan: DailyHydrationPlan) {
        if (!canPostNotifications(context) || isQuietDndActive(context)) return
        ensureChannel(context)

        val smallMl = profile.vesselSmallMl
        val medMl = profile.vesselMediumMl
        val suggested = plan.slots.firstOrNull()?.suggestedMl ?: smallMl
        val progressLine = "${HydrationCalculator.formatVolume(plan.consumedMl, profile.unit)} / " +
            "${HydrationCalculator.formatVolume(plan.breakdown.totalTargetMl, profile.unit)} today"
        val body = plan.advisoryMessage
            ?: "Time for a steady ${HydrationCalculator.formatVolume(suggested, profile.unit)} sip ($progressLine)."

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_OPEN_HYDRATION_CHECKIN, true)
        }
        val openPending = PendingIntent.getActivity(
            context,
            NOTIF_ID_INTERVAL,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val logSmallPending = PendingIntent.getBroadcast(
            context,
            REQ_LOG_SMALL,
            Intent(context, HydrationReminderReceiver::class.java).apply {
                action = ACTION_QUICK_LOG
                putExtra(EXTRA_LOG_ML, smallMl)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val logMedPending = PendingIntent.getBroadcast(
            context,
            REQ_LOG_MED,
            Intent(context, HydrationReminderReceiver::class.java).apply {
                action = ACTION_QUICK_LOG
                putExtra(EXTRA_LOG_ML, medMl)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val snoozePending = PendingIntent.getBroadcast(
            context,
            REQ_SNOOZE,
            Intent(context, HydrationReminderReceiver::class.java).apply {
                action = ACTION_SNOOZE
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle("Hydration Check · ${HydrationCalculator.formatVolume(suggested, profile.unit)}")
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(openPending)
            .setAutoCancel(true)
            .addAction(0, "Log ${HydrationCalculator.formatVolume(smallMl, profile.unit)}", logSmallPending)
            .addAction(0, "Log ${HydrationCalculator.formatVolume(medMl, profile.unit)}", logMedPending)
            .addAction(0, "Snooze 20m", snoozePending)
            .build()

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        nm?.notify(NOTIF_ID_INTERVAL, notification)
    }

    fun postDailyCheckInNotification(context: Context, profile: UserHydrationProfile, plan: DailyHydrationPlan) {
        if (!canPostNotifications(context) || isQuietDndActive(context)) return
        ensureChannel(context)

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_OPEN_HYDRATION_CHECKIN, true)
        }
        val openPending = PendingIntent.getActivity(
            context,
            NOTIF_ID_CHECKIN,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val body = "When did you last drink water & how much have you had so far? Tap to update your sleep-safe pace (${HydrationCalculator.formatVolume(plan.consumedMl, profile.unit)} logged)."
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle("Daily Hydration Check-In")
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(openPending)
            .setAutoCancel(true)
            .build()

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        nm?.notify(NOTIF_ID_CHECKIN, notification)
    }

    fun dismissNotifications(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        nm.cancel(NOTIF_ID_INTERVAL)
        nm.cancel(NOTIF_ID_CHECKIN)
    }

    private fun scheduleAlarm(context: Context, am: AlarmManager, triggerAtMillis: Long, pi: PendingIntent) {
        val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching { am.canScheduleExactAlarms() }.getOrDefault(false)
        } else {
            true
        }
        runCatching {
            if (canExact) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
            }
        }
    }

    private fun nextOccurrenceMillis(minuteOfDay: Int): Long {
        val now = Calendar.getInstance()
        val target = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, (minuteOfDay / 60).coerceIn(0, 23))
            set(Calendar.MINUTE, (minuteOfDay % 60).coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (target.timeInMillis <= now.timeInMillis + 15_000L) {
            target.add(Calendar.DAY_OF_YEAR, 1)
        }
        return target.timeInMillis
    }

    private fun buildReceiverIntent(context: Context, action: String, reqCode: Int): PendingIntent {
        val intent = Intent(context, HydrationReminderReceiver::class.java).apply { this.action = action }
        return PendingIntent.getBroadcast(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                val ch = NotificationChannel(
                    CHANNEL_ID,
                    "Smart Hydration Reminders",
                    NotificationManager.IMPORTANCE_DEFAULT,
                ).apply {
                    description = "Sleep-safe water reminders and daily hydration check-in prompts"
                }
                nm.createNotificationChannel(ch)
            }
        }
    }

    private fun canPostNotifications(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    private fun isQuietDndActive(context: Context): Boolean {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return false
        return nm.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL
    }
}

class HydrationReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val repo = HydrationRepository(context)
        val profile = repo.currentProfile
        if (!profile.enabled) return

        val cal = Calendar.getInstance()
        val nowMin = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)

        when (action) {
            HydrationReminderManager.ACTION_QUICK_LOG -> {
                val amount = intent.getIntExtra(HydrationReminderManager.EXTRA_LOG_ML, profile.vesselSmallMl)
                repo.logWater(amountMl = amount, source = "notification")
                HydrationReminderManager.dismissNotifications(context)
                val consumed = repo.todayLogsFlow.value.sumOf { it.amountMl }
                val updatedPlan = HydrationScheduler.buildPlan(
                    profile = profile,
                    consumedMl = consumed,
                    nowMinuteOfDay = nowMin,
                    lastDrinkMinutesAgo = 0,
                    lastDrinkAmountMl = amount,
                )
                HydrationReminderManager.syncSchedules(context, profile, updatedPlan)
            }
            HydrationReminderManager.ACTION_SNOOZE -> {
                HydrationReminderManager.dismissNotifications(context)
                HydrationReminderManager.scheduleSnooze(context, minutes = 20)
            }
            HydrationReminderManager.ACTION_INTERVAL -> {
                val consumed = repo.todayLogsFlow.value.sumOf { it.amountMl }
                val plan = HydrationScheduler.buildPlan(
                    profile = profile,
                    consumedMl = consumed,
                    nowMinuteOfDay = nowMin,
                )
                if (plan.remainingMl > 0) {
                    HydrationReminderManager.postIntervalNotification(context, profile, plan)
                }
                HydrationReminderManager.syncSchedules(context, profile, plan)
            }
            HydrationReminderManager.ACTION_CHECKIN -> {
                val consumed = repo.todayLogsFlow.value.sumOf { it.amountMl }
                val plan = HydrationScheduler.buildPlan(
                    profile = profile,
                    consumedMl = consumed,
                    nowMinuteOfDay = nowMin,
                )
                HydrationReminderManager.postDailyCheckInNotification(context, profile, plan)
                HydrationReminderManager.syncSchedules(context, profile, plan)
            }
            Intent.ACTION_BOOT_COMPLETED -> {
                val consumed = repo.todayLogsFlow.value.sumOf { it.amountMl }
                val plan = HydrationScheduler.buildPlan(
                    profile = profile,
                    consumedMl = consumed,
                    nowMinuteOfDay = nowMin,
                )
                HydrationReminderManager.syncSchedules(context, profile, plan)
            }
        }
    }
}
