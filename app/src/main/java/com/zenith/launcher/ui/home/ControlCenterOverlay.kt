package com.zenith.launcher.ui.home

import android.app.Activity
import android.app.NotificationManager
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AirplanemodeActive
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenith.launcher.model.FocusMode
import com.zenith.launcher.service.ActiveNotificationItem
import com.zenith.launcher.service.MediaPlaybackState
import com.zenith.launcher.ui.LauncherUiState
import com.zenith.launcher.ui.components.LiquidGlassProminence
import com.zenith.launcher.ui.components.LiquidGlassSurface
import com.zenith.launcher.ui.components.springPressScale
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val AccentBlueFill = Color(0xFF1F3E7A)
private val AccentBlueBorder = Color(0xFF3B82F6)
private val AccentTealFill = Color(0xFF0E4744)
private val AccentTealBorder = Color(0xFF10B981)
private val BrightnessAmber = Color(0xFFF59E0B)
private val VolumeSky = Color(0xFF60A5FA)
private val CrimsonFill = Color(0xFF2B141A)
private val CrimsonText = Color(0xFFEF4444)

/**
 * Custom Liquid Glass Control Center Overlay matching Figma Frame 2:
 * - Translucent smoked glass scrim (Tier 3 Regular Glass) so live animated weather shines through
 * - Segmented `Controls` / `Notifs (N)` header toggle
 * - 2×2 Connectivity cards (Wi-Fi, Bluetooth, Mobile Data, Airplane) with 1-tap Settings Panel fallback
 * - Real Brightness (Amber) & Media Volume (Sky Blue) sliders
 * - Live Now Playing card
 * - 1-tap Focus Mode switcher
 * - 4×2 Quick Actions grid (Torch, DND, Rotate, Hotspot, Timer, Restart, Lock, Settings)
 */
