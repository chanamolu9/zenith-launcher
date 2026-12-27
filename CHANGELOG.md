# Changelog

All notable changes to **Zenith Launcher** are documented in this file.

## [3.0.22] - 2026-12-27
### Fixed & Improved
- **Reply & Grammar Assistant — Native US English & 1-Tap UX Upgrade**:
  - **Missing-Verb & Holiday Grammar Fixes**: Offline US English engine now catches missing verbs and awkward plurals (e.g. `"Hope you all a great holidays"` → `"Hope you all have a great holiday season!"`), adapts to holiday/group-chat context (e.g. `"Merry Christmas, everyone! Hope you all have a great holiday season!"`), and never prepends awkward `"Sounds good!"` fillers to greetings or wishes.
  - **Cleaner Chat Context Reading**: Filters out emoji-only reactions and Google Messages smart-reply chip buttons (`😊`, `👍`, `RCS message`, etc.) so the assistant reads actual chat messages instead of UI chips.
  - **1-Tap Replace & Cleaner Floating Card**: Deduplicates identical suggestions, lets you tap anywhere on a suggestion card to immediately replace your draft in the chat box (with a compact `Copy` pill alongside), displays the `"Why this works"` coaching note, adds inline `Shorter` / `More Casual` / `More Formal` refine buttons, and shows a clear hint when running in offline mode vs. Gemini AI mode.

## [3.0.21] - 2026-12-27
### Added & Enhanced
- **Native US English Conversation Assistant & Idea Polisher — Multi-Source Upgrade**:
  - **On-Device ML Kit Screenshot OCR (`ScreenshotOcrExtractor`)**: Added `com.google.mlkit:text-recognition` and `ACTION_SEND_MULTIPLE` (`image/*`) support so sharing one or more chat screenshots—or picking a screenshot directly via the new **Screenshot OCR** button inside the Composer—automatically extracts conversation bubbles on device (in RAM only), distinguishes sender vs. receiver via left/right bounding-box alignment, and detects group-chat speaker names.
  - **Pluggable `ContextSource` Pipeline (`ContextSource.kt`)**: Added `ConversationThread`, `ContextSource`, `NotificationContextSource`, `AccessibilityContextSource`, and `ContextSourcePipeline`, plus 1-tap **Recent Notification Threads** chips inside the Composer sheet so you can load active WhatsApp, Messages, Telegram, Slack, or Teams threads without leaving Zenith.
  - **Native US English Mechanics & Spelling**: Added American English spelling normalization (`colour` → `color`, `favourite` → `favorite`, `organise` → `organize`, `realise` → `realize`, `cancelled` → `canceled`, `travelling` → `traveling`), stiff-phrasing rewrites (`I am writing to inform you` → `Just wanted to let you know`), explicit American spelling & group-chat speaker awareness directives in `NativeUsPromptBuilder`, and Android 17+ Accessibility guidance in Settings.

## [3.0.20] - 2026-12-27
### Fixed
- Folder setup search keeps the query and matching apps visible above the keyboard.
- Home long-press menus and drag-to-group work without competing for the same gesture.
- Folders adapt to the Home grid and show a placement outline while dragging.

### Changed
- Quick Notes swipe to complete and move out of Home, search, and the active list. Restore or delete them in Completed.
- Added spring press feedback to Home, the drawer, Settings, and Quick Notes, and smoothed the alphabet rail.
- The Reply Assistant adds US English styles, reply refinements, and Draft Reply for supported chat notifications. Gemini remains optional.

## [3.0.19] - 2026-12-26
### Fixed
- **Eliminated Dead Space Inside Folders**:
  - `ExpandedFolderTile.kt`: tightened card inner padding (`10dp → 8dp`, pill `horizontal 12dp → 10dp`), scaled icons cleanly to fill measured slots (`fittedIconSize`, sparse-folder row collapsing via `matrixRowCounts`), and eliminated ghost empty rows across `LARGE_2X2`, `LARGE_3X3`, `FEATURED_1_PLUS_4`, and `HORIZONTAL_PILL`.
  - `FolderComponents.kt`: tightened compact `HomeGridFolderItem` 2×2 preview padding/gaps (`1.5dp`), removed the forced `120dp` minimum height floor on `LiquidGlassFolderOverlay`, switched multi-app overlays (`>= 4` apps) to a sleek **4-column** grid with exact adaptive height, and tightened outer padding/spacers (`20/18dp → 16/14dp`, `10/10/8dp → 6dp`).
  - Added rendered visual proof (`.stitch/folder_deadspace_audit.png`) and tightened regression assertions across `HomeGridLayoutMathTest` and `HomeFolderScreenshotAuditTest` (174 tests passing).

### Research & Design
- Completed competitive List View research (`Niagara`, `Before`, `Olauncher`, `iOS App Library`, `Nothing OS`) and created 3 side-by-side **Figma** redesign mockups (Option A Adaptive Glass Pill List with Inline Folder Expand recommended).

## [3.0.18] - 2026-12-26
### Added
- **Apple-Style Clear Glass App Icons (`GlassIconStyle.CLEAR_GLASS`)**: Added an allocation-free, adaptive **Clear Glass** icon style alongside `Crystal Glass`, `Frosted`, and `Standard` (with `Crystal Glass` kept as default). Features luminance-preserving monochrome glyph filters (pearlescent silver-white in Dark mode, smoked graphite/slate in Light mode), translucent glass backing, Fresnel inner rim, subtle chromatic edge dispersion, tilt-reactive specular shimmer, and strict `.clip(shape)` ordering before `.drawWithCache` (`ClearGlassIconOptics.kt`, `GlassIconStyleChipRow`, `ClearGlassIconTest`).

### Fixed
- **Quick-Open Expanded Folder Proportions & Inner Icons**: Capped sparse-page row height in `DraggableAppGrid.kt` by square cell geometry (`cellHeight`: `249dp → 117dp`, rendered `LARGE_2X2` folder: `244×491dp` aspect `2.01 → 237×226dp` aspect `0.95`, `Media`/`Gemini` pitch: `265dp → 132dp`), added a `0.95..1.18` aspect safety clamp, and scaled inner icons proportionally to card size (`LARGE_2X2`: `38dp / 4.8% → 53dp / 21.3%` coverage) with 0/900 two-row sparse matrix failures (`HomeGridLayoutMathTest`, `HomeFolderScreenshotAuditTest`).
- **Expanded Folder Expand Affordance & Drag Passthrough**: Removed the overlapping `48dp` bottom-right expand overlay in `ExpandedFolderTile.kt`, added non-overlapping expand controls across labeled, hidden-label, and `HORIZONTAL_PILL` cards, added `OverflowPillSlot` semantics, and threaded `enableLongClick` down into `FolderDirectAppIcon` so grid drags work from any slot.
- **Compact Folder White Glow & Birthday Rim Clipping**: Added `.clip(shape)` / `.clip(cardShape)` before external `.drawWithCache` blocks in `FolderComponents.kt` and `BirthdayComponents.kt`, eliminating the unclipped specular circle halo above compact folders (previously `19.8–24.3dp` overflow).
- **Folder Setup Wizard UX & Dead Code Cleanup**: Kept app rows stationary when toggling selection (plus selected-count pill and 1-based order badges), keyed all wizard states and `MainActivity` call sites to prevent stale leaks, set `scrollableBody = false` on `LiquidGlassDialog`, added step-aware `BackHandler`, and removed unused legacy `FolderEditorDialog`.
- **Single-Layer Glass, List Alignment & Dock Spacing**: Flattened nested glass icons in `FrequentAppsGlassSection` and `RecentAppsSwitcherStrip`, replaced `reactiveGlassTouch` on the Frequent dock with `springPressScale`, widened 4-app dock label lanes (`77.7dp → 83.8dp`), aligned Home list folders with app rows (center alignment, hidden icons, `34dp` empty-folder slot, tighter `13dp` mini-grid), normalized `18dp`/`24dp` radii, and matched async icon placeholder shape to the active icon shape.

