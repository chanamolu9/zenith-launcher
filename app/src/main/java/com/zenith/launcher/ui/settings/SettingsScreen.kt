package com.zenith.launcher.ui.settings

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Cake
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.TextUnitType
import androidx.compose.ui.unit.dp
import com.zenith.launcher.data.AppUpdateStatus
import com.zenith.launcher.model.AppInfo
import com.zenith.launcher.model.AppLabelFontSize
import com.zenith.launcher.model.ClockStyle
import com.zenith.launcher.model.FocusMode
import com.zenith.launcher.model.GestureAction
import com.zenith.launcher.model.GlassIconStyle
import com.zenith.launcher.model.HomeAlignment
import com.zenith.launcher.model.HomeLayoutMode
import com.zenith.launcher.model.ThemeMode
import com.zenith.launcher.model.WeatherBackdropMode
import com.zenith.launcher.service.ScheduledRebootManager
import com.zenith.launcher.service.ZenithAccessibilityService
import com.zenith.launcher.ui.LauncherUiState
import com.zenith.launcher.ui.LauncherViewModel
import com.zenith.launcher.ui.components.LiquidGlassDialog
import com.zenith.launcher.ui.components.LiquidGlassDialogButton
import com.zenith.launcher.ui.components.LiquidGlassProminence
import com.zenith.launcher.ui.components.LiquidGlassSurface
import com.zenith.launcher.ui.components.LiquidGlassTextField
import com.zenith.launcher.ui.components.reactiveGlassTouch
import com.zenith.launcher.util.SocialMediaTimerEngine
import kotlin.math.roundToInt

enum class SettingsSubmenu(val title: String, val icon: ImageVector, val searchKeywords: String) {
    HOME_GRID("Home & Grid", Icons.Rounded.GridView, "grid list columns rows font size clock date battery dock frequent notes multi page alignment icons"),
    LOOK_WEATHER("Look, Glass & Weather", Icons.Rounded.Palette, "theme amoled dark light glass crystal frosted tilt dynamic color wallpaper dimming scrim weather fahrenheit celsius"),
    FOCUS_TIMER("Focus & Social Timer", Icons.Rounded.Timer, "focus mode work fitness wind down social media timer auto close instagram tiktok youtube reddit snapchat limit"),
    GESTURES("Gestures & Controls", Icons.Rounded.TouchApp, "swipe up down left right double tap gesture lock camera notes switcher notifications accessibility"),
    NOTIFS_SEARCH("Notifs, Media & Search", Icons.Rounded.NotificationsActive, "unread dots notification badge now playing media recent strip drawer icons keyboard auto launch"),
    BIRTHDAYS("Birthdays & Wishes", Icons.Rounded.Cake, "birthday wish reminder contact owner celebration"),
    APPS_SYSTEM("Apps, Reboot & Backup", Icons.Rounded.Settings, "folders smart hidden unhide rename reboot restart schedule backup export restore json privacy about update version release download"),
}

private data class SettingSearchEntry(
    val title: String,
    val submenu: SettingsSubmenu,
    val keywords: String,
)

private val SettingSearchIndex = listOf(
    SettingSearchEntry("Layout (Grid / List)", SettingsSubmenu.HOME_GRID, "layout grid list"),
    SettingSearchEntry("Grid Columns (3 / 4 / 5)", SettingsSubmenu.HOME_GRID, "columns cols density"),
    SettingSearchEntry("Home & Additional Page Rows", SettingsSubmenu.HOME_GRID, "rows pages capacity"),
    SettingSearchEntry("App Name Font Size (XS–XL)", SettingsSubmenu.HOME_GRID, "font size label text"),
    SettingSearchEntry("Most Frequently Used Dock", SettingsSubmenu.HOME_GRID, "frequent dock tray"),
    SettingSearchEntry("Quick Notes Widget", SettingsSubmenu.HOME_GRID, "notes widget checklist"),
    SettingSearchEntry("Clock Style & 24-Hour Clock", SettingsSubmenu.HOME_GRID, "clock date battery 24h"),
    SettingSearchEntry("Color Theme (AMOLED / Dark / Light)", SettingsSubmenu.LOOK_WEATHER, "theme amoled dark light"),
    SettingSearchEntry("Glass Icon Style (Crystal / Frosted)", SettingsSubmenu.LOOK_WEATHER, "glass icon lens crystal frosted"),
    SettingSearchEntry("Tilt-Reactive Optics", SettingsSubmenu.LOOK_WEATHER, "tilt specular parallax"),
    SettingSearchEntry("System Wallpaper & Dimming", SettingsSubmenu.LOOK_WEATHER, "wallpaper scrim dimming background"),
    SettingSearchEntry("Live Weather Sky & °F / °C", SettingsSubmenu.LOOK_WEATHER, "weather fahrenheit celsius rain snow"),
    SettingSearchEntry("Charging StandBy (Always-On Display)", SettingsSubmenu.LOOK_WEATHER, "charging standby aod dream screensaver"),
    SettingSearchEntry("Focus Modes (Work / Fitness / Wind Down)", SettingsSubmenu.FOCUS_TIMER, "focus mode mute work fitness"),
    SettingSearchEntry("Social Media Auto-Close Timer", SettingsSubmenu.FOCUS_TIMER, "social timer limit instagram tiktok youtube"),
    SettingSearchEntry("Swipe Up / Down / Left / Right / Double Tap", SettingsSubmenu.GESTURES, "swipe gesture overscroll double tap lock"),
    SettingSearchEntry("Unread Dots & Now Playing Pill", SettingsSubmenu.NOTIFS_SEARCH, "unread dots notifications now playing media"),
    SettingSearchEntry("Recent Apps Strip & Drawer Icons", SettingsSubmenu.NOTIFS_SEARCH, "recent drawer keyboard auto launch"),
    SettingSearchEntry("Contact Birthday Wishes & Wish Time", SettingsSubmenu.BIRTHDAYS, "birthday wish reminder contact"),
    SettingSearchEntry("Your Birthday Celebration Animation", SettingsSubmenu.BIRTHDAYS, "owner birthday celebration preview"),
    SettingSearchEntry("App Folders & Smart Suggestions", SettingsSubmenu.APPS_SYSTEM, "folder group smart"),
    SettingSearchEntry("Hidden & Renamed Apps", SettingsSubmenu.APPS_SYSTEM, "hidden unhide rename reset"),
    SettingSearchEntry("Daily Reboot Schedule", SettingsSubmenu.APPS_SYSTEM, "reboot restart schedule"),
    SettingSearchEntry("Backup & Restore (.json)", SettingsSubmenu.APPS_SYSTEM, "backup export restore json"),
    SettingSearchEntry("App Updates (Auto-Check & Install)", SettingsSubmenu.APPS_SYSTEM, "update version release download github ota"),
)

