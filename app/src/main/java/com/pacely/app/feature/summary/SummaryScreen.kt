package com.pacely.app.feature.summary

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Fullscreen
import com.pacely.app.domain.calc.ElevationAnalysis
import com.pacely.app.domain.calc.ElevationPoint
import com.pacely.app.domain.calc.ElevationProfile
import com.pacely.app.domain.calc.SpeedAnalysis
import com.pacely.app.domain.calc.SpeedPoint
import com.pacely.app.domain.calc.SpeedStats
import kotlinx.coroutines.flow.flow

import com.pacely.app.core.designsystem.ValueWithUnit
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.pacely.app.core.designsystem.GlassCard
import com.pacely.app.core.designsystem.GradientBackground
import com.pacely.app.core.designsystem.Pacely
import com.pacely.app.core.designsystem.PacelyColors
import com.pacely.app.core.designsystem.PacelyTextField
import com.pacely.app.core.designsystem.PacelyType
import com.pacely.app.core.designsystem.PrimaryButton
import com.pacely.app.core.designsystem.Radius
import com.pacely.app.core.designsystem.SectionLabel
import com.pacely.app.core.designsystem.Spacing
import com.pacely.app.core.designsystem.StatTile
import com.pacely.app.core.designsystem.glass
import com.pacely.app.core.util.Formatters
import com.pacely.app.data.db.SplitEntity
import com.pacely.app.data.db.WorkoutEntity
import com.pacely.app.data.prefs.UserPreferencesRepository
import com.pacely.app.data.repository.WorkoutRepository
import com.pacely.app.domain.model.GeoPoint
import com.pacely.app.domain.model.UnitSystem
import com.pacely.app.domain.model.UserProfile
import com.pacely.app.domain.tracking.PolylineCodec
import com.pacely.app.feature.map.CameraMode
import com.pacely.app.feature.map.RouteMap
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Locale
import javax.inject.Inject

