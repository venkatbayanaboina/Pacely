package com.pacely.app.feature.record

import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.ui.draw.alpha
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.material.icons.rounded.PauseCircle
import androidx.compose.runtime.saveable.rememberSaveable

import androidx.compose.material.icons.rounded.Settings

import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import com.pacely.app.core.designsystem.IconTile
import com.pacely.app.core.permissions.BatteryOptimization
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material3.TextButton
import androidx.compose.material.icons.rounded.BatteryChargingFull
import android.app.Activity
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GpsOff
import androidx.compose.material.icons.rounded.LocationOff
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pacely.app.core.designsystem.GpsPill
import com.pacely.app.core.designsystem.GradientBackground
import com.pacely.app.core.designsystem.HoldToStopButton
import com.pacely.app.core.designsystem.Motion
import com.pacely.app.core.designsystem.Pacely
import com.pacely.app.core.designsystem.PacelyColors
import com.pacely.app.core.designsystem.PacelyType
import com.pacely.app.core.designsystem.Radius
import com.pacely.app.core.designsystem.RoundActionButton
import com.pacely.app.core.designsystem.SegmentedToggle
import com.pacely.app.core.designsystem.StatTile
import com.pacely.app.core.designsystem.glass
import com.pacely.app.core.designsystem.bottomNavClearance
import com.pacely.app.core.permissions.AppPermissions
import com.pacely.app.core.permissions.LocationSettings
import com.pacely.app.core.permissions.rememberLocationEnabler
import com.pacely.app.core.permissions.rememberLocationOn
import androidx.lifecycle.withResumed
import com.pacely.app.core.util.Formatters
import com.pacely.app.domain.model.ActivityType
import com.pacely.app.domain.model.GpsMode
import com.pacely.app.domain.model.TrackingStatus
import com.pacely.app.domain.model.UnitSystem
import com.pacely.app.feature.map.CameraMode
import com.pacely.app.feature.map.RouteMap

@Composable
fun RecordScreen(
    onFinished: (Long) -> Unit,
    onImmersiveChange: (Boolean) -> Unit = {},
    onOpenSettings: () -> Unit = {},
    vm: RecordViewModel = hiltViewModel(),
) {
    val stats by vm.stats.collectAsStateWithLifecycle()
    val countdown by vm.countdown.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) { vm.finished.collect { onFinished(it) } }

    val phase = when {
        countdown != null -> 1
        stats.status == TrackingStatus.IDLE -> 0
        else -> 2
    }
    // Countdown + live run are full-screen: tell the host to hide the nav bar.
    LaunchedEffect(phase) { onImmersiveChange(phase != 0) }
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { onImmersiveChange(false) } }
    AnimatedContent(
        phase,
        transitionSpec = { fadeIn(tween(Motion.STANDARD)) togetherWith fadeOut(tween(Motion.FAST)) },
        label = "record",
    ) { p ->
        when (p) {
            0 -> PreRun(vm)
            1 -> Countdown(countdown ?: 1, onSkip = vm::startNow)
            else -> LiveRun(vm, onOpenSettings)
        }
    }
}

// ─────────────────────────────────────────── pre-run ───────────────────────────────────────────

