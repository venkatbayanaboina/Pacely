# 01 — Architecture

## 1. Layers

```
┌──────────────────────────────────────────────────────────┐
│ UI layer (Compose screens + ViewModels)                  │
│   observes StateFlow<UiState>, sends user events          │
├──────────────────────────────────────────────────────────┤
│ Domain layer (pure Kotlin)                               │
│   models, calculators (pace, calories, splits),           │
│   GPS filter, use-cases                                    │
├──────────────────────────────────────────────────────────┤
│ Data layer                                               │
│   Repositories → Room DAOs, DataStore, Sensor sources,    │
│   Location client, Health Connect, (later) Firebase        │
├──────────────────────────────────────────────────────────┤
│ Service layer                                            │
│   TrackingService (foreground) — owns a live workout       │
└──────────────────────────────────────────────────────────┘
```

Rules:
- UI never touches sensors or DAOs directly — only ViewModels → repositories.
- Domain code has **no Android imports** → unit-testable on the JVM.
- The **TrackingService is the single source of truth** for a live workout; UI binds to it through `TrackingRepository` (a `StateFlow<TrackingState>`).

## 2. Package structure (single `:app` module for MVP)

```
com.pacely.app
├── PacelyApp.kt                 // @HiltAndroidApp, notification channels
├── MainActivity.kt              // single activity, Compose host
├── di/                          // Hilt modules (DB, location, dispatchers)
├── core/
│   ├── designsystem/            // theme, colors, typography, components
│   ├── util/                    // formatters (pace, distance, duration)
│   └── permissions/
├── domain/
│   ├── model/                   // Workout, TrackPoint, ActivityType, Split…
│   ├── tracking/                // GpsFilter, Kalman, DistanceCalculator, AutoPause
│   └── calc/                    // Calories, Cadence, Splits
├── data/
│   ├── db/                      // Room database, entities, DAOs
│   ├── prefs/                   // DataStore (profile, settings)
│   ├── sensors/                 // StepCounterSource, BarometerSource
│   ├── location/                // FusedLocationSource
│   └── repository/              // WorkoutRepository, StepRepository, TrackingRepository
├── service/
│   └── TrackingService.kt       // foreground service + notification
└── feature/
    ├── onboarding/
    ├── home/
    ├── record/                  // pre-run + live run screens
    ├── summary/
    ├── history/
    ├── stats/                   // Phase 2
    └── profile/
```

When the team grows, split into Gradle modules (`:core:*`, `:feature:*`) — the package layout above maps 1:1.

## 3. Data flow — recording a run

```
User taps START
  → RecordViewModel.start(type)
  → TrackingRepository.start() → startForegroundService(TrackingService)
TrackingService
  → creates Workout row (status = ACTIVE)
  → collects: FusedLocation (1 s), StepDetector/StepCounter, Barometer
  → GpsFilter → accepted TrackPoint → Room insert (immediately)
  → updates TrackingState (time, distance, pace, steps, points)
  → updates ongoing notification every second
UI (LiveRunScreen) collects TrackingState → draws stats + polyline
User taps STOP
  → service finalizes Workout (totals, encoded polyline) status = COMPLETED
  → stops itself → UI navigates to Summary(workoutId)
```

Crash/kill recovery: on app start, if a Workout with `status = ACTIVE` exists, offer **Resume** or **Save & finish**.

## 4. Libraries

| Purpose | Library |
|---|---|
| UI | Compose BOM, Material 3, Navigation-Compose, Lifecycle-Compose |
| DI | Hilt + hilt-navigation-compose |
| Async | Kotlin Coroutines / Flow |
| DB | Room (KSP) |
| Prefs | DataStore Preferences |
| Location | play-services-location (Fused Location — free, no key) |
| Maps | MapLibre Android SDK + Turf |
| Charts (Ph.2) | Vico |
| Health (Ph.2) | androidx.health.connect:connect-client |
| Background jobs | WorkManager (daily step snapshot, sync) |
| Testing | JUnit, Turbine, MockK, Compose UI test |

## 5. Threading

- Sensor + location callbacks → `callbackFlow` on `Dispatchers.Default`.
- Room writes on `Dispatchers.IO` (Room handles it with suspend DAOs).
- UI state exposed as `StateFlow` and collected with `collectAsStateWithLifecycle()`.
