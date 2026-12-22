# 04 — Maps (100% free, no API key)

## 1. Stack
| Piece | Choice | Cost |
|---|---|---|
| Map SDK | MapLibre Native Android (`org.maplibre.gl:android-sdk`) | Free, open source |
| Tiles / style | OpenFreeMap — `https://tiles.openfreemap.org/styles/liberty` (light), `.../styles/dark` (dark mode) | Free, no key, no limits |
| Geometry utils | `org.maplibre.gl:android-sdk-turf` (simplify, distance, polyline encode) | Free |
| Thumbnails | Compose `Canvas` drawing | Free, offline |

**Attribution is mandatory**: keep MapLibre's attribution ("© OpenMapTiles © OpenStreetMap contributors") visible. Also list it in Profile → About.
**Never** use `tile.openstreetmap.org` directly in the app (violates OSM tile policy).

## 2. Map usages

| Screen | Map behaviour |
|---|---|
| Pre-run | User location puck, camera follows, zoom 16 |
| Live run (map page) | Polyline grows live (one GeoJSON source updated each second), camera follows unless user pans → show re-centre FAB |
| Summary / detail | Static-ish map, gestures enabled, camera fits route bounds (padding 48 dp), pace-coloured line, Start (green) & Finish (checkered/red) markers |
| History list | **No map** — `RouteThumbnail` Canvas from stored encoded polyline |
| Heatmap (Ph.3) | All routes in one `LineLayer` with low opacity |

## 3. Route rendering

- Source `route` = `FeatureCollection` of `LineString`s — one per **segment** (pauses create gaps).
- Layer `route-casing`: white, width 8 → gives contrast on any map.
- Layer `route-line`: `primary` colour, width 5, round cap/join.
- Pace colouring (summary): use `lineGradient` with `lineMetrics=true` on the source, stops computed from per-point speed (green fast → yellow → red slow, relative to the run's own min/max pace).
- Markers: `SymbolLayer` with two icons added to the style (`start`, `finish`).

## 4. Data handling
- Live: points kept in memory in `TrackingState.segments`; persisted in Room `track_points`.
- On finish: simplify with Douglas–Peucker (tolerance ≈ 3 m) → encode (Google polyline algorithm, precision 5) → store in `workouts.polyline`. History/thumbnails decode only this short string.

## 5. Dark mode
- Switch style URL to OpenFreeMap dark style when `isSystemInDarkTheme()`.

## 6. Offline (Phase 3)
- MapLibre `OfflineManager` to download a region (user's city) — check tile host usage terms first; route recording itself never needs internet.

## 7. Lifecycle
- Wrap `MapView` in a Compose `AndroidView` and forward `onStart/onResume/onPause/onStop/onDestroy` via a `LifecycleEventObserver`; call `onLowMemory`. Missing this causes leaks/crashes.
