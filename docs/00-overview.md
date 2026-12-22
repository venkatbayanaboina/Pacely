# 00 — Product Overview

> Working name: **Pacely** (package `com.pacely.app`). The name and package can be changed any time **before the first Play Store upload** — after that the package id is permanent.

## 1. Vision

A professional, battery-friendly Android running & walking tracker that uses the phone's own sensors to give **accurate** steps, distance, pace, elevation and route maps — fully usable **offline and for free** (no paid APIs).

## 2. Target users

| Persona | Needs |
|---|---|
| Daily walker | Step count all day, daily goal, streaks, simple stats |
| Casual runner | Start/stop a run, live pace & distance, route map, history |
| Serious runner | Splits, cadence, elevation, pace-coloured map, trends, export (GPX) |

## 3. Feature scope by phase

### Phase 1 — MVP (offline, no account)
- All-day step counting (hardware step counter) + daily goal ring
- Record a workout: **Run / Walk** — live time, distance, pace, steps, cadence
- Live route on a free map (MapLibre + OpenFreeMap)
- Pause / resume / stop, workout survives app being killed (foreground service + Room)
- Workout summary screen (map, stats, splits)
- Workout history list with route thumbnails
- Onboarding + permissions flow, profile (weight, height, stride, units)

### Phase 2 — v1.0 (Play Store launch)
- Auto-pause, per-km/mile splits, elevation (barometer), calories
- Pace-coloured route, start/finish markers
- Weekly / monthly statistics with charts
- Health Connect sync (write steps + exercise sessions, read heart rate)
- Home-screen step widget, audio cues every km
- GPX export / share image of run
- Dark mode, localization-ready strings

### Phase 3 — Growth
- Account + cloud backup (Firebase free tier)
- Activity Recognition auto-detect (walk/run), achievements & streaks
- Training plans, personal records, Wear OS companion
- Offline map regions, privacy zones

## 4. Key technical decisions

| Area | Decision | Why |
|---|---|---|
| Platform | Native Android, Kotlin | Best sensor accuracy, background reliability, battery |
| UI | Jetpack Compose + Material 3 | Modern, fast to build, Google-recommended |
| Architecture | MVVM + clean layers, Hilt DI | Testable, scalable |
| Local data | Room + DataStore | Offline-first, crash-safe |
| Maps | MapLibre + OpenFreeMap tiles | Free, no API key, no billing |
| Background | Foreground service (`location` + `health`) | Required on Android 14+ for continuous tracking |
| Health data | Health Connect (Phase 2) | Play policy expectation for fitness apps |
| Backend | None in MVP; Firebase free tier in Phase 3 | Ship faster, zero cost |
| Min / target SDK | minSdk 26 (Android 8.0), target/compile 36 | ~97% devices, Play requirement |

## 5. Document map

| File | Covers |
|---|---|
| [01-architecture.md](01-architecture.md) | Layers, packages, data flow, DI, threading |
| [02-frontend-ui.md](02-frontend-ui.md) | Design system + every screen in detail |
| [03-sensors-tracking.md](03-sensors-tracking.md) | Step counter, GPS, filters, formulas, service |
| [04-maps.md](04-maps.md) | Free mapping, route drawing, thumbnails |
| [05-database.md](05-database.md) | Room schema, DAOs, preferences |
| [06-backend.md](06-backend.md) | Health Connect, cloud sync, Firebase design |
| [07-release-playstore.md](07-release-playstore.md) | Permissions, privacy, QA, Play Store release |
| [../CHECKLIST.md](../CHECKLIST.md) | Step-by-step build checklist |
