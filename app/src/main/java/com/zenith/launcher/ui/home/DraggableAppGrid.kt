package com.zenith.launcher.ui.home

import android.graphics.Rect
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.zIndex
import com.zenith.launcher.model.AppInfo
import com.zenith.launcher.model.AppLabelFontSize
import com.zenith.launcher.model.GlassIconStyle
import com.zenith.launcher.model.HomeGridItem
import com.zenith.launcher.model.ResolvedFolder
import com.zenith.launcher.ui.components.AppIconView
import com.zenith.launcher.ui.components.LiquidGlassProminence
import com.zenith.launcher.ui.components.LiquidGlassSurface
import com.zenith.launcher.ui.components.springPressScale
import com.zenith.launcher.ui.components.toAndroidRect
import com.zenith.launcher.util.HomeGestureEngine
import com.zenith.launcher.util.LoadedAppIcon
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.hypot

/**
 * Interactive Liquid Glass Home Grid supporting:
 * - Single tap to launch an app or open a folder
 * - Long-press & release without dragging to open App Actions / Folder Editor
 * - Long-press & drag to smoothly rearrange apps & folders
 * - Drop an app directly onto an existing folder to add it to that folder
 * - Dwell & drop an app onto the center of another app to group both into a new folder
 * - Hold near the left/right screen edge while dragging to move an item across pages
 * - Optional subtle unread notification indicator dots
 */
