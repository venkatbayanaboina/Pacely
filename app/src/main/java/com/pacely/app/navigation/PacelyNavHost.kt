package com.pacely.app.navigation

import com.pacely.app.core.designsystem.Pacely
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animate
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.pacely.app.core.designsystem.GradientBackground
import com.pacely.app.core.designsystem.LocalHazeState
import com.pacely.app.core.designsystem.LocalThemeToggle
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import kotlinx.coroutines.flow.collectLatest
import com.pacely.app.core.designsystem.Motion
import com.pacely.app.core.designsystem.PacelyColors
import com.pacely.app.core.designsystem.glass
import com.pacely.app.core.designsystem.pressScale
import com.pacely.app.feature.history.HistoryScreen
import com.pacely.app.feature.home.HomeScreen
import com.pacely.app.feature.profile.ProfileScreen
import com.pacely.app.feature.record.RecordScreen
import com.pacely.app.feature.summary.SummaryScreen
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState

object Routes {
    const val HOME = "home"
    const val RECORD = "record"
    const val HISTORY = "history"
    const val PROFILE = "profile"
    const val SUMMARY = "summary/{id}?isNew={isNew}"
    fun summary(id: Long, isNew: Boolean = false) = "summary/$id?isNew=$isNew"
}

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab(Routes.HOME, "Home", Icons.Rounded.Home),
    Tab(Routes.HISTORY, "History", Icons.Rounded.History),
)
private val tabRoutes = setOf(Routes.HOME, Routes.RECORD, Routes.HISTORY)

@Composable
fun PacelyNavHost(
    workoutLive: Boolean = false,
    consumeLiveRedirect: () -> Boolean = { false },
    /** Called when the first screen can be shown (lets the splash screen go). */
    onContentReady: () -> Unit = {},
    nav: NavHostController = rememberNavController(),
    chrome: AppChromeViewModel = hiltViewModel(),
) {
    val snackbar = remember { SnackbarHostState() }
    // One "Undo" for every delete, wherever it happened (History swipe or the workout page).
    LaunchedEffect(Unit) {
        chrome.deleted.collectLatest { id ->
            snackbar.currentSnackbarData?.dismiss()
            val r = snackbar.showSnackbar("Workout deleted", "Undo", withDismissAction = true, duration = SnackbarDuration.Long)
            if (r == SnackbarResult.ActionPerformed) chrome.undoDelete(id)
        }
    }
    val backStack by nav.currentBackStackEntryAsState()
    val current = backStack?.destination?.route
    var recordImmersive by remember { mutableStateOf(false) }
    val showBar = current in tabRoutes && !(current == Routes.RECORD && (workoutLive || recordImmersive))
    val haze = rememberHazeState()
    // Background parallax: any scrolling screen reports its scroll through nested scroll.
    val bgScroll = remember { mutableFloatStateOf(0f) }
    val scrollLink = remember {
        object : NestedScrollConnection {
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                bgScroll.floatValue = (bgScroll.floatValue + consumed.y).coerceIn(-2000f, 0f)
                return Offset.Zero
            }
        }
    }
    // New screen → glide the background back to its resting place.
    LaunchedEffect(current) {
        if (bgScroll.floatValue != 0f) animate(bgScroll.floatValue, 0f, animationSpec = tween(Motion.EMPHASIZED)) { v, _ -> bgScroll.floatValue = v }
    }
    // Workout in progress at launch / notification tap → show it.
    LaunchedEffect(workoutLive, current) {
        if (workoutLive && current != null && consumeLiveRedirect() && current != Routes.RECORD && current != Routes.SUMMARY) {
            nav.navigate(Routes.RECORD) {
                popUpTo(Routes.HOME)
                launchSingleTop = true
            }
        }
    }
    // Only Home makes the splash wait (for its real numbers). Any other first screen, like one
    // restored after Android closed the app or Record for a workout in progress, shows at once.
    LaunchedEffect(current) {
        if (current != null && current != Routes.HOME) onContentReady()
    }

    CompositionLocalProvider(LocalHazeState provides haze, LocalThemeToggle provides { chrome.setDark(it) }) {
        Box(Modifier.fillMaxSize()) {
            // `haze` = background + screens (the bottom bar blurs it). GradientBackground adds a
            // background-only source that cards blur (LocalBackdropHaze).
            GradientBackground(Modifier.fillMaxSize().hazeSource(haze), scrollOffset = { bgScroll.floatValue }) {
                NavHost(
                    navController = nav,
                    startDestination = Routes.HOME,
                    modifier = Modifier.fillMaxSize().nestedScroll(scrollLink),
                    // Fade-through between tabs; slide for pushed detail screens.
                    enterTransition = {
                        if (targetState.destination.route == Routes.SUMMARY) slideInHorizontally(tween(Motion.EMPHASIZED, easing = Motion.Standard)) { it / 3 } + fadeIn(tween(Motion.STANDARD))
                        else fadeIn(tween(Motion.STANDARD, delayMillis = 60)) + scaleIn(tween(Motion.STANDARD, delayMillis = 60), initialScale = 0.98f)
                    },
                    exitTransition = { fadeOut(tween(Motion.FAST)) },
                    popEnterTransition = { fadeIn(tween(Motion.STANDARD)) },
                    popExitTransition = {
                        if (initialState.destination.route == Routes.SUMMARY) slideOutHorizontally(tween(Motion.STANDARD, easing = Motion.Accelerate)) { it / 3 } + fadeOut(tween(Motion.STANDARD))
                        else fadeOut(tween(Motion.FAST))
                    },
                ) {
                    composable(Routes.HOME) {
                        HomeScreen(
                            onStartWorkout = { nav.navigateTab(Routes.RECORD) },
                            onOpenWorkout = { nav.navigate(Routes.summary(it)) },
                            onOpenSettings = { nav.navigate(Routes.PROFILE) { launchSingleTop = true } },
                            onOpenHistory = { nav.navigateTab(Routes.HISTORY) },
                            onReady = onContentReady,
                        )
                    }
                    composable(Routes.RECORD) {
                        RecordScreen(
                            onFinished = { id -> nav.navigate(Routes.summary(id, isNew = true)) { popUpTo(Routes.HOME) } },
                            onImmersiveChange = { recordImmersive = it },
                            onOpenSettings = { nav.navigate(Routes.PROFILE) { launchSingleTop = true } },
                        )
                    }
                    composable(Routes.HISTORY) {
                        HistoryScreen(
                            onOpenWorkout = { nav.navigate(Routes.summary(it)) },
                            onStartWorkout = { nav.navigateTab(Routes.RECORD) },
                            onOpenProfile = { nav.navigate(Routes.PROFILE) { launchSingleTop = true } },
                        )
                    }
                    composable(Routes.PROFILE) { ProfileScreen(onBack = { if (!nav.popBackStack()) nav.navigateTab(Routes.HOME) }) }
                    composable(
                        Routes.SUMMARY,
                        arguments = listOf(
                            navArgument("id") { type = NavType.LongType },
                            navArgument("isNew") { type = NavType.BoolType; defaultValue = false },
                        ),
                    ) {
                        SummaryScreen(onDone = { nav.popBackStack() })
                    }
                }
            }

            // Fade behind the status bar so scrolled content doesn't collide with the clock/icons.
            // (Record draws its own scrim over the map.)
            if (current != Routes.RECORD) {
                val top = Pacely.colors.bgTop
                androidx.compose.foundation.layout.Column(Modifier.fillMaxWidth()) {
                    Box(Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars).background(top.copy(alpha = 0.96f)))
                    Box(
                        Modifier.fillMaxWidth().height(20.dp)
                            .background(Brush.verticalGradient(listOf(top.copy(alpha = 0.96f), Color.Transparent))),
                    )
                }
            }
            SnackbarHost(
                snackbar,
                Modifier.align(Alignment.BottomCenter).navigationBarsPadding()
                    .padding(bottom = if (showBar) 88.dp else 12.dp),
            ) {
                Snackbar(it, shape = RoundedCornerShape(16.dp), actionColor = Pacely.colors.accent)
            }
            AnimatedVisibility(
                showBar,
                enter = slideInVertically(tween(Motion.EMPHASIZED, easing = Motion.EmphasizedDecelerate)) { it } + fadeIn(),
                exit = slideOutVertically(tween(Motion.STANDARD)) { it } + fadeOut(),
                modifier = Modifier.align(Alignment.BottomCenter),
            ) {
                FloatingNavBar(
                    current = current,
                    // A GL map can't be sampled for blur → frosted tint on Record.
                    blur = current != Routes.RECORD,
                    onTab = { nav.navigateTab(it) },
                )
            }
        }
    }
}

