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
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.RemoteInput
import androidx.core.content.ContextCompat
import com.zenith.launcher.MainActivity
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import java.util.Calendar

/**
 * Schedules sleep-safe interval reminders, the First Daily Baseline Check-In prompt
 * (with inline [RemoteInput] + `0 / None yet` + grace-period fallback), and audible
 * interval notifications with `Done` and `Skip` actions wired to safe dynamic recalculation.
 */
object HydrationReminderManager {

    const val CHANNEL_ID = "zenith_hydration_reminders_v2"
    const val ACTION_FIRST_CHECKIN = "com.zenith.launcher.ACTION_HYDRATION_FIRST_CHECKIN"
    const val ACTION_BASELINE_REPLY = "com.zenith.launcher.ACTION_HYDRATION_BASELINE_REPLY"
    const val ACTION_BASELINE_NONE = "com.zenith.launcher.ACTION_HYDRATION_BASELINE_NONE"
    const val ACTION_GRACE_FALLBACK = "com.zenith.launcher.ACTION_HYDRATION_GRACE_FALLBACK"
    const val ACTION_INTERVAL = "com.zenith.launcher.ACTION_HYDRATION_INTERVAL"
    const val ACTION_DONE = "com.zenith.launcher.ACTION_HYDRATION_DONE"
    const val ACTION_SKIP = "com.zenith.launcher.ACTION_HYDRATION_SKIP"
    const val ACTION_CHECKIN = "com.zenith.launcher.ACTION_HYDRATION_CHECKIN"
    const val ACTION_QUICK_LOG = "com.zenith.launcher.ACTION_HYDRATION_QUICK_LOG"
    const val ACTION_SNOOZE = "com.zenith.launcher.ACTION_HYDRATION_SNOOZE"

    const val KEY_TEXT_REPLY = "key_hydration_prior_intake"
    const val EXTRA_LOG_ML = "extra_log_ml"
    const val EXTRA_SLOT_ML = "extra_slot_ml"
    const val EXTRA_OPEN_HYDRATION_CHECKIN = "extra_open_hydration_checkin"

    private const val REQ_FIRST_CHECKIN = 4400
    private const val REQ_INTERVAL = 4401
    private const val REQ_CHECKIN = 4402
    private const val REQ_DONE = 4403
    private const val REQ_SKIP = 4404
    private const val REQ_BASELINE_REPLY = 4405
    private const val REQ_BASELINE_NONE = 4406
    private const val REQ_GRACE_FALLBACK = 4407

    private const val NOTIF_ID_INTERVAL = 4410
    private const val NOTIF_ID_CHECKIN = 4411