## [3.0.17] - 2026-12-26
### Fixed
- **App Drawer Search Typing & IME Stability**: Replaced the async `projectedFlow` round-trip in `DrawerSearchBar` with synchronous local `TextFieldValue` state and versioned external query resets (`searchQueryExternalRevision`) so rapid typing, mid-string cursor edits, backspace, and IME composition never drop or jump characters.
- **Synchronous Auto-Launch & Submit Safety**: Split projection into a cached blank-query base plus `LauncherStateProjector.withSearchResults(...)`, moved `autoLaunchSingleResult` behind a 450 ms settled-query debounce suppressed during IME composition or ambiguous Spotlight hits (`shouldScheduleSearchAutoLaunch`), and made `launchTopSearchMatch()` read synchronous `searchQuery.value`.
- **Overlay Focus & Settings Input Stability**: Replaced `MainActivity`'s overly broad global focus-clearing `LaunchedEffect` with `shouldClearKeyboardFocus(...)`, guarded disposal clears in `AppDrawerScreen` and `QuickNotesScreen` so they only clear when owning focus, kept focus/keyboard active after clearing drawer search, expanded search/note input tap targets, and removed live typed values from `remember(...)` keys in `SettingsV3Submenus.kt` (`modelName`, `weightKg`, `ageOverride`).

### Added
- **Interactive Compose Test Suite (+21 tests, 158 total)**: Added `AppDrawerSearchTypingTest` (9 tests), `LauncherInteractiveFlowsTest` (7 tests), `SearchAutoLaunchGuardTest` (4 tests), and a `withSearchResults` unit test in `LauncherStateProjectorTest`.

## [3.0.16] - 2026-12-26
### Added
- **OnePlus-Style Customizable Folders & 3-Step Setup Wizard**: Added `COMPACT_2X2`, `LARGE_2X2`, `LARGE_3X3`, `FEATURED_1_PLUS_4`, and `HORIZONTAL_PILL` folder styles with downgrade-safe persistence (`folder_appearances`), Backup v3 `"appearance"`, density-first `HomeGridPlacementEngine` + overflow safety, 3-step `FolderSetupWizard`, tile-anchored `99+` badges, `+99` overflow caps, flat Home list rows with 2×2 folder previews, and direct-launch semantics.
- **Indian-English & Birthday Grammar Engine**: Upgraded `MessageAssistantEngine` to a 5-stage ordered pipeline handling Indian-English phrasing and birthday wish normalization (e.g., `"many many happy wishes"` → `"Happy birthday!"`), plus stale-apply guards in `ConversationAssistantCoordinator` and UX improvements in `ConversationAssistantSheet`.

### Fixed
- **Notification Bypass for Daily Cap & Quick Breather**: Closed both in-app and system notification-shade bypass paths for daily-capped and Quick Breather apps using 15s approval tokens and `EXTRA_BREATH_PAUSE_PKG` / `EXTRA_BLOCKED_LIMIT_PKG`.
- **Keyboard Focus Routing & Stitch Polish**: Fixed cross-overlay focus leaks across `AppDrawerScreen`, `QuickNotesScreen`, `MainActivity`, and `ConversationAssistantCoordinator`, plus Stitch Loop polish (`28dp` folder overlay, `18dp` drawer rows, `24dp` glass default, `springPressScale`).

## [3.0.15] - 2026-12-26
### Fixed
- **Unread Notification Badge Top-Edge Clipping**: Fixed top-edge clipping of unread notification badges on icons and folders with `UnreadBadgeClippingTest`.

## [3.0.14] - 2026-12-26
### Fixed
- **Tilt-Reactive Liquid Glass Reflections**: Fixed the hard rectangular cutoff seam in `LiquidGlass.kt` (`translate { drawRect(...) }` → seamless circular radial `drawCircle`), restored zero-allocation rotating specular rim reflections via `Shader.setLocalMatrix` across `LiquidGlass.kt`, `AppIconView.kt`, and `FolderComponents.kt`, and upgraded icon/folder meniscus glints to smooth radial glass domes.
- **Tilted Reflection Verification**: Added `LiquidGlassReflectionTest` rendering `0.0 / 0.0`, `+0.95 / -0.60`, and `-0.95 / +0.70` tilt states (`19_liquid_glass_tilted_audit.png`) to visually verify zero seams before release.

## [3.0.13] - 2026-12-25
### Changed
- **Setup Walkthrough Rollout (Version 2)**: Bumped `CURRENT_SETUP_WALKTHROUGH_VERSION` to `2` so both fresh installs and existing users updating from `v3.0.11`/`v3.0.12` walk through the polished, keyboard-safe, Light-Theme-readable setup menu once while keeping all saved preferences and showing `Already Enabled` badges on configured steps.

## [3.0.12] - 2026-12-25
### Fixed
- **Setup Keyboard Overlap & Global Focus Scroll**: Switched `MainActivity` from `adjustNothing` to `adjustResize`, added `.imePadding()`, hero/footer collapse while typing, pager swipe lock, and a `Done` button to `SetupWalkthroughOverlay`, plus `BringIntoViewRequester` focus scrolling on `LiquidGlassTextField` across the app.
- **Light Theme Setup Readability**: Added AA-contrast Light Theme headline gradients and wrapped hero artwork in a rounded dark-obsidian glass showcase card when in Light Theme.
- **Timer Restoration After Process Death**: `reconcilePersistedSession` now resumes only the remaining time before the persisted deadline instead of resetting to a full session.
- **Legacy Critical-App Protection**: `LauncherStateProjector` now filters critical packages even if hidden before upgrading, and `restoreFromBackup` uses dynamic critical-app resolution.
- **Setup Profile & Mindful Limits**: Preserved month/day-only edits in Step 1 (`dobEdited`), and made `"Enable Mindful Limits"` enable both `socialTimerEnabled` and `socialTimerBreathPauseEnabled`.
- **Now Playing Polish & Docs**: Fixed inverted expand/collapse chevron arrows, hid the overlay until its anchor is measured on frame 1, synced `docs/SETUP_INVENTORY.md`, and added direct `NowPlayingSharedOverlayPill` + Light Theme setup tests.

