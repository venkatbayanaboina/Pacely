package com.pacely.app.feature.summary

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.pacely.app.core.designsystem.Pacely
import com.pacely.app.core.designsystem.StatTile
import com.pacely.app.core.util.Formatters
import com.pacely.app.domain.calc.ElevationProfile
import com.pacely.app.domain.model.UnitSystem

/** Climb, descent and (when there's a GPS track) an elevation chart over distance. */
@Composable
fun ElevationSection(profile: ElevationProfile?, gainM: Double, lossM: Double, units: UnitSystem) {
    val unit = Formatters.elevationUnit(units)
    Column {
        Row(Modifier.fillMaxWidth()) {
            val style = MaterialTheme.typography.headlineSmall
            StatTile("Climb", Formatters.elevationValue(gainM, units), unit = unit, modifier = Modifier.weight(1f), valueStyle = style, align = Alignment.Start)
            StatTile("Descent", Formatters.elevationValue(lossM, units), unit = unit, modifier = Modifier.weight(1f), valueStyle = style, align = Alignment.Start)
            profile?.let {
                StatTile("High − low", Formatters.elevationValue(it.rangeM, units), unit = unit, modifier = Modifier.weight(1f), valueStyle = style, align = Alignment.Start)
            }
        }
        profile?.let {
            Spacer(Modifier.height(16.dp))
            ElevationChart(it, units)
        }
    }
}

@Composable
private fun ElevationChart(p: ElevationProfile, units: UnitSystem) {
    val line = Pacely.colors.data.time
    val grid = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f)
    val unit = Formatters.elevationUnit(units)
    val desc = "Elevation chart: ${Formatters.elevationValue(p.rangeM, units)} $unit between lowest and highest point"
    Box(Modifier.fillMaxWidth().height(140.dp).semantics { contentDescription = desc }) {
        Canvas(Modifier.fillMaxWidth().height(140.dp)) {
            val pts = p.points
            if (pts.size < 2) return@Canvas
            // Flat walks still get some height on the chart, so 2 m of noise doesn't look like a hill.
            val top = maxOf(p.rangeM, 10.0) * 1.15
            val span = p.distanceM.coerceAtLeast(1.0)
            fun x(d: Double) = (d / span).toFloat() * size.width
            fun y(h: Double) = size.height - (h / top).toFloat() * size.height
            for (i in 1..3) {
                val gy = size.height * i / 4f
                drawLine(grid, Offset(0f, gy), Offset(size.width, gy), strokeWidth = 1.dp.toPx())
            }
            val path = Path().apply {
                moveTo(x(pts.first().distanceM), y(pts.first().altitudeM))
                pts.drop(1).forEach { lineTo(x(it.distanceM), y(it.altitudeM)) }
            }
            val fill = Path().apply {
                addPath(path)
                lineTo(x(pts.last().distanceM), size.height)
                lineTo(x(pts.first().distanceM), size.height)
                close()
            }
            drawPath(fill, Brush.verticalGradient(listOf(line.copy(alpha = 0.30f), line.copy(alpha = 0f))))
            drawPath(path, line, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        Text(
            "${Formatters.elevationValue(maxOf(p.rangeM, 10.0) * 1.15, units)} $unit",
            style = MaterialTheme.typography.labelSmall, color = Pacely.colors.textTertiary,
            modifier = Modifier.align(Alignment.TopStart),
        )
        Text(
            "${Formatters.distanceValue(p.distanceM, units)} ${Formatters.distanceUnit(units)}",
            style = MaterialTheme.typography.labelSmall, color = Pacely.colors.textTertiary,
            modifier = Modifier.align(Alignment.BottomEnd),
        )
    }
}
