# Privacy Policy — Zenith Launcher

**Effective Date:** December 24, 2026  
**Developer:** Zenith Launcher (`io.github.chanamolu9.zenithlauncher`)  
**Repository / Contact:** https://github.com/chanamolu9/zenith-launcher

Zenith Launcher is built with a privacy-first, on-device architecture. We do **not** run analytics SDKs, ad networks, user accounts, or tracking servers.

---

## 1. Data Stored Locally on Your Device

All launcher preferences—including pinned apps, folders, custom icon ordering, renamed app labels, hidden apps, Quick Notes, Focus Mode selection, and per-app launch counts—are stored strictly on your device using Android Jetpack DataStore.

If you use **Backup & Restore**, Zenith writes or reads a JSON file only at the location you explicitly choose via Android's Storage Access Framework.

---

## 2. Optional Permissions & How They Are Used

### Approximate Location (`ACCESS_COARSE_LOCATION`) — Optional
- **Purpose:** Used solely when **Animated Weather Background → Live Location** is selected, to fetch local sky conditions and forecasts for your area.
- **Third-Party Weather Providers:** Your approximate (city-level) latitude and longitude are sent ephemerally over HTTPS to:
  - **NOAA National Weather Service** (`api.weather.gov`) for US locations
  - **Open-Meteo** (`api.open-meteo.com`) for global weather and 5-day forecasts
- **Retention:** Zenith does not store your location history or link coordinates to any personal identifier. You may revoke location permission or switch to a static weather scene / Off at any time.

### Installed Applications (`QUERY_ALL_PACKAGES`) — Core Launcher Functionality
- **Purpose:** As an Android Home Screen launcher, Zenith queries installed launchable apps via Android's `LauncherApps` API so you can display, search, organize into folders, and launch your apps.
- **Retention:** Your installed app list never leaves your device.

### Accessibility Service (`Zenith Gestures`) — Optional
- **Purpose:** Used exclusively for optional user-enabled actions:
  1. Lock screen (`GLOBAL_ACTION_LOCK_SCREEN`)
  2. Expand notification shade (`GLOBAL_ACTION_NOTIFICATIONS`)
  3. Open App Switcher / Recents (`GLOBAL_ACTION_RECENTS`)
  4. Open the native Power / Restart menu (`GLOBAL_ACTION_POWER_DIALOG`)
  5. Close monitored Social Media apps when the user's configured viewing timer expires (inspects only `event.packageName` on window state changes)
- **Strict Safeguards:** `canRetrieveWindowContent` is set to `false` in the service configuration. Zenith **never** reads screen text, keystrokes, passwords, or personal content, and collects or transmits **zero** accessibility data.

### Contacts (`READ_CONTACTS`) — Optional
- **Purpose:** Used solely when you enable **Birthdays → Contact Birthday Wishes** to read contact display names, saved birthday dates, and phone numbers so Zenith can remind you at your chosen time and let you send birthday wishes via your preferred messaging or calling app (and optionally detect your own birthday from Android's local "Me" profile).
- **Retention:** Contact information is read strictly on-device, never uploaded to any server, and never shared with third parties.

### Notification Access (`Zenith Unread Dots & Now Playing`) — Optional
- **Purpose:** Powers unread indicator dots on app/folder icons, a short alert preview on icon long-press, and the floating Now Playing media controller pill.
- **Retention:** Active notification counts, previews, and media metadata are kept strictly in volatile RAM while the launcher runs and are never written to disk or transmitted off-device.

---

## 3. Data Sharing & Selling

Zenith Launcher does **not** sell, rent, or share personal data with third parties, advertisers, or data brokers.

---

## 4. Children's Privacy

Zenith Launcher does not knowingly collect personal information from children under 13 (or the applicable age of digital consent in your jurisdiction).

---

## 5. Changes to This Policy

Updates to this Privacy Policy will be posted in this repository (`PRIVACY.md`) with a revised effective date.

---

## 6. Contact

For privacy questions or support, please open an issue at https://github.com/chanamolu9/zenith-launcher/issues.
