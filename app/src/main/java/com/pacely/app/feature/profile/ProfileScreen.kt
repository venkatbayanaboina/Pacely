package com.pacely.app.feature.profile

import android.Manifest
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.PauseCircle
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Height
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LocationOff
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.outlined.MonitorWeight
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.pacely.app.BuildConfig
import com.pacely.app.core.designsystem.GlassCard
import com.pacely.app.core.designsystem.Pacely
import com.pacely.app.core.designsystem.PacelyColors
import com.pacely.app.core.designsystem.PickerSheet
import com.pacely.app.core.designsystem.SectionLabel
import com.pacely.app.core.designsystem.SegmentedToggle
import com.pacely.app.core.designsystem.SettingsDivider
import com.pacely.app.core.designsystem.SettingsRow
import com.pacely.app.core.designsystem.Spacing
import com.pacely.app.core.designsystem.StatTile
import com.pacely.app.core.designsystem.StepGoalSelector
import com.pacely.app.core.designsystem.ThemeToggleButton
import com.pacely.app.core.designsystem.glass
import com.pacely.app.core.designsystem.pacelySwitchColors
import com.pacely.app.core.permissions.AppPermissions
import com.pacely.app.core.permissions.BatteryOptimization
import com.pacely.app.core.permissions.LocationSettings
import com.pacely.app.core.permissions.rememberLocationEnabler
import com.pacely.app.core.permissions.rememberLocationOn
import com.pacely.app.core.ui.BirthYearSheet
import com.pacely.app.core.ui.HeightSheet
import com.pacely.app.core.ui.NameSheet
import com.pacely.app.core.ui.StrideSheet
import com.pacely.app.core.ui.WeightSheet
import com.pacely.app.core.util.Formatters
import com.pacely.app.core.util.Units
import com.pacely.app.data.prefs.UserPreferencesRepository
import com.pacely.app.data.repository.WorkoutRepository
import com.pacely.app.domain.model.GlassPrefs
import com.pacely.app.domain.model.Sex
import com.pacely.app.domain.model.ThemeMode
import com.pacely.app.domain.model.UnitSystem
import com.pacely.app.domain.model.UserProfile
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ProfileUiState(val profile: UserProfile = UserProfile(), val workouts: Int = 0, val totalDistanceM: Double = 0.0)

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val prefs: UserPreferencesRepository,
    workouts: WorkoutRepository,
) : ViewModel() {
    val state: StateFlow<ProfileUiState> =
        combine(prefs.profile, workouts.observeCount(), workouts.observeTotalDistance()) { p, c, d -> ProfileUiState(p, c, d) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ProfileUiState())

    fun setName(v: String) = viewModelScope.launch { prefs.setName(v) }
    fun setBirthYear(v: Int) = viewModelScope.launch { prefs.setBirthYear(v) }
    fun setSex(v: Sex) = viewModelScope.launch { prefs.setSex(v) }
    fun setHeight(v: Float) = viewModelScope.launch { prefs.setHeight(v) }
    fun setWeight(v: Float) = viewModelScope.launch { prefs.setWeight(v) }
    fun setUnits(u: UnitSystem) = viewModelScope.launch { prefs.setUnits(u) }
    fun setThemeMode(m: ThemeMode) = viewModelScope.launch { prefs.setThemeMode(m) }
    fun setGlass(g: GlassPrefs) = viewModelScope.launch { prefs.setGlass(g) }
    fun setGoal(g: Int) = viewModelScope.launch { prefs.setGoal(g) }
    fun setKeepScreenOn(on: Boolean) = viewModelScope.launch { prefs.setKeepScreenOn(on) }
    fun setAutoPause(on: Boolean) = viewModelScope.launch { prefs.setAutoPause(on) }
    fun setStrides(walk: Float?, run: Float?) = viewModelScope.launch { prefs.setStrides(walk, run) }
}

private enum class Sheet { NAME, YEAR, SEX, HEIGHT, WEIGHT, STRIDE, GOAL }

