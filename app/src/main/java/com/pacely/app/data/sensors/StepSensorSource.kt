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

/** Wraps the hardware step sensors as cold Flows (docs/03-sensors-tracking.md §1–2). */
@Singleton
class StepSensorSource @Inject constructor(
    private val sensorManager: SensorManager,
) {
    private val counter: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)
    private val detector: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR)

    val hasStepCounter get() = counter != null
    val hasStepDetector get() = detector != null
    val hasAnyStepSensor get() = counter != null || detector != null

    /**
     * Total steps since boot. [maxLatencyUs] lets the hardware batch events to save battery
     * (use 0 during a live workout for instant updates).
     */
    fun stepCounter(maxLatencyUs: Int = 10_000_000): Flow<Long> {
        val sensor = counter ?: return emptyFlow()
        return callbackFlow {
            val listener = object : SensorEventListener {
                override fun onSensorChanged(e: SensorEvent) { trySend(e.values[0].toLong()) }
                override fun onAccuracyChanged(s: Sensor?, a: Int) = Unit
            }
            sensorManager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_NORMAL, maxLatencyUs)
            awaitClose { sensorManager.unregisterListener(listener) }
        }
    }

    /** Emits the wall-clock time (ms) of each detected step. */
    fun stepEvents(): Flow<Long> {
        val sensor = detector ?: return emptyFlow()
        return callbackFlow {
            val listener = object : SensorEventListener {
                override fun onSensorChanged(e: SensorEvent) { trySend(System.currentTimeMillis()) }
                override fun onAccuracyChanged(s: Sensor?, a: Int) = Unit
            }
            sensorManager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_FASTEST)
            awaitClose { sensorManager.unregisterListener(listener) }
        }
    }
}
