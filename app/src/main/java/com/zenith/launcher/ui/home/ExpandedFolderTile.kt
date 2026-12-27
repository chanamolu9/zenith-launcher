package com.zenith.launcher.ui.home

import android.graphics.Rect
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenith.launcher.model.AppInfo
import com.zenith.launcher.model.AppLabelFontSize
import com.zenith.launcher.model.FolderGlassTier
import com.zenith.launcher.model.FolderShape
import com.zenith.launcher.model.FolderStyle
import com.zenith.launcher.model.GlassIconStyle
import com.zenith.launcher.model.ResolvedFolder
import com.zenith.launcher.ui.components.AppIconView
import com.zenith.launcher.ui.components.LiquidGlassProminence
import com.zenith.launcher.ui.components.LiquidGlassSurface
import com.zenith.launcher.ui.components.springPressScale
import com.zenith.launcher.ui.components.toAndroidRect
import com.zenith.launcher.ui.theme.ZenithShapes
import com.zenith.launcher.util.LoadedAppIcon

/** Maps unified [FolderShape] to Zenith's exact shape token scale. */
fun FolderShape.toZenithShape(): Shape = when (this) {
    FolderShape.ROW -> ZenithShapes.CardCompact
    FolderShape.CARD -> ZenithShapes.Section
    FolderShape.SHEET -> ZenithShapes.Dialog
    FolderShape.PILL -> ZenithShapes.Pill
}

/** Maps [FolderGlassTier] to a single-layer [LiquidGlassProminence], or null for flat tonal backing. */
fun FolderGlassTier.toGlassProminence(): LiquidGlassProminence? = when (this) {
    FolderGlassTier.FLAT -> null
    FolderGlassTier.CLEAR -> LiquidGlassProminence.CLEAR
    FolderGlassTier.SUBTLE -> LiquidGlassProminence.SUBTLE
    FolderGlassTier.REGULAR -> LiquidGlassProminence.REGULAR
    FolderGlassTier.PROMINENT -> LiquidGlassProminence.PROMINENT
}

