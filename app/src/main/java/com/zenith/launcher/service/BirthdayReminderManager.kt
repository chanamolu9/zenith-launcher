package com.zenith.launcher.service

import android.Manifest
import android.app.Activity
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.telephony.SmsManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.zenith.launcher.MainActivity
import com.zenith.launcher.R
import com.zenith.launcher.data.BirthdayRepository
import com.zenith.launcher.data.SettingsCodec
import com.zenith.launcher.util.BirthdayEngine
import com.zenith.launcher.util.ContactBirthday
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch

/**
 * Coordinates scheduled Birthday wish notifications for explicitly toggled-on contacts.
 *
 * When a contact's toggle is ON, Zenith fires an exact-time notification on their birthday
 * with a fresh yearly-rotating message draft. Tapping the notification opens the user's
 * selected messaging app (WhatsApp, Google Messages, Telegram, Instagram, etc.) pre-filled
 * with the contact and drafted message so the user simply taps Send.
 */
object BirthdayReminderManager {

    const val ACTION_BIRTHDAY_DAILY_CHECK = "com.zenith.launcher.ACTION_BIRTHDAY_DAILY_CHECK"
    const val ACTION_BIRTHDAY_CONTACT_WISH = "com.zenith.launcher.ACTION_BIRTHDAY_CONTACT_WISH"
    const val ACTION_BIRTHDAY_SNOOZE_FIRE = "com.zenith.launcher.ACTION_BIRTHDAY_SNOOZE_FIRE"
    const val ACTION_BIRTHDAY_SMS_SENT = "com.zenith.launcher.ACTION_BIRTHDAY_SMS_SENT"
    const val EXTRA_CONTACT_ID = "com.zenith.launcher.EXTRA_BIRTHDAY_CONTACT_ID"
    const val EXTRA_CONTACT_NAME = "com.zenith.launcher.EXTRA_BIRTHDAY_CONTACT_NAME"
    const val EXTRA_DIRECT_OPEN_APP = "com.zenith.launcher.EXTRA_BIRTHDAY_DIRECT_OPEN_APP"
    const val EXTRA_OPEN_SNOOZE_PICKER = "com.zenith.launcher.EXTRA_BIRTHDAY_OPEN_SNOOZE_PICKER"
    const val EXTRA_SENT_YEAR = "com.zenith.launcher.EXTRA_BIRTHDAY_SENT_YEAR"
    const val EXTRA_AUTO_SENT = "com.zenith.launcher.EXTRA_BIRTHDAY_AUTO_SENT"
    const val EXTRA_FINAL_PART = "com.zenith.launcher.EXTRA_BIRTHDAY_FINAL_PART"

    val SNOOZE_PRESET_MINUTES: List<Int> = listOf(10, 20, 30, 45, 60)

    private const val PREFS_NAME = "zenith_birthday_reminders_mirror"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_HOUR = "hour"
    private const val KEY_MINUTE = "minute"
    private const val KEY_CUSTOM_TIMES = "custom_times"
    private const val KEY_CUSTOM_MESSAGES = "custom_messages"
    private const val KEY_DEFAULT_CHANNEL = "default_channel"
    private const val KEY_CUSTOM_CHANNELS = "custom_channels"
    private const val KEY_ENABLED_CONTACT_IDS = "enabled_contact_ids"
    private const val KEY_SENT_YEARS = "sent_years"
    private const val KEY_NOTIFIED_YEARS = "notified_years"

    private const val DAILY_ALARM_REQUEST_CODE = 4301
    private const val CONTACT_ALARM_BASE_CODE = 4400
    private const val SMS_SENT_BASE_CODE = 4800
    private const val NOTIFICATION_BASE_ID = 4310
    private const val EDIT_ACTION_BASE_CODE = 5310
    private const val SNOOZE_ACTION_BASE_CODE = 5810
    private const val SNOOZE_ALARM_BASE_CODE = 6310
    private const val CHANNEL_ID = "zenith_birthday_wishes"

    private val _smsStatusEvents = MutableSharedFlow<BirthdaySmsEvent>(extraBufferCapacity = 8)
    val smsStatusEvents: SharedFlow<BirthdaySmsEvent> = _smsStatusEvents.asSharedFlow()

    data class BirthdaySmsEvent(
        val contactId: String,
        val contactName: String,
        val year: Int,
        val success: Boolean,
        val autoSent: Boolean,
        val errorReason: String? = null,
    )