## [3.0.11] - 2026-12-25
### Added & Polished
- **Isometric AMOLED Setup Walkthrough & Feature Setup Sheets**: Added a 6-step swipeable `SetupWalkthroughOverlay` and reusable `FeatureSetupDialog` with custom isometric frosted-glass 3D hero artwork (`46 KB` WebP total), gradient headlines, glowing pill CTAs, and `docs/SETUP_INVENTORY.md`.
- **Non-Destructive Upgrade Walkthrough**: Added `setupWalkthroughVersion` (separate from `onboardingCompleted`) so existing users keep all saved preferences while walking through once with already-enabled items marked `Already Enabled ✓`, plus a **Replay Setup Walkthrough** button inside **Settings → System, Reboot & Backup**.
- **Now Playing Shared-Transition Morph & Glass Lean**: Added `NowPlayingSharedOverlayPill` in a sibling `SharedTransitionLayout` with a fixed `60.dp` Home slot so expanding never remeasures the Home pager, plus DroidGlass-style bounded `tanh` press lean (`directionalGlassLean`) on Now Playing only.

### Fixed
- **Critical-App Protection**: Added dynamic + static allow-list protection for default dialer, default SMS, `ACTION_SET_ALARM` handlers, telephony, and emergency packages across Hide, Monitored Apps picker, `SettingsRepository`, `LauncherViewModel`, and backup restore.
- **Notification Accuracy & Rebinding**: Sorted active notifications newest-first before building previews, validated title/text before incrementing `unreadCounts`, and added `requestRebindIfDisconnected` on resume.
- **Doze & Screen-Off Timer Safety**: Persisted active social-timer sessions with `elapsedRealtime()`, reconciled them in `onServiceConnected()`, and committed usage immediately on `ACTION_SCREEN_OFF`.

## [3.0.10] - 2026-12-25
### Added
- **Birthday Reminder Quick Snooze (10, 20, 30, 45, 60 min)**: Added a **Snooze** action button directly on every Birthday notification. Tapping **Snooze** opens a compact Liquid Glass duration picker with 1-tap **10 min**, **20 min**, **30 min**, **45 min**, and **60 min (1 hr)** options (plus a **Send Now** shortcut), dismissing the current notification and re-firing it on time with your cake icon and this year's fresh draft.

## [3.0.9] - 2026-12-25
### Polished
- **Birthday Cake Status-Bar Icon**: Replaced the Zenith logo icon on Birthday reminder notifications with a crisp monochrome **birthday cake with lit candle** vector icon (`ic_notif_birthday_cake`) so birthday notifications are immediately recognizable in the top status bar.

## [3.0.8] - 2026-12-25
### Added & Changed
- **1-Tap Birthday Wish Notifications → Selected Messaging App**:
  - On a toggled-ON contact's birthday at their scheduled time, Zenith fires a crisp Birthday notification previewing this year's drafted wish.
  - Tapping the notification (or its **Open `<App>`** button) directly launches your chosen messaging app (**WhatsApp**, **Google Messages**, **Telegram**, **Instagram**, **Signal**, **Messenger**, **Teams**, **Gmail**, etc.) pre-filled with the contact and drafted message so you just tap **Send** (with an **Edit Draft** action if you want to tweak it first).
  - Restored the **Default Messaging App** selector chips in **Settings → Birthdays & Wishes** alongside the **Upcoming Birthdays This Week** list and per-contact **ON / OFF** toggles (with zero Home screen birthday banner and no `SEND_SMS` restricted-setting headaches).
- **Fresh Yearly Rotating Birthday Drafts**:
  - Added 12 distinct, warm Birthday wish templates that automatically rotate every calendar year per contact so you never send the exact same message two years in a row, plus a **Fresh Draft ↻** shuffle chip inside the wish dialog.

## [3.0.7] - 2026-12-25
### Changed & Fixed
- **Upcoming Birthdays This Week Only**: **Settings → Birthdays & Wishes** now shows only contacts with birthdays coming up in the next 7 days (`Today` through `+7 days`), removing distant year-away birthdays from the list.
- **Per-Contact Silent Auto-Send Toggle**: Every upcoming birthday row now includes a dedicated **ON / OFF switch**—turn it ON to silently and automatically send a Birthday SMS at that contact's selected time (default or custom per-contact time), or leave it OFF so no message is ever sent.
- **100% Silent Automatic Delivery (No Banners, No Notifications)**:
  - Removed the Home screen Birthday banner pill (`HomeBirthdayBannerPill`) and all Birthday status-bar notifications.
  - Enabled contacts now send silently in the background via Android `SmsManager` at their scheduled time without requiring any banner tap, popup, or confirmation click (and update quietly to `Sent ✓` in Settings once the carrier confirms delivery).

## [3.0.6] - 2026-12-25
### Added & Fixed
- **App Limit Lockdown & Notification Blocking**: Added Zenith's `TimeLimitReachedDialog` shield for daily-capped apps and blocked/auto-cancelled notifications, badges, and previews for both capped-out limited apps and hidden apps (including Work Profile `work:<serial>/` keys).
- **Standalone Mindful Breath Pause**: Enabled the 5-second `SocialBreathPauseDialog` to work even when auto-close is off, and re-checked the daily cap on continue.
- **Loopholes Closed**: Blocked hidden/capped-out launches via notification taps and Now Playing, ignored screen-off timer sessions, blocked wall-clock rollback resets, and kept Zenith's status-bar icon auto-cleared on exit.
- **Swipe Performance**: Paused `WeatherBackdrop` during `HorizontalPager` scroll, replaced `reactiveGlassTouch` on grid cells with `springPressScale`, deferred `toAndroidRect()` to click in `AppDrawerScreen`, and aligned `AppIconView` meniscus gradient bounds.
- **UI/UX & Theme Parity**: Normalized row heights and touch targets (`64dp` Settings Hub, `56dp` switch/drawer rows, `52dp` Quick Notes rows, `54dp` Now Playing header, larger Birthday `Reset` pill), updated drawer unread pill/badges to `primaryContainer`/`onPrimaryContainer` (`999+` cap), added IME-open dot-collapse to `WaveAlphabetScroller`, and replaced hardcoded `Color.White` colors in Settings with theme-aware tokens.
- **Testing**: Added `AppLockdownAndBreatherTest` (6 unit + Robolectric click-through tests).

## [3.0.5] - 2026-12-25
### Changed & Fixed
- **Welcome Onboarding (First Name, Last Name & Date of Birth) & Surprise Birthday Privacy**:
  - Removed the **"Your Birthday Celebration"** section (and owner birthday subtitle) from **Settings → Birthdays & Wishes** so your animated birthday greeting remains a genuine surprise.
  - Upgraded the Welcome onboarding dialog with dedicated **First Name**, **Last Name**, and **Date of Birth** (Month, Day, Year) inputs without spoiling the birthday celebration, and fixed the trigger so it appears on **both fresh installs and app upgrades** whenever onboarding has not yet been completed.
- **Social Wellbeing — Instant Notification Auto-Clear**:
  - The 1-minute Social Media Timer warning notification now auto-clears immediately whenever you close or leave the social media app, lock the screen, return to Zenith Home, or when Zenith closes the app at time limit (plus a 60-second safety timeout).
  - Removed the lingering post-close status-bar notification so no Zenith icon remains at the top of the screen once a social media app is closed (the brief in-app Home Snackbar remains).
