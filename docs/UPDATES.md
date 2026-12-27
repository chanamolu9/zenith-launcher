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

## Collaborator Release Workflow

Anyone with write access to `chanamolu9/zenith-launcher` can ship an update to all users in **two quick steps**:

### 1. Bump the version and changelog
Increment `versionCode` by 1 and update `versionName` in `app/build.gradle.kts`:

```kotlin
versionCode = 21
versionName = "2.9.0"
```

Add a matching `## [2.9.0]` section to `CHANGELOG.md` with plain single-line `- ` bullets. Commit and push your changes to `main`.

### 2. Push a release tag (or trigger manually in GitHub UI)
```bash
git tag v2.9.0
git push origin v2.9.0
```

The tag must exactly match `versionName` (`v2.9.0` for `2.9.0`). For **GitHub → Actions → Build & Publish OTA APK Release → Run workflow**, enter the same **already-pushed tag** in the `tag` input. Manual dispatch checks out that existing tag; it does not create or move tags.

GitHub Actions (`.github/workflows/release-apk.yml`) automatically:
1. Requires `ZENITH_KEYSTORE_BASE64` and installs the shared OTA signing keystore.
2. Runs `./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug`.
3. Downloads the APK currently referenced by `update.json`, validates its published SHA-256, and compares its public signing-certificate digest with the newly built APK before publishing. This catches signing-key regressions before users receive an APK that cannot upgrade in place.
4. Builds the OTA artifact from the unchanged `debug` variant (`app-debug.apk`) as `ZenithLauncher-v2.9.0.apk`. Do not switch this workflow to the Play `release` variant without migrating the updater, application ID, signing plan, and docs together.
5. Computes the exact **SHA-256** checksum and byte size.
6. Creates GitHub Release `v2.9.0` with `--verify-tag` and attaches `ZenithLauncher-v2.9.0.apk`. The workflow intentionally does not upload over or edit an existing release.
7. Updates and commits `update.json` on `main` (`[skip ci]`).

### Release-note precedence

1. Manual workflow `release_notes` input wins when supplied.
2. Otherwise the workflow extracts plain `- ` bullets from the matching `CHANGELOG.md` version section.
3. The existing git-log fallback is used only when that changelog section has no bullet list.

Keep changelog bullets as single lines so they can be reused directly in the release and in-app update dialog.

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

`ZENITH_KEYSTORE_BASE64` is required. The workflow fails before building if it is absent, then verifies the built APK against the currently published OTA certificate. The secret is still sensitive even though the keystore uses Android's conventional debug-keystore passwords; do not print or expose it.

---

## Verifying a Published Release

After the workflow succeeds, verify both publication surfaces before announcing the update:

1. Open `https://github.com/chanamolu9/zenith-launcher/releases/latest` and confirm:
   - the expected tag and title;
   - exactly one `ZenithLauncher-vX.Y.Z.apk` asset;
   - the release notes match the intended changelog bullets.
2. Open `https://raw.githubusercontent.com/chanamolu9/zenith-launcher/main/update.json` and confirm:
   - `versionCode` and `versionName` match `app/build.gradle.kts`;
   - `apkUrl` points at the new release asset;
   - `sha256` and `fileSize` match the asset;
   - the notes are the intended user-facing bullets.
3. Optionally download the release asset and compare `sha256sum` with `update.json` before testing installation on a device already signed with the OTA key.

---

## Existing Releases, Reruns & Manual Manifest Recovery

The publishing step uses `gh release create` rather than `--clobber` or release editing. If a release already exists, the workflow fails instead of replacing a potentially distributed artifact.

- **Workflow failed before creating the release:** fix the cause and re-run the same workflow/tag.
- **Release and asset are correct, but the manifest commit failed:** do not recreate the release. Download the published asset, compute its SHA-256 and byte size, then run `scripts/update_manifest.sh` with the exact release URL and notes, inspect the diff, commit, and push `update.json` manually.
- **Release or asset is wrong:** prefer a new patch `versionCode`/`versionName` and tag rather than rewriting history or replacing an artifact users may already have downloaded.

Manual manifest recovery example:

```bash
./scripts/update_manifest.sh \
  --version-code 21 \
  --version-name 2.9.0 \
  --apk ZenithLauncher-v2.9.0.apk \
  --apk-url "https://github.com/chanamolu9/zenith-launcher/releases/download/v2.9.0/ZenithLauncher-v2.9.0.apk" \
  --fallback-url "https://github.com/chanamolu9/zenith-launcher/releases/tag/v2.9.0" \
  --notes-file release-notes.txt
```

Then inspect, commit, and push only the intentional `update.json` change to `main`.