@Composable
fun ControlCenterOverlay(
    uiState: LauncherUiState,
    onSelectFocusMode: (FocusMode) -> Unit,
    onToggleSocialTimer: (Boolean) -> Unit,
    onOpenMediaApp: () -> Unit,
    onMediaPrevious: () -> Unit,
    onMediaPlayPause: () -> Unit,
    onMediaNext: () -> Unit,
    onRestartClick: () -> Unit,
    onLockClick: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenNotificationAccess: () -> Unit,
    onLaunchPackage: (String) -> Unit,
    onDismissNotification: (String) -> Unit,
    onClearAllNotifications: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val glassEnabled = uiState.settings.liquidGlassEnabled
    var activeTab by remember { mutableIntStateOf(0) } // 0 = Controls, 1 = Notifs
    var refreshTick by remember { mutableIntStateOf(0) }

    val connectivity = remember(refreshTick) { readConnectivitySnapshot(context) }

    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager }
    val maxMusicVol = remember { (audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC) ?: 15).coerceAtLeast(1) }
    var volumeFraction by remember(refreshTick) {
        val current = audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: (maxMusicVol / 2)
        mutableFloatStateOf((current.toFloat() / maxMusicVol.toFloat()).coerceIn(0f, 1f))
    }

    var brightnessFraction by remember(refreshTick) {
        val initial = runCatching {
            val sys = Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 180)
            (sys / 255f).coerceIn(0.05f, 1f)
        }.getOrDefault(0.72f)
        mutableFloatStateOf(initial)
    }

    var torchOn by remember { mutableStateOf(false) }
    androidx.compose.runtime.DisposableEffect(context) {
        val cm = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
        val callback = object : CameraManager.TorchCallback() {
            override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
                torchOn = enabled
            }
        }
        runCatching { cm?.registerTorchCallback(callback, null) }
        onDispose {
            runCatching { cm?.unregisterTorchCallback(callback) }
        }
    }
    var dndOn by remember(refreshTick) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        val active = nm?.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL
        mutableStateOf(active)
    }
    var autoRotateOn by remember(refreshTick) {
        val rot = runCatching {
            Settings.System.getInt(context.contentResolver, Settings.System.ACCELEROMETER_ROTATION, 0) == 1
        }.getOrDefault(false)
        mutableStateOf(rot)
    }

    val notifCount = uiState.activeNotifications.size

    Surface(
        color = Color(0xFF060C1A).copy(alpha = 0.62f),
        contentColor = MaterialTheme.colorScheme.onBackground,
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                var dragY = 0f
                detectVerticalDragGestures(
                    onDragStart = { dragY = 0f },
                    onVerticalDrag = { _, delta -> dragY += delta },
                    onDragEnd = {
                        if (dragY < -110f) onDismiss()
                    },
                )
            },
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 10.dp),
        ) {
            // Header: Control Center + segmented Controls / Notifs (N) toggle
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
            ) {
                Text(
                    text = "Control Center",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.3).sp,
                    ),
                    color = Color.White,
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color(0xFF0C1528).copy(alpha = 0.78f))
                        .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(999.dp))
                        .padding(3.dp),
                ) {
                    SegmentedHeaderChip(
                        label = "Controls",
                        selected = activeTab == 0,
                        onClick = { activeTab = 0 },
                    )
                    SegmentedHeaderChip(
                        label = if (notifCount > 0) "Notifs ($notifCount)" else "Notifs",
                        selected = activeTab == 1,
                        onClick = { activeTab = 1 },
                    )
                }
            }

            if (activeTab == 0) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                ) {
                    // 2x2 Connectivity Tiles
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        ConnectivityCard(
                            title = "Wi-Fi",
                            subtitle = connectivity.wifiLabel,
                            icon = Icons.Rounded.Wifi,
                            active = connectivity.wifiConnected,
                            activeFill = AccentBlueFill,
                            activeBorder = AccentBlueBorder,
                            onClick = {
                                openWifiPanel(context)
                                refreshTick++
                            },
                            modifier = Modifier.weight(1f),
                        )
                        ConnectivityCard(
                            title = "Bluetooth",
                            subtitle = connectivity.bluetoothLabel,
                            icon = Icons.Rounded.Bluetooth,
                            active = connectivity.bluetoothOn,
                            activeFill = AccentBlueFill,
                            activeBorder = AccentBlueBorder,
                            onClick = {
                                openSystemSettings(context, Settings.ACTION_BLUETOOTH_SETTINGS)
                                refreshTick++
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        ConnectivityCard(
                            title = "Mobile Data",
                            subtitle = connectivity.cellularLabel,
                            icon = Icons.Rounded.SignalCellularAlt,
                            active = connectivity.cellularConnected,
                            activeFill = AccentTealFill,
                            activeBorder = AccentTealBorder,
                            onClick = {
                                openInternetPanel(context)
                                refreshTick++
                            },
                            modifier = Modifier.weight(1f),
                        )
                        ConnectivityCard(
                            title = "Airplane",
                            subtitle = if (connectivity.airplaneOn) "On" else "Off",
                            icon = Icons.Rounded.AirplanemodeActive,
                            active = connectivity.airplaneOn,
                            activeFill = AccentBlueFill,
                            activeBorder = AccentBlueBorder,
                            onClick = {
                                openSystemSettings(context, Settings.ACTION_AIRPLANE_MODE_SETTINGS)
                                refreshTick++
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }

                    // Brightness (Amber) & Media Volume (Sky Blue) Sliders Card
                    LiquidGlassSurface(
                        shape = RoundedCornerShape(22.dp),
                        prominence = LiquidGlassProminence.REGULAR,
                        enabled = glassEnabled,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                        ) {
                            ControlSliderRow(
                                icon = Icons.Rounded.WbSunny,
                                label = "Brightness",
                                value = brightnessFraction,
                                activeColor = BrightnessAmber,
                                onValueChange = { next ->
                                    brightnessFraction = next
                                    applyBrightness(context, next)
                                },
                            )
                            ControlSliderRow(
                                icon = Icons.AutoMirrored.Rounded.VolumeUp,
                                label = "Media Volume",
                                value = volumeFraction,
                                activeColor = VolumeSky,
                                onValueChange = { next ->
                                    volumeFraction = next
                                    val target = (next * maxMusicVol).toInt().coerceIn(0, maxMusicVol)
                                    runCatching {
                                        audioManager?.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
                                    }
                                },
                            )
                        }
                    }

                    // Now Playing Glass Card
                    ControlCenterMediaCard(
                        media = uiState.nowPlaying,
                        glassEnabled = glassEnabled,
                        onOpenApp = onOpenMediaApp,
                        onPrevious = onMediaPrevious,
                        onTogglePlayPause = onMediaPlayPause,
                        onNext = onMediaNext,
                    )

                    // FOCUS MODE · 1-TAP SWITCH
                    LiquidGlassSurface(
                        shape = RoundedCornerShape(22.dp),
                        prominence = LiquidGlassProminence.REGULAR,
                        enabled = glassEnabled,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                        ) {
                            Text(
                                text = "FOCUS MODE · 1-TAP SWITCH",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    letterSpacing = 1.0.sp,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = Color.White.copy(alpha = 0.65f),
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                val shortLabels = mapOf(
                                    FocusMode.STANDARD to "Standard",
                                    FocusMode.WORK to "Work",
                                    FocusMode.FITNESS to "Fitness",
                                    FocusMode.WIND_DOWN to "Wind",
                                )
                                FocusMode.entries.forEach { mode ->
                                    val selected = uiState.settings.activeFocusMode == mode
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(
                                                if (selected) AccentBlueFill.copy(alpha = 0.92f)
                                                else Color.White.copy(alpha = 0.07f)
                                            )
                                            .border(
                                                width = 1.dp,
                                                color = if (selected) AccentBlueBorder else Color.White.copy(alpha = 0.12f),
                                                shape = RoundedCornerShape(999.dp),
                                            )
                                            .clickable { onSelectFocusMode(mode) }
                                            .padding(vertical = 8.dp),
                                    ) {
                                        Text(
                                            text = shortLabels[mode] ?: mode.label,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                            color = if (selected) Color.White else Color.White.copy(alpha = 0.78f),
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 4x2 Quick Actions Grid (Torch, DND, Rotate, Hotspot, Timer, Restart, Lock, Settings)
                    LiquidGlassSurface(
                        shape = RoundedCornerShape(22.dp),
                        prominence = LiquidGlassProminence.REGULAR,
                        enabled = glassEnabled,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                QuickActionTile(
                                    label = "Torch",
                                    icon = Icons.Rounded.FlashlightOn,
                                    active = torchOn,
                                    onClick = {
                                        val toggled = toggleFlashlight(context, !torchOn)
                                        if (toggled) torchOn = !torchOn
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                                QuickActionTile(
                                    label = "DND",
                                    icon = Icons.Rounded.DoNotDisturbOn,
                                    active = dndOn,
                                    onClick = {
                                        dndOn = toggleDndOrOpenSettings(context, !dndOn)
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                                QuickActionTile(
                                    label = "Rotate",
                                    icon = Icons.Rounded.ScreenRotation,
                                    active = autoRotateOn,
                                    onClick = {
                                        autoRotateOn = toggleAutoRotateOrOpenSettings(context, !autoRotateOn)
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                                QuickActionTile(
                                    label = "Hotspot",
                                    icon = Icons.Rounded.WifiTethering,
                                    active = false,
                                    onClick = {
                                        openSystemSettings(context, Settings.ACTION_WIRELESS_SETTINGS)
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                            }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                val timerLabel = if (uiState.settings.socialTimerEnabled) {
                                    "Timer ${uiState.settings.socialTimerLimitMinutes}m"
                                } else {
                                    "Timer"
                                }
                                QuickActionTile(
                                    label = timerLabel,
                                    icon = Icons.Rounded.Timer,
                                    active = uiState.settings.socialTimerEnabled,
                                    onClick = { onToggleSocialTimer(!uiState.settings.socialTimerEnabled) },
                                    modifier = Modifier.weight(1f),
                                )
                                QuickActionTile(
                                    label = "Restart",
                                    icon = Icons.Rounded.PowerSettingsNew,
                                    active = false,
                                    onClick = {
                                        onDismiss()
                                        onRestartClick()
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                                QuickActionTile(
                                    label = "Lock",
                                    icon = Icons.Rounded.Lock,
                                    active = false,
                                    onClick = {
                                        onDismiss()
                                        onLockClick()
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                                QuickActionTile(
                                    label = "Settings",
                                    icon = Icons.Rounded.Settings,
                                    active = false,
                                    onClick = onOpenSettings,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }

                    Text(
                        text = "Note: Real Wi-Fi / BT toggles open Android's native 1-tap Settings Panels on stock Android.",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.52f),
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 2.dp),
                    )
                }
            } else {
                // Live Notifications Tab
                ControlCenterNotificationsTab(
                    notifications = uiState.activeNotifications,
                    isGranted = uiState.isNotificationAccessGranted,
                    glassEnabled = glassEnabled,
                    onGrantAccess = onOpenNotificationAccess,
                    onOpenPackage = onLaunchPackage,
                    onDismissOne = onDismissNotification,
                    onClearAll = onClearAllNotifications,
                    modifier = Modifier.weight(1f),
                )
            }

            // Bottom close / swipe-up indicator
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onDismiss)
                    .padding(top = 8.dp, bottom = 2.dp),
            ) {
                Box(
                    modifier = Modifier
                        .width(42.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color.White.copy(alpha = 0.35f)),
                )
            }
        }
    }
}

@Composable
private fun SegmentedHeaderChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (selected) AccentBlueFill.copy(alpha = 0.95f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = if (selected) Color.White else Color.White.copy(alpha = 0.68f),
        )
    }
}

@Composable
private fun ConnectivityCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    active: Boolean,
    activeFill: Color,
    activeBorder: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val bg = if (active) activeFill.copy(alpha = 0.85f) else Color(0xFF0E172A).copy(alpha = 0.72f)
    val borderColor = if (active) activeBorder.copy(alpha = 0.80f) else Color.White.copy(alpha = 0.13f)

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = bg,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .springPressScale(interactionSource, pressedScale = 0.96f)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            ),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 12.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    maxLines = 1,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (active) Color.White.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.54f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = if (active) Color.White else Color.White.copy(alpha = 0.56f),
                modifier = Modifier.size(19.dp),
            )
        }
    }
}

@Composable
private fun ControlSliderRow(
    icon: ImageVector,
    label: String,
    value: Float,
    activeColor: Color,
    onValueChange: (Float) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = activeColor,
                    modifier = Modifier.size(15.dp),
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White.copy(alpha = 0.92f),
                )
            }
            Text(
                text = "${(value * 100).toInt()}%",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = Color.White.copy(alpha = 0.85f),
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            colors = SliderDefaults.colors(
                thumbColor = activeColor,
                activeTrackColor = activeColor,
                inactiveTrackColor = Color.White.copy(alpha = 0.14f),
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(30.dp),
        )
    }
}

@Composable
private fun ControlCenterMediaCard(
    media: MediaPlaybackState?,
    glassEnabled: Boolean,
    onOpenApp: () -> Unit,
    onPrevious: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
) {
    LiquidGlassSurface(
        shape = RoundedCornerShape(20.dp),
        prominence = LiquidGlassProminence.REGULAR,
        enabled = glassEnabled,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = media != null, onClick = onOpenApp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 13.dp, vertical = 11.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (media != null) Color(0xFF1DB954) else Color.White.copy(alpha = 0.10f)),
            ) {
                Icon(
                    imageVector = Icons.Rounded.MusicNote,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(22.dp),
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = media?.title?.ifBlank { "Now Playing" } ?: "Nothing Playing",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = media?.artist?.ifBlank { "Tap controls to resume" } ?: "Play audio to control here",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.62f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                MediaMiniBtn(Icons.Rounded.SkipPrevious, "Previous", onPrevious)
                MediaMiniBtn(
                    if (media?.isPlaying == true) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    "Play/Pause",
                    onTogglePlayPause,
                )
                MediaMiniBtn(Icons.Rounded.SkipNext, "Next", onNext)
            }
        }
    }
}

