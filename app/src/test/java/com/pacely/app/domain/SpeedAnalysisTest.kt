package com.pacely.app.domain

import com.pacely.app.domain.calc.SpeedAnalysis
import com.pacely.app.domain.calc.SpeedPoint
import com.pacely.app.domain.model.ActivityType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SpeedAnalysisTest {
    /** 1 fix/s: [phases] = list of (seconds, km/h). */
    private fun track(vararg phases: Pair<Int, Double>, segment: Int = 0, t0: Long = 0, d0: Double = 0.0): List<SpeedPoint> {
        val out = ArrayList<SpeedPoint>(); var t = t0; var d = d0
        out += SpeedPoint(t, d, segment)
        for ((sec, kmh) in phases) repeat(sec) { t += 1000; d += kmh / 3.6; out += SpeedPoint(t, d, segment) }
        return out
    }

    @Test fun steadyWalkWithFastMinuteAndStop() {
        val pts = track(600 to 5.5, 60 to 7.5, 45 to 0.0, 300 to 5.5)
        val dist = pts.last().cumulativeDistanceM
        val s = SpeedAnalysis.analyze(pts, ActivityType.WALK, dist, 1_005_000)!!
        assertEquals(7.5, s.maxKmh, 0.05)
        assertEquals(dist / 1005.0 * 3.6, s.avgKmh, 0.01)
        assertTrue("min moving ${s.minMovingKmh}", s.minMovingKmh >= 1.0)
        // ~60 s flat-out (+ a few seconds of window ramp)
        assertTrue("near max ${s.timeNearMaxMs}", s.timeNearMaxMs in 50_000..62_000)
        assertTrue("stopped ${s.stoppedMs}", s.stoppedMs in 25_000..46_000)
        val brisk = s.zones.first { it.label == "Brisk" }.timeMs
        assertTrue("brisk $brisk", brisk > 800_000)
        assertTrue(s.chart.size in 10..161)
    }

    @Test fun gpsSpikeDoesNotBecomeTopSpeed() {
        val pts = track(300 to 10.0).toMutableList()
        // one fix jumps 40 m forward and back
        pts[150] = pts[150].copy(cumulativeDistanceM = pts[150].cumulativeDistanceM + 40)
        val s = SpeedAnalysis.analyze(pts, ActivityType.RUN, pts.last().cumulativeDistanceM, 300_000)!!
        assertTrue("max ${s.maxKmh}", s.maxKmh < 20.0)
    }

    @Test fun pauseGapBetweenSegmentsIsNotMovingTime() {
        val a = track(120 to 6.0, segment = 0)
        val b = track(120 to 6.0, segment = 1, t0 = 1_000_000, d0 = a.last().cumulativeDistanceM)
        val s = SpeedAnalysis.analyze(a + b, ActivityType.WALK, b.last().cumulativeDistanceM, 240_000)!!
        assertEquals(240_000, s.durationMs)
        assertEquals(6.0, s.maxKmh, 0.05)
    }

    @Test fun tooFewPointsGivesNull() {
        assertNull(SpeedAnalysis.analyze(track(3 to 5.0), ActivityType.WALK, 4.0, 3000))
    }
}
