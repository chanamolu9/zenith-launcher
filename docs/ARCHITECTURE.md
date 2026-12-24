# Zenith Launcher Architecture

This document outlines the internal architecture, design decisions, and pure-Kotlin testability patterns behind **Zenith Launcher**.

---

## 1. Unidirectional Data Flow

Zenith Launcher follows a strict unidirectional state pipeline powered by Kotlin `StateFlow` and `SharedFlow`:

```text
  AppRepository (LauncherApps + LRU icon/shape cache)
  SettingsRepository (Jetpack DataStore Preferences)
  WeatherRepository (Hybrid NOAA NWS + Open-Meteo)
  DeviceStatusMonitor (Time tick & battery broadcasts)
  ZenithNotificationListenerService (In-memory badges + MediaSession)
                           │
                           ▼
             LauncherStateProjector (pure Kotlin)
             SpotlightEngine (pure Kotlin)
                           │
                           ▼
              LauncherViewModel (StateFlow<LauncherUiState>)
                           │
                           ▼
            MainActivity + Jetpack Compose UI Layers
```

- **State projection (`LauncherStateProjector`)** is completely side-effect-free: given raw apps, `LauncherSettings`, and a search query, it computes favorites, recents, Focus Mode muting, resolved folders, custom-ordered Home & Secondary pages, smart folder suggestions, fuzzy-ranked drawer matches, and A–Z index maps.
- **One-shot UI events (`LauncherEffect`)** such as snackbar confirmations and Accessibility prompts are emitted via `SharedFlow` so configuration changes never replay transient alerts.

---

## 2. Living Liquid Glass Pipeline

### Optical Tiers & Tilt Reactivity
[`LiquidGlass.kt`](../app/src/main/java/com/zenith/launcher/ui/components/LiquidGlass.kt) implements three optical prominence levels (`SUBTLE`, `REGULAR`, `PROMINENT`) with directional specular rims, top-edge refraction sheen, and press-reactive illumination.

- [`TiltSensorMonitor`](../app/src/main/java/com/zenith/launcher/data/TiltSensorMonitor.kt) listens to `Sensor.TYPE_GRAVITY` (falling back to `TYPE_ACCELEROMETER`) with a low-pass filter (`α = 0.14`) **only while the activity window is focused**.
- The smoothed tilt vector and active `WeatherCondition` are broadcast down the Compose tree via `CompositionLocalProvider` (`LocalGlassTilt` and `LocalGlassWeatherCondition`), avoiding prop drilling across every composable.
- Prominent glass surfaces subtly shift their specular rim light angle with tilt and add raindrop/frost rim micro-glints during wet or snowy weather.

### Dynamic Icon Contour Detection
To avoid uniform square glass frames showing stray corners behind circular Android adaptive icons:
1. [`AppRepository.loadAppIcon`](../app/src/main/java/com/zenith/launcher/data/AppRepository.kt) renders each activity icon into a 144px ARGB bitmap and passes its alpha channel to [`IconShapeAnalyzer.analyze`](../app/src/main/java/com/zenith/launcher/util/IconShapeAnalyzer.kt).
2. `IconShapeAnalyzer` computes tight non-transparent bounds and inspects diagonal corner alpha coverage to classify each icon as `CIRCLE`, exact measured `SQUIRCLE` (with `cornerRadiusFraction`), or `FREEFORM`.
3. [`AppIconView`](../app/src/main/java/com/zenith/launcher/ui/components/AppIconView.kt) clips to the icon's true silhouette and renders the glass wash, curved upper meniscus dome, and `1.4dp` tilt-reactive specular rim *over* the icon via `drawWithContent`.

---

## 3. Hybrid Weather Engine

[`WeatherRepository`](../app/src/main/java/com/zenith/launcher/data/WeatherRepository.kt) runs two pure-Kotlin parsers in parallel when coarse location permission is granted:

1. **NOAA National Weather Service (`api.weather.gov`)** (US coverage):
   - Resolves `/points/{lat},{lon}` to fetch the detected city/state name and the 2.5km NDFD `forecastHourly` endpoint.
   - Supplies hyper-local current conditions, temperature, humidity, wind, and the 12-hour forecast strip, avoiding coarse global NWP false positives.
   - [`NwsConditionMapper`](../app/src/main/java/com/zenith/launcher/data/WeatherRepository.kt) treats low-probability `"Slight Chance ..."` descriptions as `CLOUDY` rather than triggering active falling rain/snow animations.
2. **Open-Meteo (`api.open-meteo.com`)** (Global + 5-day forecast):
   - Supplies 5-day High/Low forecasts, feels-like temperature, sunrise/sunset, and serves as the primary engine outside US NWS coverage.
   - [`OpenMeteoParser.ParsedWeather.resolveCondition`](../app/src/main/java/com/zenith/launcher/data/WeatherRepository.kt) cross-checks `snowfall`, `precipitation`, `rain`, and `cloud_cover` so trace model noise (`0.0 cm` snow or `< 0.25 mm` drizzle) resolves cleanly to `CLOUDY` / `PARTLY_CLOUDY`.

---

## 4. Pro Drag-and-Drop State Machine

[`DraggableHomeGrid`](../app/src/main/java/com/zenith/launcher/ui/home/DraggableAppGrid.kt) unifies four gestures inside a single `detectDragGesturesAfterLongPress` pipeline:

1. **Tap-Hold (< 14dp travel)**: Opens `AppActionsBottomSheet` (with native shortcuts & notification preview) or `FolderEditorDialog`.
2. **Reorder Swap**: Dragging across grid cells reorders `localItems` live and compensates `dragTranslation` by the slot delta so the lifted icon remains glued to the fingertip.
3. **Drop-to-Folder**:
   - Dragging an app into the inner 68% core of an existing folder arms merge mode with a glowing primary ring.
   - Dwelling (`>= 340ms`) inside the inner 48% bullseye of another app arms pair-grouping mode, creating a smart-named folder on drop.
4. **Cross-Page Edge Transfer**: Holding a dragged item within `28dp` of the left/right screen edge arms an edge rail badge and moves the item across pages on release (updating `favoriteKeys`/`onHomePage`/`secondaryOrderKeys` and animating `HorizontalPager`).

---

## 5. Pure-Kotlin Testing Strategy

All serialization, parsing, ranking, math evaluation, shape analysis, and state projection logic is implemented in pure Kotlin without Android framework dependencies (avoiding `org.json` JVM stubs):

| Test Suite | Coverage |
| --- | --- |
| `SettingsCodecTest` | Escape-safe DataStore list/map/note/folder round-trips |
| `WeatherMappingAndParserTest` | WMO codes, Open-Meteo parsing, false-snow/drizzle suppression, NOAA NWS parsing |
| `FoldersAndMultiPageTest` | Folder deduplication, multi-page overflow chunking, smart categorizer |
| `FuzzyMatcherTest` | Subsequence, prefix, CamelCase/acronym scoring & highlight indices |
| `IconShapeAnalyzerAndOrderTest` | Circle vs squircle vs freeform contour detection & custom grid ordering |
| `LauncherStateProjectorTest` | Favorites, recents, hidden apps, custom renames, A–Z sections |
| `SpotlightEngineTest` | Arithmetic precedence, parentheses, unary minus, div-by-zero safety, unit conversions |
| `ZenithV2FeaturesTest` | 12h/5-day Open-Meteo forecasts, Focus Mode muting, pair folder naming, JSON backup round-trips |
