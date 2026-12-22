package com.pacely.app.domain.tracking

import com.pacely.app.domain.model.GeoPoint
import kotlin.math.abs
import kotlin.math.roundToLong

/** Google encoded-polyline algorithm (precision 5) + Douglas–Peucker simplification. */
object PolylineCodec {

    /**
     * Encoded-polyline characters are '?'..'~' (63..126), so the segment separator and the
     * format marker must sit outside that range. The first format joined segments with '|'
     * (124), which also occurs inside encoded data: splitting on it cut values in half and
     * crashed the decoder on longer routes. Current format: "2:" + segments joined by ','.
     */
    private const val FORMAT_V2 = "2:"
    private const val SEPARATOR = ','

    fun encodeSegments(segments: List<List<GeoPoint>>): String {
        val parts = segments.filter { it.isNotEmpty() }
        if (parts.isEmpty()) return ""
        return FORMAT_V2 + parts.joinToString(SEPARATOR.toString()) { encode(it) }
    }

    /** True for routes saved in the old '|'-separated format, which may decode wrongly. */
    fun isLegacy(encoded: String?): Boolean = !encoded.isNullOrEmpty() && !encoded.startsWith(FORMAT_V2)

    /** Never throws: a damaged string yields whatever could be decoded. */
    fun decodeSegments(encoded: String?): List<List<GeoPoint>> {
        if (encoded.isNullOrEmpty()) return emptyList()
        val parts = if (encoded.startsWith(FORMAT_V2)) {
            encoded.substring(FORMAT_V2.length).split(SEPARATOR)
        } else {
            encoded.split('|') // legacy; repaired from track points at startup
        }
        return parts.map { decode(it) }.filter { it.isNotEmpty() }
    }

    fun encode(points: List<GeoPoint>): String {
        val sb = StringBuilder()
        var prevLat = 0L
        var prevLng = 0L
        for (p in points) {
            val lat = (p.lat * 1e5).roundToLong()
            val lng = (p.lng * 1e5).roundToLong()
            encodeValue(lat - prevLat, sb)
            encodeValue(lng - prevLng, sb)
            prevLat = lat; prevLng = lng
        }
        return sb.toString()
    }

    private fun encodeValue(value: Long, sb: StringBuilder) {
        var v = if (value < 0) (value shl 1).inv() else value shl 1
        while (v >= 0x20) {
            sb.append(((0x20 or (v and 0x1f).toInt()) + 63).toChar())
            v = v shr 5
        }
        sb.append((v + 63).toInt().toChar())
    }

    fun decode(encoded: String): List<GeoPoint> {
        val out = ArrayList<GeoPoint>()
        var index = 0
        var lat = 0L
        var lng = 0L
        while (index < encoded.length) {
            val (dLat, i1) = decodeValue(encoded, index) ?: break
            val (dLng, i2) = decodeValue(encoded, i1) ?: break
            index = i2
            lat += dLat; lng += dLng
            out += GeoPoint(lat / 1e5, lng / 1e5)
        }
        return out
    }

    /** Returns null if [s] ends mid-value or holds a character outside the alphabet. */
    private fun decodeValue(s: String, start: Int): Pair<Long, Int>? {
        var result = 0L
        var shift = 0
        var i = start
        var b: Int
        do {
            if (i >= s.length || shift > 60) return null
            b = s[i++].code - 63
            if (b !in 0..63) return null
            result = result or ((b and 0x1f).toLong() shl shift)
            shift += 5
        } while (b >= 0x20)
        val value = if (result and 1L != 0L) (result shr 1).inv() else result shr 1
        return value to i
    }

    /** Douglas–Peucker; [toleranceM] ≈ 3 m removes GPS zig-zag without changing the shape. */
    fun simplify(points: List<GeoPoint>, toleranceM: Double = 3.0): List<GeoPoint> {
        if (points.size < 3) return points
        val keep = BooleanArray(points.size)
        keep[0] = true; keep[points.lastIndex] = true
        val stack = ArrayDeque<Pair<Int, Int>>()
        stack.addLast(0 to points.lastIndex)
        val refLat = points[0].lat
        val mLat = GeoMath.metersPerDegLat()
        val mLng = GeoMath.metersPerDegLng(refLat)
        fun x(p: GeoPoint) = p.lng * mLng
        fun y(p: GeoPoint) = p.lat * mLat
        while (stack.isNotEmpty()) {
            val (s, e) = stack.removeLast()
            var maxD = 0.0
            var idx = -1
            val ax = x(points[s]); val ay = y(points[s])
            val bx = x(points[e]); val by = y(points[e])
            val dx = bx - ax; val dy = by - ay
            val len2 = dx * dx + dy * dy
            for (i in s + 1 until e) {
                val px = x(points[i]); val py = y(points[i])
                val d = if (len2 == 0.0) {
                    kotlin.math.hypot(px - ax, py - ay)
                } else {
                    abs(dy * px - dx * py + bx * ay - by * ax) / kotlin.math.sqrt(len2)
                }
                if (d > maxD) { maxD = d; idx = i }
            }
            if (idx != -1 && maxD > toleranceM) {
                keep[idx] = true
                stack.addLast(s to idx)
                stack.addLast(idx to e)
            }
        }
        return points.filterIndexed { i, _ -> keep[i] }
    }
}
