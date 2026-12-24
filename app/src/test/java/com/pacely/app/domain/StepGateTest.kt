package com.pacely.app.domain

import com.pacely.app.domain.calc.StepGate
import org.junit.Assert.assertEquals
import org.junit.Test

class StepGateTest {
    /** Feeds one detector step every [stepMs] ms; returns the counted total. */
    private fun walk(gate: StepGate, steps: Int, stepMs: Long, startMs: Long = 0, rawStart: Int = 0, still: Boolean = false): Int =
        (1..steps).sumOf { gate.onRaw(rawStart + it, startMs + it * stepMs, still) }

    @Test fun realWalkCountsEveryStep() {
        val gate = StepGate(200)
        assertEquals(120, walk(gate, 120, stepMs = 550)) // ~110 spm for a minute
    }

    @Test fun shortShakeIsDropped() {
        val gate = StepGate(200)
        assertEquals(0, walk(gate, 8, stepMs = 300)) // 8 jiggles in under 3 s
        // A real walk afterwards still counts fully.
        assertEquals(40, walk(gate, 40, stepMs = 550, startMs = 20_000, rawStart = 8))
    }

    @Test fun batchedReadingLandsInFull() {
        val gate = StepGate(200)
        // Counter-only phone: 50 steps arrive in one batch after a while, then 45 more.
        assertEquals(50, gate.onRaw(50, 30_000, standingStill = false))
        assertEquals(45, gate.onRaw(95, 55_000, standingStill = false))
    }

    @Test fun impossibleCadenceIsCapped() {
        val gate = StepGate(200)
        // 10 steps a second for two minutes is a phone being shaken, not walking.
        val counted = walk(gate, 1_200, stepMs = 100)
        assertEquals(true, counted <= 200 + 400 + 5) // a minute of headroom + 200 spm for 2 min
    }

    @Test fun stepsWhileGpsSaysStandingStillDontCount() {
        val gate = StepGate(200)
        assertEquals(0, walk(gate, 60, stepMs = 500, still = true))
    }
}