    fun normalizePhoneNumber(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        val hasLeadingPlus = trimmed.startsWith("+")
        val digits = trimmed.filter { it.isDigit() }
        if (digits.isEmpty()) return ""
        return if (hasLeadingPlus) "+$digits" else digits
    }

    fun clearSentYearForContact(context: Context, contactId: String) {
        val appCtx = context.applicationContext
        clearSentForYear(appCtx, contactId)
        clearNotifiedForYear(appCtx, contactId)
    }

    fun syncSchedule(
        context: Context,
        enabled: Boolean,
        defaultHour: Int,
        defaultMinute: Int,
        customWishTimes: Map<String, String> = emptyMap(),
        customWishMessages: Map<String, String> = emptyMap(),
        defaultChannel: String = BirthdayEngine.CHANNEL_SMS_AUTO,
        customWishChannels: Map<String, String> = emptyMap(),
        enabledContactIds: Set<String> = emptySet(),
        sentYearsFromSettings: Map<String, Int> = emptyMap(),
        contacts: List<ContactBirthday> = emptyList(),
    ) {
        val appCtx = context.applicationContext
        val safeHour = defaultHour.coerceIn(0, 23)
        val safeMinute = defaultMinute.coerceIn(0, 59)

        val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val mergedSentYears = mergeSentYears(
            SettingsCodec.decodeIntMap(prefs.getString(KEY_SENT_YEARS, null)),
            sentYearsFromSettings,
        )

        prefs.edit()
            .putBoolean(KEY_ENABLED, enabled)
            .putInt(KEY_HOUR, safeHour)
            .putInt(KEY_MINUTE, safeMinute)
            .putString(KEY_CUSTOM_TIMES, SettingsCodec.encodeMap(customWishTimes))
            .putString(KEY_CUSTOM_MESSAGES, SettingsCodec.encodeMap(customWishMessages))
            .putString(KEY_DEFAULT_CHANNEL, defaultChannel.ifBlank { BirthdayEngine.CHANNEL_SMS_AUTO })
            .putString(KEY_CUSTOM_CHANNELS, SettingsCodec.encodeMap(customWishChannels))
            .putStringSet(KEY_ENABLED_CONTACT_IDS, enabledContactIds.toSet())
            .putString(KEY_SENT_YEARS, SettingsCodec.encodeIntMap(mergedSentYears))
            .apply()

        if (enabled && enabledContactIds.isNotEmpty()) {
            scheduleDailyCheckAlarm(appCtx, safeHour, safeMinute)
            contacts.forEach { contact ->
                if (contact.contactId in enabledContactIds) {
                    val targetHour = contact.customWishHour ?: safeHour
                    val targetMinute = contact.customWishMinute ?: safeMinute
                    scheduleContactWishAlarm(appCtx, contact, targetHour, targetMinute)
                } else {
                    cancelContactWishAlarm(appCtx, contact.contactId, contact.displayName)
                }
            }
        } else {
            cancelDailyCheckAlarm(appCtx)
            contacts.forEach { contact ->
                cancelContactWishAlarm(appCtx, contact.contactId, contact.displayName)
            }
        }
    }

