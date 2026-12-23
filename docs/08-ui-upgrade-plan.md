# 08 — UI upgrade plan: real glass, Transparency setting, colour review

Status: **2.1–2.5 built** (23 Dec 2026, CHECKLIST 1.43). Still open: 2.6 `PacelyTopBar` and 2.7 real-device check (CHECKLIST 1.44). Changed during the build: "tint while flinging" was dropped, because the switch between tint and blur shows as a flash when scrolling stops. Low-end phones fall back to a tint instead in battery saver, on Android < 12, or with Background blur / Solid. Drift runs at 2 ticks/s rather than continuously. Background grain is left to Haze's noise on the blurred surfaces.

Written after a review of `core/designsystem/Glass.kt` and `Theme.kt`, plus light and dark screenshots of Home, History, Workout and Profile.

---

## 1. Why the glass effect looks like nothing

| # | Cause | Where | Effect on screen |
|---|---|---|---|
| 1 | **Cards aren't blurred.** `GlassCard` calls `glass(shape)` with `blur = false`, so a card is just a translucent fill. Real blur (Haze) is only used on the bottom bar and one GPS pill. | `Glass.kt` `GlassCard`, `Modifier.glass` | Nothing behind a card is blurred or refracted. |
| 2 | **Nothing colourful behind the cards.** The background is an almost flat gradient (`#F7F3F0 → #EEF0F8` light, `#0A0C11 → #121626` dark). It has only two faint orbs (alpha 0.16–0.22), parked in the top-left and bottom-right corners. | `GradientBackground`, `LightExtended` / `DarkExtended` | Most cards sit over a plain colour, and glass over a plain colour looks like a flat panel. |
| 3 | **Light mode fill is too opaque.** The fill is white at 58% over an almost-white background, which comes out as a plain white card. | `glassFill` (light) | Light mode reads as plain white cards. |
| 4 | **Dark mode fill is too faint, with no highlight.** The fill is white at 7% over near-black, with a 1 dp stroke at 18%→4%. There's no inner glow and no edge highlight. | `glassFill`, `glassStroke*` (dark) | Dark mode reads as flat grey boxes. |
| 5 | **The background never moves.** The orbs are fixed to the screen, so scrolling never changes what's behind a card. | `GradientBackground` | Glass only "sells" when content moves behind it. |
| 6 | **Shadows are turned off on see-through cards.** This is correct, since a shadow would show through as a grey box. But it leaves translucent cards with no depth cue at all. | `glass()` `opaque` check | Cards look flat and don't lift off the page. |

Conclusion: the current strategy, "tint only on cards because it's cheaper", only looks like glass if the background behind the cards is rich. It isn't, so the app looks like a flat, tinted UI.

---

## 2. New Transparency setting (like macOS / iOS)

**Location:** Profile & settings → **Appearance** (new section), next to Theme. The same controls go in the live-workout gear sheet, in a compact form.

| Control | Type | Values | Default |
|---|---|---|---|
| **Glass style** | 4-way segmented | **Clear** · **Frosted** · **Tinted** · **Solid** | Frosted |
| **Transparency** | Slider, with a live preview card above it | 0–100% | 60% |
| **Background blur** | Switch | on / off. Hidden on Android < 12, where it's always off. | on |
| **Colour glow** (background orbs) | Slider | Off → Vivid | Medium |
| **Reduce transparency** (accessibility) | Switch | Forces Solid and maximum contrast, like iOS' "Reduce Transparency". | off |
| **Reduce motion** | Switch | Stops the background drift and parallax. | follows the system setting |

How each style maps to tokens. `t` is the slider value from 0 to 1.

| Style | Light fill | Dark fill | Blur | Stroke / highlight |
|---|---|---|---|---|
| Clear | white α 0.20 + 0.25t | white α 0.04 + 0.08t | 16 dp | strong top highlight |
| Frosted | white α 0.35 + 0.35t | white α 0.06 + 0.10t | 28 dp | normal |
| Tinted | brand-tinted α 0.30 + 0.30t | brand-tinted α 0.10 + 0.12t | 28 dp | normal |
| Solid | `surface`, opaque | `surface`, opaque | none | hairline, plus a real shadow |

**Implementation**
- `UserProfile` gets these new fields: `glassStyle`, `glassAlpha`, `glassBlur`, `glow`, `reduceTransparency`, `reduceMotion`. They're stored in DataStore through `UserPreferencesRepository`.
- A new `@Immutable data class GlassSettings` is provided through `LocalGlassSettings` in `PacelyTheme`. `MainActivity` already collects the profile for the theme, so it collects these too.
- `Modifier.glass()` derives fill, blur radius, stroke and shadow from `GlassSettings` instead of fixed tokens. No call sites change, since all 35 go through `glass()` / `GlassCard`.
- The preview card above the slider is a small `GlassCard` over a strip of orbs. It updates live while dragging, and the value is saved when the finger lifts.

---

## 3. Making glass actually visible

