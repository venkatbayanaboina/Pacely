package com.pacely.app.feature.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsRun
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.pacely.app.core.designsystem.GlassCard
import com.pacely.app.core.designsystem.GoalRing
import com.pacely.app.core.designsystem.MetricChip
import com.pacely.app.core.designsystem.Motion
import com.pacely.app.core.designsystem.Pacely
import com.pacely.app.core.designsystem.PacelyColors
import com.pacely.app.core.designsystem.RouteThumbnail
import com.pacely.app.core.designsystem.SectionLabel
import com.pacely.app.core.designsystem.Spacing
import com.pacely.app.core.designsystem.ValueWithUnit
import com.pacely.app.core.designsystem.bottomNavClearance
import com.pacely.app.core.designsystem.glass
import com.pacely.app.core.util.Formatters
import com.pacely.app.data.db.DailyStepsEntity
import com.pacely.app.data.db.WorkoutEntity
import com.pacely.app.data.db.WorkoutSummary
import com.pacely.app.data.prefs.UserPreferencesRepository
import com.pacely.app.data.repository.StepRepository
import com.pacely.app.data.repository.TrackingRepository
import com.pacely.app.data.repository.WorkoutRepository
import com.pacely.app.domain.model.GeoPoint
import com.pacely.app.domain.model.TrackingStatus
import com.pacely.app.domain.model.UserProfile
import com.pacely.app.domain.model.WorkoutStatus
import com.pacely.app.domain.tracking.PolylineCodec
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import com.pacely.app.core.designsystem.ThemeToggleButton
import com.pacely.app.core.designsystem.ProfileButton
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.Role
import androidx.compose.material.icons.rounded.Check
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.TextStyle
import java.util.Locale
import javax.inject.Inject

@Immutable
data class HomeUiState(
    val profile: UserProfile = UserProfile(),
    val today: DailyStepsEntity? = null,
    val week: List<DailyStepsEntity> = emptyList(),
    val latest: WorkoutSummary? = null,
    val latestRoute: List<List<GeoPoint>> = emptyList(),
    val unfinished: WorkoutEntity? = null,
    val hasStepSensor: Boolean = true,
    val loaded: Boolean = false,
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    prefs: UserPreferencesRepository,
    private val steps: StepRepository,
    private val workouts: WorkoutRepository,
    private val tracking: TrackingRepository,
) : ViewModel() {
    private val unfinished = MutableStateFlow<WorkoutEntity?>(null)
    private var liveJob: Job? = null

    private val latestWithRoute = workouts.observeLatest()
        .map { it to PolylineCodec.decodeSegments(it?.polyline) }
        .flowOn(Dispatchers.Default)

    val state: StateFlow<HomeUiState> = combine(
        prefs.profile, steps.observeToday(), steps.observeLastDays(7), latestWithRoute,
        // Hide the card as soon as the service has picked the workout back up.
        kotlinx.coroutines.flow.combine(unfinished, tracking.state) { u, t -> u.takeIf { t.status == TrackingStatus.IDLE } },
    ) { profile, today, week, (latest, route), unf ->
        HomeUiState(profile, today, week, latest, route, unf, steps.hasStepSensor, loaded = true)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())

    /** Listen to the step counter while Home is visible. */
    fun onResume() {
        liveJob?.cancel()
        liveJob = viewModelScope.launch {
            runCatching { steps.liveCounter(maxLatencyUs = 2_000_000).collect { steps.onCounter(it) } }
        }
        viewModelScope.launch { runCatching { steps.syncHistory() } }
        viewModelScope.launch {
            unfinished.value = if (tracking.state.value.status == TrackingStatus.IDLE) workouts.getUnfinished() else null
        }
    }

    fun onPause() { liveJob?.cancel() }

    fun resumeUnfinished() {
        val w = unfinished.value ?: return
        tracking.resumeUnfinished(w.id)
        unfinished.value = null
    }

    fun finishUnfinished() {
        val w = unfinished.value ?: return
        viewModelScope.launch {
            workouts.update(
                w.copy(
                    status = WorkoutStatus.COMPLETED,
                    endTime = w.endTime ?: System.currentTimeMillis(),
                    polyline = w.polyline ?: workouts.getTrackPoints(w.id).groupBy { it.segment }.toSortedMap().values
                        .map { seg -> PolylineCodec.simplify(seg.map { GeoPoint(it.lat, it.lng) }) }
                        .let { PolylineCodec.encodeSegments(it) },
                ),
            )
            unfinished.value = null
        }
    }
}

