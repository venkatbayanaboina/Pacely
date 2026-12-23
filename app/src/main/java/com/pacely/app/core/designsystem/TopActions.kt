package com.pacely.app.core.designsystem

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Switches the whole app between light and dark. Provided once by the nav host. */
val LocalThemeToggle = staticCompositionLocalOf<(dark: Boolean) -> Unit> { {} }

/** Warm sun for light mode, soft moonlight for dark — never a bright yellow on a dark screen. */
private val SunColor = Color(0xFFF97316)
private val MoonColor = Color(0xFFC7D2FE)

/**
 * Light/dark switch shown in the header of every main screen: a glass track with a sun and a
 * moon, and a knob that slides onto the active one. Tap anywhere on it to switch.
 */
@Composable
fun ThemeToggleButton(modifier: Modifier = Modifier, height: Dp = 44.dp, blur: Boolean = true) {
    val dark = Pacely.isDark
    val toggle = LocalThemeToggle.current
    val haptics = LocalHapticFeedback.current
    val pad = 4.dp
    val knob = height - pad * 2
    val width = knob * 2 + pad * 2 + 4.dp
    val knobX by animateDpAsState(
        if (dark) width - knob - pad else pad,
        spring(dampingRatio = 0.72f, stiffness = 520f),
        label = "themeKnob",
    )
    val knobColor by animateColorAsState(
        if (dark) Color(0xFF2A3150) else Color.White, tween(Motion.STANDARD), label = "knobColor",
    )
    val inactive = Pacely.colors.textTertiary
    val sunTint by animateColorAsState(if (dark) inactive else SunColor, tween(Motion.STANDARD), label = "sun")
    val moonTint by animateColorAsState(if (dark) MoonColor else inactive, tween(Motion.STANDARD), label = "moon")

    Box(
        modifier
            .size(width, height)
            .glass(CircleShape, blur = blur, elevation = 0.dp)
            .toggleable(value = dark, role = Role.Switch) {
                haptics.performHapticFeedback(HapticFeedbackType.ToggleOn)
                toggle(it)
            }
            .semantics {
                contentDescription = "Dark mode"
                stateDescription = if (dark) "On" else "Off"
            },
    ) {
        // Knob
        Box(
            Modifier
                .align(Alignment.CenterStart)
                .offset(x = knobX)
                .size(knob)
                .shadow(if (dark) 0.dp else 4.dp, CircleShape, ambientColor = Color(0x330F172A), spotColor = Color(0x330F172A))
                .clip(CircleShape)
                .background(knobColor)
                .border(
                    1.dp,
                    if (dark) Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.22f), Color.White.copy(alpha = 0.04f)))
                    else Brush.verticalGradient(listOf(Color.White, Color(0x140F172A))),
                    CircleShape,
                ),
        )
        Row(Modifier.fillMaxHeight().padding(horizontal = pad), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(knob), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.LightMode, null, tint = sunTint, modifier = Modifier.size(20.dp))
            }
            Box(Modifier.padding(start = 4.dp).size(knob), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.DarkMode, null, tint = moonTint, modifier = Modifier.size(19.dp))
            }
        }
    }
}

/** Round initial badge that opens Profile & settings. */
@Composable
fun ProfileButton(name: String, onClick: () -> Unit, modifier: Modifier = Modifier, size: Dp = 44.dp) {
    Box(
        modifier.size(size).clip(CircleShape).background(PacelyColors.Ember)
            .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.45f), Color.Transparent)), CircleShape)
            .clickable(onClick = onClick)
            .semantics { contentDescription = "Profile and settings"; role = Role.Button },
        contentAlignment = Alignment.Center,
    ) {
        Text(name.firstOrNull()?.uppercase() ?: "P", style = MaterialTheme.typography.titleLarge, color = Color.White)
    }
}