- **Reply & Grammar Assistant — Reliable In-App Overlay, Smarter Polishing & Direct App Selection**:
  - Fixed why the floating `✦` bubble was not appearing inside WhatsApp, Google Messages, Instagram, Telegram, and other chat apps: `ConversationAssistantCoordinator` now renders directly via `TYPE_ACCESSIBILITY_OVERLAY` (with `TYPE_APPLICATION_OVERLAY` fallback), works immediately without needing a separate overlay permission, scans up to 650 nodes to locate deep chat composers and chronological conversation history, positions both the floating bubble and expanded card cleanly above the keyboard, and refreshes live text & chat context on every tap.
  - Added Instagram, Snapchat, Viber, Telegram variants, AOSP/OEM Messages, LinkedIn, X, Threads, and Reddit to the default messaging/social apps list, added a top Live Readiness banner and direct 1-tap installed app chips inside **Settings → Reply & Grammar Assistant**, and upgraded the on-device grammar/spelling & context-aware sentence polishing engine.

## [3.0.4] - 2026-12-25
### Fixed
- **Birthday Wishes Honest Delivery Status & Dual-SIM SMS Fix**:
  - Eliminated false `"Sent ✓"` badges: dismissing the Home birthday banner, opening WhatsApp/SMS/Share, or merely queuing an SMS no longer prematurely marks a contact as sent.
  - `SMS (Auto)` now binds explicitly to the device's default SMS subscription (`getDefaultSmsSubscriptionId`) for dual-SIM/eSIM phones, normalizes formatted phone numbers (`(555) 123-4567` → `5551234567`), tracks multipart SMS delivery accurately (`EXTRA_FINAL_PART`), and only marks `"Sent ✓"` after carrier confirmation (`Activity.RESULT_OK`)—showing clear error reasons if the carrier rejects delivery.
  - Added **Reset** (clear stuck Sent status) and **Mark Sent** (for third-party apps like WhatsApp where Android requires tapping Send manually) inside the Send Birthday Wish dialog; changing a contact's wish channel or scheduled time also clears any stale sent state.
- **Reply & Grammar Assistant In-App Overlay Reliability**:
  - Ignored transient IME/keyboard and SystemUI accessibility events so opening the keyboard inside WhatsApp or Google Messages no longer dismisses the floating `✦` bubble.
  - Added `FLAG_NOT_FOCUSABLE` on the expanded Assistant Card so it never steals keyboard focus, improved active window & editable field detection across WhatsApp/Messages, and refreshed the focused input node before `Replace Text`.

### Added & Enhanced
- **Health & Hydration First-Check-In Flow & Safe Skip Recalculation**:
  - Added a persisted **First Daily Reminder Time** picker (default `8:00 AM`) in **Settings → Health & Hydration**.
  - At the First Daily Reminder Time, Zenith fires an audible high-importance (`IMPORTANCE_HIGH`) **Baseline Check-In Notification** with an inline reply (`RemoteInput`) to enter how much water you already drank today, a quick **0 / None yet** button, and an automatic 30-minute grace fallback that assumes `0` until updated.
  - Dynamically subtracts prior intake from your personalized daily goal and schedules subsequent interval reminders displaying the exact target amount to drink (`Drink 250 mL now`), each with **Done** and **Skip** action buttons.
  - Tapping **Skip** marks that slot skipped (`0` consumed) and immediately redistributes the remaining water across remaining intervals with strict healthy guardrails (`150–350 mL` per reminder, `≤ 750 mL/hr` max physiological rate, bedtime taper preserved, excess safely trimmed rather than forcing late-day chugging).
  - Added a **Today's Remaining Intervals** card in Settings with 1-tap **Done** and **Skip & Recalculate** controls.

## [3.0.3] - 2026-12-25
### Fixed & Polished
- **Smooth Animations & Reactive Touch**: Added `animateItem()` placement transitions and `reactiveGlassTouch` feedback across App Drawer notification pill, Reply Assistant tile, Work Profile filter row, and Focus banner; added smooth `AnimatedVisibility` enter/exit transitions on the Weather sheet location prompt and App Actions inline notification preview card.
- **CI Node 24 Upgrade**: Upgraded `.github/workflows/release-apk.yml` from `actions/checkout@v4` & `actions/setup-java@v4` to `actions/checkout@v6` & `actions/setup-java@v5` to eliminate Node 20 deprecation warnings.

## [3.0.2] - 2026-12-25
### Removed
- **Custom Control Center & App Switcher Overlays**: Deleted unused `ControlCenterOverlay.kt` and `AppSwitcherOverlay.kt` (~2,041 lines), removed the `CC` dock orb, removed the dead *"Zenith Control Center"* and *"Custom App Switcher"* toggles from Settings (DataStore keys kept intact for backup compatibility), and removed the unused `controlCenterNowPlaying` state field from `LauncherViewModel`.

### Changed
- **Native System Shade & Recents Routing**: Defaulted fresh-install swipe-down action to `NOTIFICATIONS`, routed `CONTROL_CENTER` / `APP_SWITCHER` actions directly to Android's native shade / Recents, and updated stale UI labels to **Gestures & System**, **Notifications Shade**, **Shade**, and **Recents** (including Spotlight search shortcuts and Accessibility disclosure copy).
- **Unified Theme & Frosted Glass (`ZenithTokens`)**: Added `ZenithTokens.kt` with shared surface scrims, frost sheen, and gradient rims across Settings Hub & submenus, App Drawer, Charging StandBy, Weather sheet, and Notification sheet.
- **Niagara Wave Scroller & Keyboard Adaptation**: Upgraded `WaveAlphabetScroller` to a true 42% screen-width Gaussian bell-curve arc with dynamic font-size scaling and display striding when the keyboard is open; unread notification pill now opens the stock shade (`Open Shade ›`).
- **Smoother Now Playing & Clickable Clock/Date**: Tuned `NowPlayingGlassPill` expand/collapse to `tween(190ms, FastOutSlowInEasing)` and enlarged reactive haptic hit targets on Clock and Date.

### Fixed
- **OTA Release Selection**: Added `AppUpdateEngine.selectBestRelease` to prefer whichever source (`update.json` or GitHub Releases) has a usable direct `.apk` URL and newest SemVer, plus live manifest unit tests.
- **Touch Targets, Leaks, Accessibility & Lint**: Enlarged 4 sub-36dp dismiss/clear/delete hit targets to `40.dp` (`AppUpdateDialog`, `BirthdayComponents`, `SettingsScreen`, `SettingsV3Submenus`), converted static `View`/`WindowManager` references in `LauncherViewModel` and `ConversationAssistantCoordinator` to `WeakReference`, added `performClick()` TalkBack handling on the floating assistant bubble, replaced `produceState` lint errors (and removed leftover unused imports), fixed `Locale.US` hour formatting, added `ACCESS_NETWORK_STATE`, and declared `android.hardware.telephony` (`required="false"`) in `app/src/debug/AndroidManifest.xml` (keeping `REQUEST_INSTALL_PACKAGES` strictly out of Play Store release manifests).

### Testing & Tooling
- Added `ZenithInteractiveSmokeTest`, `DevinAnimationAndStateAuditTest` (15 headless PNG screenshots + pixel-diff motion telemetry), `scripts/verify-zenith.sh`, `scripts/devin-audit.sh`, `scripts/devin-ui-audit.py`, `docs/TEST_ENVIRONMENT.md`, and `docs/DEVIN_TEST_GUIDE.md` (**18 suites, 95 tests, 0 failures, 0 lint errors**).