@Composable
fun DraggableHomeGrid(
    items: List<HomeGridItem>,
    columns: Int,
    showIcons: Boolean,
    glassEnabled: Boolean,
    glassIconStyle: GlassIconStyle,
    labelFontSize: AppLabelFontSize = AppLabelFontSize.MEDIUM,
    targetRows: Int = 6,
    verticalSpacingDp: Int = 10,
    unreadCounts: Map<String, Int> = emptyMap(),
    canMoveToPrevPage: Boolean = false,
    canMoveToNextPage: Boolean = false,
    prevPageLabel: String = "Prev Page",
    nextPageLabel: String = "Next Page",
    loadAppIcon: suspend (AppInfo) -> LoadedAppIcon?,
    onAppClick: (AppInfo, Rect?) -> Unit,
    onAppLongClick: (AppInfo) -> Unit,
    onFolderClick: (ResolvedFolder) -> Unit,
    onFolderLongClick: (ResolvedFolder) -> Unit,
    onOrderCommitted: (List<String>) -> Unit,
    onDropAppIntoFolder: (AppInfo, ResolvedFolder) -> Unit = { _, _ -> },
    onDropAppOntoApp: (AppInfo, AppInfo) -> Unit = { _, _ -> },
    onTransferItemToPage: (HomeGridItem, Int) -> Unit = { _, _ -> },
    onDraggingStateChanged: (Boolean) -> Unit,
    isOverlayOpen: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val gridState = rememberLazyGridState()
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val dragSlopPx = with(density) { 14.dp.toPx() }
    val edgeZonePx = with(density) { 28.dp.toPx() }

    var gridWidthPx by remember { mutableIntStateOf(1) }
    var localItems by remember { mutableStateOf(items) }
    var draggingKey by remember { mutableStateOf<String?>(null) }
    var dragTranslation by remember { mutableStateOf(Offset.Zero) }
    var pointerPosition by remember { mutableStateOf(Offset.Zero) }
    var totalDragTravel by remember { mutableFloatStateOf(0f) }
    var didReorder by remember { mutableStateOf(false) }

    // Drop-to-folder merge state. hoverCandidateKey tracks the app cell under the
    // pointer's bullseye; the LaunchedEffect below is the single place that arms
    // armedMergeTargetKey after the dwell delay (it keeps running even when the
    // finger is stationary and onDrag stops firing).
    var hoverCandidateKey by remember { mutableStateOf<String?>(null) }
    var armedMergeTargetKey by remember { mutableStateOf<String?>(null) }

    // Long-press actions open on release, once it is clear the hold never became a drag.
    // Cells see the release before the grid's drag detector resets its state.
    val gridScope = androidx.compose.runtime.rememberCoroutineScope()
    val latestIsOverlayOpen by rememberUpdatedState(isOverlayOpen)
    fun requestLongPress(action: () -> Unit) {
        if (latestIsOverlayOpen || didReorder || totalDragTravel >= dragSlopPx) return
        gridScope.launch { action() }
    }

    // Cross-page edge transfer state (-1 = prev page, 0 = none, +1 = next page)
    var edgeTransferDir by remember { mutableIntStateOf(0) }

    val latestOnAppLongClick by rememberUpdatedState(onAppLongClick)
    val latestOnFolderLongClick by rememberUpdatedState(onFolderLongClick)
    val latestOnOrderCommitted by rememberUpdatedState(onOrderCommitted)
    val latestOnDropAppIntoFolder by rememberUpdatedState(onDropAppIntoFolder)
    val latestOnDropAppOntoApp by rememberUpdatedState(onDropAppOntoApp)
    val latestOnTransferItemToPage by rememberUpdatedState(onTransferItemToPage)
    val latestOnDraggingChanged by rememberUpdatedState(onDraggingStateChanged)
    val latestCanPrev by rememberUpdatedState(canMoveToPrevPage)
    val latestCanNext by rememberUpdatedState(canMoveToNextPage)

    // Keep local list synchronized and recover cleanly if items mutate or an overlay opens mid-drag
    LaunchedEffect(items, draggingKey, isOverlayOpen) {
        val visibleKeys = items.map { it.stableKey }.toSet()
        if (HomeGestureEngine.shouldResetDragState(draggingKey, visibleKeys, isOverlayOpen)) {
            draggingKey = null
            dragTranslation = Offset.Zero
            totalDragTravel = 0f
            didReorder = false
            hoverCandidateKey = null
            armedMergeTargetKey = null
            edgeTransferDir = 0
            latestOnDraggingChanged(false)
            localItems = items
        } else if (draggingKey == null) {
            localItems = items
        }
    }

    // Never leave parent pager/gestures locked if this grid leaves composition mid-drag
    DisposableEffect(Unit) {
        onDispose {
            if (draggingKey != null) {
                latestOnDraggingChanged(false)
            }
        }
    }

    LaunchedEffect(hoverCandidateKey, draggingKey) {
        val candidate = hoverCandidateKey
        val active = draggingKey
        if (candidate == null || active == null || candidate == active) return@LaunchedEffect
        kotlinx.coroutines.delay(340L)
        if (hoverCandidateKey == candidate && draggingKey == active && armedMergeTargetKey != candidate) {
            armedMergeTargetKey = candidate
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    // Outline of the cells the lifted item will land in when released.
    val showDropOutline = draggingKey != null && armedMergeTargetKey == null && edgeTransferDir == 0
    val outlineColor = MaterialTheme.colorScheme.primary

    val mergeTargetItem = armedMergeTargetKey?.let { key ->
        localItems.firstOrNull { it.stableKey == key }
    }

    androidx.compose.foundation.layout.BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { gridWidthPx = it.width.coerceAtLeast(1) },
    ) {
        val compact = columns >= 4
        val fontScale = LocalDensity.current.fontScale
        val metrics = remember(maxHeight, targetRows, compact, labelFontSize, verticalSpacingDp, fontScale, showIcons) {
            com.zenith.launcher.model.computeAdaptiveGridMetrics(
                availableHeightDp = maxHeight.value,
                targetRows = targetRows,
                compact = compact,
                labelFontSize = labelFontSize,
                preferredGapDp = verticalSpacingDp.toFloat(),
                fontScale = fontScale,
                showIcons = showIcons,
            )
        }

        val hasExpandedFolders = remember(localItems) {
            localItems.any { it is HomeGridItem.Folder && it.folder.appearance.style.isExpanded }
        }

        if (hasExpandedFolders) {
            val safeCols = columns.coerceIn(3, 5)
            val safeRows = targetRows.coerceIn(2, 9)
            val allPlacements = remember(localItems, safeCols, safeRows) {
                com.zenith.launcher.util.HomeGridPlacementEngine.packAllRows(
                    items = localItems,
                    columns = safeCols,
                    preferredRows = safeRows,
                )
            }
            val totalRows = remember(allPlacements, safeRows) {
                (allPlacements.maxOfOrNull { it.y + it.spanY } ?: safeRows).coerceAtLeast(1)
            }
            val visibleRowCount = totalRows.coerceAtMost(safeRows)
            val hGapDp = 8.dp
            val vGapDp = metrics.verticalGapDp.dp
            val cellWidthDp = ((maxWidth - hGapDp * (safeCols - 1)) / safeCols).coerceAtLeast(48.dp)
            val viewportCellHeightDp =
                ((maxHeight - 6.dp) - vGapDp * (visibleRowCount - 1)) / visibleRowCount
            val squareCellHeightCapDp = cellWidthDp + (hGapDp - vGapDp) / 2
            val cellHeightDp = viewportCellHeightDp
                .coerceAtMost(squareCellHeightCapDp)
                .coerceAtLeast(56.dp)
            val contentHeightDp = cellHeightDp * totalRows + vGapDp * (totalRows - 1)
            val hGapPx = with(density) { hGapDp.toPx() }
            val vGapPx = with(density) { vGapDp.toPx() }
            val cellWidthPx = with(density) { cellWidthDp.toPx() }
            val cellHeightPx = with(density) { cellHeightDp.toPx() }
            val topPadPx = with(density) { 2.dp.toPx() }
            val scrollState = rememberScrollState()

            val latestPlacements by rememberUpdatedState(allPlacements)
            val latestCellWidthPx by rememberUpdatedState(cellWidthPx)
            val latestCellHeightPx by rememberUpdatedState(cellHeightPx)
            val latestHGapPx by rememberUpdatedState(hGapPx)
            val latestVGapPx by rememberUpdatedState(vGapPx)
            val latestTopPadPx by rememberUpdatedState(topPadPx)

            fun rectFor(p: com.zenith.launcher.util.HomeGridPlacement): androidx.compose.ui.geometry.Rect {
                val cw = latestCellWidthPx
                val ch = latestCellHeightPx
                val hg = latestHGapPx
                val vg = latestVGapPx
                val left = p.x * (cw + hg)
                val top = latestTopPadPx + p.y * (ch + vg)
                val w = p.spanX * cw + (p.spanX - 1) * hg
                val h = p.spanY * ch + (p.spanY - 1) * vg
                return androidx.compose.ui.geometry.Rect(left, top, left + w, top + h)
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(state = scrollState, enabled = draggingKey == null),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(contentHeightDp + 6.dp)
                        .padding(top = 2.dp, bottom = 4.dp)
                        .drawBehind {
                            if (!showDropOutline) return@drawBehind
                            allPlacements.firstOrNull { it.stableKey == draggingKey }
                                ?.let { drawDropOutline(rectFor(it).translate(0f, -topPadPx), outlineColor) }
                        }
                        .pointerInput(Unit) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = { startOffset ->
                                    val hit = latestPlacements.firstOrNull { rectFor(it).contains(startOffset) }
                                        ?: return@detectDragGesturesAfterLongPress
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    draggingKey = hit.stableKey
                                    dragTranslation = Offset.Zero
                                    pointerPosition = startOffset
                                    totalDragTravel = 0f
                                    didReorder = false
                                    hoverCandidateKey = null
                                    armedMergeTargetKey = null
                                    edgeTransferDir = 0
                                    latestOnDraggingChanged(true)
                                },
                                onDrag = { change, dragAmount ->
                                    val activeKey = draggingKey ?: return@detectDragGesturesAfterLongPress
                                    change.consume()
                                    dragTranslation += dragAmount
                                    pointerPosition += dragAmount
                                    totalDragTravel += hypot(dragAmount.x, dragAmount.y)

                                    val newEdgeDir = when {
                                        totalDragTravel < dragSlopPx -> 0
                                        latestCanPrev && pointerPosition.x <= edgeZonePx -> -1
                                        latestCanNext && pointerPosition.x >= (gridWidthPx - edgeZonePx) -> 1
                                        else -> 0
                                    }
                                    if (newEdgeDir != edgeTransferDir) {
                                        edgeTransferDir = newEdgeDir
                                        if (newEdgeDir != 0) {
                                            armedMergeTargetKey = null
                                            hoverCandidateKey = null
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                    }
                                    if (newEdgeDir != 0) return@detectDragGesturesAfterLongPress

                                    val currentPlacements = latestPlacements
                                    val draggedPlacement = currentPlacements.firstOrNull { it.stableKey == activeKey }
                                    val targetPlacement = currentPlacements.firstOrNull {
                                        it.stableKey != activeKey && rectFor(it).contains(pointerPosition)
                                    }
                                    if (draggedPlacement == null || targetPlacement == null) {
                                        hoverCandidateKey = null
                                        armedMergeTargetKey = null
                                        return@detectDragGesturesAfterLongPress
                                    }
                                    val draggedItem = draggedPlacement.item
                                    val targetItem = targetPlacement.item
                                    val targetRect = rectFor(targetPlacement)
                                    val normDx = abs(pointerPosition.x - targetRect.center.x) / targetRect.width.coerceAtLeast(1f)
                                    val normDy = abs(pointerPosition.y - targetRect.center.y) / targetRect.height.coerceAtLeast(1f)

                                    if (draggedItem is HomeGridItem.App && targetItem is HomeGridItem.Folder) {
                                        if (normDx <= 0.36f && normDy <= 0.36f) {
                                            if (armedMergeTargetKey != targetItem.stableKey) {
                                                armedMergeTargetKey = targetItem.stableKey
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            }
                                            return@detectDragGesturesAfterLongPress
                                        } else if (armedMergeTargetKey == targetItem.stableKey) {
                                            armedMergeTargetKey = null
                                        }
                                    }
                                    if (draggedItem is HomeGridItem.App && targetItem is HomeGridItem.App) {
                                        val inBullseye = normDx <= 0.26f && normDy <= 0.26f
                                        if (inBullseye) {
                                            if (hoverCandidateKey != targetItem.stableKey) {
                                                hoverCandidateKey = targetItem.stableKey
                                            }
                                            // Dwell in the bullseye arms the merge via
                                            // LaunchedEffect; suppress reorder swaps meanwhile.
                                            return@detectDragGesturesAfterLongPress
                                        }
                                        if (hoverCandidateKey == targetItem.stableKey) hoverCandidateKey = null
                                        if (armedMergeTargetKey == targetItem.stableKey) armedMergeTargetKey = null
                                    } else {
                                        hoverCandidateKey = null
                                        armedMergeTargetKey = null
                                    }

                                    val fromIdx = localItems.indexOfFirst { it.stableKey == activeKey }
                                    val toIdx = localItems.indexOfFirst { it.stableKey == targetItem.stableKey }
                                    if (fromIdx >= 0 && toIdx >= 0 && fromIdx != toIdx) {
                                        val mutable = localItems.toMutableList()
                                        val moved = mutable.removeAt(fromIdx)
                                        mutable.add(toIdx, moved)
                                        localItems = mutable
                                        didReorder = true
                                        hoverCandidateKey = null
                                        armedMergeTargetKey = null
                                        val currentRect = rectFor(draggedPlacement)
                                        dragTranslation = Offset(
                                            x = dragTranslation.x - (targetRect.left - currentRect.left),
                                            y = dragTranslation.y - (targetRect.top - currentRect.top),
                                        )
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                },
                                onDragEnd = {
                                    val finishedKey = draggingKey
                                    val finalItems = localItems
                                    val shouldSaveOrder = didReorder
                                    val finalMergeKey = armedMergeTargetKey
                                    val finalEdgeDir = edgeTransferDir
                                    val draggedItem = finishedKey?.let { k -> finalItems.firstOrNull { it.stableKey == k } }
                                    val mergeTarget = finalMergeKey?.let { k -> finalItems.firstOrNull { it.stableKey == k } }

                                    draggingKey = null
                                    dragTranslation = Offset.Zero
                                    totalDragTravel = 0f
                                    didReorder = false
                                    hoverCandidateKey = null
                                    armedMergeTargetKey = null
                                    edgeTransferDir = 0
                                    latestOnDraggingChanged(false)

                                    when {
                                        finalEdgeDir != 0 && draggedItem != null -> latestOnTransferItemToPage(draggedItem, finalEdgeDir)
                                        draggedItem is HomeGridItem.App && mergeTarget is HomeGridItem.Folder -> latestOnDropAppIntoFolder(draggedItem.app, mergeTarget.folder)
                                        draggedItem is HomeGridItem.App && mergeTarget is HomeGridItem.App -> latestOnDropAppOntoApp(draggedItem.app, mergeTarget.app)
                                        shouldSaveOrder -> latestOnOrderCommitted(finalItems.map { it.stableKey })
                                    }
                                },
                                onDragCancel = {
                                    draggingKey = null
                                    dragTranslation = Offset.Zero
                                    totalDragTravel = 0f
                                    didReorder = false
                                    hoverCandidateKey = null
                                    armedMergeTargetKey = null
                                    edgeTransferDir = 0
                                    latestOnDraggingChanged(false)
                                },
                            )
                        },
                ) {
                    allPlacements.forEach { placement ->
                    androidx.compose.runtime.key(placement.stableKey) {
                        val item = placement.item
                        val isDragging = item.stableKey == draggingKey
                        val isMergeTarget = item.stableKey == armedMergeTargetKey
                        val itemW = cellWidthDp * placement.spanX + hGapDp * (placement.spanX - 1)
                        val itemH = cellHeightDp * placement.spanY + vGapDp * (placement.spanY - 1)
                        val offsetX = (cellWidthDp + hGapDp) * placement.x
                        val offsetY = (cellHeightDp + vGapDp) * placement.y
                        val liftScale by animateFloatAsState(
                            targetValue = when {
                                isDragging -> 1.06f
                                isMergeTarget -> 1.04f
                                else -> 1f
                            },
                            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                            label = "spannedDragScale",
                        )
                        val cellModifier = Modifier
                            .offset(x = offsetX, y = offsetY)
                            .size(width = itemW, height = itemH)
                            .zIndex(if (isDragging) 10f else if (isMergeTarget) 5f else 0f)
                            .graphicsLayer {
                                translationX = if (isDragging) dragTranslation.x else 0f
                                translationY = if (isDragging) dragTranslation.y else 0f
                                scaleX = liftScale
                                scaleY = liftScale
                                alpha = if (isDragging) 0.92f else 1f
                            }
                            .then(
                                if (isMergeTarget) {
                                    Modifier
                                        .clip(com.zenith.launcher.ui.theme.ZenithShapes.Section)
                                        .border(2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.92f), com.zenith.launcher.ui.theme.ZenithShapes.Section)
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                                } else {
                                    Modifier
                                },
                            )

                        when (item) {
                            is HomeGridItem.App -> DraggableGridAppCell(
                                app = item.app,
                                showIcon = showIcons,
                                glassIconStyle = glassIconStyle,
                                compact = compact,
                                labelFontSize = labelFontSize,
                                iconSizeDp = metrics.iconSizeDp,
                                spacerDp = metrics.spacerDp,
                                unreadCount = unreadCounts[item.app.packageName] ?: 0,
                                loadAppIcon = loadAppIcon,
                                onClick = { bounds -> if (draggingKey == null) onAppClick(item.app, bounds) },
                                modifier = cellModifier.zenithCellLongPress {
                                    requestLongPress { onAppLongClick(item.app) }
                                },
                            )
                            is HomeGridItem.Folder -> {
                                val folderUnread = item.folder.apps.sumOf { unreadCounts[it.packageName] ?: 0 }
                                if (item.folder.appearance.style.isExpanded) {
                                    ExpandedFolderTile(
                                        folder = item.folder,
                                        liquidGlassEnabled = glassEnabled,
                                        loadAppIcon = loadAppIcon,
                                        unreadCount = folderUnread,
                                        onOpenFolder = { if (draggingKey == null) onFolderClick(item.folder) },
                                        onAppClick = { app, bounds -> if (draggingKey == null) onAppClick(app, bounds) },
                                        labelFontSize = labelFontSize,
                                        spanX = placement.spanX,
                                        spanY = placement.spanY,
                                        modifier = cellModifier.zenithCellLongPress {
                                            requestLongPress { onFolderLongClick(item.folder) }
                                        },
                                    )
                                } else {
                                    HomeGridFolderItem(
                                        folder = item.folder,
                                        liquidGlassEnabled = glassEnabled,
                                        glassIconStyle = glassIconStyle,
                                        compact = compact,
                                        labelFontSize = labelFontSize,
                                        iconSizeOverrideDp = metrics.iconSizeDp,
                                        spacerOverrideDp = metrics.spacerDp,
                                        unreadCount = folderUnread,
                                        loadAppIcon = loadAppIcon,
                                        onClick = { if (draggingKey == null) onFolderClick(item.folder) },
                                        onLongClick = {},
                                        enableLongClick = false,
                                        modifier = cellModifier.zenithCellLongPress {
                                            requestLongPress { onFolderLongClick(item.folder) }
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
                }
            }
        } else {
            LazyVerticalGrid(
            state = gridState,
            columns = GridCells.Fixed(columns.coerceIn(3, 5)),
            userScrollEnabled = draggingKey == null,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(metrics.verticalGapDp.dp),
            contentPadding = PaddingValues(top = 2.dp, bottom = 4.dp),
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    if (!showDropOutline) return@drawBehind
                    val layout = gridState.layoutInfo
                    layout.visibleItemsInfo.firstOrNull { it.key == draggingKey }?.let { info ->
                        val origin = Offset(info.offset.x.toFloat(), (info.offset.y + layout.beforeContentPadding).toFloat())
                        drawDropOutline(androidx.compose.ui.geometry.Rect(origin, info.size.toSize()), outlineColor)
                    }
                }
                .pointerInput(Unit) {
                    detectDragGesturesAfterLongPress(
                        onDragStart = { startOffset ->
                            val hit = gridState.layoutInfo.visibleItemsInfo.firstOrNull { info ->
                                startOffset.x >= info.offset.x &&
                                    startOffset.x <= info.offset.x + info.size.width &&
                                    startOffset.y >= info.offset.y &&
                                    startOffset.y <= info.offset.y + info.size.height
                            }
                            val key = hit?.key as? String ?: return@detectDragGesturesAfterLongPress
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            draggingKey = key
                            dragTranslation = Offset.Zero
                            pointerPosition = startOffset
                            totalDragTravel = 0f
                            didReorder = false
                            hoverCandidateKey = null
                            armedMergeTargetKey = null
                            edgeTransferDir = 0
                            latestOnDraggingChanged(true)
                        },
                        onDrag = { change, dragAmount ->
                            val activeKey = draggingKey ?: return@detectDragGesturesAfterLongPress
                            change.consume()
                            dragTranslation += dragAmount
                            pointerPosition += dragAmount
                            totalDragTravel += hypot(dragAmount.x, dragAmount.y)

                            // 1. Check cross-page edge zones once user has dragged beyond slop
                            val newEdgeDir = when {
                                totalDragTravel < dragSlopPx -> 0
                                latestCanPrev && pointerPosition.x <= edgeZonePx -> -1
                                latestCanNext && pointerPosition.x >= (gridWidthPx - edgeZonePx) -> 1
                                else -> 0
                            }
                            if (newEdgeDir != edgeTransferDir) {
                                edgeTransferDir = newEdgeDir
                                if (newEdgeDir != 0) {
                                    armedMergeTargetKey = null
                                    hoverCandidateKey = null
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                            }
                            if (newEdgeDir != 0) return@detectDragGesturesAfterLongPress

                            val draggedItem = localItems.firstOrNull { it.stableKey == activeKey }
                            val visible = gridState.layoutInfo.visibleItemsInfo
                            val currentInfo = visible.firstOrNull { it.key == activeKey }
                            val targetInfo = visible.firstOrNull { info ->
                                info.key != activeKey &&
                                    pointerPosition.x >= info.offset.x &&
                                    pointerPosition.x <= info.offset.x + info.size.width &&
                                    pointerPosition.y >= info.offset.y &&
                                    pointerPosition.y <= info.offset.y + info.size.height
                            }

                            if (currentInfo == null || targetInfo == null) {
                                hoverCandidateKey = null
                                armedMergeTargetKey = null
                                return@detectDragGesturesAfterLongPress
                            }

                            val targetKey = targetInfo.key as? String
                            val targetItem = localItems.firstOrNull { it.stableKey == targetKey }

                            // Compute normalized pointer distance from target cell center (0 = bullseye, 0.5 = edge)
                            val centerX = targetInfo.offset.x + targetInfo.size.width / 2f
                            val centerY = targetInfo.offset.y + targetInfo.size.height / 2f
                            val normDx = abs(pointerPosition.x - centerX) / targetInfo.size.width.coerceAtLeast(1)
                            val normDy = abs(pointerPosition.y - centerY) / targetInfo.size.height.coerceAtLeast(1)

                            // 2. Drop App into existing Folder (generous center core)
                            if (draggedItem is HomeGridItem.App && targetItem is HomeGridItem.Folder) {
                                if (normDx <= 0.34f && normDy <= 0.34f) {
                                    if (armedMergeTargetKey != targetKey) {
                                        armedMergeTargetKey = targetKey
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    return@detectDragGesturesAfterLongPress
                                } else if (armedMergeTargetKey == targetKey) {
                                    armedMergeTargetKey = null
                                }
                            }

                            // 3. Dwell on App center bullseye to group two apps into a new folder.
                            // The LaunchedEffect on hoverCandidateKey is the single arming path;
                            // here we only track the candidate and suppress reorder while dwelling.
                            if (draggedItem is HomeGridItem.App && targetItem is HomeGridItem.App) {
                                val inBullseye = normDx <= 0.24f && normDy <= 0.24f
                                if (inBullseye) {
                                    if (hoverCandidateKey != targetKey) {
                                        hoverCandidateKey = targetKey
                                    }
                                    return@detectDragGesturesAfterLongPress
                                }
                                if (hoverCandidateKey == targetKey) hoverCandidateKey = null
                                if (armedMergeTargetKey == targetKey) armedMergeTargetKey = null
                            } else {
                                hoverCandidateKey = null
                                armedMergeTargetKey = null
                            }

                            // 4. Smooth reorder swap when moving across slots
                            val fromIdx = localItems.indexOfFirst { it.stableKey == activeKey }
                            val toIdx = localItems.indexOfFirst { it.stableKey == targetInfo.key }
                            if (fromIdx >= 0 && toIdx >= 0 && fromIdx != toIdx) {
                                val mutable = localItems.toMutableList()
                                val moved = mutable.removeAt(fromIdx)
                                mutable.add(toIdx, moved)
                                localItems = mutable
                                didReorder = true
                                hoverCandidateKey = null
                                armedMergeTargetKey = null

                                // Compensate translation so the lifted icon stays glued under the fingertip
                                val slotDeltaX = (targetInfo.offset.x - currentInfo.offset.x).toFloat()
                                val slotDeltaY = (targetInfo.offset.y - currentInfo.offset.y).toFloat()
                                dragTranslation = Offset(
                                    x = dragTranslation.x - slotDeltaX,
                                    y = dragTranslation.y - slotDeltaY,
                                )
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        },
                        onDragEnd = {
                            val finishedKey = draggingKey
                            val finalItems = localItems
                            val shouldSaveOrder = didReorder
                            val finalMergeKey = armedMergeTargetKey
                            val finalEdgeDir = edgeTransferDir

                            val draggedItem = finishedKey?.let { k -> finalItems.firstOrNull { it.stableKey == k } }
                            val mergeTarget = finalMergeKey?.let { k -> finalItems.firstOrNull { it.stableKey == k } }

                            draggingKey = null
                            dragTranslation = Offset.Zero
                            totalDragTravel = 0f
                            didReorder = false
                            hoverCandidateKey = null
                            armedMergeTargetKey = null
                            edgeTransferDir = 0
                            latestOnDraggingChanged(false)

                            when {
                                finalEdgeDir != 0 && draggedItem != null -> {
                                    latestOnTransferItemToPage(draggedItem, finalEdgeDir)
                                }
                                draggedItem is HomeGridItem.App && mergeTarget is HomeGridItem.Folder -> {
                                    latestOnDropAppIntoFolder(draggedItem.app, mergeTarget.folder)
                                }
                                draggedItem is HomeGridItem.App && mergeTarget is HomeGridItem.App -> {
                                    latestOnDropAppOntoApp(draggedItem.app, mergeTarget.app)
                                }
                                shouldSaveOrder -> {
                                    latestOnOrderCommitted(finalItems.map { it.stableKey })
                                }
                            }
                        },
                        onDragCancel = {
                            draggingKey = null
                            dragTranslation = Offset.Zero
                            totalDragTravel = 0f
                            didReorder = false
                            hoverCandidateKey = null
                            armedMergeTargetKey = null
                            edgeTransferDir = 0
                            latestOnDraggingChanged(false)
                        },
                    )
                },
        ) {
            items(
                items = localItems,
                key = { it.stableKey },
            ) { item ->
                val isDragging = item.stableKey == draggingKey
                val isMergeTarget = item.stableKey == armedMergeTargetKey
                val liftScale by animateFloatAsState(
                    targetValue = when {
                        isDragging -> 1.14f
                        isMergeTarget -> 1.10f
                        else -> 1f
                    },
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMedium,
                    ),
                    label = "dragLiftScale",
                )

                val itemModifier = Modifier
                    .zIndex(if (isDragging) 20f else if (isMergeTarget) 10f else 0f)
                    .then(
                        if (!isDragging) {
                            Modifier.animateItem(
                                placementSpec = spring(
                                    dampingRatio = Spring.DampingRatioLowBouncy,
                                    stiffness = Spring.StiffnessMediumLow,
                                ),
                            )
                        } else {
                            Modifier
                        }
                    )
                    .graphicsLayer {
                        scaleX = liftScale
                        scaleY = liftScale
                        if (isDragging) {
                            translationX = dragTranslation.x
                            translationY = dragTranslation.y
                            alpha = 0.96f
                        }
                    }
                    .then(
                        if (isMergeTarget) {
                            Modifier
                                .clip(RoundedCornerShape(24.dp))
                                .border(
                                    width = 2.dp,
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.92f),
                                    shape = RoundedCornerShape(24.dp),
                                )
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f))
                        } else {
                            Modifier
                        }
                    )

                when (item) {
                    is HomeGridItem.App -> DraggableGridAppCell(
                        app = item.app,
                        showIcon = showIcons,
                        glassIconStyle = glassIconStyle,
                        compact = compact,
                        labelFontSize = labelFontSize,
                        iconSizeDp = metrics.iconSizeDp,
                        spacerDp = metrics.spacerDp,
                        unreadCount = unreadCounts[item.app.packageName] ?: 0,
                        loadAppIcon = loadAppIcon,
                        onClick = { bounds ->
                            if (draggingKey == null) onAppClick(item.app, bounds)
                        },
                        modifier = itemModifier.zenithCellLongPress {
                            requestLongPress { onAppLongClick(item.app) }
                        },
                    )
                    is HomeGridItem.Folder -> {
                        val folderUnread = item.folder.apps.sumOf { unreadCounts[it.packageName] ?: 0 }
                        HomeGridFolderItem(
                            folder = item.folder,
                            liquidGlassEnabled = glassEnabled,
                            glassIconStyle = glassIconStyle,
                            compact = compact,
                            labelFontSize = labelFontSize,
                            iconSizeOverrideDp = metrics.iconSizeDp,
                            spacerOverrideDp = metrics.spacerDp,
                            unreadCount = folderUnread,
                            loadAppIcon = loadAppIcon,
                            onClick = {
                                if (draggingKey == null) onFolderClick(item.folder)
                            },
                            onLongClick = {},
                            enableLongClick = false,
                            modifier = itemModifier.zenithCellLongPress {
                                requestLongPress { onFolderLongClick(item.folder) }
                            },
                        )
                    }
                }
            }
        }
        }

        // Cross-page glowing edge rails while dragging
        AnimatedVisibility(
            visible = draggingKey != null && totalDragTravel >= dragSlopPx && canMoveToPrevPage,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 2.dp),
        ) {
            EdgeTransferBadge(
                icon = Icons.Rounded.ChevronLeft,
                armed = edgeTransferDir == -1,
                glassEnabled = glassEnabled,
            )
        }

        AnimatedVisibility(
            visible = draggingKey != null && totalDragTravel >= dragSlopPx && canMoveToNextPage,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 2.dp),
        ) {
            EdgeTransferBadge(
                icon = Icons.Rounded.ChevronRight,
                armed = edgeTransferDir == 1,
                glassEnabled = glassEnabled,
            )
        }

        // Context-aware Liquid Glass drag status pill
        AnimatedVisibility(
            visible = draggingKey != null && totalDragTravel >= dragSlopPx,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 8.dp),
        ) {
            val statusText = when {
                edgeTransferDir == -1 -> "Release to move to $prevPageLabel"
                edgeTransferDir == 1 -> "Release to move to $nextPageLabel"
                mergeTargetItem is HomeGridItem.Folder -> "Drop to add to \"${mergeTargetItem.folder.name}\""
                mergeTargetItem is HomeGridItem.App -> "Drop to group with ${mergeTargetItem.app.displayLabel}"
                else -> "Drag to arrange · Hold on icon to group"
            }
            LiquidGlassSurface(
                shape = RoundedCornerShape(999.dp),
                prominence = LiquidGlassProminence.PROMINENT,
                tint = MaterialTheme.colorScheme.primary,
                enabled = glassEnabled,
            ) {
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                )
            }
        }
    }
}

