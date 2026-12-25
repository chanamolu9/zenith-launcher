package com.zenith.launcher.ui.settings

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cake
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.zenith.launcher.BuildConfig
import com.zenith.launcher.data.AppUpdateStatus
import com.zenith.launcher.model.AppIconShape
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
import com.zenith.launcher.util.AppUpdateEngine
import com.zenith.launcher.util.BirthdayEngine
import com.zenith.launcher.util.SocialMediaTimerEngine
import kotlin.math.roundToInt

internal val ZenithBlueFill = Color(0xFF1F3E7A)
internal val ZenithBlueBorder = Color(0xFF3B82F6)
internal val ZenithBlueBright = Color(0xFF60A5FA)
internal val ZenithEmeraldFill = Color(0xFF0B2E2B)
internal val ZenithEmeraldBorder = Color(0xFF10B981)
internal val ZenithEmeraldText = Color(0xFF34D399)
internal val ZenithAmber = Color(0xFFF59E0B)

enum class SettingsSubmenu(
    val title: String,
    val keywords: String,
    val iconColor: Color,
) {
    HOME_AND_GRID(
        title = "Home & Grid",
        keywords = "home grid list columns rows font size label size clock style date dock frequent notes 24 hour alignment multi page icons smart card work profile teams outlook hydration widget",
        iconColor = Color(0xFF3B82F6),
    ),
    LOOK_GLASS_WEATHER(
        title = "Look, Glass & Weather",
        keywords = "theme amoled dark light crystal lens frosted glass liquid tilt material you wallpaper scrim fahrenheit celsius weather sky matrix rain snow storm fog frost density icon pack shape dynamic sky accent",
        iconColor = Color(0xFF0EA5E9),
    ),
    FOCUS_SOCIAL_TIMER(
        title = "Focus & Social Timer",
        keywords = "focus mode work fitness wind down schedule auto social media timer auto close limit daily cap breath pause instagram tiktok youtube reddit snapchat twitter",
        iconColor = Color(0xFF10B981),
    ),
    GESTURES_CONTROLS(
        title = "Gestures & Control Center",
        keywords = "gestures swipe up down left right double tap lock screen control center app switcher haptics accessibility",
        iconColor = Color(0xFF8B5CF6),
    ),
    NOTIFS_MEDIA_SEARCH(
        title = "Notifications & Media",
        keywords = "notifications unread dots numeric badge count preview now playing media spotlight drawer keyboard auto launch voice mic recent apps",
        iconColor = Color(0xFFEAB308),
    ),
    BIRTHDAYS(
        title = "Birthdays & Wishes",
        keywords = "birthday contacts wishes reminder celebration animation unlock sms whatsapp owner",
        iconColor = Color(0xFFEC4899),
    ),
    REPLY_ASSISTANT(
        title = "Reply & Grammar Assistant",
        keywords = "grammar spelling polish reply assistant chat context tone floating bubble overlay gemini ai api key whatsapp messages teams slack",
        iconColor = Color(0xFF6366F1),
    ),
    HYDRATION_HEALTH(
        title = "Health & Hydration",
        keywords = "water hydration drink health reminder sleep taper cutoff weight dob age activity weather workout health connect check in streak",
        iconColor = Color(0xFF06B6D4),
    ),
    APPS_FOLDERS_HIDDEN(
        title = "Apps, Vault & Folders",
        keywords = "folders smart banking fitness hidden apps unhide biometric lock vault fingerprint face renamed apps reset work profile",
        iconColor = Color(0xFFF97316),
    ),
    SYSTEM_REBOOT_BACKUP(
        title = "System, Reboot & Backup",
        keywords = "reboot restart daily schedule update ota github version backup export restore json privacy policy",
        iconColor = Color(0xFF64748B),
    ),
}

@Composable
internal fun isSettingsDark(): Boolean = MaterialTheme.colorScheme.background.luminance() < 0.45f

@Composable
internal fun SettingsGlassCard(
    modifier: Modifier = Modifier,
    sheer: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val dark = isSettingsDark()
    val bg = if (dark) {
        Color(0xFF0B1325).copy(alpha = if (sheer) 0.50f else 0.66f)
    } else {
        Color(0xFFFFFFFF).copy(alpha = if (sheer) 0.72f else 0.86f)
    }
    val border = if (dark) Color.White.copy(alpha = 0.13f) else Color.Black.copy(alpha = 0.10f)

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = bg,
        border = BorderStroke(1.dp, border),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 15.dp, vertical = 14.dp),
            content = content,
        )
    }
}

@Composable
internal fun SettingsEmeraldCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val dark = isSettingsDark()
    val bg = if (dark) ZenithEmeraldFill.copy(alpha = 0.78f) else ZenithEmeraldBorder.copy(alpha = 0.12f)
    val border = ZenithEmeraldBorder.copy(alpha = if (dark) 0.55f else 0.45f)

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = bg,
        border = BorderStroke(1.dp, border),
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 15.dp, vertical = 13.dp),
            content = content,
        )
    }
}

@Composable
internal fun SettingsMicroHeader(
    text: String,
    accent: Color? = null,
) {
    val dark = isSettingsDark()
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelSmall.copy(
            fontSize = 10.sp,
            letterSpacing = 1.05.sp,
            fontWeight = FontWeight.SemiBold,
        ),
        color = accent ?: if (dark) Color.White.copy(alpha = 0.58f) else MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
internal fun SettingsPillChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dark = isSettingsDark()
    val bg = when {
        selected -> ZenithBlueFill.copy(alpha = 0.92f)
        dark -> Color.White.copy(alpha = 0.06f)
        else -> Color.Black.copy(alpha = 0.05f)
    }
    val border = when {
        selected -> ZenithBlueBorder
        dark -> Color.White.copy(alpha = 0.13f)
        else -> Color.Black.copy(alpha = 0.12f)
    }
    val textColor = when {
        selected -> Color.White
        dark -> Color.White.copy(alpha = 0.84f)
        else -> MaterialTheme.colorScheme.onBackground
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 8.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
internal fun SettingsInlineSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val dark = isSettingsDark()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 3.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (dark) Color.White.copy(alpha = 0.95f) else MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = if (dark) Color.White.copy(alpha = 0.56f) else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = ZenithBlueBorder,
                uncheckedThumbColor = Color.White.copy(alpha = 0.9f),
                uncheckedTrackColor = if (dark) Color.White.copy(alpha = 0.16f) else Color.Black.copy(alpha = 0.16f),
            ),
        )
    }
}

@Composable
internal fun SettingsServiceStatusCard(
    title: String,
    subtitle: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    val dark = isSettingsDark()
    val fill = if (active) {
        if (dark) ZenithEmeraldFill.copy(alpha = 0.80f) else ZenithEmeraldBorder.copy(alpha = 0.12f)
    } else {
        if (dark) Color(0xFF281F0E).copy(alpha = 0.78f) else ZenithAmber.copy(alpha = 0.12f)
    }
    val border = if (active) ZenithEmeraldBorder.copy(alpha = 0.65f) else ZenithAmber.copy(alpha = 0.65f)
    val dotColor = if (active) ZenithEmeraldText else ZenithAmber

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = fill,
        border = BorderStroke(1.dp, border),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (dark) Color.White else MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (dark) Color.White.copy(alpha = 0.65f) else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(dotColor),
            )
        }
    }
}