## [3.0.1] - 2026-12-25
### Added
- **Selectable Messaging App for Birthday Wishes**: Dynamically detects installed messaging apps on your phone (`SMS (Auto)`, WhatsApp, WhatsApp Business, Google Messages, Samsung Messages, Telegram, Signal, Messenger, Instagram, Viber, Snapchat, Discord, Microsoft Teams, Slack, Gmail, Outlook, plus any installed SMS app). Choose a **Default Messaging App** in **Settings → Birthdays & Wishes** or override per contact right inside the **Send Birthday Wish** dialog — tapping Send launches that exact app pre-filled with the contact and wish message, and scheduled alarms display `"Send via <App>"` for third-party chat apps while preserving silent background auto-sending for contacts set to `SMS (Auto)`.
- **Android 13–16 Restricted SMS Settings Guide**: When Android silently auto-denies `SEND_SMS` on sideloaded APKs, Zenith now opens a helpful Liquid Glass guide dialog with a 1-tap **Open App Info** button walking through `⋮ → Allow restricted settings → Permissions → SMS → Allow`.

## [3.0.0] - 2026-12-25
### Flagship New Features
- **Context-Aware Conversation Assistant & Grammar Polisher**: Opt-in `AccessibilityService` reader for allow-listed messaging apps + `ACTION_SEND` Share-to-Launcher support (text & screenshots), pluggable `MessageAssistantEngine` (`MockMessageAssistantEngine` offline + Keystore AES-256-GCM encrypted Gemini API provider), draggable `SYSTEM_ALERT_WINDOW` floating bubble & compact Assistant Card (`Replace Text`, `Copy`, `Regenerate`, tone selector chips, inline word diff), strict password-field & banking/auth exclusion, zero persistent chat logging, and a 1-tap *Polish / Draft from Screenshot* quick tile in the App Drawer.
- **Smart Adaptive Hydration & Sleep-Safe Water Reminder**: Personalized `HydrationCalculator` (`weight_kg × 35 mL` or NASEM fallback + transparent additive workout, weather, and lifestyle modifier breakdown), front-loaded `HydrationScheduler` with sleep-protecting evening taper cutoff (`90–150m` before bedtime) and hard anti-chugging safety cap (`<= 350 mL` single sip, `<= 750 mL/h` with calm advisory), compact Liquid Glass Home widget card with progress ring & `+250 mL` / `+500 mL` quick-log pills, actionable notifications (`Log 250 mL`, `Log 500 mL`, `Snooze 20m`), interactive Daily Check-In sheet, and 7-day consistency streak & morning correlation insights.
- **Android Work Profile Integration**: Full multi-profile discovery (`LauncherApps` + `UserManager`) surfacing badged Work Profile apps (Microsoft Teams, Outlook, etc.) across Home, Drawer, Folders, App Info, and Shortcuts, plus `All` / `Personal` / `Work` filter chips in the App Drawer and a toggle in Settings.
- **First-Install Welcome Onboarding**: Captures the phone owner's Name and Birthday (plus optional Birth Year for Hydration age) on first install so their Luxury Liquid Glass Birthday Celebration arrives as a genuine surprise at unlock on/after `00:00 AM`.
- **Universal Spotlight 2.0**: Instant local Contacts search with 1-tap Call / SMS / WhatsApp actions, Quick Notes search, Settings deep-link shortcuts, plus Tip, Percentage, and offline Currency calculators.
- **Biometric App Lock & Hidden Vault**: Native `BiometricPrompt` + `KeyguardManager` protection for individual apps (toggle from long-press App Actions sheet) and the Hidden Apps Vault in Settings.
- **Smart Liquid Glass Cards**: Glanceable Home context strip surfacing your Next Calendar Event, connected Bluetooth earbuds/watch battery, and Today's Social Screen-Time summary.
- **Live Liquid Glass Studio, Custom Icon Packs & Numeric Badges**: Live Glass Frost Density slider, global Icon Corner Shape (`Adaptive`, `Squircle`, `Circle`, `Rounded`), Dynamic Sky Accent tinting, third-party ADW/Nova `appfilter.xml` Icon Pack loader, and optional Numeric Unread Badge counts (`1–99+`).
- **Upgraded Social Wellbeing & Auto-Scheduled Focus Modes**: Added Daily Cumulative Cap (`30m–2h`), 5-second *"Take a Breath"* mindful pause before launching monitored social apps, weekday Work & overnight Wind-Down Focus auto-scheduling, and screen-off pause.
- **Quick Notes 2.0**: Full Liquid Glass redesign with date & time stamps on every note, Voice-to-Note dictation, inline editing, Pin-to-Home star, and Undo snackbar.

### Luxury Visuals, 120Hz Polish & Fixes
- **Luxury 120Hz Liquid Glass Owner Birthday Celebration**: Floating translucent bokeh spheres, animated iridescent glass rim shimmer, 3D tumbling confetti ribbons, and layered radial fireworks.
- **Battery Status Pill Removed**: Removed the battery status pill from the Home clock row and Settings for a cleaner header.
- **Tester Audit & Comprehensive Deep-Dive Fixes**:
  - Fixed App Actions Bottom Sheet click reliability using native clipped `Surface(onClick = ...)` across all action tiles and shortcuts, plus `"Uninstall"` clarity label and ID-based folder matching.
  - Eliminated unlock lag spikes by running Smart Cards, Icon Packs, and Focus checks asynchronously off the main thread and skipping redundant full app rescans in `onResume()`.
  - Fixed Now Playing pill scrub-vs-poll jitter, decoupled Control Center media controls, and replaced equalizer layout changes with zero-alloc draw-phase `Canvas` bars.
  - Added full Light Theme parity across Control Center, App Switcher, Dialogs, and Settings; fixed Control Center window brightness override leak on dispose; added live `ON_RESUME` tile refresh and PendingIntent notification launches; fixed App Switcher Close button on fallback cards, real shortcut icons, and launch bounds.
  - Added Landscape StandBy OLED layout, IME-safe scrollable `LiquidGlassDialog`, dwell-to-group drag feedback, zero-allocation `WeatherBackdrop`/`LiquidGlass`/`WaveAlphabetScroller` draw paths, and 82 passing unit tests with zero Kotlin compiler warnings.

## [2.10.4] - 2026-12-25
### Display Refresh Rate & Eye-Comfort Transitions
- **Native 120Hz Display Lock & True VSync Weather Sky**: Added `enableHighRefreshRate()` in `MainActivity` to lock the highest native refresh rate matching the display's physical resolution (`preferredDisplayModeId` / `preferredRefreshRate`), and removed the artificial 30fps/60fps throttle in `WeatherBackdrop` so the sky canvas advances cleanly on every native VSync frame without 30fps-vs-120Hz judder or LTPO Adaptive Refresh Rate (ARR) mode thrashing.
- **Butter-Smooth Tilt Parallax**: Softened `TiltSensorMonitor` low-pass EMA (`0.14f → 0.06f`) and deadband (`0.015f → 0.002f`) and calmed `WeatherBackdrop` tilt parallax (`16dp/12dp → 8dp/6dp`) so subtle hand movements never cause stair-step sky jitter.
- **Zero-Hitch Screen Overlays & Eye-Comfortable Page Glide**: Removed the jarring frame-1 full-screen `Modifier.blur` snap on the Home layer when opening App Drawer, Control Center, App Switcher, Quick Notes, or Settings; refined overlay fades (`210ms FastOutSlowInEasing`) and gentler slide distances (`it / 14` – `it / 16`); added a zero-recomposition GPU depth fade/scale (`alpha 1.0 → 0.78`, `scale 1.0 → 0.97`) across `HorizontalPager` pages with a crisp `620f` critically-damped snap spring; and sharpened app label shadows (`blurRadius 6f → 2.5f`) to eliminate visual fatigue during fast swipes.

