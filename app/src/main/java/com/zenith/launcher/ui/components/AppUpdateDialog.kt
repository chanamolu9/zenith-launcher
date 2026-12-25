package com.zenith.launcher.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zenith.launcher.BuildConfig
import com.zenith.launcher.data.AppUpdateStatus
import com.zenith.launcher.util.AppUpdateEngine
import com.zenith.launcher.util.AppUpdateRelease

/**
 * Compact Home Screen Liquid Glass banner pill shown when a newer Zenith version is available.
 */
@Composable
fun HomeUpdateBannerPill(
    release: AppUpdateRelease,
    liquidGlassEnabled: Boolean,
    onOpenUpdate: () -> Unit,
    onDismissBanner: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    LiquidGlassSurface(
        shape = RoundedCornerShape(999.dp),
        prominence = LiquidGlassProminence.REGULAR,
        tint = MaterialTheme.colorScheme.primary,
        enabled = liquidGlassEnabled,
        interactive = true,
        interactionSource = interactionSource,
        modifier = modifier.clickable(
            interactionSource = interactionSource,
            indication = null,
            onClick = onOpenUpdate,
        ),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 13.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.SystemUpdate,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(15.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "Update v${release.versionName} ready · Tap to install",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            Spacer(modifier = Modifier.width(4.dp))
            androidx.compose.foundation.layout.Box(
                contentAlignment = androidx.compose.ui.Alignment.Center,
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .clickable(onClick = onDismissBanner),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Dismiss update banner",
                    tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.65f),
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

/**
 * Cohesive Liquid Glass OTA Update dialog showing release notes, live download progress,
 * SHA-256 verification status, and 1-tap Package Installer launch (or Google Play redirect
 * in Play Store release builds).
 */
@Composable
fun AppUpdateDialog(
    status: AppUpdateStatus,
    canInstallPackages: Boolean,
    liquidGlassEnabled: Boolean,
    onDownload: (AppUpdateRelease) -> Unit,
    onInstallNow: (String) -> Unit,
    onAllowUnknownSources: () -> Unit,
    onOpenInBrowser: (String) -> Unit,
    onOpenPlayStore: () -> Unit,
    onRetryCheck: () -> Unit,
    onDismiss: () -> Unit,
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val activeRelease: AppUpdateRelease? = when (status) {
        is AppUpdateStatus.Available -> status.release
        is AppUpdateStatus.Downloading -> status.release
        is AppUpdateStatus.ReadyToInstall -> status.release
        else -> null
    }

    val title = when (status) {
        is AppUpdateStatus.Checking -> "Checking for Updates…"
        is AppUpdateStatus.UpToDate -> "You're Up to Date"
        is AppUpdateStatus.Available -> "Update Available"
        is AppUpdateStatus.Downloading -> "Downloading Update…"
        is AppUpdateStatus.ReadyToInstall -> "Ready to Install"
        is AppUpdateStatus.Failed -> "Update Check Issue"
        AppUpdateStatus.Idle -> "App Updates"
    }

    val subtitle = when {
        activeRelease != null -> {
            val sizeLabel = if (activeRelease.fileSizeBytes > 0L) {
                " · ${AppUpdateEngine.formatBytes(activeRelease.fileSizeBytes)}"
            } else {
                ""
            }
            "v${BuildConfig.VERSION_NAME} → v${activeRelease.versionName}$sizeLabel"
        }
        status is AppUpdateStatus.UpToDate -> "Zenith Launcher v${BuildConfig.VERSION_NAME} is the latest version."
        else -> "Current version: v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})"
    }

    LiquidGlassDialog(
        title = title,
        subtitle = subtitle,
        icon = Icons.Rounded.SystemUpdate,
        liquidGlassEnabled = liquidGlassEnabled,
        showCloseButton = status !is AppUpdateStatus.Downloading,
        onDismissRequest = {
            if (status !is AppUpdateStatus.Downloading) onDismiss()
        },
        actions = {
            when (status) {
                is AppUpdateStatus.Available -> {
                    LiquidGlassDialogButton(label = "Later", onClick = onDismiss)
                    if (BuildConfig.ENABLE_SELF_UPDATE) {
                        LiquidGlassDialogButton(
                            label = "Download & Install",
                            primary = true,
                            onClick = { onDownload(status.release) },
                        )
                    } else {
                        LiquidGlassDialogButton(
                            label = "Update on Google Play",
                            primary = true,
                            onClick = onOpenPlayStore,
                        )
                    }
                }
                is AppUpdateStatus.Downloading -> {
                    LiquidGlassDialogButton(
                        label = "Downloading…",
                        enabled = false,
                        onClick = {},
                    )
                }
                is AppUpdateStatus.ReadyToInstall -> {
                    LiquidGlassDialogButton(label = "Re-check", onClick = onRetryCheck)
                    LiquidGlassDialogButton(label = "Later", onClick = onDismiss)
                    if (!canInstallPackages) {
                        LiquidGlassDialogButton(
                            label = "Allow & Install",
                            primary = true,
                            onClick = onAllowUnknownSources,
                        )
                    } else {
                        LiquidGlassDialogButton(
                            label = "Install Now",
                            primary = true,
                            onClick = { onInstallNow(status.apkFilePath) },
                        )
                    }
                }
                is AppUpdateStatus.Failed -> {
                    LiquidGlassDialogButton(label = "Close", onClick = onDismiss)
                    LiquidGlassDialogButton(
                        label = "Open in Browser",
                        onClick = { onOpenInBrowser(status.fallbackUrl) },
                    )
                    LiquidGlassDialogButton(
                        label = "Retry",
                        primary = true,
                        onClick = onRetryCheck,
                    )
                }
                else -> {
                    LiquidGlassDialogButton(label = "Close", primary = true, onClick = onDismiss)
                }
            }
        },
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            if (activeRelease != null && activeRelease.changelog.isNotEmpty()) {
                Text(
                    text = "What's New in v${activeRelease.versionName}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                Column(
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.06f))
                        .padding(12.dp),
                ) {
                    activeRelease.changelog.take(6).forEach { item ->
                        Text(
                            text = "• $item",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.94f),
                        )
                    }
                }
            }

            when (status) {
                is AppUpdateStatus.Checking -> {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(999.dp)),
                    )
                    Text(
                        text = "Contacting Zenith release feed…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                is AppUpdateStatus.Downloading -> {
                    if (status.progress >= 0f) {
                        LinearProgressIndicator(
                            progress = { status.progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(999.dp)),
                        )
                        val pct = (status.progress * 100f).toInt()
                        Text(
                            text = "${AppUpdateEngine.formatBytes(status.downloadedBytes)} / ${AppUpdateEngine.formatBytes(status.totalBytes)} ($pct%)",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(999.dp)),
                        )
                        Text(
                            text = "Downloaded ${AppUpdateEngine.formatBytes(status.downloadedBytes)}…",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                is AppUpdateStatus.ReadyToInstall -> {
                    Text(
                        text = if (canInstallPackages) {
                            "APK downloaded & SHA-256 verified. Tap Install Now to update Zenith without losing any settings."
                        } else {
                            "APK verified! First allow \"Install unknown apps\" for Zenith in Android Settings, then tap Install Now."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (canInstallPackages) {
                            if (isDark) Color(0xFF6EE7B7) else Color(0xFF047857)
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                    )
                }
                is AppUpdateStatus.Failed -> {
                    Text(
                        text = status.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                is AppUpdateStatus.UpToDate -> {
                    Text(
                        text = "You're already running the newest build of Zenith Launcher.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                else -> Unit
            }
        }
    }
}
