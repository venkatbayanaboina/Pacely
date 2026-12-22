package com.pacely.app.core.util

import com.pacely.app.domain.model.UnitSystem
import java.util.Locale
import kotlin.math.roundToInt

/** Unit conversion + locale-aware number parsing used by forms. Storage is always metric. */
object Units {
    const val CM_PER_INCH = 2.54f
    const val LB_PER_KG = 2.2046226f
    const val M_PER_FT = 0.3048f

    fun cmToFtIn(cm: Float): Pair<Int, Int> {
        val totalIn = (cm / CM_PER_INCH).roundToInt()
        return totalIn / 12 to totalIn % 12
    }

    fun ftInToCm(ft: Int, inch: Int): Float = (ft * 12 + inch) * CM_PER_INCH

    fun kgToLb(kg: Float) = kg * LB_PER_KG
    fun lbToKg(lb: Float) = lb / LB_PER_KG

    fun heightLabel(cm: Float, units: UnitSystem): String =
        if (units == UnitSystem.IMPERIAL) cmToFtIn(cm).let { (f, i) -> "$f′ $i″" } else "${cm.roundToInt()} cm"

    fun weightLabel(kg: Float, units: UnitSystem): String =
        if (units == UnitSystem.IMPERIAL) "${kgToLb(kg).roundToInt()} lb" else String.format(Locale.getDefault(), "%.1f kg", kg)

    fun strideLabel(m: Float, units: UnitSystem): String =
        if (units == UnitSystem.IMPERIAL) String.format(Locale.getDefault(), "%.2f ft", m / M_PER_FT)
        else String.format(Locale.getDefault(), "%.2f m", m)

    /** Accepts both "72.5" and "72,5" regardless of device locale. Returns null if not a number. */
    fun parseDecimal(input: String): Float? {
        val cleaned = input.trim().replace(',', '.')
        if (cleaned.count { it == '.' } > 1) return null
        return cleaned.toFloatOrNull()
    }

    /** Keyboard filter: digits plus a single decimal separator ('.' or ','), max [maxDecimals]. */
    fun filterDecimal(input: String, maxDecimals: Int = 2, maxLength: Int = 6): String {
        val sb = StringBuilder()
        var sepSeen = false
        var decimals = 0
        for (ch in input) {
            when {
                ch.isDigit() -> if (!sepSeen || decimals < maxDecimals) { sb.append(ch); if (sepSeen) decimals++ }
                (ch == '.' || ch == ',') && !sepSeen && maxDecimals > 0 -> { sb.append(ch); sepSeen = true }
            }
            if (sb.length >= maxLength) break
        }
        return sb.toString()
    }

    /** Imperial for US, Liberia, Myanmar; metric everywhere else. */
    fun defaultFor(locale: Locale = Locale.getDefault()): UnitSystem =
        if (locale.country in setOf("US", "LR", "MM")) UnitSystem.IMPERIAL else UnitSystem.METRIC
}