@HiltViewModel
class SummaryViewModel @Inject constructor(
    savedState: SavedStateHandle,
    private val repo: WorkoutRepository,
    prefs: UserPreferencesRepository,
) : ViewModel() {
    val id: Long = checkNotNull(savedState["id"])
    val isNew: Boolean = savedState["isNew"] ?: false

    val workout: StateFlow<WorkoutEntity?> = repo.observeWorkout(id).stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val splits: StateFlow<List<SplitEntity>> = repo.observeSplits(id).stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val profile: StateFlow<UserProfile> = prefs.profile.stateIn(viewModelScope, SharingStarted.Eagerly, UserProfile())

    /** Polyline decoded off the main thread, once — not during composition. */
    val route: StateFlow<List<List<GeoPoint>>> = repo.observeWorkout(id)
        .distinctUntilChangedBy { it?.polyline }
        .map { PolylineCodec.decodeSegments(it?.polyline) }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** Speed analysis from the raw track points, computed once off the main thread. */
    val speed: StateFlow<SpeedStats?> = flow {
        val w = repo.getWorkout(id)
        if (w == null) { emit(null); return@flow }
        val pts = repo.getTrackPoints(id).map { SpeedPoint(it.timestamp, it.cumulativeDistanceM, it.segment) }
        emit(SpeedAnalysis.analyze(pts, w.type, w.distanceM, w.movingTimeMs))
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** Elevation chart from the track points' altitude (barometer when the phone had one). */
    val elevation: StateFlow<ElevationProfile?> = flow {
        val pts = repo.getTrackPoints(id).mapNotNull { p -> p.altitude?.let { ElevationPoint(p.cumulativeDistanceM, it) } }
        emit(ElevationAnalysis.build(pts))
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.Eagerly, null)

    var saving by mutableStateOf(false); private set

    fun save(title: String, notes: String, done: () -> Unit) {
        if (saving) return
        saving = true
        viewModelScope.launch {
            repo.rename(id, title.trim().ifBlank { workout.value?.title.orEmpty() }, notes.trim().ifBlank { null })
            done()
        }
    }

    fun discard(done: () -> Unit) = viewModelScope.launch { repo.discard(id); done() }
    fun delete(done: () -> Unit) = viewModelScope.launch { repo.delete(id); done() }
}

@Composable
fun SummaryScreen(onDone: () -> Unit, vm: SummaryViewModel = hiltViewModel()) {
    val w by vm.workout.collectAsStateWithLifecycle()
    val splits by vm.splits.collectAsStateWithLifecycle()
    val profile by vm.profile.collectAsStateWithLifecycle()
    val segments by vm.route.collectAsStateWithLifecycle()
    val speed by vm.speed.collectAsStateWithLifecycle()
    val elevation by vm.elevation.collectAsStateWithLifecycle()
    var fullMap by rememberSaveable { mutableStateOf(false) }
    val workout = w ?: return
    val units = profile.units
    val unit = Formatters.distanceUnit(units)
    val focus = LocalFocusManager.current

    var title by rememberSaveable { mutableStateOf("") }
    var notes by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(workout.id) {
        if (title.isEmpty()) title = workout.title
        if (notes.isEmpty()) notes = workout.notes.orEmpty()
    }
    val dirty = title.trim() != workout.title || notes.trim() != workout.notes.orEmpty()
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    var confirmLeave by rememberSaveable { mutableStateOf(false) }
    var menu by rememberSaveable { mutableStateOf(false) }

    // Never save silently on back: new workouts ask, edited ones ask.
    fun onBack() { if (vm.isNew || dirty) confirmLeave = true else onDone() }
    BackHandler(enabled = !fullMap) { onBack() }
    BackHandler(enabled = fullMap) { fullMap = false }

    GradientBackground(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = ::onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
                Column(Modifier.weight(1f)) {
                    Text(if (vm.isNew) "Workout complete" else workout.title, style = MaterialTheme.typography.titleLarge, maxLines = 1)
                    Text(Formatters.dateTime(workout.startTime), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Box {
                    IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, "More options") }
                    DropdownMenu(menu, { menu = false }, shape = RoundedCornerShape(Radius.md)) {
                        DropdownMenuItem(
                            text = { Text(if (vm.isNew) "Discard workout" else "Delete workout", color = MaterialTheme.colorScheme.error) },
                            leadingIcon = { Icon(Icons.Rounded.Delete, null, tint = MaterialTheme.colorScheme.error) },
                            onClick = { menu = false; confirmDelete = true },
                        )
                    }
                }
            }

            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = Spacing.gutter)) {
                if (segments.sumOf { it.size } >= 2) {
                    Box(
                        Modifier.fillMaxWidth().height(420.dp).glass(RoundedCornerShape(Radius.xl), elevation = 16.dp)
                            .padding(4.dp).clip(RoundedCornerShape(Radius.xl - 4.dp)),
                    ) {
                        // Static here (so the page scrolls); tap opens the full-screen interactive map.
                        RouteMap(
                            segments = segments, cameraMode = CameraMode.FIT_ROUTE, showEndpoints = true,
                            interactive = false,
                            modifier = Modifier.fillMaxSize(), attributionTop = 8.dp,
                        )
                        Box(
                            Modifier.matchParentSize().clickable(onClickLabel = "Open full-screen map") { fullMap = true },
                        )
                        Row(
                            Modifier.align(Alignment.BottomEnd).padding(12.dp)
                                .glass(CircleShape, strong = true, elevation = 0.dp).clip(CircleShape)
                                .clickable { fullMap = true }.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.Fullscreen, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Expand", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                    Spacer(Modifier.height(Spacing.cardGap))
                }

                // Hero
                GlassCard {
                    ValueWithUnit(Formatters.distanceValue(workout.distanceM, units), unit, MaterialTheme.typography.displayLarge, MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(16.dp))
                    // Pace values carry "min/km" — they get the wider 2-column rows.
                    StatGrid(
                        listOfNotNull(
                            Triple("Time", Formatters.duration(workout.movingTimeMs), null),
                            Triple("Avg speed", Formatters.speed(workout.avgPaceSecPerKm, units), Formatters.speedUnit(units)),
                            Triple("Avg pace", Formatters.pace(workout.avgPaceSecPerKm, units), Formatters.paceUnit(units)),
                            workout.bestPaceSecPerKm?.let { Triple("Fastest $unit", Formatters.pace(it, units), Formatters.paceUnit(units)) },
                        ),
                        columns = 2,
                    )
                    Spacer(Modifier.height(16.dp))
                    StatGrid(
                        listOfNotNull(
                            workout.steps.takeIf { it > 0 }?.let { Triple("Steps", Formatters.steps(it), null) },
                            workout.avgCadence?.takeIf { it > 0 }?.let { Triple("Cadence", "$it", "spm") },
                            workout.calories.takeIf { it > 0 }?.let { Triple("Calories", "$it", "kcal") },
                            workout.steps.takeIf { it > 0 && workout.distanceM > 0 }?.let {
                                Triple("Stride", String.format(Locale.getDefault(), "%.2f", workout.distanceM / it), "m")
                            },
                            workout.elevationGainM.takeIf { it >= 1 }?.let { Triple("Climb", Formatters.elevationValue(it, units), Formatters.elevationUnit(units)) },
                        ),
                    )
                }

                speed?.let { st ->
                    SectionLabel("Speed")
                    GlassCard { SpeedSection(st, units) }
                }

                // Saved totals (recorded live) win; older workouts fall back to the track's altitude.
                val recorded = workout.elevationGainM >= 1 || workout.elevationLossM >= 1
                val climb = if (recorded) workout.elevationGainM else elevation?.gainM ?: 0.0
                val descent = if (recorded) workout.elevationLossM else elevation?.lossM ?: 0.0
                if (elevation != null || recorded) {
                    SectionLabel("Elevation")
                    GlassCard { ElevationSection(elevation, climb, descent, units) }
                }

                if (splits.isNotEmpty()) {
                    SectionLabel("Splits")
                    GlassCard { SplitsTable(splits, units) }
                }

                SectionLabel("Details")
                PacelyTextField(
                    title, { title = it }, "Title", maxLength = 60,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Next),
                )
                Spacer(Modifier.height(16.dp))
                PacelyTextField(
                    notes, { notes = it }, "Notes", optional = true, singleLine = false, minLines = 3, maxLength = 500,
                    placeholder = "How did it feel?",
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
                )
                Spacer(Modifier.height(24.dp))
            }

            if (vm.isNew || dirty) {
                PrimaryButton(
                    if (vm.isNew) "Save workout" else "Save changes",
                    onClick = { focus.clearFocus(); vm.save(title, notes, onDone) },
                    loading = vm.saving,
                    modifier = Modifier.padding(horizontal = Spacing.gutter, vertical = 12.dp),
                )
            }
        }
    }

    AnimatedVisibility(fullMap, enter = fadeIn() + scaleIn(initialScale = 0.96f), exit = fadeOut()) {
        FullScreenMap(segments, workout, units, speed, onClose = { fullMap = false })
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(Radius.lg),
            title = { Text(if (vm.isNew) "Discard this workout?" else "Delete this workout?") },
            text = { Text(if (vm.isNew) "Your route and stats will not be saved." else "It will be removed from your history.") },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; if (vm.isNew) vm.discard(onDone) else vm.delete(onDone) }) {
                    Text(if (vm.isNew) "Discard" else "Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }
    if (confirmLeave) {
        AlertDialog(
            onDismissRequest = { confirmLeave = false },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(Radius.lg),
            title = { Text(if (vm.isNew) "Save this workout?" else "Save your changes?") },
            text = { Text(if (vm.isNew) "Keep it in your history, or discard it." else "You edited the title or notes.") },
            confirmButton = {
                TextButton(onClick = { confirmLeave = false; vm.save(title, notes, onDone) }) { Text("Save", color = Pacely.colors.accent) }
            },
            dismissButton = {
                TextButton(onClick = { confirmLeave = false; if (vm.isNew) vm.discard(onDone) else onDone() }) {
                    Text(if (vm.isNew) "Discard" else "Don't save", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
        )
    }
}

@Composable
private fun FullScreenMap(
    segments: List<List<GeoPoint>>,
    workout: WorkoutEntity,
    units: UnitSystem,
    speed: SpeedStats?,
    onClose: () -> Unit,
) {
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        RouteMap(
            segments = segments, cameraMode = CameraMode.FIT_ROUTE, showEndpoints = true,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 72.dp, bottom = 140.dp, start = 24.dp, end = 24.dp),
            attributionTop = 72.dp,
        )
        Box(
            Modifier.statusBarsPadding().padding(16.dp).size(48.dp)
                .glass(CircleShape, strong = true, elevation = 8.dp).clip(CircleShape)
                .clickable(onClickLabel = "Close map", onClick = onClose),
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Rounded.Close, "Close map") }
        Row(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().padding(16.dp)
                .glass(RoundedCornerShape(Radius.lg), strong = true, elevation = 8.dp)
                .padding(vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            StatTile("Distance", Formatters.distanceValue(workout.distanceM, units), unit = Formatters.distanceUnit(units), valueStyle = MaterialTheme.typography.titleLarge)
            StatTile("Time", Formatters.duration(workout.movingTimeMs), valueStyle = MaterialTheme.typography.titleLarge)
            StatTile("Avg pace", Formatters.pace(workout.avgPaceSecPerKm, units), unit = Formatters.paceUnit(units), valueStyle = MaterialTheme.typography.titleLarge)
            speed?.let {
                val v = if (units == UnitSystem.IMPERIAL) it.maxKmh / 1.609344 else it.maxKmh
                StatTile("Max speed", String.format(Locale.US, "%.1f", v), unit = if (units == UnitSystem.IMPERIAL) "mph" else "km/h", valueStyle = MaterialTheme.typography.titleLarge)
            }
        }
    }
}

/** 3-column grid that only shows metrics we actually have. */
@Composable
private fun StatGrid(items: List<Triple<String, String, String?>>, columns: Int = 3) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        items.chunked(columns).forEach { row ->
            Row(Modifier.fillMaxWidth()) {
                row.forEach { (label, value, unit) ->
                    StatTile(label, value, unit = unit, modifier = Modifier.weight(1f), valueStyle = MaterialTheme.typography.headlineSmall, align = Alignment.Start)
                }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun SplitsTable(splits: List<SplitEntity>, units: UnitSystem) {
    val fastest = splits.minOf { it.paceSecPerKm }
    val slowest = splits.maxOf { it.paceSecPerKm }
    Column {
        Row {
            Text(if (units == UnitSystem.IMPERIAL) "MI" else "KM", style = MaterialTheme.typography.labelSmall, color = Pacely.colors.textTertiary, modifier = Modifier.width(40.dp))
            Text("PACE", style = MaterialTheme.typography.labelSmall, color = Pacely.colors.textTertiary, modifier = Modifier.width(72.dp))
        }
        Spacer(Modifier.height(8.dp))
        splits.forEach { s ->
            val best = s.paceSecPerKm == fastest
            Row(Modifier.padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("${s.splitIndex}", style = PacelyType.numericBody, modifier = Modifier.width(40.dp))
                // Split pace is stored per split-unit already, so show it raw.
                Text(Formatters.pace(s.paceSecPerKm), style = PacelyType.numericBody, modifier = Modifier.width(72.dp))
                val frac = if (slowest == fastest) 1f else (1f - ((s.paceSecPerKm - fastest) / (slowest - fastest)).toFloat() * 0.6f)
                Box(Modifier.weight(1f).height(10.dp).clip(CircleShape).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f))) {
                    Box(
                        Modifier.fillMaxWidth(frac).height(10.dp).clip(CircleShape)
                            .background(if (best) androidx.compose.ui.graphics.SolidColor(Pacely.colors.success) else PacelyColors.CtaGradient),
                    )
                }
                if (best) {
                    Spacer(Modifier.width(8.dp))
                    Box(Modifier.size(6.dp).clip(CircleShape).background(Pacely.colors.success))
                }
            }
        }
    }
}
