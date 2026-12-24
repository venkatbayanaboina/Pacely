package com.pacely.app.feature.record

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pacely.app.core.permissions.AppPermissions
import com.pacely.app.data.location.LocationSource
import com.pacely.app.data.prefs.UserPreferencesRepository
import com.pacely.app.data.repository.TrackingRepository
import com.pacely.app.domain.model.ActivityType
import com.pacely.app.domain.model.GeoPoint
import com.pacely.app.domain.model.GpsMode
import com.pacely.app.domain.model.TrackingStatus
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.map
import com.pacely.app.domain.model.UserProfile
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Pre-run GPS preview (before the service starts). */
@Immutable
data class PreviewFix(val point: GeoPoint, val accuracyM: Float)

/** 1 Hz numbers only — the stats page never sees the (large) route. */
@Immutable
data class LiveStats(
    val status: TrackingStatus = TrackingStatus.IDLE,
    val activityType: ActivityType = ActivityType.RUN,
    val movingTimeMs: Long = 0,
    val distanceM: Double = 0.0,
    val steps: Int = 0,
    val paceSecPerKm: Double? = null,
    val cadenceSpm: Int = 0,
    val calories: Int = 0,
    val gpsAccuracyM: Float? = null,
    val gpsMode: GpsMode = GpsMode.SEARCHING,
    val autoPaused: Boolean = false,
    val elevationGainM: Double = 0.0,
)

/** Route changes only when a point is accepted; [version] makes change detection O(1). */
@Immutable
data class RouteSnapshot(val version: Int = 0, val segments: List<List<GeoPoint>> = emptyList(), val last: GeoPoint? = null)

@HiltViewModel
class RecordViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val tracking: TrackingRepository,
    private val location: LocationSource,
    private val stepSensors: com.pacely.app.data.sensors.StepSensorSource,
    private val prefs: UserPreferencesRepository,
) : ViewModel() {

    /** Why steps can't be counted, or null if they can. Checked fresh each time (permission may change). */
    fun stepsUnavailableReason(): String? = when {
        !stepSensors.hasAnyStepSensor -> "This phone has no step sensor"
        !com.pacely.app.core.permissions.AppPermissions.hasActivity(context) -> "Allow “Physical activity” to count steps"
        else -> null
    }

    fun dismissBatteryPrompt() { viewModelScope.launch { prefs.dismissBatteryPrompt() } }
    fun setUnits(u: com.pacely.app.domain.model.UnitSystem) { viewModelScope.launch { prefs.setUnits(u) } }
    fun setThemeMode(m: com.pacely.app.domain.model.ThemeMode) { viewModelScope.launch { prefs.setThemeMode(m) } }
    fun setGlass(g: com.pacely.app.domain.model.GlassPrefs) { viewModelScope.launch { prefs.setGlass(g) } }
    fun setKeepScreenOn(on: Boolean) { viewModelScope.launch { prefs.setKeepScreenOn(on) } }
    fun setAutoPause(on: Boolean) { viewModelScope.launch { prefs.setAutoPause(on) } }

    val stats: StateFlow<LiveStats> = tracking.state.map {
        LiveStats(it.status, it.activityType, it.movingTimeMs, it.distanceM, it.steps, it.currentPaceSecPerKm, it.cadenceSpm, it.calories, it.gpsAccuracyM, it.gpsMode, it.autoPaused, it.elevationGainM)
    }.distinctUntilChanged().stateIn(viewModelScope, SharingStarted.Eagerly, LiveStats())

    val route: StateFlow<RouteSnapshot> = tracking.state
        .distinctUntilChangedBy { it.routeVersion }
        .map { RouteSnapshot(it.routeVersion, it.segments, it.lastLocation) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, RouteSnapshot())
    val finished: SharedFlow<Long> = tracking.finished
    val profile: StateFlow<UserProfile> = prefs.profile.stateIn(viewModelScope, SharingStarted.Eagerly, UserProfile())

    private val _type = MutableStateFlow(ActivityType.RUN)
    val type = _type.asStateFlow()

    private val _preview = MutableStateFlow<PreviewFix?>(null)
    val preview = _preview.asStateFlow()

    /** 3,2,1 countdown value; null when not counting. */
    private val _countdown = MutableStateFlow<Int?>(null)
    val countdown = _countdown.asStateFlow()

    private val _locked = MutableStateFlow(false)
    val locked = _locked.asStateFlow()

    private var previewJob: Job? = null
    private var countdownJob: Job? = null

    fun setType(t: ActivityType) { _type.value = t }

    fun startPreview() {
        if (previewJob?.isActive == true || !AppPermissions.hasLocation(context)) return
        previewJob = viewModelScope.launch {
            runCatching {
                location.updates(2_000).collect { _preview.value = PreviewFix(GeoPoint(it.lat, it.lng), it.accuracyM) }
            }
        }
    }

    fun stopPreview() { previewJob?.cancel(); previewJob = null }

    fun startCountdown() {
        countdownJob?.cancel()
        countdownJob = viewModelScope.launch {
            for (i in 3 downTo 1) { _countdown.value = i; delay(1_000) }
            startNow()
        }
    }

    fun startNow() {
        countdownJob?.cancel()
        _countdown.value = null
        stopPreview()
        tracking.start(_type.value)
    }

    fun pause() = tracking.pause()
    fun resume() = tracking.resume()
    fun stop() { _locked.value = false; tracking.stop() }
    fun toggleLock() { _locked.value = !_locked.value }

    override fun onCleared() { stopPreview() }
}
