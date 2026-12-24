package com.pacely.app.service

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.SystemClock
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import com.pacely.app.data.db.TrackPointEntity
import com.pacely.app.data.db.WorkoutEntity
import com.pacely.app.data.location.LocationSource
import com.pacely.app.data.prefs.UserPreferencesRepository
import com.pacely.app.data.repository.StepRepository
import com.pacely.app.data.repository.TrackingRepository
import com.pacely.app.data.repository.WorkoutRepository
import com.pacely.app.data.sensors.StepSensorSource
import com.pacely.app.domain.calc.AutoPause
import com.pacely.app.domain.calc.ElevationTracker
import com.pacely.app.data.sensors.PressureSource
import com.pacely.app.domain.calc.StepGate
import com.pacely.app.domain.calc.CadenceTracker
import com.pacely.app.domain.calc.CalorieCalculator
import com.pacely.app.domain.calc.PaceCalculator
import com.pacely.app.domain.calc.RollingSpeed
import com.pacely.app.domain.calc.SplitTracker
import com.pacely.app.domain.model.ActivityType
import com.pacely.app.domain.model.GeoPoint
import com.pacely.app.domain.model.GpsMode
import com.pacely.app.domain.model.Split
import com.pacely.app.domain.model.TrackingStatus
import com.pacely.app.domain.model.UnitSystem
import com.pacely.app.domain.model.UserProfile
import com.pacely.app.domain.model.WorkoutStatus
import com.pacely.app.domain.tracking.GpsFilter
import com.pacely.app.domain.tracking.PolylineCodec
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject

/**
 * Foreground service that owns a live workout (docs/03-sensors-tracking.md §4).
 * Every accepted GPS point is written to Room immediately, so nothing is lost if the process dies.
 */
@AndroidEntryPoint
class TrackingService : LifecycleService() {

    @Inject lateinit var tracking: TrackingRepository
    @Inject lateinit var workouts: WorkoutRepository
    @Inject lateinit var steps: StepRepository
    @Inject lateinit var stepSensors: StepSensorSource
    @Inject lateinit var pressure: PressureSource
    @Inject lateinit var location: LocationSource
    @Inject lateinit var prefs: UserPreferencesRepository

    private val lock = Mutex()
    private var collectJobs = mutableListOf<Job>()
    private var tickerJob: Job? = null

