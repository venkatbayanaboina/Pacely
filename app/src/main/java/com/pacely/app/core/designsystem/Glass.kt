package com.pacely.app.core.designsystem

import android.os.PowerManager
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.repeatOnLifecycle
import com.pacely.app.domain.model.GlassPrefs
import com.pacely.app.domain.model.GlassStyle
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import androidx.compose.runtime.CompositionLocalProvider
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.HazeColorEffect
import dev.chrisbanes.haze.blur.hazeBlur

/**
 * Glass strategy (docs/02-frontend-ui.md §1.6):
 *  - Real backdrop blur (Haze) only where content scrolls underneath: bottom nav, sheets, top bars.
 *  - Cards blur only the background layer ([LocalBackdropHaze]), never other content.
 *  - Look (fill, blur, highlights) follows Settings → Appearance via [LocalGlassPrefs].
 *  - Never over a MapView (GLSurfaceView can't be sampled) → tint-only there.
 *  - Live-run primary stats stay solid for sunlight readability.
 */
val LocalHazeState = compositionLocalOf<HazeState?> { null }

/** Haze source holding only the background (orbs) — cards blur this, never other content. */
val LocalBackdropHaze = compositionLocalOf<HazeState?> { null }

/** User's Settings → Appearance choices. Provided by [PacelyTheme]. */
val LocalGlassPrefs = staticCompositionLocalOf { GlassPrefs() }

/** Glass style after "Reduce transparency" is applied. */
val GlassPrefs.effectiveStyle: GlassStyle get() = if (reduceTransparency) GlassStyle.SOLID else style

/**
 * Gradient background with four soft colour orbs ("Colour glow" sets their strength).
 *
 * - Provides a background-only blur source ([LocalBackdropHaze]) to [content], so glass cards blur
 *   exactly the background they sit on — on every screen that draws its own background.
 * - [drift]: orbs wander on a 48 s loop (off with Reduce motion / battery saver / animations off).
 *   Ticked only 2×/s: the orbs are ~1000 px soft gradients, so a few px per step is invisible, and
 *   every tick re-renders the blurred cards. Turn off on screens left open for long (live workout).
 * - [scrollOffset]: content scroll in px (≤ 0); orbs move at ¼ speed for depth (off with Reduce motion).
 * Both are read in the draw phase only, so they never recompose.
 */
@Composable
fun GradientBackground(
    modifier: Modifier = Modifier,
    drift: Boolean = true,
    scrollOffset: () -> Float = { 0f },
    content: @Composable BoxScope.() -> Unit = {},
) {
    val c = Pacely.colors
    val prefs = LocalGlassPrefs.current
    val powerSave = isPowerSave()
    val moving = drift && !prefs.reduceMotion && !powerSave && prefs.glow > 0f && !systemAnimationsOff()
    val parallax = !prefs.reduceMotion
    val phase = remember { mutableFloatStateOf(driftPhase()) }
    if (moving) {
        val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
        LaunchedEffect(lifecycle) {
            lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.RESUMED) {
                while (true) { phase.floatValue = driftPhase(); delay(500) }
            }
        }
    }
    val glow = (prefs.glow * 1.4f).coerceIn(0f, 1.4f)
    val backdrop = rememberHazeState()
    Box(modifier) {
        Box(
            Modifier.matchParentSize().hazeSource(backdrop).drawWithCache {
                val base = Brush.verticalGradient(listOf(c.bgTop, c.bgBottom))
                val w = size.width
                val h = size.height
                val orbs = listOf(
                    Orb(c.orb1, 0.08f, 0.06f, 430.dp.toPx(), 0.10f, 0.05f, 0f),
                    Orb(c.orb2, 0.95f, 0.62f, 400.dp.toPx(), 0.08f, 0.07f, 0.33f),
                    Orb(c.orb3, 0.10f, 0.92f, 360.dp.toPx(), 0.09f, 0.04f, 0.61f),
                    Orb(c.orb4, 0.92f, 0.18f, 260.dp.toPx(), 0.06f, 0.06f, 0.82f),
                )
                onDrawBehind {
                    drawRect(base)
                    if (glow <= 0f) return@onDrawBehind
                    val t = phase.floatValue * 2 * PI.toFloat()
                    val shift = if (parallax) (scrollOffset() * 0.25f).coerceIn(-h * 0.2f, 0f) else 0f
                    orbs.forEach { o ->
                        val cx = w * (o.x + o.dx * sin(t + o.offset * 6.28f))
                        val cy = h * (o.y + o.dy * cos(t * 0.8f + o.offset * 6.28f)) + shift
                        val col = o.color.copy(alpha = (o.color.alpha * glow).coerceAtMost(1f))
                        drawCircle(Brush.radialGradient(listOf(col, col.copy(alpha = 0f)), Offset(cx, cy), o.r), o.r, Offset(cx, cy))
                    }
                }
            },
        )
        CompositionLocalProvider(LocalBackdropHaze provides backdrop) { content() }
    }
}