@Composable
fun HomeScreen(
    onStartWorkout: () -> Unit,
    onOpenWorkout: (Long) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenHistory: () -> Unit = {},
    /** Called once Home has its real data (lets the splash screen go). */
    onReady: () -> Unit = {},
    vm: HomeViewModel = hiltViewModel(),
) {
    val s by vm.state.collectAsStateWithLifecycle()
    // Hidden until the first real state arrives, then faded in, so opening the app never flashes
    // placeholder values (no name, the default step goal) before your saved ones.
    val reveal = remember { Animatable(if (s.loaded) 1f else 0f) }
    LaunchedEffect(s.loaded) {
        if (s.loaded) {
            onReady()
            reveal.animateTo(1f, tween(Motion.STANDARD, easing = Motion.Standard))
        }
    }
    LifecycleResumeEffect(Unit) {
        vm.onResume()
        onPauseOrDispose { vm.onPause() }
    }
    val today = LocalDate.now()
    // Day picked in the "This week" chart; null = today.
    var picked by rememberSaveable { mutableStateOf<String?>(null) }
    val pickedDate = picked?.let(LocalDate::parse)?.takeIf { it != today }
    val day = if (pickedDate == null) s.today else s.week.firstOrNull { it.date == picked }
    val stepsToday = day?.steps ?: 0
    val goal = s.profile.dailyStepGoal
    val units = s.profile.units

    Column(
        Modifier.fillMaxSize()
            .graphicsLayer { alpha = reveal.value }
            .verticalScroll(rememberScrollState())
            .statusBarsPadding().padding(horizontal = Spacing.gutter),
    ) {
        // Header: date + actions on one row, greeting below at full width (so it never wraps oddly).
        Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                LocalDate.now().let {
                    "${it.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault())}, ${it.dayOfMonth} ${it.month.getDisplayName(TextStyle.SHORT, Locale.getDefault())}"
                }.uppercase(),
                style = MaterialTheme.typography.labelSmall, color = Pacely.colors.textTertiary,
                modifier = Modifier.weight(1f),
            )
            ThemeToggleButton()
            Spacer(Modifier.width(10.dp))
            ProfileButton(s.profile.name, onOpenSettings)
        }
        Spacer(Modifier.height(10.dp))
        val greeting = when (LocalTime.now().hour) { in 5..11 -> "Good morning"; in 12..16 -> "Good afternoon"; else -> "Good evening" }
        Text(
            if (s.profile.name.isBlank()) greeting else "$greeting,\n${s.profile.name}",
            style = MaterialTheme.typography.headlineLarge,
        )
        Spacer(Modifier.height(20.dp))

        s.unfinished?.let { w ->
            GlassCard(padding = 16.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(10.dp).clip(CircleShape).background(Pacely.colors.warning))
                    Spacer(Modifier.width(10.dp))
                    Text("Unfinished workout", style = MaterialTheme.typography.titleMedium)
                }
                Text(
                    "${w.title} · ${Formatters.distanceValue(w.distanceM, units)} ${Formatters.distanceUnit(units)}",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 20.dp, top = 2.dp),
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillAction("Resume", primary = true) { vm.resumeUnfinished(); onStartWorkout() }
                    PillAction("Save & finish", primary = false, onClick = vm::finishUnfinished)
                }
            }
            Spacer(Modifier.height(Spacing.cardGap))
        }

        // Steps ring — today, or the day picked in the week chart.
        GlassCard {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(Modifier.fillMaxWidth().height(32.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        pickedDate?.let { "${it.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault())}, ${it.dayOfMonth} ${it.month.getDisplayName(TextStyle.SHORT, Locale.getDefault())}" }
                            ?: "Today",
                        style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f),
                    )
                    if (pickedDate != null) {
                        Text(
                            "Back to today", style = MaterialTheme.typography.labelLarge, color = Pacely.colors.accent,
                            modifier = Modifier.clip(CircleShape).clickable { picked = null }.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                GoalRing(progress = if (goal > 0) stepsToday / goal.toFloat() else 0f) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.AutoMirrored.Rounded.DirectionsWalk, null, tint = Pacely.colors.accent, modifier = Modifier.size(22.dp))
                        Text(Formatters.steps(stepsToday), style = MaterialTheme.typography.displayMedium)
                        Text("of ${Formatters.steps(goal)} steps", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (!s.hasStepSensor) {
                    Spacer(Modifier.height(12.dp))
                    Row(
                        Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f)).padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.Info, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.width(6.dp))
                        Text("This phone has no step sensor", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        Spacer(Modifier.height(Spacing.cardGap))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val data = Pacely.colors.data
            MetricChip(Icons.Rounded.Route, Formatters.distanceValue(day?.distanceM ?: 0.0, units), "Distance", data.distance, Modifier.weight(1f), unit = Formatters.distanceUnit(units))
            MetricChip(Icons.Rounded.LocalFireDepartment, "${day?.calories ?: 0}", "Calories", data.energy, Modifier.weight(1f), unit = "kcal")
            MetricChip(Icons.Rounded.Timer, "${day?.activeMinutes ?: 0}", "Active", data.time, Modifier.weight(1f), unit = "min")
        }

        SectionLabel("This week", trailing = {
            Text("Tap a day for details", style = MaterialTheme.typography.labelMedium, color = Pacely.colors.textTertiary)
        })
        GlassCard { WeekBars(s.week, goal, selected = pickedDate ?: today, onSelect = { picked = if (it == today) null else it.toString() }) }

        s.latest?.let { w ->
            SectionLabel("Last workout", trailing = {
                Text("See all", style = MaterialTheme.typography.labelLarge, color = Pacely.colors.accent, modifier = Modifier.clip(CircleShape).clickable(onClick = onOpenHistory).padding(horizontal = 8.dp, vertical = 4.dp))
            })
            GlassCard(onClick = { onOpenWorkout(w.id) }, padding = 14.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RouteThumbnail(s.latestRoute, Modifier.size(76.dp))
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(w.title, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                        Text(Formatters.relativeDay(w.startTime), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "${Formatters.distanceValue(w.distanceM, units)} ${Formatters.distanceUnit(units)}  ·  ${Formatters.duration(w.movingTimeMs)}  ·  ${Formatters.pace(w.avgPaceSecPerKm, units)} ${Formatters.paceUnit(units)}",
                            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                        )
                    }
                }
            }
        }
        if (s.loaded && s.latest == null) {
            SectionLabel("Get moving")
            GlassCard(onClick = onStartWorkout, padding = 16.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(44.dp).clip(CircleShape).background(PacelyColors.CtaGradient), contentAlignment = Alignment.Center) {
                        Icon(Icons.AutoMirrored.Rounded.DirectionsRun, null, tint = Color.White)
                    }
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text("Record your first workout", style = MaterialTheme.typography.titleMedium)
                        Text("Tap the orange button below any time.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        Spacer(Modifier.height(bottomNavClearance()))
    }
}

@Composable
private fun PillAction(text: String, primary: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.height(40.dp).clip(CircleShape)
            .then(if (primary) Modifier.background(PacelyColors.CtaGradient) else Modifier.glass(CircleShape, elevation = 0.dp))
            .clickable(onClick = onClick).padding(horizontal = 18.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = MaterialTheme.typography.labelLarge, color = if (primary) Color.White else MaterialTheme.colorScheme.onSurface) }
}

