package com.pacely.app.feature.profile

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.MotionPhotosOff
import androidx.compose.material.icons.rounded.Opacity
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.pacely.app.core.designsystem.IconTile
import com.pacely.app.core.designsystem.LocalBackdropHaze
import com.pacely.app.core.designsystem.LocalGlassPrefs
import com.pacely.app.core.designsystem.Pacely
import com.pacely.app.core.designsystem.PacelyColors
import com.pacely.app.core.designsystem.SegmentedToggle
import com.pacely.app.core.designsystem.SettingsDivider
import com.pacely.app.core.designsystem.SettingsInsets
import com.pacely.app.core.designsystem.SettingsRow
import com.pacely.app.core.designsystem.effectiveStyle
import com.pacely.app.core.designsystem.glass
import com.pacely.app.core.designsystem.pacelySliderColors
import com.pacely.app.core.designsystem.pacelySwitchColors
import com.pacely.app.domain.model.GlassPrefs
import com.pacely.app.domain.model.GlassStyle
import com.pacely.app.domain.model.ThemeMode
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlin.math.roundToInt

fun glassStyleLabel(s: GlassStyle) = when (s) {
    GlassStyle.CLEAR -> "Clear"
    GlassStyle.FROSTED -> "Frosted"
    GlassStyle.TINTED -> "Tinted"
    GlassStyle.SOLID -> "Solid"
}

fun themeLabel(m: ThemeMode) = when (m) {
    ThemeMode.SYSTEM -> "Auto"
    ThemeMode.LIGHT -> "Light"
    ThemeMode.DARK -> "Dark"
}

private val Inset = SettingsInsets.horizontal

/**
 * Settings → Appearance: live preview, theme, glass style, transparency, colour glow and
 * background blur. Sliders preview live in the sample card and are saved on release.
 */
@Composable
fun AppearanceSection(
    themeMode: ThemeMode,
    prefs: GlassPrefs,
    onTheme: (ThemeMode) -> Unit,
    onGlass: (GlassPrefs) -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    var transparency by remember(prefs.transparency) { mutableFloatStateOf(prefs.transparency) }
    var glow by remember(prefs.glow) { mutableFloatStateOf(prefs.glow) }
    val draft = prefs.copy(transparency = transparency, glow = glow)
    val solid = draft.effectiveStyle == GlassStyle.SOLID
    val sliderColors = pacelySliderColors()
    val blurSupported = android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S

    Column(Modifier.padding(top = Inset, bottom = 4.dp)) {
        GlassPreview(draft, Modifier.padding(horizontal = Inset))

        ControlHeader(Icons.Rounded.Brightness6, "Theme", PacelyColors.Tile.Indigo)
        SegmentedToggle(
            listOf(ThemeMode.SYSTEM, ThemeMode.LIGHT, ThemeMode.DARK), themeMode, onTheme, label = ::themeLabel,
            modifier = Modifier.padding(horizontal = Inset), height = 44.dp,
        )

        ControlHeader(Icons.Rounded.Layers, "Glass style", PacelyColors.Tile.Cyan)
        SegmentedToggle(
            GlassStyle.entries, prefs.style, { onGlass(prefs.copy(style = it)) }, label = ::glassStyleLabel,
            modifier = Modifier.padding(horizontal = Inset), height = 44.dp,
        )

        AnimatedVisibility(!solid) {
            Column {
                ControlHeader(Icons.Rounded.Opacity, "Transparency", PacelyColors.Tile.Blue, value = "${(transparency * 100).roundToInt()}%")
                Slider(
                    transparency,
                    onValueChange = {
                        if ((it * 4).roundToInt() != (transparency * 4).roundToInt()) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        transparency = it
                    },
                    onValueChangeFinished = { onGlass(draft) },
                    colors = sliderColors,
                    modifier = Modifier.padding(horizontal = Inset),
                )
            }
        }

        ControlHeader(
            Icons.Rounded.Palette, "Colour glow", PacelyColors.Tile.Pink,
            value = when {
                glow < 0.05f -> "Off"
                glow < 0.4f -> "Subtle"
                glow < 0.75f -> "Medium"
                else -> "Vivid"
            },
        )
        Slider(
            glow, onValueChange = { glow = it }, onValueChangeFinished = { onGlass(draft) },
            colors = sliderColors, modifier = Modifier.padding(horizontal = Inset),
        )

        Spacer(Modifier.height(6.dp))
        SettingsDivider()
        SettingsRow(
            Icons.Rounded.BlurOn, "Background blur",
            subtitle = if (blurSupported) "Blur what's behind cards and bars" else "Needs Android 12 or newer",
            tint = PacelyColors.Tile.Teal,
            trailing = {
                Switch(
                    prefs.blur && blurSupported, { onGlass(prefs.copy(blur = it)) },
                    enabled = !solid && blurSupported, colors = pacelySwitchColors(),
                )
            },
        )
    }
}

