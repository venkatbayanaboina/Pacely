# 03 — Sensors & Tracking Engine

## 1. Sensor sources

| Source | Android API | Rate | Used for |
|---|---|---|---|
| Step counter | `Sensor.TYPE_STEP_COUNTER` | on change (batched) | All-day steps, workout steps (authoritative) |
| Step detector | `Sensor.TYPE_STEP_DETECTOR` | per step | Live cadence |
| Accelerometer | `Sensor.TYPE_ACCELEROMETER` | `SENSOR_DELAY_GAME` (~50 Hz) | Fallback step detection only if no step sensor |
| GPS | `FusedLocationProviderClient`, `Priority.PRIORITY_HIGH_ACCURACY`, interval 1 000 ms, min update 500 ms | 1 Hz | Route, distance, pace |
| Barometer | `Sensor.TYPE_PRESSURE` | `SENSOR_DELAY_NORMAL` | Elevation gain/loss (Phase 2) |
| Activity recognition | `ActivityRecognition.getClient().requestActivityTransitionUpdates` | event | Auto-detect walk/run (Phase 3) |

All sources are exposed as cold `Flow`s via `callbackFlow` and `awaitClose { unregister }`.

## 2. All-day step counting

`TYPE_STEP_COUNTER` returns **total steps since last reboot**.

```
On each sensor event (value = totalSinceBoot):
  if no baseline for today  → baseline = value - stepsAlreadyCountedToday
  if value < lastValue       → reboot detected → baseline = -stepsAlreadyCountedToday … (re-base)
  stepsToday = value - baseline
```
- Stored in `daily_steps` table (one row per date) + DataStore keeps `lastCounterValue`, `baseline`, `baselineDate`.
- A **WorkManager periodic job (15 min)** registers the sensor briefly to read the latest value even if the app isn't open, and rolls over at midnight.
- Listener uses `maxReportLatencyUs = 10 s` for battery (hardware batching).
- No step sensor (`sensorManager.getDefaultSensor(TYPE_STEP_COUNTER) == null`) → accelerometer algorithm only while app/workout is active; Home shows "estimated" chip.

### Accelerometer fallback algorithm
1. magnitude = √(x²+y²+z²) − g
2. low-pass filter (α = 0.2) to remove jitter
3. peak detection: value > dynamic threshold (running mean + 0.5·σ), at least 250 ms since last step
4. require 4 consecutive valid steps before counting (rejects shaking)

## 3. Workout tracking pipeline

```
FusedLocation (1 Hz)
   │
   ▼
[1] Reject: accuracy > 25 m, or fix older than 10 s, or mock location (setting)
   │
   ▼
[2] Kalman filter (constant-velocity, process noise q = 3 m/s for run, 1.5 for walk)
   │
   ▼
[3] Outlier check: implied speed > maxSpeed (run 12 m/s, walk 4 m/s) → drop
   │
   ▼
[4] Min-movement: distance from last accepted point < max(2 m, accuracy/2) → treat as stationary (no distance added)
   │
   ▼
[5] Accepted TrackPoint → Room + distance += haversine(prev, cur)
```

### Distance when GPS is weak (sensor fusion)
- If no accepted fix for > 10 s, or accuracy > 25 m for > 10 s → **step-based mode**:
  `distance += newSteps × strideLength(activity)`
- When GPS returns, resume GPS distance (no double counting — step distance only fills gaps).
- **Auto stride calibration**: after each workout with ≥ 1 km of good GPS, update
  `stride = 0.8·oldStride + 0.2·(gpsDistance / steps)` separately for walk and run.

### Pace
- **Current pace**: speed over a rolling 15-second window of accepted points (or steps×stride in step mode), converted to s/km. Shown as `--'--"` if speed < 0.5 m/s.
- **Average pace** = moving time / distance (pauses excluded).

### Cadence
- steps in last 30 s × 2 → steps per minute (SPM), from step detector.

### Auto-pause (Phase 2, setting, default on for runs)
- Pause if speed < 0.6 m/s AND no steps for 6 s. Resume when steps resume or speed > 1.0 m/s for 3 s.

### Elevation (Phase 2)
- altitude = `SensorManager.getAltitude(PRESSURE_STANDARD_ATMOSPHERE, pressure)`, smoothed by 10-sample moving average.
- Count gain only when change > 2 m threshold (hysteresis) to avoid noise accumulation.
- No barometer → GPS altitude with 5 m hysteresis, marked "approximate".

