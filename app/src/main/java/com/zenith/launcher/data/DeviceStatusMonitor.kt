package com.zenith.launcher.data

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import com.zenith.launcher.model.DeviceStatus
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

/**
 * Streams live time-tick updates and battery status from Android system broadcasts.
 */
class DeviceStatusMonitor(private val context: Context) {

    fun observeStatus(): Flow<DeviceStatus> = callbackFlow {
        fun readCurrent(batteryIntent: Intent?): DeviceStatus {
            val intent = batteryIntent ?: context.registerReceiver(
                null,
                IntentFilter(Intent.ACTION_BATTERY_CHANGED),
            )
            val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
            val percent = if (level >= 0 && scale > 0) ((level * 100f) / scale).toInt() else 100
            val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
            val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                status == BatteryManager.BATTERY_STATUS_FULL

            return DeviceStatus(
                currentTimeMillis = System.currentTimeMillis(),
                batteryPercent = percent.coerceIn(0, 100),
                isCharging = charging,
            )
        }

        trySend(readCurrent(null))

        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                val batteryIntent = if (intent?.action == Intent.ACTION_BATTERY_CHANGED) intent else null
                trySend(readCurrent(batteryIntent))
            }
        }

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
            addAction(Intent.ACTION_BATTERY_CHANGED)
        }
        context.registerReceiver(receiver, filter)
        awaitClose {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }
}
