package com.pacely.app.feature.record

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.pacely.app.core.designsystem.Pacely
import com.pacely.app.core.designsystem.PacelyColors
import com.pacely.app.core.designsystem.Radius
import com.pacely.app.core.designsystem.SegmentedToggle
import com.pacely.app.core.designsystem.SettingsRow
import com.pacely.app.core.designsystem.Spacing
import com.pacely.app.domain.model.ThemeMode
import com.pacely.app.domain.model.UnitSystem
import com.pacely.app.domain.model.UserProfile
import kotlinx.coroutines.launch

/**
 * Settings reachable mid-workout. Changes apply instantly; the workout keeps recording
 * in the service, including while "All settings" (Profile) is open.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiveSettingsSheet(
    profile: UserProfile,
    onUnits: (UnitSystem) -> Unit,
    onTheme: (ThemeMode) -> Unit,
    onKeepScreenOn: (Boolean) -> Unit,
    onOpenAllSettings: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    fun close(after: () -> Unit) = scope.launch { sheet.hide() }.invokeOnCompletion { after() }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheet,
        shape = RoundedCornerShape(topStart = Radius.xl, topEnd = Radius.xl),
        containerColor = MaterialTheme.colorScheme.surface,
        scrimColor = MaterialTheme.colorScheme.scrim,
        dragHandle = {
            Box(Modifier.padding(top = 12.dp, bottom = 4.dp).size(40.dp, 5.dp).clip(CircleShape).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f)))
        },
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = Spacing.gutter).navigationBarsPadding().padding(bottom = 16.dp)) {
            Text("Workout settings", style = MaterialTheme.typography.headlineMedium)
            Text(
                "Your workout keeps recording while you change these.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(20.dp))

            Text("Units", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(bottom = 10.dp))
            SegmentedToggle(
                listOf(UnitSystem.METRIC, UnitSystem.IMPERIAL), profile.units, onUnits,
                label = { if (it == UnitSystem.METRIC) "Kilometres" else "Miles" }, height = 44.dp,
            )
            Spacer(Modifier.height(18.dp))

            Text("Appearance", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(bottom = 10.dp))
            SegmentedToggle(
                listOf(ThemeMode.SYSTEM, ThemeMode.LIGHT, ThemeMode.DARK), profile.themeMode, onTheme,
                label = {
                    when (it) {
                        ThemeMode.SYSTEM -> "Auto"
                        ThemeMode.LIGHT -> "Light"
                        ThemeMode.DARK -> "Dark"
                    }
                },
                height = 44.dp,
            )
            Spacer(Modifier.height(10.dp))

            SettingsRow(
                Icons.Rounded.LightMode, "Keep screen on", tint = Pacely.colors.warning,
                trailing = {
                    Switch(
                        profile.keepScreenOn, onKeepScreenOn,
                        colors = SwitchDefaults.colors(checkedTrackColor = PacelyColors.Ember, checkedThumbColor = Color.White),
                    )
                },
            )
            SettingsRow(
                Icons.Rounded.Settings, "All settings", tint = PacelyColors.Blue,
                onClick = { close(onOpenAllSettings) },
            )
        }
    }
}
