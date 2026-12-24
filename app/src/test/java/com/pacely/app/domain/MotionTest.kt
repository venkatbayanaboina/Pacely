package com.pacely.app.domain

import com.pacely.app.domain.calc.AutoPause
import com.pacely.app.domain.calc.ElevationAnalysis
import com.pacely.app.domain.calc.ElevationPoint
import com.pacely.app.domain.calc.ElevationTracker
import com.pacely.app.domain.model.ActivityType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoPauseTest {
    @Test fun pausesAfterIdleAndReportsWhenMovementStopped() {
        val ap = AutoPause(12_000)
        ap.reset(0)
        ap.onMovement(5_000)
        assertNull(ap.onTick(16_000)) // only 11 s still
        assertEquals(5_000L, ap.onTick(17_000)) // clock freezes at the last movement
        assertTrue(ap.paused)
        assertNull(ap.onTick(30_000)) // already paused
    }

    @Test fun movementResumes() {
        val ap = AutoPause(12_000)
        ap.reset(0)
        ap.onTick(20_000)
        assertTrue(ap.onMovement(25_000))
        assertFalse(ap.paused)
        assertFalse(ap.onMovement(26_000)) // already moving
    }

    @Test fun batchedStepPhonesWaitLonger() {
        assertEquals(30_000L, AutoPause.idleMsFor(ActivityType.WALK, hasStepDetector = false))
        assertEquals(8_000L, AutoPause.idleMsFor(ActivityType.RUN, hasStepDetector = true))
        assertEquals(12_000L, AutoPause.idleMsFor(ActivityType.WALK, hasStepDetector = true))
    }
}

class ElevationTest {
    @Test fun noiseOnFlatGroundAddsNoClimb() {
        val t = ElevationTracker(2.0)
        repeat(600) { i -> t.add(100.0 + if (i % 2 == 0) 0.8 else -0.8) }
        assertEquals(0.0, t.gainM, 0.01)
        assertEquals(0.0, t.lossM, 0.01)
    }

    @Test fun hillCountsClimbAndDescent() {
        val t = ElevationTracker(2.0)
        (0..300).forEach { t.add(100.0 + it * 0.1) } // up 30 m
        (0..300).forEach { t.add(130.0 - it * 0.1) } // down 30 m
        repeat(30) { t.add(100.0) }
        assertEquals(30.0, t.gainM, 3.0)
        assertEquals(30.0, t.lossM, 3.0)
    }

    @Test fun restoreContinuesTotals() {
        val t = ElevationTracker(2.0)
        t.restore(12.0, 4.0)
        (0..100).forEach { t.add(50.0 + it * 0.1) }
        assertEquals(22.0, t.gainM, 2.0)
        assertEquals(4.0, t.lossM, 0.01)
    }

    @Test fun profileIsRelativeToLowestPoint() {
        val pts = (0..200).map { ElevationPoint(it * 10.0, 200.0 + if (it < 100) it * 0.2 else (200 - it) * 0.2) }
        val profile = ElevationAnalysis.build(pts)!!
        assertEquals(0.0, profile.points.minOf { it.altitudeM }, 0.01)
        assertEquals(20.0, profile.rangeM, 1.0)
        assertEquals(2_000.0, profile.distanceM, 0.01)
        assertTrue(profile.points.size <= 161)
    }

    @Test fun tooShortForAChart() {
        assertNull(ElevationAnalysis.build(listOf(ElevationPoint(0.0, 10.0), ElevationPoint(50.0, 12.0))))
    }
}
