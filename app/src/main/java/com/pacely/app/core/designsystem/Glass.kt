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
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.HazeColorEffect
import dev.chrisbanes.haze.blur.hazeBlur

/**
 * Glass strategy (docs/02-frontend-ui.md §1.6):
 *  - Real backdrop blur (Haze) only where content scrolls underneath: bottom nav, sheets, top bars.
 *  - Cards over the static gradient background use "frosted" tint + gradient stroke + soft shadow —
 *    visually identical there, and far cheaper.
 *  - Never over a MapView (GLSurfaceView can't be sampled) → tint-only there.
 *  - Live-run primary stats stay solid for sunlight readability.
 */
val LocalHazeState = compositionLocalOf<HazeState?> { null }

/** Gradient background with two soft colour orbs. Drawn once and cached. */
@Composable
fun GradientBackground(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val c = Pacely.colors
    Box(
        modifier.drawWithCache {
            val base = Brush.verticalGradient(listOf(c.bgTop, c.bgBottom))
            val r1 = 420.dp.toPx()
            val r2 = 380.dp.toPx()
            val orb1 = Brush.radialGradient(listOf(c.orb1, c.orb1.copy(alpha = 0f)), center = Offset(size.width * 0.05f, size.height * 0.08f), radius = r1)
            val orb2 = Brush.radialGradient(listOf(c.orb2, c.orb2.copy(alpha = 0f)), center = Offset(size.width * 0.95f, size.height * 0.78f), radius = r2)
            onDrawBehind {
                drawRect(base)
                drawRect(orb1)
                drawRect(orb2)
            }
        },
        content = content,
    )
}

@Composable
private fun isPowerSave(): Boolean {
    val ctx = LocalContext.current
    return remember { ctx.getSystemService(PowerManager::class.java)?.isPowerSaveMode == true }
}

/**
 * Glass surface modifier.
 * @param blur request a real backdrop blur (needs a [LocalHazeState] source behind it). Falls back to
 *   a high-alpha tint on Android < 12 and in battery-saver mode.
 */
fun Modifier.glass(
    shape: Shape = RoundedCornerShape(Radius.lg),
    blur: Boolean = false,
    elevation: Dp = 12.dp,
    strong: Boolean = false,
): Modifier = composed {
    val c = Pacely.colors
    val haze = LocalHazeState.current
    val powerSave = isPowerSave()
    val fill = if (strong) c.glassFallback else c.glassFill
    val style = remember(c, strong) {
        HazeBlurStyle {
            blurRadius(24.dp)
            noiseFactor(0.04f)
            colorEffects(listOf(HazeColorEffect.tint(fill)))
            fallbackColorEffect(HazeColorEffect.tint(c.glassFallback))
        }
    }
    val realBlur = blur && haze != null && !powerSave
    // Platform shadows render *under* the surface, so a see-through fill shows them as a grey
    // inner rectangle. Only cast a shadow when the surface is (near-)opaque.
    val opaque = strong || (blur && !realBlur)
    val base = this
        .then(if (elevation > 0.dp && opaque) Modifier.shadow(elevation, shape, clip = false, ambientColor = c.shadow, spotColor = c.shadow) else Modifier)
        .clip(shape)
    val surface = if (realBlur) {
        base.hazeBlur(HazeInput.Sources(haze), style = style)
    } else {
        // Frosted tint: a touch more opaque than the blurred fill so text stays legible.
        base.background(if (blur) c.glassFallback else fill)
    }
    surface.border(1.dp, c.glassStroke, shape)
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
            .glass(shape)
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
