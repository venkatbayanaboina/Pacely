package com.pacely.app.core.designsystem

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pacely.app.domain.model.GeoPoint
import com.pacely.app.domain.model.GpsMode
import kotlinx.coroutines.launch
import kotlin.math.cos

// ─────────────────────────────────────────── Buttons ───────────────────────────────────────────

/** 56 dp gradient pill CTA with press-scale, loading state and glow. */
@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    icon: ImageVector? = null,
) {
    val interaction = remember { MutableInteractionSource() }
    val haptics = LocalHapticFeedback.current
    val active = enabled && !loading
    Box(
        modifier
            .fillMaxWidth()
            .height(56.dp)
            .pressScale(interaction, active)
            .alpha(if (enabled) 1f else 0.45f)
            .shadow(if (active) 16.dp else 0.dp, CircleShape, ambientColor = PacelyColors.Ember.copy(alpha = 0.35f), spotColor = PacelyColors.Ember.copy(alpha = 0.35f))
            .clip(CircleShape)
            .background(PacelyColors.CtaGradient)
            .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.30f), Color.Transparent)), CircleShape)
            .clickable(interaction, ripple(color = Color.White), enabled = active, role = Role.Button) {
                haptics.performHapticFeedback(HapticFeedbackType.ContextClick); onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        if (loading) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                Spacer(Modifier.width(10.dp))
                Text("Saving…", style = MaterialTheme.typography.labelLarge, color = Color.White)
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (icon != null) {
                    Icon(icon, null, tint = Color.White, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(8.dp))
                }
                Text(text, style = MaterialTheme.typography.labelLarge, color = Color.White)
            }
        }
    }
}

/** Glass pill secondary button. */
@Composable
fun SecondaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, height: Dp = 56.dp) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier
            .height(height)
            .pressScale(interaction)
            .glass(CircleShape, elevation = 0.dp)
            .clickable(interaction, ripple(), role = Role.Button, onClick = onClick)
            .padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Icon(icon, null, modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurface)
                Spacer(Modifier.width(8.dp))
            }
            Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

/** Large circular action (start / resume / pause). */
@Composable
fun RoundActionButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 88.dp,
    gradient: Boolean = true,
    pulsing: Boolean = false,
) {
    val interaction = remember { MutableInteractionSource() }
    val haptics = LocalHapticFeedback.current
    val c = Pacely.colors
    Box(modifier.size(size + 24.dp), contentAlignment = Alignment.Center) {
        if (pulsing) {
            val t = rememberInfiniteTransition(label = "pulse")
            val p by t.animateFloat(0f, 1f, infiniteRepeatable(tween(1400, easing = LinearEasing), RepeatMode.Restart), label = "p")
            Box(
                Modifier.size(size).graphicsLayer { scaleX = 1f + p * 0.28f; scaleY = 1f + p * 0.28f; alpha = 1f - p }
                    .border(3.dp, PacelyColors.Ember, CircleShape),
            )
        }
        Box(
            Modifier
                .size(size)
                .pressScale(interaction, pressed = 0.92f)
                .shadow(if (gradient) 24.dp else 12.dp, CircleShape, ambientColor = if (gradient) PacelyColors.Ember.copy(alpha = 0.45f) else c.shadow, spotColor = if (gradient) PacelyColors.Ember.copy(alpha = 0.45f) else c.shadow)
                .clip(CircleShape)
                .then(if (gradient) Modifier.background(PacelyColors.CtaGradient) else Modifier.background(c.solidControl))
                .clickable(interaction, ripple(color = Color.White), role = Role.Button) {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress); onClick()
                }
                .semantics { this.contentDescription = contentDescription },
            contentAlignment = Alignment.Center,
        ) { Icon(icon, null, tint = Color.White, modifier = Modifier.size(size * 0.42f)) }
    }
}

