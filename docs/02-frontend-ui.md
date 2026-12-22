# 02 — Frontend / UI Design

## 1. Design system (v2 — "warm glass")

Code: `core/designsystem/` — `Theme.kt` (tokens), `Glass.kt` (surfaces), `Components.kt`, `Forms.kt`.

### Colour
| Token | Light | Dark | Use |
|---|---|---|---|
| Ember (primary) | `#FF5B2E` | `#FF7A4D` | brand, active states, route line |
| CTA gradient | `#FF7A3D → #FF3D5E` | same | primary buttons, Record button, goal ring, selected chips |
| Background | gradient `bgTop → bgBottom` + 2 blurred orbs (warm top-left, indigo bottom-right) | deep navy gradient | every screen (`GradientBackground`) |
| Success / Warning / Info | Green / Amber / Blue | lighter variants | GPS pill, banners, metric icons |
| Text | onBackground / onSurfaceVariant / `textTertiary` | — | 3-level hierarchy |

Appearance: Profile → Goals & preferences → **Auto / Light / Dark** (`ThemeMode`, stored in DataStore). Use `Pacely.isDark`, never `isSystemInDarkTheme()`, so the map style and status-bar icons follow the user's choice.

`surfaceTint` is transparent (no Material purple wash). Root `LocalContentColor = onBackground` so plain `Text` is correct in dark mode.

### Typography (bundled variable fonts, OFL)
- **Space Grotesk** — display, headline, all big numbers. **Inter** — titles, body, labels.
- Numbers always use `fontFeatureSettings = "tnum, lnum"` (tabular, so live stats don't jitter) — but **only on numbers**: tabular spacing widens hyphens/colons in words ("On - device").
- Value + unit pairs ("8:06 /km", "12 kcal") use `ValueWithUnit`, aligned on the text **baseline**.
- Pace is written `m:ss /km` (e.g. `5:32 /km`), never with ′ ″ quote marks.
- Special styles: `PacelyType.metricHero` 104 sp (live distance), `countdown` 200 sp, `numericBody`.
- Labels for stats: UPPERCASE, letter-spaced, `textTertiary`.

### Spacing, radius, motion
- Gutter 20 dp, card gap 12, card padding 20. `bottomNavClearance()` = 96 dp + system nav inset.
- Radius: 8 / 12 / 16 / 24 (cards) / 32 (sheets, dock).
- Motion: 120 / 240 / 400 ms, standard + emphasized easing (`Motion`). Press feedback = spring scale 0.96 (`pressScale`) + haptic on primary actions. Tab change = fade-through; Summary slides in.

### Glass rules
1. **Real blur only on the floating nav bar** (Haze 2.3: NavHost is the `hazeSource`). Blur everywhere is expensive and is what causes lag.
2. Cards = `Modifier.glass()`: frosted translucent fill + top-light/bottom-dark gradient hairline border. No shadow on translucent fills (it shows through as a grey box); shadow only on opaque/strong glass.
3. Over the MapLibre GL view, use `strong = true` (tint only — blur can't sample a SurfaceView).
4. Battery-saver on → blur falls back to tint automatically.
5. Hero numbers on the live run sit on a solid area, not glass, for sunlight legibility.

### Components
`PrimaryButton` (56 dp gradient pill, loading state, haptic) · `SecondaryButton` · `RoundActionButton` (gradient / solid, pulsing ring) · `HoldToStopButton` · `SegmentedToggle` (sliding gradient indicator) · `GlassChip` · `GlassCard` · `StatTile` · `MetricChip` · `GoalRing` (gradient sweep, 900 ms) · `GpsPill` · `RouteThumbnail` · `PageDots` · `StepProgress` · `SectionLabel` · `SettingsRow` · `EmptyState` · `IconTile`.

### Forms (production rules) — `Forms.kt`, `core/ui/ProfileEditors.kt`
- Label **above** the field, never placeholder-only. Support/error line below, animated; error also exposed to TalkBack (`semantics { error() }`).
- Validate on Continue/Save, then live as the user fixes it. CTA stays enabled and explains what's wrong (no silently disabled buttons).
- Bounded numbers use **pickers, not keyboards**: wheel pickers (snap + haptic tick) in bottom sheets for birth year, height (cm or ft+in), weight (0.5 kg / 1 lb).
- Free numbers (stride) accept `,` or `.` decimal separators; units follow the device locale by default (US/LR/MM → imperial) and are chosen *before* body metrics.
- Text fields set autofill `contentType`, IME action, `maxLength` with a counter shown from 80 %.
- Ranges: name ≤ 30; age 13–100; height 120–230 cm; weight 30–250 kg; stride walk 0.30–1.50 m, run 0.50–2.50 m.
- Primary CTA pinned above the keyboard (`imePadding`). Back never discards data silently (Summary asks Save/Discard).
- Sheets are opaque `surface` (no ghosting through content).

### Performance budget
- Live run recomposes only the stats (`LiveStats` @Immutable primitives); the route list is copied only when `routeVersion` changes.
- Map: GeoJSON built off the main thread, camera only re-centres when the dot leaves the middle 40 %; style re-set only on theme change.
- Polylines decoded in ViewModels (`flowOn(Default)`); thumbnails drawn with `drawWithCache`.
- `profileinstaller` included; TODO: Baseline Profile module before release.

### Accessibility
- Touch targets ≥ 48 dp; contrast ≥ 4.5:1 for text (glass fills are ≥ 70 % opaque behind text).
- Every icon-only button has a content description; hold-to-finish announces "press and hold".
- Font scaling: a 1.3× font-scale pass is still TODO (checklist 1.38).

## 2. Navigation map

```
Splash ─► Onboarding (first launch only) ─► Permissions ─► Profile setup
                                                              │
                                                              ▼
            ┌───────────────── Bottom navigation ──────────────────┐
            │   Home        Record (FAB-style centre)   History   Profile │
            └───────────────────────────────────────────────────────┘
Home ─► Stats (Ph.2)
Record ─► Pre-run ─► Countdown 3-2-1 ─► Live run ◄──► Live map (swipe)
                                          └─► Summary ─► (save) ─► History
History ─► Workout detail (same layout as Summary)
Profile ─► Settings ─► Units / Goal / Audio cues / Privacy / About
```

Bottom bar: 4 destinations — **Home**, **Record**, **History**, **Profile**. Record is visually emphasised (filled orange pill). Bottom bar is hidden on Live run, Countdown and Summary.

---

## 3. Screens in detail

### 3.1 Splash
- Android 12+ SplashScreen API: orange background, white logo (stylised running "P"). Max 1 s.

### 3.2 Onboarding (3 pages, horizontal pager)
```
┌──────────────────────────┐
│                 Skip     │
│                          │
│      [illustration]      │
│                          │
│   Track every step       │
│   Accurate steps using   │
│   your phone's sensors.  │
│                          │
│        ● ○ ○             │
│ [        Next         ]  │
└──────────────────────────┘
```
Pages: 1) "Track every step" 2) "Map your runs" 3) "Your data stays on your phone".

