package com.pacely.app.core.util

import com.pacely.app.domain.model.UnitSystem
import java.text.NumberFormat
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

/** Formatting rules from docs/02-frontend-ui.md §5. */
object Formatters {
    private const val METERS_PER_MILE = 1609.344

    fun distanceValue(meters: Double, units: UnitSystem = UnitSystem.METRIC): String {
        val v = if (units == UnitSystem.IMPERIAL) meters / METERS_PER_MILE else meters / 1000.0
        return if (v >= 100) String.format(Locale.US, "%.1f", v) else String.format(Locale.US, "%.2f", v)
    }

    fun distanceKm(meters: Double) = distanceValue(meters, UnitSystem.METRIC)

    fun distanceUnit(units: UnitSystem) = if (units == UnitSystem.IMPERIAL) "mi" else "km"

    /** Climb or height difference: whole metres, or feet in imperial. */
    fun elevationValue(meters: Double, units: UnitSystem): String =
        (if (units == UnitSystem.IMPERIAL) meters * 3.28084 else meters).roundToInt().toString()

    fun elevationUnit(units: UnitSystem) = if (units == UnitSystem.IMPERIAL) "ft" else "m"

    /** "28:40" or "1:04:12". */
    fun duration(ms: Long): String {
        val total = (ms / 1000).coerceAtLeast(0)
        val h = total / 3600
        val m = (total % 3600) / 60
        val s = total % 60
        return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, s)
        else String.format(Locale.US, "%02d:%02d", m, s)
    }

    /** "5:31" (minutes:seconds per km) from seconds per km; converts to per-mile for imperial. */
    fun pace(secPerKm: Double?, units: UnitSystem = UnitSystem.METRIC): String {
        if (secPerKm == null || secPerKm.isNaN() || secPerKm.isInfinite() || secPerKm > 3600) return "–:––"
        val sec = if (units == UnitSystem.IMPERIAL) secPerKm * METERS_PER_MILE / 1000 else secPerKm
        val total = sec.roundToInt()
        return String.format(Locale.US, "%d:%02d", total / 60, total % 60)
    }

    /** "45s", "4m 30s", "1h 05m". */
    fun minutesSeconds(ms: Long): String {
        val total = (ms / 1000).coerceAtLeast(0)
        val h = total / 3600; val m = (total % 3600) / 60; val s = total % 60
        return when {
            h > 0 -> String.format(Locale.US, "%dh %02dm", h, m)
            m > 0 -> String.format(Locale.US, "%dm %02ds", m, s)
            else -> "${s}s"
        }
    }

    /** Pace unit, e.g. "min/km" — pace is minutes per distance unit, not metres. */
    fun paceUnit(units: UnitSystem) = "min/${distanceUnit(units)}"

    /** Speed from a pace: "9.7" (km/h, or mph for imperial). */
    fun speed(secPerKm: Double?, units: UnitSystem = UnitSystem.METRIC): String {
        if (secPerKm == null || secPerKm.isNaN() || secPerKm.isInfinite() || secPerKm <= 0 || secPerKm > 3600) return "–"
        val kmh = 3600.0 / secPerKm
        val v = if (units == UnitSystem.IMPERIAL) kmh * 1000 / METERS_PER_MILE else kmh
        return String.format(Locale.US, "%.1f", v)
    }

    fun speedUnit(units: UnitSystem) = if (units == UnitSystem.IMPERIAL) "mph" else "km/h"

    fun steps(steps: Int): String = NumberFormat.getIntegerInstance().format(steps)

    fun dateTime(epochMs: Long): String =
        DateTimeFormatter.ofPattern("EEE d MMM · HH:mm")
            .format(Instant.ofEpochMilli(epochMs).atZone(ZoneId.systemDefault()))

    fun shortDate(epochMs: Long): String =
        DateTimeFormatter.ofPattern("EEE d MMM")
            .format(Instant.ofEpochMilli(epochMs).atZone(ZoneId.systemDefault()))

    fun monthYear(epochMs: Long): String =
        DateTimeFormatter.ofPattern("MMMM yyyy")
            .format(Instant.ofEpochMilli(epochMs).atZone(ZoneId.systemDefault()))

    /** "Today · 07:12", "Yesterday · 18:30", "Tuesday · 06:45", or "Sun 3 Nov". */
    fun relativeDay(epochMs: Long): String {
        val zdt = Instant.ofEpochMilli(epochMs).atZone(ZoneId.systemDefault())
        val days = java.time.temporal.ChronoUnit.DAYS.between(zdt.toLocalDate(), java.time.LocalDate.now())
        val time = DateTimeFormatter.ofPattern("HH:mm").format(zdt)
        return when {
            days == 0L -> "Today · $time"
            days == 1L -> "Yesterday · $time"
            days in 2..6 -> DateTimeFormatter.ofPattern("EEEE").format(zdt) + " · $time"
            else -> shortDate(epochMs)
        }
    }
}
