package com.zenith.launcher.data

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import androidx.core.content.ContextCompat
import com.zenith.launcher.util.BirthdayEngine
import com.zenith.launcher.util.BirthdayMonthDay
import com.zenith.launcher.util.ContactBirthday
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 100% on-device Contacts birthday reader and wish-sending intent launcher.
 * Never uploads or logs contacts; reads only when READ_CONTACTS is granted.
 */
class BirthdayRepository(
    private val context: Context,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {

    fun hasContactsPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) ==
            PackageManager.PERMISSION_GRANTED

    fun hasSmsPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.SEND_SMS) ==
            PackageManager.PERMISSION_GRANTED

    fun canScheduleExactAlarms(): Boolean {
        if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.S) return true
        val am = context.getSystemService(Context.ALARM_SERVICE) as? android.app.AlarmManager ?: return false
        return am.canScheduleExactAlarms()
    }

    fun openExactAlarmSettings() {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
            val intent = Intent(
                android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                Uri.parse("package:${context.packageName}"),
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(intent) }
        }
    }

    suspend fun loadContactBirthdays(
        customWishTimes: Map<String, String> = emptyMap(),
        customWishMessages: Map<String, String> = emptyMap(),
        sentYearsByContact: Map<String, Int> = emptyMap(),
    ): List<ContactBirthday> = withContext(ioDispatcher) {
        if (!hasContactsPermission()) return@withContext emptyList()
        runCatching {
            val resolver = context.contentResolver
            val projection = arrayOf(
                ContactsContract.Data.CONTACT_ID,
                ContactsContract.Data.DISPLAY_NAME_PRIMARY,
                ContactsContract.CommonDataKinds.Event.START_DATE,
            )
            val selection = "${ContactsContract.Data.MIMETYPE} = ? AND ${ContactsContract.CommonDataKinds.Event.TYPE} = ?"
            val selectionArgs = arrayOf(
                ContactsContract.CommonDataKinds.Event.CONTENT_ITEM_TYPE,
                ContactsContract.CommonDataKinds.Event.TYPE_BIRTHDAY.toString(),
            )

            val rawEntries = linkedMapOf<String, Triple<String, Int, Int>>() // contactId -> (name, month, day)
            resolver.query(
                ContactsContract.Data.CONTENT_URI,
                projection,
                selection,
                selectionArgs,
                null,
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndex(ContactsContract.Data.CONTACT_ID)
                val nameIdx = cursor.getColumnIndex(ContactsContract.Data.DISPLAY_NAME_PRIMARY)
                val dateIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Event.START_DATE)
                while (cursor.moveToNext()) {
                    val contactId = cursor.getString(idIdx)?.takeIf { it.isNotBlank() } ?: continue
                    val name = cursor.getString(nameIdx)?.trim()?.takeIf { it.isNotEmpty() } ?: continue
                    val rawDate = cursor.getString(dateIdx)
                    val parsed = BirthdayEngine.parseMonthDay(rawDate) ?: continue
                    rawEntries.putIfAbsent(contactId, Triple(name, parsed.month, parsed.day))
                }
            }

            if (rawEntries.isEmpty()) return@withContext emptyList()

            val phonesByContact = queryPrimaryField(
                uri = ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                contactIdCol = ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
                valueCol = ContactsContract.CommonDataKinds.Phone.NUMBER,
                contactIds = rawEntries.keys,
            )
            val emailsByContact = queryPrimaryField(
                uri = ContactsContract.CommonDataKinds.Email.CONTENT_URI,
                contactIdCol = ContactsContract.CommonDataKinds.Email.CONTACT_ID,
                valueCol = ContactsContract.CommonDataKinds.Email.ADDRESS,
                contactIds = rawEntries.keys,
            )

            val now = System.currentTimeMillis()
            rawEntries.entries.map { (contactId, triple) ->
                val (name, month, day) = triple
                val customPair = parseHourMinute(customWishTimes[contactId])
                ContactBirthday(
                    contactId = contactId,
                    displayName = name,
                    month = month,
                    day = day,
                    phoneNumber = phonesByContact[contactId],
                    email = emailsByContact[contactId],
                    daysUntil = BirthdayEngine.daysUntilBirthday(month, day, nowMillis = now),
                    customWishHour = customPair?.first,
                    customWishMinute = customPair?.second,
                    customWishMessage = customWishMessages[contactId]?.takeIf { it.isNotBlank() },
                    lastSentYear = sentYearsByContact[contactId] ?: 0,
                )
            }.sortedWith(
                compareBy<ContactBirthday> { it.daysUntil }.thenBy { it.displayName.lowercase() }
            )
        }.getOrDefault(emptyList())
    }

    /**
     * Attempts to auto-detect the phone owner's birthday from Android's local "Me" profile.
     */
    suspend fun readOwnerProfileBirthday(): Pair<String?, BirthdayMonthDay>? = withContext(ioDispatcher) {
        if (!hasContactsPermission()) return@withContext null
        runCatching {
            val profileDataUri = Uri.withAppendedPath(ContactsContract.Profile.CONTENT_URI, "data")
            val projection = arrayOf(
                ContactsContract.Data.DISPLAY_NAME_PRIMARY,
                ContactsContract.CommonDataKinds.Event.START_DATE,
            )
            val selection = "${ContactsContract.Data.MIMETYPE} = ? AND ${ContactsContract.CommonDataKinds.Event.TYPE} = ?"
            val selectionArgs = arrayOf(
                ContactsContract.CommonDataKinds.Event.CONTENT_ITEM_TYPE,
                ContactsContract.CommonDataKinds.Event.TYPE_BIRTHDAY.toString(),
            )
            context.contentResolver.query(
                profileDataUri,
                projection,
                selection,
                selectionArgs,
                null,
            )?.use { cursor ->
                val nameIdx = cursor.getColumnIndex(ContactsContract.Data.DISPLAY_NAME_PRIMARY)
                val dateIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Event.START_DATE)
                while (cursor.moveToNext()) {
                    val parsed = BirthdayEngine.parseMonthDay(cursor.getString(dateIdx)) ?: continue
                    val name = cursor.getString(nameIdx)?.trim()?.takeIf { it.isNotEmpty() }
                    return@withContext name to parsed
                }
            }
            null
        }.getOrNull()
    }

    fun sendSmsDirect(
        contactId: String,
        contactName: String,
        phoneNumber: String,
        message: String,
        allowResendSameYear: Boolean = true,
    ): Boolean = com.zenith.launcher.service.BirthdayReminderManager.sendBirthdaySmsDirectly(
        context = context,
        contactId = contactId,
        contactName = contactName,
        phoneNumber = phoneNumber,
        message = message,
        autoSent = false,
        allowResendSameYear = allowResendSameYear,
    )

    fun readMirrorSentYears(): Map<String, Int> =
        com.zenith.launcher.service.BirthdayReminderManager.readMirrorSentYears(context)

    fun sendSmsWish(phoneNumber: String, message: String): Boolean {
        val cleaned = phoneNumber.trim()
        if (cleaned.isEmpty()) return shareWish(message)
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${Uri.encode(cleaned)}")).apply {
            putExtra("sms_body", message)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrElse { shareWish(message) }
    }

    fun sendWhatsAppWish(phoneNumber: String?, message: String): Boolean {
        val digits = phoneNumber.orEmpty().filter { it.isDigit() }
        val waIntent = if (digits.length >= 7) {
            Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://api.whatsapp.com/send?phone=$digits&text=${Uri.encode(message)}"),
            ).apply {
                setPackage("com.whatsapp")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } else {
            Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                setPackage("com.whatsapp")
                putExtra(Intent.EXTRA_TEXT, message)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        return runCatching {
            context.startActivity(waIntent)
            true
        }.getOrElse { shareWish(message) }
    }

    fun shareWish(message: String): Boolean {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, message)
        }
        val chooser = Intent.createChooser(sendIntent, "Send Birthday Wishes").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(chooser)
            true
        }.getOrDefault(false)
    }

    fun callContact(phoneNumber: String): Boolean {
        val cleaned = phoneNumber.trim()
        if (cleaned.isEmpty()) return false
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(cleaned)}")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    private fun queryPrimaryField(
        uri: Uri,
        contactIdCol: String,
        valueCol: String,
        contactIds: Set<String>,
    ): Map<String, String> {
        val result = mutableMapOf<String, String>()
        runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(contactIdCol, valueCol),
                null,
                null,
                null,
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndex(contactIdCol)
                val valIdx = cursor.getColumnIndex(valueCol)
                while (cursor.moveToNext()) {
                    val id = cursor.getString(idIdx) ?: continue
                    if (id !in contactIds || id in result) continue
                    val value = cursor.getString(valIdx)?.trim()?.takeIf { it.isNotEmpty() } ?: continue
                    result[id] = value
                }
            }
        }
        return result
    }

    companion object {
        fun encodeHourMinute(hour: Int, minute: Int): String =
            "${hour.coerceIn(0, 23)}:${minute.coerceIn(0, 59)}"

        fun parseHourMinute(encoded: String?): Pair<Int, Int>? {
            val parts = encoded?.split(':') ?: return null
            if (parts.size != 2) return null
            val h = parts[0].toIntOrNull()?.takeIf { it in 0..23 } ?: return null
            val m = parts[1].toIntOrNull()?.takeIf { it in 0..59 } ?: return null
            return h to m
        }
    }
}
