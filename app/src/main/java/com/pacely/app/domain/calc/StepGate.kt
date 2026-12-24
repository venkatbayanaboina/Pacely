package com.pacely.app.domain.calc

import com.pacely.app.domain.model.ActivityType

/**
 * Filters raw workout steps so shaking or jiggling the phone doesn't count:
 * 1. A new burst of steps only counts once it has kept going for [confirmSteps] steps over
 *    [confirmMs]; then the whole burst is added. Short shakes are dropped.
 * 2. Steps faster than a human can sustain are capped ([maxCadenceSpm], averaged over a minute
 *    so batched sensor readings still land in full).
 * 3. Steps while GPS clearly shows you standing still are ignored.
 *
 * Feed it the raw step total since tracking (re)started; it returns how many new steps count.
 * Pure logic so it can be unit tested.
 */
class StepGate(
    private val maxCadenceSpm: Int,
    private val confirmSteps: Int = 10,
    private val confirmMs: Long = 6_000,
    private val boutGapMs: Long = 10_000,
    /** Assumed time per step when a batched reading delivers several steps at once. */
    private val batchStepMs: Long = 500,
) {
    private val refillPerMs = maxCadenceSpm / 60_000.0
    private val bucketCap = maxCadenceSpm.toDouble() // one minute of steps
    private var tokens = bucketCap
    private var lastRaw = 0
    private var lastTimeMs = -1L
    private var boutStartMs = 0L
    private var confirmed = false
    private var pending = 0

    fun onRaw(rawTotal: Int, nowMs: Long, standingStill: Boolean): Int {
        val delta = rawTotal - lastRaw
        if (delta <= 0) return 0
        lastRaw = rawTotal
        if (lastTimeMs >= 0) tokens = minOf(bucketCap, tokens + (nowMs - lastTimeMs) * refillPerMs)
        val newBout = lastTimeMs < 0 || nowMs - lastTimeMs > boutGapMs
        lastTimeMs = nowMs

        if (standingStill) {
            pending = 0
            confirmed = false
            boutStartMs = nowMs
            return 0
        }
        if (newBout) {
            pending = 0
            confirmed = false
            // A batched reading covers steps taken before it arrived.
            boutStartMs = nowMs - (delta - 1) * batchStepMs
        }

        val allowed = minOf(delta.toDouble(), tokens).toInt()
        tokens -= allowed
        if (confirmed) return allowed
        pending += allowed
        if (pending >= confirmSteps && nowMs - boutStartMs >= confirmMs) {
            confirmed = true
            return pending.also { pending = 0 }
        }
        return 0
    }

    companion object {
        /** Highest believable cadence: race walkers reach ~200 spm, sprinters ~260. */
        fun maxCadenceFor(type: ActivityType) = if (type == ActivityType.RUN) 260 else 200
    }
}
