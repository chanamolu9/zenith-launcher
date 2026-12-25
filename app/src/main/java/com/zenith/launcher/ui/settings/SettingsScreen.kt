package com.zenith.launcher.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Cake
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenith.launcher.BuildConfig
import com.zenith.launcher.assistant.AssistantSettings
import com.zenith.launcher.data.AppUpdateStatus
import com.zenith.launcher.health.hydration.HydrationCalculator
import com.zenith.launcher.model.AppInfo
import com.zenith.launcher.model.GestureAction
import com.zenith.launcher.service.ScheduledRebootManager
import com.zenith.launcher.ui.LauncherUiState
import com.zenith.launcher.ui.LauncherViewModel
import com.zenith.launcher.ui.components.LiquidGlassDialog
import com.zenith.launcher.ui.components.LiquidGlassDialogButton
import com.zenith.launcher.ui.components.LiquidGlassTextField
import com.zenith.launcher.util.BirthdayEngine
import com.zenith.launcher.util.SocialMediaTimerEngine

private data class GesturePickerTarget(
    val title: String,
    val current: GestureAction,
    val onSelect: (GestureAction) -> Unit,
)

private data class HydrationTimeTarget(
    val kind: String,
    val initialMinutes: Int,
)

/**
 * 2-Level Translucent Liquid Glass Settings Experience matching Figma Frames 4 & 6–12:
 * - Level 1: Glanceable Settings Hub with live search, emerald Default Launcher banner,
 *   and 10 categorized submenu rows with real-time state summaries.
 * - Level 2: Focused inline-control submenus with zero nested picker popups and
 *   calibrated 54–62% smoked glass scrim (45% on Look & Weather) so the live animated
 *   weather sky breathes cleanly through every screen.
 */
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    uiState: LauncherUiState,
    updateStatus: AppUpdateStatus,
    viewModel: LauncherViewModel,
    onRequestLocationPermission: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onRequestContactsPermission: () -> Unit,
    onRequestSmsPermission: () -> Unit = {},
    onAuthenticateBiometrics: (title: String, subtitle: String, onSuccess: () -> Unit) -> Unit = { _, _, ok -> ok() },
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    hasWeatherBackdrop: Boolean = false,
) {
    val settings = uiState.settings
    val dark = isSettingsDark()

    var activeSubmenu by remember { mutableStateOf<SettingsSubmenu?>(null) }
    var searchQuery by remember { mutableStateOf("") }

    var activeGesturePicker by remember { mutableStateOf<GesturePickerTarget?>(null) }
    var showRebootTimePicker by remember { mutableStateOf(false) }
    var showSocialAppsPicker by remember { mutableStateOf(false) }
    var showAssistantAppsPicker by remember { mutableStateOf(false) }
    var hydrationTimeTarget by remember { mutableStateOf<HydrationTimeTarget?>(null) }
    var showBirthdayWishTimePicker by remember { mutableStateOf(false) }
    var showOwnerBirthdayPicker by remember { mutableStateOf(false) }

    // Support direct deep-linking into any submenu (from Spotlight Search or Smart Glass Cards)
    LaunchedEffect(uiState.requestedSettingsSubmenu) {
        val key = uiState.requestedSettingsSubmenu ?: return@LaunchedEffect
        val mapped = when (key) {
            "HOME_PAGES" -> SettingsSubmenu.HOME_AND_GRID
            "SCHEDULED_REBOOT", "BACKUP_UPDATES" -> SettingsSubmenu.SYSTEM_REBOOT_BACKUP
            else -> SettingsSubmenu.entries.firstOrNull { it.name == key }
        }
        if (mapped != null) {
            activeSubmenu = mapped
        }
        viewModel.consumeRequestedSettingsSubmenu()
    }

    BackHandler(enabled = activeSubmenu != null) {
        activeSubmenu = null
    }

    // Calibrated Tier 3 Regular Glass scrim (0.58f) — drops to 0.44f on Look & Weather so live sky shines through!
    val targetScrimAlpha = when {
        !dark -> if (activeSubmenu == SettingsSubmenu.LOOK_GLASS_WEATHER) 0.72f else 0.86f
        activeSubmenu == SettingsSubmenu.LOOK_GLASS_WEATHER -> 0.44f
        else -> 0.60f
    }
    val scrimAlpha by animateFloatAsState(
        targetValue = targetScrimAlpha,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "settingsScrimAlpha",
    )

    val rootColor = if (dark) {
        Color(0xFF060C1A).copy(alpha = scrimAlpha)
    } else {
        MaterialTheme.colorScheme.background.copy(alpha = scrimAlpha)
    }

    Surface(
        color = rootColor,
        contentColor = if (dark) Color.White else MaterialTheme.colorScheme.onBackground,
        modifier = modifier.fillMaxSize(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding(),
        ) {
            // Top bar (adapts between Hub & active Submenu)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
            ) {
                IconButton(
                    onClick = {
                        if (activeSubmenu != null) {
                            activeSubmenu = null
                        } else {
                            onBack()
                        }
                    },
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = if (activeSubmenu != null) "Back to Settings Hub" else "Back to Home",
                        tint = if (dark) Color.White else MaterialTheme.colorScheme.onBackground,
                    )
                }
                Text(
                    text = activeSubmenu?.title ?: "Zenith Settings",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.3).sp,
                    ),
                    color = if (dark) Color.White else MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            // Smooth 2-level slide/fade transition between Hub and Submenu
            AnimatedContent(
                targetState = activeSubmenu,
                transitionSpec = {
                    val forward = targetState != null
                    val spec = spring<Float>(stiffness = Spring.StiffnessMediumLow)
                    if (forward) {
                        (slideInHorizontally { it / 5 } + fadeIn(spec)) togetherWith
                            (slideOutHorizontally { -it / 8 } + fadeOut(spec))
                    } else {
                        (slideInHorizontally { -it / 5 } + fadeIn(spec)) togetherWith
                            (slideOutHorizontally { it / 8 } + fadeOut(spec))
                    }
                },
                label = "settingsLevelTransition",
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) { submenu ->
                if (submenu == null) {
                    SettingsHubContent(
                        uiState = uiState,
                        updateStatus = updateStatus,
                        searchQuery = searchQuery,
                        onSearchQueryChange = { searchQuery = it },
                        onOpenDefaultLauncher = viewModel::openDefaultLauncherSettings,
                        onOpenSubmenu = { activeSubmenu = it },
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        item(key = submenu.name) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                when (submenu) {
                                    SettingsSubmenu.HOME_AND_GRID -> HomeAndGridSubmenu(
                                        uiState = uiState,
                                        viewModel = viewModel,
                                    )
                                    SettingsSubmenu.LOOK_GLASS_WEATHER -> LookGlassWeatherSubmenu(
                                        uiState = uiState,
                                        viewModel = viewModel,
                                        onRequestLocationPermission = onRequestLocationPermission,
                                    )
                                    SettingsSubmenu.FOCUS_SOCIAL_TIMER -> FocusSocialTimerSubmenu(
                                        uiState = uiState,
                                        viewModel = viewModel,
                                        onOpenAllAppsPicker = { showSocialAppsPicker = true },
                                    )
                                    SettingsSubmenu.GESTURES_CONTROLS -> GesturesControlsSubmenu(
                                        uiState = uiState,
                                        viewModel = viewModel,
                                        onPickCustomGesture = { title, current, onSelect ->
                                            activeGesturePicker = GesturePickerTarget(title, current, onSelect)
                                        },
                                    )
                                    SettingsSubmenu.NOTIFS_MEDIA_SEARCH -> NotifsMediaSearchSubmenu(
                                        uiState = uiState,
                                        viewModel = viewModel,
                                    )
                                    SettingsSubmenu.BIRTHDAYS -> BirthdaysSubmenu(
                                        uiState = uiState,
                                        viewModel = viewModel,
                                        onRequestContactsPermission = onRequestContactsPermission,
                                        onRequestNotificationPermission = onRequestNotificationPermission,
                                        onRequestSmsPermission = onRequestSmsPermission,
                                        onPickDefaultWishTime = { showBirthdayWishTimePicker = true },
                                        onPickOwnerBirthday = { showOwnerBirthdayPicker = true },
                                    )
                                    SettingsSubmenu.REPLY_ASSISTANT -> ReplyAssistantSubmenu(
                                        uiState = uiState,
                                        viewModel = viewModel,
                                        onOpenManagedAppsPicker = { showAssistantAppsPicker = true },
                                    )
                                    SettingsSubmenu.HYDRATION_HEALTH -> HydrationHealthSubmenu(
                                        uiState = uiState,
                                        viewModel = viewModel,
                                        onRequestNotificationPermission = onRequestNotificationPermission,
                                        onRequestLocationPermission = onRequestLocationPermission,
                                        onPickHydrationTime = { kind, mins ->
                                            hydrationTimeTarget = HydrationTimeTarget(kind, mins)
                                        },
                                    )
                                    SettingsSubmenu.APPS_FOLDERS_HIDDEN -> AppsFoldersHiddenSubmenu(
                                        uiState = uiState,
                                        viewModel = viewModel,
                                        onAuthenticateBiometrics = onAuthenticateBiometrics,
                                    )
                                    SettingsSubmenu.SYSTEM_REBOOT_BACKUP -> SystemRebootBackupSubmenu(
                                        uiState = uiState,
                                        updateStatus = updateStatus,
                                        viewModel = viewModel,
                                        onRequestNotificationPermission = onRequestNotificationPermission,
                                        onPickCustomRebootTime = { showRebootTimePicker = true },
                                        onExportBackup = onExportBackup,
                                        onImportBackup = onImportBackup,
                                    )
                                }
                            }
                        }
                        item { Spacer(modifier = Modifier.height(18.dp)) }
                    }
                }
            }
        }
    }

    // Optional "More…" Gesture Picker Dialog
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
                                if (selected) ZenithBlueFill.copy(alpha = 0.55f)
                                else Color.White.copy(alpha = 0.04f)
                            )
                            .clickable {
                                picker.onSelect(action)
                                activeGesturePicker = null
                            }
                            .padding(vertical = 5.dp, horizontal = 8.dp),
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
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                }
            }
        }
    }

    // Custom Daily Reboot Time Picker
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
                LiquidGlassDialogButton(label = "Cancel", onClick = { showRebootTimePicker = false })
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

    // All-Apps Picker for Social Media Timer (stable initial sort order — doesn't jump while tapping!)
    if (showSocialAppsPicker) {
        val defaultDetected = remember(uiState.visibleApps) {
            uiState.visibleApps
                .filter { SocialMediaTimerEngine.isDefaultSocialMediaApp(it.packageName) }
                .map { it.packageName }
                .toSet()
        }
        var appSearch by remember { mutableStateOf("") }
        val initialSelected = remember {
            when {
                settings.socialTimerPackages.isNotEmpty() -> settings.socialTimerPackages
                settings.socialTimerExplicitlyEmpty -> emptySet()
                else -> defaultDetected
            }
        }
        var selectedPackages by remember { mutableStateOf(initialSelected) }
        val distinctApps = remember(uiState.visibleApps, appSearch, initialSelected) {
            val q = appSearch.trim().lowercase()
            uiState.visibleApps
                .distinctBy { it.packageName }
                .filter { q.isEmpty() || it.displayLabel.lowercase().contains(q) || it.packageName.lowercase().contains(q) }
                .sortedWith(
                    compareByDescending<AppInfo> { it.packageName in initialSelected }
                        .thenBy { it.displayLabel.lowercase() }
                )
        }

        LiquidGlassDialog(
            title = "Monitored Apps",
            subtitle = "Choose which apps close after your time limit",
            liquidGlassEnabled = settings.liquidGlassEnabled,
            onDismissRequest = { showSocialAppsPicker = false },
            actions = {
                LiquidGlassDialogButton(
                    label = "Auto",
                    onClick = {
                        viewModel.setSocialTimerPackages(defaultDetected)
                        showSocialAppsPicker = false
                    },
                )
                LiquidGlassDialogButton(label = "Cancel", onClick = { showSocialAppsPicker = false })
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
                    value = appSearch,
                    onValueChange = { appSearch = it },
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
                                        if (dark) ZenithBlueFill.copy(alpha = 0.50f) else ZenithBlueBorder.copy(alpha = 0.14f)
                                    } else {
                                        if (dark) Color.White.copy(alpha = 0.04f) else Color.Black.copy(alpha = 0.04f)
                                    }
                                )
                                .clickable {
                                    selectedPackages = if (isSelected) {
                                        selectedPackages - app.packageName
                                    } else {
                                        selectedPackages + app.packageName
                                    }
                                }
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                        ) {
                            Checkbox(
                                checked = isSelected,
                                onCheckedChange = { checked ->
                                    selectedPackages = if (checked) {
                                        selectedPackages + app.packageName
                                    } else {
                                        selectedPackages - app.packageName
                                    }
                                },
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = app.displayLabel,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }

    // Managed Messaging Apps Allow-List Picker for Conversation Assistant
    if (showAssistantAppsPicker) {
        var appSearch by remember { mutableStateOf("") }
        val initialAllowed = remember { uiState.assistantSettings.allowedPackages }
        var selectedPackages by remember { mutableStateOf(initialAllowed) }
        val distinctApps = remember(uiState.visibleApps, appSearch, initialAllowed) {
            val q = appSearch.trim().lowercase()
            uiState.visibleApps
                .distinctBy { it.packageName }
                .filter { !com.zenith.launcher.assistant.AssistantPrivacyGuard.isBankingOrAuthPackage(it.packageName) }
                .filter { q.isEmpty() || it.displayLabel.lowercase().contains(q) || it.packageName.lowercase().contains(q) }
                .sortedWith(
                    compareByDescending<AppInfo> { it.packageName in initialAllowed }
                        .thenByDescending { it.packageName in AssistantSettings.DEFAULT_MESSAGING_PACKAGES }
                        .thenBy { it.displayLabel.lowercase() }
                )
        }

        LiquidGlassDialog(
            title = "Managed Messaging Apps",
            subtitle = "Reply Assistant only activates inside checked apps (banking & auth apps are always excluded)",
            liquidGlassEnabled = settings.liquidGlassEnabled,
            onDismissRequest = { showAssistantAppsPicker = false },
            actions = {
                LiquidGlassDialogButton(
                    label = "Defaults",
                    onClick = {
                        viewModel.updateAssistantSettings { it.copy(allowedPackages = AssistantSettings.DEFAULT_MESSAGING_PACKAGES) }
                        showAssistantAppsPicker = false
                    },
                )
                LiquidGlassDialogButton(label = "Cancel", onClick = { showAssistantAppsPicker = false })
                LiquidGlassDialogButton(
                    label = "Save (${selectedPackages.size})",
                    primary = true,
                    onClick = {
                        viewModel.updateAssistantSettings { it.copy(allowedPackages = selectedPackages) }
                        showAssistantAppsPicker = false
                    },
                )
            },
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                LiquidGlassTextField(
                    value = appSearch,
                    onValueChange = { appSearch = it },
                    placeholder = "Search messaging apps…",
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
                                        if (dark) ZenithBlueFill.copy(alpha = 0.50f) else ZenithBlueBorder.copy(alpha = 0.14f)
                                    } else {
                                        if (dark) Color.White.copy(alpha = 0.04f) else Color.Black.copy(alpha = 0.04f)
                                    }
                                )
                                .clickable {
                                    selectedPackages = if (isSelected) {
                                        selectedPackages - app.packageName
                                    } else {
                                        selectedPackages + app.packageName
                                    }
                                }
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                        ) {
                            Checkbox(
                                checked = isSelected,
                                onCheckedChange = { checked ->
                                    selectedPackages = if (checked) {
                                        selectedPackages + app.packageName
                                    } else {
                                        selectedPackages - app.packageName
                                    }
                                },
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = app.displayLabel,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }

    // Hydration Wake / Bedtime / Daily Check-In Time Picker
    hydrationTimeTarget?.let { target ->
        val timePickerState = rememberTimePickerState(
            initialHour = (target.initialMinutes / 60).coerceIn(0, 23),
            initialMinute = (target.initialMinutes % 60).coerceIn(0, 59),
            is24Hour = settings.use24HourClock,
        )
        val dialogTitle = when (target.kind) {
            "first_reminder" -> "First Daily Reminder Time"
            "wake" -> "Wake Time"
            "bedtime" -> "Target Bedtime"
            else -> "Midday Hydration Check-In"
        }
        val dialogSubtitle = when (target.kind) {
            "first_reminder" -> "When Zenith asks how much water you've already consumed today and schedules your audible reminders"
            "wake" -> "Start of your front-loaded active hydration window"
            "bedtime" -> "Hydration automatically tapers before this bedtime"
            else -> "Optional midday prompt to verify intake & recalculate safe pacing"
        }
        LiquidGlassDialog(
            title = dialogTitle,
            subtitle = dialogSubtitle,
            liquidGlassEnabled = settings.liquidGlassEnabled,
            onDismissRequest = { hydrationTimeTarget = null },
            actions = {
                LiquidGlassDialogButton(label = "Cancel", onClick = { hydrationTimeTarget = null })
                LiquidGlassDialogButton(
                    label = "Save",
                    primary = true,
                    onClick = {
                        val totalMin = timePickerState.hour * 60 + timePickerState.minute
                        viewModel.updateHydrationProfile { p ->
                            when (target.kind) {
                                "first_reminder" -> p.copy(firstReminderMinutes = totalMin)
                                "wake" -> p.copy(wakeMinutes = totalMin)
                                "bedtime" -> p.copy(bedtimeMinutes = totalMin)
                                else -> p.copy(checkInMinutes = totalMin)
                            }
                        }
                        if (target.kind == "checkin" || target.kind == "first_reminder") {
                            onRequestNotificationPermission()
                        }
                        hydrationTimeTarget = null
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

    // Default Birthday Wish Time Picker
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
                LiquidGlassDialogButton(label = "Cancel", onClick = { showBirthdayWishTimePicker = false })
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

    // Owner Birthday Date & Name Picker
    if (showOwnerBirthdayPicker) {
        val months = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
        var selectedMonth by remember {
            mutableIntStateOf(if (settings.ownerBirthdayMonth in 1..12) settings.ownerBirthdayMonth else 1)
        }
        var selectedDay by remember {
            mutableIntStateOf(if (settings.ownerBirthdayDay in 1..31) settings.ownerBirthdayDay else 1)
        }
        var nameInput by remember { mutableStateOf(settings.ownerName) }
        val maxDay = when (selectedMonth) {
            2 -> 29
            4, 6, 9, 11 -> 30
            else -> 31
        }
        if (selectedDay > maxDay) selectedDay = maxDay

        LiquidGlassDialog(
            title = "Your Birthday",
            subtitle = "Plays a celebration on your first unlock on/after 12:00 AM",
            liquidGlassEnabled = settings.liquidGlassEnabled,
            onDismissRequest = { showOwnerBirthdayPicker = false },
            actions = {
                if (settings.ownerBirthdayMonth in 1..12) {
                    LiquidGlassDialogButton(
                        label = "Clear",
                        onClick = {
                            viewModel.setOwnerBirthday(0, 0)
                            showOwnerBirthdayPicker = false
                        },
                    )
                }
                LiquidGlassDialogButton(label = "Cancel", onClick = { showOwnerBirthdayPicker = false })
                LiquidGlassDialogButton(
                    label = "Save",
                    primary = true,
                    onClick = {
                        viewModel.setOwnerName(nameInput)
                        viewModel.setOwnerBirthday(selectedMonth, selectedDay)
                        showOwnerBirthdayPicker = false
                    },
                )
            },
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                LiquidGlassTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    label = "Your first name (optional)",
                    placeholder = "e.g., Alex",
                )
                SettingsMicroHeader("Month")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    months.forEachIndexed { idx, label ->
                        val monthNum = idx + 1
                        SettingsPillChip(
                            label = label,
                            selected = selectedMonth == monthNum,
                            onClick = { selectedMonth = monthNum },
                        )
                    }
                }
                SettingsMicroHeader("Day (${BirthdayEngine.formatMonthDay(selectedMonth, selectedDay)})")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    (1..maxDay).forEach { day ->
                        SettingsPillChip(
                            label = "$day",
                            selected = selectedDay == day,
                            onClick = { selectedDay = day },
                        )
                    }
                }
            }
        }
    }
}

// =========================================================================
// FRAME 4: SETTINGS HUB (LEVEL 1)
// =========================================================================
@Composable
private fun SettingsHubContent(
    uiState: LauncherUiState,
    updateStatus: AppUpdateStatus,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onOpenDefaultLauncher: () -> Unit,
    onOpenSubmenu: (SettingsSubmenu) -> Unit,
) {
    val dark = isSettingsDark()
    val query = searchQuery.trim().lowercase()

    val filteredSubmenus = remember(query) {
        if (query.isEmpty()) {
            SettingsSubmenu.entries
        } else {
            SettingsSubmenu.entries.filter { sub ->
                sub.title.lowercase().contains(query) || sub.keywords.contains(query)
            }
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        // Search Input Pill: "Find any setting..."
        item {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = if (dark) Color(0xFF0C1528).copy(alpha = 0.72f) else Color.White.copy(alpha = 0.88f),
                border = BorderStroke(
                    1.dp,
                    if (dark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.12f),
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = if (dark) Color.White.copy(alpha = 0.56f) else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        if (searchQuery.isEmpty()) {
                            Text(
                                text = "Find any setting…",
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (dark) Color.White.copy(alpha = 0.48f) else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = onSearchQueryChange,
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                color = if (dark) Color.White else MaterialTheme.colorScheme.onBackground,
                            ),
                            cursorBrush = SolidColor(ZenithBlueBright),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (searchQuery.isNotEmpty()) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Clear search",
                            tint = if (dark) Color.White.copy(alpha = 0.65f) else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .size(18.dp)
                                .clip(CircleShape)
                                .clickable { onSearchQueryChange("") },
                        )
                    }
                }
            }
        }

        // Highlighted Emerald Banner: reflects real Android Default Launcher status!
        if (query.isEmpty() || "default launcher home".contains(query)) {
            item {
                SettingsEmeraldCard(onClick = onOpenDefaultLauncher) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (uiState.isDefaultLauncher) {
                                    "Default Launcher: Zenith"
                                } else {
                                    "Set Zenith as Default Launcher"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (dark) Color.White else MaterialTheme.colorScheme.onBackground,
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = if (uiState.isDefaultLauncher) {
                                    "Active home app · Tap to switch anytime"
                                } else {
                                    "Tap to make Zenith your Home screen"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (dark) ZenithEmeraldText.copy(alpha = 0.85f) else ZenithEmeraldBorder,
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = ZenithEmeraldText,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }

        // Categorized Submenu List Card (Figma Frame 4)
        item {
            SettingsGlassCard {
                if (filteredSubmenus.isEmpty()) {
                    Text(
                        text = "No matching settings for \"$searchQuery\".",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                } else {
                    filteredSubmenus.forEachIndexed { idx, submenu ->
                        HubSubmenuRow(
                            icon = submenuIcon(submenu),
                            iconColor = submenu.iconColor,
                            title = submenu.title,
                            summary = submenuSummary(submenu, uiState, updateStatus),
                            onClick = { onOpenSubmenu(submenu) },
                        )
                        if (idx < filteredSubmenus.lastIndex) {
                            HorizontalDivider(
                                color = if (dark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.07f),
                            )
                        }
                    }
                }
            }
        }

        // Footer
        item {
            Text(
                text = "Zenith v${BuildConfig.VERSION_NAME} · 100% on-device · Zero analytics",
                style = MaterialTheme.typography.labelSmall,
                color = if (dark) Color.White.copy(alpha = 0.48f) else MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
            )
        }
    }
}

@Composable
private fun HubSubmenuRow(
    icon: ImageVector,
    iconColor: Color,
    title: String,
    summary: String,
    onClick: () -> Unit,
) {
    val dark = isSettingsDark()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 7.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(iconColor.copy(alpha = if (dark) 0.24f else 0.16f))
                .border(1.dp, iconColor.copy(alpha = 0.45f), CircleShape),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconColor,
                modifier = Modifier.size(18.dp),
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (dark) Color.White else MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = summary,
                style = MaterialTheme.typography.labelSmall,
                color = if (dark) Color.White.copy(alpha = 0.58f) else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(modifier = Modifier.width(6.dp))
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = if (dark) Color.White.copy(alpha = 0.42f) else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
    }
}

private fun submenuIcon(submenu: SettingsSubmenu): ImageVector = when (submenu) {
    SettingsSubmenu.HOME_AND_GRID -> Icons.Rounded.GridView
    SettingsSubmenu.LOOK_GLASS_WEATHER -> Icons.Rounded.Palette
    SettingsSubmenu.FOCUS_SOCIAL_TIMER -> Icons.Rounded.Timer
    SettingsSubmenu.GESTURES_CONTROLS -> Icons.Rounded.TouchApp
    SettingsSubmenu.NOTIFS_MEDIA_SEARCH -> Icons.Rounded.Notifications
    SettingsSubmenu.BIRTHDAYS -> Icons.Rounded.Cake
    SettingsSubmenu.REPLY_ASSISTANT -> Icons.Rounded.AutoFixHigh
    SettingsSubmenu.HYDRATION_HEALTH -> Icons.Rounded.WaterDrop
    SettingsSubmenu.APPS_FOLDERS_HIDDEN -> Icons.Rounded.Apps
    SettingsSubmenu.SYSTEM_REBOOT_BACKUP -> Icons.Rounded.Settings
}

private fun submenuSummary(
    submenu: SettingsSubmenu,
    uiState: LauncherUiState,
    updateStatus: AppUpdateStatus,
): String {
    val s = uiState.settings
    return when (submenu) {
        SettingsSubmenu.HOME_AND_GRID -> {
            val workTag = if (uiState.hasWorkProfileApps && s.showWorkProfileApps) " · Work apps on" else ""
            "${s.homeGridColumns} cols · ${s.homeGridRows} rows$workTag"
        }
        SettingsSubmenu.LOOK_GLASS_WEATHER -> {
            val shape = s.appIconShape.label
            "${s.glassIconStyle.label} · $shape · ${s.weatherBackdropMode.label}"
        }
        SettingsSubmenu.FOCUS_SOCIAL_TIMER -> {
            val timerStr = if (s.socialTimerEnabled) "${s.socialTimerLimitMinutes}m limit" else "Timer off"
            val sched = if (s.autoFocusScheduleEnabled) " · Auto" else ""
            "${s.activeFocusMode.label}$sched · $timerStr"
        }
        SettingsSubmenu.GESTURES_CONTROLS -> {
            val downShort = if (s.swipeDownAction == GestureAction.CONTROL_CENTER) "Controls" else s.swipeDownAction.label
            val dblShort = if (s.doubleTapAction == GestureAction.LOCK_SCREEN) "Lock" else s.doubleTapAction.label
            "Swipe down: $downShort · Double tap: $dblShort"
        }
        SettingsSubmenu.NOTIFS_MEDIA_SEARCH -> {
            val dots = if (s.showNotificationDots) {
                if (s.showUnreadBadgeCount) "Numeric badges on" else "Unread dots on"
            } else {
                "Badges off"
            }
            val media = if (s.showNowPlayingPill) "Now Playing on" else "Now Playing off"
            "$dots · $media"
        }
        SettingsSubmenu.BIRTHDAYS -> {
            val count = uiState.contactBirthdays.size
            val owner = if (s.ownerBirthdayMonth in 1..12) {
                BirthdayEngine.formatMonthDay(s.ownerBirthdayMonth, s.ownerBirthdayDay)
            } else {
                "Owner not set"
            }
            if (uiState.hasContactsPermission) "$count contacts · $owner" else "Connect contacts · $owner"
        }
        SettingsSubmenu.REPLY_ASSISTANT -> {
            val a = uiState.assistantSettings
            if (a.enabled) {
                "Active · ${a.defaultTone.label} · ${a.allowedPackages.size} apps"
            } else {
                "Off · Grammar polish & smart replies"
            }
        }
        SettingsSubmenu.HYDRATION_HEALTH -> {
            val h = uiState.hydrationSnapshot
            if (h.profile.enabled) {
                "${HydrationCalculator.formatVolumeCompact(h.plan.consumedMl, h.profile.unit)} / ${HydrationCalculator.formatVolumeCompact(h.plan.breakdown.totalTargetMl, h.profile.unit)} · ${h.streakDays}d streak"
            } else {
                "Off · Sleep-safe adaptive water schedule"
            }
        }
        SettingsSubmenu.APPS_FOLDERS_HIDDEN -> {
            val lockedCount = s.lockedAppPackages.size
            "${uiState.folders.size} folders · ${uiState.hiddenApps.size} hidden · $lockedCount locked"
        }
        SettingsSubmenu.SYSTEM_REBOOT_BACKUP -> {
            val updateHint = when (updateStatus) {
                is AppUpdateStatus.Available -> "Update v${updateStatus.release.versionName} ready!"
                is AppUpdateStatus.ReadyToInstall -> "Ready to install v${updateStatus.release.versionName}"
                else -> "v${BuildConfig.VERSION_NAME}"
            }
            val rebootHint = if (s.dailyRebootEnabled) {
                "Restart ${ScheduledRebootManager.formatScheduleTime(s.dailyRebootHour, s.dailyRebootMinute, s.use24HourClock)}"
            } else {
                "Export JSON"
            }
            "$updateHint · $rebootHint"
        }
    }
}