@Composable
private fun MediaMiniBtn(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.09f))
            .clickable(onClick = onClick),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = Color.White,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun QuickActionTile(
    label: String,
    icon: ImageVector,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (active) AccentBlueFill.copy(alpha = 0.88f) else Color.White.copy(alpha = 0.06f),
        border = BorderStroke(
            1.dp,
            if (active) AccentBlueBorder.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.12f),
        ),
        modifier = modifier
            .height(64.dp)
            .springPressScale(interactionSource, pressedScale = 0.94f)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            ),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(4.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) Color(0xFF93C5FD) else Color.White.copy(alpha = 0.78f),
                modifier = Modifier.size(19.dp),
            )
            Spacer(modifier = Modifier.height(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                color = if (active) Color.White else Color.White.copy(alpha = 0.80f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ControlCenterNotificationsTab(
    notifications: List<ActiveNotificationItem>,
    isGranted: Boolean,
    glassEnabled: Boolean,
    onGrantAccess: () -> Unit,
    onOpenPackage: (String) -> Unit,
    onDismissOne: (String) -> Unit,
    onClearAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val timeFmt = remember { SimpleDateFormat("h:mm a", Locale.getDefault()) }

    Column(modifier = modifier.fillMaxWidth()) {
        if (!isGranted) {
            LiquidGlassSurface(
                shape = RoundedCornerShape(22.dp),
                prominence = LiquidGlassProminence.REGULAR,
                enabled = glassEnabled,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(16.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            tint = AccentBlueBorder,
                            modifier = Modifier.size(22.dp),
                        )
                        Text(
                            text = "Enable Notification Access",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                        )
                    }
                    Text(
                        text = "Grant optional on-device notification access so Control Center and App Switcher can show live alerts & quick replies. Zero data leaves your phone.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.72f),
                    )
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(AccentBlueFill)
                            .border(1.dp, AccentBlueBorder, RoundedCornerShape(999.dp))
                            .clickable(onClick = onGrantAccess)
                            .padding(horizontal = 16.dp, vertical = 9.dp),
                    ) {
                        Text(
                            text = "Open Notification Access",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                        )
                    }
                }
            }
            return
        }

        if (notifications.isEmpty()) {
            LiquidGlassSurface(
                shape = RoundedCornerShape(22.dp),
                prominence = LiquidGlassProminence.REGULAR,
                enabled = glassEnabled,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp, horizontal = 20.dp),
                ) {
                    Text(
                        text = "All caught up",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                    )
                    Text(
                        text = "No active notifications right now.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.65f),
                    )
                }
            }
            return
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
        ) {
            Text(
                text = "${notifications.size} ACTIVE ALERTS",
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp),
                color = Color.White.copy(alpha = 0.65f),
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(CrimsonFill)
                    .border(1.dp, CrimsonText.copy(alpha = 0.45f), RoundedCornerShape(999.dp))
                    .clickable(onClick = onClearAll)
                    .padding(horizontal = 12.dp, vertical = 5.dp),
            ) {
                Text(
                    text = "Clear All",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = CrimsonText,
                )
            }
        }

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            items(notifications, key = { it.key }) { item ->
                LiquidGlassSurface(
                    shape = RoundedCornerShape(18.dp),
                    prominence = LiquidGlassProminence.REGULAR,
                    enabled = glassEnabled,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenPackage(item.packageName) },
                ) {
                    Row(
                        verticalAlignment = Alignment.Top,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = item.title.ifBlank { item.packageName },
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = timeFmt.format(Date(item.postTimeMs)),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.52f),
                                )
                            }
                            if (item.text.isNotBlank()) {
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = item.text,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.78f),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Dismiss notification",
                            tint = Color.White.copy(alpha = 0.55f),
                            modifier = Modifier
                                .size(20.dp)
                                .clip(CircleShape)
                                .clickable { onDismissOne(item.key) }
                                .padding(2.dp),
                        )
                    }
                }
            }
        }
    }
}