    /**
     * Checks today's birthdays and posts a 1-tap Birthday Wish notification for any toggled-on
     * contact whose scheduled time has arrived today and who hasn't been notified yet this year.
     */
    fun dispatchDueBirthdayNotifications(
        context: Context,
        contacts: List<ContactBirthday>,
        enabled: Boolean,
        defaultHour: Int,
        defaultMinute: Int,
        customWishMessages: Map<String, String>,
        defaultChannel: String = BirthdayEngine.CHANNEL_SMS_AUTO,
        customWishChannels: Map<String, String> = emptyMap(),
        enabledContactIds: Set<String> = emptySet(),
        sentYearsFromSettings: Map<String, Int> = emptyMap(),
    ) {
        if (!enabled || enabledContactIds.isEmpty()) return
        val appCtx = context.applicationContext
        val thisYear = BirthdayEngine.currentYear()
        val sentYears = readMergedSentYears(appCtx, sentYearsFromSettings)
        val notifiedYears = readNotifiedYears(appCtx)
        val repo = BirthdayRepository(appCtx)

        contacts.forEach { contact ->
            if (contact.contactId !in enabledContactIds) return@forEach
            val alreadyHandled = maxOf(
                contact.lastSentYear,
                sentYears[contact.contactId] ?: 0,
                notifiedYears[contact.contactId] ?: 0,
            )
            val targetHour = contact.customWishHour ?: defaultHour
            val targetMinute = contact.customWishMinute ?: defaultMinute
            val isDue = BirthdayEngine.shouldAutoSendForContact(
                contact = contact.copy(phoneNumber = contact.phoneNumber ?: "notify"),
                enabledContactIds = enabledContactIds,
                globalEnabled = enabled,
                autoSendEnabled = true,
                lastSentYear = alreadyHandled,
                scheduledHour = targetHour,
                scheduledMinute = targetMinute,
            )
            if (isDue) {
                val effectiveChannel = (customWishChannels[contact.contactId]
                    ?: contact.preferredChannel
                    ?: defaultChannel).ifBlank { BirthdayEngine.CHANNEL_SMS_AUTO }
                val appLabel = repo.resolveChannelLabel(effectiveChannel, emptyList())
                val draft = BirthdayEngine.resolveWishMessage(
                    contactName = contact.displayName,
                    customMessage = customWishMessages[contact.contactId] ?: contact.customWishMessage,
                    year = thisYear,
                    contactKey = contact.contactId,
                )
                markNotifiedForYear(appCtx, contact.contactId, thisYear)
                showBirthdayWishNotification(
                    context = appCtx,
                    contactId = contact.contactId,
                    contactName = contact.displayName,
                    viaAppLabel = appLabel,
                    draftMessage = draft,
                )
            }
        }
    }

    /**
     * Direct SMS helper (retained for manual SMS sends when user has granted SEND_SMS).
     */
    @Synchronized
    fun sendBirthdaySmsDirectly(
        context: Context,
        contactId: String,
        contactName: String,
        phoneNumber: String,
        message: String,
        year: Int = BirthdayEngine.currentYear(),
        autoSent: Boolean = false,
        allowResendSameYear: Boolean = false,
    ): Boolean {
        val appCtx = context.applicationContext
        val cleanedPhone = normalizePhoneNumber(phoneNumber)
        val cleanedMsg = message.trim()
        if (cleanedPhone.isEmpty() || cleanedMsg.isEmpty()) return false
        if (!hasSmsPermission(appCtx)) return false

        if (!allowResendSameYear && isMarkedSentForYear(appCtx, contactId, year)) {
            return false
        }

        val smsManager = resolveSmsManager(appCtx) ?: return false
        markSentForYear(appCtx, contactId, year)

        return runCatching {
            val parts = smsManager.divideMessage(cleanedMsg)
            if (parts.size <= 1) {
                val sentPi = buildSmsSentPendingIntent(
                    context = appCtx,
                    contactId = contactId,
                    contactName = contactName,
                    year = year,
                    autoSent = autoSent,
                    partIndex = 0,
                    isFinalPart = true,
                )
                smsManager.sendTextMessage(cleanedPhone, null, cleanedMsg, sentPi, null)
            } else {
                val sentIntents = ArrayList<PendingIntent>(parts.size)
                for (i in parts.indices) {
                    sentIntents.add(
                        buildSmsSentPendingIntent(
                            context = appCtx,
                            contactId = contactId,
                            contactName = contactName,
                            year = year,
                            autoSent = autoSent,
                            partIndex = i,
                            isFinalPart = i == parts.lastIndex,
                        ),
                    )
                }
                smsManager.sendMultipartTextMessage(cleanedPhone, null, parts, sentIntents, null)
            }
            true
        }.getOrElse { err ->
            clearSentForYear(appCtx, contactId)
            _smsStatusEvents.tryEmit(
                BirthdaySmsEvent(
                    contactId = contactId,
                    contactName = contactName,
                    year = year,
                    success = false,
                    autoSent = autoSent,
                    errorReason = err.message ?: "Unable to hand off SMS to carrier",
                ),
            )
            false
        }
    }

    fun readMirrorSentYears(context: Context): Map<String, Int> {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return SettingsCodec.decodeIntMap(prefs.getString(KEY_SENT_YEARS, null))
    }

