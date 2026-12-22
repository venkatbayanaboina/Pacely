package com.pacely.app.domain.tracking

/**
 * Simple 2D position Kalman filter for GPS smoothing (one independent filter for lat and lng
 * sharing the same variance), in the style used by most fitness trackers.
 *
 * @param processNoiseMps how fast we believe the user can change velocity (m/s).
 *   Higher = trusts new fixes more. ~3 for running, ~1.5 for walking.
 */
class KalmanFilter(private val processNoiseMps: Double) {
    private var lat = 0.0
    private var lng = 0.0
    private var variance = -1.0 // negative = not initialised
    private var lastTimeMs = 0L

    val isInitialised get() = variance >= 0

    fun reset() {
        variance = -1.0
    }

    /** Feed a fix; returns the smoothed (lat, lng). */
    fun process(latIn: Double, lngIn: Double, accuracyM: Double, timeMs: Long): Pair<Double, Double> {
        val acc = accuracyM.coerceAtLeast(1.0)
        if (variance < 0) {
            lat = latIn; lng = lngIn
            variance = acc * acc
            lastTimeMs = timeMs
            return lat to lng
        }
        val dt = (timeMs - lastTimeMs).coerceAtLeast(0L)
        if (dt > 0) {
            variance += dt * processNoiseMps * processNoiseMps / 1000.0
            lastTimeMs = timeMs
        }
        val k = variance / (variance + acc * acc)
        lat += k * (latIn - lat)
        lng += k * (lngIn - lng)
        variance *= (1 - k)
        return lat to lng
    }
}