### 3.1 Background: give the glass something to show
- **3 or 4 orbs instead of 2**: ember, indigo, teal or green, plus an optional rose. Their alpha is set by **Colour glow**:
  - light: 0.20–0.45
  - dark: 0.18–0.35
- **Slow drift.** The orbs move along 40–60 s loops, driven by one `rememberInfiniteTransition` that's read inside `drawBehind`. That changes only the drawing, so nothing recomposes. It's off when Reduce motion is on or battery saver is active.
- **Scroll parallax.** Each screen passes its scroll offset to `GradientBackground`, and the orbs move at 0.3× the scroll speed. Content then slides over a moving backdrop, which is what makes glass read as glass.
- **A light grain layer** (2–3% noise) over the background, to avoid banding on cheap OLED screens.

### 3.2 Real blur on cards
- Restructure the layout: the background becomes a **sibling** `Box(Modifier.hazeSource(...))`, with the screen content drawn on top of it. That lets cards blur the background without blurring themselves. Haze 2.x supports this.
- `GlassCard` uses real blur when `glassBlur` is on and Android ≥ 12. Otherwise it falls back to a tint.
- **Performance guard:** at most about 8 blurred surfaces on screen at once. In lazy lists, only cards that are fully visible blur. While a list is being flung, cards drop to a tint and blur again once scrolling stops.

### 3.3 Surface details (from macOS Sonoma / iOS 26 "Liquid Glass")
- **Top-edge highlight:** a gradient stroke, white α 0.9 at the top fading to 0.1 at the bottom in light mode (0.35 → 0.05 in dark).
- **Inner glow:** a 1 px inset white line at α 0.5 along the top edge. This is what makes glass look thick.
- **Soft coloured shadow under clear cards**, drawn as a blurred, offset shape *outside* the clip, using the orb colour behind the card. This avoids the grey-box problem that made us turn shadows off.
- **Press state:** the fill brightens by 6% and the card scales to 0.98 (scaling already exists).

---

## 4. Colour and gradient review

### What works
- The Ember orange (`#FF5B2E`) is a strong, energetic brand colour that suits running.
- The CTA gradient (`#FF7A3D → #FF3D5E`) looks premium on the Record button.
- The dark palette is properly blue-black (`#0A0C11`) rather than grey, which suits OLED screens.

### Problems and fixes

| Problem | Seen on | Fix |
|---|---|---|
| Too many unrelated accents in one row: blue (distance), orange (calories), green (active), indigo, amber | Home metric chips, Profile icons | Define a 5-colour **data palette** with a fixed meaning for each colour, and use it everywhere:<br>• distance = Blue `#3B82F6`<br>• energy = Ember<br>• time / active = Green `#10B981`<br>• steps = Violet `#8B5CF6`<br>• speed = Cyan `#06B6D4`<br>Profile setting icons use one neutral tint instead of a rainbow. |
| The CTA gradient is used for everything: avatar, Record, filters, rings, primary pills | Every screen | Keep the gradient for **the one primary action per screen** and the step ring. Selected chips and the avatar use flat Ember, or a softer `Ember α 0.15` with Ember text. |
| `textTertiary` `#8A90A0` on the light background is about 3.0:1, below WCAG AA | Section labels, "Tap a day for details", axis labels | Light `#6B7280` (about 4.8:1). Dark `#7C8496` instead of `#6B7385`. |
| Light background is beige at the top and lilac at the bottom, which looks slightly muddy behind white cards | Home | Use a cooler neutral, `#F5F6FA → #ECEFF7`, and let the orbs supply the warmth. |
| Week bars: "goal hit" green next to "today" orange next to faded orange is hard to read | Home "This week" | Use one hue (Ember) at three strengths (past, today, selected), with a small ✓ dot above bars that hit the goal. |
| Gradients are only orange→pink | — | Add one **secondary gradient**, Indigo `#6C7BFF` → Cyan `#22D3EE`. Use it for speed and pace visuals (Speed chart fill, speed zones) so speed has its own identity apart from energy and effort. |
| Dark-mode cards and the background are too close in value | History, Profile | Raise the dark glass fill to α 0.10–0.14 and add the top highlight (§3.3). The Solid style uses `#171B26`. |
| Status bar scrim is a hard band | Every screen | Replace it with a blurred top-bar strip using Haze, the same material as the bottom bar, so the top and bottom chrome match. |

### Proposed token changes (summary)

```text
light.bgTop        #F7F3F0 → #F5F6FA      light.bgBottom #EEF0F8 → #ECEFF7
light.orb1 α       0.22    → 0.32 (glow-scaled)  + orb3 teal #14B8A6 α .22
light.glassFill    white .58 → derived from GlassSettings (Frosted@60% ≈ .56 + blur 28dp)
light.textTertiary #8A90A0 → #6B7280
dark.glassFill     white .07 → derived (Frosted@60% ≈ .12)
dark.glassStroke   .18/.04  → .35/.05 + inner glow
dark.textTertiary  #6B7385 → #7C8496
+ GradientSecondary  #6C7BFF → #22D3EE
+ data palette: distance/energy/time/steps/speed
```

---

