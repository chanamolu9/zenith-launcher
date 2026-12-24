package com.zenith.launcher.ui.drawer

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zenith.launcher.data.AppRepository
import com.zenith.launcher.model.AppInfo
import com.zenith.launcher.service.NotificationPreview
import com.zenith.launcher.ui.components.AppIconView

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppActionsBottomSheet(
    app: AppInfo,
    favoriteCount: Int,
    currentFolderName: String?,
    notificationPreview: NotificationPreview? = null,
    loadAppIcon: suspend (AppInfo) -> com.zenith.launcher.util.LoadedAppIcon?,
    loadAppShortcuts: suspend (AppInfo) -> List<AppRepository.AppShortcutItem> = { emptyList() },
    onShortcutClick: (AppRepository.AppShortcutItem) -> Unit = {},
    onDismiss: () -> Unit,
    onToggleFavorite: () -> Unit,
    onMoveToFolder: () -> Unit,
    onMoveFavoriteUp: () -> Unit,
    onMoveFavoriteDown: () -> Unit,
    onRename: () -> Unit,
    onHide: () -> Unit,
    onAppInfo: () -> Unit,
    onUninstall: () -> Unit,
) {
    val shortcuts by produceState<List<AppRepository.AppShortcutItem>>(
        initialValue = emptyList(),
        key1 = app.componentKey,
    ) {
        value = loadAppShortcuts(app)
    }

    val sheetDark = MaterialTheme.colorScheme.background.red * 0.299f +
        MaterialTheme.colorScheme.background.green * 0.587f +
        MaterialTheme.colorScheme.background.blue * 0.114f < 0.45f
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = if (sheetDark) Color(0xFF101521).copy(alpha = 0.96f) else Color(0xFFF6F9FF).copy(alpha = 0.98f),
        contentColor = MaterialTheme.colorScheme.onBackground,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 4.dp),
        ) {
            // App header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
            ) {
                AppIconView(
                    app = app,
                    loadIcon = loadAppIcon,
                    size = 40.dp,
                )
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = app.displayLabel,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = if (app.isRenamed) {
                            "${app.originalLabel} · ${app.packageName}"
                        } else {
                            app.packageName
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            // Unread notification preview banner (when Notification Listener is active)
            if (notificationPreview != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.48f))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.NotificationsActive,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        val headerText = buildString {
                            append(notificationPreview.title.ifEmpty { app.displayLabel })
                            if (notificationPreview.count > 1) {
                                append(" (+${notificationPreview.count - 1})")
                            }
                        }
                        Text(
                            text = headerText,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (notificationPreview.text.isNotEmpty()) {
                            Text(
                                text = notificationPreview.text,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            // Native Android App Shortcuts (e.g., Compose, New Tab, Quick Action)
            if (shortcuts.isNotEmpty()) {
                Text(
                    text = "Quick Shortcuts",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 4.dp, bottom = 6.dp),
                )
                Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(bottom = 10.dp),
                ) {
                    shortcuts.forEach { shortcut ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.7f))
                                .clickable {
                                    onShortcutClick(shortcut)
                                    onDismiss()
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                        ) {
                            if (shortcut.icon != null) {
                                Image(
                                    bitmap = shortcut.icon,
                                    contentDescription = null,
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CircleShape),
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Bolt,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = shortcut.label,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            Spacer(modifier = Modifier.height(6.dp))

            SheetActionItem(
                icon = Icons.Rounded.Folder,
                label = if (currentFolderName != null) {
                    "Folder: $currentFolderName (Move / Remove)"
                } else {
                    "Move to Folder"
                },
                onClick = onMoveToFolder,
            )

            SheetActionItem(
                icon = Icons.Rounded.PushPin,
                label = if (app.isFavorite) "Unpin from Home" else "Pin to Home",
                onClick = {
                    onToggleFavorite()
                    onDismiss()
                },
            )

            if (app.isFavorite && favoriteCount > 1) {
                if (app.favoriteIndex > 0) {
                    SheetActionItem(
                        icon = Icons.Rounded.ArrowUpward,
                        label = "Move Up in Favorites",
                        onClick = onMoveFavoriteUp,
                    )
                }
                if (app.favoriteIndex < favoriteCount - 1) {
                    SheetActionItem(
                        icon = Icons.Rounded.ArrowDownward,
                        label = "Move Down in Favorites",
                        onClick = onMoveFavoriteDown,
                    )
                }
            }

            SheetActionItem(
                icon = Icons.Rounded.DriveFileRenameOutline,
                label = "Rename App",
                onClick = onRename,
            )

            SheetActionItem(
                icon = Icons.Rounded.VisibilityOff,
                label = "Hide App",
                onClick = onHide,
            )

            SheetActionItem(
                icon = Icons.Rounded.Info,
                label = "App Info",
                onClick = onAppInfo,
            )

            if (!app.isSystemApp) {
                SheetActionItem(
                    icon = Icons.Rounded.DeleteOutline,
                    label = "Uninstall",
                    tint = MaterialTheme.colorScheme.error,
                    onClick = onUninstall,
                )
            }

            Spacer(modifier = Modifier.height(14.dp))
        }
    }
}

@Composable
private fun SheetActionItem(
    icon: ImageVector,
    label: String,
    tint: Color = MaterialTheme.colorScheme.onBackground,
    onClick: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 13.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(22.dp),
        )
        Spacer(modifier = Modifier.width(16.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
            color = tint,
        )
    }
}

@Composable
fun RenameAppDialog(
    app: AppInfo,
    onDismiss: () -> Unit,
    onSave: (String?) -> Unit,
) {
    var text by remember(app.componentKey) { mutableStateOf(app.displayLabel) }

    com.zenith.launcher.ui.components.LiquidGlassDialog(
        title = "Rename App",
        subtitle = "Original name: ${app.originalLabel}",
        icon = Icons.Rounded.DriveFileRenameOutline,
        onDismissRequest = onDismiss,
        actions = {
            if (app.isRenamed) {
                com.zenith.launcher.ui.components.LiquidGlassDialogButton(
                    label = "Reset",
                    onClick = { onSave(null) },
                )
            }
            com.zenith.launcher.ui.components.LiquidGlassDialogButton(
                label = "Cancel",
                onClick = onDismiss,
            )
            com.zenith.launcher.ui.components.LiquidGlassDialogButton(
                label = "Save",
                primary = true,
                onClick = {
                    val trimmed = text.trim()
                    if (trimmed.isEmpty() || trimmed == app.originalLabel) {
                        onSave(null)
                    } else {
                        onSave(trimmed)
                    }
                },
            )
        },
    ) {
        com.zenith.launcher.ui.components.LiquidGlassTextField(
            value = text,
            onValueChange = { text = it },
            label = "Display name",
            placeholder = app.originalLabel,
        )
    }
}
