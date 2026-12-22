package com.pacely.app.domain.calc

import com.pacely.app.domain.model.ActivityType

/** One recorded fix, reduced to what speed analysis needs. */
data class SpeedPoint(val timeMs: Long, val cumulativeDistanceM: Double, val segment: Int)

/** A point on the speed-over-time chart; [movingMs] excludes pauses. */
data class SpeedSample(val movingMs: Long, val kmh: Double)

data class SpeedZone(val label: String, val fromKmh: Double, val toKmh: Double?, val timeMs: Long)

data class SpeedStats(
    val avgKmh: Double,
    val maxKmh: Double,
    /** Slowest stretch while actually moving (stops excluded). */
    val minMovingKmh: Double,
    /** Time spent at ≥ 90 % of [maxKmh]. */
    val timeNearMaxMs: Long,
    /** Time below [STOPPED_KMH] inside active segments (traffic lights etc.). */
    val stoppedMs: Long,
    val zones: List<SpeedZone>,
    val chart: List<SpeedSample>,
    val durationMs: Long,
)

/**
 * Speed is measured over a rolling [WINDOW_MS] window of the (already Kalman-filtered)
 * cumulative distance, so a single jumpy GPS fix can't create a fake top speed.
 */
object SpeedAnalysis {
    const val WINDOW_MS = 15_000L
    private const val MIN_SPAN_MS = 8_000L
    const val STOPPED_KMH = 1.0
    const val NEAR_MAX = 0.9
    private const val CHART_POINTS = 160

    fun analyze(
        points: List<SpeedPoint>,
        type: ActivityType,
        totalDistanceM: Double,
        movingTimeMs: Long,
    ): SpeedStats? {
        // (speed km/h, weight ms, moving time at end)
        val samples = ArrayList<Triple<Double, Long, Long>>()
        var moving = 0L
        for (seg in points.sortedBy { it.timeMs }.groupBy { it.segment }.toSortedMap().values) {
            var j = 0
            for (i in 1 until seg.size) {
                val dt = seg[i].timeMs - seg[i - 1].timeMs
                if (dt <= 0) continue
                moving += dt
                while (j < i - 1 && seg[i].timeMs - seg[j + 1].timeMs >= WINDOW_MS) j++
                val span = seg[i].timeMs - seg[j].timeMs
                if (span < MIN_SPAN_MS) continue
                val kmh = ((seg[i].cumulativeDistanceM - seg[j].cumulativeDistanceM) / span * 3600.0)
                    .coerceAtLeast(0.0)
                samples += Triple(kmh, dt, moving)
            }
        }
        if (samples.size < 5) return null

        val maxKmh = samples.maxOf { it.first }
        val movingSamples = samples.filter { it.first >= STOPPED_KMH }
        val minMoving = movingSamples.minOfOrNull { it.first } ?: 0.0
        val avg = if (movingTimeMs > 0) totalDistanceM / movingTimeMs * 3_600.0 else 0.0
        val nearMax = samples.filter { it.first >= maxKmh * NEAR_MAX }.sumOf { it.second }
        val stopped = samples.filter { it.first < STOPPED_KMH }.sumOf { it.second }

        val zones = zonesFor(type).map { (label, from, to) ->
            SpeedZone(
                label, from, to,
                movingSamples.filter { it.first >= from && (to == null || it.first < to) }.sumOf { it.second },
            )
        }

        // Bucket into ≤ CHART_POINTS points (time-weighted mean per bucket) for a smooth chart.
        val bucketMs = (moving / CHART_POINTS).coerceAtLeast(1L)
        val chart = samples.groupBy { it.third / bucketMs }.toSortedMap().map { (b, list) ->
            val w = list.sumOf { it.second }.toDouble()
            SpeedSample(b * bucketMs + bucketMs / 2, list.sumOf { it.first * it.second } / w)
        }

        return SpeedStats(avg, maxKmh, minMoving, nearMax, stopped, zones, chart, moving)
    }

    /** Fixed zones so workouts of the same type can be compared. */
    fun zonesFor(type: ActivityType): List<Triple<String, Double, Double?>> = when (type) {
        ActivityType.WALK -> listOf(
            Triple("Slow", STOPPED_KMH, 4.0),
            Triple("Easy", 4.0, 5.0),
            Triple("Brisk", 5.0, 6.0),
            Triple("Fast", 6.0, 7.0),
            Triple("Power", 7.0, null),
        )
        else -> listOf(
            Triple("Jog", STOPPED_KMH, 8.0),
            Triple("Easy", 8.0, 10.0),
            Triple("Steady", 10.0, 12.0),
            Triple("Fast", 12.0, 14.0),
            Triple("Sprint", 14.0, null),
        )
    }
}
