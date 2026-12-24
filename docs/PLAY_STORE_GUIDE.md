# Google Play Store Submission Guide — Zenith Launcher

Zenith Launcher (`io.github.chanamolu9.zenithlauncher`) is pre-configured to meet 2026 Google Play technical and policy requirements (`compileSdk = 36`, `targetSdk = 36`, R8 release bundle, Prominent Disclosure, and zero hidden-API reflection).

---

## 1. Create Your Release Signing Keystore (One-Time, Local Machine)

Run this on your own computer (keep the `.jks` file and passwords safely backed up—Google Play uses this as your upload key):

```bash
keytool -genkeypair -v \
  -keystore zenith-upload.jks \
  -keyalg RSA -keysize 2048 -validity 10000 \
  -alias zenith-release
```

Create a local `keystore.properties` in the repo root (already listed in `.gitignore` so it is never committed):

```properties
storeFile=zenith-upload.jks
storePassword=YOUR_STORE_PASSWORD
keyAlias=zenith-release
keyPassword=YOUR_KEY_PASSWORD
```

Build the signed Android App Bundle (`.aab`) for Play Console upload:

```bash
./gradlew :app:testDebugUnitTest :app:bundleRelease
# Output: app/build/outputs/bundle/release/app-release.aab
```

---

## 2. Play Console Policy Declarations (Copy-Paste Ready)

### A. Privacy Policy URL
```text
https://github.com/chanamolu9/zenith-launcher/blob/main/PRIVACY.md
```

### B. `QUERY_ALL_PACKAGES` Declaration
- **Core purpose category:** *Home screen / Launcher app* (`android.intent.category.HOME`).
- **Justification:**
  > Zenith Launcher is a full Android Home Screen launcher (`CATEGORY_HOME`). It uses `LauncherApps` and `QUERY_ALL_PACKAGES` strictly to discover, display, search, organize into folders, and launch the user's installed applications on-device. The installed app list is never transmitted off the device.

### C. `AccessibilityService` API Declaration
- **Is your app an accessibility tool?** No (uses Accessibility API for optional gesture shortcuts).
- **Prominent Disclosure:** Displayed automatically before opening Android Accessibility Settings (both in Settings and when triggering a protected gesture).
- **Explanation for Reviewer:**
  > Zenith Launcher offers optional Home screen gestures (Lock Screen, Expand Notification Shade, and Open App Switcher/Recents) powered by `ZenithAccessibilityService`. The service configures `canRetrieveWindowContent="false"`, requests no window inspection flags, never reads screen text or user inputs, and sends zero data off the device.
- **Required Video:** Record a ~30-second phone screen video showing:
  1. Opening **Zenith Settings → Home Screen Gestures → Enable App Switcher, Lock & Notification Gestures**
  2. The **Accessibility Service Disclosure** dialog appearing → tapping **Agree & Open Settings**
  3. Enabling **Zenith Gestures** in Android Settings
  4. Returning to Home and double-tapping to lock the screen or tapping the App Switcher button.
  Upload as an unlisted YouTube link and paste into Play Console.

### D. Data Safety Form Summary
- **Does your app collect or share any of the required user data types?**
  - **Approximate Location** — *Collected: Yes (ephemeral only)*, *Shared: No*, *Optional: Yes*, *Purpose: App functionality (fetching live local weather from NOAA/Open-Meteo)*, *Processed ephemerally: Yes*, *Encrypted in transit (HTTPS): Yes*.
  - **App Info / Installed Apps, Notifications, Notes, Settings** — Processed strictly on-device, never transmitted off the device (*Not collected*).

---

## 3. Store Listing Assets Checklist

- **App Name:** `Zenith Launcher — Liquid Glass`
- **Short Description (≤ 80 chars):**
  > Minimalist Liquid Glass launcher with live weather skies, Spotlight & Focus Modes
- **App Icon:** 512 × 512 PNG (32-bit, no alpha)
- **Feature Graphic:** 1024 × 500 PNG
- **Phone Screenshots:** 4–8 screenshots from your phone (Home screen with Cloudy/Rain weather + Liquid Glass icons, Weather Forecast Sheet, Secondary Page + Frequently Used dock, Spotlight Search over animated weather, Settings / Focus Modes).

---

## 4. Closed Testing Track (New Personal Play Accounts)

1. Upload `app-release.aab` to **Testing → Closed testing** and complete all policy forms above.
2. Share the Play opt-in link with **15–20 real Android testers** (buffer above the **12-tester minimum**).
3. Keep at least **12 testers opted in continuously for 14 days**, collect feedback, and push at least 1 update if testers report tweaks.
4. Apply for **Production Access** on the Play Console Dashboard.
