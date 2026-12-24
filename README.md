<div align="center">

# Pacely

**Accurate running and walking tracking for Android — free maps, no account, your data stays on your phone.**

[![Release](https://img.shields.io/github/v/release/venkatbayanaboina/Pacely?include_prereleases&label=release&color=4F7BFF)](https://github.com/venkatbayanaboina/Pacely/releases/latest)
![Platform](https://img.shields.io/badge/platform-Android%208.0%2B-3DDC84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-2.4-7F52FF?logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white)

[**Download the APK**](https://github.com/venkatbayanaboina/Pacely/releases/latest) · [Features](#features) · [How it stays accurate](#how-it-stays-accurate) · [Build from source](#build-from-source)

</div>

<table>
  <tr>
    <td align="center" width="33%"><img src="docs/screenshots/home-light.png" alt="Home screen with today's steps and goal ring" width="250"><br><sub><b>Daily steps</b></sub></td>
    <td align="center" width="33%"><img src="docs/screenshots/home-dark.png" alt="Home screen in dark mode" width="250"><br><sub><b>Dark mode</b></sub></td>
    <td align="center" width="33%"><img src="docs/screenshots/history.png" alt="Workout history with route thumbnails" width="250"><br><sub><b>History</b></sub></td>
  </tr>
  <tr>
    <td align="center"><img src="docs/screenshots/workout.png" alt="Workout page with route map and stats" width="250"><br><sub><b>Route and stats</b></sub></td>
    <td align="center"><img src="docs/screenshots/speed.png" alt="Speed analysis with chart and speed zones" width="250"><br><sub><b>Speed analysis</b></sub></td>
    <td align="center"><img src="docs/screenshots/elevation.png" alt="Elevation climb, descent and chart" width="250"><br><sub><b>Elevation</b></sub></td>
  </tr>
</table>

<p align="center"><sub>Screenshots show demo data.</sub></p>

## Features

**Record runs and walks**
- Live distance, moving time, pace, speed (km/h or mph), steps, cadence and calories
- Live route on a full-screen map, with a Stats | Map switch
- Per-km (or per-mile) splits
- **Auto-pause** when you stop moving and auto-resume when you move again
- **Elevation** — climb and descent from the barometer, with GPS altitude as a fallback
- Keeps recording with the screen off or the app closed, with a live notification and timer
- Recovers an unfinished workout if the phone or app restarts mid-run

**Understand your workouts**
- Workout page with a large route map, splits and full details
- Speed analysis: average, minimum and maximum speed, time spent in each speed zone, speed chart
- Elevation chart over distance
- History with route thumbnails; delete with confirmation and Undo

**All-day steps**
- Daily step count and goal ring, without the app open
- Uses Google Play services' on-device step history when available, so steps are counted even while Pacely is closed
- Tap any day to see its steps, distance, calories and active time

**Designed to feel premium**
- Glass design in light and dark mode, with a theme switch on every screen
- Adjustable glass style and transparency, plus reduced-transparency and reduced-motion options
- Metric and imperial units

## How it stays accurate

| Problem | What Pacely does |
|---|---|
| GPS jitter adds fake distance | A Kalman-style filter rejects inaccurate and impossible fixes and ignores drift while you stand still |
| Weak GPS (tunnels, tall buildings) | Distance switches to your steps × stride length until GPS recovers |
| Shaking the phone counts as steps | During workouts, steps only count once they keep a steady rhythm (10 steps over 6 s), cadence is capped, and steps are ignored when GPS shows you aren't moving |
| Steps from overnight land on today | Daily totals roll over at midnight; steps from a gap go to the day they belong to |
| Stopping to talk inflates your time | Auto-pause stops the clock after 12 s without movement (8 s on a run) |
| GPS altitude is noisy | The barometer gives metre-level climb; readings are smoothed and small changes ignored |

## Privacy

- No account, no sign-in, no ads, no analytics
- Workouts, routes and steps are stored only on your phone
- The only network use is downloading map tiles from [OpenFreeMap](https://openfreemap.org)

**Permissions:** location (to record routes), physical activity (steps), notifications (live workout notification), and foreground service (to keep recording with the screen off).

## Install

1. Open the [latest release](https://github.com/venkatbayanaboina/Pacely/releases/latest) on your Android phone (Android 8.0 or newer).
2. Download the `.apk` file and open it.
3. Allow installing from this source when Android asks.

> Current releases are test builds. A Play Store version is planned.

## Tech stack

| Area | Libraries |
|---|---|
| Language and UI | Kotlin 2.4, Jetpack Compose, Material 3, [Haze](https://github.com/chrisbanes/haze) (glass blur) |
| Architecture | MVVM, Hilt, Kotlin coroutines and Flow, Navigation Compose |
| Storage | Room (workouts, track points, splits, daily steps), DataStore (settings) |
| Sensors | Hardware step counter and step detector, barometer, Fused Location Provider, Google Play services Recording API |
| Maps | [MapLibre](https://maplibre.org) with [OpenFreeMap](https://openfreemap.org) tiles — free, no API key |
| Background | Foreground service (location + health), WorkManager |

## Architecture

```
app/src/main/java/com/pacely/app/
├── core/       Design system (glass, theme, components), formatters, permissions
├── domain/     Pure Kotlin: models, GPS filter, step gate, auto-pause, elevation,
│               splits, calories, speed analysis, polyline codec
├── data/       Room database, DataStore, sensor and location sources, repositories
├── service/    TrackingService (foreground) and its live notification
├── feature/    onboarding · home · record · summary · history · profile · map
└── worker/     StepSyncWorker (keeps daily steps up to date)
```

All tracking maths lives in `domain/` with no Android dependencies, so it is covered by fast JVM unit tests.

## Build from source

**Requirements:** Android Studio (or JDK 17+ and the Android SDK). Gradle downloads everything else.

```bash
git clone https://github.com/venkatbayanaboina/Pacely.git
cd Pacely
./gradlew assembleDebug        # APK in app/build/outputs/apk/debug/
./gradlew installDebug         # install on a connected phone or emulator
./gradlew testDebugUnitTest    # unit tests
```

**Simulating a run on the emulator:** start a workout, then send a GPS point every second with `adb emu geo fix <longitude> <latitude>`. The emulator has no step sensor, so step features need a real phone.

## Roadmap

- [x] Workout recording, route maps, splits, history
- [x] All-day steps with on-device history
- [x] Auto-pause and elevation
- [ ] Pace-coloured route
- [ ] Weekly, monthly and yearly stats with personal records
- [ ] Health Connect sync
- [ ] Home-screen widget
- [ ] GPX export
- [ ] Play Store release

Detailed design notes are in [`docs/`](docs/00-overview.md), and progress is tracked in [`CHECKLIST.md`](CHECKLIST.md).
