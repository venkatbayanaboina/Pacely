package com.pacely.app.feature.profile

import com.pacely.app.domain.model.ThemeMode
import com.pacely.app.core.permissions.BatteryOptimization
import androidx.compose.material.icons.rounded.BatteryChargingFull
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Cake
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Height
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.MonitorWeight
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material.icons.rounded.Wc
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.pacely.app.BuildConfig
import com.pacely.app.core.designsystem.GlassCard
import com.pacely.app.core.designsystem.Pacely
import com.pacely.app.core.designsystem.PacelyColors
import com.pacely.app.core.designsystem.PickerSheet
import com.pacely.app.core.designsystem.SectionLabel
import com.pacely.app.core.designsystem.SegmentedToggle
import com.pacely.app.core.designsystem.SettingsRow
import com.pacely.app.core.designsystem.Spacing
import com.pacely.app.core.designsystem.bottomNavClearance
import com.pacely.app.core.designsystem.StatTile
import com.pacely.app.core.designsystem.StepGoalSelector
import com.pacely.app.core.ui.BirthYearSheet
import com.pacely.app.core.ui.HeightSheet
import com.pacely.app.core.ui.NameSheet
import com.pacely.app.core.ui.StrideSheet
import com.pacely.app.core.ui.WeightSheet
import com.pacely.app.core.util.Formatters
import com.pacely.app.core.util.Units
import com.pacely.app.data.prefs.UserPreferencesRepository
import com.pacely.app.data.repository.WorkoutRepository
import com.pacely.app.domain.model.Sex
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
    fun setGoal(g: Int) = viewModelScope.launch { prefs.setGoal(g) }
    fun setKeepScreenOn(on: Boolean) = viewModelScope.launch { prefs.setKeepScreenOn(on) }
    fun setStrides(walk: Float?, run: Float?) = viewModelScope.launch { prefs.setStrides(walk, run) }
}

private enum class Sheet { NAME, YEAR, SEX, HEIGHT, WEIGHT, STRIDE, GOAL }

