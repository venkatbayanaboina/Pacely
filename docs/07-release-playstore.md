# 07 — Permissions, Privacy, QA & Play Store Release

## 1. Manifest permissions

| Permission | Why | When requested |
|---|---|---|
| `ACTIVITY_RECOGNITION` | Step counter / detector (runtime on Android 10+) | Onboarding |
| `ACCESS_FINE_LOCATION` + `ACCESS_COARSE_LOCATION` | Route & distance | Onboarding / before first workout |
| `POST_NOTIFICATIONS` | Workout notification (Android 13+) | Onboarding |
| `FOREGROUND_SERVICE` | Live tracking | normal |
| `FOREGROUND_SERVICE_LOCATION` | FGS type location (Android 14+) | normal |
| `FOREGROUND_SERVICE_HEALTH` | FGS type health (Android 14+) | normal |
| `HIGH_SAMPLING_RATE_SENSORS` | Accelerometer fallback at >200 Hz (only if needed) | normal |
| `WAKE_LOCK` | Keep CPU during tracking (used by FGS/WorkManager) | normal |
| `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` | One-tap exemption so Doze/OEM savers don't stop a workout (asked from pre-run card / Profile) | system dialog |
| `POST_PROMOTED_NOTIFICATIONS` | Android 16 Live Update for the workout notification | normal |
| `INTERNET`, `ACCESS_NETWORK_STATE` | Map tiles | normal |
| Health Connect permissions | Phase 2 | Settings → Health Connect |

**Not requested**: `ACCESS_BACKGROUND_LOCATION` — the foreground service started while the app is visible covers tracking with screen off. This avoids the hardest Play review.

## 2. Privacy
- Privacy policy hosted for free (GitHub Pages / Google Sites). Must cover: location, activity, health data, what is stored, sharing (none), deletion, contact.
- In-app link in onboarding + About.
- **Data safety form** (Play Console):
  - Location (precise) — collected, not shared, processed on device, optional cloud backup (Ph.3).
  - Health & fitness (steps, exercise) — collected, not shared.
  - App activity / crash logs — Crashlytics (collected, not shared).
  - Data encrypted in transit (Ph.3), users can request deletion.

## 3. Play Console declarations
- **Health apps declaration** (App content → Health apps): category Fitness.
- **Foreground service permissions declaration**: for `location` and `health` types — short description + video (screen recording: start workout → screen off → notification shows live tracking).
- **Battery optimisation exemption**: Play restricts `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`. Justification: "Core feature is recording workouts with GPS while the screen is off; Doze/OEM battery savers stop the tracking foreground service mid-workout." Asked only after explaining why, never at launch, and the user can decline. If review rejects it, switch `BatteryOptimization.request` to the settings list (no permission needed).
- **Health Connect** declaration (Phase 2) listing each data type and why.
- Content rating questionnaire (IARC) → Everyone.
- Target audience: 13+ (avoid "Designed for Families" complexity).
- Ads: declare "No ads" (unless added).

## 4. Build & signing
- Release `.aab` via `./gradlew bundleRelease`.
- **Play App Signing** enabled; keep the upload keystore + passwords in a password manager and an offline backup (never commit them).
- `isMinifyEnabled = true`, `isShrinkResources = true`, R8 rules for MapLibre/Room/Hilt.
- `versionCode` increments every upload; `versionName` semver `1.0.0`.
- Target the API level Play requires at upload time (currently 35+; project uses 36).

## 5. Quality assurance

### Automated
- Unit tests: domain calculators, GPS filter, step baseline (CI on every push — GitHub Actions free).
- Room DAO tests (instrumented), migration tests.
- Compose UI tests for Home, Record flow, History.
- Lint + Detekt/ktlint clean.

### Manual device matrix (minimum)
| Device type | Why |
|---|---|
| Pixel (Android 15/16) | Reference |
| Samsung mid-range | Most common brand |
| Xiaomi/Redmi or Realme/Oppo/Vivo | Aggressive background killing |
| Android 8–9 low-end phone | minSdk, performance |
| Phone without step sensor / barometer | Fallbacks |

### Field test protocol
1. 1 000 manually counted steps (walk) → error ≤ 2 %.
2. 400 m athletics track, 5 laps → distance error ≤ 1–2 %.
3. Known 5 km road route → ≤ 2 %.
4. 60-minute run with screen off → no gaps, battery ≤ 8 %/h.
5. Force-kill app mid-run → resume flow works, no data lost.
6. Airplane mode → tracking works, map shows offline state.
7. Under bridges / tall buildings → step-based gap filling.

### Performance targets
- Cold start < 1.5 s on mid-range; Baseline Profile added before launch.
- No ANRs, crash-free users ≥ 99.5 % (Android vitals).

## 6. Release process
1. Create Play developer account (one-time US$25, identity verification takes days).
2. Store listing: app name (≤ 30 chars), short description (≤ 80), full description (≤ 4000), icon 512×512, feature graphic 1024×500, ≥ 4 phone screenshots, privacy policy URL.
3. **Internal testing** track → team.
4. **Closed testing** — new personal developer accounts must run a closed test with **≥ 12 testers opted in for 14 continuous days** before production access.
5. Apply for production → staged rollout 10 % → 50 % → 100 %, watching Android vitals & Crashlytics.

## 7. Post-launch
- Respond to reviews, monthly updates, keep targetSdk current each year (Play deadline every August).
