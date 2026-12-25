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
import com.zenith.launcher.data.BirthdayRepository
import com.zenith.launcher.util.BirthdayEngine
import com.zenith.launcher.util.ContactBirthday
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Schedules daily and per-contact Birthday wish reminders via Android AlarmManager.
 * Survives device reboots via BOOT_COMPLETED and opens Zenith's Send Birthday Wish submenu
 * in one tap when the user's selected wish time arrives.
 */
object BirthdayReminderManager {

    const val ACTION_BIRTHDAY_DAILY_CHECK = "com.zenith.launcher.ACTION_BIRTHDAY_DAILY_CHECK"
    const val ACTION_BIRTHDAY_CONTACT_WISH = "com.zenith.launcher.ACTION_BIRTHDAY_CONTACT_WISH"
    const val EXTRA_CONTACT_ID = "com.zenith.launcher.EXTRA_BIRTHDAY_CONTACT_ID"
    const val EXTRA_CONTACT_NAME = "com.zenith.launcher.EXTRA_BIRTHDAY_CONTACT_NAME"

    private const val PREFS_NAME = "zenith_birthday_reminders_mirror"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_HOUR = "hour"
    private const val KEY_MINUTE = "minute"
    private const val DAILY_ALARM_REQUEST_CODE = 4301
    private const val CONTACT_ALARM_BASE_CODE = 4400
    private const val NOTIFICATION_BASE_ID = 4310
    private const val CHANNEL_ID = "zenith_birthday_wishes"

    fun syncSchedule(
        context: Context,
        enabled: Boolean,
        defaultHour: Int,
        defaultMinute: Int,
        contacts: List<ContactBirthday> = emptyList(),
    ) {
        val appCtx = context.applicationContext
        val safeHour = defaultHour.coerceIn(0, 23)
        val safeMinute = defaultMinute.coerceIn(0, 59)

        appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_ENABLED, enabled)
            .putInt(KEY_HOUR, safeHour)
            .putInt(KEY_MINUTE, safeMinute)
            .apply()

        if (enabled) {
            scheduleDailyCheckAlarm(appCtx, safeHour, safeMinute)
            contacts.forEach { contact ->
                val ch = contact.customWishHour
                val cm = contact.customWishMinute
                if (ch != null && cm != null) {
                    scheduleContactWishAlarm(appCtx, contact, ch, cm)
                }
            }
        } else {
            cancelDailyCheckAlarm(appCtx)
        }
    }

    fun scheduleContactWishAlarm(
        context: Context,
        contact: ContactBirthday,
        hour: Int,
        minute: Int,
    ) {
        val appCtx = context.applicationContext
        val alarmManager = appCtx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val triggerAtMillis = BirthdayEngine.computeNextContactWishTriggerMillis(
            birthdayMonth = contact.month,
            birthdayDay = contact.day,
            hour = hour,
            minute = minute,
        )
        val pending = buildContactPendingIntent(appCtx, contact.contactId, contact.displayName)
        scheduleAlarmSafely(alarmManager, triggerAtMillis, pending)
    }

    internal fun restoreScheduleFromMirror(context: Context) {
        val appCtx = context.applicationContext
        val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (!prefs.getBoolean(KEY_ENABLED, true)) return
        val hour = prefs.getInt(KEY_HOUR, 9)
        val minute = prefs.getInt(KEY_MINUTE, 0)
        scheduleDailyCheckAlarm(appCtx, hour, minute)
    }

    internal fun scheduleDailyCheckAlarm(context: Context, hour: Int, minute: Int) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val triggerAtMillis = ScheduledRebootManager.computeNextTriggerMillis(hour, minute)
        val pending = buildDailyPendingIntent(context)
        scheduleAlarmSafely(alarmManager, triggerAtMillis, pending)
    }

    private fun cancelDailyCheckAlarm(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        runCatching { alarmManager.cancel(buildDailyPendingIntent(context)) }
    }

    private fun scheduleAlarmSafely(
        alarmManager: AlarmManager,
        triggerAtMillis: Long,
        pendingIntent: PendingIntent,
    ) {
        runCatching {
            val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                alarmManager.canScheduleExactAlarms()
            } else {
                true
            }
            if (canExact) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
            }
        }
    }

    private fun buildDailyPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, BirthdayReminderReceiver::class.java).apply {
            action = ACTION_BIRTHDAY_DAILY_CHECK
        }
        return PendingIntent.getBroadcast(
            context,
            DAILY_ALARM_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun buildContactPendingIntent(
        context: Context,
        contactId: String,
        contactName: String,
    ): PendingIntent {
        val reqCode = CONTACT_ALARM_BASE_CODE + (contactId.hashCode() and 0x0FFF)
        val intent = Intent(context, BirthdayReminderReceiver::class.java).apply {
            action = ACTION_BIRTHDAY_CONTACT_WISH
            putExtra(EXTRA_CONTACT_ID, contactId)
            putExtra(EXTRA_CONTACT_NAME, contactName)
        }
        return PendingIntent.getBroadcast(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    internal fun showBirthdayWishNotification(
        context: Context,
        contactId: String,
        contactName: String,
    ) {
        ensureChannel(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        val notifId = NOTIFICATION_BASE_ID + (contactId.hashCode() and 0x03FF)
        val openWishIntent = Intent(context, MainActivity::class.java).apply {
            action = Intent.ACTION_MAIN
            addCategory(Intent.CATEGORY_HOME)
            putExtra(EXTRA_CONTACT_ID, contactId)
            putExtra(EXTRA_CONTACT_NAME, contactName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        val contentPending = PendingIntent.getActivity(
            context,
            notifId,
            openWishIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("\uD83C\uDF82 Today is $contactName's Birthday!")
            .setContentText("Tap to send your Birthday wishes now.")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(contentPending)
            .addAction(0, "Send Birthday Wish", contentPending)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(notifId, notification)
        }
    }

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Birthday Wishes",
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = "Reminds you at your chosen time to send Birthday wishes to contacts."
            }
            nm.createNotificationChannel(channel)
        }
    }
}

class BirthdayReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        when (intent?.action) {
            Intent.ACTION_BOOT_COMPLETED -> {
                BirthdayReminderManager.restoreScheduleFromMirror(context)
            }
            BirthdayReminderManager.ACTION_BIRTHDAY_CONTACT_WISH -> {
                val id = intent.getStringExtra(BirthdayReminderManager.EXTRA_CONTACT_ID).orEmpty()
                val name = intent.getStringExtra(BirthdayReminderManager.EXTRA_CONTACT_NAME).orEmpty()
                if (id.isNotEmpty() && name.isNotEmpty()) {
                    BirthdayReminderManager.showBirthdayWishNotification(context, id, name)
                }
            }
            BirthdayReminderManager.ACTION_BIRTHDAY_DAILY_CHECK -> {
                BirthdayReminderManager.restoreScheduleFromMirror(context)
                val pendingResult = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val repo = BirthdayRepository(context.applicationContext)
                        val todays = repo.loadContactBirthdays().filter { it.isToday }
                        todays.forEach { contact ->
                            BirthdayReminderManager.showBirthdayWishNotification(
                                context = context.applicationContext,
                                contactId = contact.contactId,
                                contactName = contact.displayName,
                            )
                        }
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
        }
    }
}