private class Orb(val color: Color, val x: Float, val y: Float, val r: Float, val dx: Float, val dy: Float, val offset: Float)

/** 0..1 over a 48 s loop, shared by every background so screens line up during transitions. */
private fun driftPhase(): Float = (System.currentTimeMillis() % 48_000L) / 48_000f

@Composable
private fun isPowerSave(): Boolean {
    val ctx = LocalContext.current
    return remember { ctx.getSystemService(PowerManager::class.java)?.isPowerSaveMode == true }
}

@Composable
private fun systemAnimationsOff(): Boolean {
    val ctx = LocalContext.current
    return remember {
        android.provider.Settings.Global.getFloat(ctx.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
}

/** Resolved look of a glass surface for the current theme + Appearance settings. */
@Immutable
data class GlassLook(
    val fill: Color,
    /** Fill used when no real blur is available (a little more opaque so text stays legible). */
    val fallbackFill: Color,
    val blurRadius: Dp,
    val solid: Boolean,
    /** Edge light, drawn as a diagonal gradient: bright top-left → faint middle → soft bottom-right. */
    val rimStart: Color,
    val rimMid: Color,
    val rimEnd: Color,
    val innerGlow: Color,
    /** Reflection across the top-left of the surface (transparent = none). */
    val sheen: Color,
    /** Saturation applied to what's behind the glass before tinting (1 = unchanged). */
    val saturation: Float,
)

@Composable
@ReadOnlyComposable
fun glassLook(strong: Boolean = false): GlassLook {
    val c = Pacely.colors
    val prefs = LocalGlassPrefs.current
    val t = prefs.transparency.coerceIn(0f, 1f)
    val dark = c.dark
    val style = prefs.effectiveStyle
    val white = Color.White
    val navy = Color(0xFF0F172A)
    // Dark glass uses a cool white film, kept thin: a thick white film over a dark backdrop
    // is what makes dark "glass" look like flat grey plastic.
    val coolWhite = Color(0xFFE2E8FF)
    val tint = if (dark) lerp(coolWhite, PacelyColors.Ember, 0.45f) else lerp(white, PacelyColors.Ember, 0.10f)
    val (fill, blur) = when (style) {
        GlassStyle.CLEAR -> (if (dark) coolWhite.copy(alpha = 0.08f - 0.05f * t) else white.copy(alpha = 0.42f - 0.26f * t)) to 18.dp
        GlassStyle.FROSTED -> (if (dark) coolWhite.copy(alpha = 0.14f - 0.07f * t) else white.copy(alpha = 0.72f - 0.34f * t)) to 30.dp
        GlassStyle.TINTED -> (if (dark) tint.copy(alpha = 0.18f - 0.08f * t) else tint.copy(alpha = 0.70f - 0.32f * t)) to 30.dp
        GlassStyle.SOLID -> c.solidSurface to 0.dp
    }
    val solid = style == GlassStyle.SOLID
    val fallback = when {
        solid -> fill
        dark -> fill.copy(alpha = (fill.alpha + 0.07f).coerceAtMost(1f))
        else -> fill.copy(alpha = (fill.alpha + 0.12f).coerceAtMost(1f))
    }
    // Over a map (strong) we can't blur, so stay near-opaque whatever the slider says.
    val strongFill = if (solid) fill else c.glassFallback
    val reduce = prefs.reduceTransparency
    val flatRim = if (dark) white.copy(alpha = 0.22f) else navy.copy(alpha = 0.14f)
    return GlassLook(
        fill = if (strong) strongFill else fill,
        fallbackFill = if (strong) strongFill else fallback,
        blurRadius = blur,
        solid = solid || strong,
        rimStart = when {
            reduce -> flatRim
            solid -> if (dark) white.copy(alpha = 0.12f) else white
            dark -> white.copy(alpha = if (style == GlassStyle.CLEAR) 0.50f else 0.42f)
            else -> white
        },
        rimMid = when {
            reduce -> flatRim
            solid -> if (dark) white.copy(alpha = 0.05f) else navy.copy(alpha = 0.04f)
            dark -> white.copy(alpha = 0.07f)
            else -> white.copy(alpha = 0.45f)
        },
        rimEnd = when {
            reduce -> flatRim
            solid -> if (dark) white.copy(alpha = 0.07f) else navy.copy(alpha = 0.08f)
            dark -> white.copy(alpha = 0.16f)
            else -> navy.copy(alpha = 0.08f)
        },
        innerGlow = if (solid) Color.Transparent else if (dark) white.copy(alpha = 0.14f) else white.copy(alpha = 0.70f),
        sheen = when {
            solid && !strong -> Color.Transparent
            dark -> white.copy(alpha = if (strong) 0.05f else 0.10f)
            else -> white.copy(alpha = if (strong) 0.20f else 0.40f)
        },
        saturation = when {
            solid -> 1f
            dark -> if (style == GlassStyle.CLEAR) 1.45f else 1.6f
            else -> if (style == GlassStyle.CLEAR) 1.35f else 1.5f
        },
    )
}

private fun saturate(amount: Float) = androidx.compose.ui.graphics.ColorFilter.colorMatrix(
    androidx.compose.ui.graphics.ColorMatrix().apply { setToSaturation(amount) },
)

/**
 * Glass surface modifier. Look comes from [glassLook] (theme + Settings → Appearance).
 * @param blur blur whatever scrolls underneath (bottom bar, top bars) — needs [LocalHazeState].
 * @param backdrop blur only the background orbs (cards) — needs [LocalBackdropHaze]. Cheap enough
 *   for cards because the background is one layer that changes ~10×/s at most.
 * Both fall back to a tint on Android < 12, in battery saver, or when Background blur is off.
 */
fun Modifier.glass(
    shape: Shape = RoundedCornerShape(Radius.lg),
    blur: Boolean = false,
    elevation: Dp = 12.dp,
    strong: Boolean = false,
    backdrop: Boolean = false,
): Modifier = composed {
    val c = Pacely.colors
    val prefs = LocalGlassPrefs.current
    val look = glassLook(strong)
    val source = when {
        blur -> LocalHazeState.current
        backdrop -> LocalBackdropHaze.current
        else -> null
    }
    val powerSave = isPowerSave()
    val realBlur = source != null && !look.solid && prefs.blur && !powerSave &&
        android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S
    val style = remember(look, c.dark) {
        HazeBlurStyle {
            blurRadius(look.blurRadius)
            noiseFactor(if (c.dark) 0.04f else 0.03f)
            // Saturate first, then tint: colour behind the glass glows through instead of greying out.
            colorEffects(
                listOf(
                    HazeColorEffect.colorFilter(saturate(look.saturation)),
                    HazeColorEffect.tint(look.fill),
                ),
            )
            fallbackColorEffect(HazeColorEffect.tint(look.fallbackFill))
        }
    }
    // Diagonal gradients resolve to the surface size (end = Offset.Infinite).
    val stroke = remember(look) { Brush.linearGradient(0f to look.rimStart, 0.5f to look.rimMid, 1f to look.rimEnd) }
    val sheen = remember(look) {
        if (look.sheen.alpha > 0f) Brush.linearGradient(0f to look.sheen, 0.55f to Color.Transparent) else null
    }
    val shadowColor = c.shadow
    val base = this
        .then(
            when {
                elevation <= 0.dp -> Modifier
                // Opaque: a normal platform shadow.
                look.solid -> Modifier.shadow(elevation, shape, clip = false, ambientColor = shadowColor, spotColor = shadowColor)
                // See-through: platform shadows would show through as a grey box, so draw a soft
                // shadow *outside* the shape only.
                // (BlurMaskFilter needs the Skia pipeline, API 28+; skip the shadow on Android 8.)
                android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P ->
                    Modifier.outsideShadow(shape, shadowColor.copy(alpha = shadowColor.alpha * 0.8f), elevation)
                else -> Modifier
            },
        )
        .clip(shape)
    val surface = if (realBlur) base.hazeBlur(HazeInput.Sources(source!!), style = style)
    else base.background(if (source != null || blur) look.fallbackFill else look.fill)
    surface
        .then(if (sheen != null) Modifier.background(sheen) else Modifier)
        .innerGlow(shape, look.innerGlow)
        .border(1.dp, stroke, shape)
}

/** Soft blurred shadow drawn only outside [shape], so translucent surfaces don't show it through. */
private fun Modifier.outsideShadow(shape: Shape, color: Color, elevation: Dp): Modifier = drawWithCache {
    val outline = shape.createOutline(size, layoutDirection, this)
    val path = Path().apply { addOutline(outline) }
    val radius = elevation.toPx()
    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color.toArgb()
        maskFilter = android.graphics.BlurMaskFilter(radius, android.graphics.BlurMaskFilter.Blur.NORMAL)
    }
    val shifted = Path().apply { addPath(path, Offset(0f, radius / 3f)) }
    onDrawBehind {
        clipPath(path, ClipOp.Difference) {
            drawIntoCanvas { it.nativeCanvas.drawPath(shifted.asAndroidPath(), paint) }
        }
    }
}

/** Thin bright line inside the top edge — what makes glass look thick. */
private fun Modifier.innerGlow(shape: Shape, color: Color): Modifier =
    if (color.alpha == 0f) this else drawWithCache {
        val inset = 1.dp.toPx()
        val outline = shape.createOutline(Size(size.width - inset * 2, size.height - inset * 2), layoutDirection, this)
        val brush = Brush.verticalGradient(0f to color, 0.35f to color.copy(alpha = 0f), endY = size.height)
        onDrawWithContent {
            drawContent()
            translate(inset, inset) { drawOutline(outline, brush, style = Stroke(inset)) }
        }
    }

/** Standard glass card. */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    shape: Shape = RoundedCornerShape(Radius.lg),
    padding: Dp = Spacing.cardPadding,
    content: @Composable ColumnScope.() -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    Column(
        modifier
            .fillMaxWidth()
            .pressScale(interaction, enabled = onClick != null)
            .glass(shape, backdrop = true)
            .then(if (onClick != null) Modifier.clickable(interaction, indication = androidx.compose.material3.ripple(), onClick = onClick) else Modifier)
            .padding(padding),
        content = content,
    )
}

/** Bottom space that clears the floating nav bar + the system navigation bar. */
@Composable
fun bottomNavClearance(): Dp =
    androidx.compose.foundation.layout.WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + Spacing.bottomNavClearance

/** Spring press feedback; read inside graphicsLayer so presses never trigger recomposition. */
fun Modifier.pressScale(interaction: InteractionSource, enabled: Boolean = true, pressed: Float = 0.96f): Modifier = composed {
    if (!enabled) return@composed this
    val isPressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (isPressed) pressed else 1f, spring(dampingRatio = 0.6f, stiffness = 1500f), label = "press")
    graphicsLayer { scaleX = scale; scaleY = scale }
}
