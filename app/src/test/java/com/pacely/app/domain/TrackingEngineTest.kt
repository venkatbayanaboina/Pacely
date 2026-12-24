package com.pacely.app.domain

import com.pacely.app.core.util.Formatters
import com.pacely.app.domain.calc.PaceCalculator
import com.pacely.app.domain.calc.SplitTracker
import com.pacely.app.domain.calc.StepBaseline
import com.pacely.app.domain.model.ActivityType
import com.pacely.app.domain.model.GeoPoint
import com.pacely.app.domain.model.LocationFix
import com.pacely.app.domain.tracking.GeoMath
import com.pacely.app.domain.tracking.GpsFilter
import com.pacely.app.domain.tracking.PolylineCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GeoMathTest {
    @Test fun oneDegreeLatitudeIsAbout111km() {
        val d = GeoMath.distanceM(0.0, 0.0, 1.0, 0.0)
        assertEquals(111_195.0, d, 50.0)
    }
}

class GpsFilterTest {
    private fun fix(lat: Double, lng: Double, t: Long, acc: Float = 5f, mock: Boolean = false) =
        LocationFix(lat, lng, acc, null, null, t, mock)

    // ~1.11 m per 0.00001° latitude
    private val step = 0.00003 // ≈ 3.3 m per second → running pace

    @Test fun acceptsSteadyRunAndMeasuresDistance() {
        val f = GpsFilter(ActivityType.RUN)
        var total = 0.0
        for (i in 0..100) {
            when (val r = f.process(fix(10.0 + i * step, 76.0, i * 1000L))) {
                is GpsFilter.Result.Accepted -> total += r.distanceM
                else -> Unit
            }
        }
        val expected = GeoMath.distanceM(10.0, 76.0, 10.0 + 100 * step, 76.0)
        assertEquals(expected, total, expected * 0.05) // within 5 %
    }

    @Test fun rejectsInaccurateAndMockFixes() {
        val f = GpsFilter(ActivityType.RUN)
        assertTrue(f.process(fix(10.0, 76.0, 0, acc = 60f)) is GpsFilter.Result.Rejected)
        assertTrue(f.process(fix(10.0, 76.0, 0, mock = true)) is GpsFilter.Result.Rejected)
    }

    @Test fun rejectsTeleportJump() {
        val f = GpsFilter(ActivityType.WALK)
        f.process(fix(10.0, 76.0, 0))
        // 1 km in 1 s
        val r = f.process(fix(10.009, 76.0, 1000))
        assertTrue(r is GpsFilter.Result.Rejected)
    }

    @Test fun standingStillAddsNoDistance() {
        val f = GpsFilter(ActivityType.WALK)
        var total = 0.0
        for (i in 0..60) {
            val jitter = if (i % 2 == 0) 0.000005 else -0.000005 // ±0.5 m noise
            val r = f.process(fix(10.0 + jitter, 76.0, i * 1000L, acc = 6f))
            if (r is GpsFilter.Result.Accepted) total += r.distanceM
        }
        assertEquals(0.0, total, 1.0)
    }
}

class PolylineCodecTest {
    @Test fun googleReferenceExample() {
        val pts = listOf(GeoPoint(38.5, -120.2), GeoPoint(40.7, -120.95), GeoPoint(43.252, -126.453))
        assertEquals("_p~iF~ps|U_ulLnnqC_mqNvxq`@", PolylineCodec.encode(pts))
        val back = PolylineCodec.decode("_p~iF~ps|U_ulLnnqC_mqNvxq`@")
        assertEquals(3, back.size)
        assertEquals(43.252, back[2].lat, 1e-5)
        assertEquals(-126.453, back[2].lng, 1e-5)
    }

    @Test fun segmentsRoundTrip() {
        val segs = listOf(listOf(GeoPoint(1.0, 2.0), GeoPoint(1.001, 2.001)), listOf(GeoPoint(1.002, 2.002), GeoPoint(1.003, 2.003)))
        val back = PolylineCodec.decodeSegments(PolylineCodec.encodeSegments(segs))
        assertEquals(2, back.size)
        assertEquals(1.003, back[1][1].lat, 1e-5)
    }

    @Test fun simplifyRemovesCollinearPoints() {
        val line = (0..100).map { GeoPoint(10.0 + it * 0.0001, 76.0) }
        val simple = PolylineCodec.simplify(line, 3.0)
        assertEquals(2, simple.size)
    }
}

class StepBaselineTest {
    @Test fun countsStepsWithinDay() {
        var s = StepBaseline.update(null, 10_000, "2026-12-22")
        assertEquals(0, s.stepsToday)
        s = StepBaseline.update(s, 10_500, "2026-12-22")
        assertEquals(500, s.stepsToday)
    }