@Composable
fun ProfileScreen(onBack: () -> Unit = {}, vm: ProfileViewModel = hiltViewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    val p = s.profile
    val context = LocalContext.current
    val activity = LocalActivity.current
    val c = Pacely.colors
    var batteryExempt by remember { mutableStateOf(true) }
    var hasLocation by remember { mutableStateOf(AppPermissions.hasLocation(context)) }
    LifecycleResumeEffect(Unit) {
        batteryExempt = BatteryOptimization.isExempt(context)
        hasLocation = AppPermissions.hasLocation(context)
        onPauseOrDispose { }
    }
    val locationOn by rememberLocationOn()
    val enabler = rememberLocationEnabler()
    val locationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        hasLocation = AppPermissions.hasLocation(context)
        when {
            // Blocked for good (no dialog shown): the only way back is Pacely's page in system settings.
            !hasLocation && activity != null &&
                !ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.ACCESS_FINE_LOCATION) ->
                LocationSettings.openAppSettings(context)
            hasLocation && !LocationSettings.isOn(context) -> enabler.request()
        }
    }
    var sheet by rememberSaveable { mutableStateOf<Sheet?>(null) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .statusBarsPadding().padding(horizontal = Spacing.gutter),
    ) {
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(44.dp).glass(CircleShape, elevation = 0.dp).clickable(onClick = onBack)
                    .semantics { contentDescription = "Back" },
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, null, tint = MaterialTheme.colorScheme.onSurface) }
            Text("Profile & settings", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f).padding(start = 14.dp))
            ThemeToggleButton()
        }

        Spacer(Modifier.height(24.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(72.dp).clip(CircleShape).background(PacelyColors.CtaGradient)
                    .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.45f), Color.Transparent)), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(p.name.firstOrNull()?.uppercase() ?: "P", color = Color.White, style = MaterialTheme.typography.displaySmall)
            }
            Spacer(Modifier.width(16.dp))
            Column {
                Text(p.name.ifBlank { "Athlete" }, style = MaterialTheme.typography.headlineLarge)
                Text("Your data stays on this phone", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.height(20.dp))
        GlassCard {
            Row(Modifier.fillMaxWidth()) {
                StatTile("Workouts", "${s.workouts}", modifier = Modifier.weight(1f), valueStyle = MaterialTheme.typography.headlineLarge)
                StatTile("Total distance", Formatters.distanceValue(s.totalDistanceM, p.units), unit = Formatters.distanceUnit(p.units), modifier = Modifier.weight(1f), valueStyle = MaterialTheme.typography.headlineLarge)
                StatTile("Daily goal", Formatters.steps(p.dailyStepGoal), modifier = Modifier.weight(1f), valueStyle = MaterialTheme.typography.headlineLarge)
            }
        }

        SectionLabel("Personal")
        SettingsCard {
            SettingsRow(Icons.Rounded.Badge, "Name", value = p.name.ifBlank { "Add" }, tint = PacelyColors.Tile.Blue, onClick = { sheet = Sheet.NAME })
            SettingsDivider()
            SettingsRow(Icons.Rounded.CalendarMonth, "Birth year", value = p.birthYear?.let { "$it" } ?: "Add", tint = PacelyColors.Tile.Pink, onClick = { sheet = Sheet.YEAR })
            SettingsDivider()
            SettingsRow(Icons.Rounded.Person, "Sex", value = sexLabel(p.sex), tint = PacelyColors.Tile.Purple, onClick = { sheet = Sheet.SEX })
        }

        SectionLabel("Body & stride")
        SettingsCard {
            SettingsRow(Icons.Rounded.Height, "Height", value = Units.heightLabel(p.heightCm, p.units), tint = PacelyColors.Tile.Teal, onClick = { sheet = Sheet.HEIGHT })
            SettingsDivider()
            SettingsRow(Icons.Outlined.MonitorWeight, "Weight", value = Units.weightLabel(p.weightKg, p.units), tint = PacelyColors.Tile.Green, onClick = { sheet = Sheet.WEIGHT })
            SettingsDivider()
            SettingsRow(
                Icons.AutoMirrored.Rounded.DirectionsWalk, "Stride length",
                subtitle = "Walk ${Units.strideLabel(p.strideWalkM, p.units)} · Run ${Units.strideLabel(p.strideRunM, p.units)}",
                value = if (p.strideCustom) "Custom" else "Auto",
                tint = PacelyColors.Tile.Indigo, onClick = { sheet = Sheet.STRIDE },
            )
        }
        Footnote("Stride measures your distance when GPS is weak or off.")

        SectionLabel("Goals & units")
        SettingsCard {
            SettingsRow(Icons.Rounded.Flag, "Daily step goal", value = Formatters.steps(p.dailyStepGoal), tint = PacelyColors.Tile.Orange, onClick = { sheet = Sheet.GOAL })
            SettingsDivider()
            SettingsRow(
                Icons.Rounded.Straighten, "Units", tint = PacelyColors.Tile.Cyan,
                trailing = {
                    SegmentedToggle(
                        listOf(UnitSystem.METRIC, UnitSystem.IMPERIAL), p.units, { vm.setUnits(it) },
                        label = { if (it == UnitSystem.METRIC) "km" else "mi" },
                        modifier = Modifier.width(116.dp), height = 36.dp,
                    )
                },
            )
        }

        SectionLabel("During workouts")
        SettingsCard {
            SettingsRow(
                Icons.Rounded.Smartphone, "Keep screen on", subtitle = "While a workout is recording",
                tint = PacelyColors.Tile.Amber,
                trailing = { Switch(p.keepScreenOn, { vm.setKeepScreenOn(it) }, colors = pacelySwitchColors()) },
            )
            SettingsDivider()
            SettingsRow(
                Icons.Rounded.PauseCircle, "Auto-pause", subtitle = "Stop the clock when you stop moving",
                tint = PacelyColors.Tile.Teal,
                trailing = { Switch(p.autoPause, { vm.setAutoPause(it) }, colors = pacelySwitchColors()) },
            )
            SettingsDivider()
            val locationGood = hasLocation && locationOn
            SettingsRow(
                if (locationGood) Icons.Rounded.LocationOn else Icons.Rounded.LocationOff, "Location",
                subtitle = when {
                    !hasLocation -> "Allow precise location to map routes"
                    !locationOn -> "Phone location is off — tap to turn on"
                    else -> "Maps your route while you record"
                },
                value = when {
                    !hasLocation -> "Not allowed"
                    !locationOn -> "Off"
                    else -> "On"
                },
                valueColor = if (locationGood) c.success else MaterialTheme.colorScheme.error,
                tint = if (locationGood) PacelyColors.Tile.Green else PacelyColors.Tile.Red,
                onClick = {
                    when {
                        !hasLocation -> locationPermission.launch(AppPermissions.location)
                        !locationOn -> enabler.request()
                        else -> LocationSettings.openSystemSettings(context)
                    }
                },
            )
            SettingsDivider()
            SettingsRow(
                Icons.Rounded.BatteryChargingFull, "Background tracking",
                subtitle = if (batteryExempt) "Keeps recording with the screen off" else "Battery saving may stop long workouts",
                value = if (batteryExempt) "Allowed" else "Restricted",
                valueColor = if (batteryExempt) c.success else c.warning,
                tint = if (batteryExempt) PacelyColors.Tile.Green else PacelyColors.Tile.Amber,
                onClick = {
                    if (batteryExempt) BatteryOptimization.openSettings(context) else BatteryOptimization.request(context)
                },
            )
        }

        SectionLabel("Appearance")
        GlassCard(padding = 0.dp) {
            AppearanceSection(p.themeMode, p.glass, onTheme = { vm.setThemeMode(it) }, onGlass = { vm.setGlass(it) })
        }

        SectionLabel("Accessibility")
        SettingsCard { AccessibilitySection(p.glass, onGlass = { vm.setGlass(it) }) }

        SectionLabel("About")
        SettingsCard {
            SettingsRow(Icons.Rounded.Shield, "Privacy", value = "On-device only", tint = PacelyColors.Tile.Green)
            SettingsDivider()
            SettingsRow(Icons.Rounded.Info, "Version", value = BuildConfig.VERSION_NAME, tint = PacelyColors.Tile.Slate)
        }
        Footnote("Maps © OpenMapTiles © OpenStreetMap contributors, served by OpenFreeMap. Rendering by MapLibre.")
        Spacer(Modifier.height(WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 40.dp))
    }

    when (sheet) {
        Sheet.NAME -> NameSheet(p.name, onDismiss = { sheet = null }) { vm.setName(it) }
        Sheet.YEAR -> BirthYearSheet(p.birthYear, onDismiss = { sheet = null }) { vm.setBirthYear(it) }
        Sheet.SEX -> {
            var choice by remember { mutableStateOf(p.sex) }
            PickerSheet("Sex", onDismiss = { sheet = null }, onConfirm = { vm.setSex(choice) }) {
                SegmentedToggle(listOf(Sex.FEMALE, Sex.MALE, Sex.UNSPECIFIED), choice, { choice = it }, label = ::sexLabel)
                Text("Used only to improve calorie estimates.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp, start = 4.dp))
            }
        }
        Sheet.HEIGHT -> HeightSheet(p.heightCm, p.units, onDismiss = { sheet = null }) { vm.setHeight(it) }
        Sheet.WEIGHT -> WeightSheet(p.weightKg, p.units, onDismiss = { sheet = null }) { vm.setWeight(it) }
        Sheet.STRIDE -> StrideSheet(p, onDismiss = { sheet = null }) { w, r -> vm.setStrides(w, r) }
        Sheet.GOAL -> {
            var goal by remember { mutableIntStateOf(p.dailyStepGoal) }
            PickerSheet("Daily step goal", onDismiss = { sheet = null }, onConfirm = { vm.setGoal(goal) }) {
                StepGoalSelector(goal, { goal = it })
            }
        }
        null -> Unit
    }
}

private fun sexLabel(s: Sex) = when (s) { Sex.FEMALE -> "Female"; Sex.MALE -> "Male"; Sex.UNSPECIFIED -> "Prefer not" }

/** Glass card holding a group of settings rows (rows bring their own padding). */
@Composable
private fun SettingsCard(content: @Composable ColumnScope.() -> Unit) {
    GlassCard(padding = 0.dp) { Column(Modifier.padding(vertical = 4.dp), content = content) }
}

/** Small grey note under a settings group. */
@Composable
private fun Footnote(text: String) {
    Text(
        text, style = MaterialTheme.typography.bodySmall, color = Pacely.colors.textTertiary,
        modifier = Modifier.padding(start = 6.dp, end = 6.dp, top = 8.dp),
    )
}