### Calories
- MET-based: `kcal = MET × weightKg × hours`.
- MET from speed (ACSM table): walking 3.5 (4 km/h) → 5.0 (6 km/h); running ≈ `speed_kmh × 1.0` (e.g. 10 km/h ≈ 9.8 MET).
- Computed per segment then summed.

### Splits
- Each time cumulative distance crosses N × 1000 m (or 1609.34 m), record time, avg pace, elevation change of that split.

## 4. TrackingService

- `LifecycleService`, started with `startForegroundService`, calls `startForeground(id, notification, FOREGROUND_SERVICE_TYPE_LOCATION or HEALTH)` within 5 s.
- Manifest: `android:foregroundServiceType="location|health"`.
- Holds `TrackingState` in a `MutableStateFlow` exposed via `TrackingRepository` (Hilt singleton).
- Timer: monotonic `SystemClock.elapsedRealtime()`; tick every 1 s for UI/notification.
- Writes points to Room **as they arrive** (crash-safe); totals are snapshotted to the Workout row every 10 s.
- Intents: `ACTION_START(type)`, `ACTION_PAUSE`, `ACTION_RESUME`, `ACTION_STOP`.
- On `ACTION_STOP`: finalize totals, compute encoded polyline, status = COMPLETED, `stopForeground(REMOVE)`, `stopSelf()`.
- Process death recovery (3 layers):
  1. **Auto-restore** — the service is `START_STICKY`; when Android restarts it with a null intent it loads the unfinished workout from Room and continues (a paused workout stays paused). The gap while dead is not counted as moving time; GPS starts a new segment.
  2. **Interrupted notification** — if Android refuses the foreground restart (background-start limits), a high-priority "Your run was paused by the system — tap to resume or finish" notification is posted.
  3. **Home card** — any unfinished workout while tracking is idle shows Resume / Save & finish.
- Opening the app (or tapping the notification) while a workout is live goes straight to Record.

### TrackingState
```kotlin
data class TrackingState(
    val status: Status,            // IDLE, ACTIVE, PAUSED
    val workoutId: Long?,
    val activityType: ActivityType,
    val elapsedMs: Long,           // moving time
    val distanceM: Double,
    val steps: Int,
    val currentPaceSecPerKm: Double?,
    val cadenceSpm: Int,
    val elevationGainM: Double,
    val gpsAccuracyM: Float?,
    val gpsMode: GpsMode,          // GOOD, WEAK, STEPS_ONLY
    val segments: List<List<LatLng>>
)
```

### Live step count (detector + counter fusion)
- Many phones batch `TYPE_STEP_COUNTER` (updates every 10–30 s or every N steps), so during a workout the live number follows `TYPE_STEP_DETECTOR` (one event per step) and the counter corrects it: `steps = max(counterSteps, detectorSteps)` since the segment started.
- No step sensor, or "Physical activity" permission denied → live screen shows "—" for steps and cadence with the reason underneath (never a misleading 0).

### Workout notification
- Channel `workout_live`, importance DEFAULT, no sound/vibration (the old LOW `tracking` channel put it in the "Silent" section; it's deleted on start).
- System chronometer for time (ticks without re-posting); text = distance · pace · steps; re-posted only when those change.
- Android 16+: `setRequestPromotedOngoing(true)` + `setShortCriticalText(distance)` → Live Update (top of shade, lock screen, status-bar chip). Needs `POST_PROMOTED_NOTIFICATIONS`; the user can turn Live Updates off per app.

## 5. Battery budget (target ≤ 8 %/hour during a run)
- 1 Hz GPS only during workouts; no GPS outside workouts.
- Step counter uses hardware batching.
- Notification updated once per second max, map camera animations throttled to 1 Hz.
- No wake locks except what the foreground service implicitly needs.

## 6. OEM background killing
- **Implemented:** `core/permissions/BatteryOptimization.kt`. Pre-run shows a dismissible "Keep workouts running" card until the app is exempt; Allow opens the one-tap system dialog (`ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`, falling back to the settings list). Profile → Goals & preferences → "Background tracking" shows Allowed/Restricted at any time.
- **Still to do:** per-manufacturer guide for extra OEM switches the system dialog doesn't cover (Xiaomi "Autostart", Huawei "App launch", Samsung "Never sleeping apps") with links to dontkillmyapp.com.

## 7. Testing the engine
- Domain classes (`GpsFilter`, `KalmanFilter`, `DistanceCalculator`, `SplitCalculator`, `CalorieCalculator`, `StepBaseline`) are pure Kotlin → JUnit tests with recorded GPX fixtures.
- Field tests: 400 m track (expect ±1 %), known 5 km road route (±2 %), 1 000 counted steps (±2 %), tunnel/underpass, treadmill (steps mode).