## [2.10.3] - 2026-12-25
### Performance & Smoothness
- **Silky 120Hz Home ↔ App Pages Swipe**: Eliminated per-frame `Rect` allocations and 50+ `mutableStateOf` writes inside `onGloballyPositioned` during horizontal page swipes (`DraggableAppGrid`).
- **Zero-Interference Touch & Gesture Locking**: Updated `reactiveGlassTouch` to release immediately past touch slop without per-move state writes, locked `homeOverscrollConnection` and `detectVerticalDragGestures` against diagonal interference while `HorizontalPager` is scrolling, and isolated `pagerState.currentPage` reads into `HomePageIndicatorRow` so crossing the 50% swipe midpoint never recomposes the entire `HomeScreen`.
- **Responsive Pager Spring Fling & Frame-0 Icon Cache**: Tuned `HorizontalPager` with a `0.25f` snap threshold spring fling, eliminated per-frame `Brush` allocations inside `AppIconView.onDrawWithContent`, expanded the shared `ZenithIconMemoryCache` to 320 icons with synchronous Frame-0 lookup, and pre-warmed initial page icons in the background.

## [2.10.2] - 2026-12-25
### Fixed
- **Auto-Hide Sent Birthday Banner + 1-Tap Dismiss**: The Home screen Birthday banner now disappears automatically as soon as a Birthday wish is sent (whether automatically via SMS or manually via SMS, WhatsApp, Call, or Share) and includes a `✕` button to dismiss it in 1 tap anytime.
- **One-Time Auto-Send SMS Permission Prompt**: Automatically prompts once for `SEND_SMS` when Contacts Birthdays and Auto-Send are enabled so due Birthday wishes send immediately without manual setup.

## [2.10.1] - 2026-12-25
### Fixed
- **Self-Healing In-App OTA Updater**: Added cache-busting query params to `update.json` fetches so CDN caches never serve stale manifests, added pre-install APK signing-certificate verification against the installed app, and added **Re-check / Re-download** buttons in both `AppUpdateDialog` and Settings so updates can never get stuck on a cached APK.
- **Deterministic Shared CI Signing**: Explicitly bound `signingConfigs.debug` to `ZENITH_DEBUG_KEYSTORE_PATH` so every GitHub Actions release signs with the exact same certificate as local/Drive builds.

## [2.10.0] - 2026-12-25
### Added
- **Automatic Birthday SMS Engine**: Zenith now genuinely sends Birthday SMS wishes automatically at each contact's scheduled time (e.g., `12:00 AM` or `9:00 AM`) via Android `SmsManager` without opening an extra Messages window.
- **Multipart Emoji Safety, Delivery Confirmation & Zero-Duplicate Guard**: Splits emoji-rich messages via `divideMessage` + `sendMultipartTextMessage`, listens for real carrier `ACTION_BIRTHDAY_SMS_SENT` confirmation, posts a confirmation notification, and persists a per-contact sent-year marker so wishes are never double-sent.
- **Same-Day Catch-Up & Reboot-Safe Custom Alarms**: Automatically catches up unsent same-day birthdays once their scheduled time arrives (e.g., unlocking after midnight or granting SMS permission) and restores both daily and per-contact custom alarms after device reboots (`BOOT_COMPLETED`), with optional `SCHEDULE_EXACT_ALARM` guidance for on-the-dot delivery.
- **Custom Saved Messages & Multi-Birthday Switcher**: Persist a personalized wish message per contact for automatic sending, switch seamlessly between multiple birthday contacts sharing the same day, and see live status right on the Home banner (`Auto-sends 12:00 AM` → emerald `Wish sent ✓`).

### Fixed & Enhanced
- **Zero-Recomposition 3D Tilt Weather Sky**: Fixed `WeatherBackdrop` tilt parallax (which was previously hardcoded to `Offset.Zero`) by reading live gyroscopic tilt inside the `Canvas` draw phase for fluid depth across clouds, stars, sun rays, fog, and snow with zero extra recompositions.
- **Nighttime Weather Pill Icon**: Fixed `Partly Cloudy` showing a daytime sun icon (`⛅`) at night — now displays a crisp night cloud icon after sunset.
- **Live Hardware-Synced Control Center Torch**: Registered `CameraManager.TorchCallback` so the Torch quick action tile always reflects the true flashlight state across Control Center opens/closes.
- **Polished Birthday Dialog Layout**: Balanced 2×2 equal-width action grid (`Send SMS Now`, `WhatsApp`, `Call`, `Share`), clean spacing on the scheduled time row, and replaced deprecated `Icons.Rounded.Chat`.

## [2.9.2] - 2026-12-25
### Changed
- **Centered Page Dots + Right-Aligned Quick Note**: Centered the multi-page dots indicator cleanly in the middle of the row while moving the `+ Quick note` pill to the right edge with overlap-free adaptive dot spacing.
- **Gemini AI Icon in Search Bar**: Added the signature 4-pointed gradient Gemini AI sparkle button directly before the Google Mic icon inside both the Home search bar and App Drawer search bar for 1-tap Gemini launch.

## [2.9.1] - 2026-12-25
### Changed
- **Aligned Quick Note & Page Dots Bar**: Placed the compact `+ Quick note` pill and the multi-page dots indicator side-by-side on the same horizontal row, freeing extra grid space.
- **Lifted & Separated Frequently Used Dock**: Moved the `FREQUENTLY USED` Liquid Glass card cleanly above the Search / Voice Mic / `CC` / Drawer bar as its own separated section with crisp breathing room and zero overlap onto the search bar row.

