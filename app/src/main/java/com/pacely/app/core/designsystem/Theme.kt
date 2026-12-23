package com.pacely.app.core.designsystem

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pacely.app.R

// ───────────────────────────── Brand palette (docs/02-frontend-ui.md §1) ─────────────────────────────

object PacelyColors {
    val Ember = Color(0xFFFF5B2E)
    val EmberDark = Color(0xFFFF7A4D)
    val CtaStart = Color(0xFFFF7A3D)
    val CtaEnd = Color(0xFFFF3D5E)
    val Green = Color(0xFF12B76A)
    val GreenDark = Color(0xFF32D583)
    val Amber = Color(0xFFF59E0B)
    val AmberDark = Color(0xFFFBBF24)
    val Red = Color(0xFFE5484D)
    val RedDark = Color(0xFFFF6B6B)
    val Blue = Color(0xFF2E7BFF)
    val BlueDark = Color(0xFF5B9BFF)
    val Indigo = Color(0xFF6C7BFF)

    val CtaGradient = Brush.linearGradient(listOf(CtaStart, CtaEnd))

    /** Secondary gradient — speed & pace visuals, so speed reads apart from energy/effort. */
    val SpeedStart = Color(0xFF6C7BFF)
    val SpeedEnd = Color(0xFF22D3EE)
    val SpeedGradient = Brush.linearGradient(listOf(SpeedStart, SpeedEnd))

    /**
     * Settings icon tiles (solid colour, white glyph — readable in both themes).
     * One colour per kind of setting; status rows switch to Green / Amber / Red.
     */
    object Tile {
        val Blue = Color(0xFF3B82F6)
        val Indigo = Color(0xFF6366F1)
        val Purple = Color(0xFF8B5CF6)
        val Pink = Color(0xFFEC4899)
        val Red = Color(0xFFEF4444)
        val Orange = Color(0xFFFF6A3D)
        val Amber = Color(0xFFF59E0B)
        val Green = Color(0xFF22C55E)
        val Teal = Color(0xFF14B8A6)
        val Cyan = Color(0xFF06B6D4)
        val Slate = Color(0xFF64748B)
    }
}

/**
 * Data palette: one meaning per colour, everywhere. Separate light/dark values:
 * deeper shades stay legible on white glass, lighter ones glow on dark glass.
 */
@Immutable
data class DataColors(
    val distance: Color,
    val energy: Color,
    val time: Color,
    val steps: Color,
    val speed: Color,
)

/** Tokens Material's ColorScheme has no slot for: glass, gradients, semantic status colours. */
@Immutable
data class PacelyExtendedColors(
    val dark: Boolean,
    /** Brand orange for text, icons and selected states (fills use [PacelyColors.Ember]). */
    val accent: Color,
    /** Soft background behind accent text/icons (selected chips, tabs, days). */
    val accentSoft: Color,
    val data: DataColors,
    /** Outline drawn under route lines so they stand off the tile. */
    val routeHalo: Color,
    val bgTop: Color,
    val bgBottom: Color,
    val orb1: Color,
    val orb2: Color,
    val orb3: Color,
    val orb4: Color,
    /** Opaque card colour for the Solid glass style / Reduce transparency. */
    val solidSurface: Color,
    val glassFill: Color,
    val glassFallback: Color,
    val glassStrokeTop: Color,
    val glassStrokeBottom: Color,
    val shadow: Color,
    val success: Color,
    val warning: Color,
    val info: Color,
    val textTertiary: Color,
    val solidControl: Color,
) {
    val glassStroke: Brush get() = Brush.verticalGradient(listOf(glassStrokeTop, glassStrokeBottom))
}

private val LightExtended = PacelyExtendedColors(
    dark = false,
    accent = Color(0xFFE8481C), accentSoft = Color(0xFFFF5B2E).copy(alpha = 0.12f),
    data = DataColors(
        distance = Color(0xFF2F74F0), energy = Color(0xFFE8481C), time = Color(0xFF059669),
        steps = Color(0xFF7C4DFF), speed = Color(0xFF0891B2),
    ),
    routeHalo = Color.White.copy(alpha = 0.75f),
    bgTop = Color(0xFFF5F6FA), bgBottom = Color(0xFFECEFF7),
    orb1 = Color(0xFFFF7A45).copy(alpha = 0.42f), orb2 = PacelyColors.Indigo.copy(alpha = 0.36f),
    orb3 = Color(0xFF14B8A6).copy(alpha = 0.28f), orb4 = Color(0xFFFF4D8D).copy(alpha = 0.26f),
    solidSurface = Color.White,
    glassFill = Color.White.copy(alpha = 0.58f), glassFallback = Color.White.copy(alpha = 0.90f),
    glassStrokeTop = Color.White.copy(alpha = 0.80f), glassStrokeBottom = Color(0xFF0F172A).copy(alpha = 0.06f),
    shadow = Color(0xFF0F172A).copy(alpha = 0.10f),
    success = PacelyColors.Green, warning = PacelyColors.Amber, info = PacelyColors.Blue,
    textTertiary = Color(0xFF6B7280),
    solidControl = Color(0xFF151823),
)

