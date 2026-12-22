# Pacely — Build Checklist

> Status 2026-12-22: Phase 0 + most of Phase 1 built. Verified on Pixel 8 emulator (API 34): onboarding → home → record a simulated GPS run → summary map → history. 14 unit tests pass.

Work top to bottom. Tick `[x]` when done. Design references live in [docs/](docs/00-overview.md).

## Phase 0 — Project setup
- [x] 0.1 Gradle project: Kotlin, Compose, version catalog, minSdk 26 / target 36
- [x] 0.2 Dependencies: Hilt, Room (KSP), DataStore, Navigation, Lifecycle, Play Services Location, MapLibre
- [x] 0.3 Package structure per [01-architecture](docs/01-architecture.md)
- [ ] 0.4 `.gitignore`, `git init`, README — files + repo created; **first commit not made yet**
- [x] 0.5 Project builds (`./gradlew assembleDebug`)

## Phase 1 — MVP

### Design system ([02-frontend-ui](docs/02-frontend-ui.md) §1)
- [x] 1.1 Theme v2: warm-glass colours (light/dark), Space Grotesk + Inter bundled, radius/spacing/motion tokens
- [x] 1.2 Components: glass surfaces (Haze blur on nav), buttons, SegmentedToggle, GoalRing, GpsPill, StatTile, MetricChip…
- [x] 1.2a Production forms: pickers in sheets, validation + error semantics, locale units, comma decimals, IME-pinned CTA
- [x] 1.2b UI/UX review applied to every screen; light + dark checked on emulator
- [x] 1.3 Formatters: distance, pace, duration, steps

### Data layer ([05-database](docs/05-database.md))
- [x] 1.4 Room entities: workouts, track_points, splits, daily_steps
- [x] 1.5 DAOs + database + Hilt module (schema export on)
- [x] 1.6 DataStore UserPreferences (profile, units, goal, strides, step bookkeeping)
- [x] 1.7 Repositories: WorkoutRepository, StepRepository, UserPrefsRepository

### Tracking engine ([03-sensors-tracking](docs/03-sensors-tracking.md))
- [x] 1.8 Domain models (ActivityType, TrackingState, GpsMode…)
- [x] 1.9 GpsFilter (accuracy, Kalman, outlier, min-movement) + unit tests
- [x] 1.10 Distance/pace/cadence/calorie/split calculators + unit tests
- [x] 1.11 Polyline encode/decode + simplify
- [x] 1.12 StepCounterSource / StepDetectorSource (callbackFlow)
- [x] 1.13 FusedLocationSource (callbackFlow, 1 Hz high accuracy)
- [x] 1.14 TrackingService (foreground, location|health, notification with Pause/Resume)
- [x] 1.15 TrackingRepository (StateFlow + start/pause/resume/stop intents)
- [ ] 1.16 Step-based distance fallback when GPS weak — implemented, **needs real-device test** (emulator has no step sensor)
- [ ] 1.17 Crash recovery (ACTIVE workout → resume/finish) — implemented, **needs kill-mid-run test**
- [ ] 1.18 All-day step counting with daily baseline + midnight rollover — implemented + unit-tested, **needs real-device test**

### Maps ([04-maps](docs/04-maps.md))
- [x] 1.19 MapLibre Compose wrapper with lifecycle forwarding
- [x] 1.20 Live route source/layers (casing + line, segments)
- [x] 1.21 Fit-to-bounds + start/finish markers for summary
- [x] 1.22 Dark style switch, attribution visible (both verified on emulator)

### Screens ([02-frontend-ui](docs/02-frontend-ui.md) §3)
- [x] 1.23 Navigation graph + bottom bar
- [x] 1.24 Onboarding (intro pager + 4-step wizard with progress)
- [x] 1.25 Permissions screen
- [x] 1.26 Profile setup (About → Body → Goal steps)
- [x] 1.27 Home dashboard (goal ring, week bars, last workout)
- [x] 1.28 Record: pre-run (map, Run/Walk, GPS indicator, START)
- [x] 1.29 Countdown
- [x] 1.30 Live run: stats page + map page, pause/resume, hold-to-finish, lock
- [x] 1.31 Summary (map, stat grid, splits, save/discard)
- [x] 1.32 History list (month groups, thumbnails, swipe delete + undo)
- [x] 1.33 Workout detail
- [x] 1.34 Profile & settings (units, goal, strides, keep screen on, about/attribution)

### MVP verification
- [x] 1.35 Unit tests green
- [ ] 1.36 Field test: steps (1 000), 400 m track, screen-off 30 min run, kill & resume
- [ ] 1.37 Tested on ≥ 3 physical devices
- [ ] 1.38 UI polish follow-ups: Baseline Profile module, 1.3× font-scale pass, release-build jank check (GPU profiler), Lottie success animation, History sparkline

## Phase 2 — v1.0 (launch)
- [ ] 2.1 Auto-pause
- [ ] 2.2 Barometer elevation + splits elevation
- [ ] 2.3 Pace-coloured route (lineGradient)
- [ ] 2.4 Stats screen (week/month/year charts, PRs)
- [ ] 2.5 Health Connect write (steps, sessions, route) + read heart rate
- [ ] 2.6 Glance home-screen widget
- [ ] 2.7 Audio cues (TextToSpeech every km)
- [ ] 2.8 GPX export + share image
- [ ] 2.9 Crashlytics
- [ ] 2.10 Auto stride calibration
- [ ] 2.11 OEM battery-optimisation guide
- [ ] 2.12 Accessibility pass (TalkBack, font scale 200 %, contrast)
- [ ] 2.13 Baseline Profile, R8 release build tested
- [ ] 2.14 CI (GitHub Actions: lint + unit tests + assemble)

## Release ([07-release-playstore](docs/07-release-playstore.md))
- [ ] R.1 Final app name, package id, icon, feature graphic, screenshots
- [ ] R.2 Privacy policy published
- [ ] R.3 Upload keystore created & backed up
- [ ] R.4 Play developer account verified
- [ ] R.5 Data safety, Health apps, FGS declaration (with video), content rating
- [ ] R.6 Internal testing
- [ ] R.7 Closed testing: 12+ testers × 14 days
- [ ] R.8 Production staged rollout

## Phase 3 — Growth
- [ ] 3.1 Firebase Auth + Firestore sync ([06-backend](docs/06-backend.md))
- [ ] 3.2 Account & data deletion in-app
- [ ] 3.3 Activity Recognition auto-detect
- [ ] 3.4 Achievements, streaks, personal records
- [ ] 3.5 Training plans
- [ ] 3.6 Wear OS companion
- [ ] 3.7 Offline map regions, privacy zones, heatmap
