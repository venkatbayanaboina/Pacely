# 06 — Backend & Integrations

## 1. Strategy

| Phase | Backend | Cost |
|---|---|---|
| 1 (MVP) | **None** — everything on device | ₹0 |
| 2 (v1.0) | **Health Connect** (on-device Google health store) + Android Auto Backup | ₹0 |
| 3 | **Firebase** (Auth + Firestore + Crashlytics + Analytics) on the free Spark plan | ₹0 until large scale |

Why no server first: the core value (accurate tracking) runs on the phone; a backend adds cost, privacy obligations and delays launch. The data layer is designed (uuid, `syncedAt`, `deleted`) so sync can be added without schema rewrites.

## 2. Health Connect (Phase 2)

- Library: `androidx.health.connect:connect-client`.
- **Write**: `StepsRecord` (per workout + daily), `ExerciseSessionRecord` (type RUNNING / WALKING, with `ExerciseRoute`), `DistanceRecord`, `TotalCaloriesBurnedRecord`, `ElevationGainedRecord`.
- **Read** (optional): `HeartRateRecord` (from watches) to show HR on summaries, `WeightRecord` to prefill profile.
- Use `clientRecordId = workout.uuid` so re-sync is idempotent.
- Needs a permissions rationale activity (`ACTION_SHOW_PERMISSIONS_RATIONALE`) + privacy policy, and the **Health Connect declaration form** in Play Console.
- Check availability: `HealthConnectClient.getSdkStatus()`; Android 14+ has it built-in, older devices install the app.

## 3. Firebase (Phase 3)

### Services
- **Firebase Auth**: Google Sign-In + email; anonymous users can upgrade later.
- **Cloud Firestore**: backup & multi-device sync.
- **Crashlytics** (add in Phase 2 already — free, essential for quality).
- **Analytics**: screen views, workout_started/completed (no location data!).
- Optional **Cloud Storage** for share images; **Cloud Functions** (needs Blaze plan — avoid initially).

### Firestore data model
```
users/{uid}
  profile: { name, heightCm, weightKg, units, goal, createdAt }
users/{uid}/workouts/{workoutUuid}
  { type, title, startTime, endTime, movingTimeMs, distanceM, steps,
    avgPace, elevationGainM, calories, polyline, notes,
    updatedAt, deleted }
users/{uid}/dailySteps/{yyyy-MM-dd}
  { steps, distanceM, calories, goal, updatedAt }
```
- Raw `track_points` are **not** uploaded (size + privacy) — the simplified `polyline` is enough to redraw the route.

### Security rules
```
rules_version = '2';
service cloud.firestore {
  match /databases/{db}/documents {
    match /users/{uid}/{document=**} {
      allow read, write: if request.auth != null && request.auth.uid == uid;
    }
  }
}
```

### Sync algorithm (WorkManager `SyncWorker`, unmetered or any network, every 6 h + after each workout)
1. Push: local rows where `updatedAt > syncedAt` → Firestore `set(merge)`; set `syncedAt`.
2. Pull: Firestore docs where `updatedAt > lastPullTime` → upsert locally (last-write-wins by `updatedAt`).
3. Deletes propagate via `deleted = true` tombstones.

### Free-tier capacity (Spark)
50k reads / 20k writes / 20k deletes per day, 1 GiB storage → roughly a few thousand daily active users. Upgrade to Blaze (pay-as-you-go) only when needed; set a budget alert.

## 4. Other integrations (later)
- **Wear OS** companion via Data Layer API.
- **Strava upload** (OAuth, free API) — optional.
- **Audio cues**: Android `TextToSpeech` (free, on-device).

## 5. Privacy principles
- Location never leaves the device unless the user enables cloud backup.
- Privacy zones (hide start/end 200 m) before any sharing.
- In-app "Delete my account & data" (required by Play when accounts exist).
