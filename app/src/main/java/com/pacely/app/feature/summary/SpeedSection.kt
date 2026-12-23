package com.pacely.app.feature.summary

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.pacely.app.core.designsystem.Pacely
import com.pacely.app.core.designsystem.PacelyColors
import com.pacely.app.core.designsystem.PacelyType
import com.pacely.app.core.designsystem.StatTile
import com.pacely.app.core.util.Formatters
import com.pacely.app.domain.calc.SpeedAnalysis
import com.pacely.app.domain.calc.SpeedStats
import com.pacely.app.domain.model.UnitSystem
import java.util.Locale

private const val KM_PER_MILE = 1.609344

private fun UnitSystem.speed(kmh: Double) = if (this == UnitSystem.IMPERIAL) kmh / KM_PER_MILE else kmh
private fun UnitSystem.speedUnit() = if (this == UnitSystem.IMPERIAL) "mph" else "km/h"
private fun fmt(v: Double) = String.format(Locale.US, "%.1f", v)

/** Avg / max / min speed, time near top speed, speed-over-time chart and zones. */
@Composable
fun SpeedSection(stats: SpeedStats, units: UnitSystem) {
    val unit = units.speedUnit()
    Row(Modifier.fillMaxWidth()) {
        StatTile("Avg speed", fmt(units.speed(stats.avgKmh)), unit = unit, modifier = Modifier.weight(1f), valueStyle = MaterialTheme.typography.headlineSmall, align = Alignment.Start)
        StatTile("Max speed", fmt(units.speed(stats.maxKmh)), unit = unit, modifier = Modifier.weight(1f), valueStyle = MaterialTheme.typography.headlineSmall, align = Alignment.Start)
        StatTile("Min speed", fmt(units.speed(stats.minMovingKmh)), unit = unit, modifier = Modifier.weight(1f), valueStyle = MaterialTheme.typography.headlineSmall, align = Alignment.Start)
    }
    Spacer(Modifier.height(16.dp))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        InfoChip(
            "At top speed", Formatters.minutesSeconds(stats.timeNearMaxMs),
            "≥ ${fmt(units.speed(stats.maxKmh * SpeedAnalysis.NEAR_MAX))} $unit", Pacely.colors.data.speed, Modifier.weight(1f),
        )
        InfoChip("Stopped", Formatters.minutesSeconds(stats.stoppedMs), "below ${fmt(units.speed(SpeedAnalysis.STOPPED_KMH))} $unit", Pacely.colors.warning, Modifier.weight(1f))
    }

    Spacer(Modifier.height(20.dp))
    Text("SPEED OVER TIME", style = MaterialTheme.typography.labelSmall, color = Pacely.colors.textTertiary)
    Spacer(Modifier.height(8.dp))
    SpeedChart(stats, units)
    Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
        Text("0 min", style = MaterialTheme.typography.labelSmall, color = Pacely.colors.textTertiary, modifier = Modifier.weight(1f))
        Text("${stats.durationMs / 60_000} min", style = MaterialTheme.typography.labelSmall, color = Pacely.colors.textTertiary)
    }
    Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(width = 14.dp, height = 3.dp).clip(CircleShape).background(PacelyColors.SpeedGradient))
        Text("  Speed", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(16.dp))
        Box(Modifier.size(width = 14.dp, height = 2.dp).background(MaterialTheme.colorScheme.onSurfaceVariant))
        Text("  Average", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(16.dp))
        Box(Modifier.size(8.dp).clip(CircleShape).background(Pacely.colors.success))
        Text("  Top speed", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }

    Spacer(Modifier.height(22.dp))
    Text("TIME IN SPEED ZONES", style = MaterialTheme.typography.labelSmall, color = Pacely.colors.textTertiary)
    Spacer(Modifier.height(10.dp))
    ZoneBars(stats, units)
}

@Composable
private fun InfoChip(title: String, value: String, hint: String, tint: Color, modifier: Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(16.dp)).background(tint.copy(alpha = 0.10f)).padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Text(title, style = MaterialTheme.typography.labelSmall, color = tint)
        Text(value, style = MaterialTheme.typography.titleLarge.merge(PacelyType.numericBody), color = MaterialTheme.colorScheme.onSurface)
        Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
    }
}