@Composable
private fun FloatingNavBar(current: String?, blur: Boolean, onTab: (String) -> Unit) {
    val haptics = LocalHapticFeedback.current
    Row(
        Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier.weight(1f).height(64.dp)
                .glass(RoundedCornerShape(28.dp), blur = blur, elevation = 16.dp, strong = !blur)
                .padding(horizontal = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tabs.forEach { tab ->
                val selected = current == tab.route
                val tint by animateColorAsState(
                    if (selected) Pacely.colors.accent else MaterialTheme.colorScheme.onSurfaceVariant, tween(Motion.STANDARD), label = "tab",
                )
                val bg by animateColorAsState(
                    if (selected) Pacely.colors.accentSoft else Color.Transparent, tween(Motion.STANDARD), label = "tabbg",
                )
                Column(
                    Modifier.weight(1f).height(52.dp).clip(RoundedCornerShape(22.dp)).background(bg)
                        .selectable(selected, role = Role.Tab) { haptics.performHapticFeedback(HapticFeedbackType.SegmentTick); onTab(tab.route) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(tab.icon, null, tint = tint, modifier = Modifier.size(24.dp))
                    Text(tab.label, style = MaterialTheme.typography.labelMedium, color = tint)
                }
            }
        }
        Spacer(Modifier.width(12.dp))
        // Raised Record action
        val interaction = remember { MutableInteractionSource() }
        val onRecord = current == Routes.RECORD
        Box(
            Modifier.size(64.dp)
                .pressScale(interaction, pressed = 0.92f)
                .shadow(20.dp, CircleShape, ambientColor = PacelyColors.Ember.copy(alpha = 0.5f), spotColor = PacelyColors.Ember.copy(alpha = 0.5f))
                .clip(CircleShape)
                .background(PacelyColors.CtaGradient)
                .selectable(onRecord, interaction, ripple(color = Color.White), role = Role.Tab) {
                    haptics.performHapticFeedback(HapticFeedbackType.ContextClick); onTab(Routes.RECORD)
                }
                .semantics { contentDescription = "Record" },
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.AutoMirrored.Rounded.DirectionsRun, null, tint = Color.White, modifier = Modifier.size(30.dp))
        }
    }
}

private fun NavHostController.navigateTab(route: String) = navigate(route) {
    popUpTo(graph.findStartDestination().id) { saveState = true }
    launchSingleTop = true
    restoreState = true
}
