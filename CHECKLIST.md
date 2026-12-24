# Pacely — Build Checklist

> Status 2026-12-22: Phase 0 + most of Phase 1 built. Verified on Pixel 8 emulator (API 34): onboarding → home → record a simulated GPS run → summary map → history. 14 unit tests pass.

Work top to bottom. Tick `[x]` when done. Design references live in [docs/](docs/00-overview.md).

## Phase 0 — Project setup
- [x] 0.1 Gradle project: Kotlin, Compose, version catalog, minSdk 26 / target 36
- [x] 0.2 Dependencies: Hilt, Room (KSP), DataStore, Navigation, Lifecycle, Play Services Location, MapLibre
- [x] 0.3 Package structure per [01-architecture](docs/01-architecture.md)
- [x] 0.4 `.gitignore`, `git init`, README — repo on GitHub (venkatbayanaboina/Pacely), release v0.1.0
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
- [x] 1.17 Crash recovery: sticky-restart auto-restore (active + paused), interrupted notification, Home Resume/Finish card — kill-mid-run verified on emulator (API 34)
- [x] 1.17a Battery-optimisation exemption prompt (pre-run card + Profile row)
- [x] 1.17c Live steps from step detector + counter fusion; "—" when unavailable
- [x] 1.17d Workout notification: main section, chronometer, Android 16 Live Update chip
- [x] 1.17e Appearance setting (Auto / Light / Dark), baseline-aligned units, m:ss pace
- [ ] 1.17f Verify Live Update chip on an Android 16 phone; verify live steps on a real phone
- [ ] 1.17b Real-device check on Xiaomi/Samsung with OEM savers on; per-OEM guide (Autostart etc.)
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
- [x] 1.39 Fix crash after long workouts: route polylines were joined with `|`, which is also a valid encoded-polyline character → decoder read past the end on Home/History/Summary. New `2:`+`,` format, crash-proof decoder, startup repair of old routes from track points (PolylineLongWalkTest)
- [x] 1.40 Settings button on the live workout screen (units, appearance, keep-screen-on, All settings → Profile while recording continues)
- [x] 1.41 Workout detail: 420 dp map + tap-to-expand full-screen map; Speed card (avg/max/min speed, time at top speed, stopped time, speed-over-time chart, time in speed zones) from track points (SpeedAnalysisTest); pace labelled min/km everywhere
- [x] 1.42 Delete confirmation on swipe + app-wide Undo snackbar (fixes Undo restoring an off-screen card); light/dark button on Home, History, Profile; Profile moved out of the bottom bar (opens from the avatar, has Back); tap a day in "This week" to see its steps, distance, calories, active minutes; speed in km/h (mph) on the live screen and workout page
- [x] 1.43 Glass upgrade (docs/08 §6 2.1–2.5): Settings → Appearance (Theme, Glass style Clear/Frosted/Tinted/Solid, Transparency slider with live preview, Colour glow, Background blur, Reduce transparency, Reduce motion; glass style also in the workout sheet); cards blur the background (Android 12+); 4 drifting orbs (2 ticks/s, off on the live screen) + scroll parallax; top-edge highlight, inner glow, outside-only soft shadow (API 28+); data palette, darker tertiary text, speed gradient, flat Ember for chips/toggles/avatar, one-hue week bars with goal check
- [x] 1.45 Dark-mode and settings polish (docs/08 §7): theme-aware accent and data colours (lighter on dark); sliding sun/moon theme switch (no yellow on dark); richer dark glass (stronger background glows, saturation boost, top-left sheen, rim-lit edge); solid colour icon tiles with white glyphs in settings, prompts and onboarding; replaced restroom/cake/sun/clock icons; settings split into Personal, Body & stride, Goals & units, During workouts, Appearance, Accessibility, About with subtitles and roomier rows; Home header reflowed
- [x] 1.46 Phone location check: the Record screen asks with Google's "Turn on location?" dialog on arrival and when you tap Start; "Location is off" card and GPS pill; asks again if location is switched off mid-workout, with a "Turn on" banner; Location row in settings (permission or switch)
- [x] 1.47 No placeholder flash at start-up: the splash stays until Home has its real data (at most 1 s after launch; other first screens don't wait), and Home fades its content in once loaded instead of showing defaults (no name, 8,000 goal) first (docs/08 §7)
- [x] 1.48 Step accuracy: steps from an overnight gap (no reading since the evening before) no longer land on today; daily totals come from Google Play services' Recording API when available (records while Pacely is closed, 10 days); workout steps pass a shake filter (`StepGate`: bursts must keep a rhythm for 10 steps / 6 s, cadence capped at 200 walk / 260 run spm, ignored while good GPS shows no movement for 20 s)
- [x] 1.49 Auto-pause (on by default, switch in workout sheet + settings): pauses after 12 s still (8 s run, 30 s on phones without a step detector), clock frozen from the last movement, resumes on counted steps or real GPS movement (≥0.6 m/s), GPS drift ignored while paused; elevation from the barometer (GPS altitude fallback) with smoothing + threshold, live climb on the stats page, Elevation section with chart on the workout page (ft in imperial); map stats bar in equal columns with dividers; map page no longer swipes away on pinch/pan (swipe only from the stats page, Stats | Map switch)
- [ ] 1.44 UI upgrade leftovers (docs/08 §6): shared `PacelyTopBar` with blurred status strip (2.6); real-device performance check with card blur on a low-end Android 12 phone (2.7)

## Phase 2 — v1.0 (launch)
- [x] 2.1 Auto-pause (see 1.49)
- [ ] 2.2 Barometer elevation + splits elevation — elevation done (1.49); per-split elevation still to do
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
