package com.pacely.app.feature.history

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsRun
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.width
import kotlinx.coroutines.flow.map
import com.pacely.app.core.designsystem.ThemeToggleButton
import com.pacely.app.core.designsystem.ProfileButton
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.pacely.app.core.designsystem.EmptyState
import com.pacely.app.core.designsystem.GlassCard
import com.pacely.app.core.designsystem.GlassChip
import com.pacely.app.core.designsystem.Pacely
import com.pacely.app.core.designsystem.PacelyColors
import com.pacely.app.core.designsystem.Radius
import com.pacely.app.core.designsystem.RouteThumbnail
import com.pacely.app.core.designsystem.SectionLabel
import com.pacely.app.core.designsystem.Spacing
import com.pacely.app.core.designsystem.ValueWithUnit
import com.pacely.app.core.designsystem.bottomNavClearance
import com.pacely.app.core.designsystem.StatTile
import com.pacely.app.core.util.Formatters
import com.pacely.app.data.db.WorkoutSummary
import com.pacely.app.data.prefs.UserPreferencesRepository
import com.pacely.app.data.repository.WorkoutRepository
import com.pacely.app.domain.model.ActivityType
import com.pacely.app.domain.model.GeoPoint
import com.pacely.app.domain.model.UnitSystem
import com.pacely.app.domain.tracking.PolylineCodec
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Row model with the route pre-decoded (never decode polylines during composition). */
@Immutable
data class WorkoutCard(val w: WorkoutSummary, val route: List<List<GeoPoint>>)

@Immutable
data class MonthGroup(val label: String, val totalDistanceM: Double, val totalTimeMs: Long, val items: List<WorkoutCard>)

@Immutable
data class HistoryUiState(
    val groups: List<MonthGroup> = emptyList(),
    val filter: ActivityType? = null,
    val units: UnitSystem = UnitSystem.METRIC,
    val loaded: Boolean = false,
)

@HiltViewModel
class HistoryViewModel @Inject constructor(
    private val repo: WorkoutRepository,
    prefs: UserPreferencesRepository,
) : ViewModel() {
    private val filter = MutableStateFlow<ActivityType?>(null)

    // Decode each polyline once per list emission, off the main thread.
    private val cards = repo.observeCompleted()
        .map { list -> list.map { WorkoutCard(it, PolylineCodec.decodeSegments(it.polyline)) } }
        .flowOn(Dispatchers.Default)

    val state: StateFlow<HistoryUiState> = combine(cards, filter, prefs.profile) { all, f, p ->
        val list = if (f == null) all else all.filter { it.w.type == f }
        HistoryUiState(
            groups = list.groupBy { Formatters.monthYear(it.w.startTime) }.map { (label, items) ->
                MonthGroup(label, items.sumOf { it.w.distanceM }, items.sumOf { it.w.movingTimeMs }, items)
            },
            filter = f,
            units = p.units,
            loaded = true,
        )
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HistoryUiState())

    fun setFilter(f: ActivityType?) { filter.value = f }
    val profileName: StateFlow<String> = prefs.profile.map { it.name }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), "")

    fun delete(id: Long) = viewModelScope.launch { repo.delete(id) }
}