private data class ConnectivitySnapshot(
    val wifiConnected: Boolean,
    val wifiLabel: String,
    val bluetoothOn: Boolean,
    val bluetoothLabel: String,
    val cellularConnected: Boolean,
    val cellularLabel: String,
    val airplaneOn: Boolean,
)

private fun readConnectivitySnapshot(context: Context): ConnectivitySnapshot {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    val caps = runCatching { cm?.getNetworkCapabilities(cm.activeNetwork) }.getOrNull()
    val wifiConnected = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
    val cellularConnected = caps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true

    val btManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    val btOn = runCatching { btManager?.adapter?.isEnabled == true }.getOrDefault(false)

    val airplaneOn = runCatching {
        Settings.Global.getInt(context.contentResolver, Settings.Global.AIRPLANE_MODE_ON, 0) != 0
    }.getOrDefault(false)

    return ConnectivitySnapshot(
        wifiConnected = wifiConnected,
        wifiLabel = if (wifiConnected) "Connected" else "Tap to connect",
        bluetoothOn = btOn,
        bluetoothLabel = if (btOn) "Active" else "Off",
        cellularConnected = cellularConnected,
        cellularLabel = if (cellularConnected) "5G / LTE" else if (airplaneOn) "Airplane" else "Standby",
        airplaneOn = airplaneOn,
    )
}