/** Must be held for [holdMs] — prevents accidental finishes. */
@Composable
fun HoldToStopButton(
    icon: ImageVector,
    label: String,
    onConfirmed: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 88.dp,
    holdMs: Int = 1500,
) {
    val progress = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val ring = MaterialTheme.colorScheme.error
    val bg = Pacely.colors.solidControl
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = modifier) {
        Box(
            Modifier
                .size(size)
                .graphicsLayer { val s = 1f - progress.value * 0.06f; scaleX = s; scaleY = s }
                .semantics { contentDescription = "$label, press and hold" }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown()
                        haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
                        val job = scope.launch {
                            progress.animateTo(1f, tween(holdMs, easing = LinearEasing))
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onConfirmed()
                        }
                        waitForUpOrCancellation()
                        if (progress.value < 1f) {
                            job.cancel()
                            scope.launch { progress.animateTo(0f, tween(Motion.STANDARD, easing = Motion.Standard)) }
                        }
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.fillMaxSize()) {
                drawCircle(bg)
                drawCircle(ring.copy(alpha = 0.25f), style = Stroke(4.dp.toPx()))
                drawArc(ring, -90f, 360f * progress.value, false, style = Stroke(6.dp.toPx(), cap = StrokeCap.Round))
            }
            Icon(icon, null, tint = Color.White, modifier = Modifier.size(size * 0.38f))
        }
        Spacer(Modifier.height(8.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

// ─────────────────────────────────────── Selection controls ───────────────────────────────────────

/** Glass segmented toggle with a sliding gradient indicator. */
@Composable
fun <T> SegmentedToggle(
    options: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    label: (T) -> String,
    modifier: Modifier = Modifier,
    height: Dp = 48.dp,
) {
    val haptics = LocalHapticFeedback.current
    val index = options.indexOf(selected).coerceAtLeast(0)
    BoxWithConstraints(
        modifier.fillMaxWidth().height(height).glass(CircleShape, elevation = 0.dp).padding(4.dp),
    ) {
        val segW = maxWidth / options.size
        val offset by animateDpAsState(segW * index, tween(Motion.STANDARD, easing = Motion.Standard), label = "seg")
        Box(
            Modifier.offset(x = offset).width(segW).fillMaxHeight()
                .shadow(4.dp, CircleShape, ambientColor = PacelyColors.Ember.copy(alpha = 0.25f), spotColor = PacelyColors.Ember.copy(alpha = 0.25f))
                .clip(CircleShape).background(PacelyColors.Ember),
        )
        Row(Modifier.fillMaxSize()) {
            options.forEachIndexed { i, opt ->
                val sel = i == index
                val color by animateColorAsState(if (sel) Color.White else MaterialTheme.colorScheme.onSurfaceVariant, tween(Motion.STANDARD), label = "segc")
                Box(
                    Modifier.weight(1f).fillMaxHeight().clip(CircleShape)
                        .selectable(sel, role = Role.Tab) { haptics.performHapticFeedback(HapticFeedbackType.SegmentTick); onSelect(opt) },
                    contentAlignment = Alignment.Center,
                ) { Text(label(opt), style = MaterialTheme.typography.labelLarge, color = color) }
            }
        }
    }
}

/** Selectable glass chip. */
@Composable
fun GlassChip(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val interaction = remember { MutableInteractionSource() }
    val haptics = LocalHapticFeedback.current
    val c = Pacely.colors
    val textColor by animateColorAsState(if (selected) c.accent else MaterialTheme.colorScheme.onSurface, label = "chip")
    Box(
        modifier
            .height(40.dp)
            .pressScale(interaction)
            .then(if (selected) Modifier.clip(CircleShape).background(c.accentSoft).border(1.dp, c.accent.copy(alpha = 0.45f), CircleShape) else Modifier.glass(CircleShape, elevation = 0.dp))
            .selectable(selected, interactionSource = interaction, indication = ripple(), role = Role.RadioButton) {
                haptics.performHapticFeedback(HapticFeedbackType.SegmentTick); onClick()
            }
            .padding(horizontal = 18.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = MaterialTheme.typography.labelLarge, color = textColor) }
}

// ─────────────────────────────────────────── Data display ───────────────────────────────────────────

@Composable
fun StatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    unit: String? = null,
    valueStyle: TextStyle = MaterialTheme.typography.headlineMedium,
    align: Alignment.Horizontal = Alignment.CenterHorizontally,
) {
    Column(
        modifier.semantics(mergeDescendants = true) { contentDescription = "$label $value ${unit.orEmpty()}" },
        horizontalAlignment = align,
    ) {
        ValueWithUnit(value, unit, valueStyle, MaterialTheme.typography.labelLarge)
        Spacer(Modifier.height(2.dp))
        Text(label.uppercase(), style = MaterialTheme.typography.labelSmall, color = Pacely.colors.textTertiary)
    }
}

/**
 * A number with a smaller unit after it ("8:06 /km", "12 kcal"), aligned on the text
 * baseline so different font sizes sit on the same line.
 */
@Composable
fun ValueWithUnit(
    value: String,
    unit: String?,
    valueStyle: TextStyle,
    unitStyle: TextStyle = MaterialTheme.typography.bodySmall,
    modifier: Modifier = Modifier,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    Row(modifier) {
        Text(value, style = valueStyle, color = valueColor, maxLines = 1, modifier = Modifier.alignByBaseline())
        if (unit != null) {
            Text(
                unit, style = unitStyle, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1,
                modifier = Modifier.alignByBaseline().padding(start = 4.dp),
            )
        }
    }
}

/** Small glass metric tile: icon, value (+unit), label — stacked so it fits a 3-up row. */
@Composable
fun MetricChip(icon: ImageVector, value: String, label: String, tint: Color, modifier: Modifier = Modifier, unit: String? = null) {
    Column(
        modifier.glass(RoundedCornerShape(Radius.md), elevation = 0.dp).padding(14.dp)
            .semantics(mergeDescendants = true) { contentDescription = "$label $value ${unit.orEmpty()}" },
    ) {
        Box(
            Modifier.size(32.dp).clip(RoundedCornerShape(10.dp)).background(tint.copy(alpha = if (Pacely.colors.dark) 0.20f else 0.14f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, tint = tint, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.height(10.dp))
        ValueWithUnit(value, unit, MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"), MaterialTheme.typography.bodySmall)
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
    }
}

/** Daily goal ring with an Ember → Rose gradient sweep. */
@Composable
fun GoalRing(
    progress: Float,
    modifier: Modifier = Modifier,
    size: Dp = 220.dp,
    stroke: Dp = 14.dp,
    content: @Composable () -> Unit,
) {
    val animated by animateFloatAsState(progress.coerceIn(0f, 1f), tween(900, easing = Motion.EmphasizedDecelerate), label = "ring")
    val track = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.07f)
    val done = Pacely.colors.success
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val s = stroke.toPx()
            val inset = s / 2
            val arc = Size(this.size.width - s, this.size.height - s)
            drawArc(track, 0f, 360f, false, Offset(inset, inset), arc, style = Stroke(s))
            if (animated > 0f) {
                val brush = if (progress >= 1f) Brush.sweepGradient(listOf(done, done)) else
                    Brush.sweepGradient(listOf(PacelyColors.CtaStart, PacelyColors.CtaEnd, PacelyColors.CtaStart))
                rotateArc { drawArc(brush, -90f, 360f * animated, false, Offset(inset, inset), arc, style = Stroke(s, cap = StrokeCap.Round)) }
            }
        }
        content()
    }
}

private inline fun androidx.compose.ui.graphics.drawscope.DrawScope.rotateArc(block: androidx.compose.ui.graphics.drawscope.DrawScope.() -> Unit) = block()

/** Frosted GPS status pill (tint-only — it sits over a MapView). */
@Composable
fun GpsPill(mode: GpsMode, accuracyM: Float?, modifier: Modifier = Modifier, locationOff: Boolean = false) {
    val c = Pacely.colors
    val (bars, label, color) = when {
        locationOff -> Triple(0, "Location off", MaterialTheme.colorScheme.error)
        mode == GpsMode.STEPS_ONLY -> Triple(0, "Steps only", c.warning)
        mode == GpsMode.SEARCHING || accuracyM == null -> Triple(0, "Finding GPS…", MaterialTheme.colorScheme.onSurfaceVariant)
        accuracyM < 10 -> Triple(3, "GPS strong", c.success)
        accuracyM < 20 -> Triple(2, "GPS good", c.warning)
        else -> Triple(1, "GPS weak", MaterialTheme.colorScheme.error)
    }
    Row(
        modifier.glass(CircleShape, blur = true, elevation = 6.dp)
            .padding(horizontal = 14.dp, vertical = 8.dp)
            .semantics(mergeDescendants = true) { contentDescription = label },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        for (i in 1..3) {
            Box(
                Modifier.align(Alignment.Bottom).width(4.dp).height((5 + i * 4).dp).clip(RoundedCornerShape(2.dp))
                    .background(if (i <= bars) color else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.15f)),
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
    }
}

/** Route drawn with Canvas — path built once per size via drawWithCache. */
@Composable
fun RouteThumbnail(segments: List<List<GeoPoint>>, modifier: Modifier = Modifier) {
    val bg = MaterialTheme.colorScheme.onSurface.copy(alpha = if (Pacely.colors.dark) 0.06f else 0.05f)
    val start = Pacely.colors.success
    val end = MaterialTheme.colorScheme.error
    val halo = Pacely.colors.routeHalo
    Box(
        modifier.clip(RoundedCornerShape(Radius.md)).background(bg).drawWithCache {
            val all = segments.flatten()
            if (all.size < 2) return@drawWithCache onDrawBehind { }
            val minLat = all.minOf { it.lat }; val maxLat = all.maxOf { it.lat }
            val minLng = all.minOf { it.lng }; val maxLng = all.maxOf { it.lng }
            val lngScale = cos(Math.toRadians((minLat + maxLat) / 2))
            val w = ((maxLng - minLng) * lngScale).coerceAtLeast(1e-9)
            val h = (maxLat - minLat).coerceAtLeast(1e-9)
            val pad = size.minDimension * 0.16f
            val scale = minOf((size.width - pad * 2) / w, (size.height - pad * 2) / h).toFloat()
            val offX = (size.width - (w * scale).toFloat()) / 2
            val offY = (size.height - (h * scale).toFloat()) / 2
            fun x(p: GeoPoint) = offX + ((p.lng - minLng) * lngScale * scale).toFloat()
            fun y(p: GeoPoint) = size.height - offY - ((p.lat - minLat) * scale).toFloat()
            val path = Path()
            segments.filter { it.size >= 2 }.forEach { seg ->
                seg.forEachIndexed { i, p -> if (i == 0) path.moveTo(x(p), y(p)) else path.lineTo(x(p), y(p)) }
            }
            val brush = Brush.linearGradient(listOf(PacelyColors.CtaStart, PacelyColors.CtaEnd))
            val sw = 3.dp.toPx()
            val first = Offset(x(all.first()), y(all.first()))
            val last = Offset(x(all.last()), y(all.last()))
            onDrawBehind {
                drawPath(path, halo, style = Stroke(sw + 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawPath(path, brush, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawCircle(start, 3.5.dp.toPx(), first)
                drawCircle(end, 3.5.dp.toPx(), last)
            }
        },
    )
}

@Composable
fun PageDots(count: Int, current: Int, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        repeat(count) { i ->
            val w by animateDpAsState(if (i == current) 22.dp else 8.dp, tween(Motion.STANDARD, easing = Motion.Standard), label = "dot")
            Box(
                Modifier.height(8.dp).width(w).clip(CircleShape)
                    .background(if (i == current) PacelyColors.Ember else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.18f)),
            )
        }
    }
}

/** Segmented progress bar for multi-step flows. */
@Composable
fun StepProgress(steps: Int, current: Int, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(steps) { i ->
            val fill by animateFloatAsState(if (i <= current) 1f else 0f, tween(Motion.EMPHASIZED, easing = Motion.Standard), label = "step")
            Box(Modifier.weight(1f).height(4.dp).clip(CircleShape).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f))) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(fill).background(PacelyColors.CtaGradient))
            }
        }
    }
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier, trailing: @Composable (RowScope.() -> Unit)? = null) {
    Row(
        modifier.fillMaxWidth().padding(start = 4.dp, top = 28.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text.uppercase(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        trailing?.invoke(this)
    }
}

/** Inset used by settings rows inside a card (and by the dividers between them). */
object SettingsInsets {
    val horizontal = 14.dp
    val tile = 34.dp
    val gap = 14.dp
    /** Start inset that lines dividers up with row titles. */
    val divider = horizontal + tile + gap
}

/**
 * Settings row: solid colour icon tile, title (+ optional subtitle), then a value, a custom
 * [trailing] control, or a chevron when the row opens something.
 */
@Composable
fun SettingsRow(
    icon: ImageVector,
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    value: String? = null,
    valueColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    tint: Color = PacelyColors.Tile.Orange,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier.fillMaxWidth().heightIn(min = 60.dp).clip(RoundedCornerShape(Radius.md))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = SettingsInsets.horizontal, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconTile(icon, tint, size = SettingsInsets.tile)
        Spacer(Modifier.width(SettingsInsets.gap))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (value != null) {
            Spacer(Modifier.width(10.dp))
            Text(value, style = MaterialTheme.typography.bodyMedium, color = valueColor, maxLines = 1)
        }
        if (trailing != null) {
            Spacer(Modifier.width(10.dp))
            trailing()
        }
        if (onClick != null && trailing == null) {
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = Pacely.colors.textTertiary, modifier = Modifier.padding(start = 2.dp))
        }
    }
}

