package com.pacely.app.domain.tracking

import com.pacely.app.domain.model.ActivityType
import com.pacely.app.domain.model.GeoPoint
import com.pacely.app.domain.model.LocationFix

/**
 * The GPS pipeline from docs/03-sensors-tracking.md §3:
 *  1. reject inaccurate / stale / mock fixes
 *  2. Kalman smoothing
 *  3. reject impossible speed jumps
 *  4. ignore jitter while standing still
 */
class GpsFilter(
    activityType: ActivityType,
    private val maxAccuracyM: Float = 25f,
    private val maxFixAgeMs: Long = 10_000,
    private val rejectMock: Boolean = true,
) {
    private val maxSpeedMps = if (activityType == ActivityType.RUN) 12.0 else 4.0
    private val kalman = KalmanFilter(if (activityType == ActivityType.RUN) 3.0 else 1.5)
    private var lastAccepted: GeoPoint? = null
    private var lastAcceptedTimeMs = 0L

    sealed interface Result {
        /** Fix accepted; [distanceM] is the distance moved since the previous accepted fix. */
        data class Accepted(val point: GeoPoint, val distanceM: Double, val fix: LocationFix) : Result
        /** Good fix but user is standing still — keep position, add no distance. */
        data class Stationary(val fix: LocationFix) : Result
        data class Rejected(val reason: Reason) : Result
    }

    enum class Reason { INACCURATE, STALE, MOCK, TOO_FAST }

    /** Call after a pause so the gap isn't counted as distance. */
    fun startNewSegment() {
        lastAccepted = null
        kalman.reset()
    }

    fun process(fix: LocationFix, nowMs: Long = fix.timeMs): Result {
        if (rejectMock && fix.isMock) return Result.Rejected(Reason.MOCK)
        if (fix.accuracyM > maxAccuracyM) return Result.Rejected(Reason.INACCURATE)
        if (nowMs - fix.timeMs > maxFixAgeMs) return Result.Rejected(Reason.STALE)

        val (lat, lng) = kalman.process(fix.lat, fix.lng, fix.accuracyM.toDouble(), fix.timeMs)
        val point = GeoPoint(lat, lng)
        val prev = lastAccepted
        if (prev == null) {
            lastAccepted = point
            lastAcceptedTimeMs = fix.timeMs
            return Result.Accepted(point, 0.0, fix)
        }

        val d = GeoMath.distanceM(prev, point)
        val dtSec = (fix.timeMs - lastAcceptedTimeMs) / 1000.0
        if (dtSec > 0 && d / dtSec > maxSpeedMps) return Result.Rejected(Reason.TOO_FAST)

        val minMove = maxOf(2.0, fix.accuracyM / 2.0)
        if (d < minMove) return Result.Stationary(fix)

        lastAccepted = point
        lastAcceptedTimeMs = fix.timeMs
        return Result.Accepted(point, d, fix)
    }
}