@Composable
private fun PreRun(vm: RecordViewModel) {
    val context = LocalContext.current
    val type by vm.type.collectAsStateWithLifecycle()
    val preview by vm.preview.collectAsStateWithLifecycle()
    var hasLocation by remember { mutableStateOf(AppPermissions.hasLocation(context)) }
    val locationOn by rememberLocationOn()
    val locationOff = hasLocation && !locationOn
    val enabler = rememberLocationEnabler()
    val profile by vm.profile.collectAsStateWithLifecycle()
    var batteryExempt by remember { mutableStateOf(true) }

    // Each visit to this screen: ask for missing permissions once, then (if phone location is
    // off) show the system "Turn on location?" dialog once. Start asks again.
    var askedPermissions by remember { mutableStateOf(false) }
    var askedLocationOn by remember { mutableStateOf(false) }
    fun askLocationOn() {
        if (hasLocation && !LocationSettings.isOn(context) && !askedLocationOn) {
            askedLocationOn = true
            enabler.request()
        }
    }

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        hasLocation = AppPermissions.hasLocation(context)
        vm.startPreview()
        askLocationOn()
    }
    LifecycleResumeEffect(Unit) {
        batteryExempt = BatteryOptimization.isExempt(context)
        hasLocation = AppPermissions.hasLocation(context)
        val needed = buildList {
            if (!AppPermissions.hasLocation(context)) addAll(AppPermissions.location)
            if (!AppPermissions.hasActivity(context)) AppPermissions.activity?.let(::add)
            if (!AppPermissions.hasNotifications(context)) AppPermissions.notifications?.let(::add)
        }
        if (needed.isNotEmpty() && !askedPermissions) {
            askedPermissions = true
            permLauncher.launch(needed.toTypedArray())
        } else {
            vm.startPreview()
            askLocationOn()
        }
        onPauseOrDispose { vm.stopPreview() }
    }
    // Location switched on (dialog or quick settings): make sure the GPS preview is listening.
    LaunchedEffect(locationOn) { if (locationOn) vm.startPreview() }

    val start = {
        if (hasLocation && !LocationSettings.isOn(context)) {
            // Ask first; start either way (declining = a steps-only workout, e.g. on a treadmill).
            enabler.request { vm.startCountdown() }
        } else {
            vm.startCountdown()
        }
    }

    Box(Modifier.fillMaxSize()) {
        RouteMap(
            segments = emptyList(),
            currentLocation = preview?.point,
            cameraMode = CameraMode.FOLLOW,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 380.dp),
            attributionTop = 72.dp,
        )
        // Soft top scrim keeps the status bar legible on any map.
        Box(
            Modifier.fillMaxWidth().height(120.dp)
                .background(Brush.verticalGradient(listOf(Pacely.colors.bgTop.copy(alpha = 0.85f), Color.Transparent))),
        )
        GpsPill(
            mode = when {
                !hasLocation -> GpsMode.STEPS_ONLY
                preview == null -> GpsMode.SEARCHING
                else -> GpsMode.GOOD
            },
            accuracyM = preview?.accuracyM,
            locationOff = locationOff,
            modifier = Modifier.statusBarsPadding().padding(16.dp).align(Alignment.TopStart),
        )
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, bottom = bottomNavClearance()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
        AnimatedVisibility(
            visible = locationOff,
            enter = fadeIn(tween(Motion.STANDARD)) + expandVertically(tween(Motion.STANDARD)),
            exit = fadeOut(tween(Motion.FAST)) + shrinkVertically(tween(Motion.STANDARD)),
        ) {
            PromptCard(
                icon = Icons.Rounded.LocationOff,
                tint = PacelyColors.Tile.Red,
                title = "Location is off",
                body = "Turn it on to map your route and measure distance with GPS. Without it, distance comes from your steps.",
                actionLabel = "Turn on",
                onAction = { enabler.request() },
            )
        }
        // One prompt at a time: location first.
        AnimatedVisibility(
            visible = !locationOff && !batteryExempt && !profile.batteryPromptDismissed,
            enter = fadeIn(tween(Motion.STANDARD)) + expandVertically(tween(Motion.STANDARD)),
            exit = fadeOut(tween(Motion.FAST)) + shrinkVertically(tween(Motion.STANDARD)),
        ) {
            PromptCard(
                icon = Icons.Rounded.BatteryChargingFull,
                tint = PacelyColors.Tile.Amber,
                title = "Keep workouts running",
                body = "Some phones stop apps in the background to save battery. Allow Pacely so long runs aren't cut short.",
                actionLabel = "Allow",
                onAction = { BatteryOptimization.request(context) },
                dismissLabel = "Not now",
                onDismiss = vm::dismissBatteryPrompt,
            )
        }
        // Frosted sheet (tint-only: a GL map can't be backdrop-blurred).
        Column(
            Modifier
                .fillMaxWidth()
                .glass(RoundedCornerShape(Radius.xl), strong = true, elevation = 20.dp)
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            SegmentedToggle(
                listOf(ActivityType.RUN, ActivityType.WALK), type, vm::setType,
                label = { if (it == ActivityType.RUN) "Run" else "Walk" },
            )
            Spacer(Modifier.height(8.dp))
            RoundActionButton(
                Icons.Rounded.PlayArrow, "Start ${type.name.lowercase()}", start,
                size = 96.dp, pulsing = preview != null,
            )
            Text(
                when {
                    !hasLocation -> "No location permission — distance will come from steps"
                    locationOff -> "Location is off — distance will come from steps"
                    preview == null -> "Finding GPS… you can start anyway"
                    else -> "Ready when you are"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        }
    }
}