/** Divider between [SettingsRow]s, starting under the row titles. */
@Composable
fun SettingsDivider() = androidx.compose.material3.HorizontalDivider(
    Modifier.padding(start = SettingsInsets.divider, end = SettingsInsets.horizontal),
    color = MaterialTheme.colorScheme.outlineVariant,
)

/** Brand switch colours (accent track, white thumb) for both themes. */
@Composable
fun pacelySwitchColors() = androidx.compose.material3.SwitchDefaults.colors(
    checkedTrackColor = MaterialTheme.colorScheme.primary,
    checkedThumbColor = Color.White,
    checkedBorderColor = Color.Transparent,
    uncheckedTrackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f),
    uncheckedBorderColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.22f),
    uncheckedThumbColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
)

/** Brand slider colours for both themes. */
@Composable
fun pacelySliderColors() = androidx.compose.material3.SliderDefaults.colors(
    thumbColor = MaterialTheme.colorScheme.primary,
    activeTrackColor = MaterialTheme.colorScheme.primary,
    inactiveTrackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f),
)

@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Column(modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(112.dp).glass(CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.size(72.dp).clip(CircleShape).background(PacelyColors.CtaGradient), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = Color.White, modifier = Modifier.size(36.dp))
            }
        }
        Spacer(Modifier.height(20.dp))
        Text(title, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(24.dp))
            PrimaryButton(actionLabel, onAction, Modifier.width(260.dp))
        }
    }
}

/**
 * Solid colour icon tile with a white glyph (settings rows, permission and prompt cards).
 * A slight top-to-bottom gradient and a light top edge give it depth in both themes.
 */
@Composable
fun IconTile(icon: ImageVector, tint: Color, size: Dp = 44.dp) {
    val shape = RoundedCornerShape(size * 0.3f)
    Box(
        Modifier.size(size).clip(shape)
            .background(Brush.verticalGradient(listOf(androidx.compose.ui.graphics.lerp(tint, Color.White, 0.16f), tint)))
            .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.30f), Color.Transparent)), shape),
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(LocalContentColor provides Color.White) { Icon(icon, null, modifier = Modifier.size(size * 0.56f)) }
    }
}
