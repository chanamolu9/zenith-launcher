package com.zenith.launcher.model

import androidx.compose.runtime.Immutable

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark"),
    AMOLED("AMOLED Black"),
}

enum class ClockStyle(val label: String, val subtitle: String) {
    MINIMAL("Minimal", "Thin, airy sans-serif"),
    BOLD_STACK("Bold Stack", "Large stacked hours & minutes"),
    EDITORIAL("Editorial", "Refined serif numerals"),
    MONO("Monospace", "Technical tabular clock"),
}

enum class HomeAlignment(val label: String) {
    START("Left"),
    CENTER("Center"),
}

enum class HomeLayoutMode(val label: String) {
    GRID("Glass Grid"),
    LIST("Glass List"),
}

enum class GlassIconStyle(val label: String) {
    CRYSTAL_LENS("Crystal Glass"),
    FROSTED_GLASS("Frosted Glass"),
    STANDARD("Standard"),
}

/**
 * 1-tap Focus Modes that automatically hide distracting app categories from Home & Drawer.
 */
enum class FocusMode(
    val label: String,
    val description: String,
    val hiddenCategories: Set<String>,
) {
    STANDARD(
        label = "Standard",
        description = "All visible apps shown",
        hiddenCategories = emptySet(),
    ),
    WORK(
        label = "Work Focus",
        description = "Hides Social, Media & Shopping",
        hiddenCategories = setOf("Social", "Media", "Shopping"),
    ),
    FITNESS(
        label = "Fitness",
        description = "Hides Work, Banking & Shopping",
        hiddenCategories = setOf("Mail & Work", "Banking", "Shopping"),
    ),
    WIND_DOWN(
        label = "Wind Down",
        description = "Hides Work, Social & Shopping",
        hiddenCategories = setOf("Mail & Work", "Social", "Shopping"),
    ),
}

enum class GestureAction(val label: String) {
    APP_DRAWER("Open App Drawer"),
    SEARCH("Instant App Search"),
    APP_SWITCHER("App Switcher (Recents)"),
    NOTIFICATIONS("Expand Notifications"),
    QUICK_NOTES("Open Quick Notes"),
    FOCUS_MODE("Cycle Focus Mode"),
    LOCK_SCREEN("Lock Screen"),
    CAMERA("Open Camera"),
    DIAL("Open Phone"),
    SETTINGS("Launcher Settings"),
    NONE("Disabled"),
}

@Immutable
data class LauncherSettings(
    val themeMode: ThemeMode = ThemeMode.AMOLED,
    val useDynamicColor: Boolean = true,
    val liquidGlassEnabled: Boolean = true,
    val glassIconStyle: GlassIconStyle = GlassIconStyle.CRYSTAL_LENS,
    val tiltEffectsEnabled: Boolean = true,
    val multiPageHomeEnabled: Boolean = true,
    val weatherBackdropMode: WeatherBackdropMode = WeatherBackdropMode.LIVE,
    val useFahrenheit: Boolean = true,
    val showWallpaper: Boolean = false,
    val wallpaperScrimAlpha: Float = 0.50f,
    val clockStyle: ClockStyle = ClockStyle.MINIMAL,
    val use24HourClock: Boolean = false,
    val showDate: Boolean = true,
    val showBatteryWidget: Boolean = true,
    val showQuickNotesWidget: Boolean = true,
    val showFrequentAppsDock: Boolean = true,
    val showNowPlayingPill: Boolean = true,
    val showNotificationDots: Boolean = true,
    val showRecentAppsInDrawer: Boolean = true,
    val showHomeIcons: Boolean = true,
    val homeLayoutMode: HomeLayoutMode = HomeLayoutMode.GRID,
    val homeGridColumns: Int = 4,
    val showDrawerIcons: Boolean = true,
    val homeAlignment: HomeAlignment = HomeAlignment.START,
    val autoOpenKeyboardInDrawer: Boolean = true,
    val autoLaunchSingleResult: Boolean = false,
    val activeFocusMode: FocusMode = FocusMode.STANDARD,
    val dailyRebootEnabled: Boolean = false,
    val dailyRebootHour: Int = 3,
    val dailyRebootMinute: Int = 0,
    val socialTimerEnabled: Boolean = false,
    val socialTimerLimitMinutes: Int = 15,
    val socialTimerPackages: Set<String> = emptySet(),
    val swipeUpAction: GestureAction = GestureAction.APP_DRAWER,
    val swipeDownAction: GestureAction = GestureAction.SEARCH,
    val swipeLeftAction: GestureAction = GestureAction.CAMERA,
    val swipeRightAction: GestureAction = GestureAction.QUICK_NOTES,
    val doubleTapAction: GestureAction = GestureAction.LOCK_SCREEN,
    val favoriteKeys: List<String> = emptyList(),
    val recentKeys: List<String> = emptyList(),
    val launchCounts: Map<String, Int> = emptyMap(),
    val hiddenKeys: Set<String> = emptySet(),
    val customLabels: Map<String, String> = emptyMap(),
    val quickNotes: List<QuickNote> = emptyList(),
    val folders: List<AppFolder> = emptyList(),
    val homeOrderKeys: List<String> = emptyList(),
    val secondaryOrderKeys: List<String> = emptyList(),
)