    @Test fun survivesReboot() {
        var s = StepBaseline.update(null, 10_000, "2026-12-22")
        s = StepBaseline.update(s, 10_800, "2026-12-22") // 800 today
        s = StepBaseline.update(s, 50, "2026-12-22") // reboot, 50 new steps
        assertEquals(850, s.stepsToday)
        s = StepBaseline.update(s, 150, "2026-12-22")
        assertEquals(950, s.stepsToday)
    }

    @Test fun rollsOverAtMidnight() {
        var s = StepBaseline.update(null, 10_000, "2026-12-22")
        s = StepBaseline.update(s, 12_000, "2026-12-22")
        val prev = s
        s = StepBaseline.update(s, 12_300, "2026-12-23")
        assertEquals("2026-12-23", s.date)
        // The 300 unseen steps belong to the evening before, not to the new day.
        assertEquals(0, s.stepsToday)
        assertEquals(2_300, StepBaseline.closingSteps(prev, 12_300, "2026-12-23"))
        s = StepBaseline.update(s, 12_800, "2026-12-23")
        assertEquals(500, s.stepsToday)
    }

    @Test fun overnightGapNeverInflatesToday() {
        // Last reading at 6 pm with 8,000 steps; next one the following noon.
        var s = StepBaseline.State("2026-12-24", baseline = 100_000, lastCounter = 108_000, stepsToday = 8_000)
        s = StepBaseline.update(s, 129_466, "2026-12-25")
        assertEquals(0, s.stepsToday)
    }

    @Test fun gapOfSeveralDaysIsDropped() {
        val prev = StepBaseline.State("2026-12-20", baseline = 0, lastCounter = 5_000, stepsToday = 5_000)
        assertEquals(5_000, StepBaseline.closingSteps(prev, 60_000, "2026-12-25"))
    }

    @Test fun rebootAcrossMidnightCountsStepsSinceBoot() {
        val prev = StepBaseline.State("2026-12-24", baseline = 0, lastCounter = 9_000, stepsToday = 9_000)
        assertEquals(9_400, StepBaseline.closingSteps(prev, 400, "2026-12-25"))
    }
}

class CalcTest {
    @Test fun paceFor5kIn25min() {
        assertEquals(300.0, PaceCalculator.paceSecPerKm(5000.0, 25 * 60_000L)!!, 0.01)
        assertEquals("5:00", Formatters.pace(300.0))
    }

    @Test fun splitsInterpolateBoundary() {
        val t = SplitTracker(1000.0)
        t.update(500.0, 150_000)
        t.update(1500.0, 450_000) // constant 3.33 m/s → 1 km at 300 s
        assertEquals(1, t.all.size)
        assertEquals(300_000L, t.all[0].durationMs)
    }

    @Test fun durationFormatting() {
        assertEquals("28:40", Formatters.duration(1_720_000))
        assertEquals("1:04:12", Formatters.duration(3_852_000))
    }
}

class UnitsTest {
    @org.junit.Test fun parsesCommaAndDotDecimals() {
        org.junit.Assert.assertEquals(72.5f, com.pacely.app.core.util.Units.parseDecimal("72,5")!!, 1e-4f)
        org.junit.Assert.assertEquals(72.5f, com.pacely.app.core.util.Units.parseDecimal(" 72.5 ")!!, 1e-4f)
        org.junit.Assert.assertNull(com.pacely.app.core.util.Units.parseDecimal("7.2.5"))
        org.junit.Assert.assertNull(com.pacely.app.core.util.Units.parseDecimal("abc"))
    }

    @org.junit.Test fun filterKeepsSingleSeparatorAndDecimals() {
        org.junit.Assert.assertEquals("0,72", com.pacely.app.core.util.Units.filterDecimal("0,72,1"))
        org.junit.Assert.assertEquals("1.23", com.pacely.app.core.util.Units.filterDecimal("1.234"))
        org.junit.Assert.assertEquals("12", com.pacely.app.core.util.Units.filterDecimal("1a2"))
    }

    @org.junit.Test fun heightRoundTripsThroughImperial() {
        val (ft, inch) = com.pacely.app.core.util.Units.cmToFtIn(180f)
        org.junit.Assert.assertEquals(5, ft); org.junit.Assert.assertEquals(11, inch)
        org.junit.Assert.assertEquals(180.34f, com.pacely.app.core.util.Units.ftInToCm(5, 11), 0.01f)
    }

    @org.junit.Test fun localeDefaultsUnits() {
        org.junit.Assert.assertEquals(com.pacely.app.domain.model.UnitSystem.IMPERIAL, com.pacely.app.core.util.Units.defaultFor(java.util.Locale.US))
        org.junit.Assert.assertEquals(com.pacely.app.domain.model.UnitSystem.METRIC, com.pacely.app.core.util.Units.defaultFor(java.util.Locale("en", "IN")))
    }
}