/** Frosted prompt above the start sheet (tint-only: it sits over the map). */
@Composable
private fun PromptCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    title: String,
    body: String,
    actionLabel: String,
    onAction: () -> Unit,
    dismissLabel: String? = null,
    onDismiss: (() -> Unit)? = null,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .glass(RoundedCornerShape(Radius.lg), strong = true, elevation = 12.dp)
            .padding(start = 16.dp, top = 14.dp, bottom = 10.dp, end = 8.dp),
        verticalAlignment = Alignment.Top,
    ) {
        IconTile(icon, tint = tint, size = 40.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = onAction) { Text(actionLabel, fontWeight = FontWeight.SemiBold, color = Pacely.colors.accent) }
                if (dismissLabel != null && onDismiss != null) {
                    TextButton(onClick = onDismiss) {
                        Text(dismissLabel, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun Countdown(value: Int, onSkip: () -> Unit) {
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(value) { haptics.performHapticFeedback(HapticFeedbackType.LongPress) }
    Box(
        Modifier.fillMaxSize().background(PacelyColors.CtaGradient)
            .clickable(remember { MutableInteractionSource() }, null, onClick = onSkip),
        contentAlignment = Alignment.Center,
    ) {
        AnimatedContent(
            value,
            transitionSpec = {
                (scaleIn(tween(Motion.EMPHASIZED, easing = Motion.EmphasizedDecelerate), initialScale = 1.6f) + fadeIn(tween(Motion.STANDARD))) togetherWith
                    (scaleOut(tween(Motion.STANDARD), targetScale = 0.6f) + fadeOut(tween(Motion.FAST)))
            },
            label = "countdown",
        ) { Text("$it", style = PacelyType.countdown, color = Color.White) }
        Text(
            "TAP TO START NOW",
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.85f),
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(40.dp),
        )
    }
}

// ───────────────────────────────────────────── live ─────────────────────────────────────────────

@Composable
private fun LiveRun(vm: RecordViewModel, onOpenSettings: () -> Unit) {
    val stats by vm.stats.collectAsStateWithLifecycle()
    val profile by vm.profile.collectAsStateWithLifecycle()
    val locked by vm.locked.collectAsStateWithLifecycle()
    val pager = rememberPagerState { 2 }
    val units = profile.units
    val paused = stats.status == TrackingStatus.PAUSED
    val context = LocalContext.current
    var stepsNote by remember { mutableStateOf<String?>(null) }
    var hasLocationPerm by remember { mutableStateOf(AppPermissions.hasLocation(context)) }
    LifecycleResumeEffect(Unit) {
        stepsNote = vm.stepsUnavailableReason()
        hasLocationPerm = AppPermissions.hasLocation(context)
        onPauseOrDispose { }
    }

    // Phone location switched off mid-workout: ask once to turn it back on (only while Pacely
    // is in front and the screen isn't locked), and keep a banner with a "Turn on" button.
    val locationOn by rememberLocationOn()
    val locationOff = hasLocationPerm && !locationOn
    val enabler = rememberLocationEnabler()
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    var promptedOff by remember { mutableStateOf(false) }
    LaunchedEffect(locationOff) { if (!locationOff) promptedOff = false }
    LaunchedEffect(locationOff, locked) {
        if (locationOff && !locked && !promptedOff) {
            lifecycle.withResumed {
                promptedOff = true
                enabler.request()
            }
        }
    }

    var showSettings by rememberSaveable { mutableStateOf(false) }

    KeepScreenOn(profile.keepScreenOn)
    BackHandler(enabled = true) { /* stay on the live screen; Finish ends the workout */ }

    // Screen may stay on for a whole workout: no drift, so it doesn't redraw for nothing.
    GradientBackground(Modifier.fillMaxSize(), drift = false) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                StatusChip(stats.activityType, paused, stats.autoPaused)
                Spacer(Modifier.width(8.dp))
                GpsPill(stats.gpsMode, stats.gpsAccuracyM, locationOff = locationOff)
                Spacer(Modifier.weight(1f))
                AnimatedVisibility(!locked, enter = fadeIn(), exit = fadeOut()) {
                    Box(
                        Modifier.padding(end = 8.dp).size(44.dp).glass(CircleShape, elevation = 0.dp).clip(CircleShape)
                            .clickable { showSettings = true }
                            .semantics { contentDescription = "Workout settings" },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Settings, null, tint = MaterialTheme.colorScheme.onSurface)
                    }
                }
                Box(
                    Modifier.size(44.dp).glass(CircleShape, elevation = 0.dp).clip(CircleShape)
                        .clickable { vm.toggleLock() }
                        .semantics { contentDescription = if (locked) "Screen locked" else "Lock screen" },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        if (locked) Icons.Rounded.Lock else Icons.Rounded.LockOpen, null,
                        tint = if (locked) Pacely.colors.accent else MaterialTheme.colorScheme.onSurface,
                    )
                }
            }

            AnimatedVisibility(locationOff, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                val error = MaterialTheme.colorScheme.error
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).clip(RoundedCornerShape(Radius.md))
                        .background(error.copy(alpha = if (Pacely.colors.dark) 0.18f else 0.12f))
                        .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.LocationOff, null, tint = error, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "Location is off — distance comes from your steps",
                        style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f).padding(vertical = 8.dp),
                    )
                    if (!locked) {
                        TextButton(onClick = { enabler.request() }) {
                            Text("Turn on", fontWeight = FontWeight.SemiBold, color = Pacely.colors.accent)
                        }
                    }
                }
            }

            AnimatedVisibility(!locationOff && stats.gpsMode == GpsMode.STEPS_ONLY && !paused, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).clip(RoundedCornerShape(Radius.md))
                        .background(Pacely.colors.warning.copy(alpha = 0.16f)).padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.GpsOff, null, tint = Pacely.colors.warning, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("GPS lost — measuring distance from your steps", style = MaterialTheme.typography.bodySmall)
                }
            }

            AnimatedVisibility(stats.autoPaused && !paused, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).clip(RoundedCornerShape(Radius.md))
                        .background(Pacely.colors.warning.copy(alpha = 0.16f)).padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.PauseCircle, null, tint = Pacely.colors.warning, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Auto-paused — starts again when you move", style = MaterialTheme.typography.bodySmall)
                }
            }

            // Swiping only works on the stats page: on the map, every pinch and pan goes to the map
            // (settledPage, so a swipe in progress isn't cut off halfway).
            HorizontalPager(
                pager, Modifier.weight(1f),
                userScrollEnabled = !locked && pager.settledPage == 0,
                beyondViewportPageCount = 1, // keep the MapView alive — no re-inflate on swipe
            ) { page ->
                if (page == 0) LiveStatsPage(stats, units, stepsNote) else LiveMapPage(vm, stats, units)
            }
            val scope = rememberCoroutineScope()
            SegmentedToggle(
                listOf(0, 1), pager.targetPage,
                onSelect = { page -> if (!locked) scope.launch { pager.animateScrollToPage(page) } },
                label = { if (it == 0) "Stats" else "Map" },
                modifier = Modifier.align(Alignment.CenterHorizontally).padding(vertical = 10.dp).width(200.dp)
                    .alpha(if (locked) 0.5f else 1f),
                height = 36.dp,
            )

            // Control dock
            Box(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 12.dp)
                    .glass(RoundedCornerShape(Radius.xl), elevation = 12.dp)
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                AnimatedContent(
                    when { locked -> 0; !paused -> 1; else -> 2 },
                    transitionSpec = { fadeIn(tween(Motion.STANDARD)) togetherWith fadeOut(tween(Motion.FAST)) },
                    label = "controls",
                ) { mode ->
                    when (mode) {
                        0 -> UnlockPill(onUnlock = vm::toggleLock)
                        1 -> RoundActionButton(Icons.Rounded.Pause, "Pause", vm::pause, size = 80.dp, gradient = false)
                        else -> Row(horizontalArrangement = Arrangement.spacedBy(36.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                RoundActionButton(Icons.Rounded.PlayArrow, "Resume", vm::resume, size = 80.dp)
                                Text("RESUME", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            HoldToStopButton(Icons.Rounded.Stop, "HOLD TO FINISH", onConfirmed = vm::stop, size = 80.dp)
                        }
                    }
                }
            }
        }
    }

    if (showSettings && !locked) {
        LiveSettingsSheet(
            profile = profile,
            onUnits = vm::setUnits,
            onTheme = vm::setThemeMode,
            onGlass = vm::setGlass,
            onKeepScreenOn = vm::setKeepScreenOn,
            onAutoPause = vm::setAutoPause,
            onOpenAllSettings = { showSettings = false; onOpenSettings() },
            onDismiss = { showSettings = false },
        )
    }
}

