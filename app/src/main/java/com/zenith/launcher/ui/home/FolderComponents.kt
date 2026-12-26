package com.zenith.launcher.ui.home

import android.graphics.Rect
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOff
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenith.launcher.model.AppInfo
import com.zenith.launcher.model.AppLabelFontSize
import com.zenith.launcher.model.GlassIconStyle
import com.zenith.launcher.model.ResolvedFolder
import com.zenith.launcher.ui.components.AppIconView
import com.zenith.launcher.ui.components.LiquidGlassProminence
import com.zenith.launcher.ui.components.LiquidGlassSurface
import com.zenith.launcher.ui.components.springPressScale
import com.zenith.launcher.ui.components.toAndroidRect
import com.zenith.launcher.util.SuggestedFolder

/**
 * Compact 2x2 Liquid Glass folder icon matching the exact footprint of an app icon on Home.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeGridFolderItem(
    folder: ResolvedFolder,
    liquidGlassEnabled: Boolean,
    glassIconStyle: GlassIconStyle,
    compact: Boolean,
    loadAppIcon: suspend (AppInfo) -> com.zenith.launcher.util.LoadedAppIcon?,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    enableLongClick: Boolean = true,
    labelFontSize: AppLabelFontSize = AppLabelFontSize.MEDIUM,
    iconSizeOverrideDp: Float? = null,
    spacerOverrideDp: Float? = null,
    unreadCount: Int = 0,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val iconSizeDp = iconSizeOverrideDp ?: labelFontSize.gridIconSizeDp(compact).toFloat()
    val iconSize: Dp = iconSizeDp.dp
    val miniIconSize: Dp = ((iconSizeDp - 12f) / 2f).coerceAtLeast(9f).dp
    val shape = remember(folder.appearance.shape) {
        if (folder.appearance.shape == com.zenith.launcher.model.FolderShape.CARD) {
            RoundedCornerShape(percent = 28)
        } else {
            folder.appearance.shape.toZenithShape()
        }
    }
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.45f
    val glassProminence = folder.appearance.glassTier.toGlassProminence()
    val useGlass = liquidGlassEnabled && glassProminence != null
    val folderTint = folder.appearance.tintArgb?.let { Color(it) }
    val showBadge = folder.appearance.showUnreadBadge && unreadCount > 0

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .fillMaxWidth()
            .springPressScale(
                interactionSource = interactionSource,
                pressedScale = 0.92f,
            )
            .then(
                if (enableLongClick) {
                    Modifier.combinedClickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = onClick,
                        onLongClick = onLongClick,
                    )
                } else {
                    Modifier.clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = onClick,
                    )
                }
            )
            .padding(horizontal = 2.dp, vertical = 2.dp),
    ) {
        val tiltState = com.zenith.launcher.ui.components.LocalGlassTiltState.current
        Box(modifier = Modifier.size(iconSize)) {
            val innerPreview: @Composable androidx.compose.foundation.layout.BoxScope.() -> Unit = {
                val hasOverflow = folder.apps.size > 4
                val preview = if (hasOverflow) folder.apps.take(3) else folder.apps.take(4)
                Column(
                    verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxSize().padding(3.5.dp),
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        preview.getOrNull(0)?.let {
                            AppIconView(app = it, loadIcon = loadAppIcon, size = miniIconSize, glassStyle = GlassIconStyle.STANDARD)
                        } ?: Spacer(modifier = Modifier.size(miniIconSize))
                        preview.getOrNull(1)?.let {
                            AppIconView(app = it, loadIcon = loadAppIcon, size = miniIconSize, glassStyle = GlassIconStyle.STANDARD)
                        } ?: Spacer(modifier = Modifier.size(miniIconSize))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        preview.getOrNull(2)?.let {
                            AppIconView(app = it, loadIcon = loadAppIcon, size = miniIconSize, glassStyle = GlassIconStyle.STANDARD)
                        } ?: Spacer(modifier = Modifier.size(miniIconSize))
                        if (hasOverflow) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(miniIconSize)
                                    .clip(androidx.compose.foundation.shape.CircleShape)
                                    .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.22f)),
                            ) {
                                Text(
                                    text = if (folder.apps.size - 3 > 99) "+99" else "+${folder.apps.size - 3}",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 7.sp,
                                        lineHeight = 8.sp,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    color = MaterialTheme.colorScheme.onBackground,
                                    maxLines = 1,
                                )
                            }
                        } else {
                            preview.getOrNull(3)?.let {
                                AppIconView(app = it, loadIcon = loadAppIcon, size = miniIconSize, glassStyle = GlassIconStyle.STANDARD)
                            } ?: Spacer(modifier = Modifier.size(miniIconSize))
                        }
                    }
                }
            }

            if (useGlass) {
                LiquidGlassSurface(
                    shape = shape,
                    prominence = glassProminence!!,
                    tint = folderTint,
                    enabled = true,
                    interactive = false,
                    modifier = Modifier
                        .fillMaxSize()
                        .drawWithCache {
                            val outline = shape.createOutline(size, layoutDirection, this)
                            val domeRadius = size.maxDimension * 0.56f
                            val domeBaseX = size.width * 0.50f
                            val domeBaseY = size.height * 0.18f
                            val meniscusBrush = Brush.radialGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.34f),
                                    Color.White.copy(alpha = 0.10f),
                                    Color.Transparent,
                                ),
                                center = Offset.Zero,
                                radius = domeRadius,
                            )
                            val rimShader = android.graphics.LinearGradient(
                                0f,
                                0f,
                                size.width.coerceAtLeast(1f),
                                size.height.coerceAtLeast(1f),
                                intArrayOf(
                                    android.graphics.Color.argb((0.78f * 255f).toInt(), 255, 255, 255),
                                    android.graphics.Color.argb((0.24f * 255f).toInt(), 255, 255, 255),
                                    android.graphics.Color.argb((0.42f * 255f).toInt(), 255, 255, 255),
                                ),
                                floatArrayOf(0.0f, 0.45f, 1.0f),
                                android.graphics.Shader.TileMode.CLAMP,
                            )
                            val rimMatrix = android.graphics.Matrix()
                            val rimBrush = androidx.compose.ui.graphics.ShaderBrush(rimShader)
                            val rimStroke = Stroke(width = 1.4.dp.toPx())

                            onDrawWithContent {
                                drawContent()
                                val tilt = tiltState.value
                                drawCircle(
                                    brush = meniscusBrush,
                                    radius = domeRadius,
                                    center = Offset(
                                        domeBaseX + tilt.x * size.width * 0.22f,
                                        domeBaseY + tilt.y * size.height * 0.16f,
                                    ),
                                )
                                rimMatrix.reset()
                                if (tilt.x != 0f || tilt.y != 0f) {
                                    rimMatrix.setRotate(
                                        tilt.x * 32f + tilt.y * 12f,
                                        size.width * 0.5f,
                                        size.height * 0.5f,
                                    )
                                }
                                rimShader.setLocalMatrix(rimMatrix)
                                drawOutline(
                                    outline = outline,
                                    brush = rimBrush,
                                    style = rimStroke,
                                )
                            }
                        },
                    content = innerPreview,
                )
            } else {
                val baseFill = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isDark) 0.78f else 0.90f)
                val fill = if (folderTint != null) {
                    Color(
                        red = baseFill.red * 0.78f + folderTint.red * 0.22f,
                        green = baseFill.green * 0.78f + folderTint.green * 0.22f,
                        blue = baseFill.blue * 0.78f + folderTint.blue * 0.22f,
                        alpha = baseFill.alpha,
                    )
                } else {
                    baseFill
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(shape)
                        .background(fill),
                    content = innerPreview,
                )
            }

            if (showBadge) {
                UnreadGlassDot(
                    count = unreadCount,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 2.dp, y = (-1).dp),
                )
            }
        }

        if (folder.appearance.showLabel) {
            Spacer(modifier = Modifier.height((spacerOverrideDp ?: labelFontSize.spacerDp).dp))

            Text(
                text = folder.name,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = labelFontSize.gridLabelSp(compact).sp,
                    lineHeight = labelFontSize.gridLineHeightSp(compact).sp,
                    fontWeight = FontWeight.SemiBold,
                    shadow = if (isDark) {
                        Shadow(
                            color = Color.Black.copy(alpha = 0.65f),
                            offset = Offset(0f, 1f),
                            blurRadius = 2.5f,
                        )
                    } else {
                        null
                    },
                ),
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.98f),
                textAlign = TextAlign.Center,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/**
 * Expanded Liquid Glass Folder popup overlay with inline rename, add/edit apps,
 * page pin toggle, and ungroup actions.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LiquidGlassFolderOverlay(
    folder: ResolvedFolder,
    liquidGlassEnabled: Boolean,
    glassIconStyle: GlassIconStyle,
    loadAppIcon: suspend (AppInfo) -> com.zenith.launcher.util.LoadedAppIcon?,
    onAppClick: (AppInfo, Rect?) -> Unit,
    onAppLongClick: (AppInfo) -> Unit,
    onRenameFolder: (String) -> Unit,
    onEditApps: () -> Unit,
    onToggleHomePage: (Boolean) -> Unit,
    onDeleteFolder: () -> Unit,
    onDismiss: () -> Unit,
    labelFontSize: AppLabelFontSize = AppLabelFontSize.MEDIUM,
) {
    val haptics = LocalHapticFeedback.current
    var showRenameDialog by remember { mutableStateOf(false) }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.52f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            )
            .padding(horizontal = 24.dp),
    ) {
        LiquidGlassSurface(
            shape = com.zenith.launcher.ui.theme.ZenithShapes.Dialog,
            prominence = LiquidGlassProminence.PROMINENT,
            enabled = liquidGlassEnabled,
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                ),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 18.dp),
            ) {
                // Header: Title + Rename + Add Apps + Close
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { showRenameDialog = true }
                            .padding(vertical = 4.dp, horizontal = 4.dp),
                    ) {
                        Text(
                            text = folder.name,
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Medium,
                            ),
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Rename folder",
                            tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.55f),
                            modifier = Modifier.size(16.dp),
                        )
                    }

                    IconButton(onClick = onEditApps) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Add or remove apps",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close folder",
                            tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.72f),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Folder Apps Grid (3 columns) or clean Empty State
                if (folder.apps.isEmpty()) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                    ) {
                        Text(
                            text = "This folder is empty",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f),
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Tap + above to add apps to \"${folder.name}\"",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        contentPadding = PaddingValues(vertical = 6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 120.dp, max = 340.dp),
                    ) {
                        items(folder.apps, key = { it.componentKey }) { app ->
                            val interactionSource = remember { MutableInteractionSource() }
                            val latestCoords = remember { arrayOfNulls<androidx.compose.ui.layout.LayoutCoordinates>(1) }

                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .onGloballyPositioned { latestCoords[0] = it }
                                    .clip(com.zenith.launcher.ui.theme.ZenithShapes.CardCompact)
                                    .combinedClickable(
                                        interactionSource = interactionSource,
                                        indication = null,
                                        onClick = { onAppClick(app, latestCoords[0]?.takeIf { it.isAttached }?.toAndroidRect()) },
                                        onLongClick = {
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                            onAppLongClick(app)
                                        },
                                    )
                                    .padding(vertical = 4.dp),
                            ) {
                                AppIconView(
                                    app = app,
                                    loadIcon = loadAppIcon,
                                    size = labelFontSize.gridIconSizeDp(compact = false).dp,
                                    glassStyle = GlassIconStyle.STANDARD,
                                )
                                Spacer(modifier = Modifier.height(5.dp))
                                Text(
                                    text = app.displayLabel,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontSize = labelFontSize.gridLabelSp(compact = false).sp,
                                        lineHeight = labelFontSize.gridLineHeightSp(compact = false).sp,
                                        fontWeight = FontWeight.Medium,
                                    ),
                                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.96f),
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.12f))
                Spacer(modifier = Modifier.height(8.dp))

                // Footer controls: Pin to Main Home Page + Ungroup folder
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    TextButton(onClick = { onToggleHomePage(!folder.onHomePage) }) {
                        Icon(
                            imageVector = Icons.Rounded.Home,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (folder.onHomePage) "On Main Home" else "Move to Main Home")
                    }

                    TextButton(onClick = onDeleteFolder) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Ungroup", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }

    if (showRenameDialog) {
        var draftName by remember(folder.id, folder.name) { mutableStateOf(folder.name) }
        com.zenith.launcher.ui.components.LiquidGlassDialog(
            title = "Rename Folder",
            subtitle = "Choose a clear name for this group",
            icon = Icons.Rounded.Edit,
            liquidGlassEnabled = liquidGlassEnabled,
            onDismissRequest = { showRenameDialog = false },
            actions = {
                com.zenith.launcher.ui.components.LiquidGlassDialogButton(
                    label = "Cancel",
                    onClick = { showRenameDialog = false },
                )
                com.zenith.launcher.ui.components.LiquidGlassDialogButton(
                    label = "Save",
                    primary = true,
                    enabled = draftName.trim().isNotEmpty(),
                    onClick = {
                        val trimmed = draftName.trim()
                        if (trimmed.isNotEmpty()) onRenameFolder(trimmed)
                        showRenameDialog = false
                    },
                )
            },
        ) {
            com.zenith.launcher.ui.components.LiquidGlassTextField(
                value = draftName,
                onValueChange = { draftName = it },
                label = "Folder name",
                placeholder = "e.g. Banking, Fitness, Social",
            )
        }
    }
}

/**
 * Cohesive Liquid Glass submenu shown when long-pressing an app -> "Move to Folder".
 */