private val DarkExtended = PacelyExtendedColors(
    dark = true,
    accent = Color(0xFFFF8A5C), accentSoft = Color(0xFFFF8A5C).copy(alpha = 0.18f),
    data = DataColors(
        distance = Color(0xFF60A5FA), energy = Color(0xFFFF8A5C), time = Color(0xFF34D399),
        steps = Color(0xFFA78BFA), speed = Color(0xFF22D3EE),
    ),
    routeHalo = Color(0xFF0B0E18).copy(alpha = 0.70f),
    // Deep navy-black with strong, saturated glows: dark glass needs colour behind it to look
    // like glass at all (on a flat near-black backdrop, frosted cards just read as grey).
    bgTop = Color(0xFF07090F), bgBottom = Color(0xFF0C1020),
    orb1 = Color(0xFFFF5B2E).copy(alpha = 0.50f), orb2 = Color(0xFF5B6CFF).copy(alpha = 0.50f),
    orb3 = Color(0xFF14B8A6).copy(alpha = 0.40f), orb4 = Color(0xFFE5468F).copy(alpha = 0.38f),
    solidSurface = Color(0xFF161A26),
    glassFill = Color.White.copy(alpha = 0.07f), glassFallback = Color(0xFF181C28).copy(alpha = 0.92f),
    glassStrokeTop = Color.White.copy(alpha = 0.18f), glassStrokeBottom = Color.White.copy(alpha = 0.04f),
    shadow = Color.Black.copy(alpha = 0.45f),
    success = PacelyColors.GreenDark, warning = PacelyColors.AmberDark, info = PacelyColors.BlueDark,
    textTertiary = Color(0xFF8790A3),
    solidControl = Color(0xFF262B38),
)

/** Every role is set — no Material baseline purple can leak through. */
private val LightColors: ColorScheme = lightColorScheme(
    primary = PacelyColors.Ember, onPrimary = Color.White,
    primaryContainer = Color(0xFFFFE4DA), onPrimaryContainer = Color(0xFF4A1400),
    inversePrimary = PacelyColors.EmberDark,
    secondary = PacelyColors.Blue, onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFE4DA), onSecondaryContainer = Color(0xFF4A1400),
    tertiary = PacelyColors.Green, onTertiary = Color.White,
    tertiaryContainer = Color(0xFFD7F7E7), onTertiaryContainer = Color(0xFF053321),
    background = Color(0xFFF3F4F8), onBackground = Color(0xFF0F1220),
    surface = Color(0xFFFFFFFF), onSurface = Color(0xFF0F1220),
    surfaceVariant = Color(0xFFEDEFF4), onSurfaceVariant = Color(0xFF565D6D),
    surfaceTint = Color.Transparent,
    inverseSurface = Color(0xFF151823), inverseOnSurface = Color(0xFFF5F7FB),
    error = PacelyColors.Red, onError = Color.White,
    errorContainer = Color(0xFFFFE4E4), onErrorContainer = Color(0xFF5C0A0D),
    outline = Color(0xFF0F172A).copy(alpha = 0.16f), outlineVariant = Color(0xFF0F172A).copy(alpha = 0.08f),
    scrim = Color.Black.copy(alpha = 0.45f),
    surfaceBright = Color.White, surfaceDim = Color(0xFFE6E8EE),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFF8F9FB),
    surfaceContainer = Color(0xFFF3F4F8), surfaceContainerHigh = Color(0xFFEDEFF4),
    surfaceContainerHighest = Color(0xFFE6E8EE),
)

private val DarkColors: ColorScheme = darkColorScheme(
    primary = Color(0xFFFF8A5C), onPrimary = Color(0xFF1A0800),
    primaryContainer = Color(0xFF4A1E10), onPrimaryContainer = Color(0xFFFFDBCC),
    inversePrimary = PacelyColors.Ember,
    secondary = PacelyColors.BlueDark, onSecondary = Color(0xFF001A40),
    secondaryContainer = Color(0xFF4A1E10), onSecondaryContainer = Color(0xFFFFDBCC),
    tertiary = PacelyColors.GreenDark, onTertiary = Color(0xFF00210F),
    tertiaryContainer = Color(0xFF0B3B26), onTertiaryContainer = Color(0xFFBFF5D8),
    background = Color(0xFF07090F), onBackground = Color(0xFFF5F7FB),
    surface = Color(0xFF151923), onSurface = Color(0xFFF5F7FB),
    surfaceVariant = Color(0xFF1E2330), onSurfaceVariant = Color(0xFFADB4C4),
    surfaceTint = Color.Transparent,
    inverseSurface = Color(0xFFF5F7FB), inverseOnSurface = Color(0xFF151823),
    error = PacelyColors.RedDark, onError = Color(0xFF3B0003),
    errorContainer = Color(0xFF5C1518), onErrorContainer = Color(0xFFFFDADA),
    outline = Color.White.copy(alpha = 0.18f), outlineVariant = Color.White.copy(alpha = 0.10f),
    scrim = Color.Black.copy(alpha = 0.6f),
    surfaceBright = Color(0xFF262B38), surfaceDim = Color(0xFF0A0C11),
    surfaceContainerLowest = Color(0xFF07080C), surfaceContainerLow = Color(0xFF11141C),
    surfaceContainer = Color(0xFF151923), surfaceContainerHigh = Color(0xFF1C2130),
    surfaceContainerHighest = Color(0xFF242A3A),
)