## 5. Other UI upgrades worth doing alongside

1. **One top-bar component** (`PacelyTopBar`) for Home, History, Profile and Workout: title, theme button, profile button, and blur when content scrolls under it. Right now each screen builds its own header.
2. **Hero numbers:** use Space Grotesk tabular figures for every metric, with consistent `ValueWithUnit` sizing (some tiles still mix styles).
3. **Route thumbnails:** colour the route by speed using the secondary gradient, and add a faint map-tile backdrop (a static image, cached).
4. **Empty and loading states:** shimmer placeholders instead of zeros, which also fixes Home and Profile briefly showing default values while data loads.
5. **Haptics map:** consistent ticks for toggles and sliders (the new slider ticks at 0/25/50/75/100%).
6. **Motion:** shared-element transition from a History card's thumbnail to the workout map.

---

## 6. Build order (checklist items to add)

| Step | Work | Size |
|---|---|---|
| 2.1 | `GlassSettings` model, DataStore keys, `LocalGlassSettings`, new Appearance section with live preview | M |
| 2.2 | `Modifier.glass()` reads settings: styles, slider, Reduce transparency, coloured outer shadow, highlights | M |
| 2.3 | Background: 3–4 orbs, glow intensity, drift, scroll parallax, grain, Reduce motion | M |
| 2.4 | Real card blur: sibling haze source, visible-only blur, tint while flinging | M–L |
| 2.5 | Colour tokens: data palette, contrast fixes, secondary gradient, CTA used only for primary actions, week bars | S–M |
| 2.6 | `PacelyTopBar` with blurred status strip | S |
| 2.7 | Check on a real device: profile with GPU rendering bars on a low-end phone (Android 12, about 4 GB RAM). Aim for 60 fps scrolling History with blur on. | S |

**Risks**
- Blurring cards costs GPU time on low-end phones. The flinging fallback, visible-only blur and the power-saver fallback limit this, and Solid is always available.
- Android 8–11 can't blur behind content (no `RenderEffect`). These versions get the improved tint, highlights and orbs, which still looks much better than today.

## 7. Dark mode and settings pass (23 Dec 2026, CHECKLIST 1.45–1.47)

Feedback on the 1.43 build: dark mode used the light-mode colours for text and icons, the theme button showed a yellow sun on dark, dark cards looked dull, some icons had no colour or looked childish, and Settings felt packed. Changes:

- **Theme-aware tokens.** `Pacely.colors.accent` / `accentSoft` replace raw Ember for text, icons and selected states (light `#E8481C` for contrast on white glass, dark `#FF8A5C`). `Pacely.colors.data` has light and dark values (dark uses the lighter 400 shades: blue `#60A5FA`, green `#34D399`, violet `#A78BFA`, cyan `#22D3EE`). Route thumbnails get a dark outline on dark instead of a white one.
- **Theme switch.** A glass pill with a sun and a moon and a sliding knob. Light: orange sun on a white knob. Dark: soft periwinkle moon on a slate knob. No yellow.
- **Dark glass.** Deeper background with much stronger glows (alpha 0.38–0.50). The blurred backdrop is saturated before tinting (×1.6 dark, ×1.5 light; Haze colour filter). The film is a thin cool white. A top-left sheen and a diagonal rim light (bright top-left, faint middle, soft bottom-right) replace the flat vertical stroke.
- **Icons.** Settings, prompts and onboarding use solid colour tiles with white glyphs (one colour per kind of setting, green/amber/red for status). Replaced: Sex `Wc` (restroom sign) → `Person`; Birth year `Cake` → `CalendarMonth`; Keep screen on `LightMode` → `Smartphone`; "Record your first workout" `History` → run; History tab `Timeline` → `History`; Stride → walking figure; Units → ruler.
- **Settings layout.** Rows have 60 dp minimum height, 14 dp insets, subtitles for status rows, and dividers aligned with titles. "Goals & preferences" is split into *Goals & units* (units is a compact km/mi switch on the row) and *During workouts* (keep screen on, location, background tracking). Appearance rows get icon headers. Reduce transparency and Reduce motion move to *Accessibility*. Footnotes sit under groups.
- **Location.** See CHECKLIST 1.46. The prompt uses Play services' `SettingsClient` (`ResolvableApiException` → `StartIntentSenderForResult`), falling back to system Location settings. It listens to `PROVIDERS_CHANGED`/`MODE_CHANGED` broadcasts while on screen. Declining at Start still starts a steps-only workout (for example on a treadmill).
- **Start-up.** See CHECKLIST 1.47. `MainActivity` keeps the splash (`keepSplashOnScreen`) until settings are read and, when Home is the first screen, until `HomeUiState.loaded`, capped at `SPLASH_MAX_WAIT_MS` (1 s from `onCreate`). Any other first screen (restored after process death, or Record for a live workout) releases it at once via `PacelyNavHost(onContentReady)`. Home's content sits at alpha 0 until loaded and then fades in (`Motion.STANDARD`), covering the cases where the splash has already gone (after onboarding, or past the cap).