@Composable
fun MoveToFolderDialog(
    app: AppInfo,
    folders: List<ResolvedFolder>,
    suggestedFolders: List<SuggestedFolder>,
    onMoveToFolder: (ResolvedFolder) -> Unit,
    onRemoveFromFolder: () -> Unit,
    onCreateNewFolder: () -> Unit,
    onAcceptSuggestion: (SuggestedFolder) -> Unit,
    onDismiss: () -> Unit,
    liquidGlassEnabled: Boolean = true,
) {
    val currentFolder = folders.firstOrNull { f -> f.apps.any { it.componentKey == app.componentKey } }

    com.zenith.launcher.ui.components.LiquidGlassDialog(
        title = "Group \"${app.displayLabel}\"",
        subtitle = "Move into a folder or create a new one",
        icon = Icons.Rounded.Folder,
        liquidGlassEnabled = liquidGlassEnabled,
        onDismissRequest = onDismiss,
        actions = {
            com.zenith.launcher.ui.components.LiquidGlassDialogButton(
                label = "Cancel",
                onClick = onDismiss,
            )
            com.zenith.launcher.ui.components.LiquidGlassDialogButton(
                label = "+ New Folder",
                primary = true,
                onClick = onCreateNewFolder,
            )
        },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (currentFolder != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.error.copy(alpha = 0.14f))
                        .clickable(onClick = onRemoveFromFolder)
                        .padding(vertical = 11.dp, horizontal = 12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FolderOff,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "Remove from \"${currentFolder.name}\"",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }

            if (folders.isNotEmpty()) {
                Text(
                    text = "Existing Folders",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    folders.forEach { folder ->
                        val alreadyHere = folder.id == currentFolder?.id
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.06f))
                                .clickable(enabled = !alreadyHere) { onMoveToFolder(folder) }
                                .padding(vertical = 11.dp, horizontal = 12.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Folder,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary.copy(
                                    alpha = if (alreadyHere) 0.45f else 1f,
                                ),
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = "${folder.name} (${folder.apps.size} apps)",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onBackground.copy(
                                    alpha = if (alreadyHere) 0.45f else 0.96f,
                                ),
                            )
                        }
                    }
                }
            } else {
                Text(
                    text = "No folders yet. Tap \"+ New Folder\" to create your first group.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // Offer relevant smart category suggestion if this app matches one
            val matchingSuggestion = suggestedFolders.firstOrNull { suggestion ->
                suggestion.apps.any { it.componentKey == app.componentKey }
            }
            if (matchingSuggestion != null) {
                HorizontalDivider(color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.12f))
                Text(
                    text = "Quick Group Suggestion",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                        .clickable { onAcceptSuggestion(matchingSuggestion) }
                        .padding(vertical = 11.dp, horizontal = 12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "Group ${matchingSuggestion.apps.size} apps into \"${matchingSuggestion.name}\"",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }
            }
        }
    }
}