    fun hasSmsPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.SEND_SMS) ==
            PackageManager.PERMISSION_GRANTED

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

    fun cancelContactWishAlarm(
        context: Context,
        contactId: String,
        contactName: String = "",
    ) {
        val appCtx = context.applicationContext
        val alarmManager = appCtx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pending = buildContactPendingIntent(appCtx, contactId, contactName)
        runCatching { alarmManager.cancel(pending) }
    }

    internal suspend fun restoreAllSchedulesFromMirror(context: Context) {
        val appCtx = context.applicationContext
        val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (!prefs.getBoolean(KEY_ENABLED, true)) return
        val enabledIds = prefs.getStringSet(KEY_ENABLED_CONTACT_IDS, emptySet()).orEmpty()
        if (enabledIds.isEmpty()) return

        val defaultHour = prefs.getInt(KEY_HOUR, 9)
        val defaultMinute = prefs.getInt(KEY_MINUTE, 0)
        scheduleDailyCheckAlarm(appCtx, defaultHour, defaultMinute)

        val customTimes = SettingsCodec.decodeMap(prefs.getString(KEY_CUSTOM_TIMES, null))
        val repo = BirthdayRepository(appCtx)
        val contacts = repo.loadContactBirthdays(customWishTimes = customTimes)
        contacts.forEach { contact ->
            if (contact.contactId in enabledIds) {
                scheduleContactWishAlarm(
                    appCtx,
                    contact,
                    contact.customWishHour ?: defaultHour,
                    contact.customWishMinute ?: defaultMinute,
                )
            }
        }
    }

    internal suspend fun handleContactAlarmTrigger(
        context: Context,
        contactId: String,
    ) {
        val appCtx = context.applicationContext
        val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (!prefs.getBoolean(KEY_ENABLED, true)) return

        val enabledIds = prefs.getStringSet(KEY_ENABLED_CONTACT_IDS, emptySet()).orEmpty()
        if (contactId !in enabledIds) return

        val defaultHour = prefs.getInt(KEY_HOUR, 9)
        val defaultMinute = prefs.getInt(KEY_MINUTE, 0)
        val customTimes = SettingsCodec.decodeMap(prefs.getString(KEY_CUSTOM_TIMES, null))
        val customMessages = SettingsCodec.decodeMap(prefs.getString(KEY_CUSTOM_MESSAGES, null))
        val defaultChannel = prefs.getString(KEY_DEFAULT_CHANNEL, BirthdayEngine.CHANNEL_SMS_AUTO)
            ?.ifBlank { BirthdayEngine.CHANNEL_SMS_AUTO } ?: BirthdayEngine.CHANNEL_SMS_AUTO
        val customChannels = SettingsCodec.decodeMap(prefs.getString(KEY_CUSTOM_CHANNELS, null))
        val sentYears = SettingsCodec.decodeIntMap(prefs.getString(KEY_SENT_YEARS, null))

        val repo = BirthdayRepository(appCtx)
        val contacts = repo.loadContactBirthdays(
            customWishTimes = customTimes,
            customWishMessages = customMessages,
            customWishChannels = customChannels,
            sentYearsByContact = sentYears,
        )
        val contact = contacts.firstOrNull { it.contactId == contactId } ?: return

        // Re-arm for next year while this contact remains toggled on
        scheduleContactWishAlarm(
            appCtx,
            contact,
            contact.customWishHour ?: defaultHour,
            contact.customWishMinute ?: defaultMinute,
        )

        val thisYear = BirthdayEngine.currentYear()
        if (!contact.isToday) return
        if (isMarkedSentForYear(appCtx, contact.contactId, thisYear) ||
            isMarkedNotifiedForYear(appCtx, contact.contactId, thisYear)
        ) {
            return
        }

        val effectiveChannel = (customChannels[contact.contactId] ?: defaultChannel)
            .ifBlank { BirthdayEngine.CHANNEL_SMS_AUTO }
        val appLabel = repo.resolveChannelLabel(effectiveChannel, emptyList())
        val draft = BirthdayEngine.resolveWishMessage(
            contactName = contact.displayName,
            customMessage = contact.customWishMessage,
            year = thisYear,
            contactKey = contact.contactId,
        )
        markNotifiedForYear(appCtx, contact.contactId, thisYear)
        showBirthdayWishNotification(
            context = appCtx,
            contactId = contact.contactId,
            contactName = contact.displayName,
            viaAppLabel = appLabel,
            draftMessage = draft,
        )
    }

    internal suspend fun handleDailyCheckTrigger(context: Context) {
        val appCtx = context.applicationContext
        val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (!prefs.getBoolean(KEY_ENABLED, true)) return

        val enabledIds = prefs.getStringSet(KEY_ENABLED_CONTACT_IDS, emptySet()).orEmpty()
        if (enabledIds.isEmpty()) return

        val defaultHour = prefs.getInt(KEY_HOUR, 9)
        val defaultMinute = prefs.getInt(KEY_MINUTE, 0)
        scheduleDailyCheckAlarm(appCtx, defaultHour, defaultMinute)

        val customTimes = SettingsCodec.decodeMap(prefs.getString(KEY_CUSTOM_TIMES, null))
        val customMessages = SettingsCodec.decodeMap(prefs.getString(KEY_CUSTOM_MESSAGES, null))
        val defaultChannel = prefs.getString(KEY_DEFAULT_CHANNEL, BirthdayEngine.CHANNEL_SMS_AUTO)
            ?.ifBlank { BirthdayEngine.CHANNEL_SMS_AUTO } ?: BirthdayEngine.CHANNEL_SMS_AUTO
        val customChannels = SettingsCodec.decodeMap(prefs.getString(KEY_CUSTOM_CHANNELS, null))
        val sentYears = SettingsCodec.decodeIntMap(prefs.getString(KEY_SENT_YEARS, null))

        val repo = BirthdayRepository(appCtx)
        val contacts = repo.loadContactBirthdays(
            customWishTimes = customTimes,
            customWishMessages = customMessages,
            customWishChannels = customChannels,
            sentYearsByContact = sentYears,
        )

        dispatchDueBirthdayNotifications(
            context = appCtx,
            contacts = contacts,
            enabled = true,
            defaultHour = defaultHour,
            defaultMinute = defaultMinute,
            customWishMessages = customMessages,
            defaultChannel = defaultChannel,
            customWishChannels = customChannels,
            enabledContactIds = enabledIds,
            sentYearsFromSettings = sentYears,
        )
    }

    internal fun handleSmsSentResult(
        context: Context,
        contactId: String,
        contactName: String,
        year: Int,
        autoSent: Boolean,
        resultCode: Int,
        isFinalPart: Boolean = true,
    ) {
        val appCtx = context.applicationContext
        val ok = resultCode == Activity.RESULT_OK
        if (ok) {
            if (!isFinalPart) return
            markSentForYear(appCtx, contactId, year)
            _smsStatusEvents.tryEmit(
                BirthdaySmsEvent(
                    contactId = contactId,
                    contactName = contactName,
                    year = year,
                    success = true,
                    autoSent = autoSent,
                ),
            )
        } else {
            val reason = describeSmsError(resultCode)
            clearSentForYear(appCtx, contactId)
            _smsStatusEvents.tryEmit(
                BirthdaySmsEvent(
                    contactId = contactId,
                    contactName = contactName,
                    year = year,
                    success = false,
                    autoSent = autoSent,
                    errorReason = reason,
                ),
            )
        }
    }

    private fun describeSmsError(resultCode: Int): String = when (resultCode) {
        SmsManager.RESULT_ERROR_NO_SERVICE -> "No cellular service"
        SmsManager.RESULT_ERROR_RADIO_OFF -> "Airplane mode / cellular radio off"
        SmsManager.RESULT_ERROR_NULL_PDU -> "Carrier rejected message format"
        SmsManager.RESULT_ERROR_LIMIT_EXCEEDED -> "SMS rate limit reached"
        SmsManager.RESULT_ERROR_SHORT_CODE_NOT_ALLOWED,
        SmsManager.RESULT_ERROR_SHORT_CODE_NEVER_ALLOWED -> "Short code blocked by carrier"
        SmsManager.RESULT_ERROR_GENERIC_FAILURE -> "Carrier delivery failure (check SIM / number format)"
        else -> "Carrier error code $resultCode"
    }

    internal fun showBirthdayWishNotification(
        context: Context,
        contactId: String,
        contactName: String,
        viaAppLabel: String,
        draftMessage: String,
    ) {
        ensureChannel(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        val notifId = NOTIFICATION_BASE_ID + (contactId.hashCode() and 0x03FF)
        val openDirectIntent = Intent(context, MainActivity::class.java).apply {
            action = Intent.ACTION_MAIN
            addCategory(Intent.CATEGORY_HOME)
            putExtra(EXTRA_CONTACT_ID, contactId)
            putExtra(EXTRA_CONTACT_NAME, contactName)
            putExtra(EXTRA_DIRECT_OPEN_APP, true)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        val directPending = PendingIntent.getActivity(
            context,
            notifId,
            openDirectIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val snoozeIntent = Intent(context, MainActivity::class.java).apply {
            action = Intent.ACTION_MAIN
            addCategory(Intent.CATEGORY_HOME)
            putExtra(EXTRA_CONTACT_ID, contactId)
            putExtra(EXTRA_CONTACT_NAME, contactName)
            putExtra(EXTRA_OPEN_SNOOZE_PICKER, true)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        val snoozePending = PendingIntent.getActivity(
            context,
            SNOOZE_ACTION_BASE_CODE + (contactId.hashCode() and 0x03FF),
            snoozeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val editIntent = Intent(context, MainActivity::class.java).apply {
            action = Intent.ACTION_MAIN
            addCategory(Intent.CATEGORY_HOME)
            putExtra(EXTRA_CONTACT_ID, contactId)
            putExtra(EXTRA_CONTACT_NAME, contactName)
            putExtra(EXTRA_DIRECT_OPEN_APP, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        val editPending = PendingIntent.getActivity(
            context,
            EDIT_ACTION_BASE_CODE + (contactId.hashCode() and 0x03FF),
            editIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val shortBody = "Tap to open $viaAppLabel with this year's drafted wish."
        val expandedBody = "Tap to open $viaAppLabel with this year's draft:\n\"$draftMessage\""

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notif_birthday_cake)
            .setContentTitle("\uD83C\uDF82 Today is $contactName's Birthday!")
            .setContentText(shortBody)
            .setStyle(NotificationCompat.BigTextStyle().bigText(expandedBody))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(directPending)
            .addAction(0, "Open $viaAppLabel", directPending)
            .addAction(0, "Snooze", snoozePending)
            .addAction(0, "Edit Draft", editPending)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(notifId, notification)
        }
    }

    fun computeSnoozeTriggerMillis(
        nowMillis: Long,
        snoozeMinutes: Int,
    ): Long {
        val safeMinutes = snoozeMinutes.coerceIn(1, 240)
        return nowMillis + safeMinutes * 60_000L
    }

    fun scheduleSnoozeReminder(
        context: Context,
        contactId: String,
        contactName: String,
        snoozeMinutes: Int,
        nowMillis: Long = System.currentTimeMillis(),
    ): Long {
        val appCtx = context.applicationContext
        val notifId = NOTIFICATION_BASE_ID + (contactId.hashCode() and 0x03FF)
        runCatching { NotificationManagerCompat.from(appCtx).cancel(notifId) }

        val triggerAtMillis = computeSnoozeTriggerMillis(nowMillis, snoozeMinutes)
        val alarmManager = appCtx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
        if (alarmManager != null) {
            val pending = buildSnoozePendingIntent(appCtx, contactId, contactName)
            scheduleAlarmSafely(alarmManager, triggerAtMillis, pending)
        }
        return triggerAtMillis
    }

    internal suspend fun handleSnoozeAlarmTrigger(
        context: Context,
        contactId: String,
        fallbackName: String,
    ) {
        val appCtx = context.applicationContext
        val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (!prefs.getBoolean(KEY_ENABLED, true)) return

        val customTimes = SettingsCodec.decodeMap(prefs.getString(KEY_CUSTOM_TIMES, null))
        val customMessages = SettingsCodec.decodeMap(prefs.getString(KEY_CUSTOM_MESSAGES, null))
        val defaultChannel = prefs.getString(KEY_DEFAULT_CHANNEL, BirthdayEngine.CHANNEL_SMS_AUTO)
            ?.ifBlank { BirthdayEngine.CHANNEL_SMS_AUTO } ?: BirthdayEngine.CHANNEL_SMS_AUTO
        val customChannels = SettingsCodec.decodeMap(prefs.getString(KEY_CUSTOM_CHANNELS, null))
        val sentYears = SettingsCodec.decodeIntMap(prefs.getString(KEY_SENT_YEARS, null))

        val repo = BirthdayRepository(appCtx)
        val contacts = repo.loadContactBirthdays(
            customWishTimes = customTimes,
            customWishMessages = customMessages,
            customWishChannels = customChannels,
            sentYearsByContact = sentYears,
        )
        val contact = contacts.firstOrNull { it.contactId == contactId }
        val displayName = contact?.displayName ?: fallbackName.ifBlank { "Friend" }
        val effectiveChannel = (customChannels[contactId] ?: contact?.preferredChannel ?: defaultChannel)
            .ifBlank { BirthdayEngine.CHANNEL_SMS_AUTO }
        val appLabel = repo.resolveChannelLabel(effectiveChannel, emptyList())
        val draft = BirthdayEngine.resolveWishMessage(
            contactName = displayName,
            customMessage = contact?.customWishMessage ?: customMessages[contactId],
            year = BirthdayEngine.currentYear(),
            contactKey = contactId,
        )
        showBirthdayWishNotification(
            context = appCtx,
            contactId = contactId,
            contactName = displayName,
            viaAppLabel = appLabel,
            draftMessage = draft,
        )
    }

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Birthday Wishes",
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = "Reminds you on toggled contacts' birthdays so you can open your chosen app with a fresh yearly draft."
            }
            nm.createNotificationChannel(channel)
        }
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

    @Suppress("DEPRECATION")
    private fun resolveSmsManager(context: Context): SmsManager? {
        val defaultSubId = runCatching { SmsManager.getDefaultSmsSubscriptionId() }
            .getOrDefault(android.telephony.SubscriptionManager.INVALID_SUBSCRIPTION_ID)
        val hasValidSub = defaultSubId != android.telephony.SubscriptionManager.INVALID_SUBSCRIPTION_ID
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val base = context.getSystemService(SmsManager::class.java) ?: return null
            if (hasValidSub) {
                runCatching { base.createForSubscriptionId(defaultSubId) }.getOrDefault(base)
            } else {
                base
            }
        } else {
            if (hasValidSub) {
                runCatching { SmsManager.getSmsManagerForSubscriptionId(defaultSubId) }
                    .getOrDefault(SmsManager.getDefault())
            } else {
                SmsManager.getDefault()
            }
        }
    }

    private fun readMergedSentYears(context: Context, extra: Map<String, Int>): Map<String, Int> {
        val mirror = readMirrorSentYears(context)
        return mergeSentYears(mirror, extra)
    }

    private fun mergeSentYears(a: Map<String, Int>, b: Map<String, Int>): Map<String, Int> {
        val merged = a.toMutableMap()
        b.forEach { (id, year) ->
            val existing = merged[id] ?: 0
            if (year > existing) merged[id] = year
        }
        return merged
    }

    private fun isMarkedSentForYear(context: Context, contactId: String, year: Int): Boolean {
        val map = readMirrorSentYears(context)
        return (map[contactId] ?: 0) >= year
    }

    private fun markSentForYear(context: Context, contactId: String, year: Int) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val map = SettingsCodec.decodeIntMap(prefs.getString(KEY_SENT_YEARS, null)).toMutableMap()
        if ((map[contactId] ?: 0) < year) {
            map[contactId] = year
            prefs.edit().putString(KEY_SENT_YEARS, SettingsCodec.encodeIntMap(map)).apply()
        }
    }

    private fun clearSentForYear(context: Context, contactId: String) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val map = SettingsCodec.decodeIntMap(prefs.getString(KEY_SENT_YEARS, null)).toMutableMap()
        if (map.remove(contactId) != null) {
            prefs.edit().putString(KEY_SENT_YEARS, SettingsCodec.encodeIntMap(map)).apply()
        }
    }

    private fun readNotifiedYears(context: Context): Map<String, Int> {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return SettingsCodec.decodeIntMap(prefs.getString(KEY_NOTIFIED_YEARS, null))
    }

    private fun isMarkedNotifiedForYear(context: Context, contactId: String, year: Int): Boolean {
        return (readNotifiedYears(context)[contactId] ?: 0) >= year
    }

    private fun markNotifiedForYear(context: Context, contactId: String, year: Int) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val map = SettingsCodec.decodeIntMap(prefs.getString(KEY_NOTIFIED_YEARS, null)).toMutableMap()
        if ((map[contactId] ?: 0) < year) {
            map[contactId] = year
            prefs.edit().putString(KEY_NOTIFIED_YEARS, SettingsCodec.encodeIntMap(map)).apply()
        }
    }

    private fun clearNotifiedForYear(context: Context, contactId: String) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val map = SettingsCodec.decodeIntMap(prefs.getString(KEY_NOTIFIED_YEARS, null)).toMutableMap()
        if (map.remove(contactId) != null) {
            prefs.edit().putString(KEY_NOTIFIED_YEARS, SettingsCodec.encodeIntMap(map)).apply()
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

    private fun buildSnoozePendingIntent(
        context: Context,
        contactId: String,
        contactName: String,
    ): PendingIntent {
        val reqCode = SNOOZE_ALARM_BASE_CODE + (contactId.hashCode() and 0x0FFF)
        val intent = Intent(context, BirthdayReminderReceiver::class.java).apply {
            action = ACTION_BIRTHDAY_SNOOZE_FIRE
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

    private fun buildSmsSentPendingIntent(
        context: Context,
        contactId: String,
        contactName: String,
        year: Int,
        autoSent: Boolean,
        partIndex: Int,
        isFinalPart: Boolean = true,
    ): PendingIntent {
        val reqCode = SMS_SENT_BASE_CODE + ((contactId.hashCode() + partIndex * 31) and 0x0FFF)
        val intent = Intent(context, BirthdayReminderReceiver::class.java).apply {
            action = ACTION_BIRTHDAY_SMS_SENT
            putExtra(EXTRA_CONTACT_ID, contactId)
            putExtra(EXTRA_CONTACT_NAME, contactName)
            putExtra(EXTRA_SENT_YEAR, year)
            putExtra(EXTRA_AUTO_SENT, autoSent)
            putExtra(EXTRA_FINAL_PART, isFinalPart)
        }
        return PendingIntent.getBroadcast(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}

class BirthdayReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        when (intent?.action) {
            Intent.ACTION_BOOT_COMPLETED -> {
                val pendingResult = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        BirthdayReminderManager.restoreAllSchedulesFromMirror(context.applicationContext)
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
            BirthdayReminderManager.ACTION_BIRTHDAY_CONTACT_WISH -> {
                val id = intent.getStringExtra(BirthdayReminderManager.EXTRA_CONTACT_ID).orEmpty()
                if (id.isNotEmpty()) {
                    val pendingResult = goAsync()
                    CoroutineScope(Dispatchers.IO).launch {
                        try {
                            BirthdayReminderManager.handleContactAlarmTrigger(
                                context = context.applicationContext,
                                contactId = id,
                            )
                        } finally {
                            pendingResult.finish()
                        }
                    }
                }
            }
            BirthdayReminderManager.ACTION_BIRTHDAY_SNOOZE_FIRE -> {
                val id = intent.getStringExtra(BirthdayReminderManager.EXTRA_CONTACT_ID).orEmpty()
                val name = intent.getStringExtra(BirthdayReminderManager.EXTRA_CONTACT_NAME).orEmpty()
                if (id.isNotEmpty()) {
                    val pendingResult = goAsync()
                    CoroutineScope(Dispatchers.IO).launch {
                        try {
                            BirthdayReminderManager.handleSnoozeAlarmTrigger(
                                context = context.applicationContext,
                                contactId = id,
                                fallbackName = name,
                            )
                        } finally {
                            pendingResult.finish()
                        }
                    }
                }
            }
            BirthdayReminderManager.ACTION_BIRTHDAY_DAILY_CHECK -> {
                val pendingResult = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        BirthdayReminderManager.handleDailyCheckTrigger(context.applicationContext)
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
            BirthdayReminderManager.ACTION_BIRTHDAY_SMS_SENT -> {
                val id = intent.getStringExtra(BirthdayReminderManager.EXTRA_CONTACT_ID).orEmpty()
                val name = intent.getStringExtra(BirthdayReminderManager.EXTRA_CONTACT_NAME).orEmpty()
                val year = intent.getIntExtra(
                    BirthdayReminderManager.EXTRA_SENT_YEAR,
                    BirthdayEngine.currentYear(),
                )
                val autoSent = intent.getBooleanExtra(BirthdayReminderManager.EXTRA_AUTO_SENT, false)
                val isFinalPart = intent.getBooleanExtra(BirthdayReminderManager.EXTRA_FINAL_PART, true)
                if (id.isNotEmpty()) {
                    BirthdayReminderManager.handleSmsSentResult(
                        context = context.applicationContext,
                        contactId = id,
                        contactName = name.ifBlank { "your contact" },
                        year = year,
                        autoSent = autoSent,
                        resultCode = resultCode,
                        isFinalPart = isFinalPart,
                    )
                }
            }
        }
    }
}