### 3.3 Permissions (one screen, step-by-step cards)
Each card: icon, title, why we need it, status chip (Granted ✓ / Allow button).
1. **Physical activity** — "to count your steps" (`ACTIVITY_RECOGNITION`)
2. **Location – precise, while using app** — "to map your route and measure distance"
3. **Notifications** — "to show your live workout in the notification"
4. **Battery optimisation** (optional) — "keep tracking reliable on some phones" → opens system setting
Footer: `[Continue]` (enabled once 1 & 2 granted; user may also "Skip for now" — features degrade gracefully).
If a permission is permanently denied → button becomes "Open settings".

### 3.4 Profile setup
Fields: Name (optional), Gender (optional – for calories), Birth year, Height (cm / ft-in), Weight (kg / lb), Units toggle (km / mi), Daily step goal (slider, default 8 000). Stride length auto-computed (height × 0.415 walking, × 0.65 running), editable in Settings later.

### 3.5 Home (Dashboard)
```
┌──────────────────────────────┐
│ Good morning, Ravi     ⚙     │
│ Tue, 22 Dec                  │
│ ┌──────────────────────────┐ │
│ │        ◜‾‾‾‾‾◝           │ │
│ │       (  6 482  )        │ │  ← GoalRing, steps today
│ │        ◟_____◞           │ │
│ │     of 8 000 steps       │ │
│ │ 4.6 km   212 kcal  58 min│ │  ← distance / calories / active minutes
│ └──────────────────────────┘ │
│ This week                    │
│ ▂ ▅ ▇ ▃ ▆ ▁ ░   M T W T F S S │  ← 7 bars of daily steps, today highlighted
│                              │
│ Last workout                 │
│ ┌──────────────────────────┐ │
│ │ [route]  Morning Run     │ │
│ │          5.2 km · 28:40  │ │
│ │          5'31"/km        │ │
│ └──────────────────────────┘ │
│ [   ▶  Start a workout    ]  │
├──────────────────────────────┤
│ Home  Record  History Profile│
└──────────────────────────────┘
```
- If an unfinished workout exists → top banner "You have an unfinished workout · Resume / Finish".
- If step sensor missing → ring card shows "Your phone has no step sensor – steps are estimated" info chip.

### 3.6 Record — Pre-run
```
┌──────────────────────────────┐
│ [   full-screen map, user    │
│     location dot, centred ]  │
│                              │
│  GPS ▮▮▮ Good                │  ← GpsSignalIndicator (top-left)
│                              │
│ ┌──────────────────────────┐ │
│ │  ( Run )  ( Walk )        │ │  ← activity chips
│ │  Goal: None ▾             │ │  ← none / distance / time (Ph.2)
│ │          ( ▶ )            │ │  ← 88 dp START button
│ └──────────────────────────┘ │
└──────────────────────────────┘
```
- START enabled immediately; if GPS weak, show "Waiting for GPS… start anyway?" — workout can still record steps-based distance.

### 3.7 Countdown
Full-screen orange, huge 3 → 2 → 1 → GO with haptic tick; tap to skip.