## [2.9.0] - 2026-12-25
### Added & Redesigned (Figma UX Redesign + Merged v2.8.0 Features)
- **Space-Maximized Home Screen & Unified Bottom Glass Dock**: Compacted the Home Clock header (inline `Date · Focus Mode` + Tier 1 `CLEAR` glass Weather & Battery pills) and merged the `FREQUENTLY USED` 5-app strip with the Search, Voice Mic, Control Center (`CC`), and App Drawer grid bar into a single unified Liquid Glass dock — freeing ~60dp of extra vertical space for app rows while preserving `HomeGestureEngine` smooth overscroll gestures.
- **Custom Liquid Glass Control Center Overlay**: Swipe down on Home (or tap `CC`) for a translucent smoked-glass Control Center with segmented `Controls` / `Notifs (N)` tabs, 2×2 connectivity cards (`Wi-Fi`, `Bluetooth`, `Mobile Data`, `Airplane` with 1-tap native Settings Panel handoff), live **Amber Brightness** and **Sky Blue Media Volume** sliders, Now Playing media controls, 1-tap Focus Mode chips, and a 4×2 Quick Actions grid (`Torch`, `DND`, `Rotate`, `Hotspot`, `Timer`, `Restart`, `Lock`, `Settings`).
- **Custom Liquid Glass App Switcher Overlay**: Horizontal peeking carousel of recent app cards showing live unread badges, message previews (or native Quick Shortcuts), `Split` / `Info` / crimson `Close` pills, `Clear All`, and a bottom `1-TAP QUICK JUMP` dock + Search bar.
- **1-Tap App Actions Bottom Sheet**: Compact 5-column action bar (`Pin`, `Rename`, `Hide`, `Info`, `Delete`), 2×2 `QUICK SHORTCUTS` pill grid, inline royal-blue unread notification preview card, and inline **`MOVE TO FOLDER (1 TAP)`** chips (`None`, existing folders, `+ New`) with zero nested dialog.
- **2-Level Translucent Settings Hub & 8 Inline Submenus**: Replaced the long single-page Settings list with a glanceable **Settings Hub** featuring live `Find any setting…` search, an emerald **Default Launcher: Zenith** banner, and 8 focused submenus (*Home & Grid*, *Look, Glass & Weather*, *Focus & Social Timer*, *Gestures & Control Center*, *Notifications & Media*, *Birthdays & Wishes*, *Apps, Hidden & Folders*, and *System, Reboot & Backup*) with direct inline switches, 1-tap pill selectors, **OLED Charging StandBy** preview/setup, and calibrated **4-Tier Liquid Glass Sky Matrix** scrims (`16% / 38% / 62% / 86%`).

## [2.8.0] - 2026-12-25
### Added
- **Reactive Liquid Glass Touch & Spring Animations**: Responsive press/glow touch feedback (`reactiveGlassTouch`), smooth dialog springs, and 1-tap `AppActionsBottomSheet` quick actions.
- **Searchable 2-Level Settings Hub**: Organized submenus (including **Birthdays & Wishes** and live **App Updates** badge) with breadcrumb direct jumps in search and backdrop linked to weather sky / wallpaper.
- **OLED Charging StandBy (Always-On Display)**: Added `ZenithChargingDreamService` with burn-in-safe pixel shift, battery arc, clock, weather, Now Playing, and a Settings preview.
- **App Drawer Upgrades**: Prominent Niagara-style Wave Scroller, inline `NotificationInboxSheet`, and unread count badges.
### Fixed
- **Smooth Swipe-Down Notification Shade Animation**: Replaced per-frame coroutine `Animatable.snapTo` updates with synchronous `mutableFloatStateOf` offsets and critically damped `Spring.DampingRatioNoBouncy` return animation to eliminate pull-down stutter.
- **Frequently Used Bar Spacing**: Restored generous card, title, item, and icon-to-label spacing across `FrequentAppsSection.kt` and `HomeScreen.kt`.
- **Gesture & Folder Stability**: Unified vertical and horizontal edge-overscroll in `homeOverscrollConnection` (`NestedScrollConnection`) so swipes work reliably over icons and after adding/closing folders.
- **Now Playing Pill & Performance**: Fixed fallback media titles (e.g. `com.spotify.music` → `Spotify`), media session handling, 6 performance optimizations, and `onResume()` unlock lag.

## [2.7.0] - 2026-12-25
### Added
- **In-App OTA Update System (Dual-Source)**: Automatically checks both Zenith's public `update.json` manifest and **GitHub Releases API** (`/releases/latest`) every 12 hours (or on demand in **Settings → App Updates**), selecting whichever source has the newest release.
- **1-Tap Verified In-App Download & Install**: Shows a compact glowing **Update vX.Y.Z ready** Liquid Glass pill on the Home screen and opens a Liquid Glass **What's New** dialog with live MB/percentage download progress, APK/ZIP magic-header validation, exact **SHA-256 checksum verification**, unknown-sources permission guidance, and native `FileProvider` Package Installer handoff.
- **Collaborator CI/CD Release Automation**: Added [`.github/workflows/release-apk.yml`](.github/workflows/release-apk.yml), [`scripts/update_manifest.sh`](scripts/update_manifest.sh), and [`docs/UPDATES.md`](docs/UPDATES.md) so any contributor who pushes a `v*` tag (or triggers a workflow dispatch) automatically runs unit tests, builds & attaches the APK to a GitHub Release, and commits an updated `update.json` with exact SHA-256 to `main`.
- **Google Play Safe Permission Split**: Scoped `REQUEST_INSTALL_PACKAGES` strictly to `app/src/debug/AndroidManifest.xml` (`BuildConfig.ENABLE_SELF_UPDATE = true`) so Play Store `release` `.aab` bundles omit the permission and redirect cleanly to Google Play.

## [2.6.0] - 2026-12-25
### Added
- **Contact Birthday Wishes & Selectable Wish Time**: Reads contacts with saved birthdays (100% on-device via optional `READ_CONTACTS`), highlights today's birthdays right on the Home screen and in **Settings → Birthdays**, lets you set a **Default Wish Time** or a **per-contact custom wish time** via a Liquid Glass Time Picker, sends timely high-priority reminders, and opens a cohesive **Send Birthday Wish** submenu with editable wish templates and 1-tap **Text / SMS**, **WhatsApp**, **Call**, and **Share** actions.
- **Phone Owner First-Unlock Birthday Celebration**: Set your own Birthday (and optional first name) in **Settings → Birthdays** (or auto-detected from your Android "Me" profile). On your birthday, as soon as you unlock your phone for the first time at or after **12:00 AM (00:00)**, Zenith plays a full-screen animated **Liquid Glass Birthday Celebration** with floating glossy balloons, cascading confetti ribbons, twinkling starburst fireworks, and a personalized Happy Birthday greeting (plus a 1-tap **Preview Birthday Animation** button in Settings).

## [2.5.0] - 2026-12-24
### Added
- **Customizable Grid Rows (Home & Additional App Pages)**: Select **4–8 rows** for your Main Home Screen and **5–9 rows** for Additional App Pages independently under **Settings → Appearance & Home Grid** (with live per-page app capacity readout and JSON Backup & Restore support).
- **Viewport-Adaptive Zero-Clip Row Fitting**: `DraggableHomeGrid` dynamically measures the exact available screen height (`computeAdaptiveGridMetrics`) and scales icon size and vertical spacing so every row and its app name fit cleanly without clipping—even when combining high row counts with *Large* or *Extra Large* app label fonts.

## [2.4.0] - 2026-12-24
### Added
- **App Name Font Size Selector (5 Presets)**: Choose **Extra Small**, **Small**, **Medium**, **Large**, or **Extra Large** in **Settings → Appearance & Home Grid** with an instant live preview.
- **Adaptive Zero-Clip Layout Fit**: Icon sizing and cell spacing automatically balance across all 5 font sizes so apps and their labels fit cleanly across Main Home (Grid & List), Secondary App Pages (7-row layouts), Folders, Frequently Used dock, and App Drawer without clipping, with full JSON Backup & Restore support.