@Composable
private fun WeekBars(days: List<DailyStepsEntity>, goal: Int, selected: LocalDate, onSelect: (LocalDate) -> Unit) {
    val today = LocalDate.now()
    val byDate = days.associateBy { it.date }
    val list = (6 downTo 0).map { today.minusDays(it.toLong()) }
    val max = maxOf(goal, list.maxOfOrNull { byDate[it.toString()]?.steps ?: 0 } ?: 0).coerceAtLeast(1)
    val total = list.sumOf { byDate[it.toString()]?.steps ?: 0 }
    val track = MaterialTheme.colorScheme.onSurface.copy(alpha = if (Pacely.colors.dark) 0.08f else 0.06f)
    val accent = Pacely.colors.accent
    // Bars are fills: brand Ember in light, the lighter accent on dark so they glow instead of going muddy.
    val barColor = if (Pacely.colors.dark) accent else PacelyColors.Ember
    Column {
        ValueWithUnit(Formatters.steps(total), "steps · avg ${Formatters.steps(total / 7)}/day", MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth().height(120.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
            list.forEach { d ->
                val steps = byDate[d.toString()]?.steps ?: 0
                val isToday = d == today
                val isSelected = d == selected
                val hit = steps >= goal
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(12.dp))
                        .background(if (isSelected) Pacely.colors.accentSoft else Color.Transparent)
                        .clickable(role = Role.Tab) { onSelect(d) }
                        .semantics { contentDescription = "${d.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault())}: ${Formatters.steps(steps)} steps" }
                        .padding(vertical = 4.dp),
                ) {
                    Box(Modifier.weight(1f).width(14.dp).clip(CircleShape).background(track), contentAlignment = Alignment.BottomCenter) {
                        Box(
                            Modifier.fillMaxWidth().fillMaxHeight((steps / max.toFloat()).coerceIn(0f, 1f)).clip(CircleShape)
                                .background(
                                    when {
                                        isToday -> PacelyColors.CtaGradient
                                        hit -> SolidColor(barColor)
                                        else -> SolidColor(barColor.copy(alpha = 0.38f))
                                    },
                                ),
                        )
                    }
                    // Goal reached: small check under the bar (one hue for bars, no traffic lights).
                    Box(Modifier.padding(top = 4.dp).size(12.dp), contentAlignment = Alignment.Center) {
                        if (hit) Icon(Icons.Rounded.Check, "Goal reached", tint = accent, modifier = Modifier.size(12.dp))
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        d.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault()),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isSelected || isToday) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