@Composable
private fun StatusChip(type: ActivityType, paused: Boolean, autoPaused: Boolean = false) {
    val color = if (paused || autoPaused) Pacely.colors.warning else Pacely.colors.accent
    Row(
        Modifier.clip(CircleShape).background(color.copy(alpha = 0.16f)).padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(6.dp))
        Text(
            (if (type == ActivityType.RUN) "RUN" else "WALK") + when {
                paused -> " · PAUSED"
                autoPaused -> " · AUTO-PAUSED"
                else -> ""
            },
            style = MaterialTheme.typography.labelSmall, color = color,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun UnlockPill(onUnlock: () -> Unit) {
    val haptics = LocalHapticFeedback.current
    Row(
        Modifier.padding(vertical = 8.dp).height(64.dp).clip(CircleShape)
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f))
            .combinedClickable(
                onClick = { haptics.performHapticFeedback(HapticFeedbackType.Reject) },
                onLongClick = { haptics.performHapticFeedback(HapticFeedbackType.LongPress); onUnlock() },
            )
            .padding(horizontal = 24.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Lock, null, tint = Pacely.colors.accent)
        Spacer(Modifier.width(10.dp))
        Text("Locked · press and hold to unlock", style = MaterialTheme.typography.labelLarge)
    }
}

