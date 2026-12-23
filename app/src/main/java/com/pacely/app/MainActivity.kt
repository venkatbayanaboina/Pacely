package com.pacely.app

import android.graphics.Color
import androidx.activity.SystemBarStyle
import androidx.compose.runtime.DisposableEffect
import androidx.compose.foundation.isSystemInDarkTheme
import com.pacely.app.domain.model.ThemeMode
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pacely.app.core.designsystem.PacelyTheme
import com.pacely.app.data.prefs.UserPreferencesRepository
import com.pacely.app.feature.onboarding.OnboardingScreen
import com.pacely.app.navigation.PacelyNavHost
import com.pacely.app.data.repository.TrackingRepository
import com.pacely.app.domain.model.TrackingStatus
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@HiltViewModel
class MainViewModel @Inject constructor(
    prefs: UserPreferencesRepository,
    tracking: TrackingRepository,
) : ViewModel() {
    val workoutLive: StateFlow<Boolean> = tracking.state.map { it.status != TrackingStatus.IDLE }
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    val themeMode: StateFlow<ThemeMode> = prefs.profile.map { it.themeMode }
        .stateIn(viewModelScope, SharingStarted.Eagerly, ThemeMode.SYSTEM)

    val glass: StateFlow<com.pacely.app.domain.model.GlassPrefs> = prefs.profile.map { it.glass }
        .stateIn(viewModelScope, SharingStarted.Eagerly, com.pacely.app.domain.model.GlassPrefs())

    /** null = still loading (keep splash), true/false = onboarding finished. */
    val onboardingDone: StateFlow<Boolean?> = prefs.profile.map { it.onboardingDone }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /**
     * True once the first screen has its real data (Home), or straight away when the first
     * screen has nothing to wait for. Lives here so a rotation doesn't hold the first frame again.
     */
    var contentReady = false
        private set
    fun onContentReady() { contentReady = true }

    /**
     * Open the Record screen once when a workout is in progress at launch (e.g. after the
     * service restored it) or when the user taps the workout notification. Lives in the
     * ViewModel so a rotation doesn't yank the user back to Record.
     */
    private var liveRedirectPending = true
    fun consumeLiveRedirect(): Boolean = liveRedirectPending.also { liveRedirectPending = false }
    fun requestLiveRedirect() { liveRedirectPending = true }
}

/** Longest the splash may wait for Home's data, counted from when the activity is created. */
internal const val SPLASH_MAX_WAIT_MS = 1_000L

/**
 * Keep the splash while settings load and, when the app opens on Home, until Home has its real
 * numbers, so the first frame never shows placeholder values (no name, the default goal).
 * The wait for Home ends at [deadlineMs] whatever happens, so the splash can't get stuck.
 */
internal fun keepSplashOnScreen(onboardingDone: Boolean?, contentReady: Boolean, nowMs: Long, deadlineMs: Long): Boolean =
    when (onboardingDone) {
        null -> true
        false -> false
        true -> !contentReady && nowMs < deadlineMs
    }

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        vm.requestLiveRedirect()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        // Checked before every frame while the splash is up, so the time limit always applies.
        val splashDeadline = SystemClock.uptimeMillis() + SPLASH_MAX_WAIT_MS
        splash.setKeepOnScreenCondition {
            keepSplashOnScreen(vm.onboardingDone.value, vm.contentReady, SystemClock.uptimeMillis(), splashDeadline)
        }
        enableEdgeToEdge()
        setContent {
            val mode by vm.themeMode.collectAsStateWithLifecycle()
            val dark = when (mode) {
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
            }
            // Status/nav bar icons follow the app theme, not just the system one.
            DisposableEffect(dark) {
                val style = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                onDispose { }
            }
            val glass by vm.glass.collectAsStateWithLifecycle()
            PacelyTheme(darkTheme = dark, glass = glass) {
                val done by vm.onboardingDone.collectAsStateWithLifecycle()
                when (done) {
                    true -> {
                        val live by vm.workoutLive.collectAsStateWithLifecycle()
                        PacelyNavHost(
                            workoutLive = live,
                            consumeLiveRedirect = vm::consumeLiveRedirect,
                            onContentReady = vm::onContentReady,
                        )
                    }
                    false -> OnboardingScreen()
                    null -> Unit
                }
            }
        }
    }
}