private fun openWifiPanel(context: Context) {
    val action = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        Settings.Panel.ACTION_WIFI
    } else {
        Settings.ACTION_WIFI_SETTINGS
    }
    if (!openSystemSettings(context, action)) {
        openSystemSettings(context, Settings.ACTION_WIFI_SETTINGS)
    }
}

private fun openInternetPanel(context: Context) {
    val action = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        Settings.Panel.ACTION_INTERNET_CONNECTIVITY
    } else {
        Settings.ACTION_DATA_ROAMING_SETTINGS
    }
    if (!openSystemSettings(context, action)) {
        openSystemSettings(context, Settings.ACTION_WIRELESS_SETTINGS)
    }
}

private fun openSystemSettings(context: Context, action: String): Boolean {
    return runCatching {
        context.startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    }.getOrDefault(false)
}

private fun applyBrightness(context: Context, fraction: Float) {
    val clamped = fraction.coerceIn(0.05f, 1f)
    // Immediate window brightness response inside Zenith
    (context as? Activity)?.window?.let { win ->
        val lp = win.attributes
        lp.screenBrightness = clamped
        win.attributes = lp
    }
    // Also update system brightness if WRITE_SETTINGS permission was granted
    if (Settings.System.canWrite(context)) {
        runCatching {
            Settings.System.putInt(
                context.contentResolver,
                Settings.System.SCREEN_BRIGHTNESS_MODE,
                Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL,
            )
            Settings.System.putInt(
                context.contentResolver,
                Settings.System.SCREEN_BRIGHTNESS,
                (clamped * 255f).toInt().coerceIn(10, 255),
            )
        }
    }
}