/** Solid (no glass) — must stay readable in direct sunlight. */
@Composable
private fun LiveStatsPage(s: LiveStats, units: UnitSystem, stepsNote: String?) {
    Column(Modifier.fillMaxSize().padding(horizontal = 24.dp), verticalArrangement = Arrangement.Center) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(Formatters.distanceValue(s.distanceM, units), style = PacelyType.metricHero, color = MaterialTheme.colorScheme.onSurface)
            Text(
                if (units == UnitSystem.IMPERIAL) "MILES" else "KILOMETRES",
                style = MaterialTheme.typography.labelSmall, color = Pacely.colors.textTertiary,
            )
        }
        Spacer(Modifier.height(36.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            StatTile("Time", Formatters.duration(s.movingTimeMs), valueStyle = MaterialTheme.typography.headlineLarge)
            StatTile("Pace", Formatters.pace(s.paceSecPerKm, units), unit = Formatters.paceUnit(units), valueStyle = MaterialTheme.typography.headlineLarge)
            StatTile("Speed", Formatters.speed(s.paceSecPerKm, units), unit = Formatters.speedUnit(units), valueStyle = MaterialTheme.typography.headlineLarge)
        }
        Spacer(Modifier.height(28.dp))
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.lg))
                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.04f)).padding(vertical = 18.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            StatTile("Steps", if (stepsNote != null) "—" else Formatters.steps(s.steps), valueStyle = MaterialTheme.typography.headlineMedium)
            StatTile("Cadence", if (stepsNote != null) "—" else "${s.cadenceSpm}", unit = if (stepsNote != null) null else "spm", valueStyle = MaterialTheme.typography.headlineMedium)
            StatTile("Calories", "${s.calories}", unit = "kcal", valueStyle = MaterialTheme.typography.headlineMedium)
        }
        if (s.elevationGainM >= 1) {
            Spacer(Modifier.height(12.dp))
            Text(
                "↗ ${Formatters.elevationValue(s.elevationGainM, units)} ${Formatters.elevationUnit(units)} climbed",
                style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth(), textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }
        if (stepsNote != null) {
            Spacer(Modifier.height(10.dp))
            Text(
                stepsNote, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth(), textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }
    }
}

