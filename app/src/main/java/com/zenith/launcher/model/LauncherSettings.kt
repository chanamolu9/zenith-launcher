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
    CLEAR_GLASS("Clear Glass"),
    FROSTED_GLASS("Frosted Glass"),
    STANDARD("Standard"),
}

enum class AppIconShape(val label: String, val cornerPercent: Int?) {
    ADAPTIVE("Adaptive", null),
    SQUIRCLE("Squircle", 28),
    ROUNDED_SQUARE("Rounded", 20),
    CIRCLE("Circle", 50),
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

/**
 * User-selectable app label font sizes with balanced icon-size compensation so
 * all 5 options fit cleanly across Home (Grid/List), Secondary Pages, Folders,
 * Frequently Used dock, and App Drawer without ever clipping bottom labels.
 */
enum class AppLabelFontSize(
    val label: String,
    val compactGridSp: Float,
    val regularGridSp: Float,
    val frequentDockSp: Float,
    val listSp: Float,
    val drawerSp: Float,
    val lineHeightExtraSp: Float,
    val iconSizeDeltaDp: Int,
    val spacerDp: Float,
) {
    EXTRA_SMALL(
        label = "Extra Small",
        compactGridSp = 9.5f,
        regularGridSp = 10.5f,
        frequentDockSp = 9.0f,
        listSp = 15.0f,
        drawerSp = 14.5f,
        lineHeightExtraSp = 2.5f,
        iconSizeDeltaDp = 2,
        spacerDp = 3f,
    ),
    SMALL(
        label = "Small",
        compactGridSp = 10.5f,
        regularGridSp = 11.5f,
        frequentDockSp = 10.0f,
        listSp = 16.5f,
        drawerSp = 15.5f,
        lineHeightExtraSp = 2.5f,
        iconSizeDeltaDp = 1,
        spacerDp = 3f,
    ),
    MEDIUM(
        label = "Medium",
        compactGridSp = 11.5f,
        regularGridSp = 12.5f,
        frequentDockSp = 11.0f,
        listSp = 18.5f,
        drawerSp = 17.0f,
        lineHeightExtraSp = 3.0f,
        iconSizeDeltaDp = 0,
        spacerDp = 3f,
    ),
    LARGE(
        label = "Large",
        compactGridSp = 13.0f,
        regularGridSp = 14.0f,
        frequentDockSp = 12.0f,
        listSp = 20.5f,
        drawerSp = 19.0f,
        lineHeightExtraSp = 3.0f,
        iconSizeDeltaDp = -3,
        spacerDp = 2.5f,
    ),
    EXTRA_LARGE(
        label = "Extra Large",
        compactGridSp = 14.5f,
        regularGridSp = 15.5f,
        frequentDockSp = 13.0f,
        listSp = 22.5f,
        drawerSp = 21.0f,
        lineHeightExtraSp = 3.5f,
        iconSizeDeltaDp = -6,
        spacerDp = 2f,
    );

    fun gridIconSizeDp(compact: Boolean): Int =
        ((if (compact) 44 else 52) + iconSizeDeltaDp).coerceIn(36, 56)

    fun gridLabelSp(compact: Boolean): Float = if (compact) compactGridSp else regularGridSp

    fun gridLineHeightSp(compact: Boolean): Float = gridLabelSp(compact) + lineHeightExtraSp

    fun frequentIconSizeDp(compact: Boolean): Int =
        ((if (compact) 36 else 38) + iconSizeDeltaDp).coerceIn(30, 42)

    fun frequentLabelSp(compact: Boolean): Float =
        if (compact) (frequentDockSp - 0.5f).coerceAtLeast(8.5f) else frequentDockSp

    fun frequentLineHeightSp(compact: Boolean): Float = frequentLabelSp(compact) + lineHeightExtraSp
}

/**
 * Computed per-cell dimensions ensuring every requested grid row and its app label
 * fits completely within the available viewport height without clipping.
 */
data class AdaptiveGridMetrics(
    val iconSizeDp: Float,
    val spacerDp: Float,
    val verticalGapDp: Float,
    val cellHeightDp: Float,
)

fun computeAdaptiveGridMetrics(
    availableHeightDp: Float,
    targetRows: Int,
    compact: Boolean,
    labelFontSize: AppLabelFontSize,
    preferredGapDp: Float = 5f,
    fontScale: Float = 1f,
    showIcons: Boolean = true,
): AdaptiveGridMetrics {
    val safeRows = targetRows.coerceIn(1, 10)
    val safeFontScale = fontScale.coerceIn(0.85f, 2.0f)
    val preferredIconDp = if (showIcons) labelFontSize.gridIconSizeDp(compact).toFloat() else 0f
    val labelHeightDp = labelFontSize.gridLineHeightSp(compact) * safeFontScale
    val spacerDp = if (showIcons) labelFontSize.spacerDp else 0f
    val cellPaddingDp = if (showIcons) 2f else 8f

    if (availableHeightDp <= 0f) {
        return AdaptiveGridMetrics(
            iconSizeDp = preferredIconDp,
            spacerDp = spacerDp,
            verticalGapDp = preferredGapDp,
            cellHeightDp = preferredIconDp + spacerDp + labelHeightDp + cellPaddingDp,
        )
    }

    val usableHeight = (availableHeightDp - 6f).coerceAtLeast(120f)
    val minGapDp = if (safeRows >= 8) 2f else 3f
    val maxTotalGaps = (safeRows - 1).coerceAtLeast(0) * preferredGapDp
    val naturalCellHeight = preferredIconDp + spacerDp + labelHeightDp + cellPaddingDp
    val naturalTotal = safeRows * naturalCellHeight + maxTotalGaps

    return if (naturalTotal <= usableHeight) {
        val extraSpace = usableHeight - (safeRows * naturalCellHeight)
        val balancedGap = if (safeRows > 1) {
            (extraSpace / (safeRows - 1)).coerceIn(preferredGapDp, if (showIcons) 16f else 18f)
        } else {
            preferredGapDp
        }
        AdaptiveGridMetrics(
            iconSizeDp = preferredIconDp,
            spacerDp = spacerDp,
            verticalGapDp = balancedGap,
            cellHeightDp = naturalCellHeight,
        )
    } else {
        val tightGaps = (safeRows - 1).coerceAtLeast(0) * minGapDp
        val perRowBudget = (usableHeight - tightGaps) / safeRows
        val tightSpacer = if (showIcons) spacerDp.coerceAtMost(2f) else 0f
        val fittingIcon = if (showIcons) {
            (perRowBudget - labelHeightDp - tightSpacer - cellPaddingDp)
                .coerceIn(24f, preferredIconDp)
        } else {
            0f
        }
        AdaptiveGridMetrics(
            iconSizeDp = fittingIcon,
            spacerDp = tightSpacer,
            verticalGapDp = minGapDp,
            cellHeightDp = fittingIcon + tightSpacer + labelHeightDp + cellPaddingDp,
        )
    }
}

enum class GestureAction(val label: String) {
    APP_DRAWER("Open App Drawer"),
    SEARCH("Instant App Search"),
    CONTROL_CENTER("Notifications Shade"),
    APP_SWITCHER("Recents"),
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
    val appIconShape: AppIconShape = AppIconShape.ADAPTIVE,
    val glassFrostLevel: Float = 1.0f,
    val dynamicSkyAccent: Boolean = false,
    val iconPackPackage: String = "",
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
    val showSmartGlassCard: Boolean = true,
    val showQuickNotesWidget: Boolean = true,
    val showFrequentAppsDock: Boolean = true,
    val showNowPlayingPill: Boolean = true,
    val showNotificationDots: Boolean = true,
    val showUnreadBadgeCount: Boolean = false,
    val showNotificationPreviews: Boolean = true,
    val showRecentAppsInDrawer: Boolean = true,
    val showVoiceMicOnDock: Boolean = true,
    val showHomeIcons: Boolean = true,
    val homeLayoutMode: HomeLayoutMode = HomeLayoutMode.GRID,
    val homeGridColumns: Int = 4,
    val homeGridRows: Int = 6,
    val secondaryGridRows: Int = 7,
    val appLabelFontSize: AppLabelFontSize = AppLabelFontSize.MEDIUM,
    val showDrawerIcons: Boolean = true,
    val homeAlignment: HomeAlignment = HomeAlignment.START,
    val autoOpenKeyboardInDrawer: Boolean = true,
    val autoLaunchSingleResult: Boolean = false,
    val activeFocusMode: FocusMode = FocusMode.STANDARD,
    val autoFocusScheduleEnabled: Boolean = false,
    val workFocusStartHour: Int = 9,
    val workFocusEndHour: Int = 17,
    val windDownStartHour: Int = 22,
    val windDownEndHour: Int = 7,
    val controlCenterEnabled: Boolean = true,
    val customAppSwitcherEnabled: Boolean = true,
    val gestureHapticsEnabled: Boolean = true,
    val dailyRebootEnabled: Boolean = false,
    val dailyRebootHour: Int = 3,
    val dailyRebootMinute: Int = 0,
    val socialTimerEnabled: Boolean = false,
    val socialTimerLimitMinutes: Int = 15,
    val socialTimerDailyCapMinutes: Int = 0,
    val socialTimerBreathPauseEnabled: Boolean = false,
    val socialTimerExplicitlyEmpty: Boolean = false,
    val socialTimerPackages: Set<String> = emptySet(),
    val lockedAppPackages: Set<String> = emptySet(),
    val lockHiddenVault: Boolean = false,
    val contactBirthdaysEnabled: Boolean = true,
    val birthdayAutoSendSms: Boolean = true,
    val birthdayWishHour: Int = 9,
    val birthdayWishMinute: Int = 0,
    val contactBirthdayWishTimes: Map<String, String> = emptyMap(),
    val contactBirthdayMessages: Map<String, String> = emptyMap(),
    val birthdayDefaultChannel: String = com.zenith.launcher.util.BirthdayEngine.CHANNEL_SMS_AUTO,
    val contactBirthdayChannels: Map<String, String> = emptyMap(),
    val contactBirthdayAutoSendIds: Set<String> = emptySet(),
    val birthdayWishSentYears: Map<String, Int> = emptyMap(),
    val ownerBirthdayMonth: Int = 0,
    val ownerBirthdayDay: Int = 0,
    val ownerName: String = "",
    val lastOwnerBirthdayCelebratedYear: Int = 0,
    val onboardingCompleted: Boolean = false,
    val setupWalkthroughVersion: Int = 0,
    val showWorkProfileApps: Boolean = true,
    val showHydrationHomeCard: Boolean = true,
    val autoCheckUpdates: Boolean = true,
    val swipeUpAction: GestureAction = GestureAction.APP_DRAWER,
    val swipeDownAction: GestureAction = GestureAction.NOTIFICATIONS,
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
