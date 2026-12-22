package com.pacely.app.domain.tracking

import com.pacely.app.domain.model.GeoPoint
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

object GeoMath {
    const val EARTH_RADIUS_M = 6_371_008.8

    /** Great-circle distance in metres (haversine). */
    fun distanceM(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLng = Math.toRadians(lng2 - lng1)
        val a = sin(dLat / 2).let { it * it } +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLng / 2).let { it * it }
        return 2 * EARTH_RADIUS_M * atan2(sqrt(a), sqrt(1 - a))
    }

    fun distanceM(a: GeoPoint, b: GeoPoint) = distanceM(a.lat, a.lng, b.lat, b.lng)

    fun pathLengthM(points: List<GeoPoint>): Double =
        points.zipWithNext().sumOf { (a, b) -> distanceM(a, b) }

    /** Metres per degree of latitude/longitude at the given latitude (local flat approximation). */
    fun metersPerDegLat(): Double = Math.PI * EARTH_RADIUS_M / 180.0
    fun metersPerDegLng(lat: Double): Double = metersPerDegLat() * cos(Math.toRadians(lat))
}
