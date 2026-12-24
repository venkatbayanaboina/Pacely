package com.pacely.app.domain.calc

import com.pacely.app.domain.model.ActivityType
import com.pacely.app.domain.model.Split

object PaceCalculator {
    /** Seconds per km, or null when effectively not moving (< 0.5 m/s). */
    fun paceSecPerKm(distanceM: Double, durationMs: Long): Double? {
        if (distanceM <= 0 || durationMs <= 0) return null
        val speed = distanceM / (durationMs / 1000.0)
        return if (speed < 0.5) null else 1000.0 / speed
    }
}

object CalorieCalculator {
    /** MET value from speed (ACSM-style approximation). */
    fun met(type: ActivityType, speedMps: Double): Double {
        val kmh = speedMps * 3.6
        return when {
            kmh < 1.0 -> 1.3 // standing
            type == ActivityType.WALK || kmh < 6.5 -> when {
                kmh < 3.2 -> 2.8
                kmh < 4.8 -> 3.5
                kmh < 5.6 -> 4.3
                else -> 5.0
            }
            else -> (kmh * 1.0).coerceIn(6.0, 19.0)
        }
    }

    /** kcal burned for a slice of activity. */
    fun kcal(type: ActivityType, speedMps: Double, weightKg: Float, durationMs: Long): Double =
        met(type, speedMps) * weightKg * (durationMs / 3_600_000.0)
}

/** Tracks splits as cumulative distance grows. Unit = 1000 m (km) or 1609.344 m (mile). */
class SplitTracker(private val unitM: Double = 1000.0) {
    private val splits = mutableListOf<Split>()
    private var lastSplitDistance = 0.0
    private var lastSplitTimeMs = 0L

    val all: List<Split> get() = splits.toList()

    /** Call on every distance update with totals; returns true if a new split was completed. */
    fun update(totalDistanceM: Double, totalMovingMs: Long): Boolean {
        var added = false
        while (totalDistanceM - lastSplitDistance >= unitM) {
            // Interpolate the time at which the boundary was crossed.
            val boundary = lastSplitDistance + unitM
            val segDist = totalDistanceM - lastSplitDistance
            val segTime = totalMovingMs - lastSplitTimeMs
            val crossTime = lastSplitTimeMs + (segTime * (unitM / segDist)).toLong()
            val dur = crossTime - lastSplitTimeMs
            splits += Split(splits.size + 1, unitM, dur, dur / 1000.0 / (unitM / 1000.0))
            lastSplitDistance = boundary
            lastSplitTimeMs = crossTime
            added = true
        }
        return added
    }

    fun restore(existing: List<Split>) {
        splits.clear(); splits += existing
        lastSplitDistance = existing.sumOf { it.distanceM }
        lastSplitTimeMs = existing.sumOf { it.durationMs }
    }
}

/** Rolling-window current speed, from (timeMs, cumulativeDistanceM) samples. */
class RollingSpeed(private val windowMs: Long = 15_000) {
    private val samples = ArrayDeque<Pair<Long, Double>>()

    fun add(timeMs: Long, cumulativeDistanceM: Double) {
        samples.addLast(timeMs to cumulativeDistanceM)
        while (samples.size > 2 && timeMs - samples.first().first > windowMs) samples.removeFirst()
    }

    fun clear() = samples.clear()

    fun speedMps(): Double? {
        if (samples.size < 2) return null
        val (t0, d0) = samples.first()
        val (t1, d1) = samples.last()
        val dt = (t1 - t0) / 1000.0
        return if (dt <= 0) null else (d1 - d0) / dt
    }
}

/** Cadence (steps/min) from step timestamps over a 30 s window. */
class CadenceTracker(private val windowMs: Long = 30_000) {
    private val steps = ArrayDeque<Long>()

    fun onStep(timeMs: Long) {
        steps.addLast(timeMs)
        prune(timeMs)
    }

    fun spm(nowMs: Long): Int {
        prune(nowMs)
        if (steps.size < 2) return 0
        val spanMs = (nowMs - steps.first()).coerceAtLeast(1)
        return (steps.size * 60_000.0 / spanMs.coerceAtLeast(5_000)).toInt()
    }

    private fun prune(nowMs: Long) {
        while (steps.isNotEmpty() && nowMs - steps.first() > windowMs) steps.removeFirst()
    }
}

/**
 * Converts the hardware step counter (total since boot) into steps for "today",
 * handling reboots and day rollover. Pure logic so it can be unit tested.
 */
object StepBaseline {
    data class State(val date: String, val baseline: Long, val lastCounter: Long, val stepsToday: Int)

    fun update(prev: State?, counter: Long, today: String): State {
        if (prev == null) return State(today, counter, counter, 0)
        if (prev.date != today) {
            // New day. The steps since the last reading can't be split by day, so none of them
            // go to today (see [closingSteps]). Today starts counting from this reading.
            return State(today, counter, counter, 0)
        }
        if (counter < prev.lastCounter) {
            // Reboot: counter restarted from 0. Keep today's steps, re-base.
            val newBase = -prev.stepsToday.toLong()
            return State(today, newBase, counter, (counter - newBase).toInt())
        }
        return prev.copy(lastCounter = counter, stepsToday = (counter - prev.baseline).toInt())
    }

    /**
     * Final step count for [prev]'s day when the first reading of a later day arrives.
     * The steps since its last reading went unseen (Android delays background work, often
     * overnight). They're given to [prev]'s day only when that was yesterday, where they
     * mostly belong; after a longer gap they can't be placed on any day and are dropped.
     */
    fun closingSteps(prev: State, counter: Long, today: String): Int {
        val yesterday = java.time.LocalDate.parse(today).minusDays(1).toString()
        if (prev.date != yesterday) return prev.stepsToday
        val gap = if (counter < prev.lastCounter) counter else counter - prev.lastCounter
        return prev.stepsToday + gap.toInt().coerceAtLeast(0)
    }
}
