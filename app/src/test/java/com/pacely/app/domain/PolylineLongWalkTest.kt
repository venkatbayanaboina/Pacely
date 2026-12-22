package com.pacely.app.domain

import com.pacely.app.domain.model.GeoPoint
import com.pacely.app.domain.tracking.PolylineCodec
import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.random.Random

class PolylineLongWalkTest {

    /** ~45 min walk at 1 fix/s, split into a few pause segments, random wobble. */
    private fun walk(seed: Int, points: Int = 2700, segments: Int = 3): List<List<GeoPoint>> {
        val r = Random(seed)
        var lat = 12.0 + r.nextDouble(); var lng = 77.0 + r.nextDouble()
        return List(segments) {
            List(points / segments) {
                lat += (r.nextDouble() - 0.5) * 0.0004
                lng += (r.nextDouble() - 0.5) * 0.0004
                GeoPoint(lat, lng)
            }
        }
    }

    @Test fun longWalksRoundTripWithoutCrashing() {
        repeat(200) { seed ->
            val segs = walk(seed)
            val decoded = PolylineCodec.decodeSegments(PolylineCodec.encodeSegments(segs))
            assertEquals("seed $seed segment count", segs.size, decoded.size)
            segs.zip(decoded).forEach { (a, b) ->
                assertEquals(a.size, b.size)
                a.zip(b).forEach { (p, q) ->
                    assertEquals(p.lat, q.lat, 1e-5); assertEquals(p.lng, q.lng, 1e-5)
                }
            }
        }
    }

    /** Routes saved by the old '|'-joined format must never crash the screens that draw them. */
    @Test fun legacyFormatNeverThrows() {
        repeat(200) { seed ->
            val legacy = walk(seed).joinToString("|") { PolylineCodec.encode(it) }
            PolylineCodec.decodeSegments(legacy)
            assertEquals(true, PolylineCodec.isLegacy(legacy))
        }
        assertEquals(emptyList<List<GeoPoint>>(), PolylineCodec.decodeSegments("~~~~"))
    }

    @Test fun newFormatIsNotLegacy() {
        assertEquals(false, PolylineCodec.isLegacy(PolylineCodec.encodeSegments(walk(1))))
        assertEquals("", PolylineCodec.encodeSegments(emptyList()))
    }
}