    // ---- live workout state (owned by the service) ----
    private var workoutId: Long = -1
    private var type = ActivityType.RUN
    private var profile = UserProfile()
    private var gpsFilter = GpsFilter(ActivityType.RUN)
    private var segment = 0
    private val segments = mutableListOf<MutableList<GeoPoint>>()
    /** Bumped on every route change; the immutable copy is only rebuilt when it changes. */
    private var routeVersion = 0
    private var publishedVersion = -1
    private var publishedSegments: List<List<GeoPoint>> = emptyList()
    private var distanceM = 0.0
    private var accumulatedMs = 0L
    private var activeSinceElapsed = 0L
    private var stepsTotal = 0
    private var stepBaseline: Long? = null
    /** Drops shakes and impossible cadence before steps count toward the workout. */
    private var stepGate = StepGate(StepGate.maxCadenceFor(ActivityType.RUN))
    /** Last time GPS saw real movement; long enough without it (with good GPS) = standing still. */
    private var lastMovedElapsed = 0L
    /** Auto-pause: stops the clock when you stand still, restarts it when you move. */
    private var autoPauseOn = true
    private var autoPause = AutoPause(12_000)
    private var autoPausedAtElapsed = 0L
    private var lastAcceptedFixMs = 0L
    private var prefsJob: Job? = null
    /** Climb and descent: barometer when the phone has one, GPS altitude otherwise. */
    private var elevation = ElevationTracker(5.0)
    private var latestBaroAltitude: Double? = null
    /** Steps seen by the step *detector* since collection (re)started — instant, per step. */
    private var detectorSteps = 0
    /** Steps from the step *counter* since collection (re)started — authoritative but often batched. */
    private var counterSteps = 0
    private var calories = 0.0
    private var lastGoodFixElapsed = 0L
    private var lastAccuracy: Float? = null
    private var hasLocationPermission = false
    private val rollingSpeed = RollingSpeed()
    private val cadence = CadenceTracker()
    private var splitTracker = SplitTracker()
    private var lastSnapshotElapsed = 0L

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        when (intent?.action) {
            ACTION_START -> handleStart(intent)
            ACTION_PAUSE -> lifecycleScope.launch { pause() }
            ACTION_RESUME -> lifecycleScope.launch { resume() }
            ACTION_STOP -> lifecycleScope.launch { stop() }
            // START_STICKY restart after the system killed us: intent is null.
            null -> handleRestart()
        }
        return START_STICKY
    }

    // ------------------------------------------------------------------ start

    private fun handleStart(intent: Intent) {
        hasLocationPermission = granted(Manifest.permission.ACCESS_FINE_LOCATION)
        if (!goForeground()) {
            stopSelf()
            return
        }
        if (workoutId != -1L) return // already running

        val existingId = intent.getLongExtra(EXTRA_WORKOUT_ID, -1L)
        val requestedType = intent.getStringExtra(EXTRA_TYPE)?.let { ActivityType.valueOf(it) } ?: ActivityType.RUN
        lifecycleScope.launch { begin(existingId, requestedType, startPaused = false) }
    }

    /**
     * The system killed the process mid-workout and restarted this sticky service.
     * Pick the unfinished workout back up (keeping it paused if it was paused).
     * If Android won't let us go foreground again (background-start limits), post a
     * "tap to resume" notification instead — Home then offers Resume / Finish.
     */
    private fun handleRestart() {
        if (workoutId != -1L) return
        hasLocationPermission = granted(Manifest.permission.ACCESS_FINE_LOCATION)
        lifecycleScope.launch {
            val w = workouts.getUnfinished()
            if (w == null) {
                stopSelf()
                return@launch
            }
            if (!goForeground()) {
                TrackingNotification.notifyInterrupted(this@TrackingService, w.type)
                stopSelf()
                return@launch
            }
            begin(w.id, w.type, startPaused = w.status == WorkoutStatus.PAUSED)
        }
    }

    private suspend fun begin(existingId: Long, requestedType: ActivityType, startPaused: Boolean) {
        lock.withLock {
            if (workoutId != -1L) return@withLock
            profile = prefs.current()
            autoPauseOn = profile.autoPause
            elevation = ElevationTracker(if (pressure.hasBarometer) 2.0 else 5.0)
            latestBaroAltitude = null
            splitTracker = SplitTracker(if (profile.units == UnitSystem.IMPERIAL) 1609.344 else 1000.0)
            if (existingId != -1L) restore(existingId) else create(requestedType)
            gpsFilter = GpsFilter(type)
            lastGoodFixElapsed = 0L
            if (startPaused) {
                activeSinceElapsed = 0L
                publish(TrackingStatus.PAUSED)
                snapshot(WorkoutStatus.PAUSED)
            } else {
                activeSinceElapsed = SystemClock.elapsedRealtime()
                startCollecting()
                startTicker()
                publish(TrackingStatus.ACTIVE)
            }
        }
        TrackingNotification.cancelInterrupted(this)
        watchAutoPauseSetting()
    }

    /** The auto-pause switch can change mid-workout (workout settings sheet). */
    private fun watchAutoPauseSetting() {
        prefsJob?.cancel()
        prefsJob = lifecycleScope.launch {
            prefs.profile.collect { p ->
                lock.withLock {
                    autoPauseOn = p.autoPause
                    if (!autoPauseOn && autoPause.onMovement(SystemClock.elapsedRealtime())) {
                        exitAutoPause(SystemClock.elapsedRealtime())
                        publish(TrackingStatus.ACTIVE)
                    }
                }
            }
        }
    }

    private suspend fun create(t: ActivityType) {
        type = t
        workoutId = workouts.createWorkout(t, System.currentTimeMillis())
        segment = 0
        segments.clear(); segments += mutableListOf<GeoPoint>()
        routeVersion++
    }

    /** Rebuild state from Room after the process was killed mid-workout. */
    private suspend fun restore(id: Long) {
        val w = workouts.getWorkout(id) ?: return create(type)
        workoutId = id
        type = w.type
        distanceM = w.distanceM
        accumulatedMs = w.movingTimeMs
        stepsTotal = w.steps
        elevation.restore(w.elevationGainM, w.elevationLossM)
        calories = w.calories.toDouble()
        segments.clear()
        workouts.getTrackPoints(id).groupBy { it.segment }.toSortedMap().values.forEach { pts ->
            segments += pts.map { GeoPoint(it.lat, it.lng) }.toMutableList()
        }
        segment = workouts.maxSegment(id) + 1
        segments += mutableListOf<GeoPoint>()
        routeVersion++
        splitTracker.restore(
            workouts.observeSplits(id).first().map { Split(it.splitIndex, it.distanceM, it.durationMs, it.paceSecPerKm) },
        )
        workouts.update(w.copy(status = WorkoutStatus.ACTIVE))
    }

    // ------------------------------------------------------------- collection

    private fun startCollecting() {
        stopCollecting()
        stepBaseline = null
        stepGate = StepGate(StepGate.maxCadenceFor(type))
        lastMovedElapsed = SystemClock.elapsedRealtime()
        autoPause = AutoPause(AutoPause.idleMsFor(type, stepSensors.hasStepDetector))
        autoPause.reset(SystemClock.elapsedRealtime())
        lastAcceptedFixMs = 0L

        if (pressure.hasBarometer) {
            collectJobs += lifecycleScope.launch { pressure.altitudes().collect { latestBaroAltitude = it } }
        }
        detectorSteps = 0
        counterSteps = 0
        rollingSpeed.clear()

        if (hasLocationPermission) {
            collectJobs += lifecycleScope.launch {
                location.updates().collect { fix -> lock.withLock { onFix(fix) } }
            }
        }
        if (hasActivityPermission()) {
            collectJobs += lifecycleScope.launch {
                stepSensors.stepCounter(maxLatencyUs = 0).collect { c -> lock.withLock { onStepCounter(c) } }
            }
            collectJobs += lifecycleScope.launch {
                stepSensors.stepEvents().collect { t ->
                    cadence.onStep(t)
                    lock.withLock {
                        detectorSteps++
                        applySteps()
                    }
                }
            }
        }
    }

    private fun stopCollecting() {
        collectJobs.forEach { it.cancel() }
        collectJobs.clear()
    }

    private suspend fun onFix(fix: com.pacely.app.domain.model.LocationFix) {
        lastAccuracy = fix.accuracyM
        when (val r = gpsFilter.process(fix, System.currentTimeMillis())) {
            is GpsFilter.Result.Accepted -> {
                lastGoodFixElapsed = SystemClock.elapsedRealtime()
                lastMovedElapsed = lastGoodFixElapsed
                // Real movement (not GPS drift) keeps the workout going or ends an auto-pause.
                val dtMs = if (lastAcceptedFixMs > 0) fix.timeMs - lastAcceptedFixMs else 0L
                lastAcceptedFixMs = fix.timeMs
                if (dtMs > 0 && r.distanceM / (dtMs / 1000.0) >= AutoPause.MOVING_SPEED_MPS) {
                    if (autoPause.onMovement(lastGoodFixElapsed)) exitAutoPause(lastGoodFixElapsed - dtMs)
                }
                if (autoPause.paused) return // standing still: drift isn't distance
                if (!pressure.hasBarometer) fix.altitudeM?.let { elevation.add(it) }
                distanceM += r.distanceM
                segments.last().add(r.point)
                routeVersion++
                workouts.addPoint(
                    TrackPointEntity(
                        workoutId = workoutId,
                        segment = segment,
                        lat = r.point.lat,
                        lng = r.point.lng,
                        altitude = if (pressure.hasBarometer) elevation.currentM ?: fix.altitudeM else fix.altitudeM,
                        accuracy = fix.accuracyM,
                        speed = fix.speedMps ?: 0f,
                        cumulativeDistanceM = distanceM,
                        timestamp = fix.timeMs,
                    ),
                )
            }
            is GpsFilter.Result.Stationary -> lastGoodFixElapsed = SystemClock.elapsedRealtime()
            is GpsFilter.Result.Rejected -> Unit
        }
    }

    private suspend fun onStepCounter(counter: Long) {
        steps.onCounter(counter) // keep the daily total in sync too
        val base = stepBaseline ?: run { stepBaseline = counter; return }
        counterSteps = (counter - base).toInt().coerceAtLeast(0)
        applySteps()
    }

    /**
     * Many phones batch the step counter (updates every 10–30 s, or only every N steps),
     * so the live number follows the detector and the counter corrects it when it lands.
     */
    private fun applySteps() {
        val raw = maxOf(counterSteps, detectorSteps)
        val added = stepGate.onRaw(raw, SystemClock.elapsedRealtime(), standingStill())
        if (added <= 0) return
        val now = SystemClock.elapsedRealtime()
        // Counted steps only come after a few seconds of steady rhythm, so restart the clock from then.
        if (autoPause.onMovement(now)) exitAutoPause(now - 6_000)
        stepsTotal += added
        // Sensor fusion: when GPS is weak, distance comes from steps × stride.
        if (currentGpsMode() != GpsMode.GOOD) {
            distanceM += added * profile.strideFor(type)
        }
    }

    /** GPS is good and hasn't seen you move for 20 s, so steps now are the phone being shaken. */
    private fun standingStill(): Boolean =
        currentGpsMode() == GpsMode.GOOD && SystemClock.elapsedRealtime() - lastMovedElapsed >= 20_000

    private fun currentGpsMode(): GpsMode {
        if (!hasLocationPermission) return GpsMode.STEPS_ONLY
        if (lastGoodFixElapsed == 0L) return GpsMode.SEARCHING
        val since = SystemClock.elapsedRealtime() - lastGoodFixElapsed
        return when {
            since < 5_000 -> GpsMode.GOOD
            since < 10_000 -> GpsMode.WEAK
            else -> GpsMode.STEPS_ONLY
        }
    }

    // ----------------------------------------------------------------- ticker

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = lifecycleScope.launch {
            while (isActive) {
                delay(1_000)
                lock.withLock { tick() }
            }
        }
    }

    private suspend fun tick() {
        val now = SystemClock.elapsedRealtime()
        if (autoPauseOn) autoPause.onTick(now)?.let { stoppedAt -> enterAutoPause(stoppedAt) }
        if (autoPause.paused) {
            publish(TrackingStatus.ACTIVE) // clock frozen; keep the screen and notification current
            return
        }
        latestBaroAltitude?.let { elevation.add(it) }
        val moving = movingTimeMs()
        rollingSpeed.add(moving, distanceM)
        val speed = rollingSpeed.speedMps() ?: 0.0
        calories += CalorieCalculator.kcal(type, speed, profile.weightKg, 1_000)
        if (splitTracker.update(distanceM, moving)) {
            workouts.replaceSplits(workoutId, splitTracker.all)
        }
        publish(TrackingStatus.ACTIVE)
        if (now - lastSnapshotElapsed > 10_000) {
            lastSnapshotElapsed = now
            snapshot(WorkoutStatus.ACTIVE)
        }
    }

    /** Freeze the clock at the moment movement stopped (the idle wait doesn't count). */
    private fun enterAutoPause(stoppedAtElapsed: Long) {
        if (activeSinceElapsed == 0L) return
        accumulatedMs += (stoppedAtElapsed - activeSinceElapsed).coerceAtLeast(0)
        activeSinceElapsed = 0L
        autoPausedAtElapsed = SystemClock.elapsedRealtime()
        rollingSpeed.clear()
    }

    /** Restart the clock from when movement began again (never before the pause itself). */
    private fun exitAutoPause(movingSinceElapsed: Long) {
        if (activeSinceElapsed != 0L) return
        activeSinceElapsed = maxOf(movingSinceElapsed, autoPausedAtElapsed).coerceAtMost(SystemClock.elapsedRealtime())
    }

    private fun movingTimeMs(): Long =
        accumulatedMs + if (activeSinceElapsed > 0) SystemClock.elapsedRealtime() - activeSinceElapsed else 0

    private fun publish(status: TrackingStatus) {
        if (publishedVersion != routeVersion) {
            publishedSegments = segments.map { s -> s.toList() }
            publishedVersion = routeVersion
        }
        val speed = rollingSpeed.speedMps()
        val pace = speed?.takeIf { it >= 0.5 }?.let { 1000.0 / it }
        tracking.update {
            it.copy(
                status = status,
                workoutId = workoutId,
                activityType = type,
                movingTimeMs = movingTimeMs(),
                distanceM = distanceM,
                steps = stepsTotal,
                currentPaceSecPerKm = if (status == TrackingStatus.ACTIVE && !autoPause.paused) pace else null,
                cadenceSpm = cadence.spm(System.currentTimeMillis()),
                calories = calories.toInt(),
                gpsAccuracyM = lastAccuracy,
                gpsMode = currentGpsMode(),
                segments = publishedSegments,
                routeVersion = routeVersion,
                lastLocation = segments.lastOrNull { s -> s.isNotEmpty() }?.last(),
                splits = splitTracker.all,
                autoPaused = status == TrackingStatus.ACTIVE && autoPause.paused,
                elevationGainM = elevation.gainM,
            )
        }
        updateNotification(status)
    }

    // ------------------------------------------------------ pause/resume/stop

    private suspend fun pause() = lock.withLock {
        if (workoutId == -1L || (activeSinceElapsed == 0L && !autoPause.paused)) return@withLock
        accumulatedMs = movingTimeMs()
        autoPause.reset(SystemClock.elapsedRealtime())
        activeSinceElapsed = 0L
        stopCollecting()
        tickerJob?.cancel()
        publish(TrackingStatus.PAUSED)
        snapshot(WorkoutStatus.PAUSED)
    }

    private suspend fun resume() = lock.withLock {
        if (workoutId == -1L || activeSinceElapsed != 0L) return@withLock
        segment += 1
        segments += mutableListOf<GeoPoint>()
        routeVersion++
        gpsFilter.startNewSegment()
        activeSinceElapsed = SystemClock.elapsedRealtime()
        startCollecting()
        startTicker()
        publish(TrackingStatus.ACTIVE)
    }

    private suspend fun stop() {
        val id = lock.withLock {
            if (workoutId == -1L) return@withLock -1L
            accumulatedMs = movingTimeMs()
            activeSinceElapsed = 0L
            stopCollecting()
            tickerJob?.cancel()
            workouts.replaceSplits(workoutId, splitTracker.all)
            snapshot(WorkoutStatus.COMPLETED, final = true)
            workoutId
        }
        prefsJob?.cancel()
        tracking.reset()
        if (id != -1L) tracking.emitFinished(id)
        workoutId = -1
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private suspend fun snapshot(status: WorkoutStatus, final: Boolean = false) {
        val w: WorkoutEntity = workouts.getWorkout(workoutId) ?: return
        val moving = movingTimeMs()
        val splits = splitTracker.all
        workouts.update(
            w.copy(
                status = status,
                endTime = if (final) System.currentTimeMillis() else w.endTime,
                movingTimeMs = moving,
                distanceM = distanceM,
                steps = stepsTotal,
                avgPaceSecPerKm = PaceCalculator.paceSecPerKm(distanceM, moving),
                bestPaceSecPerKm = splits.minOfOrNull { it.paceSecPerKm },
                avgCadence = if (moving > 60_000) (stepsTotal / (moving / 60_000.0)).toInt() else null,
                calories = calories.toInt(),
                elevationGainM = elevation.gainM,
                elevationLossM = elevation.lossM,
                polyline = if (final) {
                    PolylineCodec.encodeSegments(segments.map { PolylineCodec.simplify(it) })
                } else {
                    w.polyline
                },
            ),
        )
    }

    // ------------------------------------------------------------ foreground

    private fun goForeground(): Boolean {
        var types = 0
        if (Build.VERSION.SDK_INT >= 29 && hasLocationPermission) {
            types = types or ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
        }
        if (Build.VERSION.SDK_INT >= 34 && hasActivityPermission()) {
            types = types or ServiceInfo.FOREGROUND_SERVICE_TYPE_HEALTH
        }
        if (Build.VERSION.SDK_INT >= 34 && types == 0) return false
        return runCatching {
            ServiceCompat.startForeground(
                this,
                TrackingNotification.ID,
                TrackingNotification.build(this, tracking.state.value, profile.units),
                types,
            )
        }.isSuccess
    }

    private var lastNotifyText = ""
    private fun updateNotification(status: TrackingStatus) {
        if (Build.VERSION.SDK_INT >= 33 && !granted(Manifest.permission.POST_NOTIFICATIONS)) return
        val state = tracking.state.value.copy(status = status)
        // Timer ticks on its own (chronometer); only re-post when something visible changes.
        val pace = state.currentPaceSecPerKm?.let { (it / 5).toInt() }
        val key = "${status}_${state.autoPaused}_${(state.distanceM / 10).toInt()}_${state.steps / 10}_$pace" +
            if (status == TrackingStatus.PAUSED) "_${state.movingTimeMs / 1000}" else ""
        if (key == lastNotifyText) return
        lastNotifyText = key
        @Suppress("MissingPermission")
        NotificationManagerCompat.from(this).notify(TrackingNotification.ID, TrackingNotification.build(this, state, profile.units))
    }

    private fun hasActivityPermission() =
        Build.VERSION.SDK_INT < 29 || granted(Manifest.permission.ACTIVITY_RECOGNITION)

    private fun granted(p: String) = ContextCompat.checkSelfPermission(this, p) == PackageManager.PERMISSION_GRANTED

    override fun onDestroy() {
        prefsJob?.cancel()
        stopCollecting()
        tickerJob?.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.pacely.app.action.START"
        const val ACTION_PAUSE = "com.pacely.app.action.PAUSE"
        const val ACTION_RESUME = "com.pacely.app.action.RESUME"
        const val ACTION_STOP = "com.pacely.app.action.STOP"
        const val EXTRA_TYPE = "type"
        const val EXTRA_WORKOUT_ID = "workout_id"
    }
}