/**
 * Cohesive Liquid Glass Folder Creator / Editor submenu with quick category chips
 * (Banking, Fitness, Social, etc.) and instant search across all visible apps.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FolderEditorDialog(
    title: String,
    initialName: String,
    initialSelectedKeys: Set<String>,
    initialOnHomePage: Boolean,
    showHomePageToggle: Boolean,
    allVisibleApps: List<AppInfo>,
    loadAppIcon: suspend (AppInfo) -> com.zenith.launcher.util.LoadedAppIcon?,
    onSave: (name: String, selectedKeys: List<String>, onHomePage: Boolean) -> Unit,
    onDismiss: () -> Unit,
    liquidGlassEnabled: Boolean = true,
) {
    var folderName by remember(title, initialName) { mutableStateOf(initialName) }
    var search by remember(title) { mutableStateOf("") }
    var selectedKeys by remember(title, initialSelectedKeys) { mutableStateOf(initialSelectedKeys) }
    var onHomePage by remember(title, initialOnHomePage) { mutableStateOf(initialOnHomePage) }

    val presets = listOf("Banking", "Fitness", "Social", "Work", "Media", "Shopping")
    val filteredApps = remember(allVisibleApps, search, selectedKeys) {
        val q = search.trim().lowercase()
        allVisibleApps
            .filter { q.isEmpty() || it.displayLabel.lowercase().contains(q) || it.packageName.lowercase().contains(q) }
            .sortedWith(
                compareByDescending<AppInfo> { it.componentKey in selectedKeys }
                    .thenBy { it.displayLabel.lowercase() }
            )
    }

    com.zenith.launcher.ui.components.LiquidGlassDialog(
        title = title,
        subtitle = "Name your folder and tap apps to include",
        icon = Icons.Rounded.Folder,
        liquidGlassEnabled = liquidGlassEnabled,
        onDismissRequest = onDismiss,
        actions = {
            com.zenith.launcher.ui.components.LiquidGlassDialogButton(
                label = "Cancel",
                onClick = onDismiss,
            )
            com.zenith.launcher.ui.components.LiquidGlassDialogButton(
                label = "Save (${selectedKeys.size})",
                primary = true,
                enabled = folderName.isNotBlank() && selectedKeys.isNotEmpty(),
                onClick = { onSave(folderName.trim(), selectedKeys.toList(), onHomePage) },
            )
        },
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            com.zenith.launcher.ui.components.LiquidGlassTextField(
                value = folderName,
                onValueChange = { folderName = it },
                label = "Folder name",
                placeholder = "e.g. Banking",
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                presets.forEach { preset ->
                    FilterChip(
                        selected = folderName.equals(preset, ignoreCase = true),
                        onClick = { folderName = preset },
                        label = {
                            Text(
                                text = preset,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Medium,
                            )
                        },
                    )
                }
            }

            if (showHomePageToggle) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.06f))
                        .clickable { onHomePage = !onHomePage }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = "Show on Main Home Screen",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Switch(checked = onHomePage, onCheckedChange = { onHomePage = it })
                }
            }

            com.zenith.launcher.ui.components.LiquidGlassTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = "Search apps (${selectedKeys.size} selected)…",
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 150.dp, max = 240.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                items(filteredApps, key = { it.componentKey }) { app ->
                    val isSelected = app.componentKey in selectedKeys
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
                                selectedKeys = if (isSelected) {
                                    selectedKeys - app.componentKey
                                } else {
                                    selectedKeys + app.componentKey
                                }
                            }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                    ) {
                        Icon(
                            imageVector = if (isSelected) {
                                Icons.Rounded.CheckCircle
                            } else {
                                Icons.Rounded.RadioButtonUnchecked
                            },
                            contentDescription = null,
                            tint = if (isSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        AppIconView(app = app, loadIcon = loadAppIcon, size = 28.dp)
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = app.displayLabel,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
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