### 3.8 Live run — Stats view (default)
```
┌──────────────────────────────┐
│ RUN · GPS ▮▮▮         🔒      │  ← lock button disables touches
│                              │
│          5.21                │  ← displayLarge, distance
│        KILOMETRES            │
│ ──────────────────────────── │
│  28:40       5'31"     168   │
│  TIME       PACE/KM    SPM   │  ← cadence
│ ──────────────────────────── │
│  6 210        3'12"    +42 m │
│  STEPS     LAST KM*   ELEV.  │  (*Ph.2)
│                              │
│  ◄ swipe for map             │
│                              │
│   ( ⏸ )                      │  ← PAUSE (tap)
└──────────────────────────────┘
Paused state:
│   ( ▶ RESUME )   ( ■ hold to FINISH ) │
│   Paused · 00:42 banner (amber)       │
```
- Screen stays on optional (setting). Lock mode prevents pocket touches.
- Current pace = rolling 15 s window (smoothed); average pace on summary.

### 3.9 Live run — Map view (swipe left/right via pager)
- Full map, route polyline in `primary` 5 dp, rounded caps; camera follows user (re-centre FAB if user pans).
- Bottom mini-sheet: distance · time · pace + pause button.

### 3.10 Summary (after stop) / Workout detail
```
┌──────────────────────────────┐
│ ←  Morning Run          ⋮    │  ⋮ = rename, share, export GPX, delete
│ ┌──────────────────────────┐ │
│ │ [map with pace-coloured  │ │
│ │  route, S and F markers] │ │
│ └──────────────────────────┘ │
│ Tue 22 Dec · 06:42           │
│ ┌──────┬──────┬──────┐       │
│ │5.21km│28:40 │5'31" │       │
│ │DIST  │TIME  │AVG   │       │
│ ├──────┼──────┼──────┤       │
│ │ 6210 │ 168  │ 412  │       │
│ │STEPS │SPM   │KCAL  │       │
│ ├──────┼──────┼──────┤       │
│ │ +42m │ 4'58"│ 1.18m│       │
│ │ELEV ↑│BEST  │STRIDE│       │
│ └──────┴──────┴──────┘       │
│ Splits                       │
│ KM  PACE   ▇▇▇▇▇▇  ELEV       │
│ 1   5'40"  ▇▇▇▇▇            │
│ 2   5'28"  ▇▇▇▇▇▇           │
│ …                            │
│ [ Pace chart ] [Elev chart]  │  (Ph.2)
│ Notes: ____________          │
│ [        Save        ]       │  (summary only) + "Discard"
└──────────────────────────────┘
```
- Auto title: Morning/Afternoon/Evening/Night + Run/Walk.
- Discard asks for confirmation.

### 3.11 History
```
┌──────────────────────────────┐
│ History                 ⏷    │  ← filter: All / Run / Walk
│ December 2026 · 14 workouts  │
│ 62.4 km · 6h 12m             │  ← month totals header (sticky)
│ ┌──────────────────────────┐ │
│ │ [thumb] Evening Walk     │ │
│ │         3.1 km · 38:02   │ │
│ │         Mon 21 Dec       │ │
│ └──────────────────────────┘ │
│ …                            │
└──────────────────────────────┘
```
- Grouped by month, sticky headers, Paging if > 200 items.
- Swipe-to-delete with Undo snackbar.
- Empty state: illustration + "No workouts yet" + [Start your first run].

### 3.12 Stats (Phase 2)
- Segmented control: Week / Month / Year.
- Bar chart of distance (or steps toggle), totals row, averages, personal records (fastest 1 km, 5 km, longest run).

### 3.13 Profile
- Avatar initial circle, name, totals (all-time distance, workouts, steps).
- Sections: Personal info · Goals · Units · Audio cues (Ph.2) · Health Connect (Ph.2) · Privacy & data (export / delete all data) · About (version, licences, OSM attribution, privacy policy link).

### 3.14 Ongoing notification (system UI)
- Title "Run · 28:40", text "5.21 km · 5'31\"/km", actions **Pause/Resume** and **Open**. Category `WORKOUT`, ongoing, low importance channel (no sound).

### 3.15 Home-screen widget (Phase 2, Glance)
- 2×2: step ring + count; 4×1: steps · km · kcal. Tap → app.

---

## 4. States every screen must handle
| State | Behaviour |
|---|---|
| Loading | Skeleton shimmer cards (no spinners on full screens) |
| Empty | `EmptyState` component with a clear action |
| Error | Inline card with retry |
| Permission missing | Explanatory card + grant button instead of the feature |
| No GPS signal | Amber banner "GPS signal lost – distance from steps" |
| No internet | Map shows grey background + route still drawn; banner "Map offline" |

## 5. Units & formatting
- Distance: `5.21 km` / `3.24 mi` (2 decimals < 100, 1 decimal ≥ 100).
- Pace: `5'31"/km`; show `--'--"` when speed < 0.5 m/s.
- Duration: `28:40` under an hour, `1:04:12` above.
- Steps: thousands separator per locale.
