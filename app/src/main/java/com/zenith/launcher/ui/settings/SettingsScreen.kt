package com.zenith.launcher.ui.settings

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.zenith.launcher.model.AppInfo
import com.zenith.launcher.model.ClockStyle
import com.zenith.launcher.model.GestureAction
import com.zenith.launcher.model.HomeAlignment
import com.zenith.launcher.model.HomeLayoutMode
import com.zenith.launcher.model.ThemeMode
import com.zenith.launcher.model.WeatherBackdropMode
import com.zenith.launcher.service.ScheduledRebootManager
import com.zenith.launcher.service.ZenithAccessibilityService
import com.zenith.launcher.ui.LauncherUiState
import com.zenith.launcher.ui.LauncherViewModel
import kotlin.math.roundToInt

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
    onRequestLocationPermission: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onRequestContactsPermission: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val settings = uiState.settings
    var activeGesturePicker by remember { mutableStateOf<GesturePickerTarget?>(null) }
    var showRebootTimePicker by remember { mutableStateOf(false) }
    var showSocialAppsPicker by remember { mutableStateOf(false) }
    var showBirthdayWishTimePicker by remember { mutableStateOf(false) }
    var showOwnerBirthdayPicker by remember { mutableStateOf(false) }

    Surface(
        color = MaterialTheme.colorScheme.background.copy(alpha = 0.94f),
        contentColor = MaterialTheme.colorScheme.onBackground,
        modifier = modifier.fillMaxSize(),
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
                    .padding(horizontal = 8.dp, vertical = 10.dp),
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back to home",
                        tint = MaterialTheme.colorScheme.onBackground,
                    )
                }
                Text(
                    text = "Zenith Settings",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }

            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.weight(1f),
            ) {
                // Default launcher quick action
                item {
                    ActionBannerCard(
                        icon = Icons.Rounded.Home,
                        title = "Set as Default Launcher",
                        subtitle = "Make Zenith your main Android home screen",
                        liquidGlassEnabled = settings.liquidGlassEnabled,
                        onClick = viewModel::openDefaultLauncherSettings,
                    )
                }

                // Focus Modes section
                item {
                    SettingsSectionCard(
                        title = "Focus Modes",
                        liquidGlassEnabled = settings.liquidGlassEnabled,
                    ) {
                        Text(
                            text = settings.activeFocusMode.description +
                                if (uiState.focusHiddenCount > 0) " (${uiState.focusHiddenCount} apps currently hidden)" else "",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            com.zenith.launcher.model.FocusMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = settings.activeFocusMode == mode,
                                    onClick = { viewModel.setActiveFocusMode(mode) },
                                    label = { Text(mode.label) },
                                )
                            }
                        }
                    }
                }

                // Social Media Viewing Timer section
                item {
                    val detectedSocialCount = remember(uiState.visibleApps) {
                        uiState.visibleApps.count {
                            com.zenith.launcher.util.SocialMediaTimerEngine.isDefaultSocialMediaApp(it.packageName)
                        }
                    }
                    val monitoredSummary = if (settings.socialTimerPackages.isEmpty()) {
                        "Auto-detecting $detectedSocialCount installed social apps"
                    } else {
                        "${settings.socialTimerPackages.size} selected apps"
                    }
                    SettingsSectionCard(
                        title = "Social Media Time Limit",
                        liquidGlassEnabled = settings.liquidGlassEnabled,
                    ) {
                        ToggleRow(
                            title = "Auto-Close Social Media Apps",
                            subtitle = "Automatically exit social apps if you view them longer than your selected time",
                            checked = settings.socialTimerEnabled,
                            onCheckedChange = { enabled ->
                                viewModel.setSocialTimerEnabled(enabled)
                                if (enabled) onRequestNotificationPermission()
                            },
                        )

                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Time Limit per Session (${com.zenith.launcher.util.SocialMediaTimerEngine.formatLimitLabel(settings.socialTimerLimitMinutes)})",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            com.zenith.launcher.util.SocialMediaTimerEngine.presetLimitMinutes.forEach { mins ->
                                FilterChip(
                                    selected = settings.socialTimerLimitMinutes == mins,
                                    onClick = { viewModel.setSocialTimerLimitMinutes(mins) },
                                    label = {
                                        Text(
                                            com.zenith.launcher.util.SocialMediaTimerEngine.formatLimitLabel(mins)
                                        )
                                    },
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { showSocialAppsPicker = true }
                                .padding(vertical = 10.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Monitored Apps",
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onBackground,
                                )
                                Text(
                                    text = monitoredSummary,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "Choose",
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

                        if (!ZenithAccessibilityService.isRunning) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f))
                                    .clickable(onClick = viewModel::requestAccessibilityDisclosure)
                                    .padding(12.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AccessibilityNew,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp),
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Turn On App Timer Service",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onBackground,
                                    )
                                    Text(
                                        text = "Required so Zenith knows when a social app is open and can close it when time is up.",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }

                // Birthdays: Contact Wishes & Owner First-Unlock Celebration
                item {
                    SettingsSectionCard(
                        title = "Birthdays",
                        liquidGlassEnabled = settings.liquidGlassEnabled,
                    ) {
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
                                .clickable { showBirthdayWishTimePicker = true }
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

                        // Phone Owner's Own Birthday (First-Unlock Celebration Animation)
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
                                .clickable { showOwnerBirthdayPicker = true }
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

                // Live Badges, Now Playing & Living Glass section
                item {
                    SettingsSectionCard(
                        title = "Glass Effects, Badges & Media",
                        liquidGlassEnabled = settings.liquidGlassEnabled,
                    ) {
                        ToggleRow(
                            title = "Tilt-Reactive Liquid Glass",
                            subtitle = "Gentle glass highlight & 3D sky depth as you tilt your phone",
                            checked = settings.tiltEffectsEnabled,
                            onCheckedChange = viewModel::setTiltEffectsEnabled,
                        )
                        ToggleRow(
                            title = "Unread Notification Dots",
                            subtitle = "Subtle glowing badge dots on apps & folders with unread alerts",
                            checked = settings.showNotificationDots,
                            onCheckedChange = viewModel::setShowNotificationDots,
                        )
                        ToggleRow(
                            title = "Now Playing Glass Pill",
                            subtitle = "Floating media controller above the dock while audio is playing",
                            checked = settings.showNowPlayingPill,
                            onCheckedChange = viewModel::setShowNowPlayingPill,
                        )

                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f))
                                .clickable(onClick = viewModel::openNotificationListenerSettings)
                                .padding(12.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AccessibilityNew,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (uiState.isNotificationAccessGranted) {
                                        "Notification & Media Access Active"
                                    } else {
                                        "Enable Unread Dots & Now Playing Access"
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                )
                                Text(
                                    text = "100% on-device. Enables unread icon dots, notification previews on long-press, and Now Playing controls.",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                // Live Animated Weather Background section
                item {
                    SettingsSectionCard(
                        title = "Animated Weather Background",
                        liquidGlassEnabled = settings.liquidGlassEnabled,
                    ) {
                        Text(
                            text = "Choose Live Location to mirror real-time local skies (clouds, rain, snow, storms), or preview any scene immediately.",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            WeatherBackdropMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = settings.weatherBackdropMode == mode,
                                    onClick = {
                                        viewModel.setWeatherBackdropMode(mode)
                                        if (mode == WeatherBackdropMode.LIVE &&
                                            !uiState.weatherState.hasLocationPermission
                                        ) {
                                            onRequestLocationPermission()
                                        }
                                    },
                                    label = { Text(mode.label) },
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        ToggleRow(
                            title = "Use Fahrenheit (°F)",
                            subtitle = "Off for Celsius (°C)",
                            checked = settings.useFahrenheit,
                            onCheckedChange = viewModel::setUseFahrenheit,
                        )

                        if (settings.weatherBackdropMode == WeatherBackdropMode.LIVE) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                val statusText = when {
                                    !uiState.weatherState.hasLocationPermission -> "Location permission needed for live weather"
                                    uiState.weatherState.isLoading -> "Updating local weather…"
                                    uiState.weatherState.temperatureC != null -> {
                                        val t = uiState.weatherState.formattedTemperature(settings.useFahrenheit).orEmpty()
                                        "Live: $t · ${uiState.weatherState.condition.label}"
                                    }
                                    else -> "Ready to fetch local weather"
                                }
                                Text(
                                    text = statusText,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(
                                    onClick = {
                                        if (!uiState.weatherState.hasLocationPermission) {
                                            onRequestLocationPermission()
                                        } else {
                                            viewModel.refreshWeather(force = true)
                                        }
                                    },
                                ) {
                                    Text(
                                        if (!uiState.weatherState.hasLocationPermission) "Grant" else "Refresh"
                                    )
                                }
                            }
                        }
                    }
                }

                // App Folders & Smart Grouping section
                item {
                    SettingsSectionCard(
                        title = "App Folders (${uiState.folders.size})",
                        liquidGlassEnabled = settings.liquidGlassEnabled,
                    ) {
                        Text(
                            text = "Group apps by category (e.g., Banking, Fitness, Social). You can also long-press any app → Move to Folder.",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(10.dp))

                        if (uiState.folders.isNotEmpty()) {
                            uiState.folders.forEach { folder ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp),
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = folder.name,
                                            style = MaterialTheme.typography.bodyLarge,
                                        )
                                        Text(
                                            text = "${folder.apps.size} apps · ${if (folder.onHomePage) "Main Home" else "App Pages"}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    TextButton(onClick = { viewModel.openEditFolderApps(folder) }) {
                                        Text("Edit")
                                    }
                                    TextButton(onClick = { viewModel.deleteFolder(folder) }) {
                                        Text("Ungroup", color = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                        }

                        if (uiState.suggestedFolders.isNotEmpty()) {
                            Text(
                                text = "1-Tap Smart Suggestions",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                uiState.suggestedFolders.forEach { suggestion ->
                                    FilterChip(
                                        selected = false,
                                        onClick = {
                                            viewModel.createFolder(
                                                name = suggestion.name,
                                                appKeys = suggestion.apps.map { it.componentKey },
                                                onHomePage = true,
                                            )
                                        },
                                        label = { Text("+ ${suggestion.name} (${suggestion.apps.size})") },
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                        }

                        TextButton(onClick = { viewModel.openCreateFolderDialog(seedApp = null) }) {
                            Text("+ Create Custom Folder")
                        }
                    }
                }

                // Appearance section
                item {
                    SettingsSectionCard(
                        title = "Appearance & Home Grid",
                        liquidGlassEnabled = settings.liquidGlassEnabled,
                    ) {
                        ToggleRow(
                            title = "Multi-Page Home",
                            subtitle = "Swipe left/right to browse all remaining apps across pages",
                            checked = settings.multiPageHomeEnabled,
                            onCheckedChange = viewModel::setMultiPageHomeEnabled,
                        )

                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Home Layout",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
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
                            Text(
                                text = "Grid Columns",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(3, 4, 5).forEach { cols ->
                                    FilterChip(
                                        selected = settings.homeGridColumns == cols,
                                        onClick = { viewModel.setHomeGridColumns(cols) },
                                        label = { Text("$cols Cols") },
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "Home Screen Rows (up to ${settings.homeGridColumns * settings.homeGridRows} apps)",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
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
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "Additional Page Rows (${settings.homeGridColumns * settings.secondaryGridRows} apps / page)",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                listOf(5, 6, 7, 8, 9).forEach { rows ->
                                    FilterChip(
                                        selected = settings.secondaryGridRows == rows,
                                        onClick = { viewModel.setSecondaryGridRows(rows) },
                                        label = { Text("$rows Rows") },
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "App Name Font Size",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            com.zenith.launcher.model.AppLabelFontSize.entries.forEach { size ->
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
                                    fontSize = androidx.compose.ui.unit.TextUnit(
                                        settings.appLabelFontSize.gridLabelSp(compact = true),
                                        androidx.compose.ui.unit.TextUnitType.Sp,
                                    ),
                                    lineHeight = androidx.compose.ui.unit.TextUnit(
                                        settings.appLabelFontSize.gridLineHeightSp(compact = true),
                                        androidx.compose.ui.unit.TextUnitType.Sp,
                                    ),
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Icon sizing adjusts automatically so app names fit cleanly on Home, App Pages, Folders, and Frequently Used.",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                            modifier = Modifier.padding(vertical = 10.dp),
                        )

                        Text(
                            text = "Liquid Glass Icon Style",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            com.zenith.launcher.model.GlassIconStyle.entries.forEach { style ->
                                FilterChip(
                                    selected = settings.glassIconStyle == style,
                                    onClick = { viewModel.setGlassIconStyle(style) },
                                    label = { Text(style.label) },
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Color Theme",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            ThemeMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = settings.themeMode == mode,
                                    onClick = { viewModel.setThemeMode(mode) },
                                    label = { Text(mode.label) },
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        ToggleRow(
                            title = "Liquid Glass Surfaces",
                            subtitle = "Translucent specular glass pills, folders, and icon lenses",
                            checked = settings.liquidGlassEnabled,
                            onCheckedChange = viewModel::setLiquidGlassEnabled,
                        )

                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            ToggleRow(
                                title = "Material You Dynamic Colors",
                                subtitle = "Adapt accent palette to your wallpaper",
                                checked = settings.useDynamicColor,
                                onCheckedChange = viewModel::setUseDynamicColor,
                            )
                        }

                        ToggleRow(
                            title = "Show System Wallpaper",
                            subtitle = "Use Android wallpaper instead of animated weather background",
                            checked = settings.showWallpaper,
                            onCheckedChange = viewModel::setShowWallpaper,
                        )

                        if (settings.showWallpaper) {
                            Column(modifier = Modifier.padding(top = 4.dp, bottom = 8.dp)) {
                                Row(
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = "Wallpaper Dimming",
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                    Text(
                                        text = "${(settings.wallpaperScrimAlpha * 100).roundToInt()}%",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                                Slider(
                                    value = settings.wallpaperScrimAlpha,
                                    onValueChange = viewModel::setWallpaperScrimAlpha,
                                    valueRange = 0.15f..0.90f,
                                )
                            }
                        }

                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                            modifier = Modifier.padding(vertical = 8.dp),
                        )

                        Text(
                            text = "Home Alignment",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            HomeAlignment.entries.forEach { align ->
                                FilterChip(
                                    selected = settings.homeAlignment == align,
                                    onClick = { viewModel.setHomeAlignment(align) },
                                    label = { Text(align.label) },
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))
                        ToggleRow(
                            title = "Show Icons on Home",
                            subtitle = "Display framed glass app icons on home tiles",
                            checked = settings.showHomeIcons,
                            onCheckedChange = viewModel::setShowHomeIcons,
                        )
                        ToggleRow(
                            title = "Show Icons in App Drawer",
                            subtitle = "Display app icons beside drawer labels",
                            checked = settings.showDrawerIcons,
                            onCheckedChange = viewModel::setShowDrawerIcons,
                        )
                    }
                }

                // Clock & Widgets section
                item {
                    SettingsSectionCard(
                        title = "Clock & Home Widgets",
                        liquidGlassEnabled = settings.liquidGlassEnabled,
                    ) {
                        Text(
                            text = "Clock Style",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            ClockStyle.entries.forEach { style ->
                                FilterChip(
                                    selected = settings.clockStyle == style,
                                    onClick = { viewModel.setClockStyle(style) },
                                    label = { Text(style.label) },
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        ToggleRow(
                            title = "24-Hour Clock",
                            subtitle = "Use 24-hour time formatting",
                            checked = settings.use24HourClock,
                            onCheckedChange = viewModel::setUse24HourClock,
                        )
                        ToggleRow(
                            title = "Show Date",
                            subtitle = "Tap date on Home to open Calendar",
                            checked = settings.showDate,
                            onCheckedChange = viewModel::setShowDate,
                        )
                        ToggleRow(
                            title = "Show Battery Status",
                            subtitle = "Display compact battery percentage & charging badge",
                            checked = settings.showBatteryWidget,
                            onCheckedChange = viewModel::setShowBatteryWidget,
                        )
                        ToggleRow(
                            title = "Show Quick Notes Widget",
                            subtitle = "Keep focus tasks & scratchpad visible on Home",
                            checked = settings.showQuickNotesWidget,
                            onCheckedChange = viewModel::setShowQuickNotesWidget,
                        )
                        ToggleRow(
                            title = "Most Frequently Used Section",
                            subtitle = "Show a dedicated dock of your top-used apps across all pages",
                            checked = settings.showFrequentAppsDock,
                            onCheckedChange = viewModel::setShowFrequentAppsDock,
                        )
                    }
                }

                // Search & Drawer section
                item {
                    SettingsSectionCard(
                        title = "Search & App Drawer",
                        liquidGlassEnabled = settings.liquidGlassEnabled,
                    ) {
                        ToggleRow(
                            title = "Recent Apps & Switcher Strip",
                            subtitle = "Show recent apps and quick App Switcher shortcut in drawer",
                            checked = settings.showRecentAppsInDrawer,
                            onCheckedChange = viewModel::setShowRecentAppsInDrawer,
                        )
                        ToggleRow(
                            title = "Auto-Focus Keyboard",
                            subtitle = "Open keyboard immediately when entering the drawer",
                            checked = settings.autoOpenKeyboardInDrawer,
                            onCheckedChange = viewModel::setAutoOpenKeyboard,
                        )
                        ToggleRow(
                            title = "Auto-Launch Single Match",
                            subtitle = "Open app automatically when search narrows to 1 result",
                            checked = settings.autoLaunchSingleResult,
                            onCheckedChange = viewModel::setAutoLaunchSingleResult,
                        )
                    }
                }

                // Gestures section
                item {
                    SettingsSectionCard(
                        title = "Home Screen Gestures",
                        liquidGlassEnabled = settings.liquidGlassEnabled,
                    ) {
                        GestureRow(
                            title = "Swipe Up",
                            current = settings.swipeUpAction,
                            onClick = {
                                activeGesturePicker = GesturePickerTarget(
                                    title = "Swipe Up Gesture",
                                    current = settings.swipeUpAction,
                                    onSelect = viewModel::setSwipeUpAction,
                                )
                            },
                        )
                        GestureRow(
                            title = "Swipe Down",
                            current = settings.swipeDownAction,
                            onClick = {
                                activeGesturePicker = GesturePickerTarget(
                                    title = "Swipe Down Gesture",
                                    current = settings.swipeDownAction,
                                    onSelect = viewModel::setSwipeDownAction,
                                )
                            },
                        )
                        GestureRow(
                            title = "Swipe Left",
                            current = settings.swipeLeftAction,
                            onClick = {
                                activeGesturePicker = GesturePickerTarget(
                                    title = "Swipe Left Gesture",
                                    current = settings.swipeLeftAction,
                                    onSelect = viewModel::setSwipeLeftAction,
                                )
                            },
                        )
                        GestureRow(
                            title = "Swipe Right",
                            current = settings.swipeRightAction,
                            onClick = {
                                activeGesturePicker = GesturePickerTarget(
                                    title = "Swipe Right Gesture",
                                    current = settings.swipeRightAction,
                                    onSelect = viewModel::setSwipeRightAction,
                                )
                            },
                        )
                        GestureRow(
                            title = "Double Tap",
                            current = settings.doubleTapAction,
                            onClick = {
                                activeGesturePicker = GesturePickerTarget(
                                    title = "Double Tap Gesture",
                                    current = settings.doubleTapAction,
                                    onSelect = viewModel::setDoubleTapAction,
                                )
                            },
                        )

                        Spacer(modifier = Modifier.height(6.dp))
                        val serviceActive = ZenithAccessibilityService.isRunning
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f))
                                .clickable(onClick = viewModel::requestAccessibilityDisclosure)
                                .padding(12.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AccessibilityNew,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (serviceActive) {
                                        "Zenith Gestures Service Active"
                                    } else {
                                        "Enable App Switcher, Lock & Notification Gestures"
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                )
                                Text(
                                    text = "Accessibility permission enables App Switcher, lock screen, notification shade, and Restart menu without reading screen content.",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                // Daily Reboot Schedule section
                item {
                    SettingsSectionCard(
                        title = "Daily Reboot Schedule",
                        liquidGlassEnabled = settings.liquidGlassEnabled,
                    ) {
                        ToggleRow(
                            title = "Daily Reboot Prompt",
                            subtitle = "Trigger a daily 1-tap Restart menu reminder at your chosen time",
                            checked = settings.dailyRebootEnabled,
                            onCheckedChange = { enabled ->
                                viewModel.setDailyRebootEnabled(enabled)
                                if (enabled) onRequestNotificationPermission()
                            },
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { showRebootTimePicker = true }
                                .padding(vertical = 10.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Scheduled Time",
                                    style = MaterialTheme.typography.bodyLarge,
                                )
                                Text(
                                    text = "Repeats every day (survives reboots)",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = ScheduledRebootManager.formatScheduleTime(
                                        hour = settings.dailyRebootHour,
                                        minute = settings.dailyRebootMinute,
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

                        Spacer(modifier = Modifier.height(6.dp))
                        FilterChip(
                            selected = false,
                            onClick = viewModel::openPowerMenuNow,
                            label = { Text("Open Restart Menu Now") },
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Note: For security & Google Play compliance, stock Android blocks apps from silently rebooting your phone. At your scheduled time, Zenith sends a high-priority notification that opens Android's Restart menu in one tap.",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                // Hidden apps management
                item {
                    SettingsSectionCard(
                        title = "Hidden Apps (${uiState.hiddenApps.size})",
                        liquidGlassEnabled = settings.liquidGlassEnabled,
                    ) {
                        if (uiState.hiddenApps.isEmpty()) {
                            Text(
                                text = "No hidden apps. Long-press any app in the drawer to hide distractions.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            uiState.hiddenApps.forEach { app ->
                                ManagedAppRow(
                                    app = app,
                                    subtitle = app.packageName,
                                    actionLabel = "Unhide",
                                    actionIcon = Icons.Rounded.Visibility,
                                    onAction = { viewModel.unhideApp(app) },
                                )
                            }
                        }
                    }
                }

                // Custom renamed apps management
                if (uiState.renamedApps.isNotEmpty()) {
                    item {
                        SettingsSectionCard(
                            title = "Renamed Apps (${uiState.renamedApps.size})",
                            liquidGlassEnabled = settings.liquidGlassEnabled,
                        ) {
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
                }

                // OTA App Updates section
                item {
                    SettingsSectionCard(
                        title = "App Updates",
                        liquidGlassEnabled = settings.liquidGlassEnabled,
                    ) {
                        val statusSummary = when (updateStatus) {
                            com.zenith.launcher.data.AppUpdateStatus.Idle ->
                                "Installed: v${com.zenith.launcher.BuildConfig.VERSION_NAME} (Build ${com.zenith.launcher.BuildConfig.VERSION_CODE})"
                            com.zenith.launcher.data.AppUpdateStatus.Checking ->
                                "Checking GitHub for new Zenith releases…"
                            is com.zenith.launcher.data.AppUpdateStatus.UpToDate ->
                                "Up to date · Running v${com.zenith.launcher.BuildConfig.VERSION_NAME} (Build ${com.zenith.launcher.BuildConfig.VERSION_CODE})"
                            is com.zenith.launcher.data.AppUpdateStatus.Available ->
                                "New update available: v${updateStatus.release.versionName} (Build ${updateStatus.release.versionCode})"
                            is com.zenith.launcher.data.AppUpdateStatus.Downloading ->
                                "Downloading v${updateStatus.release.versionName}…"
                            is com.zenith.launcher.data.AppUpdateStatus.ReadyToInstall ->
                                "v${updateStatus.release.versionName} downloaded & verified · Ready to install"
                            is com.zenith.launcher.data.AppUpdateStatus.Failed ->
                                updateStatus.message
                        }

                        Text(
                            text = statusSummary,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (updateStatus is com.zenith.launcher.data.AppUpdateStatus.Available ||
                                updateStatus is com.zenith.launcher.data.AppUpdateStatus.ReadyToInstall
                            ) {
                                FontWeight.SemiBold
                            } else {
                                FontWeight.Normal
                            },
                            color = when (updateStatus) {
                                is com.zenith.launcher.data.AppUpdateStatus.Available,
                                is com.zenith.launcher.data.AppUpdateStatus.ReadyToInstall -> MaterialTheme.colorScheme.primary
                                is com.zenith.launcher.data.AppUpdateStatus.Failed -> MaterialTheme.colorScheme.error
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
                                is com.zenith.launcher.data.AppUpdateStatus.Available -> {
                                    FilterChip(
                                        selected = true,
                                        onClick = viewModel::openUpdateDialog,
                                        label = { Text("Install v${updateStatus.release.versionName}") },
                                    )
                                }
                                is com.zenith.launcher.data.AppUpdateStatus.ReadyToInstall -> {
                                    FilterChip(
                                        selected = true,
                                        onClick = viewModel::openUpdateDialog,
                                        label = { Text("Finish Installing v${updateStatus.release.versionName}") },
                                    )
                                }
                                is com.zenith.launcher.data.AppUpdateStatus.Downloading -> {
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
                                                if (updateStatus is com.zenith.launcher.data.AppUpdateStatus.Checking) {
                                                    "Checking…"
                                                } else {
                                                    "Check for Updates Now"
                                                }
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
                }

                // Backup & Restore section
                item {
                    SettingsSectionCard(
                        title = "Backup & Restore",
                        liquidGlassEnabled = settings.liquidGlassEnabled,
                    ) {
                        Text(
                            text = "Save your complete Zenith layout, folders, custom icon order, renamed apps, notes, and theme to a JSON file, or restore it anytime.",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            FilterChip(
                                selected = false,
                                onClick = onExportBackup,
                                label = { Text("Export Backup (.json)") },
                            )
                            FilterChip(
                                selected = false,
                                onClick = onImportBackup,
                                label = { Text("Restore Backup") },
                            )
                        }
                    }
                }

                // Privacy & About section
                item {
                    SettingsSectionCard(
                        title = "Privacy & About",
                        liquidGlassEnabled = settings.liquidGlassEnabled,
                    ) {
                        Text(
                            text = "Zenith Launcher v${com.zenith.launcher.BuildConfig.VERSION_NAME} · 100% on-device launcher with zero analytics, ads, or account tracking.",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        FilterChip(
                            selected = false,
                            onClick = viewModel::openPrivacyPolicy,
                            label = { Text("View Privacy Policy") },
                        )
                    }
                }

                item { Spacer(modifier = Modifier.height(24.dp)) }
            }
        }
    }

    activeGesturePicker?.let { picker ->
        com.zenith.launcher.ui.components.LiquidGlassDialog(
            title = picker.title,
            subtitle = "Choose what this gesture triggers",
            liquidGlassEnabled = settings.liquidGlassEnabled,
            onDismissRequest = { activeGesturePicker = null },
            actions = {
                com.zenith.launcher.ui.components.LiquidGlassDialogButton(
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
        com.zenith.launcher.ui.components.LiquidGlassDialog(
            title = "Daily Reboot Time",
            subtitle = "Choose when to prompt for a daily restart",
            liquidGlassEnabled = settings.liquidGlassEnabled,
            onDismissRequest = { showRebootTimePicker = false },
            actions = {
                com.zenith.launcher.ui.components.LiquidGlassDialogButton(
                    label = "Cancel",
                    onClick = { showRebootTimePicker = false },
                )
                com.zenith.launcher.ui.components.LiquidGlassDialogButton(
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
                .filter { com.zenith.launcher.util.SocialMediaTimerEngine.isDefaultSocialMediaApp(it.packageName) }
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

        com.zenith.launcher.ui.components.LiquidGlassDialog(
            title = "Monitored Social Apps",
            subtitle = "Choose which apps close after your time limit",
            liquidGlassEnabled = settings.liquidGlassEnabled,
            onDismissRequest = { showSocialAppsPicker = false },
            actions = {
                com.zenith.launcher.ui.components.LiquidGlassDialogButton(
                    label = "Auto",
                    onClick = {
                        viewModel.setSocialTimerPackages(emptySet())
                        showSocialAppsPicker = false
                    },
                )
                com.zenith.launcher.ui.components.LiquidGlassDialogButton(
                    label = "Cancel",
                    onClick = { showSocialAppsPicker = false },
                )
                com.zenith.launcher.ui.components.LiquidGlassDialogButton(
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
                com.zenith.launcher.ui.components.LiquidGlassTextField(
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
        com.zenith.launcher.ui.components.LiquidGlassDialog(
            title = "Default Birthday Wish Time",
            subtitle = "Choose when Zenith reminds you to send Birthday wishes",
            liquidGlassEnabled = settings.liquidGlassEnabled,
            onDismissRequest = { showBirthdayWishTimePicker = false },
            actions = {
                com.zenith.launcher.ui.components.LiquidGlassDialogButton(
                    label = "Cancel",
                    onClick = { showBirthdayWishTimePicker = false },
                )
                com.zenith.launcher.ui.components.LiquidGlassDialogButton(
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

@Composable
private fun ActionBannerCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    liquidGlassEnabled: Boolean = true,
    onClick: () -> Unit,
) {
    val interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    com.zenith.launcher.ui.components.LiquidGlassSurface(
        shape = RoundedCornerShape(22.dp),
        prominence = com.zenith.launcher.ui.components.LiquidGlassProminence.REGULAR,
        tint = MaterialTheme.colorScheme.primary,
        enabled = liquidGlassEnabled,
        interactive = true,
        interactionSource = interactionSource,
        contentAlignment = Alignment.CenterStart,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            ),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp),
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    liquidGlassEnabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    com.zenith.launcher.ui.components.LiquidGlassSurface(
        shape = RoundedCornerShape(22.dp),
        prominence = com.zenith.launcher.ui.components.LiquidGlassProminence.SUBTLE,
        enabled = liquidGlassEnabled,
        contentAlignment = Alignment.TopStart,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(modifier = Modifier.height(12.dp))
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
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 8.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(modifier = Modifier.height(2.dp))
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
private fun GestureRow(
    title: String,
    current: GestureAction,
    onClick: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = current.label,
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
}

@Composable
private fun ManagedAppRow(
    app: AppInfo,
    subtitle: String,
    actionLabel: String,
    actionIcon: androidx.compose.ui.graphics.vector.ImageVector,
    onAction: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = app.displayLabel,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        TextButton(onClick = onAction) {
            Icon(
                imageVector = actionIcon,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(actionLabel)
        }
    }
}