// =========================================================================
// FRAME 6: SUBMENU — HOME & GRID
// =========================================================================
@Composable
internal fun HomeAndGridSubmenu(
    uiState: LauncherUiState,
    viewModel: LauncherViewModel,
) {
    val settings = uiState.settings

    // LAYOUT & ALIGNMENT
    SettingsGlassCard {
        SettingsMicroHeader("Layout & Alignment")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            HomeLayoutMode.entries.forEach { mode ->
                SettingsPillChip(
                    label = mode.label,
                    selected = settings.homeLayoutMode == mode,
                    onClick = { viewModel.setHomeLayoutMode(mode) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            listOf(3, 4, 5).forEach { cols ->
                SettingsPillChip(
                    label = "$cols Cols",
                    selected = settings.homeGridColumns == cols,
                    onClick = { viewModel.setHomeGridColumns(cols) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            SettingsPillChip(
                label = "Align Left",
                selected = settings.homeAlignment == HomeAlignment.START,
                onClick = { viewModel.setHomeAlignment(HomeAlignment.START) },
                modifier = Modifier.weight(1f),
            )
            SettingsPillChip(
                label = "Align Center",
                selected = settings.homeAlignment == HomeAlignment.CENTER,
                onClick = { viewModel.setHomeAlignment(HomeAlignment.CENTER) },
                modifier = Modifier.weight(1f),
            )
        }
    }

    // Highlighted Emerald Section: ROWS & LABEL FONT SIZE (synced w/ v2.4 / v2.5)
    SettingsEmeraldCard {
        SettingsMicroHeader(
            text = "Rows & Label Font Size",
            accent = ZenithEmeraldText,
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = "Home Rows",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = "${settings.homeGridColumns * settings.homeGridRows} apps/page",
                style = MaterialTheme.typography.labelSmall,
                color = ZenithBlueBright,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            (4..8).forEach { rows ->
                SettingsPillChip(
                    label = "$rows",
                    selected = settings.homeGridRows == rows,
                    onClick = { viewModel.setHomeGridRows(rows) },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = "Extra Page Rows",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = "${settings.homeGridColumns * settings.secondaryGridRows} apps/page",
                style = MaterialTheme.typography.labelSmall,
                color = ZenithBlueBright,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            (5..9).forEach { rows ->
                SettingsPillChip(
                    label = "$rows",
                    selected = settings.secondaryGridRows == rows,
                    onClick = { viewModel.setSecondaryGridRows(rows) },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        Text(
            text = "App Name Font Size · ${settings.appLabelFontSize.label}",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
        )
        val shortFontNames = mapOf(
            AppLabelFontSize.EXTRA_SMALL to "XS",
            AppLabelFontSize.SMALL to "S",
            AppLabelFontSize.MEDIUM to "M",
            AppLabelFontSize.LARGE to "L",
            AppLabelFontSize.EXTRA_LARGE to "XL",
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            AppLabelFontSize.entries.forEach { preset ->
                SettingsPillChip(
                    label = shortFontNames[preset] ?: preset.label,
                    selected = settings.appLabelFontSize == preset,
                    onClick = { viewModel.setAppLabelFontSize(preset) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }

    // 7 Direct Inline Home & Dock Switches
    SettingsGlassCard {
        SettingsMicroHeader("Home & Dock Switches")
        SettingsInlineSwitchRow(
            title = "Multi-Page Home",
            subtitle = "Swipe left/right for remaining apps",
            checked = settings.multiPageHomeEnabled,
            onCheckedChange = viewModel::setMultiPageHomeEnabled,
        )
        SettingsInlineSwitchRow(
            title = "Show Icons on Home",
            subtitle = "Display glass rims on Home tiles",
            checked = settings.showHomeIcons,
            onCheckedChange = viewModel::setShowHomeIcons,
        )
        SettingsInlineSwitchRow(
            title = "Frequent Apps Dock",
            subtitle = "Most-used apps pinned across pages",
            checked = settings.showFrequentAppsDock,
            onCheckedChange = viewModel::setShowFrequentAppsDock,
        )
        SettingsInlineSwitchRow(
            title = "Quick Notes Widget",
            subtitle = "Show checklist card on Main Home",
            checked = settings.showQuickNotesWidget,
            onCheckedChange = viewModel::setShowQuickNotesWidget,
        )
        SettingsInlineSwitchRow(
            title = "Show Date",
            subtitle = "Tap date to open Calendar",
            checked = settings.showDate,
            onCheckedChange = viewModel::setShowDate,
        )
        SettingsInlineSwitchRow(
            title = "Smart Glass Cards",
            subtitle = "Next Calendar event, earbuds battery & wellbeing",
            checked = settings.showSmartGlassCard,
            onCheckedChange = viewModel::setShowSmartGlassCard,
        )
        SettingsInlineSwitchRow(
            title = "Hydration Home Card",
            subtitle = "Compact water ring & quick-log pills on Home",
            checked = settings.showHydrationHomeCard,
            onCheckedChange = viewModel::setShowHydrationHomeCard,
        )
        SettingsInlineSwitchRow(
            title = "Work Profile Apps",
            subtitle = if (uiState.hasWorkProfileApps) {
                "Include badged work apps (Teams, Outlook, etc.)"
            } else {
                "Automatically shows work apps when a Work Profile is active"
            },
            checked = settings.showWorkProfileApps,
            onCheckedChange = viewModel::setShowWorkProfileApps,
        )
        SettingsInlineSwitchRow(
            title = "24-Hour Clock",
            subtitle = "Use 24h time format",
            checked = settings.use24HourClock,
            onCheckedChange = viewModel::setUse24HourClock,
        )
    }

    // CLOCK STYLE (1 TAP)
    SettingsGlassCard {
        SettingsMicroHeader("Clock Style (1 Tap)")
        val shortClock = mapOf(
            ClockStyle.MINIMAL to "Minimal",
            ClockStyle.BOLD_STACK to "Bold",
            ClockStyle.EDITORIAL to "Serif",
            ClockStyle.MONO to "Mono",
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            ClockStyle.entries.forEach { style ->
                SettingsPillChip(
                    label = shortClock[style] ?: style.label,
                    selected = settings.clockStyle == style,
                    onClick = { viewModel.setClockStyle(style) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

// =========================================================================
// FRAME 7 + FRAME 12: SUBMENU — LOOK, GLASS & WEATHER
// =========================================================================
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun LookGlassWeatherSubmenu(
    uiState: LauncherUiState,
    viewModel: LauncherViewModel,
    onRequestLocationPermission: () -> Unit,
) {
    val settings = uiState.settings
    var showSkyMatrix by remember { mutableStateOf(false) }

    // THEME & ICON LENS
    SettingsGlassCard(sheer = true) {
        SettingsMicroHeader("Theme & Icon Lens")
        val shortTheme = mapOf(
            ThemeMode.AMOLED to "AMOLED",
            ThemeMode.DARK to "Dark",
            ThemeMode.LIGHT to "Light",
            ThemeMode.SYSTEM to "Sys",
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            listOf(ThemeMode.AMOLED, ThemeMode.DARK, ThemeMode.LIGHT, ThemeMode.SYSTEM).forEach { mode ->
                SettingsPillChip(
                    label = shortTheme[mode] ?: mode.label,
                    selected = settings.themeMode == mode,
                    onClick = { viewModel.setThemeMode(mode) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
        val shortLens = mapOf(
            GlassIconStyle.CRYSTAL_LENS to "Crystal Lens",
            GlassIconStyle.FROSTED_GLASS to "Frosted",
            GlassIconStyle.STANDARD to "Standard",
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            GlassIconStyle.entries.forEach { style ->
                SettingsPillChip(
                    label = shortLens[style] ?: style.label,
                    selected = settings.glassIconStyle == style,
                    onClick = { viewModel.setGlassIconStyle(style) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }

    // GLASS & OPTICS SWITCHES + LIVE LIQUID GLASS STUDIO
    val isDarkLook = isSettingsDark()
    SettingsGlassCard(sheer = true) {
        SettingsMicroHeader("Liquid Glass Studio")
        SettingsInlineSwitchRow(
            title = "Liquid Glass Surfaces",
            subtitle = "Smoked backing + specular rims",
            checked = settings.liquidGlassEnabled,
            onCheckedChange = viewModel::setLiquidGlassEnabled,
        )
        SettingsInlineSwitchRow(
            title = "Dynamic Sky Accent",
            subtitle = "Harmonize accent glow with live weather sky",
            checked = settings.dynamicSkyAccent,
            onCheckedChange = viewModel::setDynamicSkyAccent,
        )
        SettingsInlineSwitchRow(
            title = "Tilt-Reactive Optics",
            subtitle = "3D highlights follow phone tilt",
            checked = settings.tiltEffectsEnabled,
            onCheckedChange = viewModel::setTiltEffectsEnabled,
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            SettingsInlineSwitchRow(
                title = "Material You Colors",
                subtitle = "Adapt accents from wallpaper",
                checked = settings.useDynamicColor,
                onCheckedChange = viewModel::setUseDynamicColor,
            )
        }
        SettingsInlineSwitchRow(
            title = "Show System Wallpaper",
            subtitle = "Off = Live animated weather sky",
            checked = settings.showWallpaper,
            onCheckedChange = viewModel::setShowWallpaper,
        )
        SettingsInlineSwitchRow(
            title = "Use Fahrenheit (°F)",
            subtitle = "Off for Celsius (°C)",
            checked = settings.useFahrenheit,
            onCheckedChange = viewModel::setUseFahrenheit,
        )

        Spacer(modifier = Modifier.height(2.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            SettingsMicroHeader("Glass Frost Density")
            Text(
                text = "${(settings.glassFrostLevel * 100).roundToInt()}%",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Slider(
            value = settings.glassFrostLevel,
            onValueChange = viewModel::setGlassFrostLevel,
            valueRange = 0.50f..1.50f,
            colors = SliderDefaults.colors(
                thumbColor = ZenithBlueBright,
                activeTrackColor = ZenithBlueBorder,
                inactiveTrackColor = if (isDarkLook) Color.White.copy(alpha = 0.16f) else Color.Black.copy(alpha = 0.14f),
            ),
            modifier = Modifier.fillMaxWidth(),
        )

        SettingsMicroHeader("Icon Corner Shape")
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            AppIconShape.entries.forEach { shape ->
                SettingsPillChip(
                    label = shape.label,
                    selected = settings.appIconShape == shape,
                    onClick = { viewModel.setAppIconShape(shape) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }

    // CUSTOM ICON PACK PICKER
    SettingsGlassCard(sheer = true) {
        SettingsMicroHeader("Icon Pack")
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            SettingsPillChip(
                label = "System Default",
                selected = settings.iconPackPackage.isBlank(),
                onClick = { viewModel.setIconPackPackage("") },
            )
            uiState.installedIconPacks.forEach { pack ->
                SettingsPillChip(
                    label = pack.label,
                    selected = settings.iconPackPackage == pack.packageName,
                    onClick = { viewModel.setIconPackPackage(pack.packageName) },
                )
            }
        }
        if (uiState.installedIconPacks.isEmpty()) {
            Text(
                text = "Install any ADW / Nova compatible icon pack from Play Store to apply it here.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    // GLASS BACKING SCRIM SLIDER
    SettingsGlassCard(sheer = true) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            SettingsMicroHeader("Glass Backing Scrim")
            Text(
                text = "${(settings.wallpaperScrimAlpha * 100).roundToInt()}%",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Slider(
            value = settings.wallpaperScrimAlpha,
            onValueChange = viewModel::setWallpaperScrimAlpha,
            valueRange = 0.15f..0.90f,
            colors = SliderDefaults.colors(
                thumbColor = ZenithBlueBright,
                activeTrackColor = ZenithBlueBorder,
                inactiveTrackColor = if (isDarkLook) Color.White.copy(alpha = 0.16f) else Color.Black.copy(alpha = 0.14f),
            ),
            modifier = Modifier.fillMaxWidth(),
        )
    }

    // WEATHER SCENE PREVIEW (1 TAP)
    SettingsGlassCard(sheer = true) {
        SettingsMicroHeader("Weather Scene Preview (1 Tap)")
        val weatherGrid = listOf(
            WeatherBackdropMode.LIVE to "Live",
            WeatherBackdropMode.CLEAR_DAY to "Clear",
            WeatherBackdropMode.CLEAR_NIGHT to "Night",
            WeatherBackdropMode.RAIN to "Rain",
            WeatherBackdropMode.SNOW to "Snow",
            WeatherBackdropMode.THUNDERSTORM to "Storm",
            WeatherBackdropMode.FOG to "Fog",
            WeatherBackdropMode.OFF to "Off",
        )
        weatherGrid.chunked(4).forEach { rowItems ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                rowItems.forEach { (mode, label) ->
                    SettingsPillChip(
                        label = label,
                        selected = settings.weatherBackdropMode == mode,
                        onClick = { viewModel.setWeatherBackdropMode(mode) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
        if (settings.weatherBackdropMode == WeatherBackdropMode.LIVE && !uiState.weatherState.hasLocationPermission) {
            SettingsPillChip(
                label = "Allow Approximate Location for Live Weather",
                selected = true,
                onClick = onRequestLocationPermission,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    // OLED CHARGING STANDBY (Preserves collaborator v2.8.0 ZenithChargingDreamService)
    val standByContext = androidx.compose.ui.platform.LocalContext.current
    SettingsGlassCard(sheer = true) {
        SettingsMicroHeader("OLED Charging StandBy")
        Text(
            text = "Burn-in-safe Always-On charging clock with battery arc, live weather, and Now Playing.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            SettingsPillChip(
                label = "Preview StandBy",
                selected = true,
                onClick = viewModel::openChargingPreview,
                modifier = Modifier.weight(1f),
            )
            SettingsPillChip(
                label = "Screen Saver Setup",
                selected = false,
                onClick = {
                    runCatching {
                        standByContext.startActivity(
                            android.content.Intent(android.provider.Settings.ACTION_DREAM_SETTINGS)
                                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }
                },
                modifier = Modifier.weight(1f),
            )
        }
    }

    // FRAME 12: LIQUID GLASS SKY MATRIX REFERENCE CARD (Expandable)
    SettingsGlassCard(sheer = true) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .clickable { showSkyMatrix = !showSkyMatrix },
        ) {
            Column(modifier = Modifier.weight(1f)) {
                SettingsMicroHeader("Glass & Sky Matrix")
                Text(
                    text = "4-tier optical scrim calibration for OLED & live weather",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = if (showSkyMatrix) "Hide" else "View",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = ZenithBlueBright,
            )
        }
        if (showSkyMatrix) {
            SkyMatrixTierRow(
                tier = "TIER 1 · CLEAR GLASS",
                pct = "16%",
                range = "0–18% scrim · Max sky shine-through",
                uses = "Home Clock, App Icons, Weather Pill, Smart Cards, Page Dots",
                accent = Color(0xFF38BDF8),
            )
            SkyMatrixTierRow(
                tier = "TIER 2 · SUBTLE GLASS",
                pct = "38%",
                range = "34–42% scrim · Crisp sky + readable labels",
                uses = "App Drawer Rows, Secondary Pages, Frequent Dock, Look/Weather",
                accent = Color(0xFF60A5FA),
            )
            SkyMatrixTierRow(
                tier = "TIER 3 · REGULAR GLASS",
                pct = "62%",
                range = "54–68% scrim · Balanced frosted depth",
                uses = "Control Center, Settings Hub, Submenus, Now Playing, Quick Notes",
                accent = Color(0xFF818CF8),
            )
            SkyMatrixTierRow(
                tier = "TIER 4 · PROMINENT GLASS",
                pct = "86%",
                range = "82–92% scrim · Max WCAG AA+ contrast",
                uses = "App Actions Sheet, Text Fields, Dialogs, Disclosures",
                accent = Color(0xFFA78BFA),
            )
        }
    }
}

@Composable
private fun SkyMatrixTierRow(
    tier: String,
    pct: String,
    range: String,
    uses: String,
    accent: Color,
) {
    val dark = isSettingsDark()
    Column(
        verticalArrangement = Arrangement.spacedBy(2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (dark) Color.White.copy(alpha = 0.05f) else Color.Black.copy(alpha = 0.04f))
            .border(1.dp, accent.copy(alpha = 0.30f), RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 9.dp),
    ) {
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = tier,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = accent,
            )
            Text(
                text = pct,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = if (dark) Color.White.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onBackground,
            )
        }
        Text(
            text = range,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            text = uses,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

// =========================================================================
// FRAME 8: SUBMENU — FOCUS & SOCIAL TIMER
// =========================================================================
@Composable
internal fun FocusSocialTimerSubmenu(
    uiState: LauncherUiState,
    viewModel: LauncherViewModel,
    onOpenAllAppsPicker: () -> Unit,
) {
    val settings = uiState.settings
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

    // ACTIVE FOCUS MODE + AUTO-SCHEDULE
    SettingsGlassCard {
        SettingsMicroHeader("Active Focus Mode")
        val shortFocus = mapOf(
            FocusMode.STANDARD to "Std",
            FocusMode.WORK to "Work",
            FocusMode.FITNESS to "Fit",
            FocusMode.WIND_DOWN to "Wind",
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            FocusMode.entries.forEach { mode ->
                SettingsPillChip(
                    label = shortFocus[mode] ?: mode.label,
                    selected = settings.activeFocusMode == mode,
                    onClick = { viewModel.setActiveFocusMode(mode) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
        val focusNote = if (settings.activeFocusMode == FocusMode.STANDARD) {
            "Showing all apps normally"
        } else {
            "${settings.activeFocusMode.description} (${uiState.focusHiddenCount} apps muted)"
        }
        Text(
            text = focusNote,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Spacer(modifier = Modifier.height(2.dp))
        SettingsInlineSwitchRow(
            title = "Auto-Schedule Focus Modes",
            subtitle = "Auto-switch Work (weekdays) & Wind-Down (nights)",
            checked = settings.autoFocusScheduleEnabled,
            onCheckedChange = viewModel::setAutoFocusScheduleEnabled,
        )
        if (settings.autoFocusScheduleEnabled) {
            val workStart = ScheduledRebootManager.formatScheduleTime(settings.workFocusStartHour, 0, settings.use24HourClock)
            val workEnd = ScheduledRebootManager.formatScheduleTime(settings.workFocusEndHour, 0, settings.use24HourClock)
            val windStart = ScheduledRebootManager.formatScheduleTime(settings.windDownStartHour, 0, settings.use24HourClock)
            val windEnd = ScheduledRebootManager.formatScheduleTime(settings.windDownEndHour, 0, settings.use24HourClock)
            Text(
                text = "Work: Mon–Fri $workStart–$workEnd · Wind-Down: $windStart–$windEnd",
                style = MaterialTheme.typography.labelSmall,
                color = ZenithBlueBright,
                fontWeight = FontWeight.SemiBold,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                SettingsPillChip(
                    label = "Work 9–5",
                    selected = settings.workFocusStartHour == 9 && settings.workFocusEndHour == 17,
                    onClick = { viewModel.setWorkFocusHours(9, 17) },
                    modifier = Modifier.weight(1f),
                )
                SettingsPillChip(
                    label = "Work 8–6",
                    selected = settings.workFocusStartHour == 8 && settings.workFocusEndHour == 18,
                    onClick = { viewModel.setWorkFocusHours(8, 18) },
                    modifier = Modifier.weight(1f),
                )
                SettingsPillChip(
                    label = "Wind 10p–7a",
                    selected = settings.windDownStartHour == 22 && settings.windDownEndHour == 7,
                    onClick = { viewModel.setWindDownHours(22, 7) },
                    modifier = Modifier.weight(1f),
                )
                SettingsPillChip(
                    label = "Wind 11p–7a",
                    selected = settings.windDownStartHour == 23 && settings.windDownEndHour == 7,
                    onClick = { viewModel.setWindDownHours(23, 7) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }

    // AUTO-CLOSE SOCIAL APPS + SESSION LIMIT + DAILY CAP + 5s BREATH PAUSE
    SettingsGlassCard {
        val todayMin = (uiState.socialDailyUsageSeconds / 60L).toInt()
        SettingsInlineSwitchRow(
            title = "Auto-Close Social Apps",
            subtitle = if (todayMin > 0) "Today: ${todayMin}m used · Warn 1m before exit" else "Warn 1 min before exiting to Home",
            checked = settings.socialTimerEnabled,
            onCheckedChange = viewModel::setSocialTimerEnabled,
        )
        SettingsMicroHeader("Per-Session Limit (1 Tap)")
        val presets = listOf(5 to "5m", 15 to "15m", 30 to "30m", 45 to "45m", 60 to "1h")
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            presets.forEach { (mins, label) ->
                SettingsPillChip(
                    label = label,
                    selected = settings.socialTimerLimitMinutes == mins,
                    onClick = { viewModel.setSocialTimerLimitMinutes(mins) },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        Spacer(modifier = Modifier.height(2.dp))
        SettingsMicroHeader("Daily Cumulative Cap")
        val capPresets = listOf(0 to "Off", 30 to "30m", 60 to "60m", 90 to "90m", 120 to "2h")
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            capPresets.forEach { (mins, label) ->
                SettingsPillChip(
                    label = label,
                    selected = settings.socialTimerDailyCapMinutes == mins,
                    onClick = { viewModel.setSocialTimerDailyCapMinutes(mins) },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        Spacer(modifier = Modifier.height(2.dp))
        SettingsInlineSwitchRow(
            title = "5s Mindful Breath Pause",
            subtitle = "Brief calm pause before opening monitored social apps",
            checked = settings.socialTimerBreathPauseEnabled,
            onCheckedChange = viewModel::setSocialTimerBreathPauseEnabled,
        )
    }

    // MONITORED APPS (INLINE SWITCHES — respects explicitlyEmpty!)
    val installedSocial = remember(uiState.visibleApps) {
        uiState.visibleApps
            .distinctBy { it.packageName }
            .filter { SocialMediaTimerEngine.isDefaultSocialMediaApp(it.packageName) }
            .sortedBy { it.displayLabel.lowercase() }
    }
    val effectiveSelected = remember(settings.socialTimerPackages, settings.socialTimerExplicitlyEmpty, installedSocial) {
        when {
            settings.socialTimerPackages.isNotEmpty() -> settings.socialTimerPackages
            settings.socialTimerExplicitlyEmpty -> emptySet()
            else -> installedSocial.map { it.packageName }.toSet()
        }
    }
    val extraCustomApps = remember(uiState.visibleApps, effectiveSelected, installedSocial) {
        val socialPkgs = installedSocial.map { it.packageName }.toSet()
        uiState.visibleApps
            .distinctBy { it.packageName }
            .filter { it.packageName in effectiveSelected && it.packageName !in socialPkgs }
    }
    val displayedApps = installedSocial + extraCustomApps

    SettingsGlassCard {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            SettingsMicroHeader("Monitored Apps (Inline Switches)")
            Text(
                text = "+ All Apps",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = ZenithBlueBright,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onOpenAllAppsPicker)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            )
        }
        if (displayedApps.isEmpty()) {
            Text(
                text = "No standard social media apps detected. Tap \"+ All Apps\" to monitor any app.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            displayedApps.forEach { app ->
                val isMonitored = app.packageName in effectiveSelected
                SettingsInlineSwitchRow(
                    title = app.displayLabel,
                    subtitle = if (SocialMediaTimerEngine.isDefaultSocialMediaApp(app.packageName)) {
                        "Auto-detected social / media app"
                    } else {
                        "Custom monitored app"
                    },
                    checked = isMonitored,
                    onCheckedChange = { enable ->
                        val next = effectiveSelected.toMutableSet()
                        if (enable) next += app.packageName else next -= app.packageName
                        viewModel.setSocialTimerPackages(next)
                    },
                )
            }
        }
    }

    // Bottom Emerald Service Status Card
    SettingsServiceStatusCard(
        title = if (accActive) "App Timer Service: Active" else "Enable App Timer Service",
        subtitle = "Reads package name only unless Reply Assistant is enabled",
        active = accActive,
        onClick = viewModel::requestAccessibilityDisclosure,
    )
}

// =========================================================================
// FRAME 9: SUBMENU — GESTURES & CONTROLS
// =========================================================================
@Composable
internal fun GesturesControlsSubmenu(
    uiState: LauncherUiState,
    viewModel: LauncherViewModel,
    onPickCustomGesture: (String, GestureAction, (GestureAction) -> Unit) -> Unit,
) {
    val settings = uiState.settings

    // SYSTEM REPLACEMENT SWITCHES
    SettingsGlassCard {
        SettingsMicroHeader("System Replacement Switches")
        SettingsInlineSwitchRow(
            title = "Zenith Control Center",
            subtitle = "Replace swipe-down on Home",
            checked = settings.controlCenterEnabled,
            onCheckedChange = viewModel::setControlCenterEnabled,
        )
        SettingsInlineSwitchRow(
            title = "Custom App Switcher",
            subtitle = "Recent cards + quick-jump dock",
            checked = settings.customAppSwitcherEnabled,
            onCheckedChange = viewModel::setCustomAppSwitcherEnabled,
        )
        SettingsInlineSwitchRow(
            title = "Gesture Haptics",
            subtitle = "Subtle tick when action arms",
            checked = settings.gestureHapticsEnabled,
            onCheckedChange = viewModel::setGestureHapticsEnabled,
        )
        SettingsInlineSwitchRow(
            title = "Double-Tap Lock Screen",
            subtitle = "Instant screen lock from Home",
            checked = settings.doubleTapAction == GestureAction.LOCK_SCREEN,
            onCheckedChange = { enable ->
                viewModel.setDoubleTapAction(
                    if (enable) GestureAction.LOCK_SCREEN else GestureAction.NONE
                )
            },
        )
    }

    // 1-TAP GESTURE ACTIONS (NO POPUP)
    SettingsGlassCard {
        SettingsMicroHeader("1-Tap Gesture Actions (No Popup)")

        InlineGestureChoiceRow(
            title = "Swipe Up",
            current = settings.swipeUpAction,
            options = listOf(
                GestureAction.APP_DRAWER to "Drawer",
                GestureAction.SEARCH to "Search",
                GestureAction.APP_SWITCHER to "Switcher",
            ),
            onSelect = viewModel::setSwipeUpAction,
            onMore = { onPickCustomGesture("Swipe Up Action", settings.swipeUpAction, viewModel::setSwipeUpAction) },
        )
        InlineGestureChoiceRow(
            title = "Swipe Down",
            current = settings.swipeDownAction,
            options = listOf(
                GestureAction.CONTROL_CENTER to "Controls",
                GestureAction.SEARCH to "Search",
                GestureAction.NOTIFICATIONS to "Notifs",
            ),
            onSelect = viewModel::setSwipeDownAction,
            onMore = { onPickCustomGesture("Swipe Down Action", settings.swipeDownAction, viewModel::setSwipeDownAction) },
        )
        InlineGestureChoiceRow(
            title = "Swipe Left",
            current = settings.swipeLeftAction,
            options = listOf(
                GestureAction.CAMERA to "Camera",
                GestureAction.QUICK_NOTES to "Notes",
                GestureAction.FOCUS_MODE to "Focus",
            ),
            onSelect = viewModel::setSwipeLeftAction,
            onMore = { onPickCustomGesture("Swipe Left Action", settings.swipeLeftAction, viewModel::setSwipeLeftAction) },
        )
        InlineGestureChoiceRow(
            title = "Swipe Right",
            current = settings.swipeRightAction,
            options = listOf(
                GestureAction.QUICK_NOTES to "Notes",
                GestureAction.CAMERA to "Camera",
                GestureAction.NONE to "Off",
            ),
            onSelect = viewModel::setSwipeRightAction,
            onMore = { onPickCustomGesture("Swipe Right Action", settings.swipeRightAction, viewModel::setSwipeRightAction) },
        )
        InlineGestureChoiceRow(
            title = "Double Tap",
            current = settings.doubleTapAction,
            options = listOf(
                GestureAction.LOCK_SCREEN to "Lock",
                GestureAction.CONTROL_CENTER to "Controls",
                GestureAction.NONE to "Off",
            ),
            onSelect = viewModel::setDoubleTapAction,
            onMore = { onPickCustomGesture("Double Tap Action", settings.doubleTapAction, viewModel::setDoubleTapAction) },
        )
    }

    val accActive = ZenithAccessibilityService.isRunning
    SettingsServiceStatusCard(
        title = if (accActive) "Accessibility Service: Active" else "Enable Accessibility Service",
        subtitle = "Global actions only · No screen content read",
        active = accActive,
        onClick = viewModel::requestAccessibilityDisclosure,
    )
}

@Composable
private fun InlineGestureChoiceRow(
    title: String,
    current: GestureAction,
    options: List<Pair<GestureAction, String>>,
    onSelect: (GestureAction) -> Unit,
    onMore: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
            )
            if (options.none { it.first == current }) {
                Text(
                    text = current.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = ZenithBlueBright,
                    modifier = Modifier.clickable(onClick = onMore),
                )
            } else {
                Text(
                    text = "More…",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.clickable(onClick = onMore),
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            options.forEach { (action, label) ->
                SettingsPillChip(
                    label = label,
                    selected = current == action,
                    onClick = { onSelect(action) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

// =========================================================================
// FRAME 10: SUBMENU — NOTIFS, MEDIA & SEARCH
// =========================================================================
@Composable
internal fun NotifsMediaSearchSubmenu(
    uiState: LauncherUiState,
    viewModel: LauncherViewModel,
) {
    val settings = uiState.settings

    SettingsGlassCard {
        SettingsMicroHeader("Notifications & Media")
        SettingsInlineSwitchRow(
            title = "Unread Notification Dots",
            subtitle = "Glowing badges on icons & folders",
            checked = settings.showNotificationDots,
            onCheckedChange = viewModel::setShowNotificationDots,
        )
        SettingsInlineSwitchRow(
            title = "Numeric Unread Count",
            subtitle = "Show exact unread number (1–99+) inside badge",
            checked = settings.showUnreadBadgeCount,
            onCheckedChange = viewModel::setShowUnreadBadgeCount,
        )
        SettingsInlineSwitchRow(
            title = "Long-Press Alert Previews",
            subtitle = "Show latest text inside app sheet",
            checked = settings.showNotificationPreviews,
            onCheckedChange = viewModel::setShowNotificationPreviews,
        )
        SettingsInlineSwitchRow(
            title = "Now Playing Glass Pill",
            subtitle = "Media controls while audio plays",
            checked = settings.showNowPlayingPill,
            onCheckedChange = viewModel::setShowNowPlayingPill,
        )
    }

    SettingsGlassCard {
        SettingsMicroHeader("Spotlight & App Drawer")
        SettingsInlineSwitchRow(
            title = "Recent Apps Strip",
            subtitle = "Show recent strip + switcher pill",
            checked = settings.showRecentAppsInDrawer,
            onCheckedChange = viewModel::setShowRecentAppsInDrawer,
        )
        SettingsInlineSwitchRow(
            title = "Show Icons in Drawer",
            subtitle = "Crisp lens icons beside names",
            checked = settings.showDrawerIcons,
            onCheckedChange = viewModel::setShowDrawerIcons,
        )
        SettingsInlineSwitchRow(
            title = "Auto-Focus Keyboard",
            subtitle = "Open keyboard when drawer opens",
            checked = settings.autoOpenKeyboardInDrawer,
            onCheckedChange = viewModel::setAutoOpenKeyboard,
        )
        SettingsInlineSwitchRow(
            title = "Auto-Launch Single Match",
            subtitle = "Open app at 1 search match",
            checked = settings.autoLaunchSingleResult,
            onCheckedChange = viewModel::setAutoLaunchSingleResult,
        )
        SettingsInlineSwitchRow(
            title = "Voice Search Mic on Dock",
            subtitle = "Speak to open apps or play media",
            checked = settings.showVoiceMicOnDock,
            onCheckedChange = viewModel::setShowVoiceMicOnDock,
        )
    }

    SettingsServiceStatusCard(
        title = if (uiState.isNotificationAccessGranted) {
            "Notification & Media Access: Active"
        } else {
            "Enable Notification & Media Access"
        },
        subtitle = "100% on-device · Zero network sharing",
        active = uiState.isNotificationAccessGranted,
        onClick = viewModel::openNotificationListenerSettings,
    )
}

// =========================================================================
// SUBMENU — BIRTHDAYS & WISHES (Preserves all v2.6.0 features in Figma style)
// =========================================================================
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun BirthdaysSubmenu(
    uiState: LauncherUiState,
    viewModel: LauncherViewModel,
    onRequestContactsPermission: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onRequestSmsPermission: () -> Unit = {},
    onPickDefaultWishTime: () -> Unit,
    onPickOwnerBirthday: () -> Unit,
) {
    val settings = uiState.settings
    val dark = isSettingsDark()
    var showAllBirthdays by remember { mutableStateOf(false) }

    SettingsGlassCard {
        SettingsMicroHeader("Contact Birthday Wishes")
        SettingsInlineSwitchRow(
            title = "Contact Birthday Reminders",
            subtitle = "Highlight birthdays on Home & schedule wishes",
            checked = settings.contactBirthdaysEnabled,
            onCheckedChange = { enabled ->
                viewModel.setContactBirthdaysEnabled(enabled)
                if (enabled) {
                    if (!uiState.hasContactsPermission) onRequestContactsPermission()
                    onRequestNotificationPermission()
                }
            },
        )
        SettingsInlineSwitchRow(
            title = "Auto-Send Birthday SMS",
            subtitle = if (uiState.hasSmsPermission) {
                "Automatically sends SMS when a contact's app is set to SMS (Auto)"
            } else {
                "Grant SMS permission below to auto-send without popups"
            },
            checked = settings.birthdayAutoSendSms,
            onCheckedChange = { enabled ->
                viewModel.setBirthdayAutoSendSms(enabled)
                if (enabled && !uiState.hasSmsPermission) {
                    onRequestSmsPermission()
                }
            },
        )

        if (uiState.birthdayMessagingApps.isNotEmpty()) {
            Spacer(modifier = Modifier.height(2.dp))
            SettingsMicroHeader("Default Messaging App")
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                uiState.birthdayMessagingApps.forEach { app ->
                    SettingsPillChip(
                        label = app.label,
                        selected = settings.birthdayDefaultChannel == app.id,
                        onClick = { viewModel.setBirthdayDefaultChannel(app.id) },
                    )
                }
            }
            Text(
                text = "You can also pick a different messaging app per contact when tapping Wish.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        if (!uiState.hasContactsPermission) {
            SettingsPillChip(
                label = "Connect Contacts (On-Device Only)",
                selected = true,
                onClick = onRequestContactsPermission,
                modifier = Modifier.fillMaxWidth(),
            )
        } else {
            if (settings.birthdayAutoSendSms && !uiState.hasSmsPermission) {
                SettingsPillChip(
                    label = "Grant SMS Permission for Auto-Send",
                    selected = true,
                    onClick = onRequestSmsPermission,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (settings.birthdayAutoSendSms && uiState.hasSmsPermission && !uiState.canScheduleExactAlarms) {
                SettingsPillChip(
                    label = "Allow Exact-Time Alarms (On-Time Send)",
                    selected = false,
                    onClick = viewModel::openExactAlarmSettings,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            val defaultTimeLabel = ScheduledRebootManager.formatScheduleTime(
                hour = settings.birthdayWishHour,
                minute = settings.birthdayWishMinute,
                use24Hour = settings.use24HourClock,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (dark) Color.White.copy(alpha = 0.05f) else Color.Black.copy(alpha = 0.04f))
                    .clickable(onClick = onPickDefaultWishTime)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (settings.birthdayAutoSendSms) "Default Auto-Send Time" else "Default Wish Reminder Time",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "${uiState.contactBirthdays.size} contacts with saved birthdays",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = defaultTimeLabel,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = ZenithBlueBright,
                )
            }

            if (uiState.contactBirthdays.isNotEmpty()) {
                Spacer(modifier = Modifier.height(2.dp))
                val visibleContacts = if (showAllBirthdays) uiState.contactBirthdays else uiState.contactBirthdays.take(6)
                visibleContacts.forEach { contact ->
                    val wishTime = ScheduledRebootManager.formatScheduleTime(
                        hour = contact.customWishHour ?: settings.birthdayWishHour,
                        minute = contact.customWishMinute ?: settings.birthdayWishMinute,
                        use24Hour = settings.use24HourClock,
                    )
                    val sentThisYear = contact.isSentInYear()
                    val effectiveChannel = (contact.preferredChannel ?: settings.birthdayDefaultChannel)
                        .ifBlank { BirthdayEngine.CHANNEL_SMS_AUTO }
                    val channelLabel = uiState.birthdayMessagingApps
                        .firstOrNull { it.id == effectiveChannel }?.label
                        ?: if (effectiveChannel == BirthdayEngine.CHANNEL_SMS_AUTO) "SMS" else "App"
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                when {
                                    contact.isToday && sentThisYear ->
                                        if (dark) ZenithEmeraldFill.copy(alpha = 0.45f) else ZenithEmeraldBorder.copy(alpha = 0.14f)
                                    contact.isToday ->
                                        if (dark) ZenithBlueFill.copy(alpha = 0.50f) else ZenithBlueBorder.copy(alpha = 0.14f)
                                    else -> if (dark) Color.White.copy(alpha = 0.05f) else Color.Black.copy(alpha = 0.04f)
                                }
                            )
                            .clickable { viewModel.openBirthdayWishDialog(contact) }
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Cake,
                            contentDescription = null,
                            tint = when {
                                sentThisYear -> ZenithEmeraldText
                                contact.isToday -> ZenithAmber
                                else -> ZenithBlueBright
                            },
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = contact.displayName,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val scheduleLabel = when {
                                effectiveChannel != BirthdayEngine.CHANNEL_SMS_AUTO -> "$channelLabel at $wishTime"
                                settings.birthdayAutoSendSms && !contact.phoneNumber.isNullOrBlank() -> "Auto-SMS at $wishTime"
                                else -> "Wish at $wishTime"
                            }
                            Text(
                                text = "${BirthdayEngine.formatMonthDay(contact.month, contact.day)} · ${
                                    when (contact.daysUntil) {
                                        0 -> "Today!"
                                        1 -> "Tomorrow"
                                        else -> "In ${contact.daysUntil} days"
                                    }
                                } · $scheduleLabel",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (sentThisYear) "Sent ✓" else "Wish",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (sentThisYear) ZenithEmeraldText else ZenithBlueBright,
                        )
                    }
                }
                if (uiState.contactBirthdays.size > 6) {
                    SettingsPillChip(
                        label = if (showAllBirthdays) "Show Fewer" else "Show All (${uiState.contactBirthdays.size})",
                        selected = false,
                        onClick = { showAllBirthdays = !showAllBirthdays },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }

    // Phone Owner First-Unlock Birthday Celebration
    SettingsEmeraldCard {
        SettingsMicroHeader("Your Birthday Celebration", accent = ZenithEmeraldText)
        val ownerDateLabel = if (settings.ownerBirthdayMonth in 1..12 && settings.ownerBirthdayDay in 1..31) {
            BirthdayEngine.formatMonthDay(settings.ownerBirthdayMonth, settings.ownerBirthdayDay)
        } else {
            "Not set"
        }
        Text(
            text = "Plays a full-screen animated Liquid Glass Birthday Celebration on your very first phone unlock at or after 12:00 AM on your birthday.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            SettingsPillChip(
                label = "Your Date: $ownerDateLabel",
                selected = settings.ownerBirthdayMonth in 1..12,
                onClick = onPickOwnerBirthday,
                modifier = Modifier.weight(1f),
            )
            SettingsPillChip(
                label = "Preview Animation",
                selected = false,
                onClick = viewModel::previewOwnerBirthdayCelebration,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

// =========================================================================
// FRAME 11 (Part 1): SUBMENU — APPS, VAULT, HIDDEN & FOLDERS
// =========================================================================
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AppsFoldersHiddenSubmenu(
    uiState: LauncherUiState,
    viewModel: LauncherViewModel,
    onAuthenticateBiometrics: (title: String, subtitle: String, onSuccess: () -> Unit) -> Unit = { _, _, ok -> ok() },
) {
    val settings = uiState.settings
    val dark = isSettingsDark()
    var vaultUnlocked by remember(settings.lockHiddenVault) { mutableStateOf(!settings.lockHiddenVault) }

    // WORK PROFILE APPS QUICK SWITCH
    SettingsGlassCard {
        SettingsMicroHeader("Work Profile Integration")
        SettingsInlineSwitchRow(
            title = "Include Work Profile Apps",
            subtitle = if (uiState.hasWorkProfileApps) {
                "Work apps (Teams, Outlook, etc.) shown with work badge"
            } else {
                "Automatically detects Android Work Profile apps when active"
            },
            checked = settings.showWorkProfileApps,
            onCheckedChange = viewModel::setShowWorkProfileApps,
        )
    }

    // BIOMETRIC APP LOCK & HIDDEN VAULT
    val lockedApps = remember(uiState.visibleApps, uiState.hiddenApps, settings.lockedAppPackages) {
        (uiState.visibleApps + uiState.hiddenApps)
            .distinctBy { it.componentKey }
            .filter { it.componentKey in settings.lockedAppPackages || it.packageName in settings.lockedAppPackages }
            .sortedBy { it.displayLabel.lowercase() }
    }
    SettingsGlassCard {
        SettingsMicroHeader("Biometric App Lock & Vault")
        SettingsInlineSwitchRow(
            title = "Lock Hidden Apps Vault",
            subtitle = "Require fingerprint, face, or PIN to reveal hidden apps",
            checked = settings.lockHiddenVault,
            onCheckedChange = viewModel::setLockHiddenVault,
        )
        if (lockedApps.isEmpty()) {
            Text(
                text = "Long-press any app on Home or in the Drawer and tap \"Biometric Lock\" to protect it.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Text(
                text = "${lockedApps.size} biometrically locked ${if (lockedApps.size == 1) "app" else "apps"}",
                style = MaterialTheme.typography.labelSmall,
                color = ZenithBlueBright,
                fontWeight = FontWeight.SemiBold,
            )
            lockedApps.forEach { app ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = ZenithBlueBright,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = app.displayLabel,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    SettingsPillChip(
                        label = "Unlock",
                        selected = false,
                        onClick = {
                            onAuthenticateBiometrics(
                                "Unlock ${app.displayLabel}",
                                "Verify your identity to remove Biometric Lock",
                            ) {
                                viewModel.toggleAppBiometricLock(app)
                            }
                        },
                    )
                }
            }
        }
    }

    // 1-TAP SMART FOLDER SUGGESTIONS
    SettingsGlassCard {
        SettingsMicroHeader("1-Tap Smart Folder Suggestions")
        if (uiState.suggestedFolders.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                uiState.suggestedFolders.forEach { suggestion ->
                    SettingsPillChip(
                        label = "+ ${suggestion.name} (${suggestion.apps.size})",
                        selected = false,
                        onClick = {
                            viewModel.createFolder(
                                name = suggestion.name,
                                appKeys = suggestion.apps.map { it.componentKey },
                                onHomePage = true,
                            )
                        },
                    )
                }
            }
        } else {
            Text(
                text = "All detected app categories are already organized.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        SettingsPillChip(
            label = "+ Create Custom Folder",
            selected = true,
            onClick = { viewModel.openCreateFolderDialog(seedApp = null) },
            modifier = Modifier.fillMaxWidth(),
        )
    }

    // EXISTING FOLDERS
    if (uiState.folders.isNotEmpty()) {
        SettingsGlassCard {
            SettingsMicroHeader("Your Folders (${uiState.folders.size})")
            uiState.folders.forEach { folder ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { viewModel.openEditFolderApps(folder) }
                        .padding(vertical = 6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CreateNewFolder,
                        contentDescription = null,
                        tint = ZenithBlueBright,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = folder.name,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "${folder.apps.size} apps · ${if (folder.onHomePage) "Main Home" else "App Pages"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }

    // HIDDEN APPS VAULT (Biometric-gated when lockHiddenVault is enabled)
    SettingsGlassCard {
        SettingsMicroHeader("Hidden Apps Vault (${uiState.hiddenApps.size})")
        if (uiState.hiddenApps.isEmpty()) {
            Text(
                text = "No hidden apps. Long-press any app to hide distractions.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else if (settings.lockHiddenVault && !vaultUnlocked) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(
                    imageVector = Icons.Rounded.LockOpen,
                    contentDescription = null,
                    tint = ZenithBlueBright,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = "${uiState.hiddenApps.size} hidden apps protected in your biometric vault.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
            }
            SettingsPillChip(
                label = "Authenticate to Reveal Vault",
                selected = true,
                onClick = {
                    onAuthenticateBiometrics(
                        "Unlock Hidden Vault",
                        "Authenticate to view or unhide private apps",
                    ) {
                        vaultUnlocked = true
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )
        } else {
            uiState.hiddenApps.forEach { app ->
                SettingsInlineSwitchRow(
                    title = app.displayLabel,
                    subtitle = "Hidden from Home & Drawer (toggle off to unhide)",
                    checked = true,
                    onCheckedChange = { stillHidden ->
                        if (!stillHidden) viewModel.unhideApp(app)
                    },
                )
            }
        }
    }

    // RENAMED APPS
    if (uiState.renamedApps.isNotEmpty()) {
        SettingsGlassCard {
            SettingsMicroHeader("Renamed Apps (${uiState.renamedApps.size})")
            uiState.renamedApps.forEach { app ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = app.displayLabel,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "Original: ${app.originalLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (dark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.07f))
                            .clickable { viewModel.renameApp(app, null) }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Restore,
                            contentDescription = "Reset name",
                            tint = ZenithBlueBright,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Reset",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = ZenithBlueBright,
                        )
                    }
                }
            }
        }
    }
}

// =========================================================================
// FRAME 11 (Part 2) + v2.7.0 OTA: SUBMENU — SYSTEM, REBOOT & BACKUP
// =========================================================================
@Composable
internal fun SystemRebootBackupSubmenu(
    uiState: LauncherUiState,
    updateStatus: AppUpdateStatus,
    viewModel: LauncherViewModel,
    onRequestNotificationPermission: () -> Unit,
    onPickCustomRebootTime: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
) {
    val settings = uiState.settings

    // DAILY REBOOT REMINDER + SCHEDULED TIME (honors 24-Hour Clock!)
    SettingsGlassCard {
        SettingsInlineSwitchRow(
            title = "Daily Reboot Reminder",
            subtitle = "1-tap notification to Restart menu",
            checked = settings.dailyRebootEnabled,
            onCheckedChange = { enabled ->
                viewModel.setDailyRebootEnabled(enabled)
                if (enabled) onRequestNotificationPermission()
            },
        )
        SettingsMicroHeader("Scheduled Time (1 Tap)")
        val is2am = settings.dailyRebootHour == 2 && settings.dailyRebootMinute == 0
        val is3am = settings.dailyRebootHour == 3 && settings.dailyRebootMinute == 0
        val is4am = settings.dailyRebootHour == 4 && settings.dailyRebootMinute == 0
        val isCustom = !is2am && !is3am && !is4am
        val customLabel = if (isCustom) {
            ScheduledRebootManager.formatScheduleTime(
                hour = settings.dailyRebootHour,
                minute = settings.dailyRebootMinute,
                use24Hour = settings.use24HourClock,
            )
        } else {
            "Custom"
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            SettingsPillChip(
                label = if (settings.use24HourClock) "02:00" else "2:00a",
                selected = is2am,
                onClick = { viewModel.setDailyRebootTime(2, 0) },
                modifier = Modifier.weight(1f),
            )
            SettingsPillChip(
                label = if (settings.use24HourClock) "03:00" else "3:00a",
                selected = is3am,
                onClick = { viewModel.setDailyRebootTime(3, 0) },
                modifier = Modifier.weight(1f),
            )
            SettingsPillChip(
                label = if (settings.use24HourClock) "04:00" else "4:00a",
                selected = is4am,
                onClick = { viewModel.setDailyRebootTime(4, 0) },
                modifier = Modifier.weight(1f),
            )
            SettingsPillChip(
                label = customLabel,
                selected = isCustom,
                onClick = onPickCustomRebootTime,
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        SettingsPillChip(
            label = "Open Restart Menu Now",
            selected = false,
            onClick = viewModel::openPowerMenuNow,
            modifier = Modifier.fillMaxWidth(),
        )
    }

    // IN-APP OTA UPDATES (v2.7.0 preserved cleanly)
    SettingsGlassCard {
        SettingsMicroHeader("App Updates (OTA)")
        val statusSummary = when (updateStatus) {
            AppUpdateStatus.Idle -> "Installed: v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})"
            AppUpdateStatus.Checking -> "Checking GitHub for new Zenith releases…"
            is AppUpdateStatus.UpToDate -> "Up to date · Running v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})"
            is AppUpdateStatus.Available -> "New update available: v${updateStatus.release.versionName}"
            is AppUpdateStatus.Downloading -> "Downloading v${updateStatus.release.versionName}…"
            is AppUpdateStatus.ReadyToInstall -> "v${updateStatus.release.versionName} verified · Ready to install"
            is AppUpdateStatus.Failed -> updateStatus.message
        }
        Text(
            text = statusSummary,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = when (updateStatus) {
                is AppUpdateStatus.Available, is AppUpdateStatus.ReadyToInstall -> ZenithEmeraldText
                is AppUpdateStatus.Failed -> MaterialTheme.colorScheme.error
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
        SettingsInlineSwitchRow(
            title = "Auto-Check for Updates",
            subtitle = "Check GitHub Releases & update feed every 12h",
            checked = settings.autoCheckUpdates,
            onCheckedChange = viewModel::setAutoCheckUpdates,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            when (updateStatus) {
                is AppUpdateStatus.Available -> {
                    SettingsPillChip(
                        label = "Install v${updateStatus.release.versionName}",
                        selected = true,
                        onClick = viewModel::openUpdateDialog,
                        modifier = Modifier.weight(1f),
                    )
                    SettingsPillChip(
                        label = "Check Again",
                        selected = false,
                        onClick = { viewModel.checkForUpdates(force = true, openDialogOnManual = true) },
                        modifier = Modifier.weight(1f),
                    )
                }
                is AppUpdateStatus.ReadyToInstall -> {
                    SettingsPillChip(
                        label = "Finish Install",
                        selected = true,
                        onClick = viewModel::openUpdateDialog,
                        modifier = Modifier.weight(1f),
                    )
                    SettingsPillChip(
                        label = "Re-download",
                        selected = false,
                        onClick = { viewModel.checkForUpdates(force = true, openDialogOnManual = true) },
                        modifier = Modifier.weight(1f),
                    )
                }
                is AppUpdateStatus.Downloading -> {
                    SettingsPillChip(
                        label = "View Progress",
                        selected = true,
                        onClick = viewModel::openUpdateDialog,
                        modifier = Modifier.weight(1f),
                    )
                    SettingsPillChip(
                        label = "GitHub Releases",
                        selected = false,
                        onClick = { viewModel.openUpdateUrl(AppUpdateEngine.GITHUB_RELEASES_URL) },
                        modifier = Modifier.weight(1f),
                    )
                }
                else -> {
                    SettingsPillChip(
                        label = if (updateStatus is AppUpdateStatus.Checking) "Checking…" else "Check Now",
                        selected = true,
                        onClick = { viewModel.checkForUpdates(force = true, openDialogOnManual = true) },
                        modifier = Modifier.weight(1f),
                    )
                    SettingsPillChip(
                        label = "GitHub Releases",
                        selected = false,
                        onClick = { viewModel.openUpdateUrl(AppUpdateEngine.GITHUB_RELEASES_URL) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }

    // BACKUP & RESTORE (.JSON)
    SettingsGlassCard {
        SettingsMicroHeader("Backup & Restore (.json)")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            SettingsPillChip(
                label = "Export Backup",
                selected = true,
                onClick = onExportBackup,
                modifier = Modifier.weight(1f),
            )
            SettingsPillChip(
                label = "Restore Backup",
                selected = false,
                onClick = onImportBackup,
                modifier = Modifier.weight(1f),
            )
        }
    }

    // Footer + Privacy Policy link
    Text(
        text = "Zenith v${BuildConfig.VERSION_NAME} · 100% on-device · Privacy Policy",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = viewModel::openPrivacyPolicy)
            .padding(vertical = 8.dp),
    )
}
