# Zenith Launcher — Test Environment & Agent Verification Guide

This guide explains how any developer or AI agent (**Antigravity**, **Devin**, CI) can test Zenith Launcher without relying on guesswork.

## 1. Fast Headless Verification (Zero Emulator Needed)
Run one command from the repo root:

```bash
chmod +x scripts/verify-zenith.sh
./scripts/verify-zenith.sh
```

For the full **Devin animation, visibility, stuck-state & screenshot audit** (static scanner + multi-frame PNG capture + motion telemetry + ready-to-paste Devin prompt), run `./scripts/devin-audit.sh` — see [DEVIN_TEST_GUIDE.md](DEVIN_TEST_GUIDE.md).

What it runs in ~25 seconds:
- **17 JVM + Robolectric Compose UI test suites** (including `ZenithInteractiveSmokeTest` and `HomeGesturesAndMenusRobolectricTest` rendered at Pixel 11 Pro qualifiers `w412dp-h915dp-420dpi`).
- **Android Lint** (`:app:lintDebug`) — catches missing permissions, hardware feature flags, leaks, and Compose anti-patterns.
- **Debug APK assembly** (`app/build/outputs/apk/debug/app-debug.apk`).

## 2. Optional: Real Android Emulator (for Visual Walkthroughs)
This machine currently has **no emulator binary or system image** installed. To add a Pixel-sized API 36 emulator for live visual exploration:

```bash
export ANDROID_HOME="$HOME/Library/Android/sdk"
"$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager" --sdk_root="$ANDROID_HOME" \
  "emulator" \
  "system-images;android-36;google_apis_playstore;arm64-v8a"
"$ANDROID_HOME/cmdline-tools/latest/bin/avdmanager" create avd \
  -n zenith_pixel -k "system-images;android-36;google_apis_playstore;arm64-v8a" -d pixel_8_pro
"$ANDROID_HOME/emulator/emulator" -avd zenith_pixel -no-snapshot-load &
./scripts/verify-zenith.sh --install
```

## 3. Recommended Next Automated Testing Layers
1. **Roborazzi / Paparazzi screenshot diffing** — capture deterministic PNG snapshots of Home, App Drawer (normal + keyboard `h360dp`), Settings Hub, Look & Weather, Quick Notes 2.0, and Charging StandBy on every PR so visual regressions (like missing glass frosting or tight spacing) are caught automatically.
2. **Maestro YAML E2E flows** — script real tap/swipe journeys against an emulator or connected Pixel (swipe up → drawer, open keyboard → scrub wave, tap unread pill → shade, tap Clock/Date, expand Now Playing, toggle Focus Mode).
3. **AndroidX Macrobenchmark** — measure real 120Hz frame timing (jank %) during horizontal page swipes, Now Playing expand/collapse, and app-drawer open.

## 4. Resolved & Deferred Items (v3.0.12 Status)
- **Last verified baseline (`v3.0.12` / Build 41):** `21` suites, `118` tests, `0` failures, `0` errors; `0` lint errors, `27` warnings; `16` PNG renders in `app/build/devin-audit/screenshots/`.
- **Resolved through v3.0.12:**
  - Deleted dead `ControlCenterOverlay.kt` and `AppSwitcherOverlay.kt` files and routed Shade/Recents natively.
  - Added critical-app allow-list protection, Doze/process-death timer session restoration, screen-off usage commit, and `LiquidGlassTextField` focus scroll + `adjustResize`.
  - Switched `ConversationAssistantCoordinator` overlay views to `WeakReference` and added `performClick()` for TalkBack compliance.
- **Deferred (separate hygiene PR):**
  - **Dependency freshness:** 9 minor/major AndroidX version updates available (see `app/build/reports/lint-results-debug.html`).
  - **Minor lint style items:** 7 remaining `ObsoleteSdkInt` checks, 6 `ModifierParameter` ordering warnings, 2 `SetTextI18n` warnings, and 2 `DiscouragedApi` (`getIdentifier`) warnings in `IconPackManager.kt` (inherent to external icon packs).
  - **CI/Local signing mismatch:** Local Mac debug builds use `~/.android/debug.keystore`, while GitHub Actions uses `ZENITH_KEYSTORE_BASE64`. Keep OTA testing aligned to the same signing key.
