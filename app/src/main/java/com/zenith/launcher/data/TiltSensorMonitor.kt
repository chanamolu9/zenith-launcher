package com.zenith.launcher.data

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.ui.geometry.Offset
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * Battery-friendly low-pass filtered phone tilt monitor.
 * Emits normalized (-1f..1f) X/Y tilt offsets only while actively collected
 * (i.e. when the launcher window is focused) so it consumes zero power in the background.
 */
class TiltSensorMonitor(context: Context) {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager

    fun observeTilt(active: Boolean): Flow<Offset> = callbackFlow {
        trySend(Offset.Zero)
        if (!active || sensorManager == null) {
            awaitClose { }
            return@callbackFlow
        }

        val sensor = sensorManager.getDefaultSensor(Sensor.TYPE_GRAVITY)
            ?: sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

        if (sensor == null) {
            awaitClose { }
            return@callbackFlow
        }

        var smoothX = 0f
        var smoothY = 0f
        var lastSentX = 0f
        var lastSentY = 0f

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                if (event.values.size < 2) return
                // Normalize typical hand-held tilt (~0..5.5 m/s^2) into -1..1
                val rawX = (-event.values[0] / 5.5f).coerceIn(-1f, 1f)
                // Resting portrait tilt has ~4.5 m/s^2 on Y axis; center around natural holding angle
                val rawY = ((event.values[1] - 4.5f) / 5.5f).coerceIn(-1f, 1f)

                smoothX += (rawX - smoothX) * 0.06f
                smoothY += (rawY - smoothY) * 0.06f

                if (kotlin.math.abs(smoothX - lastSentX) >= 0.002f ||
                    kotlin.math.abs(smoothY - lastSentY) >= 0.002f
                ) {
                    lastSentX = smoothX
                    lastSentY = smoothY
                    trySend(Offset(smoothX, smoothY))
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        sensorManager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
        awaitClose {
            sensorManager.unregisterListener(listener)
        }
    }.distinctUntilChanged()
}