@Composable
private fun LiveMapPage(vm: RecordViewModel, s: LiveStats, units: UnitSystem) {
    val route by vm.route.collectAsStateWithLifecycle()
    Box(Modifier.fillMaxSize().padding(horizontal = 16.dp).clip(RoundedCornerShape(Radius.xl))) {
        RouteMap(
            segments = route.segments,
            routeKey = route.version,
            currentLocation = route.last,
            cameraMode = CameraMode.FOLLOW,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 96.dp),
            attributionTop = 8.dp,
        )
        Row(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(12.dp)
                .glass(RoundedCornerShape(Radius.lg), strong = true, elevation = 8.dp)
                .padding(vertical = 14.dp, horizontal = 8.dp)
                .height(IntrinsicSize.Min),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MapStat("Distance", Formatters.distanceValue(s.distanceM, units), Formatters.distanceUnit(units), Modifier.weight(1f))
            MapStatDivider()
            MapStat("Time", Formatters.duration(s.movingTimeMs), null, Modifier.weight(1f))
            MapStatDivider()
            MapStat("Pace", Formatters.pace(s.paceSecPerKm, units), Formatters.paceUnit(units), Modifier.weight(1f))
        }
    }
}

/** One stat in the map's bottom bar: the number on its own line, label and unit small below. */
@Composable
private fun MapStat(label: String, value: String, unit: String?, modifier: Modifier = Modifier) {
    Column(
        modifier.semantics(mergeDescendants = true) { contentDescription = "$label $value ${unit.orEmpty()}" },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            value, style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.onSurface, maxLines = 1,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            if (unit != null) "${label.uppercase()} · $unit" else label.uppercase(),
            style = MaterialTheme.typography.labelSmall, color = Pacely.colors.textTertiary, maxLines = 1,
        )
    }
}

@Composable
private fun MapStatDivider() {
    Box(Modifier.fillMaxHeight(0.7f).width(1.dp).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)))
}

@Composable
private fun KeepScreenOn(enabled: Boolean) {
    val activity = LocalContext.current as? Activity ?: return
    DisposableEffect(enabled) {
        if (enabled) activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { activity.window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }
}
