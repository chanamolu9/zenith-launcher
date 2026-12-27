package com.zenith.launcher.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.LocalDrink
import androidx.compose.material.icons.rounded.NightlightRound
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.zenith.launcher.assistant.ReplyTone
import com.zenith.launcher.assistant.SharedAssistantContext
import com.zenith.launcher.health.hydration.ActivityLevel
import com.zenith.launcher.health.hydration.BiologicalSex
import com.zenith.launcher.health.hydration.HydrationCalculator
import com.zenith.launcher.health.hydration.HydrationUnit
import com.zenith.launcher.health.hydration.LifestyleModifier
import com.zenith.launcher.service.ZenithAccessibilityService
import com.zenith.launcher.ui.LauncherUiState
import com.zenith.launcher.ui.LauncherViewModel
import com.zenith.launcher.ui.components.LiquidGlassTextField
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

// =========================================================================
// SUBMENU — CONTEXT-AWARE REPLY & GRAMMAR ASSISTANT
// =========================================================================
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ReplyAssistantSubmenu(
    uiState: LauncherUiState,
    viewModel: LauncherViewModel,
    onOpenManagedAppsPicker: () -> Unit,
) {
    val aSettings = uiState.assistantSettings
    val dark = isSettingsDark()
    val lifecycleOwner = LocalLifecycleOwner.current
    var resumeTick by remember { mutableIntStateOf(0) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) resumeTick++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val accActive = remember(resumeTick) { ZenithAccessibilityService.isRunning }
    val overlayGranted = remember(resumeTick) { viewModel.canDrawOverlays() }

    // Installed messaging & social apps detected directly from the device
    val installedChatApps = remember(uiState.visibleApps) {
        uiState.visibleApps
            .distinctBy { it.packageName }
            .filter {
                it.packageName in com.zenith.launcher.assistant.AssistantSettings.DEFAULT_MESSAGING_PACKAGES &&
                    !com.zenith.launcher.assistant.AssistantPrivacyGuard.isBankingOrAuthPackage(it.packageName)
            }
            .sortedBy { it.displayLabel.lowercase() }
    }
    val activeInstalledCount = remember(installedChatApps, aSettings.allowedPackages) {
        uiState.visibleApps
            .distinctBy { it.packageName }
            .count { it.packageName in aSettings.allowedPackages }
    }

    var apiKeyInput by remember { mutableStateOf("") }
    var modelInput by remember { mutableStateOf(aSettings.modelName) }

    // Top Live Readiness Status Card
    SettingsServiceStatusCard(
        title = when {
            !accActive -> "Action Needed: Enable Accessibility Service"
            !aSettings.enabled -> "Accessibility Active · Turn On Below"
            else -> "Ready · Active in $activeInstalledCount Selected App${if (activeInstalledCount == 1) "" else "s"}"
        },
        subtitle = when {
            !accActive -> "Share/Screenshot OCR & Notification threads already work without Accessibility (recommended on Android 17+). Tap here only if you also want the optional live floating ✦ bubble inside apps."
            !aSettings.enabled -> "Switch Enable Context-Aware Assistant ON and pick your apps below."
            else -> "Live floating ✦ bubble, Notification threads, and on-device Screenshot OCR are all ready."
        },
        active = accActive && aSettings.enabled,
        onClick = {
            if (!accActive) {
                viewModel.requestAccessibilityDisclosure()
            } else if (!aSettings.enabled) {
                viewModel.updateAssistantSettings { it.copy(enabled = true) }
            }
        },
    )

    // Master & Sub-Toggles
    SettingsGlassCard {
        SettingsMicroHeader("Smart Reply & Grammar Assistant")
        SettingsInlineSwitchRow(
            title = "Enable Context-Aware Assistant",
            subtitle = "Reads recent chat messages to polish grammar, spelling & replies",
            checked = aSettings.enabled,
            onCheckedChange = { on -> viewModel.updateAssistantSettings { it.copy(enabled = on) } },
        )
        SettingsInlineSwitchRow(
            title = "Auto-Detect Grammar & Spelling",
            subtitle = "Highlight spelling/grammar issues with an amber ✦ badge",
            checked = aSettings.autoDetectGrammar,
            onCheckedChange = { on -> viewModel.updateAssistantSettings { it.copy(autoDetectGrammar = on) } },
        )
        SettingsInlineSwitchRow(
            title = "Context-Aligned Polishing",
            subtitle = "Understand conversation flow & polish your draft sentences",
            checked = aSettings.contextAlignedPolish,
            onCheckedChange = { on -> viewModel.updateAssistantSettings { it.copy(contextAlignedPolish = on) } },
        )
        SettingsInlineSwitchRow(
            title = "Floating Bubble Overlay",
            subtitle = "Draggable ✦ trigger bubble inside selected messaging & social apps",
            checked = aSettings.floatingBubbleEnabled,
            onCheckedChange = { on -> viewModel.updateAssistantSettings { it.copy(floatingBubbleEnabled = on) } },
        )
        SettingsPillChip(
            label = "Open Polish / Draft Sheet Now",
            selected = true,
            onClick = { viewModel.openConversationAssistant(SharedAssistantContext(sourceLabel = "Quick Polish & Reply")) },
            modifier = Modifier.fillMaxWidth(),
        )
    }

    // Direct Selection of Messaging & Social Apps
    SettingsGlassCard {
        SettingsMicroHeader("Selected Messaging & Social Apps")
        Text(
            text = "Tap any installed messaging or social app below to show the floating ✦ Reply & Grammar Assistant inside it:",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (installedChatApps.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                installedChatApps.forEach { app ->
                    val isSelected = app.packageName in aSettings.allowedPackages
                    SettingsPillChip(
                        label = app.displayLabel,
                        selected = isSelected,
                        onClick = {
                            viewModel.updateAssistantSettings { cur ->
                                val nextSet = if (isSelected) {
                                    cur.allowedPackages - app.packageName
                                } else {
                                    cur.allowedPackages + app.packageName
                                }
                                cur.copy(
                                    enabled = if (!isSelected) true else cur.enabled,
                                    allowedPackages = nextSet,
                                )
                            }
                        },
                    )
                }
            }
        }
        SettingsPillChip(
            label = "Choose From All Installed Apps (${aSettings.allowedPackages.size} selected)",
            selected = false,
            onClick = onOpenManagedAppsPicker,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            text = "Privacy guarantee: Password fields, banking apps, and authentication screens are strictly blocked. Chat text is never saved to disk." +
                if (aSettings.hasApiKeyConfigured) {
                    " With your Gemini key saved, drafts and recent messages are sent to Google for rewrites."
                } else {
                    " Everything is processed on this device."
                },
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    // Tone & Context Depth
    SettingsGlassCard {
        SettingsMicroHeader("Default Tone & Context Depth")
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            ReplyTone.entries.forEach { tone ->
                SettingsPillChip(
                    label = tone.label,
                    selected = aSettings.defaultTone == tone,
                    onClick = { viewModel.updateAssistantSettings { it.copy(defaultTone = tone) } },
                )
            }
        }
        SettingsMicroHeader("US English Style")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            com.zenith.launcher.assistant.UsEnglishStyle.entries.forEach { style ->
                SettingsPillChip(
                    label = style.label,
                    selected = aSettings.usEnglishStyle == style,
                    onClick = { viewModel.updateAssistantSettings { it.copy(usEnglishStyle = style) } },
                )
            }
        }
        SettingsInlineSwitchRow(
            title = "Explain Regional Phrasing",
            subtitle = "Show a short note when a regional phrase is updated",
            checked = aSettings.showIdiomTip,
            onCheckedChange = { on -> viewModel.updateAssistantSettings { it.copy(showIdiomTip = on) } },
        )
        Spacer(modifier = Modifier.height(2.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            SettingsMicroHeader("Conversation Context Depth")
            Text(
                text = "Last ${aSettings.contextDepth} messages",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = ZenithBlueBright,
            )
        }
        Slider(
            value = aSettings.contextDepth.toFloat(),
            onValueChange = { v ->
                viewModel.updateAssistantSettings { it.copy(contextDepth = v.roundToInt().coerceIn(3, 10)) }
            },
            valueRange = 3f..10f,
            steps = 6,
            colors = SliderDefaults.colors(
                thumbColor = ZenithBlueBright,
                activeTrackColor = ZenithBlueBorder,
                inactiveTrackColor = MaterialTheme.colorScheme.onBackground.copy(alpha = if (dark) 0.16f else 0.14f),
            ),
            modifier = Modifier.fillMaxWidth(),
        )
    }

    // Optional AI Provider / Keystore-Encrypted API Key
    SettingsGlassCard {
        SettingsMicroHeader("AI Provider Configuration (Optional)")
        Text(
            text = if (aSettings.hasApiKeyConfigured) {
                "Gemini API key saved (AES-256-GCM encrypted in Android Keystore)."
            } else {
                "Running built-in Offline Grammar & Reply Engine. Add an optional Gemini API key below for cloud AI rewrites."
            },
            style = MaterialTheme.typography.labelSmall,
            color = if (aSettings.hasApiKeyConfigured) ZenithEmeraldText else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        LiquidGlassTextField(
            value = modelInput,
            onValueChange = { next ->
                modelInput = next
                viewModel.updateAssistantSettings { it.copy(modelName = next.trim().ifBlank { "gemini-2.5-flash" }) }
            },
            label = "Model ID",
            placeholder = "gemini-2.5-flash",
        )
        LiquidGlassTextField(
            value = apiKeyInput,
            onValueChange = { apiKeyInput = it },
            label = if (aSettings.hasApiKeyConfigured) "Replace API Key" else "Gemini API Key (stored in Keystore)",
            placeholder = "AIza…",
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            SettingsPillChip(
                label = "Save Key",
                selected = true,
                onClick = {
                    if (apiKeyInput.isNotBlank()) {
                        viewModel.saveAssistantApiKey(apiKeyInput)
                        apiKeyInput = ""
                    }
                },
                modifier = Modifier.weight(1f),
            )
            if (aSettings.hasApiKeyConfigured) {
                SettingsPillChip(
                    label = "Clear Key",
                    selected = false,
                    onClick = viewModel::clearAssistantApiKey,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }

    // Optional Fallback Overlay Permission
    SettingsServiceStatusCard(
        title = if (overlayGranted) "Display Over Other Apps: Active" else "Display Over Other Apps (Optional Fallback)",
        subtitle = "Accessibility overlay works automatically; granting this adds extra overlay fallback on custom ROMs",
        active = overlayGranted,
        onClick = viewModel::openOverlaySettings,
    )
}

// =========================================================================
// SUBMENU — SMART ADAPTIVE HYDRATION & SLEEP-SAFE WATER REMINDER
// =========================================================================
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun HydrationHealthSubmenu(
    uiState: LauncherUiState,
    viewModel: LauncherViewModel,
    onRequestNotificationPermission: () -> Unit,
    onRequestLocationPermission: () -> Unit,
    onPickHydrationTime: (kind: String, currentMinutes: Int) -> Unit,
) {
    val snapshot = uiState.hydrationSnapshot
    val profile = snapshot.profile
    val plan = snapshot.plan
    val dark = isSettingsDark()
    val use24h = uiState.settings.use24HourClock

    var weightInput by remember(profile.unit) {
        mutableStateOf(
            profile.weightKg?.let { kg ->
                if (profile.unit == HydrationUnit.IMPERIAL) {
                    (kg * 2.20462f).roundToInt().toString()
                } else {
                    kg.roundToInt().toString()
                }
            }.orEmpty(),
        )
    }
    var ageInput by remember {
        mutableStateOf(profile.ageOverride?.toString().orEmpty())
    }

    // Hero Emerald Breakdown & Quick Check-In Card
    SettingsEmeraldCard {
        SettingsMicroHeader("Daily Hydration Target", accent = ZenithEmeraldText)
        Text(
            text = "${HydrationCalculator.formatVolume(plan.consumedMl, profile.unit)} / ${HydrationCalculator.formatVolume(plan.breakdown.totalTargetMl, profile.unit)}",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = plan.breakdown.summaryText,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        plan.advisoryMessage?.let { advisory ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.NightlightRound,
                    contentDescription = null,
                    tint = ZenithAmber,
                    modifier = Modifier.size(15.dp),
                )
                Text(
                    text = advisory,
                    style = MaterialTheme.typography.labelSmall,
                    color = ZenithAmber,
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            SettingsPillChip(
                label = "+${HydrationCalculator.formatVolumeCompact(profile.vesselSmallMl, profile.unit)}",
                selected = false,
                onClick = { viewModel.logHydrationWater(profile.vesselSmallMl) },
                modifier = Modifier.weight(1f),
            )
            SettingsPillChip(
                label = "+${HydrationCalculator.formatVolumeCompact(profile.vesselMediumMl, profile.unit)}",
                selected = false,
                onClick = { viewModel.logHydrationWater(profile.vesselMediumMl) },
                modifier = Modifier.weight(1f),
            )
            SettingsPillChip(
                label = "Daily Check-In",
                selected = true,
                onClick = viewModel::openHydrationCheckIn,
                modifier = Modifier.weight(1.3f),
            )
        }
    }

    // Master & Context Toggles
    SettingsGlassCard {
        SettingsMicroHeader("Adaptive Reminders & Modifiers")
        SettingsInlineSwitchRow(
            title = "Enable Smart Hydration",
            subtitle = "Front-loaded pacing with sleep-safe evening tapering",
            checked = profile.enabled,
            onCheckedChange = { enabled ->
                viewModel.updateHydrationProfile { it.copy(enabled = enabled) }
                if (enabled) onRequestNotificationPermission()
            },
        )
        SettingsInlineSwitchRow(
            title = "Show Home Hydration Card",
            subtitle = "Progress ring + quick-log buttons on Home screen",
            checked = uiState.settings.showHydrationHomeCard,
            onCheckedChange = viewModel::setShowHydrationHomeCard,
        )
        SettingsInlineSwitchRow(
            title = "Weather Auto-Adjustment",
            subtitle = "Adds +250–750 mL on warm or hot/humid days",
            checked = profile.weatherAutoAdjust,
            onCheckedChange = { enabled ->
                viewModel.updateHydrationProfile { it.copy(weatherAutoAdjust = enabled) }
                if (enabled && !uiState.weatherState.hasLocationPermission) {
                    onRequestLocationPermission()
                }
            },
        )
        SettingsInlineSwitchRow(
            title = "Health Connect Sync",
            subtitle = if (snapshot.healthConnectAvailable) {
                "Read daily workouts & sleep from Android Health Connect"
            } else {
                "Health Connect not installed — uses your baseline activity level"
            },
            checked = profile.healthConnectSyncEnabled,
            onCheckedChange = { enabled ->
                viewModel.updateHydrationProfile { it.copy(healthConnectSyncEnabled = enabled) }
            },
        )

        Spacer(modifier = Modifier.height(2.dp))
        SettingsMicroHeader("Today's Lifestyle Modifiers")
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            LifestyleModifier.entries.forEach { mod ->
                SettingsPillChip(
                    label = "${mod.label} (+${HydrationCalculator.formatVolumeCompact(mod.bonusMl, profile.unit)})",
                    selected = mod in profile.activeModifiers,
                    onClick = { viewModel.toggleHydrationModifier(mod) },
                )
            }
        }
    }

    // Biometric Profile & Units
    SettingsGlassCard {
        SettingsMicroHeader("Biometric Profile & Units")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            HydrationUnit.entries.forEach { unit ->
                SettingsPillChip(
                    label = unit.label,
                    selected = profile.unit == unit,
                    onClick = { viewModel.updateHydrationProfile { it.copy(unit = unit) } },
                    modifier = Modifier.weight(1f),
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Box(modifier = Modifier.weight(1f)) {
                LiquidGlassTextField(
                    value = weightInput,
                    onValueChange = { raw ->
                        val cleaned = raw.filter { it.isDigit() || it == '.' }.take(5)
                        weightInput = cleaned
                        val parsed = cleaned.toFloatOrNull()
                        val kg = parsed?.let {
                            if (profile.unit == HydrationUnit.IMPERIAL) it / 2.20462f else it
                        }
                        viewModel.updateHydrationProfile { it.copy(weightKg = kg?.coerceIn(25f, 250f)) }
                    },
                    label = if (profile.unit == HydrationUnit.IMPERIAL) "Weight (lbs)" else "Weight (kg)",
                    placeholder = if (profile.unit == HydrationUnit.IMPERIAL) "155" else "70",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
            }
            Box(modifier = Modifier.weight(1f)) {
                LiquidGlassTextField(
                    value = ageInput,
                    onValueChange = { raw ->
                        val cleaned = raw.filter { it.isDigit() }.take(3)
                        ageInput = cleaned
                        val parsed = cleaned.toIntOrNull()?.coerceIn(10, 110)
                        viewModel.updateHydrationProfile { it.copy(ageOverride = parsed) }
                    },
                    label = "Age ${plan.effectiveAgeYears?.let { "(calc: $it)" } ?: "(optional)"}",
                    placeholder = plan.effectiveAgeYears?.toString() ?: "30",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
            }
        }

        SettingsMicroHeader("Biological Sex (Optional Baseline)")
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            BiologicalSex.entries.forEach { sex ->
                SettingsPillChip(
                    label = when (sex) {
                        BiologicalSex.UNSPECIFIED -> "Neutral"
                        BiologicalSex.FEMALE -> "Female"
                        BiologicalSex.MALE -> "Male"
                    },
                    selected = profile.sex == sex,
                    onClick = { viewModel.updateHydrationProfile { it.copy(sex = sex) } },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        SettingsMicroHeader("Activity Level")
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            ActivityLevel.entries.forEach { level ->
                SettingsPillChip(
                    label = level.label,
                    selected = profile.activityLevel == level,
                    onClick = { viewModel.updateHydrationProfile { it.copy(activityLevel = level) } },
                )
            }
        }
    }

    // Sleep-Safe Schedule & First Daily Reminder
    SettingsGlassCard {
        SettingsMicroHeader("First Daily Reminder & Sleep-Safe Schedule")
        SettingsPillChip(
            label = "First Daily Reminder: ${HydrationCalculator.formatMinuteOfDay(profile.firstReminderMinutes, use24h)}",
            selected = true,
            onClick = { onPickHydrationTime("first_reminder", profile.firstReminderMinutes) },
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            text = "Sends an audible check-in asking how much water you've already had today (with inline reply + \"0 / None yet\"), then paces remaining reminders until sleep cutoff.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            SettingsPillChip(
                label = "Wake: ${HydrationCalculator.formatMinuteOfDay(profile.wakeMinutes, use24h)}",
                selected = false,
                onClick = { onPickHydrationTime("wake", profile.wakeMinutes) },
                modifier = Modifier.weight(1f),
            )
            SettingsPillChip(
                label = "Bed: ${HydrationCalculator.formatMinuteOfDay(profile.bedtimeMinutes, use24h)}",
                selected = false,
                onClick = { onPickHydrationTime("bedtime", profile.bedtimeMinutes) },
                modifier = Modifier.weight(1f),
            )
        }
        SettingsPillChip(
            label = "Midday Check-In: ${HydrationCalculator.formatMinuteOfDay(profile.checkInMinutes, use24h)}",
            selected = false,
            onClick = { onPickHydrationTime("checkin", profile.checkInMinutes) },
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            text = "Evening Taper Cutoff: ${profile.bedtimeCutoffMinutes} min before bed (${HydrationCalculator.formatMinuteOfDay(plan.bedtimeCutoffMin, use24h)})",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            listOf(90 to "90m", 120 to "2h", 150 to "2.5h").forEach { (mins, label) ->
                SettingsPillChip(
                    label = label,
                    selected = profile.bedtimeCutoffMinutes == mins,
                    onClick = { viewModel.updateHydrationProfile { it.copy(bedtimeCutoffMinutes = mins) } },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        Spacer(modifier = Modifier.height(2.dp))
        SettingsMicroHeader("Quick-Log Vessel Sizes")
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            listOf(200 to "200mL", 250 to "250mL", 300 to "300mL").forEach { (ml, lbl) ->
                SettingsPillChip(
                    label = "Small: $lbl",
                    selected = profile.vesselSmallMl == ml,
                    onClick = { viewModel.updateHydrationProfile { it.copy(vesselSmallMl = ml) } },
                    modifier = Modifier.weight(1f),
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            listOf(400 to "400mL", 500 to "500mL", 750 to "750mL").forEach { (ml, lbl) ->
                SettingsPillChip(
                    label = "Bottle: $lbl",
                    selected = profile.vesselMediumMl == ml,
                    onClick = { viewModel.updateHydrationProfile { it.copy(vesselMediumMl = ml) } },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }

    // Today's Upcoming Interval Schedule (with Done / Skip controls)
    if (plan.slots.isNotEmpty() && plan.remainingMl > 0) {
        SettingsGlassCard {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                SettingsMicroHeader("Today's Remaining Intervals")
                if (snapshot.skippedCountToday > 0) {
                    Text(
                        text = "${snapshot.skippedCountToday} skipped · safely paced",
                        style = MaterialTheme.typography.labelSmall,
                        color = ZenithAmber,
                    )
                }
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                plan.slots.take(6).forEachIndexed { idx, slot ->
                    val timeLabel = HydrationCalculator.formatMinuteOfDay(slot.minuteOfDay, use24h)
                    val volLabel = HydrationCalculator.formatVolumeCompact(slot.suggestedMl, profile.unit)
                    SettingsPillChip(
                        label = "$timeLabel · $volLabel",
                        selected = idx == 0,
                        onClick = { if (idx == 0) viewModel.logHydrationWater(slot.suggestedMl) },
                    )
                }
            }
            plan.slots.firstOrNull()?.let { nextSlot ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    SettingsPillChip(
                        label = "Done (${HydrationCalculator.formatVolumeCompact(nextSlot.suggestedMl, profile.unit)})",
                        selected = true,
                        onClick = { viewModel.logHydrationWater(nextSlot.suggestedMl) },
                        modifier = Modifier.weight(1f),
                    )
                    SettingsPillChip(
                        label = "Skip & Recalculate",
                        selected = false,
                        onClick = { viewModel.skipNextHydrationSlot() },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }

    // Today's Timeline & 7-Day Consistency Streak
    SettingsGlassCard {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            SettingsMicroHeader("Hydration Insights & Timeline")
            Text(
                text = "${snapshot.streakDays}-day streak",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = ZenithEmeraldText,
            )
        }
        snapshot.correlationInsight?.let { note ->
            Text(
                text = note,
                style = MaterialTheme.typography.labelSmall,
                color = ZenithBlueBright,
            )
        }

        // 7-day bar strip
        if (snapshot.recentHistory.isNotEmpty()) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.Bottom,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .padding(top = 6.dp),
            ) {
                snapshot.recentHistory.forEach { day ->
                    val frac = if (day.targetMl > 0) {
                        (day.consumedMl.toFloat() / day.targetMl.toFloat()).coerceIn(0.08f, 1f)
                    } else {
                        0.08f
                    }
                    val met = day.consumedMl >= (day.targetMl * 0.8f)
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Bottom,
                        modifier = Modifier.weight(1f),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.65f)
                                .height((44f * frac).dp)
                                .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                                .background(
                                    if (met) ZenithEmeraldBorder else ZenithBlueBorder.copy(alpha = 0.55f),
                                ),
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = day.dateKey.takeLast(2),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        // Today's drinks list
        val timeFmt = remember(use24h) {
            SimpleDateFormat(if (use24h) "HH:mm" else "h:mm a", Locale.getDefault())
        }
        if (snapshot.todayLogs.isEmpty()) {
            Text(
                text = "No drinks logged yet today. Tap +${HydrationCalculator.formatVolumeCompact(profile.vesselSmallMl, profile.unit)} above to start.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            snapshot.todayLogs.sortedByDescending { it.timestampMillis }.take(8).forEach { entry ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.onBackground.copy(alpha = if (dark) 0.05f else 0.04f))
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LocalDrink,
                        contentDescription = null,
                        tint = Color(0xFF38BDF8),
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = HydrationCalculator.formatVolume(entry.amountMl, profile.unit),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = timeFmt.format(Date(entry.timestampMillis)),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { viewModel.removeHydrationLog(entry.id) },
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Remove drink",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }

        Text(
            text = "All hydration data is stored 100% locally on your device and works completely offline.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