private data class GesturePickerTarget(
    val title: String,
    val current: GestureAction,
    val onSelect: (GestureAction) -> Unit,
)

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    uiState: LauncherUiState,
    updateStatus: com.zenith.launcher.data.AppUpdateStatus,
    viewModel: LauncherViewModel,
    hasWeatherBackdrop: Boolean = false,
    onRequestLocationPermission: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onRequestContactsPermission: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val settings = uiState.settings
    var activeSubmenu by remember { mutableStateOf<SettingsSubmenu?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var activeGesturePicker by remember { mutableStateOf<GesturePickerTarget?>(null) }
    var showRebootTimePicker by remember { mutableStateOf(false) }
    var showSocialAppsPicker by remember { mutableStateOf(false) }
    var showBirthdayWishTimePicker by remember { mutableStateOf(false) }
    var showOwnerBirthdayPicker by remember { mutableStateOf(false) }

    BackHandler(enabled = activeSubmenu != null) {
        activeSubmenu = null
    }

    // Tier 2 glass (0.48f) on Look & Weather so the animated sky breathes through live;
    // Tier 3 smoked glass (0.64f) on Hub and other submenus instead of the old 0.94f opaque wall.
    val backdropAlpha = when {
        !hasWeatherBackdrop -> 0.94f
        activeSubmenu == SettingsSubmenu.LOOK_WEATHER -> 0.44f
        else -> 0.62f
    }

    val slideSpec = spring<IntOffset>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMedium,
    )
    val fadeSpec = spring<Float>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMedium,
    )

    Surface(
        color = MaterialTheme.colorScheme.background.copy(alpha = backdropAlpha),
        contentColor = MaterialTheme.colorScheme.onBackground,
        modifier = modifier
            .fillMaxSize()
            .testTag("settings_root"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            // Top bar
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
            ) {
                IconButton(
                    onClick = {
                        if (activeSubmenu != null) activeSubmenu = null else onBack()
                    },
                    modifier = Modifier
                        .clip(CircleShape)
                        .reactiveGlassTouch(pressedScale = 0.88f),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = if (activeSubmenu != null) "Back to settings hub" else "Back to home",
                        tint = MaterialTheme.colorScheme.onBackground,
                    )
                }
                Text(
                    text = activeSubmenu?.title ?: "Zenith Settings",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f),
                )
            }

            AnimatedContent(
                targetState = activeSubmenu,
                transitionSpec = {
                    val forward = targetState != null
                    if (forward) {
                        (slideInHorizontally(slideSpec) { it / 4 } + fadeIn(fadeSpec)) togetherWith
                            (slideOutHorizontally(slideSpec) { -it / 5 } + fadeOut(fadeSpec))
                    } else {
                        (slideInHorizontally(slideSpec) { -it / 4 } + fadeIn(fadeSpec)) togetherWith
                            (slideOutHorizontally(slideSpec) { it / 5 } + fadeOut(fadeSpec))
                    }
                },
                label = "settingsSubmenuTransition",
                modifier = Modifier.weight(1f),
            ) { submenu ->
                if (submenu == null) {
                    SettingsHubList(
                        uiState = uiState,
                        updateStatus = updateStatus,
                        searchQuery = searchQuery,
                        onSearchQueryChange = { searchQuery = it },
                        onOpenDefaultLauncher = viewModel::openDefaultLauncherSettings,
                        onSelectSubmenu = { target -> activeSubmenu = target },
                        onToggleFrequentDock = viewModel::setShowFrequentAppsDock,
                        onToggleMultiPage = viewModel::setMultiPageHomeEnabled,
                        onToggleLiquidGlass = viewModel::setLiquidGlassEnabled,
                        onToggleSocialTimer = { enabled ->
                            viewModel.setSocialTimerEnabled(enabled)
                            if (enabled) onRequestNotificationPermission()
                        },
                        onToggleNotificationDots = viewModel::setShowNotificationDots,
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("settings_submenu_${submenu.name}"),
                    ) {
                        when (submenu) {
                            SettingsSubmenu.HOME_GRID -> item {
                                HomeAndGridSubmenu(uiState = uiState, viewModel = viewModel)
                            }
                            SettingsSubmenu.LOOK_WEATHER -> item {
                                LookAndWeatherSubmenu(
                                    uiState = uiState,
                                    viewModel = viewModel,
                                    onRequestLocationPermission = onRequestLocationPermission,
                                )
                            }
                            SettingsSubmenu.FOCUS_TIMER -> item {
                                FocusAndTimerSubmenu(
                                    uiState = uiState,
                                    viewModel = viewModel,
                                    onRequestNotificationPermission = onRequestNotificationPermission,
                                    onOpenAllAppsPicker = { showSocialAppsPicker = true },
                                )
                            }
                            SettingsSubmenu.GESTURES -> item {
                                GesturesSubmenu(
                                    uiState = uiState,
                                    viewModel = viewModel,
                                    onOpenFullPicker = { activeGesturePicker = it },
                                )
                            }
                            SettingsSubmenu.NOTIFS_SEARCH -> item {
                                NotifsAndSearchSubmenu(uiState = uiState, viewModel = viewModel)
                            }
                            SettingsSubmenu.BIRTHDAYS -> item {
                                BirthdaysSubmenu(
                                    uiState = uiState,
                                    viewModel = viewModel,
                                    onRequestNotificationPermission = onRequestNotificationPermission,
                                    onRequestContactsPermission = onRequestContactsPermission,
                                    onOpenWishTimePicker = { showBirthdayWishTimePicker = true },
                                    onOpenOwnerBirthdayPicker = { showOwnerBirthdayPicker = true },
                                )
                            }
                            SettingsSubmenu.APPS_SYSTEM -> item {
                                AppsAndSystemSubmenu(
                                    uiState = uiState,
                                    updateStatus = updateStatus,
                                    viewModel = viewModel,
                                    onRequestNotificationPermission = onRequestNotificationPermission,
                                    onOpenTimePicker = { showRebootTimePicker = true },
                                    onExportBackup = onExportBackup,
                                    onImportBackup = onImportBackup,
                                )
                            }
                        }
                        item { Spacer(modifier = Modifier.height(24.dp)) }
                    }
                }
            }
        }
    }

    activeGesturePicker?.let { picker ->
        LiquidGlassDialog(
            title = picker.title,
            subtitle = "Choose what this gesture triggers",
            liquidGlassEnabled = settings.liquidGlassEnabled,
            onDismissRequest = { activeGesturePicker = null },
            actions = {
                LiquidGlassDialogButton(
                    label = "Close",
                    onClick = { activeGesturePicker = null },
                )
            },
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                GestureAction.entries.forEach { action ->
                    val selected = action == picker.current
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (selected) {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                } else {
                                    MaterialTheme.colorScheme.onBackground.copy(alpha = 0.04f)
                                }
                            )
                            .reactiveGlassTouch(pressedScale = 0.97f)
                            .clickable {
                                picker.onSelect(action)
                                activeGesturePicker = null
                            }
                            .padding(vertical = 6.dp, horizontal = 8.dp),
                    ) {
                        RadioButton(
                            selected = selected,
                            onClick = {
                                picker.onSelect(action)
                                activeGesturePicker = null
                            },
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = action.label,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                }
            }
        }
    }

    if (showRebootTimePicker) {
        val timePickerState = rememberTimePickerState(
            initialHour = settings.dailyRebootHour,
            initialMinute = settings.dailyRebootMinute,
            is24Hour = settings.use24HourClock,
        )
        LiquidGlassDialog(
            title = "Daily Reboot Time",
            subtitle = "Choose when to prompt for a daily restart",
            liquidGlassEnabled = settings.liquidGlassEnabled,
            onDismissRequest = { showRebootTimePicker = false },
            actions = {
                LiquidGlassDialogButton(
                    label = "Cancel",
                    onClick = { showRebootTimePicker = false },
                )
                LiquidGlassDialogButton(
                    label = "Save",
                    primary = true,
                    onClick = {
                        viewModel.setDailyRebootTime(timePickerState.hour, timePickerState.minute)
                        if (!settings.dailyRebootEnabled) {
                            viewModel.setDailyRebootEnabled(true)
                            onRequestNotificationPermission()
                        }
                        showRebootTimePicker = false
                    },
                )
            },
        ) {
            TimePicker(
                state = timePickerState,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
        }
    }

    if (showSocialAppsPicker) {
        val defaultDetected = remember(uiState.visibleApps) {
            uiState.visibleApps
                .filter { SocialMediaTimerEngine.isDefaultSocialMediaApp(it.packageName) }
                .map { it.packageName }
                .toSet()
        }
        var search by remember { mutableStateOf("") }
        var selectedPackages by remember(settings.socialTimerPackages, defaultDetected) {
            mutableStateOf(
                if (settings.socialTimerPackages.isNotEmpty()) settings.socialTimerPackages else defaultDetected
            )
        }
        val distinctApps = remember(uiState.visibleApps, search, selectedPackages) {
            val q = search.trim().lowercase()
            uiState.visibleApps
                .distinctBy { it.packageName }
                .filter { q.isEmpty() || it.displayLabel.lowercase().contains(q) || it.packageName.lowercase().contains(q) }
                .sortedWith(
                    compareByDescending<AppInfo> { it.packageName in selectedPackages }
                        .thenBy { it.displayLabel.lowercase() }
                )
        }

        LiquidGlassDialog(
            title = "Monitored Social Apps",
            subtitle = "Choose which apps close after your time limit",
            liquidGlassEnabled = settings.liquidGlassEnabled,
            onDismissRequest = { showSocialAppsPicker = false },
            actions = {
                LiquidGlassDialogButton(
                    label = "Auto",
                    onClick = {
                        viewModel.setSocialTimerPackages(emptySet())
                        showSocialAppsPicker = false
                    },
                )
                LiquidGlassDialogButton(
                    label = "Cancel",
                    onClick = { showSocialAppsPicker = false },
                )
                LiquidGlassDialogButton(
                    label = "Save (${selectedPackages.size})",
                    primary = true,
                    onClick = {
                        viewModel.setSocialTimerPackages(selectedPackages)
                        showSocialAppsPicker = false
                    },
                )
            },
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                LiquidGlassTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = "Search apps (${selectedPackages.size} selected)…",
                )
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(240.dp),
                ) {
                    items(distinctApps.size, key = { distinctApps[it].packageName }) { idx ->
                        val app = distinctApps[idx]
                        val isSelected = app.packageName in selectedPackages
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (isSelected) {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                    } else {
                                        MaterialTheme.colorScheme.onBackground.copy(alpha = 0.04f)
                                    }
                                )
                                .clickable {
                                    selectedPackages = if (isSelected) {
                                        selectedPackages - app.packageName
                                    } else {
                                        selectedPackages + app.packageName
                                    }
                                }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                        ) {
                            com.zenith.launcher.ui.components.AppIconView(
                                app = app,
                                loadIcon = viewModel::loadAppIcon,
                                size = 28.dp,
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = app.displayLabel,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                color = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.weight(1f),
                            )
                            Switch(
                                checked = isSelected,
                                onCheckedChange = { checked ->
                                    selectedPackages = if (checked) {
                                        selectedPackages + app.packageName
                                    } else {
                                        selectedPackages - app.packageName
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    if (showBirthdayWishTimePicker) {
        val timePickerState = rememberTimePickerState(
            initialHour = settings.birthdayWishHour,
            initialMinute = settings.birthdayWishMinute,
            is24Hour = settings.use24HourClock,
        )
        LiquidGlassDialog(
            title = "Default Birthday Wish Time",
            subtitle = "Choose when Zenith reminds you to send Birthday wishes",
            liquidGlassEnabled = settings.liquidGlassEnabled,
            onDismissRequest = { showBirthdayWishTimePicker = false },
            actions = {
                LiquidGlassDialogButton(
                    label = "Cancel",
                    onClick = { showBirthdayWishTimePicker = false },
                )
                LiquidGlassDialogButton(
                    label = "Save",
                    primary = true,
                    onClick = {
                        viewModel.setBirthdayWishTime(timePickerState.hour, timePickerState.minute)
                        onRequestNotificationPermission()
                        showBirthdayWishTimePicker = false
                    },
                )
            },
        ) {
            TimePicker(
                state = timePickerState,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
        }
    }

    if (showOwnerBirthdayPicker) {
        com.zenith.launcher.ui.home.OwnerBirthdayPickerDialog(
            initialMonth = settings.ownerBirthdayMonth,
            initialDay = settings.ownerBirthdayDay,
            initialOwnerName = settings.ownerName,
            liquidGlassEnabled = settings.liquidGlassEnabled,
            onSave = { month, day, name ->
                viewModel.setOwnerBirthday(month, day)
                viewModel.setOwnerName(name)
                showOwnerBirthdayPicker = false
            },
            onClear = {
                viewModel.setOwnerBirthday(0, 0)
                showOwnerBirthdayPicker = false
            },
            onDismiss = { showOwnerBirthdayPicker = false },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SettingsHubList(
    uiState: LauncherUiState,
    updateStatus: AppUpdateStatus,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onOpenDefaultLauncher: () -> Unit,
    onSelectSubmenu: (SettingsSubmenu) -> Unit,
    onToggleFrequentDock: (Boolean) -> Unit,
    onToggleMultiPage: (Boolean) -> Unit,
    onToggleLiquidGlass: (Boolean) -> Unit,
    onToggleSocialTimer: (Boolean) -> Unit,
    onToggleNotificationDots: (Boolean) -> Unit,
) {
    val settings = uiState.settings
    val q = searchQuery.trim().lowercase()
    val filteredSubmenus = remember(q) {
        if (q.isEmpty()) {
            SettingsSubmenu.entries
        } else {
            SettingsSubmenu.entries.filter {
                it.title.lowercase().contains(q) || it.searchKeywords.contains(q)
            }
        }
    }
    val breadcrumbMatches = remember(q) {
        if (q.isEmpty()) {
            emptyList()
        } else {
            SettingSearchIndex.filter {
                it.title.lowercase().contains(q) || it.keywords.contains(q)
            }.take(6)
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("settings_hub_list"),
    ) {
        // Inline Settings Search Bar
        item {
            LiquidGlassTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = "Find any setting…",
            )
        }

        if (q.isEmpty()) {
            // Default launcher status banner
            item {
                ActionBannerCard(
                    icon = Icons.Rounded.Home,
                    title = "Set as Default Launcher",
                    subtitle = "Make Zenith your main home screen or switch back anytime",
                    liquidGlassEnabled = settings.liquidGlassEnabled,
                    onClick = onOpenDefaultLauncher,
                )
            }

            // 1-Tap Quick Switches strip directly on Hub (zero submenu hops for top toggles!)
            item {
                SettingsSectionCard(
                    title = "Quick Switches",
                    liquidGlassEnabled = settings.liquidGlassEnabled,
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        QuickTogglePill("Glass UI", settings.liquidGlassEnabled) { onToggleLiquidGlass(!settings.liquidGlassEnabled) }
                        QuickTogglePill("Multi-Page", settings.multiPageHomeEnabled) { onToggleMultiPage(!settings.multiPageHomeEnabled) }
                        QuickTogglePill("Frequent Dock", settings.showFrequentAppsDock) { onToggleFrequentDock(!settings.showFrequentAppsDock) }
                        QuickTogglePill("Unread Dots", settings.showNotificationDots) { onToggleNotificationDots(!settings.showNotificationDots) }
                        QuickTogglePill("Social Timer", settings.socialTimerEnabled) { onToggleSocialTimer(!settings.socialTimerEnabled) }
                    }
                }
            }
        }

        // Breadcrumb direct jumps while searching (Pixel/iOS style)
        if (breadcrumbMatches.isNotEmpty()) {
            item {
                SettingsSectionCard("Jump Directly To", settings.liquidGlassEnabled) {
                    breadcrumbMatches.forEachIndexed { idx, entry ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .reactiveGlassTouch(pressedScale = 0.97f, glowColor = MaterialTheme.colorScheme.primary)
                                .clickable { onSelectSubmenu(entry.submenu) }
                                .padding(horizontal = 6.dp, vertical = 9.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(entry.title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                                Text(
                                    text = "${entry.submenu.title}  ›  Open",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (idx < breadcrumbMatches.lastIndex) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.08f))
                        }
                    }
                }
            }
        }

        // Grouped 2-level submenu hub
        item {
            LiquidGlassSurface(
                shape = RoundedCornerShape(24.dp),
                prominence = LiquidGlassProminence.SUBTLE,
                enabled = settings.liquidGlassEnabled,
                contentAlignment = Alignment.TopStart,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(vertical = 6.dp)) {
                    filteredSubmenus.forEachIndexed { idx, submenu ->
                        val summary = submenuSummary(submenu, uiState, updateStatus)
                        SubmenuHubRow(
                            submenu = submenu,
                            summary = summary,
                            onClick = { onSelectSubmenu(submenu) },
                        )
                        if (idx < filteredSubmenus.lastIndex) {
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.08f),
                                modifier = Modifier.padding(horizontal = 16.dp),
                            )
                        }
                    }
                    if (filteredSubmenus.isEmpty()) {
                        Text(
                            text = "No settings match \"$searchQuery\"",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(18.dp),
                        )
                    }
                }
            }
        }

        item {
            Text(
                text = "Zenith Launcher v${com.zenith.launcher.BuildConfig.VERSION_NAME} · 100% on-device · Zero analytics",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
        item { Spacer(modifier = Modifier.height(20.dp)) }
    }
}

private fun submenuSummary(
    submenu: SettingsSubmenu,
    uiState: LauncherUiState,
    updateStatus: AppUpdateStatus,
): String {
    val s = uiState.settings
    return when (submenu) {
        SettingsSubmenu.HOME_GRID ->
            "${s.homeGridColumns} cols · ${s.homeGridRows}/${s.secondaryGridRows} rows · ${s.appLabelFontSize.label}"
        SettingsSubmenu.LOOK_WEATHER ->
            "${s.glassIconStyle.label} · ${s.weatherBackdropMode.label} · ${s.themeMode.label}"
        SettingsSubmenu.FOCUS_TIMER ->
            "${s.activeFocusMode.label} · ${if (s.socialTimerEnabled) "${SocialMediaTimerEngine.formatLimitLabel(s.socialTimerLimitMinutes)} timer" else "Timer off"}"
        SettingsSubmenu.GESTURES ->
            "Down: ${s.swipeDownAction.label} · 2x: ${s.doubleTapAction.label}"
        SettingsSubmenu.NOTIFS_SEARCH ->
            "Dots ${if (s.showNotificationDots) "on" else "off"} · Now Playing ${if (s.showNowPlayingPill) "on" else "off"}"
        SettingsSubmenu.BIRTHDAYS -> {
            val todayCount = uiState.todaysBirthdays.size
            if (todayCount > 0) "$todayCount today! · ${uiState.contactBirthdays.size} saved"
            else "${uiState.contactBirthdays.size} saved · ${if (s.contactBirthdaysEnabled) "Reminders on" else "Off"}"
        }
        SettingsSubmenu.APPS_SYSTEM -> {
            val updateTag = when (updateStatus) {
                is AppUpdateStatus.Available -> " · Update v${updateStatus.release.versionName}!"
                is AppUpdateStatus.ReadyToInstall -> " · Install v${updateStatus.release.versionName}!"
                else -> ""
            }
            "${uiState.folders.size} folders · ${uiState.hiddenApps.size} hidden$updateTag"
        }
    }
}

@Composable
private fun SubmenuHubRow(
    submenu: SettingsSubmenu,
    summary: String,
    onClick: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("submenu_row_${submenu.name}")
            .reactiveGlassTouch(
                pressedScale = 0.98f,
                glowColor = MaterialTheme.colorScheme.primary,
                glowAlpha = 0.16f,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
        ) {
            Icon(
                imageVector = submenu.icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = submenu.title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = summary,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun QuickTogglePill(
    label: String,
    checked: Boolean,
    onClick: () -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    val bg = if (checked) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)
    } else {
        MaterialTheme.colorScheme.onBackground.copy(alpha = 0.08f)
    }
    val stroke = if (checked) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
    } else {
        MaterialTheme.colorScheme.onBackground.copy(alpha = 0.16f)
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(bg)
            .border(width = 1.dp, color = stroke, shape = RoundedCornerShape(999.dp))
            .reactiveGlassTouch(
                pressedScale = 0.93f,
                glowColor = MaterialTheme.colorScheme.primary,
                glowAlpha = 0.25f,
            )
            .clickable {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .padding(horizontal = 12.dp, vertical = 7.dp),
    ) {
        Icon(
            imageVector = Icons.Rounded.RadioButtonChecked,
            contentDescription = null,
            tint = if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(13.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (checked) FontWeight.SemiBold else FontWeight.Medium,
            color = if (checked) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HomeAndGridSubmenu(
    uiState: LauncherUiState,
    viewModel: LauncherViewModel,
) {
    val settings = uiState.settings
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        SettingsSectionCard("Layout & Alignment", settings.liquidGlassEnabled) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HomeLayoutMode.entries.forEach { mode ->
                    FilterChip(
                        selected = settings.homeLayoutMode == mode,
                        onClick = { viewModel.setHomeLayoutMode(mode) },
                        label = { Text(mode.label) },
                    )
                }
            }
            if (settings.homeLayoutMode == HomeLayoutMode.GRID) {
                Spacer(modifier = Modifier.height(8.dp))
                Text("Grid Columns", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                Spacer(modifier = Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(3, 4, 5).forEach { cols ->
                        FilterChip(
                            selected = settings.homeGridColumns == cols,
                            onClick = { viewModel.setHomeGridColumns(cols) },
                            label = { Text("$cols Cols") },
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text("Home Alignment", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Spacer(modifier = Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HomeAlignment.entries.forEach { align ->
                    FilterChip(
                        selected = settings.homeAlignment == align,
                        onClick = { viewModel.setHomeAlignment(align) },
                        label = { Text(align.label) },
                    )
                }
            }
        }

        // v2.4.0 & v2.5.0 Customizable Rows & App Name Font Size
        SettingsSectionCard("Rows & Label Font Size", settings.liquidGlassEnabled) {
            if (settings.homeLayoutMode == HomeLayoutMode.GRID) {
                Text(
                    text = "Home Screen Rows (up to ${settings.homeGridColumns * settings.homeGridRows} apps)",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                )
                Spacer(modifier = Modifier.height(4.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(4, 5, 6, 7, 8).forEach { rows ->
                        FilterChip(
                            selected = settings.homeGridRows == rows,
                            onClick = { viewModel.setHomeGridRows(rows) },
                            label = { Text("$rows Rows") },
                        )
                    }
                }
            }
            if (settings.multiPageHomeEnabled) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Additional Page Rows (${settings.homeGridColumns * settings.secondaryGridRows} apps / page)",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                )
                Spacer(modifier = Modifier.height(4.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(5, 6, 7, 8, 9).forEach { rows ->
                        FilterChip(
                            selected = settings.secondaryGridRows == rows,
                            onClick = { viewModel.setSecondaryGridRows(rows) },
                            label = { Text("$rows Rows") },
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text("App Name Font Size", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Spacer(modifier = Modifier.height(4.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                AppLabelFontSize.entries.forEach { size ->
                    FilterChip(
                        selected = settings.appLabelFontSize == size,
                        onClick = { viewModel.setAppLabelFontSize(size) },
                        label = { Text(size.label) },
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.06f))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Text(
                    text = "Preview:  Maps  ·  WhatsApp  ·  Messages",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontSize = TextUnit(settings.appLabelFontSize.gridLabelSp(compact = true), TextUnitType.Sp),
                        lineHeight = TextUnit(settings.appLabelFontSize.gridLineHeightSp(compact = true), TextUnitType.Sp),
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                )
            }
        }

        SettingsSectionCard("Home & Dock Switches", settings.liquidGlassEnabled) {
            ToggleRow("Multi-Page Home", "Swipe left/right across all remaining apps", settings.multiPageHomeEnabled, viewModel::setMultiPageHomeEnabled)
            ToggleRow("Show Icons on Home", "Display framed glass app icons on home tiles", settings.showHomeIcons, viewModel::setShowHomeIcons)
            ToggleRow("Most Frequently Used Dock", "Dedicated tray of top-used apps across pages", settings.showFrequentAppsDock, viewModel::setShowFrequentAppsDock)
            ToggleRow("Quick Notes Widget", "Keep checklist tasks visible on Home", settings.showQuickNotesWidget, viewModel::setShowQuickNotesWidget)
            ToggleRow("Show Date", "Tap date on Home to open Calendar", settings.showDate, viewModel::setShowDate)
            ToggleRow("Show Battery Status", "Compact battery % & charging badge", settings.showBatteryWidget, viewModel::setShowBatteryWidget)
            ToggleRow("24-Hour Clock", "Use 24-hour time formatting", settings.use24HourClock, viewModel::setUse24HourClock)
        }

        SettingsSectionCard("Clock Style", settings.liquidGlassEnabled) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                ClockStyle.entries.forEach { style ->
                    FilterChip(
                        selected = settings.clockStyle == style,
                        onClick = { viewModel.setClockStyle(style) },
                        label = { Text(style.label) },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LookAndWeatherSubmenu(
    uiState: LauncherUiState,
    viewModel: LauncherViewModel,
    onRequestLocationPermission: () -> Unit,
) {
    val settings = uiState.settings
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        SettingsSectionCard("Theme & Icon Lens", settings.liquidGlassEnabled) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                ThemeMode.entries.forEach { mode ->
                    FilterChip(
                        selected = settings.themeMode == mode,
                        onClick = { viewModel.setThemeMode(mode) },
                        label = { Text(mode.label) },
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                GlassIconStyle.entries.forEach { style ->
                    FilterChip(
                        selected = settings.glassIconStyle == style,
                        onClick = { viewModel.setGlassIconStyle(style) },
                        label = { Text(style.label) },
                    )
                }
            }
        }

        SettingsSectionCard("Glass & Backdrop Switches", settings.liquidGlassEnabled) {
            ToggleRow("Liquid Glass Surfaces", "Translucent smoked glass pills, folders & lenses", settings.liquidGlassEnabled, viewModel::setLiquidGlassEnabled)
            ToggleRow("Tilt-Reactive Optics", "Highlights & 3D sky depth follow phone tilt", settings.tiltEffectsEnabled, viewModel::setTiltEffectsEnabled)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                ToggleRow("Material You Dynamic Colors", "Adapt accent palette to your wallpaper", settings.useDynamicColor, viewModel::setUseDynamicColor)
            }
            ToggleRow("Show System Wallpaper", "Off = live animated weather sky shines through", settings.showWallpaper, viewModel::setShowWallpaper)
            ToggleRow("Use Fahrenheit (°F)", "Off for Celsius (°C)", settings.useFahrenheit, viewModel::setUseFahrenheit)
            if (settings.showWallpaper) {
                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
                    Text("Wallpaper Dimming", style = MaterialTheme.typography.bodyMedium)
                    Text("${(settings.wallpaperScrimAlpha * 100).roundToInt()}%", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                }
                Slider(
                    value = settings.wallpaperScrimAlpha,
                    onValueChange = viewModel::setWallpaperScrimAlpha,
                    valueRange = 0.15f..0.90f,
                )
            }
        }

        SettingsSectionCard("Animated Weather Scene Preview", settings.liquidGlassEnabled) {
            Text(
                text = "Linked directly to your live weather sky or system wallpaper so you preview glass live.",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                WeatherBackdropMode.entries.forEach { mode ->
                    FilterChip(
                        selected = settings.weatherBackdropMode == mode,
                        onClick = {
                            viewModel.setWeatherBackdropMode(mode)
                            if (mode == WeatherBackdropMode.LIVE && !uiState.weatherState.hasLocationPermission) {
                                onRequestLocationPermission()
                            }
                        },
                        label = { Text(mode.label) },
                    )
                }
            }
            if (settings.weatherBackdropMode == WeatherBackdropMode.LIVE) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    val statusText = when {
                        !uiState.weatherState.hasLocationPermission -> "Location permission needed"
                        uiState.weatherState.isLoading -> "Updating local weather…"
                        uiState.weatherState.temperatureC != null ->
                            "Live: ${uiState.weatherState.formattedTemperature(settings.useFahrenheit).orEmpty()} · ${uiState.weatherState.condition.label}"
                        else -> "Ready to fetch local weather"
                    }
                    Text(statusText, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                    TextButton(onClick = {
                        if (!uiState.weatherState.hasLocationPermission) onRequestLocationPermission()
                        else viewModel.refreshWeather(force = true)
                    }) {
                        Text(if (!uiState.weatherState.hasLocationPermission) "Grant" else "Refresh")
                    }
                }
            }
        }

        SettingsSectionCard("Charging StandBy (Always-On Display)", settings.liquidGlassEnabled) {
            Text(
                text = "True-black OLED screen saver with burn-in-safe pixel shift, battery arc, clock, weather, and Now Playing.",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(8.dp))
            FilterChip(
                selected = false,
                onClick = viewModel::openChargingPreview,
                label = { Text("Preview Charging Screen") },
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "To activate while charging: Android Settings → Display → Screen saver → Zenith StandBy.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FocusAndTimerSubmenu(
    uiState: LauncherUiState,
    viewModel: LauncherViewModel,
    onRequestNotificationPermission: () -> Unit,
    onOpenAllAppsPicker: () -> Unit,
) {
    val settings = uiState.settings
    val detectedSocialApps = remember(uiState.visibleApps) {
        uiState.visibleApps
            .distinctBy { it.packageName }
            .filter { SocialMediaTimerEngine.isDefaultSocialMediaApp(it.packageName) }
    }
    val effectivePackages = remember(settings.socialTimerPackages, detectedSocialApps) {
        if (settings.socialTimerPackages.isEmpty()) {
            detectedSocialApps.map { it.packageName }.toSet()
        } else {
            settings.socialTimerPackages
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        SettingsSectionCard("Focus Modes", settings.liquidGlassEnabled) {
            Text(
                text = settings.activeFocusMode.description +
                    if (uiState.focusHiddenCount > 0) " (${uiState.focusHiddenCount} apps currently hidden)" else "",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                FocusMode.entries.forEach { mode ->
                    FilterChip(
                        selected = settings.activeFocusMode == mode,
                        onClick = { viewModel.setActiveFocusMode(mode) },
                        label = { Text(mode.label) },
                    )
                }
            }
        }

        SettingsSectionCard("Social Media Time Limit", settings.liquidGlassEnabled) {
            ToggleRow(
                title = "Auto-Close Social Media Apps",
                subtitle = "Warn 1 min early and return Home when time is up",
                checked = settings.socialTimerEnabled,
                onCheckedChange = { enabled ->
                    viewModel.setSocialTimerEnabled(enabled)
                    if (enabled) onRequestNotificationPermission()
                },
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Session Limit (${SocialMediaTimerEngine.formatLimitLabel(settings.socialTimerLimitMinutes)})",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
            )
            Spacer(modifier = Modifier.height(4.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                SocialMediaTimerEngine.presetLimitMinutes.forEach { mins ->
                    FilterChip(
                        selected = settings.socialTimerLimitMinutes == mins,
                        onClick = { viewModel.setSocialTimerLimitMinutes(mins) },
                        label = { Text(SocialMediaTimerEngine.formatLimitLabel(mins)) },
                    )
                }
            }
        }

        // Inline Monitored Social App Switches (zero extra modal dialog for detected apps!)
        SettingsSectionCard("Monitored Apps (Inline Switches)", settings.liquidGlassEnabled) {
            if (detectedSocialApps.isEmpty()) {
                Text(
                    text = "No default social apps detected. Tap below to pick apps manually.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                detectedSocialApps.take(8).forEach { app ->
                    val checked = app.packageName in effectivePackages
                    ToggleRow(
                        title = app.displayLabel,
                        subtitle = if (checked) "Timed" else "Not timed",
                        checked = checked,
                        onCheckedChange = { nowOn ->
                            val next = if (nowOn) effectivePackages + app.packageName else effectivePackages - app.packageName
                            viewModel.setSocialTimerPackages(next)
                        },
                    )
                }
            }
            TextButton(onClick = onOpenAllAppsPicker) {
                Text("+ Choose from all installed apps…")
            }
        }

        if (!ZenithAccessibilityService.isRunning) {
            ActionBannerCard(
                icon = Icons.Rounded.AccessibilityNew,
                title = "Turn On App Timer Service",
                subtitle = "Required so Zenith detects when a social app is open (package name only)",
                liquidGlassEnabled = settings.liquidGlassEnabled,
                onClick = viewModel::requestAccessibilityDisclosure,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GesturesSubmenu(
    uiState: LauncherUiState,
    viewModel: LauncherViewModel,
    onOpenFullPicker: (GesturePickerTarget) -> Unit,
) {
    val settings = uiState.settings
    val serviceActive = ZenithAccessibilityService.isRunning

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        SettingsSectionCard("1-Tap Gesture Actions", settings.liquidGlassEnabled) {
            Text(
                text = "Swipe Left/Right fire automatically on edge overscroll past the outer Home pages (or anywhere on a single page).",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(10.dp))
            InlineGestureRow(
                title = "Swipe Up",
                current = settings.swipeUpAction,
                presets = listOf(GestureAction.APP_DRAWER, GestureAction.SEARCH, GestureAction.APP_SWITCHER),
                onSelect = viewModel::setSwipeUpAction,
                onMore = { onOpenFullPicker(GesturePickerTarget("Swipe Up Gesture", settings.swipeUpAction, viewModel::setSwipeUpAction)) },
            )
            InlineGestureRow(
                title = "Swipe Down",
                current = settings.swipeDownAction,
                presets = listOf(GestureAction.SEARCH, GestureAction.NOTIFICATIONS, GestureAction.QUICK_NOTES),
                onSelect = viewModel::setSwipeDownAction,
                onMore = { onOpenFullPicker(GesturePickerTarget("Swipe Down Gesture", settings.swipeDownAction, viewModel::setSwipeDownAction)) },
            )
            InlineGestureRow(
                title = "Swipe Left (Edge Overscroll)",
                current = settings.swipeLeftAction,
                presets = listOf(GestureAction.CAMERA, GestureAction.FOCUS_MODE, GestureAction.NONE),
                onSelect = viewModel::setSwipeLeftAction,
                onMore = { onOpenFullPicker(GesturePickerTarget("Swipe Left Gesture", settings.swipeLeftAction, viewModel::setSwipeLeftAction)) },
            )
            InlineGestureRow(
                title = "Swipe Right (Edge Overscroll)",
                current = settings.swipeRightAction,
                presets = listOf(GestureAction.QUICK_NOTES, GestureAction.CAMERA, GestureAction.NONE),
                onSelect = viewModel::setSwipeRightAction,
                onMore = { onOpenFullPicker(GesturePickerTarget("Swipe Right Gesture", settings.swipeRightAction, viewModel::setSwipeRightAction)) },
            )
            InlineGestureRow(
                title = "Double Tap",
                current = settings.doubleTapAction,
                presets = listOf(GestureAction.LOCK_SCREEN, GestureAction.SETTINGS, GestureAction.NONE),
                onSelect = viewModel::setDoubleTapAction,
                onMore = { onOpenFullPicker(GesturePickerTarget("Double Tap Gesture", settings.doubleTapAction, viewModel::setDoubleTapAction)) },
            )
        }

        ActionBannerCard(
            icon = Icons.Rounded.AccessibilityNew,
            title = if (serviceActive) "Zenith Gestures Service Active" else "Enable Lock, Notifs & Switcher",
            subtitle = "Accessibility enables global actions without reading screen content",
            liquidGlassEnabled = settings.liquidGlassEnabled,
            onClick = viewModel::requestAccessibilityDisclosure,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InlineGestureRow(
    title: String,
    current: GestureAction,
    presets: List<GestureAction>,
    onSelect: (GestureAction) -> Unit,
    onMore: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(
                text = "More ›",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .clickable(onClick = onMore)
                    .padding(horizontal = 8.dp, vertical = 2.dp),
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            presets.forEach { preset ->
                FilterChip(
                    selected = current == preset,
                    onClick = { onSelect(preset) },
                    label = { Text(shortGestureLabel(preset)) },
                )
            }
            if (current !in presets) {
                FilterChip(
                    selected = true,
                    onClick = onMore,
                    label = { Text(shortGestureLabel(current)) },
                )
            }
        }
    }
}

private fun shortGestureLabel(action: GestureAction): String = when (action) {
    GestureAction.APP_DRAWER -> "Drawer"
    GestureAction.SEARCH -> "Search"
    GestureAction.APP_SWITCHER -> "Switcher"
    GestureAction.NOTIFICATIONS -> "Notifs"
    GestureAction.QUICK_NOTES -> "Notes"
    GestureAction.FOCUS_MODE -> "Focus"
    GestureAction.LOCK_SCREEN -> "Lock"
    GestureAction.CAMERA -> "Camera"
    GestureAction.DIAL -> "Phone"
    GestureAction.SETTINGS -> "Settings"
    GestureAction.NONE -> "Off"
}

@Composable
private fun NotifsAndSearchSubmenu(
    uiState: LauncherUiState,
    viewModel: LauncherViewModel,
) {
    val settings = uiState.settings
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        SettingsSectionCard("Notifications & Media", settings.liquidGlassEnabled) {
            ToggleRow("Unread Notification Dots", "Glowing badge dots on icons & folders", settings.showNotificationDots, viewModel::setShowNotificationDots)
            ToggleRow("Now Playing Glass Pill", "Floating media controller above dock", settings.showNowPlayingPill, viewModel::setShowNowPlayingPill)
        }

        SettingsSectionCard("Spotlight & App Drawer", settings.liquidGlassEnabled) {
            ToggleRow("Recent Apps Strip", "Show recent apps & App Switcher shortcut", settings.showRecentAppsInDrawer, viewModel::setShowRecentAppsInDrawer)
            ToggleRow("Show Icons in App Drawer", "Display app icons beside drawer labels", settings.showDrawerIcons, viewModel::setShowDrawerIcons)
            ToggleRow("Auto-Focus Keyboard", "Open keyboard immediately entering drawer", settings.autoOpenKeyboardInDrawer, viewModel::setAutoOpenKeyboard)
            ToggleRow("Auto-Launch Single Match", "Open app automatically at 1 search result", settings.autoLaunchSingleResult, viewModel::setAutoLaunchSingleResult)
        }

        ActionBannerCard(
            icon = Icons.Rounded.NotificationsActive,
            title = if (uiState.isNotificationAccessGranted) "Notification & Media Access Active" else "Enable Unread Dots & Media Access",
            subtitle = "100% on-device. Unread badges, previews, and Now Playing controls.",
            liquidGlassEnabled = settings.liquidGlassEnabled,
            onClick = viewModel::openNotificationListenerSettings,
        )
    }
}

@Composable
private fun BirthdaysSubmenu(
    uiState: LauncherUiState,
    viewModel: LauncherViewModel,
    onRequestNotificationPermission: () -> Unit,
    onRequestContactsPermission: () -> Unit,
    onOpenWishTimePicker: () -> Unit,
    onOpenOwnerBirthdayPicker: () -> Unit,
) {
    val settings = uiState.settings
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        SettingsSectionCard("Birthdays", settings.liquidGlassEnabled) {
            ToggleRow(
                title = "Contact Birthday Wishes",
                subtitle = "Show contacts who have a Birthday saved and remind you at your chosen time to send wishes",
                checked = settings.contactBirthdaysEnabled,
                onCheckedChange = { enabled ->
                    viewModel.setContactBirthdaysEnabled(enabled)
                    if (enabled) {
                        onRequestNotificationPermission()
                        if (!uiState.hasContactsPermission) {
                            onRequestContactsPermission()
                        }
                    }
                },
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onOpenWishTimePicker)
                    .padding(vertical = 10.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Default Wish Time",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "Time to remind you to send Birthday wishes (you can also set a custom time per contact)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = ScheduledRebootManager.formatScheduleTime(
                            hour = settings.birthdayWishHour,
                            minute = settings.birthdayWishMinute,
                            use24Hour = settings.use24HourClock,
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            if (!uiState.hasContactsPermission) {
                Spacer(modifier = Modifier.height(6.dp))
                FilterChip(
                    selected = true,
                    onClick = onRequestContactsPermission,
                    label = { Text("Allow Contacts Access (100% On-Device)") },
                )
            } else if (uiState.contactBirthdays.isEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "No birthdays found in Contacts yet. Add a birthday to any contact in your Contacts app.",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = viewModel::refreshBirthdays) {
                        Text("Refresh")
                    }
                }
            } else {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Upcoming Contact Birthdays (${uiState.contactBirthdays.size}) · Tap to Wish or Set Time",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    uiState.contactBirthdays.take(6).forEach { contact ->
                        val wishTimeText = ScheduledRebootManager.formatScheduleTime(
                            hour = contact.customWishHour ?: settings.birthdayWishHour,
                            minute = contact.customWishMinute ?: settings.birthdayWishMinute,
                            use24Hour = settings.use24HourClock,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (contact.isToday) {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                                    } else {
                                        MaterialTheme.colorScheme.onBackground.copy(alpha = 0.06f)
                                    }
                                )
                                .clickable { viewModel.openBirthdayWishDialog(contact) }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (contact.isToday) "\uD83C\uDF82 ${contact.displayName}" else contact.displayName,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onBackground,
                                )
                                Text(
                                    text = "${com.zenith.launcher.util.BirthdayEngine.formatMonthDay(contact.month, contact.day)} · ${com.zenith.launcher.util.BirthdayEngine.formatCountdownBadge(contact.daysUntil)} · Wish at $wishTimeText",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }

            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                modifier = Modifier.padding(vertical = 12.dp),
            )

            val ownerBirthdayLabel = if (settings.ownerBirthdayMonth in 1..12 && settings.ownerBirthdayDay in 1..31) {
                com.zenith.launcher.util.BirthdayEngine.formatMonthDay(
                    settings.ownerBirthdayMonth,
                    settings.ownerBirthdayDay,
                )
            } else {
                "Not set"
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onOpenOwnerBirthdayPicker)
                    .padding(vertical = 10.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Your Birthday",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "Plays a celebration animation on your first phone unlock after 12:00 AM on your birthday",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = ownerBirthdayLabel,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            FilterChip(
                selected = false,
                onClick = viewModel::previewOwnerBirthdayCelebration,
                label = { Text("\uD83C\uDF89 Preview Birthday Animation") },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AppsAndSystemSubmenu(
    uiState: LauncherUiState,
    updateStatus: AppUpdateStatus,
    viewModel: LauncherViewModel,
    onRequestNotificationPermission: () -> Unit,
    onOpenTimePicker: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
) {
    val settings = uiState.settings
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        SettingsSectionCard("App Folders (${uiState.folders.size})", settings.liquidGlassEnabled) {
            uiState.folders.forEach { folder ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    Icon(Icons.Rounded.Folder, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(folder.name, style = MaterialTheme.typography.bodyLarge)
                        Text("${folder.apps.size} apps · ${if (folder.onHomePage) "Main Home" else "App Pages"}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    TextButton(onClick = { viewModel.openEditFolderApps(folder) }) { Text("Edit") }
                    TextButton(onClick = { viewModel.deleteFolder(folder) }) { Text("Ungroup", color = MaterialTheme.colorScheme.error) }
                }
            }
            if (uiState.suggestedFolders.isNotEmpty()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text("1-Tap Smart Suggestions", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.height(4.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    uiState.suggestedFolders.forEach { suggestion ->
                        FilterChip(
                            selected = false,
                            onClick = {
                                viewModel.createFolder(suggestion.name, suggestion.apps.map { it.componentKey }, onHomePage = true)
                            },
                            label = { Text("+ ${suggestion.name} (${suggestion.apps.size})") },
                        )
                    }
                }
            }
            TextButton(onClick = { viewModel.openCreateFolderDialog(seedApp = null) }) {
                Text("+ Create Custom Folder")
            }
        }

        // Hidden Apps with inline unhide toggle switches
        SettingsSectionCard("Hidden Apps (${uiState.hiddenApps.size})", settings.liquidGlassEnabled) {
            if (uiState.hiddenApps.isEmpty()) {
                Text("No hidden apps. Long-press any app to hide distractions.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                uiState.hiddenApps.forEach { app ->
                    ToggleRow(
                        title = app.displayLabel,
                        subtitle = "Flip off to unhide immediately",
                        checked = true,
                        onCheckedChange = { stayHidden -> if (!stayHidden) viewModel.unhideApp(app) },
                    )
                }
            }
        }

        if (uiState.renamedApps.isNotEmpty()) {
            SettingsSectionCard("Renamed Apps (${uiState.renamedApps.size})", settings.liquidGlassEnabled) {
                uiState.renamedApps.forEach { app ->
                    ManagedAppRow(
                        app = app,
                        subtitle = "Original: ${app.originalLabel}",
                        actionLabel = "Reset",
                        actionIcon = Icons.Rounded.Restore,
                        onAction = { viewModel.renameApp(app, null) },
                    )
                }
            }
        }

        SettingsSectionCard("Daily Reboot Schedule", settings.liquidGlassEnabled) {
            ToggleRow(
                title = "Daily Reboot Prompt",
                subtitle = "1-tap notification to open Restart menu daily",
                checked = settings.dailyRebootEnabled,
                onCheckedChange = { enabled ->
                    viewModel.setDailyRebootEnabled(enabled)
                    if (enabled) onRequestNotificationPermission()
                },
            )
            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf(2, 3, 4).forEach { hr ->
                    val active = settings.dailyRebootHour == hr && settings.dailyRebootMinute == 0
                    FilterChip(
                        selected = active,
                        onClick = { viewModel.setDailyRebootTime(hr, 0) },
                        label = { Text(ScheduledRebootManager.formatScheduleTime(hr, 0, settings.use24HourClock)) },
                    )
                }
                FilterChip(
                    selected = false,
                    onClick = onOpenTimePicker,
                    label = { Text("Custom (${ScheduledRebootManager.formatScheduleTime(settings.dailyRebootHour, settings.dailyRebootMinute, settings.use24HourClock)})") },
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            FilterChip(
                selected = false,
                onClick = viewModel::openPowerMenuNow,
                label = { Text("Open Restart Menu Now") },
            )
        }

        SettingsSectionCard("App Updates", settings.liquidGlassEnabled) {
            val statusSummary = when (updateStatus) {
                AppUpdateStatus.Idle ->
                    "Installed: v${com.zenith.launcher.BuildConfig.VERSION_NAME} (Build ${com.zenith.launcher.BuildConfig.VERSION_CODE})"
                AppUpdateStatus.Checking ->
                    "Checking GitHub for new Zenith releases…"
                is AppUpdateStatus.UpToDate ->
                    "Up to date · Running v${com.zenith.launcher.BuildConfig.VERSION_NAME} (Build ${com.zenith.launcher.BuildConfig.VERSION_CODE})"
                is AppUpdateStatus.Available ->
                    "New update available: v${updateStatus.release.versionName} (Build ${updateStatus.release.versionCode})"
                is AppUpdateStatus.Downloading ->
                    "Downloading v${updateStatus.release.versionName}…"
                is AppUpdateStatus.ReadyToInstall ->
                    "v${updateStatus.release.versionName} downloaded & verified · Ready to install"
                is AppUpdateStatus.Failed ->
                    updateStatus.message
            }
            Text(
                text = statusSummary,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (updateStatus is AppUpdateStatus.Available ||
                    updateStatus is AppUpdateStatus.ReadyToInstall
                ) {
                    FontWeight.SemiBold
                } else {
                    FontWeight.Normal
                },
                color = when (updateStatus) {
                    is AppUpdateStatus.Available,
                    is AppUpdateStatus.ReadyToInstall -> MaterialTheme.colorScheme.primary
                    is AppUpdateStatus.Failed -> MaterialTheme.colorScheme.error
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
            Spacer(modifier = Modifier.height(6.dp))
            ToggleRow(
                title = "Auto-Check for Updates",
                subtitle = "Automatically check GitHub Releases & update feed every 12 hours",
                checked = settings.autoCheckUpdates,
                onCheckedChange = viewModel::setAutoCheckUpdates,
            )
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                when (updateStatus) {
                    is AppUpdateStatus.Available -> {
                        FilterChip(
                            selected = true,
                            onClick = viewModel::openUpdateDialog,
                            label = { Text("Install v${updateStatus.release.versionName}") },
                        )
                    }
                    is AppUpdateStatus.ReadyToInstall -> {
                        FilterChip(
                            selected = true,
                            onClick = viewModel::openUpdateDialog,
                            label = { Text("Finish Installing v${updateStatus.release.versionName}") },
                        )
                    }
                    is AppUpdateStatus.Downloading -> {
                        FilterChip(
                            selected = true,
                            onClick = viewModel::openUpdateDialog,
                            label = { Text("View Download Progress") },
                        )
                    }
                    else -> {
                        FilterChip(
                            selected = false,
                            onClick = { viewModel.checkForUpdates(force = true, openDialogOnManual = true) },
                            label = {
                                Text(
                                    if (updateStatus is AppUpdateStatus.Checking) "Checking…" else "Check for Updates Now"
                                )
                            },
                        )
                    }
                }
                FilterChip(
                    selected = false,
                    onClick = {
                        viewModel.openUpdateUrl(com.zenith.launcher.util.AppUpdateEngine.GITHUB_RELEASES_URL)
                    },
                    label = { Text("View GitHub Releases") },
                )
            }
        }

        SettingsSectionCard("Backup, Restore & Privacy", settings.liquidGlassEnabled) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                FilterChip(selected = false, onClick = onExportBackup, label = { Text("Export (.json)") })
                FilterChip(selected = false, onClick = onImportBackup, label = { Text("Restore Backup") })
                FilterChip(selected = false, onClick = viewModel::openPrivacyPolicy, label = { Text("Privacy") })
            }
        }
    }
}

@Composable
private fun ActionBannerCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    liquidGlassEnabled: Boolean = true,
    onClick: () -> Unit,
) {
    LiquidGlassSurface(
        shape = RoundedCornerShape(22.dp),
        prominence = LiquidGlassProminence.REGULAR,
        tint = MaterialTheme.colorScheme.primary,
        enabled = liquidGlassEnabled,
        contentAlignment = Alignment.CenterStart,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .reactiveGlassTouch(
                pressedScale = 0.97f,
                glowColor = MaterialTheme.colorScheme.primary,
                glowAlpha = 0.20f,
            )
            .clickable(onClick = onClick),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp),
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
                Text(subtitle, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    liquidGlassEnabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    LiquidGlassSurface(
        shape = RoundedCornerShape(22.dp),
        prominence = LiquidGlassProminence.SUBTLE,
        enabled = liquidGlassEnabled,
        contentAlignment = Alignment.TopStart,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(modifier = Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .reactiveGlassTouch(pressedScale = 0.98f, glowAlpha = 0.14f)
            .clickable {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onCheckedChange(!checked)
            }
            .padding(vertical = 7.dp, horizontal = 2.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(modifier = Modifier.height(1.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun ManagedAppRow(
    app: AppInfo,
    subtitle: String,
    actionLabel: String,
    actionIcon: ImageVector,
    onAction: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(app.displayLabel, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        TextButton(onClick = onAction) {
            Icon(actionIcon, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(actionLabel)
        }
    }
}
