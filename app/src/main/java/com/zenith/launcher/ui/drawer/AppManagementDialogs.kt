package com.zenith.launcher.ui.drawer

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WorkOutline
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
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
private val SheetCrimsonBgDark = Color(0xFF2B141A)
private val SheetCrimsonBgLight = Color(0xFFFEE2E2)
private val SheetCrimsonTextDark = Color(0xFFEF4444)
private val SheetCrimsonTextLight = Color(0xFFB91C1C)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AppActionsBottomSheet(
    app: AppInfo,
    favoriteCount: Int,
    currentFolderName: String?,
    currentFolderId: String? = null,
    folders: List<ResolvedFolder> = emptyList(),
    notificationPreview: NotificationPreview? = null,
    isAppLocked: Boolean = false,
    isProtectedCritical: Boolean = false,
    onToggleAppLock: (() -> Unit)? = null,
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
    val haptics = LocalHapticFeedback.current
    var shortcuts by remember(app.componentKey) {
        androidx.compose.runtime.mutableStateOf<List<AppRepository.AppShortcutItem>>(emptyList())
    }
    androidx.compose.runtime.LaunchedEffect(app.componentKey) {
        shortcuts = loadAppShortcuts(app)
    }

    val sheetDark = MaterialTheme.colorScheme.background.luminance() < 0.45f
    val primaryText = if (sheetDark) Color.White else MaterialTheme.colorScheme.onBackground
    val secondaryText = if (sheetDark) Color.White.copy(alpha = 0.62f) else MaterialTheme.colorScheme.onSurfaceVariant

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = if (sheetDark) Color(0xFF0A1224).copy(alpha = 0.92f) else Color(0xFFF6F9FF).copy(alpha = 0.97f),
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
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = app.displayLabel,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = primaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (app.isWorkProfile) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f))
                                    .padding(horizontal = 7.dp, vertical = 2.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.WorkOutline,
                                    contentDescription = "Work Profile",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(12.dp),
                                )
                                Text(
                                    text = "Work",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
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

            // Inline Notification Preview Card (retains last value briefly for smooth exit fade)
            var lastPreview by remember(app.componentKey) { mutableStateOf(notificationPreview) }
            if (notificationPreview != null) lastPreview = notificationPreview
            AnimatedVisibility(
                visible = notificationPreview != null,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                lastPreview?.let { preview ->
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
                                append(preview.title.ifEmpty { app.displayLabel })
                                if (preview.count > 1) {
                                    append(" (+${preview.count - 1} unread)")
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
                            if (preview.text.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = preview.text,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (sheetDark) Color.White.copy(alpha = 0.84f) else primaryText.copy(alpha = 0.8f),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }

            // 1-Tap Action Tiles: Pin · Rename · Hide · Info · Uninstall (Surface(onClick) for reliable hits!)
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp),
            ) {
                CompactActionTile(
                    icon = Icons.Rounded.PushPin,
                    label = if (app.isFavorite) "Unpin" else "Pin",
                    active = app.isFavorite,
                    destructive = false,
                    dark = sheetDark,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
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
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onRename()
                    },
                    modifier = Modifier.weight(1f),
                )
                if (!isProtectedCritical) {
                    CompactActionTile(
                        icon = Icons.Rounded.VisibilityOff,
                        label = "Hide",
                        active = false,
                        destructive = false,
                        dark = sheetDark,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onHide()
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
                CompactActionTile(
                    icon = Icons.Rounded.Info,
                    label = "Info",
                    active = false,
                    destructive = false,
                    dark = sheetDark,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onAppInfo()
                    },
                    modifier = Modifier.weight(1f),
                )
                if (!app.isSystemApp) {
                    CompactActionTile(
                        icon = Icons.Rounded.DeleteOutline,
                        label = "Uninstall",
                        active = false,
                        destructive = true,
                        dark = sheetDark,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onUninstall()
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // Biometric App Lock 1-tap toggle pill
            if (onToggleAppLock != null) {
                Surface(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onToggleAppLock()
                        onDismiss()
                    },
                    shape = RoundedCornerShape(14.dp),
                    color = if (isAppLocked) {
                        SheetAccentBlue.copy(alpha = if (sheetDark) 0.72f else 0.16f)
                    } else if (sheetDark) {
                        Color.White.copy(alpha = 0.06f)
                    } else {
                        Color.Black.copy(alpha = 0.05f)
                    },
                    border = BorderStroke(
                        1.dp,
                        if (isAppLocked) SheetAccentBlueBorder else if (sheetDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.10f),
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 14.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 10.dp),
                    ) {
                        Icon(
                            imageVector = if (isAppLocked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                            contentDescription = null,
                            tint = if (isAppLocked) SheetAccentBlueBorder else secondaryText,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = if (isAppLocked) "Biometric Lock Active · Tap to Unlock" else "Require Biometric / PIN to Open",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = primaryText,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // QUICK SHORTCUTS — 2×2 pill grid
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
                                    onClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onShortcutClick(shortcut)
                                        onDismiss()
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (sheetDark) Color.White.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.05f),
                                    border = BorderStroke(
                                        1.dp,
                                        if (sheetDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.10f),
                                    ),
                                    modifier = Modifier.weight(1f),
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
                    selected = currentFolderId == null && currentFolderName == null,
                    dark = sheetDark,
                    onClick = {
                        if (currentFolderId != null || currentFolderName != null) {
                            onRemoveFromFolderDirect()
                        }
                        onDismiss()
                    },
                )
                folders.forEach { folder ->
                    val isCurrent = if (currentFolderId != null) {
                        folder.id == currentFolderId
                    } else {
                        folder.name == currentFolderName
                    }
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
        destructive -> if (dark) SheetCrimsonBgDark else SheetCrimsonBgLight
        active -> SheetAccentBlue.copy(alpha = 0.85f)
        dark -> Color.White.copy(alpha = 0.07f)
        else -> Color.Black.copy(alpha = 0.05f)
    }
    val borderColor = when {
        destructive -> (if (dark) SheetCrimsonTextDark else SheetCrimsonTextLight).copy(alpha = 0.45f)
        active -> SheetAccentBlueBorder
        dark -> Color.White.copy(alpha = 0.13f)
        else -> Color.Black.copy(alpha = 0.10f)
    }
    val contentColor = when {
        destructive -> if (dark) SheetCrimsonTextDark else SheetCrimsonTextLight
        active -> Color.White
        dark -> Color.White.copy(alpha = 0.90f)
        else -> MaterialTheme.colorScheme.onBackground
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = bg,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier.height(58.dp),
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
                overflow = TextOverflow.Ellipsis,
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
    liquidGlassEnabled: Boolean = true,
    onDismiss: () -> Unit,
    onSave: (String?) -> Unit,
) {
    var text by remember(app.componentKey) { mutableStateOf(app.displayLabel) }

    fun commitRename() {
        val trimmed = text.trim()
        if (trimmed.isEmpty() || trimmed == app.originalLabel) {
            onSave(null)
        } else {
            onSave(trimmed)
        }
    }

    com.zenith.launcher.ui.components.LiquidGlassDialog(
        title = "Rename App",
        subtitle = "Original name: ${app.originalLabel}",
        icon = Icons.Rounded.DriveFileRenameOutline,
        liquidGlassEnabled = liquidGlassEnabled,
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
                onClick = ::commitRename,
            )
        },
    ) {
        com.zenith.launcher.ui.components.LiquidGlassTextField(
            value = text,
            onValueChange = { text = it },
            label = "Display name",
            placeholder = app.originalLabel,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { commitRename() }),
        )
    }
}