## [2.3.0] - 2026-12-24
### Added
- **Google Voice Search Mic**: Added a Voice Mic icon inside both the Home bottom dock search bar and App Drawer search bar. Speak naturally to open any installed app (*"open WhatsApp"*), play songs/music (*"play Blinding Lights"*), watch videos on YouTube (*"watch Interstellar trailer"*), open Google Maps / directions (*"navigate to airport"*), or search the web.
- **Social Media Time Limit (Auto-Close Timer)**: Set a per-session viewing limit (`5 min` – `1 hr`) in Settings with automatic social app detection or custom app selection; Zenith posts a 1-minute warning and automatically exits the app back to Home when time is up.
- **Daily Reboot Schedule**: Pick any time of day in Settings to receive a recurring daily high-priority notification with a 1-tap **"Open Restart Menu"** shortcut (plus an immediate *"Open Restart Menu Now"* button), surviving reboots via `BOOT_COMPLETED`.
- **Cohesive Liquid Glass Submenus**: Replaced all stock Android `AlertDialog` popups (Create Folder, Edit Folder, Move to Folder, Rename Folder, Rename App, Gesture Picker, Daily Reboot Time Picker, Monitored Apps Picker, and Disclosure) with Zenith's custom `LiquidGlassDialog` + smoked Liquid Glass bottom sheets.

### Fixed
- **Settings & Overlay Text Readability**: Fixed translucent `Surface` containers inheriting dark text on dark themes (`LocalContentColor` fix), added smoked frosted backing behind Liquid Glass surfaces, upgraded typography weights/sizes and contrast colors, clarified Settings copy, and strengthened icon label drop shadows.
- **Home Screen Bottom App Labels**: Compacted Home grid cell height, Frequent dock padding, and clock height so all 6 rows of pinned Home apps + the **Frequently Used** dock display unclipped app names.

## [2.2.0] - 2026-12-24
### Play Store Readiness
- Upgraded `compileSdk` and `targetSdk` to **Android 16 (API 36)** to meet Google Play's 2026 target API requirement.
- Assigned unique Play Store package ID (`io.github.chanamolu9.zenithlauncher`) and added `keystore.properties` / env-var release signing config + hardened R8/ProGuard rules for `.aab` bundles.
- Removed hidden `StatusBarManager` reflection fallback in favor of official `AccessibilityService` global actions.
- Added Google Play compliant **Accessibility Service Prominent Disclosure** dialog, in-app **Privacy & About** section, [PRIVACY.md](PRIVACY.md), and [docs/PLAY_STORE_GUIDE.md](docs/PLAY_STORE_GUIDE.md).

## [2.1.1] - 2026-12-24
### Changed
- Expanded secondary (non-home) app pages from 5 rows to **7 rows per page** (28 apps per page on a 4-column grid) with tighter vertical rhythm so they fill the space cleanly above the **Frequently Used** Liquid Glass section and reduce total page count.

## [2.1.0] - 2026-12-24
### Added
- **Most Frequently Used Apps Section**: Dedicated Liquid Glass tray pinned beneath the Home & Secondary page grids across all page layouts, dynamically ranking your top-used apps by launch frequency with recency tie-breaking, unread dots, Focus Mode awareness, and Settings toggle.
- Persisted per-app launch frequency tracking (`launchCounts`) with full JSON Backup & Restore support.

## [2.0.2] - 2026-12-24
### Fixed
- Upgraded live weather engine to a hybrid **NOAA NWS (`api.weather.gov`) + Open-Meteo** pipeline for accurate hyper-local US conditions (eliminating false Snow/Drizzle animations under cold overcast skies).
- Added precipitation/snowfall/cloud-cover sanity filtering in `OpenMeteoParser` for global fallback accuracy.
- Improved location freshness using Android `FUSED_PROVIDER` and automatic fresh fixes when cached coordinates are stale.
- Added detected city & state display (e.g., `Cumming, GA`) in the Liquid Glass Weather Forecast Sheet header.

## [2.0.1] - 2026-12-24
### Changed
- Made the App Drawer / Search overlay translucent (`0.24f` atmospheric veil) when the animated weather backdrop is active so live weather animations shine cleanly behind Search.
- Faded the Home grid to `0f` behind Search to prevent icon ghosting and added Liquid Glass icons + text drop shadows for sharp readability.

## [2.0.0] - 2026-12-24
### Added
- **Living Liquid Glass**: Foreground-only `TiltSensorMonitor` powering tilt-reactive specular rims, icon meniscus reflections, weather-aware edge micro-glints, and subtle 3D weather parallax.
- **5-Day Weather Forecast Sheet**: Tap the Home Weather Pill to open a Liquid Glass forecast overlay with feels-like, High/Low, humidity, wind, sunrise/sunset, next 12 hours, and 5-day outlook.
- **Pro Drag-and-Drop**: Drop apps into existing folders, dwell-and-drop an app onto another app to create a smart-named folder, and drag across left/right screen edges to move items between Main Home and Secondary Pages.
- **Native App Shortcuts, Unread Dots & Now Playing Pill**: `LauncherApps.getShortcuts` integration in the long-press sheet, optional on-device `ZenithNotificationListenerService` for unread icon/folder dots and alert previews, and a floating Now Playing Liquid Glass media controller above the dock.
- **Spotlight Universal Search**: Instant calculator, temperature/unit converter with tap-to-copy, and 1-tap Web & Play Store search rows in the App Drawer.
- **Focus Modes**: *Standard*, *Work Focus*, *Fitness*, and *Wind Down* profiles that mute distracting categories while keeping apps searchable.
- **JSON Backup & Restore**: Full launcher layout, folders, ordering, renames, hidden apps, notes, and theme export/import via Storage Access Framework.

## [1.5.0] - 2026-12-24
### Added
- Dynamic alpha-mask icon contour detection (`IconShapeAnalyzer`) so Liquid Glass lenses adapt to each icon's true silhouette (`CIRCLE`, exact `SQUIRCLE`, or `FREEFORM`).
- Smooth long-press drag-and-drop icon & folder reordering on Home and Secondary Pages.

## [1.4.0] - 2026-12-24
### Added
- Multi-page Home workspace (`HorizontalPager`) showing remaining apps across Pages 2..N with animated Liquid Glass page indicator dots.
- App Folders with 2×2 glass previews, expanded Liquid Glass folder overlay, and 1-tap smart category suggestions (*Banking*, *Fitness*, *Social*, *Mail & Work*, *Media*, *Shopping*).
- Crystal Glass, Frosted Glass, and Standard icon lens styles.

## [1.3.0] - 2026-12-24
### Changed
- Compacted the Clock, Date, Weather, and Battery header into a wide full-width row and top-aligned the Home grid so 6+ rows render cleanly with zero clipping.

## [1.2.0] - 2026-12-24
### Added
- Live location-based 60/120fps animated Canvas `WeatherBackdrop` (Clear Day, Starry Night, Partly Cloudy, Cloudy, Fog, Rain, Snow, Thunderstorm) powered by Open-Meteo.
- 3/4/5-column Home Glass Grid mode without bulky tile enclosures.

## [1.1.0] - 2026-12-24
### Added
- Liquid Glass visual system (`LiquidGlassSurface`, `LiquidGlassRowContainer`), tactile spring motion modifiers, App Switcher focus reactivity, and Niagara-style wave A–Z scroller.

## [1.0.0] - 2026-12-24
### Added
- Initial Zenith Launcher release with minimalist Home screen, 4 clock styles, Quick Notes, fuzzy app search, configurable gestures, Accessibility Service support, and Material You / AMOLED themes.