@Composable
fun ProfileScreen(vm: ProfileViewModel = hiltViewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    val p = s.profile
    val context = androidx.compose.ui.platform.LocalContext.current
    var batteryExempt by remember { mutableStateOf(true) }
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) {
        batteryExempt = BatteryOptimization.isExempt(context)
        onPauseOrDispose { }
    }
    var sheet by rememberSaveable { mutableStateOf<Sheet?>(null) }
    val switchColors = SwitchDefaults.colors(checkedTrackColor = PacelyColors.Ember, checkedThumbColor = Color.White)

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .statusBarsPadding().padding(horizontal = Spacing.gutter),
    ) {
        Spacer(Modifier.height(16.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(72.dp).clip(CircleShape).background(PacelyColors.CtaGradient), contentAlignment = Alignment.Center) {
                Text(p.name.firstOrNull()?.uppercase() ?: "P", color = Color.White, style = MaterialTheme.typography.displaySmall)
            }
            Spacer(Modifier.width(16.dp))
            Column {
                Text(p.name.ifBlank { "Athlete" }, style = MaterialTheme.typography.headlineLarge)
                Text("Member since install · data on this phone", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
        GlassCard(padding = 8.dp) {
            SettingsRow(Icons.Rounded.Badge, "Name", value = p.name.ifBlank { "Add" }, onClick = { sheet = Sheet.NAME })
            Divider()
            SettingsRow(Icons.Rounded.Cake, "Birth year", value = p.birthYear?.let { "$it" } ?: "Add", tint = PacelyColors.Indigo, onClick = { sheet = Sheet.YEAR })
            Divider()
            SettingsRow(Icons.Rounded.Wc, "Sex", value = sexLabel(p.sex), tint = PacelyColors.Indigo, onClick = { sheet = Sheet.SEX })
        }

        SectionLabel("Body & stride")
        GlassCard(padding = 8.dp) {
            SettingsRow(Icons.Rounded.Height, "Height", value = Units.heightLabel(p.heightCm, p.units), tint = PacelyColors.Blue, onClick = { sheet = Sheet.HEIGHT })
            Divider()
            SettingsRow(Icons.Rounded.MonitorWeight, "Weight", value = Units.weightLabel(p.weightKg, p.units), tint = PacelyColors.Blue, onClick = { sheet = Sheet.WEIGHT })
            Divider()
            SettingsRow(
                Icons.Rounded.Straighten, "Stride length",
                value = if (p.strideCustom) "Custom" else "Auto",
                tint = PacelyColors.Blue, onClick = { sheet = Sheet.STRIDE },
            )
            Text(
                "Walk ${Units.strideLabel(p.strideWalkM, p.units)} · Run ${Units.strideLabel(p.strideRunM, p.units)} — used when GPS is weak",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 54.dp, end = 8.dp, bottom = 8.dp),
            )
        }

        SectionLabel("Goals & preferences")
        GlassCard(padding = 8.dp) {
            SettingsRow(Icons.Rounded.Flag, "Daily step goal", value = Formatters.steps(p.dailyStepGoal), onClick = { sheet = Sheet.GOAL })
            Divider()
            Column(Modifier.padding(horizontal = 4.dp, vertical = 10.dp)) {
                Text("Units", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(bottom = 10.dp))
                SegmentedToggle(
                    listOf(UnitSystem.METRIC, UnitSystem.IMPERIAL), p.units, { vm.setUnits(it) },
                    label = { if (it == UnitSystem.METRIC) "Kilometres" else "Miles" }, height = 44.dp,
                )
            }
            Divider()
            Column(Modifier.padding(horizontal = 4.dp, vertical = 10.dp)) {
                Text("Appearance", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(bottom = 10.dp))
                SegmentedToggle(
                    listOf(ThemeMode.SYSTEM, ThemeMode.LIGHT, ThemeMode.DARK), p.themeMode, { vm.setThemeMode(it) },
                    label = {
                        when (it) {
                            ThemeMode.SYSTEM -> "Auto"
                            ThemeMode.LIGHT -> "Light"
                            ThemeMode.DARK -> "Dark"
                        }
                    },
                    height = 44.dp,
                )
            }
            Divider()
            SettingsRow(
                Icons.Rounded.LightMode, "Keep screen on while recording", tint = Pacely.colors.warning,
                trailing = { Switch(p.keepScreenOn, vm::setKeepScreenOn, colors = switchColors) },
            )
            Divider()
            SettingsRow(
                Icons.Rounded.BatteryChargingFull, "Background tracking",
                value = if (batteryExempt) "Allowed" else "Restricted",
                tint = if (batteryExempt) Pacely.colors.success else Pacely.colors.warning,
                onClick = {
                    if (batteryExempt) BatteryOptimization.openSettings(context) else BatteryOptimization.request(context)
                },
            )
            if (!batteryExempt) {
                Text(
                    "Battery saving may stop a workout when the screen is off. Tap to allow Pacely to keep running.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 60.dp, end = 12.dp, bottom = 8.dp),
                )
            }
        }

        SectionLabel("About")
        GlassCard(padding = 8.dp) {
            SettingsRow(Icons.Rounded.Shield, "Privacy", value = "On-device only", tint = Pacely.colors.success)
            Divider()
            SettingsRow(Icons.Rounded.Info, "Version", value = BuildConfig.VERSION_NAME, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                "Maps © OpenMapTiles © OpenStreetMap contributors, served by OpenFreeMap. Rendering by MapLibre.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 54.dp, end = 8.dp, bottom = 10.dp),
            )
        }
        Spacer(Modifier.height(bottomNavClearance()))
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

@Composable
private fun Divider() = HorizontalDivider(Modifier.padding(start = 54.dp), color = MaterialTheme.colorScheme.outlineVariant)