@Composable
private fun SpeedChart(stats: SpeedStats, units: UnitSystem) {
    val line = PacelyColors.SpeedStart
    val avgColor = MaterialTheme.colorScheme.onSurfaceVariant
    val grid = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f)
    val maxDot = Pacely.colors.success
    val dash = remember { PathEffect.dashPathEffect(floatArrayOf(10f, 8f)) }
    val desc = "Speed chart: average ${fmt(units.speed(stats.avgKmh))}, top ${fmt(units.speed(stats.maxKmh))} ${units.speedUnit()}"
    Box(Modifier.fillMaxWidth().height(170.dp).semantics { contentDescription = desc }) {
        Canvas(Modifier.matchParentSize()) {
            val pts = stats.chart
            if (pts.size < 2) return@Canvas
            val top = stats.maxKmh.coerceAtLeast(1.0) * 1.12
            val dur = stats.durationMs.coerceAtLeast(1L).toFloat()
            fun x(ms: Long) = ms / dur * size.width
            fun y(kmh: Double) = size.height - (kmh / top).toFloat() * size.height
            for (i in 1..3) {
                val gy = size.height * i / 4f
                drawLine(grid, Offset(0f, gy), Offset(size.width, gy), strokeWidth = 1.dp.toPx())
            }
            val path = Path().apply {
                moveTo(x(pts.first().movingMs), y(pts.first().kmh))
                pts.drop(1).forEach { lineTo(x(it.movingMs), y(it.kmh)) }
            }
            val fill = Path().apply {
                addPath(path)
                lineTo(x(pts.last().movingMs), size.height)
                lineTo(x(pts.first().movingMs), size.height)
                close()
            }
            drawPath(fill, Brush.verticalGradient(listOf(PacelyColors.SpeedEnd.copy(alpha = 0.30f), line.copy(alpha = 0f))))
            drawPath(path, Brush.horizontalGradient(listOf(PacelyColors.SpeedStart, PacelyColors.SpeedEnd)), style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            val ay = y(stats.avgKmh)
            drawLine(avgColor, Offset(0f, ay), Offset(size.width, ay), strokeWidth = 1.5.dp.toPx(), pathEffect = dash)
            val peak = pts.maxBy { it.kmh }
            drawCircle(maxDot, 5.dp.toPx(), Offset(x(peak.movingMs), y(peak.kmh)))
        }
        Text(
            "${fmt(units.speed(stats.maxKmh * 1.12))} ${units.speedUnit()}",
            style = MaterialTheme.typography.labelSmall, color = Pacely.colors.textTertiary,
            modifier = Modifier.align(Alignment.TopStart),
        )
    }
}

@Composable
private fun ZoneBars(stats: SpeedStats, units: UnitSystem) {
    val total = stats.zones.sumOf { it.timeMs }.coerceAtLeast(1L)
    val longest = stats.zones.maxOf { it.timeMs }.coerceAtLeast(1L)
    val colors = listOf(
        Pacely.colors.data.distance, Pacely.colors.success, Pacely.colors.warning, Pacely.colors.data.energy,
        if (Pacely.colors.dark) Color(0xFFFF5C8A) else Color(0xFFE0245E),
    )
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        stats.zones.forEachIndexed { i, z ->
            val range = if (z.toKmh == null) "${fmt(units.speed(z.fromKmh))}+" else "${fmt(units.speed(z.fromKmh))}–${fmt(units.speed(z.toKmh))}"
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.width(96.dp)) {
                    Text(z.label, style = MaterialTheme.typography.bodyMedium)
                    Text("$range ${units.speedUnit()}", style = MaterialTheme.typography.labelSmall, color = Pacely.colors.textTertiary, maxLines = 1)
                }
                Box(Modifier.weight(1f).height(10.dp).clip(CircleShape).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f))) {
                    if (z.timeMs > 0) {
                        Box(
                            Modifier.fillMaxWidth((z.timeMs.toFloat() / longest).coerceIn(0.03f, 1f)).height(10.dp)
                                .clip(CircleShape).background(colors[i % colors.size]),
                        )
                    }
                }
                Column(Modifier.width(72.dp), horizontalAlignment = Alignment.End) {
                    Text(Formatters.minutesSeconds(z.timeMs), style = PacelyType.numericBody)
                    Text("${(z.timeMs * 100 / total)}%", style = MaterialTheme.typography.labelSmall, color = Pacely.colors.textTertiary)
                }
            }
        }
    }
}
