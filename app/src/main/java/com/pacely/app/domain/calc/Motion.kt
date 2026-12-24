package com.pacely.app.domain.calc

import com.pacely.app.domain.model.ActivityType
import kotlin.math.ceil

/**
 * Auto-pause: the workout pauses itself after [idleMs] with no movement (no counted steps and
 * no real GPS movement) and resumes as soon as movement comes back. Pure logic so it can be
 * unit tested; the service owns the clock and the moving-time bookkeeping.
 */
class AutoPause(private val idleMs: Long) {
    var paused = false
        private set
    private var lastMovementMs = 0L

    fun reset(nowMs: Long) {
        paused = false
        lastMovementMs = nowMs
    }

    /** Movement seen. Returns true when this ends an auto-pause. */
    fun onMovement(nowMs: Long): Boolean {
        lastMovementMs = nowMs
        return paused.also { paused = false }
    }

    /** Call every tick. Returns when movement stopped if the workout should pause now, else null. */
    fun onTick(nowMs: Long): Long? {
        if (paused || nowMs - lastMovementMs < idleMs) return null
        paused = true
        return lastMovementMs
    }

    companion object {
        /**
         * Runners stop briefly (lights, crossings); walkers drift more slowly. Phones without a
         * per-step detector deliver steps in batches, so they need a longer wait to avoid
         * pausing mid-walk.
         */
        fun idleMsFor(type: ActivityType, hasStepDetector: Boolean): Long = when {
            !hasStepDetector -> 30_000
            type == ActivityType.RUN -> 8_000
            else -> 12_000
        }

        /** Slowest speed that counts as really moving; GPS drift while standing is slower. */
        const val MOVING_SPEED_MPS = 0.6
    }
}

/**
 * Total climb and descent from a stream of altitude samples. Samples are smoothed, and a change
 * only counts once it passes [thresholdM], so sensor noise doesn't add fake climbing.
 * Use ~2 m for the barometer, ~5 m for GPS altitude.
 */
class ElevationTracker(private val thresholdM: Double) {
    private var smoothed: Double? = null
    private var anchor: Double? = null
    var gainM = 0.0
        private set
    var lossM = 0.0
        private set

    /** Latest smoothed altitude, or null before the first sample. */
    val currentM: Double? get() = smoothed

    fun add(altitudeM: Double, smoothing: Double = 0.25) {
        val s = smoothed?.let { it + smoothing * (altitudeM - it) } ?: altitudeM
        smoothed = s
        val a = anchor ?: run { anchor = s; return }
        val d = s - a
        if (d >= thresholdM) {
            gainM += d
            anchor = s
        } else if (d <= -thresholdM) {
            lossM -= d
            anchor = s
        }
    }

    /** Continue from totals saved before the app was closed. */
    fun restore(gainM: Double, lossM: Double) {
        this.gainM = gainM
        this.lossM = lossM
    }
}

data class ElevationPoint(val distanceM: Double, val altitudeM: Double)

/** Elevation chart for a finished workout; altitudes are relative to its lowest point. */
data class ElevationProfile(
    val points: List<ElevationPoint>,
    val rangeM: Double,
    val distanceM: Double,
    val gainM: Double,
    val lossM: Double,
)

object ElevationAnalysis {
    /** Build the chart from track points (in recorded order). Null when there's too little to draw. */
    fun build(samples: List<ElevationPoint>, maxPoints: Int = 160): ElevationProfile? {
        if (samples.size < 5) return null
        val span = samples.last().distanceM - samples.first().distanceM
        if (span < 100) return null
        // Light moving average: GPS altitude jumps around by metres between fixes.
        val smooth = samples.indices.map { i ->
            val from = maxOf(0, i - 2)
            val to = minOf(samples.lastIndex, i + 2)
            ElevationPoint(samples[i].distanceM, (from..to).sumOf { samples[it].altitudeM } / (to - from + 1))
        }
        val tracker = ElevationTracker(3.0)
        smooth.forEach { tracker.add(it.altitudeM, smoothing = 1.0) }
        val low = smooth.minOf { it.altitudeM }
        val high = smooth.maxOf { it.altitudeM }
        val step = ceil(smooth.size / maxPoints.toDouble()).toInt().coerceAtLeast(1)
        val start = smooth.first().distanceM
        val points = smooth.filterIndexed { i, _ -> i % step == 0 || i == smooth.lastIndex }
            .map { ElevationPoint(it.distanceM - start, it.altitudeM - low) }
        return ElevationProfile(points, high - low, span, tracker.gainM, tracker.lossM)
    }
}