@Composable
fun HistoryScreen(
    onOpenWorkout: (Long) -> Unit,
    onStartWorkout: () -> Unit,
    onOpenProfile: () -> Unit = {},
    vm: HistoryViewModel = hiltViewModel(),
) {
    val s by vm.state.collectAsStateWithLifecycle()
    val name by vm.profileName.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    // Workout waiting for "Delete?" confirmation.
    var pending by remember { mutableStateOf<WorkoutCard?>(null) }
    val unit = Formatters.distanceUnit(s.units)

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = Spacing.gutter, end = Spacing.gutter, bottom = bottomNavClearance()),
        ) {
            item(key = "header") {
                Column(Modifier.statusBarsPadding().padding(top = 16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("History", style = MaterialTheme.typography.headlineLarge, modifier = Modifier.weight(1f))
                        ThemeToggleButton()
                        Spacer(Modifier.width(10.dp))
                        ProfileButton(name, onOpenProfile)
                    }
                    Spacer(Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GlassChip("All", s.filter == null, { vm.setFilter(null) })
                        GlassChip("Runs", s.filter == ActivityType.RUN, { vm.setFilter(ActivityType.RUN) })
                        GlassChip("Walks", s.filter == ActivityType.WALK, { vm.setFilter(ActivityType.WALK) })
                    }
                }
            }

            if (s.loaded && s.groups.isEmpty()) {
                item(key = "empty") {
                    EmptyState(
                        Icons.AutoMirrored.Rounded.DirectionsRun,
                        if (s.filter == null) "No workouts yet" else "Nothing here yet",
                        "Your runs and walks will appear here with maps, pace and splits.",
                        actionLabel = "Start your first workout",
                        onAction = onStartWorkout,
                        modifier = Modifier.padding(top = 56.dp),
                    )
                }
            }

            s.groups.forEachIndexed { gi, g ->
                item(key = "h-${g.label}") {
                    if (gi == 0) {
                        Spacer(Modifier.height(20.dp))
                        MonthSummary(g, s.units)
                    } else {
                        SectionLabel(
                            g.label,
                            trailing = {
                                Text(
                                    "${Formatters.distanceValue(g.totalDistanceM, s.units)} $unit · ${g.items.size}",
                                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            },
                        )
                    }
                    if (gi == 0) Spacer(Modifier.height(Spacing.cardGap))
                }
                items(g.items, key = { it.w.id }) { card ->
                    val dismiss = rememberSwipeToDismissBoxState()
                    SwipeToDismissBox(
                        state = dismiss,
                        enableDismissFromStartToEnd = false,
                        onDismiss = { value ->
                            if (value == SwipeToDismissBoxValue.EndToStart) {
                                // Snap the card back first: Lazy lists remember swipe state per key, so a
                                // card restored by Undo would otherwise come back still swiped off-screen.
                                scope.launch { dismiss.reset() }
                                pending = card
                            }
                        },
                        backgroundContent = {
                            // Glass cards are translucent — only paint the delete layer while swiping.
                            if (dismiss.dismissDirection == SwipeToDismissBoxValue.EndToStart) Box(
                                Modifier.fillMaxSize().padding(vertical = 6.dp).clip(RoundedCornerShape(Radius.lg))
                                    .background(MaterialTheme.colorScheme.error).padding(horizontal = 24.dp),
                                contentAlignment = Alignment.CenterEnd,
                            ) { Icon(Icons.Rounded.Delete, "Delete", tint = MaterialTheme.colorScheme.onError) }
                        },
                        modifier = Modifier.animateItem(),
                    ) {
                        WorkoutRow(card, s.units) { onOpenWorkout(card.w.id) }
                    }
                }
            }
        }
    }

    pending?.let { card ->
        AlertDialog(
            onDismissRequest = { pending = null },
            icon = { Icon(Icons.Rounded.Delete, null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("Delete this workout?") },
            text = {
                Text(
                    "${card.w.title} · ${Formatters.distanceValue(card.w.distanceM, s.units)} $unit on ${Formatters.dateTime(card.w.startTime)}. " +
                        "You can undo this for a few seconds.",
                )
            },
            confirmButton = {
                TextButton(onClick = { vm.delete(card.w.id); pending = null }) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { pending = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun MonthSummary(g: MonthGroup, units: UnitSystem) {
    GlassCard {
        Text(g.label.uppercase(), style = MaterialTheme.typography.labelSmall, color = Pacely.colors.textTertiary)
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth()) {
            StatTile("Distance", Formatters.distanceValue(g.totalDistanceM, units), unit = Formatters.distanceUnit(units), modifier = Modifier.weight(1f), align = Alignment.Start, valueStyle = MaterialTheme.typography.headlineLarge)
            StatTile("Time", Formatters.duration(g.totalTimeMs), modifier = Modifier.weight(1f), align = Alignment.Start, valueStyle = MaterialTheme.typography.headlineLarge)
            StatTile("Workouts", "${g.items.size}", modifier = Modifier.weight(0.8f), align = Alignment.Start, valueStyle = MaterialTheme.typography.headlineLarge)
        }
    }
}

@Composable
private fun WorkoutRow(card: WorkoutCard, units: UnitSystem, onClick: () -> Unit) {
    val w = card.w
    val run = w.type == ActivityType.RUN
    GlassCard(Modifier.padding(vertical = 6.dp), onClick = onClick, padding = 14.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RouteThumbnail(card.route, Modifier.size(72.dp))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(22.dp).clip(CircleShape).background((if (run) Pacely.colors.data.energy else Pacely.colors.data.distance).copy(alpha = if (Pacely.colors.dark) 0.20f else 0.14f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            if (run) Icons.AutoMirrored.Rounded.DirectionsRun else Icons.AutoMirrored.Rounded.DirectionsWalk, null,
                            tint = if (run) Pacely.colors.data.energy else Pacely.colors.data.distance, modifier = Modifier.size(14.dp),
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(w.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(2.dp))
                Text(Formatters.relativeDay(w.startTime), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    MiniStat(Formatters.distanceValue(w.distanceM, units), Formatters.distanceUnit(units))
                    MiniStat(Formatters.duration(w.movingTimeMs), null)
                    MiniStat(Formatters.pace(w.avgPaceSecPerKm, units), Formatters.paceUnit(units))
                }
            }
        }
    }
}

@Composable
private fun MiniStat(value: String, unit: String?) {
    ValueWithUnit(value, unit, MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum, lnum"))
}
