package com.zenith.launcher.ui.drawer

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenith.launcher.data.AppRepository
import com.zenith.launcher.model.AppInfo
import com.zenith.launcher.model.ResolvedFolder
import com.zenith.launcher.service.NotificationPreview
import com.zenith.launcher.ui.components.AppIconView
import com.zenith.launcher.ui.components.reactiveGlassTouch

/**
 * 1-tap Liquid Glass App Actions sheet:
 * - Compact 5-icon Quick Action bar (Pin, Rename, Hide, Info, Uninstall)
 * - Optional compact favorite reorder pills
 * - 2-column Native Android App Shortcuts grid
 * - Inline 1-tap Folder chips (None, existing folders, + New) with zero extra modal dialog
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AppActionsBottomSheet(
    app: AppInfo,
    favoriteCount: Int,
    currentFolderName: String?,
    folders: List<ResolvedFolder> = emptyList(),
    notificationPreview: NotificationPreview? = null,
    loadAppIcon: suspend (AppInfo) -> com.zenith.launcher.util.LoadedAppIcon?,
    loadAppShortcuts: suspend (AppInfo) -> List<AppRepository.AppShortcutItem> = { emptyList() },
    onShortcutClick: (AppRepository.AppShortcutItem) -> Unit = {},
    onDismiss: () -> Unit,
    onToggleFavorite: () -> Unit,
    onMoveToFolder: () -> Unit,
    onMoveToFolderDirect: ((ResolvedFolder) -> Unit)? = null,
    onRemoveFromFolderDirect: (() -> Unit)? = null,
    onCreateNewFolderForApp: (() -> Unit)? = null,
    onMoveFavoriteUp: () -> Unit,
    onMoveFavoriteDown: () -> Unit,
    onRename: () -> Unit,
    onHide: () -> Unit,
    onAppInfo: () -> Unit,
    onUninstall: () -> Unit,
) {
    val haptics = LocalHapticFeedback.current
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
        containerColor = if (sheetDark) Color(0xFF0D1423).copy(alpha = 0.90f) else Color(0xFFF6F9FF).copy(alpha = 0.96f),
        contentColor = MaterialTheme.colorScheme.onBackground,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("app_actions_sheet")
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
                    size = 44.dp,
                )
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = app.displayLabel,
                        style = MaterialTheme.typography.titleLarge,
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
                        .padding(bottom = 12.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f))
                        .border(
                            width = 1.dp,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.42f),
                            shape = RoundedCornerShape(16.dp),
                        )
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

            // Compact 5-icon Quick Action bar (saves ~220dp vertical height)
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp),
            ) {
                QuickActionTile(
                    icon = Icons.Rounded.PushPin,
                    label = if (app.isFavorite) "Unpin" else "Pin",
                    tint = if (app.isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground,
                    active = app.isFavorite,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onToggleFavorite()
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f),
                )
                QuickActionTile(
                    icon = Icons.Rounded.DriveFileRenameOutline,
                    label = "Rename",
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onRename()
                    },
                    modifier = Modifier.weight(1f),
                )
                QuickActionTile(
                    icon = Icons.Rounded.VisibilityOff,
                    label = "Hide",
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onHide()
                    },
                    modifier = Modifier.weight(1f),
                )
                QuickActionTile(
                    icon = Icons.Rounded.Info,
                    label = "Info",
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onAppInfo()
                    },
                    modifier = Modifier.weight(1f),
                )
                if (!app.isSystemApp) {
                    QuickActionTile(
                        icon = Icons.Rounded.DeleteOutline,
                        label = "Delete",
                        tint = MaterialTheme.colorScheme.error,
                        destructive = true,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onUninstall()
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // Compact Favorite Order row (only shown when pinned with multiple favorites)
            if (app.isFavorite && favoriteCount > 1) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp),
                ) {
                    if (app.favoriteIndex > 0) {
                        InlinePillButton(
                            icon = Icons.Rounded.ArrowUpward,
                            label = "Move Earlier",
                            onClick = onMoveFavoriteUp,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (app.favoriteIndex < favoriteCount - 1) {
                        InlinePillButton(
                            icon = Icons.Rounded.ArrowDownward,
                            label = "Move Later",
                            onClick = onMoveFavoriteDown,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // Native Android App Shortcuts in a tight 2-column grid
            if (shortcuts.isNotEmpty()) {
                Text(
                    text = "QUICK SHORTCUTS",
                    style = MaterialTheme.typography.labelSmall.copy(
                        letterSpacing = 1.0.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 2.dp, bottom = 6.dp),
                )
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(bottom = 12.dp),
                ) {
                    shortcuts.chunked(2).forEach { pair ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            pair.forEach { shortcut ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.08f))
                                        .border(
                                            width = 1.dp,
                                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.12f),
                                            shape = RoundedCornerShape(14.dp),
                                        )
                                        .reactiveGlassTouch(
                                            pressedScale = 0.96f,
                                            glowColor = MaterialTheme.colorScheme.primary,
                                            glowAlpha = 0.22f,
                                        )
                                        .clickable {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onShortcutClick(shortcut)
                                            onDismiss()
                                        }
                                        .padding(horizontal = 11.dp, vertical = 10.dp),
                                ) {
                                    if (shortcut.icon != null) {
                                        Image(
                                            bitmap = shortcut.icon,
                                            contentDescription = null,
                                            modifier = Modifier
                                                .size(20.dp)
                                                .clip(CircleShape),
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.Bolt,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = shortcut.label,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            if (pair.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.12f))
            Spacer(modifier = Modifier.height(10.dp))

            // 1-tap inline Folder Chips (no second modal dialog!)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
            ) {
                Text(
                    text = "MOVE TO FOLDER (1 TAP)",
                    style = MaterialTheme.typography.labelSmall.copy(
                        letterSpacing = 1.0.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (folders.size > 5) {
                    Text(
                        text = "All folders ›",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable(onClick = onMoveToFolder)
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
            }

            if (onMoveToFolderDirect != null) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    val inNoFolder = currentFolderName == null
                    FolderPillChip(
                        label = "None",
                        selected = inNoFolder,
                        icon = if (inNoFolder) Icons.Rounded.Check else null,
                        onClick = {
                            if (!inNoFolder) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onRemoveFromFolderDirect?.invoke()
                                onDismiss()
                            }
                        },
                    )
                    folders.forEach { folder ->
                        val isCurrent = folder.apps.any { it.componentKey == app.componentKey }
                        FolderPillChip(
                            label = folder.name,
                            selected = isCurrent,
                            icon = if (isCurrent) Icons.Rounded.Check else Icons.Rounded.Folder,
                            modifier = Modifier.testTag("folder_chip_${folder.id}"),
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                if (isCurrent) {
                                    onRemoveFromFolderDirect?.invoke()
                                } else {
                                    onMoveToFolderDirect(folder)
                                }
                                onDismiss()
                            },
                        )
                    }
                    FolderPillChip(
                        label = "New",
                        selected = false,
                        icon = Icons.Rounded.Add,
                        accent = true,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            if (onCreateNewFolderForApp != null) {
                                onCreateNewFolderForApp()
                            } else {
                                onMoveToFolder()
                            }
                        },
                    )
                }
            } else {
                InlinePillButton(
                    icon = Icons.Rounded.Folder,
                    label = if (currentFolderName != null) {
                        "Folder: $currentFolderName (Change)"
                    } else {
                        "Move to Folder"
                    },
                    onClick = onMoveToFolder,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun QuickActionTile(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.onBackground,
    active: Boolean = false,
    destructive: Boolean = false,
) {
    val bg = when {
        destructive -> MaterialTheme.colorScheme.error.copy(alpha = 0.16f)
        active -> MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
        else -> MaterialTheme.colorScheme.onBackground.copy(alpha = 0.08f)
    }
    val borderColor = when {
        destructive -> MaterialTheme.colorScheme.error.copy(alpha = 0.36f)
        active -> MaterialTheme.colorScheme.primary.copy(alpha = 0.56f)
        else -> MaterialTheme.colorScheme.onBackground.copy(alpha = 0.14f)
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(bg)
            .border(width = 1.dp, color = borderColor, shape = RoundedCornerShape(16.dp))
            .reactiveGlassTouch(
                pressedScale = 0.92f,
                glowColor = tint,
                glowAlpha = 0.24f,
            )
            .clickable(onClick = onClick)
            .padding(vertical = 11.dp, horizontal = 4.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(20.dp),
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
            ),
            color = tint,
            maxLines = 1,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun InlinePillButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.09f))
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.14f),
                shape = RoundedCornerShape(999.dp),
            )
            .reactiveGlassTouch(pressedScale = 0.95f)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(16.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
        )
    }
}

@Composable
private fun FolderPillChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    accent: Boolean = false,
) {
    val bg = when {
        selected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.26f)
        accent -> MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
        else -> MaterialTheme.colorScheme.onBackground.copy(alpha = 0.08f)
    }
    val borderColor = when {
        selected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.72f)
        accent -> MaterialTheme.colorScheme.primary.copy(alpha = 0.44f)
        else -> MaterialTheme.colorScheme.onBackground.copy(alpha = 0.16f)
    }
    val fg = when {
        selected || accent -> MaterialTheme.colorScheme.onBackground
        else -> MaterialTheme.colorScheme.onBackground.copy(alpha = 0.88f)
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(bg)
            .border(width = 1.dp, color = borderColor, shape = RoundedCornerShape(999.dp))
            .reactiveGlassTouch(
                pressedScale = 0.93f,
                glowColor = MaterialTheme.colorScheme.primary,
                glowAlpha = 0.26f,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 8.dp),
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected || accent) MaterialTheme.colorScheme.primary else fg.copy(alpha = 0.72f),
                modifier = Modifier.size(14.dp),
            )
            Spacer(modifier = Modifier.width(5.dp))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected || accent) FontWeight.SemiBold else FontWeight.Medium,
            color = fg,
            maxLines = 1,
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
