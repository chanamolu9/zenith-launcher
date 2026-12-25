# Zenith Launcher — In-App OTA Update System & Collaborator Release Guide

Starting with **v2.7.0**, Zenith Launcher includes a built-in, dual-source OTA (Over-the-Air) update system so both you and **any collaborator** working on `chanamolu9/zenith-launcher` can ship new versions straight to every installed phone in one step.

---

## How the In-App Updater Works

1. **Dual-Source Check (Automatic & Manual)**:
   - Every 12 hours (configurable in **Zenith Settings → App Updates → Auto-Check for Updates**) or whenever the user taps **Check for Updates Now**, Zenith checks **both**:
     1. `https://raw.githubusercontent.com/chanamolu9/zenith-launcher/main/update.json` (fast manifest with exact SHA-256 checksum, file size, and curated changelog), **and**
     2. `https://api.github.com/repos/chanamolu9/zenith-launcher/releases/latest` (GitHub Releases API fallback — so even if someone creates a GitHub Release with an `.apk` asset manually without touching `update.json`, phones still receive it!).
   - Zenith compares both sources via `AppUpdateEngine.selectBestRelease`, preferring whichever has a usable direct `.apk` URL and the newest SemVer.
2. **Non-Intrusive Home Banner + Liquid Glass Dialog**:
   - When a newer version is available, a compact glowing **Update vX.Y.Z ready · Tap to install** pill appears on the Home screen (and in **Settings → App Updates**).
   - Tapping it opens a Liquid Glass **What's New** dialog with a **Download & Install** button.
3. **Verified 1-Tap In-Place Install**:
   - Zenith downloads the `.apk` into its private `cacheDir/updates/` folder with a live MB / percentage progress bar.
   - Before invoking Android's Package Installer via `FileProvider`, Zenith validates:
     - **APK/ZIP magic header** (`PK\x03\x04`) so HTML error pages can never be handed to the installer.
     - **Exact SHA-256 digest** against `update.json` (when provided).
   - If Android's *"Install unknown apps"* permission has not been granted yet, the button guides the user directly to that system toggle and flips to **Install Now** as soon as they return.
4. **Google Play Compliance**:
   - `REQUEST_INSTALL_PACKAGES` is declared **only** in `app/src/debug/AndroidManifest.xml` (`BuildConfig.ENABLE_SELF_UPDATE = true`).
   - Play Store `release` builds (`.aab`) strip that permission completely and set `BuildConfig.ENABLE_SELF_UPDATE = false`, redirecting users to the Google Play Store listing instead.

---

## Collaborator Release Workflow (1 Command!)

Anyone with write access to `chanamolu9/zenith-launcher` can ship an update to all users in **two quick steps**:

### 1. Bump the version in `app/build.gradle.kts`
Increment `versionCode` by 1 and update `versionName`:

```kotlin
versionCode = 21
versionName = "2.9.0"
```

Commit and push your changes to `main`.

### 2. Push a release tag (or trigger manually in GitHub UI)
```bash
git tag v2.9.0
git push origin v2.9.0
```

That's it! GitHub Actions (`.github/workflows/release-apk.yml`) automatically:
1. Runs the full unit test suite (`./gradlew :app:testDebugUnitTest`).
2. Builds `ZenithLauncher-v2.9.0.apk`.
3. Computes the exact **SHA-256** checksum and byte size.
4. Creates GitHub Release `v2.9.0` and attaches `ZenithLauncher-v2.9.0.apk`.
5. Updates and commits `update.json` on `main` (`[skip ci]`).

Alternatively, any collaborator can open **GitHub → Actions → Build & Publish OTA APK Release → Run workflow** right from their browser!

---

## Important: Keeping APK Signatures Compatible Across Collaborators

Android only allows an **in-place upgrade** (preserving all app data & home layouts) when the new APK is signed with the **same signing key** as the installed APK.

To make sure GitHub Actions builds and collaborator builds always upgrade in-place cleanly:
1. Encode the maintainer's debug keystore once:
   ```bash
   base64 -w0 ~/.android/debug.keystore
   ```
2. In GitHub, go to **Repository Settings → Secrets and variables → Actions → New repository secret**:
   - **Name**: `ZENITH_KEYSTORE_BASE64`
   - **Value**: the base64 output from step 1.

Once set, **every** CI release triggered by **any** collaborator is automatically signed with the identical key — so every phone updates in-place with zero data loss and zero need to share the keystore file manually! (The workflow checks `ZENITH_KEYSTORE_BASE64` inside `run:` via `env:` rather than in a step-level `if:` condition, as required by GitHub Actions.)

---

## Manual Manifest Update (Optional)

If you ever host an APK outside GitHub Releases (e.g., Google Drive direct download), run:

```bash
./scripts/update_manifest.sh \
  --version-code 20 \
  --version-name 2.8.0 \
  --apk ZenithLauncher-v2.8.0.apk \
  --apk-url "https://..." \
  --fallback-url "https://..."
```

Then commit and push `update.json` to `main`.
