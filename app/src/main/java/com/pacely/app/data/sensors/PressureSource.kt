package com.pacely.app.data.sensors

import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.emptyFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Barometer as altitude. Absolute values drift with the weather, but changes over a workout
 * are accurate to about a metre — far better than GPS altitude. No permission needed.
 */
@Singleton
class PressureSource @Inject constructor(
    private val sensorManager: SensorManager,
) {
    private val sensor: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_PRESSURE)

    val hasBarometer get() = sensor != null

    /** Altitude in metres (standard atmosphere), a few readings a second. */
    fun altitudes(): Flow<Double> {
        val s = sensor ?: return emptyFlow()
        return callbackFlow {
            val listener = object : SensorEventListener {
                override fun onSensorChanged(e: SensorEvent) {
                    trySend(SensorManager.getAltitude(SensorManager.PRESSURE_STANDARD_ATMOSPHERE, e.values[0]).toDouble())
                }
                override fun onAccuracyChanged(s: Sensor?, a: Int) = Unit
            }
            sensorManager.registerListener(listener, s, SensorManager.SENSOR_DELAY_NORMAL, 1_000_000)
            awaitClose { sensorManager.unregisterListener(listener) }
        }
    }
}