// ──────────────────────────────────────────── Typography ────────────────────────────────────────────

@OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
private fun variableFamily(res: Int) = FontFamily(
    listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold).map { w ->
        Font(res, weight = w, variationSettings = FontVariation.Settings(FontVariation.weight(w.weight)))
    },
)

val SpaceGrotesk = variableFamily(R.font.space_grotesk)
val Inter = variableFamily(R.font.inter)

private const val NUM = "tnum, lnum"

private fun display(size: Int, line: Int, track: Float, w: FontWeight = FontWeight.SemiBold) =
    TextStyle(fontFamily = SpaceGrotesk, fontWeight = w, fontSize = size.sp, lineHeight = line.sp, letterSpacing = track.sp, fontFeatureSettings = NUM)

private fun text(size: Int, line: Int, track: Float, w: FontWeight) =
    TextStyle(fontFamily = Inter, fontWeight = w, fontSize = size.sp, lineHeight = line.sp, letterSpacing = track.sp)

val PacelyTypography = Typography(
    displayLarge = display(57, 60, -1.5f),
    displayMedium = display(44, 48, -1f),
    displaySmall = display(34, 40, -0.5f, FontWeight.Medium),
    headlineLarge = display(30, 36, -0.5f),
    headlineMedium = display(24, 30, -0.25f),
    headlineSmall = display(20, 26, -0.2f),
    titleLarge = text(20, 26, -0.1f, FontWeight.SemiBold),
    titleMedium = text(16, 22, 0f, FontWeight.SemiBold),
    titleSmall = text(14, 20, 0.1f, FontWeight.Medium),
    bodyLarge = text(16, 24, 0f, FontWeight.Normal),
    bodyMedium = text(14, 20, 0.1f, FontWeight.Normal),
    bodySmall = text(12, 16, 0.2f, FontWeight.Normal),
    labelLarge = text(15, 20, 0.1f, FontWeight.SemiBold),
    labelMedium = text(12, 16, 0.3f, FontWeight.Medium),
    labelSmall = text(11, 14, 1.0f, FontWeight.SemiBold),
)

/** Extra styles outside the M3 scale. */
object PacelyType {
    val metricHero = display(104, 104, -4f)
    val countdown = display(200, 200, -6f)
    /** Numeric body text (tabular figures) for stat lines. */
    val numericBody = text(14, 20, 0.1f, FontWeight.Medium).copy(fontFeatureSettings = NUM)
}

// ───────────────────────────────────────── Shape / spacing / motion ─────────────────────────────────

object Radius {
    val xs = 8.dp; val sm = 12.dp; val md = 16.dp; val lg = 24.dp; val xl = 32.dp
}

object Spacing {
    val gutter = 20.dp; val cardGap = 12.dp; val cardPadding = 20.dp
    /** Space to leave under scroll content so it clears the floating nav bar. */
    val bottomNavClearance = 96.dp
}

object Motion {
    const val FAST = 120
    const val STANDARD = 240
    const val EMPHASIZED = 400
    val Standard = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    val EmphasizedDecelerate = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
    val Accelerate = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)
}

val PacelyShapes = Shapes(
    extraSmall = RoundedCornerShape(Radius.xs),
    small = RoundedCornerShape(Radius.sm),
    medium = RoundedCornerShape(Radius.md),
    large = RoundedCornerShape(Radius.lg),
    extraLarge = RoundedCornerShape(Radius.xl),
)

private val LocalExtended = staticCompositionLocalOf { LightExtended }
private val LocalIsDark = staticCompositionLocalOf { false }

/** Access with `Pacely.colors`. */
object Pacely {
    val colors: PacelyExtendedColors
        @Composable @ReadOnlyComposable get() = LocalExtended.current

    /** Whether the app is drawing its dark theme (user choice or system). Use instead of isSystemInDarkTheme(). */
    val isDark: Boolean
        @Composable @ReadOnlyComposable get() = LocalIsDark.current
}

@Composable
fun PacelyTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    glass: com.pacely.app.domain.model.GlassPrefs = com.pacely.app.domain.model.GlassPrefs(),
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(
        LocalGlassPrefs provides glass,
        LocalExtended provides if (darkTheme) DarkExtended else LightExtended,
        LocalIsDark provides darkTheme,
    ) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            typography = PacelyTypography,
            shapes = PacelyShapes,
        ) {
            // Screens draw on GradientBackground (not a Surface), so set the default content colour here;
            // otherwise un-tinted Text falls back to black in dark mode.
            CompositionLocalProvider(
                androidx.compose.material3.LocalContentColor provides MaterialTheme.colorScheme.onBackground,
                content = content,
            )
        }
    }
}
