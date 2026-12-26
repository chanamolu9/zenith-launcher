# Zenith Launcher — Setup & Permission Inventory (`v3.0.11`)

Every feature in Zenith is classified into either the **Main Setup Walkthrough** (runs once on fresh install AND once for upgrading users with `setupWalkthroughVersion < 1` while preserving all existing settings) or a **Just-in-Time Feature-Enable Setup Sheet** (shown when a user toggles a feature ON that needs permission or setup).

## 1. Main Setup Walkthrough (`SetupWalkthroughOverlay`, 6 Pages)

| Step | Hero Artwork | Title | What It Configures / Shows | Already-Enabled State (Upgrade Users) |
| --- | --- | --- | --- | --- |
| 1 | `setup_hero_home` | Home, Perfected | Default Launcher status + optional inline Name & DOB (preserves existing profile without spoiling birthday celebration) | `Enabled ✓` badge when `isDefaultLauncher`; name/DOB pre-filled |
| 2 | `setup_hero_time` | Mindful Time | Screen-time limits, daily cap, and 5s Forest-style breath pause | `Enabled ✓` when `socialTimerEnabled` or `socialTimerBreathPauseEnabled` |
| 3 | `setup_hero_notifications` | Live Notifications | Notification Listener access for dots, `999+` badges, Now Playing, and hidden/limited suppression | `Enabled ✓` when `isNotificationAccessGranted` |
| 4 | `setup_hero_privacy` | Privacy & Gestures | Optional Accessibility Service (Play-compliant disclosure) for gestures, app lockouts, and Recents | `Enabled ✓` when `ZenithAccessibilityService.isRunning` |
| 5 | `setup_hero_weather` | Live Weather Sky | Location permission for live animated sky backdrop & forecast | `Enabled ✓` when `weatherState.hasLocationPermission` |
| 6 | `setup_hero_assistant` | Smart Assistants | Quick status summary for Hydration, Birthday Wishes, and Reply & Grammar Assistant | Shows live `Enabled ✓` chips for each configured feature |

**Upgrade behavior:** `setupWalkthroughVersion` is separate from `onboardingCompleted`. Upgrading users keep 100% of their saved preferences, see every already-configured step marked `Enabled ✓`, and can tap `Skip` or `Done` anytime. Users can replay it from **Settings → System, Reboot & Backup → Replay Setup Walkthrough**.

## 2. Just-in-Time Feature-Enable Setup (`FeatureSetupDialog`)

| Feature | Trigger | Hero Artwork | Action / Permission |
| --- | --- | --- | --- |
| **Accessibility Service** | Toggle/gesture/timer needs Accessibility | `setup_hero_privacy` | Play-compliant disclosure → Android Accessibility Settings |
| **Notification Access** | Unread dots, badges, Now Playing, or blocker needs listener | `setup_hero_notifications` | Opens Android Notification Listener Settings |
| **Live Weather Location** | Turning on Live weather without location | `setup_hero_weather` | Requests `ACCESS_COARSE_LOCATION` |
| **Birthday Wishes** | Enabling Contacts / SMS / Exact Alarms | `setup_hero_assistant` | Requests Contacts / SMS (with Android 13–16 Restricted guide) / Exact Alarms |
| **Health & Hydration** | Enabling reminders | `setup_hero_time` | Requests Notification permission + opens Hydration Check-In |
| **Reply & Grammar Assistant** | Enabling assistant | `setup_hero_assistant` | Accessibility readiness note + allow-listed apps link |
| **Screen Time & Breath Pause** | Enabling limits or breath pause | `setup_hero_time` | Explains daily cap, notification blocking & critical-app allow-list |
