# 05 — Database & Local Storage

Offline-first: **all data lives on the device** in Room (SQLite). The cloud (Phase 3) is only a backup/sync copy.

## 1. Room database `pacely.db` (version 1)

### `workouts`
| Column | Type | Notes |
|---|---|---|
| `id` | INTEGER PK autoinc | |
| `uuid` | TEXT unique | stable id for cloud sync / Health Connect |
| `type` | TEXT | `RUN`, `WALK` |
| `status` | TEXT | `ACTIVE`, `PAUSED`, `COMPLETED` |
| `title` | TEXT | "Morning Run" (editable) |
| `startTime` | INTEGER | epoch ms |
| `endTime` | INTEGER? | epoch ms |
| `movingTimeMs` | INTEGER | excludes pauses |
| `distanceM` | REAL | |
| `steps` | INTEGER | |
| `avgPaceSecPerKm` | REAL? | |
| `bestPaceSecPerKm` | REAL? | |
| `avgCadence` | INTEGER? | |
| `elevationGainM` | REAL | |
| `elevationLossM` | REAL | |
| `calories` | INTEGER | |
| `polyline` | TEXT? | encoded, simplified route |
| `notes` | TEXT? | |
| `syncedAt` | INTEGER? | Phase 3 |
| `deleted` | INTEGER (bool) | soft delete for sync |

Indexes: `startTime DESC`, `status`.

### `track_points`
| Column | Type | Notes |
|---|---|---|
| `id` | INTEGER PK autoinc | |
| `workoutId` | INTEGER FK → workouts.id ON DELETE CASCADE | indexed |
| `segment` | INTEGER | increments after each pause |
| `lat`, `lng` | REAL | filtered position |
| `altitude` | REAL? | barometer or GPS |
| `accuracy` | REAL | metres |
| `speed` | REAL | m/s |
| `cumulativeDistanceM` | REAL | for splits/charts |
| `timestamp` | INTEGER | epoch ms |

### `splits`
| `id` PK | `workoutId` FK | `index` | `distanceM` | `durationMs` | `paceSecPerKm` | `elevationDeltaM` |

### `daily_steps`
| Column | Type | Notes |
|---|---|---|
| `date` | TEXT PK | ISO `2026-12-22` (local date) |
| `steps` | INTEGER | |
| `distanceM` | REAL | steps × walking stride |
| `calories` | INTEGER | |
| `activeMinutes` | INTEGER | minutes with ≥ 60 steps |
| `goal` | INTEGER | goal on that day (history stays correct if goal changes) |

### Relations
```
workouts 1 ──< track_points
workouts 1 ──< splits
daily_steps (independent)
```

## 2. DAOs (key queries)
- `WorkoutDao`: `observeAll(): Flow<List<WorkoutSummary>>` (no polyline join heavy data), `observeById(id)`, `getActive()`, `insert`, `update`, `softDelete`, `monthlyTotals(): Flow<List<MonthTotal>>`, `totalsBetween(from,to)`.
- `TrackPointDao`: `insert(point)`, `observeForWorkout(id): Flow<List<TrackPoint>>`, `getForWorkout(id)`.
- `SplitDao`: `insertAll`, `forWorkout(id)`.
- `DailyStepsDao`: `upsert`, `observeDay(date)`, `observeRange(from,to)`.

## 3. DataStore (Preferences)
| Key | Type | Default |
|---|---|---|
| `onboarding_done` | Boolean | false |
| `name` | String | "" |
| `birth_year` | Int | — |
| `gender` | String | "unspecified" |
| `height_cm` | Float | 170 |
| `weight_kg` | Float | 70 |
| `units` | String | `METRIC` |
| `daily_step_goal` | Int | 8000 |
| `stride_walk_m` / `stride_run_m` | Float | auto from height |
| `auto_pause` | Boolean | true |
| `keep_screen_on` | Boolean | false |
| `audio_cues` | Boolean | false (Ph.2) |
| `step_baseline`, `step_baseline_date`, `last_counter_value` | Long/String | step counter bookkeeping |

## 4. Migrations & safety
- `exportSchema = true`, schemas committed in `app/schemas/` → write `Migration` objects + `MigrationTestHelper` tests for every version bump. **Never** use `fallbackToDestructiveMigration()` in release builds (users would lose runs).
- Back up: enable Android Auto Backup for the DB + DataStore (`android:fullBackupContent` rules) so reinstall restores history.

## 5. Data size estimate
1 Hz × 1 h run = 3 600 points × ~60 bytes ≈ 216 KB/hour. 300 runs/year ≈ 65 MB → offer "compact old workouts" (drop raw points older than 1 year, keep polyline) in Phase 3.

## 6. Export
- GPX 1.1 export per workout (Phase 2) built from `track_points` → share via `FileProvider`.
- "Export all data" (JSON zip) + "Delete all data" in Privacy settings (Play policy / GDPR friendly).