private fun toggleFlashlight(context: Context, enable: Boolean): Boolean {
    return runCatching {
        val camMgr = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: return false
        val backFlashId = camMgr.cameraIdList.firstOrNull { id ->
            val chars = camMgr.getCameraCharacteristics(id)
            chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true &&
                chars.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
        } ?: return false
        camMgr.setTorchMode(backFlashId, enable)
        true
    }.getOrDefault(false)
}

private fun toggleDndOrOpenSettings(context: Context, enable: Boolean): Boolean {
    val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return false
    return if (nm.isNotificationPolicyAccessGranted) {
        runCatching {
            nm.setInterruptionFilter(
                if (enable) NotificationManager.INTERRUPTION_FILTER_PRIORITY
                else NotificationManager.INTERRUPTION_FILTER_ALL
            )
            enable
        }.getOrDefault(!enable)
    } else {
        openSystemSettings(context, Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
        nm.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL
    }
}

private fun toggleAutoRotateOrOpenSettings(context: Context, enable: Boolean): Boolean {
    return if (Settings.System.canWrite(context)) {
        runCatching {
            Settings.System.putInt(
                context.contentResolver,
                Settings.System.ACCELEROMETER_ROTATION,
                if (enable) 1 else 0,
            )
            enable
        }.getOrDefault(!enable)
    } else {
        openSystemSettings(context, Settings.ACTION_DISPLAY_SETTINGS)
        !enable
    }
}
