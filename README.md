# Zenith Launcher

A minimalist, focus-first Android home screen launcher built with **Kotlin**, **Jetpack Compose**, and **Material 3** — featuring **Living Liquid Glass** optics, real-time animated weather skies, smart folders, pro drag-and-drop, Spotlight universal search, and Focus Modes. [Download the latest release](https://github.com/chanamolu9/zenith-launcher/releases/latest).

---

## Highlights (v3.0.20)

- **Keyboard-first folder search**: While you search in the folder wizard, the search box and results stay above the keyboard. Tap the checkmark or keyboard Done to return to setup with your selections intact.
- **Quick Notes & motion**: Swipe a note to complete it. Completed notes leave Home, search and the active list; open Completed to restore or delete them. Home, drawer and Settings controls have spring press feedback.

### Zero-Dead-Space Folders, Squared Quick-Open Cards & Clear Glass Icons
- **Zero-Dead-Space Folders (v3.0.19)**: Tightened inner padding, proportional `fittedIconSize` scaling, sparse-row collapsing (`matrixRowCounts`), compact `2×2` preview spacing, adaptive-height popup overlays (no forced `120dp` floor), and **4-column** grids for folders with `>= 4` apps across `ExpandedFolderTile` and `LiquidGlassFolderOverlay`.
- **Apple-Style Clear Glass App Icons (v3.0.18)**: New optional **Clear Glass** icon style (`GlassIconStyle.CLEAR_GLASS` in **Settings → Look, Glass & Weather**) with adaptive Dark/Light monochrome translucent glyphs, Fresnel inner rim, subtle chromatic edge dispersion, tilt-reactive specular shimmer, and zero per-frame allocations (`ClearGlassIconOptics.kt`).
- **Quick-Open Folder Geometry, Clipped Glow & Wizard UX (v3.0.18)**: Sparse-page square-capped row heights eliminate stretched `2×2` quick-open folders (`491dp → 226dp`, aspect `2.01 → 0.95`), inner icons scale proportionally (`38dp → 53dp`), expand controls never overlap app slots, drags work from inner icons, unclipped white reflection halos above compact folders and birthday cards are fixed, 4-app dock label lanes are wider (`77.7dp → 83.8dp`), wizard rows stay stationary with step-aware Back navigation, and Frequent/Recent strips use flat single-layer icons.
- **Synchronous Search Typing & IME-Safe Focus Routing (v3.0.17)**: `DrawerSearchBar` now holds synchronous local `TextFieldValue` state decoupled from background `Dispatchers.Default` projection (`LauncherStateProjector.withSearchResults`), with 450 ms IME-aware auto-launch debouncing (`shouldScheduleSearchAutoLaunch`), synchronous Go/Search submission, expanded pill tap targets, targeted `shouldClearKeyboardFocus(...)` guards in `MainActivity`, and stable `remember` keys in Settings inputs.
- **OnePlus-Style Customizable Folders & 3-Step Setup Wizard (v3.0.16)**: Five folder layouts (`COMPACT_2X2`, `LARGE_2X2`, `LARGE_3X3`, `FEATURED_1_PLUS_4`, `HORIZONTAL_PILL`) with downgrade-safe sidecar persistence, Backup v3 support, density-first grid placement, unclipped tile-anchored `99+` badges, flat Home list rows with 2×2 previews, and direct-launch tiles.
- **Indian-English Grammar Engine & Notification Gating (v3.0.16)**: 5-stage ordered `MessageAssistantEngine` normalizing Indian-English & birthday wishes (e.g., `"many many happy wishes"` → `"Happy birthday!"`), plus closed notification-shade bypasses for both daily caps and Quick Breather via 15 s approval tokens.
- **Isometric Setup, App Lockdown, Unified Glass & Reliable Controls**: 6-step swipeable setup (`SetupWalkthroughOverlay`) with custom isometric frosted-glass WebP artwork (`46 KB` total), Light Theme AA contrast + dark-glass hero card, keyboard-safe IME auto-collapse, `Already Enabled` badges for upgrading users (`setupWalkthroughVersion`), and **Replay Setup Walkthrough** in Settings — see [`docs/SETUP_INVENTORY.md`](docs/SETUP_INVENTORY.md).
- **Screen-Time Lockdown, Hidden-App Blocking & Breath Pause**: Zenith's `TimeLimitReachedDialog` shield blocks daily-capped apps without flashing them open, auto-cancels and hides notifications/badges for both capped-out and hidden apps (including Work Profile keys), protects critical dialer/SMS/alarm/emergency packages everywhere, resumes remaining timer duration after process death, commits usage on screen-off, and offers a standalone 5-second `SocialBreathPauseDialog`.
- **Shared-Transition Now Playing & IME Dot Rail**: `NowPlayingSharedOverlayPill` expands in a sibling `SharedTransitionLayout` over a fixed `60.dp` Home slot so the pager never remeasures (with bounded `tanh` press lean), `WaveAlphabetScroller` collapses to `4.5.dp` dots while the keyboard is open, and the drawer unread pill uses an M3 `16.dp` `primaryContainer` count badge (`999+` cap) + `View ›`.
- **Unified `ZenithTokens` Theme & Native System Routing**: Shared surface scrims, specular frost sheen, normalized row heights/touch targets (`64.dp` Hub / `56.dp` switch & drawer / `52.dp` Notes / `54.dp` Now Playing), and native Android shade/Recents routing (legacy `ControlCenterOverlay` / `AppSwitcherOverlay` removed).
- **Birthdays, Hydration & Reply Assistant**: Upcoming birthdays with quick-snooze notifications (`10–60 min`) and rotating yearly drafts, adaptive Hydration first-check-in & safe skip recalculation, and in-app Reply & Grammar Assistant overlay via `TYPE_ACCESSIBILITY_OVERLAY`.
- **Headless Test, Animation & Screenshot Suite**: One-command [`scripts/verify-zenith.sh`](scripts/verify-zenith.sh) and [`scripts/devin-audit.sh`](scripts/devin-audit.sh) running the JVM & Robolectric suite with zero failures and zero lint errors — including interactive Compose typing, navigation, folder wizard, and assistant click-through suites — static UI/animation audit, 16 PNG renders, and APK build — see [`docs/TEST_ENVIRONMENT.md`](docs/TEST_ENVIRONMENT.md) and [`docs/DEVIN_TEST_GUIDE.md`](docs/DEVIN_TEST_GUIDE.md).

### Reactive UX, StandBy Charging & Smooth Gestures (v2.8.0+)
- **Reactive Liquid Glass Touch & Spring Animations**: Responsive press/glow touch feedback, spring dialog transitions, and 1-tap `AppActionsBottomSheet` quick actions.
- **Smooth Swipe-Down Notification Shade**: Synchronous `mutableFloatStateOf` drag offsets with critically damped `Spring.DampingRatioNoBouncy` return animation eliminate pull-down stutter.
- **Searchable 2-Level Settings Hub**: Organized submenus (including **Birthdays & Wishes** and live **App Updates** badge) with breadcrumb search jumps and wallpaper/weather-linked backdrop.
- **OLED Charging StandBy (Always-On Display)**: True-black screen saver (`ZenithChargingDreamService`) with burn-in-safe pixel shift, battery arc, clock, weather, Now Playing, and a Settings preview.
- **Generous Frequently Used Spacing & Drawer Upgrades**: Restored clean spacing on the Frequently Used bar, unified `homeOverscrollConnection` gestures over icons and after folder edits, prominent Niagara-style Wave Scroller, inline `NotificationInboxSheet`, unread count badges, and media/performance fixes.

### In-App OTA Updates & Collaborator Releases
- **Dual-Source OTA Updater**: Checks both `update.json` and GitHub Releases automatically every 12 hours (or manually in **Settings → App Updates**), verifies downloaded APKs by magic header + **SHA-256**, and launches Android's installer in 1 tap (while keeping Play Store `release` `.aab` builds completely free of `REQUEST_INSTALL_PACKAGES`).
- **1-Command Collaborator Shipping**: Any contributor pushing a `v*` tag triggers [`.github/workflows/release-apk.yml`](.github/workflows/release-apk.yml) to test, build, publish the GitHub Release APK, and update `update.json` automatically. See [docs/UPDATES.md](docs/UPDATES.md).

### Birthdays, Customization & Living Liquid Glass UI
- **Contact Birthday Wishes & Owner Birthday Celebration**: Highlights contacts' birthdays on Home with selectable default and per-contact wish times + SMS/WhatsApp/Call/Share actions, and plays a full-screen animated Liquid Glass celebration on your first phone unlock after `00:00 AM` on your birthday.
- **Custom Grid Rows & App Name Font Sizes**: Independently pick **4–8 Home rows**, **5–9 Additional App Page rows**, and **5 app label font sizes** (*Extra Small* → *Extra Large*) with viewport-adaptive zero-clip scaling.
- **Dynamic Icon Contour Lenses**: Automatically inspects each app icon's real alpha silhouette (`CIRCLE`, exact measured `SQUIRCLE`, or `FREEFORM`) via [`IconShapeAnalyzer`](app/src/main/java/com/zenith/launcher/util/IconShapeAnalyzer.kt) so Crystal Glass and Frosted Glass rims hug each icon seamlessly with zero stray square boxes.
- **Cohesive Liquid Glass Submenus**: Every dialog and submenu (Create/Edit Folder, Move to Folder, Rename, Gesture Picker, Time Picker, Monitored Apps Picker, App Updates, and Disclosures) uses Zenith's frosted [`LiquidGlassDialog`](app/src/main/java/com/zenith/launcher/ui/components/LiquidGlassDialog.kt) with high-contrast smoked glass backing and crisp typography.
- **Google Voice Search Mic**: Tap the microphone icon in the Home dock or App Drawer search bar to speak naturally — open any installed app, play music/songs, watch videos on YouTube, open Google Maps / directions, or search the web.
- **Social Media Time Limit & Daily Reboot Schedule**: Auto-close monitored social media apps after your chosen session limit (`5 min` – `1 hr`) with a 1-minute warning, and schedule a recurring daily 1-tap Restart menu prompt at your preferred time.
- **Tilt-Reactive Specular Optics**: Battery-friendly, foreground-only [`TiltSensorMonitor`](app/src/main/java/com/zenith/launcher/data/TiltSensorMonitor.kt) gently shifts specular highlights across glass rims, icon domes, and weather layers as you tilt your phone.
- **Spatial Depth & App Switcher Continuity**: Smooth spring animations, Android 12+ backdrop blur, and synchronized wallpaper parallax when opening overlays or switching apps.

### Persistent Most Frequently Used Apps Section
- **Dedicated Cross-Page Dock**: A translucent Liquid Glass **Frequently Used** section sits right beneath your apps across **all page layouts** (Main Home and Secondary Pages, Grid and List modes), dynamically surfacing your most-launched apps with recency tie-breaking, unread badges, and Focus Mode awareness.

### Live Animated Weather & 5-Day Forecast
- **Hybrid NOAA NWS + Open-Meteo Engine**: Combines official **NOAA National Weather Service (`api.weather.gov`)** hyper-local US grid conditions with **Open-Meteo** global data and trace-precipitation sanity checks so animated skies accurately reflect real weather (clear day, starry night with shooting stars, drifting clouds, rain, snow, fog, thunderstorms).
- **Weather Behind Search**: Animated weather remains smoothly visible behind both the Home pages and the App Drawer / Spotlight Search screen.
- **Liquid Glass Forecast Sheet**: Tap the Home Weather Pill to view your detected city, feels-like temperature, High/Low, humidity, wind speed, sunrise/sunset, next 12-hour forecast strip, and 5-day temperature outlook.

### Multi-Page Home, Folders & Pro Drag-and-Drop
- **Multi-Page Workspace**: Keep pinned favorites & folders on Page 1 and swipe seamlessly across Pages 2..N for all remaining apps (3, 4, or 5 columns, or Glass List mode).
- **Pro Drag-and-Drop**:
  - **Rearrange**: Long-press and drag any app or folder to smoothly reorder.
  - **Drop into Folder**: Drag an app onto an existing folder's center to add it.
  - **Dwell to Group**: Hold an app briefly over another app's center to create a smart-named folder (e.g., *Banking*, *Fitness*, *Social*, *Media*, *Mail & Work*, *Shopping*).
  - **Cross-Page Move**: Drag to the glowing left/right edge rail to move items between Main Home and Secondary App Pages.
- **1-Tap Smart Folder Suggestions**: Automatically groups banking, fitness, social, media, work, and shopping apps from Settings or the Folder Picker.

### Native App Shortcuts, Unread Dots & Now Playing
- **Android App Shortcuts**: Long-press any app to trigger its native dynamic/manifest/pinned shortcuts right inside the action sheet.
- **Unread Dots & Notification Previews**: Optional 100% on-device [`ZenithNotificationListenerService`](app/src/main/java/com/zenith/launcher/service/ZenithNotificationListenerService.kt) shows subtle unread dots on icons/folders and the latest alert preview on long-press.
- **Now Playing Glass Pill**: Floating media controller above the dock with Previous, Play/Pause, Next, and tap-to-open while audio is active.

### Spotlight Universal Search & Fast Scroller
- **Fuzzy App Search**: Acronym & subsequence matching (`yt` → `YouTube`, `gm` → `Google Maps`) with matched character highlighting and optional single-match auto-launch.
- **Instant Calculator & Unit Converter**: Evaluate math (`185 * 1.15`, `(12 + 8) * 3`) and convert temperatures/units (`41f to c`, `10 km in mi`, `100 kg to lb`) with tap-to-copy.
- **1-Tap Web & Play Store Search**: Search the web or Google Play directly from any query.
- **Niagara-Style Wave A–Z Scroller**: Haptic Gaussian-magnified alphabet fast-scroller with Liquid Glass preview orb.

### Focus Modes, Quick Notes, Gestures & Backup
- **Focus Modes**: 1-tap *Standard*, *Work Focus*, *Fitness*, and *Wind Down* profiles mute distracting app categories from Home and default browsing while keeping them searchable on demand.
- **Quick Notes Widget**: Built-in checklist card on Home plus a full scratchpad overlay with swipe-to-complete, an explicit Completed archive, and restore/delete controls.
- **Customizable Gestures**: Configure Swipe Up, Swipe Down, Swipe Left, Swipe Right, and Double Tap (including Lock Screen, Recents, Notifications Shade, and Cycle Focus Mode).
- **JSON Backup & Restore**: Export and restore your complete launcher layout, folders, custom icon ordering, renames, hidden apps, notes, and theme via Android Storage Access Framework.

---

## Project Structure

```text
zenith-launcher/
├── app/
│   ├── build.gradle.kts
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml
│       │   └── java/com/zenith/launcher/
│       │       ├── MainActivity.kt               # Edge-to-edge root, SAF backup, tilt CompositionLocals
│       │       ├── ZenithApplication.kt          # Lazy singleton container
│       │       ├── data/                         # Repositories, codecs, sensors, hybrid weather
│       │       ├── model/                        # Immutable domain & settings models
│       │       ├── service/                      # Optional Accessibility & Notification Listener services
│       │       ├── ui/
│       │       │   ├── LauncherViewModel.kt      # Unidirectional StateFlow + SharedFlow effects
│       │       │   ├── components/               # LiquidGlass, AppIconView, WeatherBackdrop, Motion
│       │       │   ├── home/                     # HomeScreen, DraggableAppGrid, Clock, Folders, WeatherSheet, NowPlaying
│       │       │   ├── drawer/                   # AppDrawerScreen (Spotlight + Wave Scroller), AppActionsSheet
│       │       │   ├── notes/                    # QuickNotesScreen
│       │       │   ├── settings/                 # SettingsScreen
│       │       │   └── theme/                    # Material 3 + AMOLED + Dynamic Color + ZenithTokens
│       │       └── util/                         # FuzzyMatcher, SpotlightEngine, IconShapeAnalyzer, Projector, ZenithUxMath
│       └── test/java/com/zenith/launcher/        # JVM & Robolectric regression tests
├── docs/
│   ├── ARCHITECTURE.md                           # Detailed architecture & design notes
│   ├── DEVIN_TEST_GUIDE.md                       # Multi-frame audit & Devin playbook
│   ├── TEST_ENVIRONMENT.md                       # Headless & emulator verification runbook
│   └── UPDATES.md                                # Dual-source OTA update guide
├── scripts/
│   ├── devin-audit.sh                            # 1-command static + screenshot + lint + APK audit
│   ├── devin-ui-audit.py                         # Static animation, visibility & stuck-state scanner
│   └── verify-zenith.sh                          # Fast test, lint & APK runner
├── CHANGELOG.md
└── README.md
```

---

## Building & Testing

### Prerequisites
- **JDK 17+** (tested with OpenJDK 21)
- **Android SDK** (`compileSdk = 36`, `minSdk = 26`, `targetSdk = 36`)

### Commands

```bash
# Run full verification (tests + Lint + Debug APK)
./scripts/verify-zenith.sh

# Run full audit with static UI scan + 15 headless PNG screenshots
./scripts/devin-audit.sh

# Run all JVM & Robolectric unit tests
./gradlew :app:testDebugUnitTest

# Assemble debug APK
./gradlew :app:assembleDebug

# Assemble R8-minified release App Bundle (.aab) for Google Play
./gradlew :app:bundleRelease

# Install onto a connected Android device via ADB
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

---

## Privacy & Permissions

Zenith Launcher is designed to stay strictly on-device with zero telemetry or analytics:

| Permission / Service | Purpose | Required? |
| --- | --- | --- |
| `QUERY_ALL_PACKAGES` | Discover installed launchable apps via `LauncherApps` | Core launcher functionality |
| `ACCESS_COARSE_LOCATION` | Approximate city-level coordinates for local weather (`api.weather.gov` / `api.open-meteo.com`) | Optional (only for Live Location weather) |
| `INTERNET` | Fetch weather conditions & 5-day forecast | Optional (weather only) |
| `ACCESS_NETWORK_STATE` | Check connectivity before network weather/update calls | Optional (weather/OTA) |
| **Zenith Gestures** (`AccessibilityService`) | Lock screen, expand notification shade, open Recents (`canRetrieveWindowContent="false"`) | Optional |
| **Zenith Unread Dots & Now Playing** (`NotificationListenerService`) | In-memory unread badge counts, long-press alert preview, and active media session controls | Optional |

---

## Additional Documentation

- [Architecture & Technical Deep-Dive](docs/ARCHITECTURE.md)
- [OTA Update System & Collaborator Release Guide](docs/UPDATES.md)
- [Test Environment & Agent Verification Guide](docs/TEST_ENVIRONMENT.md)
- [Devin Audit & Multi-Frame Animation Guide](docs/DEVIN_TEST_GUIDE.md)
- [Google Play Store Submission Guide](docs/PLAY_STORE_GUIDE.md)
- [Privacy Policy](PRIVACY.md)
- [Changelog](CHANGELOG.md)