/** Settings → Accessibility: the two switches that override the glass look. */
@Composable
fun AccessibilitySection(prefs: GlassPrefs, onGlass: (GlassPrefs) -> Unit) {
    SettingsRow(
        Icons.Rounded.Contrast, "Reduce transparency", subtitle = "Solid surfaces and stronger contrast",
        tint = PacelyColors.Tile.Slate,
        trailing = { Switch(prefs.reduceTransparency, { onGlass(prefs.copy(reduceTransparency = it)) }, colors = pacelySwitchColors()) },
    )
    SettingsDivider()
    SettingsRow(
        Icons.Rounded.MotionPhotosOff, "Reduce motion", subtitle = "Keep the background still",
        tint = PacelyColors.Tile.Slate,
        trailing = { Switch(prefs.reduceMotion, { onGlass(prefs.copy(reduceMotion = it)) }, colors = pacelySwitchColors()) },
    )
}

/** Icon tile + title (+ value) above a full-width control. */
@Composable
private fun ControlHeader(icon: ImageVector, title: String, tint: Color, value: String? = null) {
    Row(
        Modifier.fillMaxWidth().padding(start = Inset, end = Inset, top = 20.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconTile(icon, tint, size = SettingsInsets.tile)
        Spacer(Modifier.width(SettingsInsets.gap))
        Text(title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        if (value != null) Text(value, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** A sample glass card over a colourful strip, using the draft (unsaved) settings. */
@Composable
private fun GlassPreview(draft: GlassPrefs, modifier: Modifier = Modifier) {
    val local = rememberHazeState()
    val c = Pacely.colors
    val glow = (draft.glow * 1.4f).coerceIn(0.25f, 1.4f)
    Box(modifier.fillMaxWidth().height(132.dp).clip(RoundedCornerShape(18.dp))) {
        Box(
            Modifier.fillMaxSize().hazeSource(local).drawBehind {
                drawRect(Brush.verticalGradient(listOf(c.bgTop, c.bgBottom)))
                fun blob(col: Color, x: Float, y: Float, r: Float) {
                    val cc = col.copy(alpha = (col.alpha * glow * 1.6f).coerceAtMost(1f))
                    drawCircle(cc, r.dp.toPx(), Offset(size.width * x, size.height * y))
                }
                blob(c.orb1, 0.18f, 0.35f, 46f)
                blob(c.orb2, 0.55f, 0.75f, 40f)
                blob(c.orb3, 0.86f, 0.30f, 38f)
                blob(c.orb4, 0.40f, 0.05f, 22f)
            },
        )
        CompositionLocalProvider(LocalGlassPrefs provides draft, LocalBackdropHaze provides local) {
            Column(
                Modifier.align(Alignment.Center).fillMaxWidth(0.78f)
                    .glass(RoundedCornerShape(18.dp), backdrop = true, elevation = 8.dp)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                Text("PREVIEW", style = MaterialTheme.typography.labelSmall, color = Pacely.colors.textTertiary)
                Row(verticalAlignment = Alignment.Bottom) {
                    Text("5.24", style = MaterialTheme.typography.headlineMedium)
                    Text(" km", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 4.dp))
                    Spacer(Modifier.weight(1f))
                    Box(Modifier.size(10.dp).clip(CircleShape).background(c.data.time))
                    Spacer(Modifier.width(6.dp))
                    Text(glassStyleLabel(draft.effectiveStyle), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(bottom = 4.dp))
                }
            }
        }
    }
}
