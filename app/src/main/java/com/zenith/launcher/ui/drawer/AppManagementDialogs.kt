package com.zenith.launcher.ui.drawer

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenith.launcher.data.AppRepository
import com.zenith.launcher.model.AppInfo
import com.zenith.launcher.model.ResolvedFolder
import com.zenith.launcher.service.NotificationPreview
import com.zenith.launcher.ui.components.AppIconView

private val SheetAccentBlue = Color(0xFF1F3E7A)
private val SheetAccentBlueBorder = Color(0xFF3B82F6)
private val SheetCrimsonBg = Color(0xFF2B141A)
private val SheetCrimsonText = Color(0xFFEF4444)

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
    onMoveToFolderDirect: (ResolvedFolder) -> Unit = {},
    onRemoveFromFolderDirect: () -> Unit = {},
    onCreateNewFolderForApp: () -> Unit = onMoveToFolder,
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
    val primaryText = if (sheetDark) Color.White else MaterialTheme.colorScheme.onBackground
    val secondaryText = if (sheetDark) Color.White.copy(alpha = 0.62f) else MaterialTheme.colorScheme.onSurfaceVariant

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = if (sheetDark) Color(0xFF0A1224).copy(alpha = 0.90f) else Color(0xFFF6F9FF).copy(alpha = 0.96f),
        contentColor = primaryText,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 4.dp),
        ) {
            // Compact App Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
            ) {
                AppIconView(
                    app = app,
                    loadIcon = loadAppIcon,
                    size = 42.dp,
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = app.displayLabel,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = primaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = if (app.isRenamed) {
                            "${app.originalLabel} · ${app.packageName}"
                        } else {
                            app.packageName
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = secondaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            // Inline Notification Preview Card (Figma Frame 5 blue-tinted pill)
            if (notificationPreview != null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = SheetAccentBlue.copy(alpha = if (sheetDark) 0.58f else 0.14f),
                    border = BorderStroke(1.dp, SheetAccentBlueBorder.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        val headerText = buildString {
                            append("● ")
                            append(notificationPreview.title.ifEmpty { app.displayLabel })
                            if (notificationPreview.count > 1) {
                                append(" (+${notificationPreview.count - 1} unread)")
                            }
                        }
                        Text(
                            text = headerText,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (sheetDark) Color(0xFFDBEAFE) else MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (notificationPreview.text.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = notificationPreview.text,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (sheetDark) Color.White.copy(alpha = 0.84f) else primaryText.copy(alpha = 0.8f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            // 5-Column 1-Tap Action Tiles: Pin · Rename · Hide · Info · Delete (Figma Frame 5)
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 14.dp),
            ) {
                CompactActionTile(
                    icon = Icons.Rounded.PushPin,
                    label = if (app.isFavorite) "Unpin" else "Pin",
                    active = app.isFavorite,
                    destructive = false,
                    dark = sheetDark,
                    onClick = {
                        onToggleFavorite()
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f),
                )
                CompactActionTile(
                    icon = Icons.Rounded.DriveFileRenameOutline,
                    label = "Rename",
                    active = false,
                    destructive = false,
                    dark = sheetDark,
                    onClick = onRename,
                    modifier = Modifier.weight(1f),
                )
                CompactActionTile(
                    icon = Icons.Rounded.VisibilityOff,
                    label = "Hide",
                    active = false,
                    destructive = false,
                    dark = sheetDark,
                    onClick = onHide,
                    modifier = Modifier.weight(1f),
                )
                CompactActionTile(
                    icon = Icons.Rounded.Info,
                    label = "Info",
                    active = false,
                    destructive = false,
                    dark = sheetDark,
                    onClick = onAppInfo,
                    modifier = Modifier.weight(1f),
                )
                if (!app.isSystemApp) {
                    CompactActionTile(
                        icon = Icons.Rounded.DeleteOutline,
                        label = "Delete",
                        active = false,
                        destructive = true,
                        dark = sheetDark,
                        onClick = onUninstall,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // QUICK SHORTCUTS — 2×2 pill grid (Figma Frame 5)
            if (shortcuts.isNotEmpty()) {
                Text(
                    text = "QUICK SHORTCUTS",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                        letterSpacing = 1.0.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = secondaryText,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 14.dp),
                ) {
                    shortcuts.take(4).chunked(2).forEach { pair ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            pair.forEach { shortcut ->
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (sheetDark) Color.White.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.05f),
                                    border = BorderStroke(
                                        1.dp,
                                        if (sheetDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.10f),
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable {
                                            onShortcutClick(shortcut)
                                            onDismiss()
                                        },
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 10.dp),
                                    ) {
                                        if (shortcut.icon != null) {
                                            Image(
                                                bitmap = shortcut.icon,
                                                contentDescription = null,
                                                modifier = Modifier
                                                    .size(18.dp)
                                                    .clip(CircleShape),
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.Rounded.Bolt,
                                                contentDescription = null,
                                                tint = Color(0xFFF59E0B),
                                                modifier = Modifier.size(16.dp),
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(7.dp))
                                        Text(
                                            text = shortcut.label,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Medium,
                                            color = primaryText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                            if (pair.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            // MOVE TO FOLDER (1 TAP — NO EXTRA DIALOG)
            Text(
                text = "MOVE TO FOLDER (1 TAP)",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    letterSpacing = 1.0.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = secondaryText,
                modifier = Modifier.padding(bottom = 8.dp),
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 14.dp),
            ) {
                InlineFolderChip(
                    label = "None",
                    selected = currentFolderName == null,
                    dark = sheetDark,
                    onClick = {
                        if (currentFolderName != null) {
                            onRemoveFromFolderDirect()
                        }
                        onDismiss()
                    },
                )
                folders.forEach { folder ->
                    val isCurrent = folder.name == currentFolderName
                    InlineFolderChip(
                        label = if (isCurrent) "${folder.name} ✓" else folder.name,
                        selected = isCurrent,
                        dark = sheetDark,
                        onClick = {
                            onMoveToFolderDirect(folder)
                            onDismiss()
                        },
                        modifier = Modifier.testTag("folder_chip_${folder.id}"),
                    )
                }
                InlineFolderChip(
                    label = "+ New",
                    selected = false,
                    dark = sheetDark,
                    onClick = onCreateNewFolderForApp,
                )
            }

            // Optional Favorite Reorder row (if user is in List mode or prefers 1-tap reorder)
            if (app.isFavorite && favoriteCount > 1) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp),
                ) {
                    if (app.favoriteIndex > 0) {
                        InlineFolderChip(
                            label = "↑ Move Earlier",
                            selected = false,
                            dark = sheetDark,
                            onClick = onMoveFavoriteUp,
                        )
                    }
                    if (app.favoriteIndex < favoriteCount - 1) {
                        InlineFolderChip(
                            label = "↓ Move Later",
                            selected = false,
                            dark = sheetDark,
                            onClick = onMoveFavoriteDown,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}

@Composable
private fun CompactActionTile(
    icon: ImageVector,
    label: String,
    active: Boolean,
    destructive: Boolean,
    dark: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bg = when {
        destructive -> SheetCrimsonBg
        active -> SheetAccentBlue.copy(alpha = 0.85f)
        dark -> Color.White.copy(alpha = 0.07f)
        else -> Color.Black.copy(alpha = 0.05f)
    }
    val borderColor = when {
        destructive -> SheetCrimsonText.copy(alpha = 0.45f)
        active -> SheetAccentBlueBorder
        dark -> Color.White.copy(alpha = 0.13f)
        else -> Color.Black.copy(alpha = 0.10f)
    }
    val contentColor = when {
        destructive -> SheetCrimsonText
        active -> Color.White
        dark -> Color.White.copy(alpha = 0.90f)
        else -> MaterialTheme.colorScheme.onBackground
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = bg,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .height(58.dp)
            .clickable(onClick = onClick),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(4.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = contentColor,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                fontWeight = FontWeight.SemiBold,
                color = contentColor,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun InlineFolderChip(
    label: String,
    selected: Boolean,
    dark: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bg = when {
        selected -> SheetAccentBlue.copy(alpha = 0.90f)
        dark -> Color.White.copy(alpha = 0.07f)
        else -> Color.Black.copy(alpha = 0.05f)
    }
    val border = when {
        selected -> SheetAccentBlueBorder
        dark -> Color.White.copy(alpha = 0.14f)
        else -> Color.Black.copy(alpha = 0.12f)
    }
    val textColor = when {
        selected -> Color.White
        dark -> Color.White.copy(alpha = 0.86f)
        else -> MaterialTheme.colorScheme.onBackground
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 7.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = textColor,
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
