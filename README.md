# Pacely — running & walking tracker (Android)

Native Kotlin + Jetpack Compose app that uses the phone's sensors (hardware step counter, step detector, fused GPS) for accurate steps, distance, pace and route maps. Maps are 100 % free (MapLibre + OpenFreeMap, no API key).

- Design docs: [docs/](docs/00-overview.md)
- Build checklist: [CHECKLIST.md](CHECKLIST.md)

## Build & run
Requirements: JDK 17+, Android SDK (compile SDK 37.2 is downloaded automatically by Gradle).

```bash
./gradlew assembleDebug          # build APK → app/build/outputs/apk/debug/
./gradlew testDebugUnitTest      # unit tests (GPS filter, polyline, steps, splits)
./gradlew installDebug           # install on a connected device/emulator
```

Simulate a run on the emulator: start a workout, then send GPS points with
`adb emu geo fix <lng> <lat>` once per second.

## Structure
```
app/src/main/java/com/pacely/app/
  core/       design system, formatters, permissions
  domain/     pure-Kotlin models, GPS filter (Kalman), calculators, polyline codec
  data/       Room DB, DataStore, sensor & location sources, repositories
  service/    TrackingService (foreground, location|health) + notification
  feature/    onboarding, home, record, summary, history, profile, map
  worker/     StepSyncWorker (keeps daily steps updated)
```
