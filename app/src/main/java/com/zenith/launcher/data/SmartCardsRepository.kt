package com.zenith.launcher.data

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.provider.CalendarContract
import android.provider.ContactsContract
import androidx.compose.runtime.Immutable
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Immutable
data class NextCalendarEvent(
    val id: Long,
    val title: String,
    val startMillis: Long,
    val endMillis: Long,
    val location: String = "",
    val allDay: Boolean = false,
)

@Immutable
data class BluetoothDeviceBattery(
    val name: String,
    val batteryPercent: Int,
)

@Immutable
data class SpotlightContact(
    val id: String,
    val displayName: String,
    val phoneNumber: String,
)

/**
 * Privacy-preserving on-device data provider for Zenith's Smart Glass Cards & Universal Spotlight:
 * 1. Next upcoming Calendar event within 24 hours (only if READ_CALENDAR is granted)
 * 2. Connected Bluetooth headset/watch battery percentage (only if BLUETOOTH_CONNECT is granted on API 31+)
 * 3. Instant local Contacts search for 1-tap Call / SMS / WhatsApp inside Spotlight (uses READ_CONTACTS)
 */
class SmartCardsRepository(
    private val context: Context,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {

    fun hasCalendarPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) ==
            PackageManager.PERMISSION_GRANTED

    fun hasBluetoothConnectPermission(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

    fun hasContactsPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) ==
            PackageManager.PERMISSION_GRANTED

    suspend fun loadNextCalendarEvent(nowMillis: Long = System.currentTimeMillis()): NextCalendarEvent? =
        withContext(ioDispatcher) {
            if (!hasCalendarPermission()) return@withContext null
            runCatching {
                val endWindow = nowMillis + 24L * 60L * 60L * 1000L
                val uriBuilder = CalendarContract.Instances.CONTENT_URI.buildUpon()
                ContentUris.appendId(uriBuilder, nowMillis - 15L * 60L * 1000L)
                ContentUris.appendId(uriBuilder, endWindow)

                val projection = arrayOf(
                    CalendarContract.Instances.EVENT_ID,
                    CalendarContract.Instances.TITLE,
                    CalendarContract.Instances.BEGIN,
                    CalendarContract.Instances.END,
                    CalendarContract.Instances.EVENT_LOCATION,
                    CalendarContract.Instances.ALL_DAY,
                )
                context.contentResolver.query(
                    uriBuilder.build(),
                    projection,
                    null,
                    null,
                    "${CalendarContract.Instances.BEGIN} ASC",
                )?.use { cursor ->
                    while (cursor.moveToNext()) {
                        val title = cursor.getString(1)?.trim().orEmpty()
                        val begin = cursor.getLong(2)
                        val end = cursor.getLong(3)
                        val allDay = cursor.getInt(5) == 1
                        if (title.isEmpty()) continue
                        if (!allDay && end < nowMillis) continue
                        return@withContext NextCalendarEvent(
                            id = cursor.getLong(0),
                            title = title,
                            startMillis = begin,
                            endMillis = end,
                            location = cursor.getString(4)?.trim().orEmpty(),
                            allDay = allDay,
                        )
                    }
                }
                null
            }.getOrNull()
        }

    @SuppressLint("MissingPermission")
    suspend fun loadConnectedBluetoothBattery(): BluetoothDeviceBattery? =
        withContext(ioDispatcher) {
            if (!hasBluetoothConnectPermission()) return@withContext null
            runCatching {
                val btManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
                    ?: return@withContext null
                val adapter: BluetoothAdapter = btManager.adapter ?: return@withContext null
                if (!adapter.isEnabled) return@withContext null

                val bonded = adapter.bondedDevices.orEmpty()
                for (device in bonded) {
                    if (!isDeviceConnected(device)) continue
                    val level = readBatteryLevel(device)
                    if (level in 1..100) {
                        val label = device.name?.trim().orEmpty().ifEmpty { "Bluetooth" }
                        return@withContext BluetoothDeviceBattery(
                            name = label,
                            batteryPercent = level,
                        )
                    }
                }
                // Check active GATT connected devices if bonded reflection didn't report a level
                val gattConnected = runCatching {
                    btManager.getConnectedDevices(BluetoothProfile.GATT)
                }.getOrDefault(emptyList())
                for (device in gattConnected) {
                    val level = readBatteryLevel(device)
                    if (level in 1..100) {
                        val label = device.name?.trim().orEmpty().ifEmpty { "Bluetooth" }
                        return@withContext BluetoothDeviceBattery(
                            name = label,
                            batteryPercent = level,
                        )
                    }
                }
                null
            }.getOrNull()
        }

    suspend fun loadSearchableContacts(limit: Int = 400): List<SpotlightContact> =
        withContext(ioDispatcher) {
            if (!hasContactsPermission()) return@withContext emptyList()
            runCatching {
                val results = linkedMapOf<String, SpotlightContact>()
                val projection = arrayOf(
                    ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                    ContactsContract.CommonDataKinds.Phone.NUMBER,
                )
                context.contentResolver.query(
                    ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                    projection,
                    "${ContactsContract.CommonDataKinds.Phone.NUMBER} IS NOT NULL",
                    null,
                    "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC",
                )?.use { cursor ->
                    while (cursor.moveToNext() && results.size < limit) {
                        val id = cursor.getString(0)?.trim().orEmpty()
                        val name = cursor.getString(1)?.trim().orEmpty()
                        val phone = cursor.getString(2)?.trim().orEmpty()
                        if (id.isNotEmpty() && name.isNotEmpty() && phone.isNotEmpty() && id !in results) {
                            results[id] = SpotlightContact(
                                id = id,
                                displayName = name,
                                phoneNumber = phone,
                            )
                        }
                    }
                }
                results.values.toList()
            }.getOrDefault(emptyList())
        }

    private fun isDeviceConnected(device: BluetoothDevice): Boolean {
        return runCatching {
            val method = device.javaClass.getMethod("isConnected")
            (method.invoke(device) as? Boolean) == true
        }.getOrDefault(false)
    }

    private fun readBatteryLevel(device: BluetoothDevice): Int {
        return runCatching {
            val method = device.javaClass.getMethod("getBatteryLevel")
            (method.invoke(device) as? Int) ?: -1
        }.getOrDefault(-1)
    }
}