/**
 * Renders an enlarged OnePlus-style folder (`LARGE_2X2`, `LARGE_3X3`, `FEATURED_1_PLUS_4`,
 * or `HORIZONTAL_PILL`) with:
 * - Single glass layer (or flat tonal fill when `FolderGlassTier.FLAT`)
 * - Strictly flat inner icons (`GlassIconStyle.STANDARD`, zero glass-on-glass)
 * - Direct-tap launch when `directLaunchEnabled` is on, plus a subtle expand corner badge
 *   with a minimum 48 dp invisible hit target
 * - `+N` overflow badge when there are more apps than visible slots
 * - Tile-anchored unread badge respecting `showUnreadBadge`
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ExpandedFolderTile(
    folder: ResolvedFolder,
    liquidGlassEnabled: Boolean,
    loadAppIcon: suspend (AppInfo) -> LoadedAppIcon?,
    unreadCount: Int,
    onOpenFolder: () -> Unit,
    onAppClick: (AppInfo, Rect?) -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    enableLongClick: Boolean = true,
    labelFontSize: AppLabelFontSize = AppLabelFontSize.MEDIUM,
) {
    val appearance = folder.appearance
    val style = appearance.style
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.45f
    val shape = remember(appearance.shape, style) {
        if (style == FolderStyle.HORIZONTAL_PILL && appearance.shape == FolderShape.CARD) {
            ZenithShapes.Pill
        } else {
            appearance.shape.toZenithShape()
        }
    }
    val prominence = appearance.glassTier.toGlassProminence()
    val useGlass = liquidGlassEnabled && prominence != null
    val tintColor = appearance.tintArgb?.let { Color(it) }
    val showBadge = appearance.showUnreadBadge && unreadCount > 0
    val interactionSource = remember { MutableInteractionSource() }

    val hasOverflow = when (style) {
        FolderStyle.LARGE_3X3 -> folder.apps.size > 9
        FolderStyle.FEATURED_1_PLUS_4 -> folder.apps.size > 5
        FolderStyle.HORIZONTAL_PILL, FolderStyle.LARGE_2X2, FolderStyle.COMPACT_2X2 -> folder.apps.size > 4
    }
    val showInlineExpandChip = appearance.directLaunchEnabled && !hasOverflow && style != FolderStyle.HORIZONTAL_PILL

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 2.dp, vertical = 2.dp),
    ) {
        BoxWithConstraints(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            val shouldClampAspect = style != FolderStyle.HORIZONTAL_PILL
            var surfaceWidth = maxWidth
            var surfaceHeight = maxHeight
            if (shouldClampAspect) {
                val allocatedAspect = maxHeight / maxWidth
                if (allocatedAspect < 0.95f) {
                    surfaceWidth = (maxHeight / 0.95f).coerceAtMost(maxWidth)
                } else if (allocatedAspect > 1.18f) {
                    surfaceHeight = (maxWidth * 1.18f).coerceAtMost(maxHeight)
                }
            }

            val surfaceModifier = Modifier
                .fillMaxSize()
                .then(
                    if (!useGlass) {
                        val base = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isDark) 0.72f else 0.86f)
                        val tinted = if (tintColor != null) {
                            Color(
                                red = base.red * 0.80f + tintColor.red * 0.20f,
                                green = base.green * 0.80f + tintColor.green * 0.20f,
                                blue = base.blue * 0.80f + tintColor.blue * 0.20f,
                                alpha = base.alpha,
                            )
                        } else {
                            base
                        }
                        Modifier
                            .clip(shape)
                            .background(tinted)
                            .border(1.dp, MaterialTheme.colorScheme.onBackground.copy(alpha = 0.10f), shape)
                    } else {
                        Modifier
                    },
                )
                .then(
                    if (enableLongClick) {
                        Modifier.combinedClickable(
                            interactionSource = interactionSource,
                            indication = null,
                            onClick = onOpenFolder,
                            onLongClick = onLongClick,
                        )
                    } else {
                        Modifier.clickable(
                            interactionSource = interactionSource,
                            indication = null,
                            onClick = onOpenFolder,
                        )
                    },
                )

            val content: @Composable BoxScope.() -> Unit = {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(
                            horizontal = if (style == FolderStyle.HORIZONTAL_PILL) 12.dp else 10.dp,
                            vertical = if (style == FolderStyle.HORIZONTAL_PILL) 6.dp else 10.dp,
                        ),
                ) {
                    BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        val contentWidth = maxWidth
                        val contentHeight = maxHeight
                        val large2x2IconSize =
                            ((minOf(contentWidth, contentHeight) / 2f) * 0.52f).coerceIn(36.dp, 64.dp)
                        val large3x3IconSize =
                            ((minOf(contentWidth, contentHeight) / 3f) * 0.48f).coerceIn(24.dp, 46.dp)
                        val laneContentWidth = (contentWidth - 8.dp).coerceAtLeast(0.dp)
                        val heroLaneWidth = laneContentWidth * (1.1f / 2.1f)
                        val rightLaneWidth = laneContentWidth * (1f / 2.1f)
                        val featuredHeroIconSize =
                            (minOf(heroLaneWidth, contentHeight) * 0.54f).coerceIn(38.dp, 66.dp)
                        val featuredSatelliteWidth = ((rightLaneWidth - 6.dp) / 2f).coerceAtLeast(0.dp)
                        val featuredSatelliteHeight = ((contentHeight - 6.dp) / 2f).coerceAtLeast(0.dp)
                        val featuredSatelliteIconSize =
                            (minOf(featuredSatelliteWidth, featuredSatelliteHeight) * 0.62f).coerceIn(20.dp, 36.dp)
                        val pillIconSize =
                            minOf(contentHeight * 0.50f, contentWidth / 6f).coerceIn(24.dp, 40.dp)

                        when (style) {
                            FolderStyle.HORIZONTAL_PILL -> HorizontalPillSlots(
                                folderId = folder.id,
                                folderName = folder.name,
                                apps = folder.apps,
                                iconSize = pillIconSize,
                                directLaunch = appearance.directLaunchEnabled,
                                enableLongClick = enableLongClick,
                                loadAppIcon = loadAppIcon,
                                onAppClick = onAppClick,
                                onOpenFolder = onOpenFolder,
                                onLongClick = onLongClick,
                            )
                            FolderStyle.LARGE_3X3 -> MatrixSlots(
                                apps = folder.apps,
                                gridSize = 3,
                                iconSize = large3x3IconSize,
                                directLaunch = appearance.directLaunchEnabled,
                                enableLongClick = enableLongClick,
                                loadAppIcon = loadAppIcon,
                                onAppClick = onAppClick,
                                onOpenFolder = onOpenFolder,
                                onLongClick = onLongClick,
                            )
                            FolderStyle.FEATURED_1_PLUS_4 -> FeaturedOnePlusFourSlots(
                                apps = folder.apps,
                                heroIconSize = featuredHeroIconSize,
                                satelliteIconSize = featuredSatelliteIconSize,
                                directLaunch = appearance.directLaunchEnabled,
                                enableLongClick = enableLongClick,
                                loadAppIcon = loadAppIcon,
                                onAppClick = onAppClick,
                                onOpenFolder = onOpenFolder,
                                onLongClick = onLongClick,
                            )
                            FolderStyle.LARGE_2X2, FolderStyle.COMPACT_2X2 -> MatrixSlots(
                                apps = folder.apps,
                                gridSize = 2,
                                iconSize = large2x2IconSize,
                                directLaunch = appearance.directLaunchEnabled,
                                enableLongClick = enableLongClick,
                                loadAppIcon = loadAppIcon,
                                onAppClick = onAppClick,
                                onOpenFolder = onOpenFolder,
                                onLongClick = onLongClick,
                            )
                        }
                    }

                    // Non-overlapping footer expand control only when label is hidden and no overflow pill exists.
                    if (showInlineExpandChip && !appearance.showLabel) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp)
                                .height(20.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.12f))
                                .testTag("expand_folder_${folder.id}")
                                .semantics { contentDescription = "Expand ${folder.name}" }
                                .clickable(onClick = onOpenFolder),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.OpenInFull,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.82f),
                                modifier = Modifier.size(11.dp),
                            )
                        }
                    }
                }
            }

            Box(modifier = Modifier.size(width = surfaceWidth, height = surfaceHeight)) {
                if (useGlass) {
                    LiquidGlassSurface(
                        shape = shape,
                        prominence = prominence!!,
                        tint = tintColor,
                        enabled = true,
                        interactive = false,
                        modifier = surfaceModifier,
                        content = content,
                    )
                } else {
                    Box(modifier = surfaceModifier, content = content)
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
        }

        if (appearance.showLabel && style != FolderStyle.HORIZONTAL_PILL) {
            Spacer(modifier = Modifier.height(labelFontSize.spacerDp.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .then(
                        if (showInlineExpandChip) {
                            Modifier
                                .testTag("expand_folder_${folder.id}")
                                .semantics { contentDescription = "Expand ${folder.name}" }
                                .clickable(onClick = onOpenFolder)
                        } else {
                            Modifier.clickable(onClick = onOpenFolder)
                        },
                    )
                    .padding(horizontal = 4.dp, vertical = 1.dp),
            ) {
                Text(
                    text = folder.name,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontSize = labelFontSize.gridLabelSp(compact = false).sp,
                        lineHeight = labelFontSize.gridLineHeightSp(compact = false).sp,
                        fontWeight = FontWeight.SemiBold,
                        shadow = if (isDark) {
                            Shadow(Color.Black.copy(alpha = 0.65f), Offset(0f, 1f), 2.5f)
                        } else {
                            null
                        },
                    ),
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.98f),
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (showInlineExpandChip) {
                    Spacer(modifier = Modifier.width(3.dp))
                    Icon(
                        imageVector = Icons.Rounded.OpenInFull,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.72f),
                        modifier = Modifier.size(10.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun MatrixSlots(
    apps: List<AppInfo>,
    gridSize: Int,
    iconSize: Dp,
    directLaunch: Boolean,
    enableLongClick: Boolean,
    loadAppIcon: suspend (AppInfo) -> LoadedAppIcon?,
    onAppClick: (AppInfo, Rect?) -> Unit,
    onOpenFolder: () -> Unit,
    onLongClick: () -> Unit,
) {
    val capacity = gridSize * gridSize
    val hasOverflow = apps.size > capacity
    val visibleSlots = if (hasOverflow) capacity - 1 else capacity
    val overflowCount = (apps.size - visibleSlots).coerceAtLeast(0)

    Column(
        verticalArrangement = Arrangement.SpaceEvenly,
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxSize(),
    ) {
        for (row in 0 until gridSize) {
            Row(
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                for (col in 0 until gridSize) {
                    val slotIdx = row * gridSize + col
                    val app = apps.getOrNull(slotIdx)
                    when {
                        hasOverflow && slotIdx == capacity - 1 -> OverflowPillSlot(
                            count = overflowCount,
                            size = iconSize,
                            onClick = onOpenFolder,
                        )
                        app != null -> FolderDirectAppIcon(
                            app = app,
                            size = iconSize,
                            directLaunch = directLaunch,
                            enableLongClick = enableLongClick,
                            loadAppIcon = loadAppIcon,
                            onAppClick = onAppClick,
                            onOpenFolder = onOpenFolder,
                            onLongClick = onLongClick,
                        )
                        else -> Spacer(modifier = Modifier.size(iconSize))
                    }
                }
            }
        }
    }
}

@Composable
private fun FeaturedOnePlusFourSlots(
    apps: List<AppInfo>,
    heroIconSize: Dp,
    satelliteIconSize: Dp,
    directLaunch: Boolean,
    enableLongClick: Boolean,
    loadAppIcon: suspend (AppInfo) -> LoadedAppIcon?,
    onAppClick: (AppInfo, Rect?) -> Unit,
    onOpenFolder: () -> Unit,
    onLongClick: () -> Unit,
) {
    val hero = apps.getOrNull(0)
    val rest = apps.drop(1)
    val hasOverflow = rest.size > 4
    val overflowCount = (rest.size - 3).coerceAtLeast(0)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .weight(1.1f)
                .fillMaxHeight(),
        ) {
            if (hero != null) {
                FolderDirectAppIcon(
                    app = hero,
                    size = heroIconSize,
                    directLaunch = directLaunch,
                    enableLongClick = enableLongClick,
                    loadAppIcon = loadAppIcon,
                    onAppClick = onAppClick,
                    onOpenFolder = onOpenFolder,
                    onLongClick = onLongClick,
                )
            }
        }
        Column(
            verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.weight(1f),
        ) {
            for (row in 0 until 2) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (col in 0 until 2) {
                        val idx = row * 2 + col
                        val app = rest.getOrNull(idx)
                        when {
                            hasOverflow && idx == 3 -> OverflowPillSlot(
                                count = overflowCount,
                                size = satelliteIconSize,
                                onClick = onOpenFolder,
                            )
                            app != null -> FolderDirectAppIcon(
                                app = app,
                                size = satelliteIconSize,
                                directLaunch = directLaunch,
                                enableLongClick = enableLongClick,
                                loadAppIcon = loadAppIcon,
                                onAppClick = onAppClick,
                                onOpenFolder = onOpenFolder,
                                onLongClick = onLongClick,
                            )
                            else -> Spacer(modifier = Modifier.size(satelliteIconSize))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HorizontalPillSlots(
    folderId: String,
    folderName: String,
    apps: List<AppInfo>,
    iconSize: Dp,
    directLaunch: Boolean,
    enableLongClick: Boolean,
    loadAppIcon: suspend (AppInfo) -> LoadedAppIcon?,
    onAppClick: (AppInfo, Rect?) -> Unit,
    onOpenFolder: () -> Unit,
    onLongClick: () -> Unit,
) {
    val maxSlots = 4
    val hasOverflow = apps.size > maxSlots
    val visibleCount = if (hasOverflow) maxSlots - 1 else maxSlots

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceEvenly,
        modifier = Modifier.fillMaxSize(),
    ) {
        for (i in 0 until visibleCount) {
            val app = apps.getOrNull(i)
            if (app != null) {
                FolderDirectAppIcon(
                    app = app,
                    size = iconSize,
                    directLaunch = directLaunch,
                    enableLongClick = enableLongClick,
                    loadAppIcon = loadAppIcon,
                    onAppClick = onAppClick,
                    onOpenFolder = onOpenFolder,
                    onLongClick = onLongClick,
                )
            }
        }
        if (hasOverflow) {
            val overflowCount = (apps.size - visibleCount).coerceAtLeast(0)
            OverflowPillSlot(count = overflowCount, size = iconSize, onClick = onOpenFolder)
        } else if (directLaunch) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.12f))
                    .testTag("expand_folder_$folderId")
                    .semantics { contentDescription = "Expand $folderName" }
                    .clickable(onClick = onOpenFolder),
            ) {
                Icon(
                    imageVector = Icons.Rounded.OpenInFull,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.82f),
                    modifier = Modifier.size(12.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FolderDirectAppIcon(
    app: AppInfo,
    size: Dp,
    directLaunch: Boolean,
    enableLongClick: Boolean,
    loadAppIcon: suspend (AppInfo) -> LoadedAppIcon?,
    onAppClick: (AppInfo, Rect?) -> Unit,
    onOpenFolder: () -> Unit,
    onLongClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val latestCoords = remember { arrayOfNulls<androidx.compose.ui.layout.LayoutCoordinates>(1) }
    val clickAction = {
        if (directLaunch) {
            onAppClick(app, latestCoords[0]?.takeIf { it.isAttached }?.toAndroidRect())
        } else {
            onOpenFolder()
        }
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(size)
            .semantics { contentDescription = app.displayLabel }
            .onGloballyPositioned { latestCoords[0] = it }
            .springPressScale(interactionSource = interactionSource, pressedScale = 0.90f)
            .then(
                if (enableLongClick) {
                    Modifier.combinedClickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = clickAction,
                        onLongClick = onLongClick,
                    )
                } else {
                    Modifier.clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = clickAction,
                    )
                },
            ),
    ) {
        AppIconView(
            app = app,
            loadIcon = loadAppIcon,
            size = size,
            glassStyle = GlassIconStyle.STANDARD, // No glass-on-glass inside folders
        )
    }
}

@Composable
private fun OverflowPillSlot(
    count: Int,
    size: Dp,
    onClick: () -> Unit,
) {
    val label = if (count > 99) "+99" else "+$count"
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.14f))
            .testTag("folder_overflow_pill")
            .semantics { contentDescription = "Show $count more apps" }
            .clickable(onClick = onClick),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = if (size >= 34.dp) 11.sp else 9.sp,
                fontWeight = FontWeight.Bold,
            ),
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
        )
    }
}