private fun DrawScope.drawDropOutline(rect: androidx.compose.ui.geometry.Rect, color: Color) {
    val radius = CornerRadius(18.dp.toPx())
    drawRoundRect(color.copy(alpha = 0.12f), rect.topLeft, rect.size, radius)
    drawRoundRect(color.copy(alpha = 0.60f), rect.topLeft, rect.size, radius, style = Stroke(2.dp.toPx()))
}

/**
 * Non-consuming long-press detector for grid cells. Unlike `combinedClickable`,
 * it never consumes pointer events, so the grid's drag gesture keeps working.
 * [onLongPress] fires when the finger lifts after a long-press.
 */
@Composable
private fun Modifier.zenithCellLongPress(onLongPress: () -> Unit): Modifier {
    val latestOnLongPress by rememberUpdatedState(onLongPress)
    return pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            if (awaitLongPressOrCancellation(down.id) == null) return@awaitEachGesture
            while (true) {
                val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id }
                    ?: return@awaitEachGesture
                if (!change.pressed) {
                    latestOnLongPress()
                    return@awaitEachGesture
                }
            }
        }
    }
}

@Composable
private fun EdgeTransferBadge(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    armed: Boolean,
    glassEnabled: Boolean,
) {
    LiquidGlassSurface(
        shape = RoundedCornerShape(999.dp),
        prominence = if (armed) LiquidGlassProminence.PROMINENT else LiquidGlassProminence.SUBTLE,
        tint = if (armed) MaterialTheme.colorScheme.primary else null,
        enabled = glassEnabled,
        modifier = Modifier.size(width = if (armed) 34.dp else 24.dp, height = 64.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (armed) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.65f),
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
fun UnreadGlassDot(
    modifier: Modifier = Modifier,
    count: Int = 0,
) {
    val showCount = com.zenith.launcher.ui.components.LocalShowUnreadBadgeCount.current && count > 0
    if (showCount) {
        val badgeText = if (count > 99) "99+" else count.toString()
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier
                .testTag("unread_badge")
                .clip(RoundedCornerShape(999.dp))
                .background(MaterialTheme.colorScheme.primary)
                .border(1.2.dp, Color.White.copy(alpha = 0.88f), RoundedCornerShape(999.dp))
                .padding(horizontal = if (badgeText.length == 1) 4.5.dp else 5.dp, vertical = 1.dp),
        ) {
            Text(
                text = badgeText,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 9.sp,
                    lineHeight = 11.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = MaterialTheme.colorScheme.onPrimary,
                maxLines = 1,
                softWrap = false,
            )
        }
    } else {
        Box(
            modifier = modifier
                .testTag("unread_badge")
                .size(10.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary)
                .border(1.5.dp, Color.White.copy(alpha = 0.85f), CircleShape),
        )
    }
}

@Composable
private fun DraggableGridAppCell(
    app: AppInfo,
    showIcon: Boolean,
    glassIconStyle: GlassIconStyle,
    compact: Boolean,
    labelFontSize: AppLabelFontSize,
    iconSizeDp: Float,
    spacerDp: Float,
    unreadCount: Int,
    loadAppIcon: suspend (AppInfo) -> LoadedAppIcon?,
    onClick: (Rect?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val latestCoords = remember { arrayOfNulls<androidx.compose.ui.layout.LayoutCoordinates>(1) }
    val iconSize = iconSizeDp.dp
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.45f

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .fillMaxWidth()
            .onGloballyPositioned { coords -> latestCoords[0] = coords }
            .springPressScale(
                interactionSource = interactionSource,
                pressedScale = 0.92f,
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = { onClick(latestCoords[0]?.takeIf { it.isAttached }?.toAndroidRect()) },
            )
            .padding(horizontal = 1.dp, vertical = 1.dp),
    ) {
        if (showIcon) {
            Box {
                AppIconView(
                    app = app,
                    loadIcon = loadAppIcon,
                    size = iconSize,
                    glassStyle = glassIconStyle,
                )
                if (unreadCount > 0) {
                    UnreadGlassDot(
                        count = unreadCount,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = 2.dp, y = (-2).dp),
                    )
                }
            }
            Spacer(modifier = Modifier.height(spacerDp.dp))
        }

        Text(
            text = app.displayLabel,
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
