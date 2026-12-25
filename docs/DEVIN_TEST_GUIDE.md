# Zenith Launcher — Devin Test, UX & Animation Audit Guide

This playbook lets **Devin** test Zenith Launcher thoroughly — even with zero phone or emulator — to find bugs, missing features, static/non-reactive UI, abrupt transitions, and elements that fail to disappear.

---

## 1. Quick Start (1 Command)

```bash
chmod +x scripts/devin-audit.sh
./scripts/devin-audit.sh
```

What this runs (Linux or macOS, auto-detects `JAVA_HOME` & `ANDROID_HOME`):
1. **Static UI, Animation & Visibility Auditor** (`scripts/devin-ui-audit.py`)
   - Outputs `build/devin-audit/static-ui-audit.md` and `static-ui-audit.json`
   - Flags: stuck-overlay risks (`Dialog` missing `onDismissRequest`), inert `onClick = {}` stubs, abrupt `if (...)` container mounts lacking `AnimatedVisibility`/`Crossfade`, `AnimatedVisibility` missing `exit =`, `.clickable` missing touch feedback (`reactiveGlassTouch`/`springPressScale`), small touch targets (`< 36dp`), `LazyColumn`/`LazyRow` missing `key =`, hardcoded `Color(0x...)`, active `while (true)` loops, unused `produceState` imports, and `TODO`/`FIXME`.
2. **All JVM + Robolectric Unit & Multi-Frame Animation Tests**
   - Includes `DevinAnimationAndStateAuditTest.kt` (`@GraphicsMode(NATIVE)`):
     - Captures **before / mid-animation / settled / dismissed PNG screenshots** into `app/build/devin-audit/screenshots/`
     - Computes **pixel-diff %** across animation frames and writes `app/build/devin-audit/runtime-audit.md`
     - Verifies elements **actually disappear** when dismissed/collapsed (`NowPlayingGlassPill` transport controls, `QuickNotesScreen` Edit Note dialog, `WelcomeOnboardingDialog`) and **actually move** (`ChargingStandbyScreen` 45s OLED burn-in pixel shift, `ClockWidget` START → CENTER)
     - Verifies `AppDrawerScreen` + Niagara Wave Scroller at both full height (`915dp`) and **keyboard-open height (`360dp`)**
3. **Android Lint** → `app/build/reports/lint-results-debug.html`
4. **Debug APK build** → `app/build/outputs/apk/debug/app-debug.apk`

Optional live device/emulator mode:
```bash
./scripts/devin-audit.sh --emulator
# Live frame-jank & animation timing check:
adb shell dumpsys gfxinfo io.github.chanamolu9.zenithlauncher.debug framestats
# Live screenshot:
adb exec-out screencap -p > live_screen.png
```

---

## 2. What Devin Should Inspect

1. **Stuck / Non-Disappearing UI**
   - Open `app/build/devin-audit/runtime-audit.md` and inspect every screenshot in `app/build/devin-audit/screenshots/`.
   - Note: `Dialog` composables render in a separate Android window outside `decorView`, so `07_quick_notes_edit_dialog.png` and `12_home_with_onboarding.png` show the activity window behind the dialog — presence & disappearance of those dialogs are verified via Compose tree assertions (`assertIsDisplayed()` / `assertDoesNotExist()`).
   - Check `stuck_overlay_risk` entries in `build/devin-audit/static-ui-audit.md`.
   - Trace any overlay flag in `MainActivity.kt` and `LauncherViewModel.kt` to make sure **every** `true` path has a matching `false` / Back-button / dismiss path.
2. **Missing Animations & Static Elements**
   - Review `abrupt_visibility`, `exit_transition`, `static_interaction`, and `list_animation` in `static-ui-audit.md`.
   - Look at `02_now_playing_expanding_95ms` vs `03_now_playing_expanded` vs `04_now_playing_collapsing_95ms` — confirm smooth intermediate motion (no snap, no flicker).
   - Check every `pixel_diff_pct` in `runtime-audit.md`; anything near `0.00%` means the UI stayed static!
3. **Missing Features, Gaps & UX Friction**
   - Review `missing_feature` (stubs / TODOs) and `small_touch_target` in `static-ui-audit.md`.
   - Check `08_app_drawer_normal_915dp.png` vs `09_app_drawer_keyboard_360dp.png` for label overlap, clipping, or lost controls when the keyboard is up.
   - Look for multi-tap flows that can become 1-tap inline switches or cleaner submenus while keeping Light/Dark/AMOLED/Material You theme parity (`ZenithTokens.kt`).
4. **Add More Tests Where Needed**
   - Expand `DevinAnimationAndStateAuditTest.kt` to cover:
     - `SettingsScreen` Hub → each submenu open & back-navigation disappearance
     - `WeatherForecastSheet` open/dismiss & backdrop visibility
     - `NotificationInboxSheet` open/dismiss & unread clear
     - `FolderComponents` folder create/open/close/delete + swipe still works after
     - `SocialBreathPauseDialog` countdown & cancel dismissal
     - Light Theme (`ThemeMode.LIGHT`) screenshots for every screen to catch hardcoded dark colors

---

## 3. Ready-to-Paste Prompt for Devin

```text
Clone chanamolu9/zenith-launcher and checkout branch `feat/v3.0.1-final-release-check` (do NOT commit or push anything — report findings only).

1. Run `./scripts/devin-audit.sh` to generate:
   - `build/devin-audit/static-ui-audit.md` (and `.json`)
   - `app/build/devin-audit/runtime-audit.md`
   - `app/build/devin-audit/screenshots/*.png`
   - `app/build/reports/lint-results-debug.html`
2. If you have an Android emulator available, also run `./scripts/devin-audit.sh --emulator`, walk through Home, App Drawer (keyboard open + Niagara wave scrub), Settings Hub & submenus, Quick Notes, Weather sheet, and Charging StandBy, and capture `dumpsys gfxinfo` frame stats.
3. Produce a prioritized report (P0 bugs / stuck UI, P1 missing animations & static elements, P2 missing features / UX improvements, P3 theme/accessibility/lint polish) with exact `file:line` references and concrete implementation recommendations.
4. Explicitly call out:
   - Any UI element/overlay/dialog/badge/toast that does NOT disappear or can get stuck
   - Any transition that pops in/out without animation or stays visually static
   - Any interaction missing reactive touch feedback (`reactiveGlassTouch` / `springPressScale`)
   - Any feature that is partially wired, missing, or inconsistent with native Android shade/Recents routing
```