    private val _stateChangedEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 8)
    val stateChangedEvents: SharedFlow<Unit> = _stateChangedEvents.asSharedFlow()

    internal fun notifyStateChanged() {
        _stateChangedEvents.tryEmit(Unit)
    }

    fun syncSchedules(context: Context, profile: UserHydrationProfile, plan: DailyHydrationPlan) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        if (!profile.enabled) {
            cancelAll(context)
            return
        }
        ensureChannel(context)

        // 1. First Daily Baseline Check-In at user's exact configured First Daily Reminder Time
        val firstAt = nextOccurrenceMillis(profile.firstReminderMinutes)
        scheduleAlarm(am, firstAt, buildReceiverIntent(context, ACTION_FIRST_CHECKIN, REQ_FIRST_CHECKIN))

        // 2. Next active interval reminder with exact target volume (respecting bedtime taper cutoff)
        val firstSlot = plan.slots.firstOrNull()
        val nextMin = plan.nextReminderMinute
        if (nextMin != null && plan.remainingMl > 0 && firstSlot != null && !firstSlot.isTaperZone) {
            val triggerAt = nextOccurrenceMillis(nextMin)
            val pi = buildIntervalIntent(context, firstSlot.suggestedMl)
            am.cancel(pi)
            scheduleAlarm(am, triggerAt, pi)
        } else if (nextMin != null && plan.remainingMl > 0 && firstSlot != null) {
            // Pre-bed taper slot still scheduled safely
            val triggerAt = nextOccurrenceMillis(nextMin)
            val pi = buildIntervalIntent(context, firstSlot.suggestedMl)
            am.cancel(pi)
            scheduleAlarm(am, triggerAt, pi)
        } else {
            am.cancel(buildReceiverIntent(context, ACTION_INTERVAL, REQ_INTERVAL))
        }

        // 3. Optional Midday Check-In prompt (distinct from First Daily Reminder if set differently)
        if (profile.checkInMinutes != profile.firstReminderMinutes) {
            val checkInAt = nextOccurrenceMillis(profile.checkInMinutes)
            scheduleAlarm(am, checkInAt, buildReceiverIntent(context, ACTION_CHECKIN, REQ_CHECKIN))
        } else {
            am.cancel(buildReceiverIntent(context, ACTION_CHECKIN, REQ_CHECKIN))
        }
    }

    fun scheduleGraceFallback(context: Context, graceMinutes: Int) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val triggerAt = System.currentTimeMillis() + graceMinutes.coerceIn(10, 90) * 60_000L
        scheduleAlarm(am, triggerAt, buildReceiverIntent(context, ACTION_GRACE_FALLBACK, REQ_GRACE_FALLBACK))
    }

    fun cancelGraceFallback(context: Context) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        am.cancel(buildReceiverIntent(context, ACTION_GRACE_FALLBACK, REQ_GRACE_FALLBACK))
    }

    fun scheduleSnooze(context: Context, minutes: Int = 20) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val triggerAt = System.currentTimeMillis() + minutes * 60_000L
        scheduleAlarm(am, triggerAt, buildReceiverIntent(context, ACTION_INTERVAL, REQ_INTERVAL))
    }

    fun cancelAll(context: Context) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        am.cancel(buildReceiverIntent(context, ACTION_FIRST_CHECKIN, REQ_FIRST_CHECKIN))
        am.cancel(buildReceiverIntent(context, ACTION_INTERVAL, REQ_INTERVAL))
        am.cancel(buildReceiverIntent(context, ACTION_CHECKIN, REQ_CHECKIN))
        am.cancel(buildReceiverIntent(context, ACTION_GRACE_FALLBACK, REQ_GRACE_FALLBACK))
    }

    /**
     * Posts the First Daily Reminder (Baseline Check-In) asking how much water the user has
     * already consumed today, with inline [RemoteInput] reply, `0 / None yet`, and tap-to-open dialog.
     */
    fun postFirstDailyCheckInNotification(
        context: Context,
        profile: UserHydrationProfile,
        plan: DailyHydrationPlan,
    ) {
        if (!canPostNotifications(context) || isQuietDndActive(context)) return
        ensureChannel(context)

        val unitHint = if (profile.unit == HydrationUnit.IMPERIAL) "oz" else "mL"
        val targetLabel = HydrationCalculator.formatVolume(plan.breakdown.totalTargetMl, profile.unit)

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

        // Inline RemoteInput action (Android requires FLAG_MUTABLE on RemoteInput PendingIntent)
        val remoteInput = RemoteInput.Builder(KEY_TEXT_REPLY)
            .setLabel("Enter $unitHint consumed so far (e.g. 0 or 250)")
            .build()
        val replyFlags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
        val replyPending = PendingIntent.getBroadcast(
            context,
            REQ_BASELINE_REPLY,
            Intent(context, HydrationReminderReceiver::class.java).apply {
                action = ACTION_BASELINE_REPLY
            },
            replyFlags,
        )
        val replyAction = NotificationCompat.Action.Builder(
            0,
            "Enter $unitHint",
            replyPending,
        ).addRemoteInput(remoteInput).setAllowGeneratedReplies(false).build()

        val noneYetPending = PendingIntent.getBroadcast(
            context,
            REQ_BASELINE_NONE,
            Intent(context, HydrationReminderReceiver::class.java).apply {
                action = ACTION_BASELINE_NONE
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val body = "How much water have you had so far today? Reply with $unitHint or tap \"0 / None yet\" to pace your $targetLabel goal safely until bedtime taper."
        val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle("Morning Hydration Check-In")
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setSound(soundUri)
            .setDefaults(NotificationCompat.DEFAULT_SOUND or NotificationCompat.DEFAULT_VIBRATE)
            .setContentIntent(openPending)
            .setAutoCancel(true)
            .addAction(replyAction)
            .addAction(0, "0 / None yet", noneYetPending)
            .build()

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        nm?.notify(NOTIF_ID_CHECKIN, notification)
    }

    /**
     * Posts a subsequent interval reminder displaying the exact volume to drink for this slot
     * with audible sound and two clear action buttons: **Done** and **Skip**.
     */
    fun postIntervalNotification(
        context: Context,
        profile: UserHydrationProfile,
        plan: DailyHydrationPlan,
        explicitSlotMl: Int? = null,
    ) {
        if (!canPostNotifications(context) || isQuietDndActive(context)) return
        ensureChannel(context)

        val suggestedMl = (explicitSlotMl?.takeIf { it > 0 }
            ?: plan.slots.firstOrNull()?.suggestedMl
            ?: profile.vesselSmallMl).coerceIn(HydrationCalculator.MIN_INTERVAL_ML, HydrationCalculator.MAX_INTERVAL_ML)

        val exactAmountLabel = HydrationCalculator.formatVolume(suggestedMl, profile.unit)
        val progressLine = "${HydrationCalculator.formatVolume(plan.consumedMl, profile.unit)} / " +
            "${HydrationCalculator.formatVolume(plan.breakdown.totalTargetMl, profile.unit)} today"
        val remainingLine = HydrationCalculator.formatVolume(plan.remainingMl, profile.unit)
        val body = buildString {
            append("Drink $exactAmountLabel now ($progressLine · $remainingLine left).")
            plan.advisoryMessage?.let { adv ->
                append("\n")
                append(adv)
            }
        }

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

        val donePending = PendingIntent.getBroadcast(
            context,
            REQ_DONE,
            Intent(context, HydrationReminderReceiver::class.java).apply {
                action = ACTION_DONE
                putExtra(EXTRA_SLOT_ML, suggestedMl)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val skipPending = PendingIntent.getBroadcast(
            context,
            REQ_SKIP,
            Intent(context, HydrationReminderReceiver::class.java).apply {
                action = ACTION_SKIP
                putExtra(EXTRA_SLOT_ML, suggestedMl)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle("Hydration Reminder · Drink $exactAmountLabel")
            .setContentText("Drink $exactAmountLabel now ($progressLine)")
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setSound(soundUri)
            .setDefaults(NotificationCompat.DEFAULT_SOUND or NotificationCompat.DEFAULT_VIBRATE)
            .setContentIntent(openPending)
            .setAutoCancel(true)
            .addAction(0, "Done ($exactAmountLabel)", donePending)
            .addAction(0, "Skip", skipPending)
            .build()

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        nm?.notify(NOTIF_ID_INTERVAL, notification)
    }

    fun postDailyCheckInNotification(context: Context, profile: UserHydrationProfile, plan: DailyHydrationPlan) {
        postFirstDailyCheckInNotification(context, profile, plan)
    }

    fun dismissNotifications(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        nm.cancel(NOTIF_ID_INTERVAL)
        nm.cancel(NOTIF_ID_CHECKIN)
    }

    private fun scheduleAlarm(am: AlarmManager, triggerAtMillis: Long, pi: PendingIntent) {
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

    private fun buildIntervalIntent(context: Context, slotMl: Int): PendingIntent {
        val intent = Intent(context, HydrationReminderReceiver::class.java).apply {
            action = ACTION_INTERVAL
            putExtra(EXTRA_SLOT_ML, slotMl)
        }
        return PendingIntent.getBroadcast(
            context,
            REQ_INTERVAL,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                val defaultSound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                val audioAttrs = AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                    .build()
                val ch = NotificationChannel(
                    CHANNEL_ID,
                    "Smart Hydration Reminders",
                    NotificationManager.IMPORTANCE_HIGH,
                ).apply {
                    description = "Audible sleep-safe water reminders with Done/Skip and daily baseline check-in"
                    setSound(defaultSound, audioAttrs)
                    enableVibration(true)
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
            HydrationReminderManager.ACTION_FIRST_CHECKIN -> {
                val consumed = repo.todayLogsFlow.value.sumOf { it.amountMl }
                val plan = HydrationScheduler.buildPlan(
                    profile = profile,
                    consumedMl = consumed,
                    nowMinuteOfDay = nowMin,
                    skippedCountToday = repo.skippedCountToday(),
                    baselineCheckInCompletedToday = repo.isBaselineCompletedToday(),
                )
                HydrationReminderManager.postFirstDailyCheckInNotification(context, profile, plan)
                // If user doesn't reply within the grace period, treat prior intake as 0 and start intervals
                HydrationReminderManager.scheduleGraceFallback(context, profile.checkInGraceMinutes)
                HydrationReminderManager.syncSchedules(context, profile, plan)
            }

            HydrationReminderManager.ACTION_BASELINE_REPLY -> {
                val rawText = RemoteInput.getResultsFromIntent(intent)
                    ?.getCharSequence(HydrationReminderManager.KEY_TEXT_REPLY)
                    ?.toString()
                    .orEmpty()
                val parsedMl = HydrationCalculator.parseVolumeInputToMl(rawText, profile.unit) ?: 0
                repo.recordBaselineCheckIn(parsedMl)
                HydrationReminderManager.cancelGraceFallback(context)
                HydrationReminderManager.dismissNotifications(context)
                val updatedPlan = HydrationScheduler.buildPlan(
                    profile = profile,
                    consumedMl = repo.todayLogsFlow.value.sumOf { it.amountMl },
                    nowMinuteOfDay = nowMin,
                    lastDrinkMinutesAgo = if (parsedMl > 0) 20 else null,
                    lastDrinkAmountMl = parsedMl,
                    skippedCountToday = repo.skippedCountToday(),
                    baselineCheckInCompletedToday = true,
                )
                HydrationReminderManager.syncSchedules(context, profile, updatedPlan)
                HydrationReminderManager.notifyStateChanged()
            }

            HydrationReminderManager.ACTION_BASELINE_NONE -> {
                repo.recordBaselineCheckIn(0)
                HydrationReminderManager.cancelGraceFallback(context)
                HydrationReminderManager.dismissNotifications(context)
                val updatedPlan = HydrationScheduler.buildPlan(
                    profile = profile,
                    consumedMl = repo.todayLogsFlow.value.sumOf { it.amountMl },
                    nowMinuteOfDay = nowMin,
                    skippedCountToday = repo.skippedCountToday(),
                    baselineCheckInCompletedToday = true,
                )
                HydrationReminderManager.syncSchedules(context, profile, updatedPlan)
                HydrationReminderManager.notifyStateChanged()
            }

            HydrationReminderManager.ACTION_GRACE_FALLBACK -> {
                // Only apply grace-period 0 mL assumption if the user has not responded yet today
                if (!repo.isBaselineCompletedToday()) {
                    val consumed = repo.todayLogsFlow.value.sumOf { it.amountMl }
                    val plan = HydrationScheduler.buildPlan(
                        profile = profile,
                        consumedMl = consumed,
                        nowMinuteOfDay = nowMin,
                        skippedCountToday = repo.skippedCountToday(),
                        baselineCheckInCompletedToday = true,
                    )
                    if (plan.remainingMl > 0) {
                        HydrationReminderManager.postIntervalNotification(context, profile, plan)
                    }
                    HydrationReminderManager.syncSchedules(context, profile, plan)
                    HydrationReminderManager.notifyStateChanged()
                }
            }

            HydrationReminderManager.ACTION_DONE,
            HydrationReminderManager.ACTION_QUICK_LOG -> {
                val amount = intent.getIntExtra(
                    HydrationReminderManager.EXTRA_SLOT_ML,
                    intent.getIntExtra(HydrationReminderManager.EXTRA_LOG_ML, profile.vesselSmallMl),
                )
                repo.recordSlotDone(amountMl = amount)
                HydrationReminderManager.cancelGraceFallback(context)
                HydrationReminderManager.dismissNotifications(context)
                val consumed = repo.todayLogsFlow.value.sumOf { it.amountMl }
                val updatedPlan = HydrationScheduler.buildPlan(
                    profile = profile,
                    consumedMl = consumed,
                    nowMinuteOfDay = nowMin,
                    lastDrinkMinutesAgo = 0,
                    lastDrinkAmountMl = amount,
                    skippedCountToday = repo.skippedCountToday(),
                    baselineCheckInCompletedToday = true,
                )
                HydrationReminderManager.syncSchedules(context, profile, updatedPlan)
                HydrationReminderManager.notifyStateChanged()
            }

            HydrationReminderManager.ACTION_SKIP -> {
                val missedMl = intent.getIntExtra(HydrationReminderManager.EXTRA_SLOT_ML, profile.vesselSmallMl)
                val skippedCount = repo.recordSlotSkipped(missedMl = missedMl)
                HydrationReminderManager.dismissNotifications(context)
                val consumed = repo.todayLogsFlow.value.sumOf { it.amountMl }
                // Immediately recalculate remaining slots safely with strict healthy min/max caps
                val updatedPlan = HydrationScheduler.buildPlan(
                    profile = profile,
                    consumedMl = consumed,
                    nowMinuteOfDay = nowMin,
                    skippedCountToday = skippedCount,
                    justSkipped = true,
                    baselineCheckInCompletedToday = true,
                )
                HydrationReminderManager.syncSchedules(context, profile, updatedPlan)
                HydrationReminderManager.notifyStateChanged()
            }

            HydrationReminderManager.ACTION_SNOOZE -> {
                HydrationReminderManager.dismissNotifications(context)
                HydrationReminderManager.scheduleSnooze(context, minutes = 20)
            }

            HydrationReminderManager.ACTION_INTERVAL -> {
                val slotMl = intent.getIntExtra(HydrationReminderManager.EXTRA_SLOT_ML, 0)
                    .takeIf { it > 0 }
                val consumed = repo.todayLogsFlow.value.sumOf { it.amountMl }
                val plan = HydrationScheduler.buildPlan(
                    profile = profile,
                    consumedMl = consumed,
                    nowMinuteOfDay = nowMin,
                    skippedCountToday = repo.skippedCountToday(),
                    baselineCheckInCompletedToday = true,
                )
                if (plan.remainingMl > 0) {
                    HydrationReminderManager.postIntervalNotification(
                        context = context,
                        profile = profile,
                        plan = plan,
                        explicitSlotMl = slotMl,
                    )
                }
                HydrationReminderManager.syncSchedules(context, profile, plan)
            }

            HydrationReminderManager.ACTION_CHECKIN -> {
                val consumed = repo.todayLogsFlow.value.sumOf { it.amountMl }
                val plan = HydrationScheduler.buildPlan(
                    profile = profile,
                    consumedMl = consumed,
                    nowMinuteOfDay = nowMin,
                    skippedCountToday = repo.skippedCountToday(),
                    baselineCheckInCompletedToday = repo.isBaselineCompletedToday(),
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
                    skippedCountToday = repo.skippedCountToday(),
                    baselineCheckInCompletedToday = repo.isBaselineCompletedToday(),
                )
                HydrationReminderManager.syncSchedules(context, profile, plan)
            }
        }
    }
}
