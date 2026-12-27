package com.zenith.launcher.ui.home

import android.graphics.Rect
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewCarousel
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenith.launcher.model.AppInfo
import com.zenith.launcher.model.GestureAction
import com.zenith.launcher.model.GlassIconStyle
import com.zenith.launcher.model.HomeAlignment
import com.zenith.launcher.model.HomeGridItem
import com.zenith.launcher.model.HomeLayoutMode
import com.zenith.launcher.model.ResolvedFolder
import com.zenith.launcher.ui.LauncherUiState
import com.zenith.launcher.ui.components.AppIconView
import com.zenith.launcher.ui.components.LiquidGlassProminence
import com.zenith.launcher.ui.components.LiquidGlassSurface
import com.zenith.launcher.ui.components.liquidGlass
import com.zenith.launcher.ui.components.springPressScale
import com.zenith.launcher.ui.components.toAndroidRect
import com.zenith.launcher.ui.components.zenithClickable
import com.zenith.launcher.util.GestureActionsConfig
import com.zenith.launcher.util.HomeGestureEngine
import com.zenith.launcher.util.HorizontalOverscrollSnapshot
import com.zenith.launcher.util.SwipeDirection
import com.zenith.launcher.util.VerticalGestureSnapshot
import kotlinx.coroutines.launch

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(
    uiState: LauncherUiState,
    homeResetSignal: Int,
    loadAppIcon: suspend (AppInfo) -> com.zenith.launcher.util.LoadedAppIcon?,
    onAppClick: (AppInfo, Rect?) -> Unit,
    onAppLongClick: (AppInfo) -> Unit,
    onFolderClick: (ResolvedFolder) -> Unit,
    onFolderLongClick: (ResolvedFolder) -> Unit,
    onReorderHomeItems: (List<String>) -> Unit,
    onReorderSecondaryItems: (Int, List<String>) -> Unit,
    onDropAppIntoFolder: (AppInfo, ResolvedFolder) -> Unit,
    onDropAppOntoApp: (AppInfo, AppInfo, Boolean) -> Unit,
    onTransferItemAcrossPages: (HomeGridItem, Int, Int) -> Int,
    onCreateFolderClick: (Boolean) -> Unit,
    onClockClick: () -> Unit,
    onDateClick: () -> Unit,
    onWeatherClick: () -> Unit,
    onBirthdayBannerClick: () -> Unit = {},
    onDismissBirthdayBanner: () -> Unit = {},
    availableUpdate: com.zenith.launcher.util.AppUpdateRelease? = null,
    onOpenUpdateDialog: () -> Unit = {},
    onDismissUpdateBanner: (String) -> Unit = {},
    onCycleFocusMode: () -> Unit,
    onOpenMediaApp: () -> Unit,
    onMediaPrevious: () -> Unit,
    onMediaPlayPause: () -> Unit,
    onMediaNext: () -> Unit,
    onOpenDrawer: () -> Unit,
    onOpenSearch: () -> Unit,
    onGeminiClick: () -> Unit = {},
    onVoiceSearchClick: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenQuickNotes: () -> Unit,
    onOpenControlCenter: () -> Unit = {},
    onOpenAppSwitcher: () -> Unit,
    onToggleQuickNote: (String) -> Unit,
    onTriggerGesture: (GestureAction) -> Unit,
    onDragProgressChanged: (Float) -> Unit,
    onPagerScrollingChanged: (Boolean) -> Unit = {},
    onOpenSocialWellbeing: () -> Unit = {},
    hydrationWidgetSlot: (@Composable () -> Unit)? = null,
    isOverlayOpen: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val settings = uiState.settings
    val glassEnabled = settings.liquidGlassEnabled
    val effectiveIconStyle = if (glassEnabled) settings.glassIconStyle else GlassIconStyle.STANDARD
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val triggerThresholdPx = with(density) { 80.dp.toPx() }
    val horizontalThresholdPx = with(density) { 74.dp.toPx() }
    val maxOffsetPx = with(density) { 42.dp.toPx() }

    val totalPages = (1 + uiState.secondaryPages.size).coerceAtLeast(1)
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { totalPages })
    var isDraggingGridItem by remember { mutableStateOf(false) }
    var nowPlayingExpanded by remember { mutableStateOf(false) }
    var homeColumnHeightPx by remember { mutableIntStateOf(0) }
    var nowPlayingSlotBottomPx by remember { mutableIntStateOf(0) }
    LaunchedEffect(uiState.nowPlaying == null) {
        if (uiState.nowPlaying == null) nowPlayingExpanded = false
    }

    val latestOnPagerScrollingChanged by rememberUpdatedState(onPagerScrollingChanged)
    LaunchedEffect(pagerState.isScrollInProgress) {
        latestOnPagerScrollingChanged(pagerState.isScrollInProgress)
    }

    val gestureConfig = remember(
        settings.swipeUpAction,
        settings.swipeDownAction,
        settings.swipeLeftAction,
        settings.swipeRightAction,
        settings.doubleTapAction,
    ) {
        GestureActionsConfig(
            swipeUp = settings.swipeUpAction,
            swipeDown = settings.swipeDownAction,
            swipeLeft = settings.swipeLeftAction,
            swipeRight = settings.swipeRightAction,
            doubleTap = settings.doubleTapAction,
        )
    }

    val latestConfig by rememberUpdatedState(gestureConfig)
    val latestIsDragging by rememberUpdatedState(isDraggingGridItem)
    val latestIsOverlayOpen by rememberUpdatedState(isOverlayOpen)
    val latestTotalPages by rememberUpdatedState(totalPages)
    val latestHapticsEnabled by rememberUpdatedState(settings.gestureHapticsEnabled)
    val latestOnOpenSettings by rememberUpdatedState(onOpenSettings)
    val latestOnTriggerGesture by rememberUpdatedState(onTriggerGesture)
    val latestOnDragProgressChanged by rememberUpdatedState(onDragProgressChanged)

    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    var dragOffsetX by remember { mutableFloatStateOf(0f) }
    var animJobX by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    var animJobY by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    var verticalSnap by remember { mutableStateOf(VerticalGestureSnapshot()) }
    var horizontalSnap by remember { mutableStateOf(HorizontalOverscrollSnapshot()) }

    val smoothReturnSpec = remember {
        spring<Float>(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = 620f,
        )
    }

    fun setOffsetXImmediate(value: Float) {
        animJobX?.cancel()
        animJobX = null
        dragOffsetX = value
    }

    fun setOffsetYImmediate(value: Float) {
        animJobY?.cancel()
        animJobY = null
        dragOffsetY = value
    }

    fun animateOffsetXToZero() {
        val start = dragOffsetX
        animJobX?.cancel()
        if (start == 0f) return
        animJobX = scope.launch {
            animate(
                initialValue = start,
                targetValue = 0f,
                animationSpec = smoothReturnSpec,
            ) { value, _ -> dragOffsetX = value }
        }
    }

    fun animateOffsetYToZero() {
        val start = dragOffsetY
        animJobY?.cancel()
        if (start == 0f) return
        animJobY = scope.launch {
            animate(
                initialValue = start,
                targetValue = 0f,
                animationSpec = smoothReturnSpec,
            ) { value, _ -> dragOffsetY = value }
        }
    }

    fun resetAllGestures(snapImmediately: Boolean = false) {
        verticalSnap = VerticalGestureSnapshot()
        horizontalSnap = HorizontalOverscrollSnapshot()
        latestOnDragProgressChanged(0f)
        if (snapImmediately) {
            setOffsetYImmediate(0f)
            setOffsetXImmediate(0f)
        } else {
            animateOffsetYToZero()
            animateOffsetXToZero()
        }
    }

    // Clamp pager cleanly whenever folders/hiding/focus changes reduce totalPages
    LaunchedEffect(totalPages) {
        val clamped = HomeGestureEngine.clampPageIndex(pagerState.currentPage, totalPages)
        if (pagerState.currentPage != clamped) {
            pagerState.animateScrollToPage(clamped)
        }
        horizontalSnap = HorizontalOverscrollSnapshot()
        setOffsetXImmediate(0f)
    }

    // Always clear stuck drags or armed gestures when an overlay/folder opens or Home resets
    LaunchedEffect(isOverlayOpen) {
        if (isOverlayOpen) {
            isDraggingGridItem = false
            resetAllGestures(snapImmediately = true)
        }
    }

    LaunchedEffect(homeResetSignal) {
        if (homeResetSignal > 0) {
            isDraggingGridItem = false
            resetAllGestures(snapImmediately = true)
            if (pagerState.currentPage != 0) {
                pagerState.animateScrollToPage(0)
            }
        }
    }

    // Unified NestedScrollConnection handling both horizontal edge-overscroll (Left/Right) AND
    // vertical overscroll (Up/Down) so swiping anywhere — even directly over icons/folders in
    // LazyVerticalGrid or after mutating folders — always fires Home gestures smoothly!
    val homeOverscrollConnection = remember(triggerThresholdPx, horizontalThresholdPx, maxOffsetPx) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.UserInput) return Offset.Zero
                var consumedX = 0f
                var consumedY = 0f

                val curH = horizontalSnap
                if (curH.rawX != 0f && available.x != 0f) {
                    val pullingBackX = (curH.rawX > 0f && available.x < 0f) ||
                        (curH.rawX < 0f && available.x > 0f)
                    if (pullingBackX) {
                        val updatedH = HomeGestureEngine.updateHorizontalOverscroll(
                            previous = curH,
                            unconsumedDeltaX = available.x,
                            currentPage = pagerState.currentPage,
                            totalPages = latestTotalPages,
                            triggerThresholdPx = horizontalThresholdPx,
                            maxOffsetPx = maxOffsetPx * 0.85f,
                            isDraggingGridItem = latestIsDragging,
                            isOverlayOpen = latestIsOverlayOpen,
                            config = latestConfig,
                        )
                        horizontalSnap = updatedH
                        setOffsetXImmediate(updatedH.dampedOffsetPx)
                        consumedX = available.x
                    }
                }

                val curV = verticalSnap
                if (curV.rawY != 0f && available.y != 0f) {
                    val pullingBackY = (curV.rawY > 0f && available.y < 0f) ||
                        (curV.rawY < 0f && available.y > 0f)
                    if (pullingBackY) {
                        val updatedV = HomeGestureEngine.updateVertical(
                            previous = curV,
                            deltaY = available.y,
                            triggerThresholdPx = triggerThresholdPx,
                            maxOffsetPx = maxOffsetPx,
                            isDraggingGridItem = latestIsDragging,
                            isOverlayOpen = latestIsOverlayOpen,
                            config = latestConfig,
                        )
                        verticalSnap = updatedV
                        setOffsetYImmediate(updatedV.dampedOffsetPx)
                        consumedY = available.y
                    }
                }

                if (consumedX != 0f || consumedY != 0f) {
                    latestOnDragProgressChanged(maxOf(verticalSnap.progress, horizontalSnap.progress))
                }
                return Offset(consumedX, consumedY)
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                if (source != NestedScrollSource.UserInput) return Offset.Zero
                var consumedX = 0f
                var consumedY = 0f

                val isHorizontalSwipeActive = pagerState.isScrollInProgress ||
                    kotlin.math.abs(consumed.x) > 0.5f

                if (available.x != 0f) {
                    val prevH = horizontalSnap
                    val updatedH = HomeGestureEngine.updateHorizontalOverscroll(
                        previous = prevH,
                        unconsumedDeltaX = available.x,
                        currentPage = pagerState.currentPage,
                        totalPages = latestTotalPages,
                        triggerThresholdPx = horizontalThresholdPx,
                        maxOffsetPx = maxOffsetPx * 0.85f,
                        isDraggingGridItem = latestIsDragging,
                        isOverlayOpen = latestIsOverlayOpen,
                        config = latestConfig,
                    )
                    if (updatedH.armed && !prevH.armed && latestHapticsEnabled) {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    horizontalSnap = updatedH
                    setOffsetXImmediate(updatedH.dampedOffsetPx)
                    if (updatedH.rawX != 0f) consumedX = available.x
                }

                if (available.y != 0f && !isHorizontalSwipeActive) {
                    val prevV = verticalSnap
                    val updatedV = HomeGestureEngine.updateVertical(
                        previous = prevV,
                        deltaY = available.y,
                        triggerThresholdPx = triggerThresholdPx,
                        maxOffsetPx = maxOffsetPx,
                        isDraggingGridItem = latestIsDragging,
                        isOverlayOpen = latestIsOverlayOpen,
                        config = latestConfig,
                    )
                    if (updatedV.armed && !prevV.armed && latestHapticsEnabled) {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    verticalSnap = updatedV
                    setOffsetYImmediate(updatedV.dampedOffsetPx)
                    if (updatedV.rawY != 0f) consumedY = available.y
                }

                if (consumedX != 0f || consumedY != 0f) {
                    latestOnDragProgressChanged(maxOf(verticalSnap.progress, horizontalSnap.progress))
                }
                return Offset(consumedX, consumedY)
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                val hAction = HomeGestureEngine.resolveHorizontalEnd(
                    snapshot = horizontalSnap,
                    isDraggingGridItem = latestIsDragging,
                    isOverlayOpen = latestIsOverlayOpen,
                    config = latestConfig,
                )
                val vAction = HomeGestureEngine.resolveVerticalEnd(
                    snapshot = verticalSnap,
                    isDraggingGridItem = latestIsDragging,
                    isOverlayOpen = latestIsOverlayOpen,
                    config = latestConfig,
                )
                val hadH = horizontalSnap.rawX != 0f
                val hadV = verticalSnap.rawY != 0f
                horizontalSnap = HorizontalOverscrollSnapshot()
                verticalSnap = VerticalGestureSnapshot()
                if (hadH || hadV) {
                    latestOnDragProgressChanged(0f)
                }

                animateOffsetXToZero()
                animateOffsetYToZero()

                val action = vAction ?: hAction
                if (action != null) {
                    latestOnTriggerGesture(action)
                    return available
                }
                return Velocity(
                    x = if (hadH) available.x else 0f,
                    y = if (hadV) available.y else 0f,
                )
            }
        }
    }

    val horizontalAlignment = when (settings.homeAlignment) {
        HomeAlignment.START -> Alignment.Start
        HomeAlignment.CENTER -> Alignment.CenterHorizontally
    }

    val pagerFlingBehavior = PagerDefaults.flingBehavior(
        state = pagerState,
        snapPositionalThreshold = 0.22f,
        snapAnimationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = 620f,
        ),
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("home_gesture_root")
            .nestedScroll(homeOverscrollConnection)
            .pointerInput(Unit) {
                detectTapGestures(
                    onDoubleTap = {
                        if (!latestIsOverlayOpen && !latestIsDragging) {
                            if (latestHapticsEnabled) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            latestOnTriggerGesture(latestConfig.doubleTap)
                        }
                    },
                    onLongPress = {
                        if (!latestIsOverlayOpen && !latestIsDragging) {
                            if (latestHapticsEnabled) {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            }
                            latestOnOpenSettings()
                        }
                    },
                )
            }
            // Vertical-only drag detector using latest config & drag guards so gestures never break
            // after adding/editing folders, hiding apps, or switching Focus Modes.
            .pointerInput(triggerThresholdPx, maxOffsetPx) {
                detectVerticalDragGestures(
                    onDragStart = {
                        verticalSnap = VerticalGestureSnapshot()
                        setOffsetYImmediate(0f)
                        latestOnDragProgressChanged(0f)
                    },
                    onVerticalDrag = { _, dragAmount ->
                        if (pagerState.isScrollInProgress) return@detectVerticalDragGestures
                        val prev = verticalSnap
                        val updated = HomeGestureEngine.updateVertical(
                            previous = prev,
                            deltaY = dragAmount,
                            triggerThresholdPx = triggerThresholdPx,
                            maxOffsetPx = maxOffsetPx,
                            isDraggingGridItem = latestIsDragging,
                            isOverlayOpen = latestIsOverlayOpen,
                            config = latestConfig,
                        )
                        if (updated.armed && !prev.armed && latestHapticsEnabled) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        verticalSnap = updated
                        setOffsetYImmediate(updated.dampedOffsetPx)
                        latestOnDragProgressChanged(maxOf(updated.progress, horizontalSnap.progress))
                    },
                    onDragEnd = {
                        val action = HomeGestureEngine.resolveVerticalEnd(
                            snapshot = verticalSnap,
                            isDraggingGridItem = latestIsDragging,
                            isOverlayOpen = latestIsOverlayOpen,
                            config = latestConfig,
                        )
                        verticalSnap = VerticalGestureSnapshot()
                        latestOnDragProgressChanged(horizontalSnap.progress)
                        animateOffsetYToZero()
                        if (action != null) {
                            latestOnTriggerGesture(action)
                        }
                    },
                    onDragCancel = {
                        verticalSnap = VerticalGestureSnapshot()
                        latestOnDragProgressChanged(horizontalSnap.progress)
                        animateOffsetYToZero()
                    },
                )
            }
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationX = dragOffsetX
                    translationY = dragOffsetY
                }
                .padding(horizontal = 18.dp, vertical = 4.dp),
        ) {
            // Multi-Page Home Workspace (Page 0 = Main Home, Pages 1..N = Remaining Apps & Folders)
            HorizontalPager(
                state = pagerState,
                key = { it },
                flingBehavior = pagerFlingBehavior,
                userScrollEnabled = !isDraggingGridItem,
                beyondViewportPageCount = 1,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) { pageIndex ->
                // GPU-only draw-phase transition (zero recompositions): gently softens peripheral
                // contrast and depth so switching between dense app grids feels calm on the eyes.
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val pageOffset = (
                                (pagerState.currentPage - pageIndex) +
                                    pagerState.currentPageOffsetFraction
                                ).coerceIn(-1f, 1f)
                            val absOffset = kotlin.math.abs(pageOffset)
                            alpha = 1f - absOffset * 0.22f
                            val scale = 1f - absOffset * 0.03f
                            scaleX = scale
                            scaleY = scale
                        },
                ) {
                    if (pageIndex == 0) {
                        MainHomePage(
                            uiState = uiState,
                            canMoveToNextPage = totalPages > 1,
                            glassEnabled = glassEnabled,
                            effectiveIconStyle = effectiveIconStyle,
                            horizontalAlignment = horizontalAlignment,
                            loadAppIcon = loadAppIcon,
                            onAppClick = onAppClick,
                            onAppLongClick = onAppLongClick,
                            onFolderClick = onFolderClick,
                            onFolderLongClick = onFolderLongClick,
                            onReorderHomeItems = onReorderHomeItems,
                            onDropAppIntoFolder = onDropAppIntoFolder,
                            onDropAppOntoApp = { dragged, target -> onDropAppOntoApp(dragged, target, true) },
                            onTransferItemToPage = { item, dir ->
                                val dest = onTransferItemAcrossPages(item, 0, dir)
                                if (dest != 0) scope.launch { pagerState.animateScrollToPage(dest) }
                            },
                            onDraggingStateChanged = { isDraggingGridItem = it },
                            isOverlayOpen = isOverlayOpen,
                            onClockClick = onClockClick,
                            onDateClick = onDateClick,
                            onWeatherClick = onWeatherClick,
                            onBirthdayBannerClick = onBirthdayBannerClick,
                            onDismissBirthdayBanner = onDismissBirthdayBanner,
                            availableUpdate = availableUpdate,
                            onOpenUpdateDialog = onOpenUpdateDialog,
                            onDismissUpdateBanner = onDismissUpdateBanner,
                            onCycleFocusMode = onCycleFocusMode,
                            onOpenDrawer = onOpenDrawer,
                            onOpenQuickNotes = onOpenQuickNotes,
                            onToggleQuickNote = onToggleQuickNote,
                            onOpenSocialWellbeing = onOpenSocialWellbeing,
                            hydrationWidgetSlot = hydrationWidgetSlot,
                        )
                    } else {
                        val secondaryIdx = pageIndex - 1
                        val pageItems = uiState.secondaryPages.getOrNull(secondaryIdx).orEmpty()
                        SecondaryAppsPage(
                            pageNumber = pageIndex + 1,
                            totalPages = totalPages,
                            items = pageItems,
                            unreadCounts = uiState.unreadCounts,
                            canMoveToPrevPage = true,
                            canMoveToNextPage = pageIndex < totalPages - 1,
                            prevPageLabel = if (pageIndex == 1) "Main Home" else "Page $pageIndex",
                            nextPageLabel = "Page ${pageIndex + 2}",
                            columns = settings.homeGridColumns.coerceIn(3, 5),
                            targetRows = settings.secondaryGridRows.coerceIn(5, 9),
                            showIcons = settings.showHomeIcons,
                            glassEnabled = glassEnabled,
                            effectiveIconStyle = effectiveIconStyle,
                            labelFontSize = settings.appLabelFontSize,
                            loadAppIcon = loadAppIcon,
                            onAppClick = onAppClick,
                            onAppLongClick = onAppLongClick,
                            onFolderClick = onFolderClick,
                            onFolderLongClick = onFolderLongClick,
                            onReorderItems = { ordered -> onReorderSecondaryItems(secondaryIdx, ordered) },
                            onDropAppIntoFolder = onDropAppIntoFolder,
                            onDropAppOntoApp = { dragged, target -> onDropAppOntoApp(dragged, target, false) },
                            onTransferItemToPage = { item, dir ->
                                val dest = onTransferItemAcrossPages(item, pageIndex, dir)
                                if (dest != pageIndex) scope.launch { pagerState.animateScrollToPage(dest) }
                            },
                            onDraggingStateChanged = { isDraggingGridItem = it },
                            isOverlayOpen = isOverlayOpen,
                            onCreateFolderClick = { onCreateFolderClick(false) },
                        )
                    }
                }
            }
            // Fixed-height slot reserves space so expanding Now Playing in the sibling overlay
            // NEVER remeasures or pushes the weighted HorizontalPager above it.
            if (uiState.nowPlaying != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(60.dp)
                        .onGloballyPositioned { coords ->
                            val parentH = coords.parentLayoutCoordinates?.size?.height ?: 0
                            if (parentH > 0) homeColumnHeightPx = parentH
                            nowPlayingSlotBottomPx = (coords.positionInParent().y + coords.size.height).toInt()
                        },
                )
            }

            // Aligned Row isolated in its own recomposition scope so pagerState.currentPage
            // changes NEVER recompose HomeScreen, HorizontalPager, or FrequentAppsGlassSection mid-swipe!
            HomePageIndicatorRow(
                pagerState = pagerState,
                totalPages = totalPages,
                showQuickNotesWidget = settings.showQuickNotesWidget,
                hasQuickNotes = settings.quickNotes.any { !it.completed },
                openQuickNoteCount = settings.quickNotes.count { !it.completed },
                glassEnabled = glassEnabled,
                onSelectPage = { idx ->
                    scope.launch { pagerState.animateScrollToPage(idx) }
                },
                onOpenQuickNotes = onOpenQuickNotes,
            )

            // Dedicated Frequently Used Apps glass card lifted cleanly above the Search bar row
            if (settings.showFrequentAppsDock && uiState.frequentApps.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                FrequentAppsGlassSection(
                    apps = uiState.frequentApps,
                    showIcons = settings.showHomeIcons,
                    liquidGlassEnabled = glassEnabled,
                    glassIconStyle = effectiveIconStyle,
                    labelFontSize = settings.appLabelFontSize,
                    unreadCounts = uiState.unreadCounts,
                    loadAppIcon = loadAppIcon,
                    onAppClick = onAppClick,
                    onAppLongClick = onAppLongClick,
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Separate Bottom Search + Gemini AI + Voice Mic + App Drawer Bar (zero overlap)
            HomeSearchActionBar(
                showVoiceMic = settings.showVoiceMicOnDock,
                liquidGlassEnabled = glassEnabled,
                onOpenSearch = onOpenSearch,
                onGeminiClick = onGeminiClick,
                onVoiceSearchClick = onVoiceSearchClick,
                onOpenControlCenter = onOpenControlCenter,
                onOpenAppSwitcher = onOpenAppSwitcher,
                onOpenDrawer = onOpenDrawer,
            )
        }

        // Sibling SharedTransition overlay for Now Playing — expands upward over the pager
        // without causing a single measure/layout pass on the dense Home app grid!
        val activeMedia = uiState.nowPlaying
        if (activeMedia != null) {
            val anchorReady = homeColumnHeightPx > 0 && nowPlayingSlotBottomPx > 0
            val bottomOffsetDp = with(density) {
                if (anchorReady) (homeColumnHeightPx - nowPlayingSlotBottomPx).coerceAtLeast(0).toDp() else 0.dp
            }
            @OptIn(ExperimentalSharedTransitionApi::class)
            SharedTransitionLayout(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        translationX = dragOffsetX
                        translationY = dragOffsetY
                        alpha = if (anchorReady) 1f else 0f
                    }
                    .padding(horizontal = 18.dp, vertical = 4.dp),
            ) {
                Box(
                    contentAlignment = Alignment.BottomCenter,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = bottomOffsetDp),
                ) {
                    NowPlayingSharedOverlayPill(
                        media = activeMedia,
                        expanded = nowPlayingExpanded,
                        liquidGlassEnabled = glassEnabled,
                        onExpandedChange = { nowPlayingExpanded = it },
                        onOpenMediaApp = onOpenMediaApp,
                        onPrevious = onMediaPrevious,
                        onTogglePlayPause = onMediaPlayPause,
                        onNext = onMediaNext,
                    )
                }
            }
        }

        // Isolated gesture preview pill so rapid drag snapshots don't recompose the entire HomeScreen
        HomeGesturePreviewOverlay(
            verticalSnapProvider = { verticalSnap },
            horizontalSnapProvider = { horizontalSnap },
            isDraggingGridItemProvider = { isDraggingGridItem },
            gestureConfig = gestureConfig,
            liquidGlassEnabled = glassEnabled,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
private fun HomeGesturePreviewOverlay(
    verticalSnapProvider: () -> VerticalGestureSnapshot,
    horizontalSnapProvider: () -> HorizontalOverscrollSnapshot,
    isDraggingGridItemProvider: () -> Boolean,
    gestureConfig: GestureActionsConfig,
    liquidGlassEnabled: Boolean,
    modifier: Modifier = Modifier,
) {
    val activeState by remember(gestureConfig) {
        derivedStateOf {
            val v = verticalSnapProvider()
            val h = horizontalSnapProvider()
            val dir = v.direction ?: h.direction
            val armed = if (v.direction != null) v.armed else h.armed
            val action = HomeGestureEngine.actionFor(dir, gestureConfig)
            val show = dir != null && action != GestureAction.NONE && !isDraggingGridItemProvider()
            Triple(show, dir, action to armed)
        }
    }
    var lastDir by remember { mutableStateOf(SwipeDirection.UP) }
    var lastAction by remember { mutableStateOf(GestureAction.APP_DRAWER) }
    var lastArmed by remember { mutableStateOf(false) }

    val (showPill, activeDir, actionPair) = activeState
    if (showPill && activeDir != null) {
        lastDir = activeDir
        lastAction = actionPair.first
        lastArmed = actionPair.second
    }

    val pillAlignment = when (lastDir) {
        SwipeDirection.DOWN -> Alignment.TopCenter
        SwipeDirection.UP -> Alignment.BottomCenter
        SwipeDirection.RIGHT -> Alignment.CenterStart
        SwipeDirection.LEFT -> Alignment.CenterEnd
    }

    Box(modifier = modifier) {
        AnimatedVisibility(
            visible = showPill,
            enter = fadeIn(spring(stiffness = Spring.StiffnessMedium)) +
                scaleIn(initialScale = 0.84f, animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy)),
            exit = fadeOut(spring(stiffness = Spring.StiffnessMedium)) +
                scaleOut(targetScale = 0.84f),
            modifier = Modifier
                .align(pillAlignment)
                .padding(horizontal = 24.dp, vertical = 22.dp),
        ) {
            GesturePreviewPill(
                action = lastAction,
                isArmed = lastArmed,
                liquidGlassEnabled = liquidGlassEnabled,
            )
        }
    }
}

@Composable
private fun MainHomePage(
    uiState: LauncherUiState,
    canMoveToNextPage: Boolean,
    glassEnabled: Boolean,
    effectiveIconStyle: GlassIconStyle,
    horizontalAlignment: Alignment.Horizontal,
    loadAppIcon: suspend (AppInfo) -> com.zenith.launcher.util.LoadedAppIcon?,
    onAppClick: (AppInfo, Rect?) -> Unit,
    onAppLongClick: (AppInfo) -> Unit,
    onFolderClick: (ResolvedFolder) -> Unit,
    onFolderLongClick: (ResolvedFolder) -> Unit,
    onReorderHomeItems: (List<String>) -> Unit,
    onDropAppIntoFolder: (AppInfo, ResolvedFolder) -> Unit,
    onDropAppOntoApp: (AppInfo, AppInfo) -> Unit,
    onTransferItemToPage: (HomeGridItem, Int) -> Unit,
    onDraggingStateChanged: (Boolean) -> Unit,
    isOverlayOpen: Boolean = false,
    onClockClick: () -> Unit,
    onDateClick: () -> Unit,
    onWeatherClick: () -> Unit,
    onBirthdayBannerClick: () -> Unit,
    onDismissBirthdayBanner: () -> Unit = {},
    availableUpdate: com.zenith.launcher.util.AppUpdateRelease?,
    onOpenUpdateDialog: () -> Unit,
    onDismissUpdateBanner: (String) -> Unit,
    onCycleFocusMode: () -> Unit,
    onOpenDrawer: () -> Unit,
    onOpenQuickNotes: () -> Unit,
    onToggleQuickNote: (String) -> Unit,
    onOpenSocialWellbeing: () -> Unit = {},
    hydrationWidgetSlot: (@Composable () -> Unit)? = null,
) {
    val settings = uiState.settings
    val haptics = LocalHapticFeedback.current

    Column(
        horizontalAlignment = horizontalAlignment,
        modifier = Modifier.fillMaxSize(),
    ) {
        Spacer(modifier = Modifier.height(2.dp))

        // Compact full-width Clock, Date · Focus & Weather Header
        ClockWidget(
            deviceStatus = uiState.deviceStatus,
            weatherState = uiState.weatherState,
            weatherMode = settings.weatherBackdropMode,
            useFahrenheit = settings.useFahrenheit,
            clockStyle = settings.clockStyle,
            use24HourClock = settings.use24HourClock,
            showDate = settings.showDate,
            liquidGlassEnabled = glassEnabled,
            alignment = settings.homeAlignment,
            activeFocusLabel = settings.activeFocusMode
                .takeIf { it != com.zenith.launcher.model.FocusMode.STANDARD }
                ?.label,
            onFocusClick = onCycleFocusMode,
            onClockClick = onClockClick,
            onDateClick = onDateClick,
            onWeatherClick = onWeatherClick,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
        )

        // Smart Liquid Glass Cards (Next Calendar Event, Bluetooth Earbuds/Watch, Social Usage)
        if (settings.showSmartGlassCard) {
            val hasSmartItems = uiState.nextCalendarEvent != null ||
                uiState.bluetoothBattery != null ||
                (settings.socialTimerEnabled && uiState.socialDailyUsageSeconds >= 60L)
            if (hasSmartItems) {
                Spacer(modifier = Modifier.height(5.dp))
                SmartGlassWidgetStrip(
                    nextEvent = uiState.nextCalendarEvent,
                    bluetoothBattery = uiState.bluetoothBattery,
                    socialTimerEnabled = settings.socialTimerEnabled,
                    socialDailyUsageSeconds = uiState.socialDailyUsageSeconds,
                    socialDailyCapMinutes = settings.socialTimerDailyCapMinutes,
                    use24HourClock = settings.use24HourClock,
                    liquidGlassEnabled = glassEnabled,
                    onOpenCalendar = onDateClick,
                    onOpenSocialSettings = onOpenSocialWellbeing,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
        }

        // Compact Adaptive Hydration Home Card (opt-in via settings.showHydrationHomeCard)
        if (settings.showHydrationHomeCard && hydrationWidgetSlot != null) {
            Spacer(modifier = Modifier.height(5.dp))
            Box(modifier = Modifier.padding(horizontal = 4.dp)) {
                hydrationWidgetSlot()
            }
        }

        // Birthday wishes are sent silently at each toggled contact's scheduled time — no Home banner.
        @Suppress("UNUSED_EXPRESSION")
        onBirthdayBannerClick
        @Suppress("UNUSED_EXPRESSION")
        onDismissBirthdayBanner

        // OTA App Update Pill (appears when a newer release is published on GitHub)
        if (availableUpdate != null) {
            Spacer(modifier = Modifier.height(5.dp))
            com.zenith.launcher.ui.components.HomeUpdateBannerPill(
                release = availableUpdate,
                liquidGlassEnabled = glassEnabled,
                onOpenUpdate = onOpenUpdateDialog,
                onDismissBanner = { onDismissUpdateBanner(availableUpdate.versionName) },
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Pinned Favorites & Home Folders (drag-and-drop reorderable + drop-to-folder + cross-page!)
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = when {
                uiState.homePageItems.isEmpty() -> when (settings.homeAlignment) {
                    HomeAlignment.START -> Alignment.CenterStart
                    HomeAlignment.CENTER -> Alignment.Center
                }
                settings.homeLayoutMode == HomeLayoutMode.GRID -> Alignment.TopCenter
                settings.homeAlignment == HomeAlignment.CENTER -> Alignment.Center
                else -> Alignment.CenterStart
            },
        ) {
            if (uiState.homePageItems.isEmpty()) {
                EmptyFavoritesPrompt(
                    alignment = horizontalAlignment,
                    liquidGlassEnabled = glassEnabled,
                    onOpenDrawer = onOpenDrawer,
                )
            } else if (settings.homeLayoutMode == HomeLayoutMode.GRID) {
                DraggableHomeGrid(
                    items = uiState.homePageItems,
                    columns = settings.homeGridColumns.coerceIn(3, 5),
                    showIcons = settings.showHomeIcons,
                    glassEnabled = glassEnabled,
                    glassIconStyle = effectiveIconStyle,
                    labelFontSize = settings.appLabelFontSize,
                    targetRows = settings.homeGridRows.coerceIn(4, 8),
                    verticalSpacingDp = 5,
                    unreadCounts = uiState.unreadCounts,
                    canMoveToPrevPage = false,
                    canMoveToNextPage = canMoveToNextPage,
                    nextPageLabel = "App Pages",
                    loadAppIcon = loadAppIcon,
                    onAppClick = onAppClick,
                    onAppLongClick = onAppLongClick,
                    onFolderClick = onFolderClick,
                    onFolderLongClick = onFolderLongClick,
                    onOrderCommitted = onReorderHomeItems,
                    onDropAppIntoFolder = onDropAppIntoFolder,
                    onDropAppOntoApp = onDropAppOntoApp,
                    onTransferItemToPage = onTransferItemToPage,
                    onDraggingStateChanged = onDraggingStateChanged,
                    isOverlayOpen = isOverlayOpen,
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(vertical = 4.dp),
                    horizontalAlignment = horizontalAlignment,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    items(
                        items = uiState.homePageItems,
                        key = { it.stableKey },
                    ) { item ->
                        val itemAnim = Modifier.animateItem(
                            placementSpec = spring(
                                dampingRatio = Spring.DampingRatioLowBouncy,
                                stiffness = Spring.StiffnessMediumLow,
                            ),
                        )
                        when (item) {
                            is HomeGridItem.App -> FavoriteGlassListItem(
                                app = item.app,
                                showIcon = settings.showHomeIcons,
                                liquidGlassEnabled = glassEnabled,
                                glassIconStyle = effectiveIconStyle,
                                labelFontSize = settings.appLabelFontSize,
                                alignment = settings.homeAlignment,
                                unreadCount = uiState.unreadCounts[item.app.packageName] ?: 0,
                                loadAppIcon = loadAppIcon,
                                onClick = { bounds -> onAppClick(item.app, bounds) },
                                onLongClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onAppLongClick(item.app)
                                },
                                modifier = itemAnim,
                            )
                            is HomeGridItem.Folder -> FolderGlassListItem(
                                folder = item.folder,
                                showIcon = settings.showHomeIcons,
                                liquidGlassEnabled = glassEnabled,
                                labelFontSize = settings.appLabelFontSize,
                                alignment = settings.homeAlignment,
                                unreadCount = item.folder.apps.sumOf { uiState.unreadCounts[it.packageName] ?: 0 },
                                loadAppIcon = loadAppIcon,
                                onClick = { onFolderClick(item.folder) },
                                onLongClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onFolderLongClick(item.folder)
                                },
                                modifier = itemAnim,
                            )
                        }
                    }
                }
            }
        }

        // Expanded Quick Notes checklist card stays mounted through its exit animation;
        // the empty "+ Quick note" pill lives inline alongside the Page Dots bar below.
        if (settings.showQuickNotesWidget) {
            AnimatedVisibility(
                visible = settings.quickNotes.any { !it.completed },
                enter = fadeIn(tween(160)) + expandVertically(),
                exit = fadeOut(tween(140)) + shrinkVertically(),
            ) {
                Column {
                    Spacer(modifier = Modifier.height(6.dp))
                    QuickNotesHomeCard(
                        notes = settings.quickNotes,
                        liquidGlassEnabled = glassEnabled,
                        onToggleNote = onToggleQuickNote,
                        onOpenNotes = onOpenQuickNotes,
                        use24HourClock = settings.use24HourClock,
                    )
                }
            }
        }
    }
}

@Composable
private fun SecondaryAppsPage(
    pageNumber: Int,
    totalPages: Int,
    items: List<HomeGridItem>,
    unreadCounts: Map<String, Int>,
    canMoveToPrevPage: Boolean,
    canMoveToNextPage: Boolean,
    prevPageLabel: String,
    nextPageLabel: String,
    columns: Int,
    targetRows: Int,
    showIcons: Boolean,
    glassEnabled: Boolean,
    effectiveIconStyle: GlassIconStyle,
    labelFontSize: com.zenith.launcher.model.AppLabelFontSize,
    loadAppIcon: suspend (AppInfo) -> com.zenith.launcher.util.LoadedAppIcon?,
    onAppClick: (AppInfo, Rect?) -> Unit,
    onAppLongClick: (AppInfo) -> Unit,
    onFolderClick: (ResolvedFolder) -> Unit,
    onFolderLongClick: (ResolvedFolder) -> Unit,
    onReorderItems: (List<String>) -> Unit,
    onDropAppIntoFolder: (AppInfo, ResolvedFolder) -> Unit,
    onDropAppOntoApp: (AppInfo, AppInfo) -> Unit,
    onTransferItemToPage: (HomeGridItem, Int) -> Unit,
    onDraggingStateChanged: (Boolean) -> Unit,
    isOverlayOpen: Boolean = false,
    onCreateFolderClick: () -> Unit,
) {
    val newFolderInteraction = remember { MutableInteractionSource() }

    Column(modifier = Modifier.fillMaxSize()) {
        Spacer(modifier = Modifier.height(6.dp))

        // Clean secondary page header with 1-tap "+ Folder" glass pill
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
        ) {
            Text(
                text = "Apps · $pageNumber / $totalPages",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Light,
                ),
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.78f),
            )

            LiquidGlassSurface(
                shape = RoundedCornerShape(999.dp),
                prominence = LiquidGlassProminence.SUBTLE,
                enabled = glassEnabled,
                interactive = true,
                interactionSource = newFolderInteraction,
                modifier = Modifier.clickable(
                    interactionSource = newFolderInteraction,
                    indication = null,
                    onClick = onCreateFolderClick,
                ),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CreateNewFolder,
                        contentDescription = "New Folder",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "New Folder",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.88f),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (items.isEmpty()) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                Text(
                    text = "No apps on this page",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.56f),
                )
            }
        } else {
            DraggableHomeGrid(
                items = items,
                columns = columns,
                showIcons = showIcons,
                glassEnabled = glassEnabled,
                glassIconStyle = effectiveIconStyle,
                labelFontSize = labelFontSize,
                targetRows = targetRows,
                verticalSpacingDp = 6,
                unreadCounts = unreadCounts,
                canMoveToPrevPage = canMoveToPrevPage,
                canMoveToNextPage = canMoveToNextPage,
                prevPageLabel = prevPageLabel,
                nextPageLabel = nextPageLabel,
                loadAppIcon = loadAppIcon,
                onAppClick = onAppClick,
                onAppLongClick = onAppLongClick,
                onFolderClick = onFolderClick,
                onFolderLongClick = onFolderLongClick,
                onOrderCommitted = onReorderItems,
                onDropAppIntoFolder = onDropAppIntoFolder,
                onDropAppOntoApp = onDropAppOntoApp,
                onTransferItemToPage = onTransferItemToPage,
                onDraggingStateChanged = onDraggingStateChanged,
                isOverlayOpen = isOverlayOpen,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun HomePageIndicatorRow(
    pagerState: PagerState,
    totalPages: Int,
    showQuickNotesWidget: Boolean,
    hasQuickNotes: Boolean,
    openQuickNoteCount: Int,
    glassEnabled: Boolean,
    onSelectPage: (Int) -> Unit,
    onOpenQuickNotes: () -> Unit,
) {
    val currentPage = pagerState.currentPage
    val showInlineQuickNotePill = showQuickNotesWidget && (!hasQuickNotes || currentPage > 0)
    val showPageDots = totalPages > 1
    if (!showInlineQuickNotePill && !showPageDots) return

    Spacer(modifier = Modifier.height(6.dp))
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp),
    ) {
        val compactDots = totalPages >= 7
        val activeDotW = if (compactDots) 14.dp else 18.dp
        val inactiveDotW = if (compactDots) 5.dp else 6.dp
        val dotGap = if (compactDots) 4.5.dp else 6.dp
        val pillHorizPad = if (compactDots) 18.dp else 24.dp
        val estimatedDotsWidth = activeDotW +
            inactiveDotW * (totalPages - 1).coerceAtLeast(0) +
            dotGap * (totalPages - 1).coerceAtLeast(0) +
            pillHorizPad
        val reservedQuickNoteWidth = 96.dp
        val canTrueCenterWithRightPill =
            (maxWidth / 2f) - (estimatedDotsWidth / 2f) >= reservedQuickNoteWidth

        if (showPageDots && showInlineQuickNotePill && !canTrueCenterWithRightPill) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.weight(1f),
                ) {
                    LiquidGlassPageIndicator(
                        pageCount = totalPages,
                        currentPage = currentPage,
                        liquidGlassEnabled = glassEnabled,
                        onSelectPage = onSelectPage,
                    )
                }
                QuickNoteCompactPill(
                    openCount = openQuickNoteCount,
                    liquidGlassEnabled = glassEnabled,
                    onOpenNotes = onOpenQuickNotes,
                )
            }
        } else {
            if (showPageDots) {
                LiquidGlassPageIndicator(
                    pageCount = totalPages,
                    currentPage = currentPage,
                    liquidGlassEnabled = glassEnabled,
                    onSelectPage = onSelectPage,
                    modifier = Modifier.align(Alignment.Center),
                )
            }
            if (showInlineQuickNotePill) {
                QuickNoteCompactPill(
                    openCount = openQuickNoteCount,
                    liquidGlassEnabled = glassEnabled,
                    onOpenNotes = onOpenQuickNotes,
                    modifier = Modifier.align(Alignment.CenterEnd),
                )
            }
        }
    }
}

@Composable
private fun LiquidGlassPageIndicator(
    pageCount: Int,
    currentPage: Int,
    liquidGlassEnabled: Boolean,
    onSelectPage: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val compact = pageCount >= 7
    val dotHeight = if (compact) 5.dp else 6.dp
    val activeDotWidth = if (compact) 14.dp else 18.dp
    val inactiveDotWidth = if (compact) 5.dp else 6.dp
    val dotSpacing = if (compact) 2.dp else 3.dp
    val horizontalPadding = if (compact) 7.dp else 10.dp

    LiquidGlassSurface(
        shape = RoundedCornerShape(999.dp),
        prominence = LiquidGlassProminence.SUBTLE,
        enabled = liquidGlassEnabled,
        modifier = modifier,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(dotSpacing),
            modifier = Modifier.padding(horizontal = horizontalPadding, vertical = 2.dp),
        ) {
            repeat(pageCount) { idx ->
                val isSelected = idx == currentPage
                val dotWidth by animateDpAsState(
                    targetValue = if (isSelected) activeDotWidth else inactiveDotWidth,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMedium,
                    ),
                    label = "pageDotWidth_$idx",
                )
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .semantics { contentDescription = "Page ${idx + 1} of $pageCount" }
                        .clip(CircleShape)
                        .zenithClickable { onSelectPage(idx) }
                        .padding(horizontal = 2.dp, vertical = 6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .height(dotHeight)
                            .width(dotWidth)
                            .clip(CircleShape)
                            .background(
                                if (isSelected) {
                                    MaterialTheme.colorScheme.onBackground.copy(alpha = 0.92f)
                                } else {
                                    MaterialTheme.colorScheme.onBackground.copy(alpha = 0.30f)
                                },
                            ),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FavoriteGlassListItem(
    app: AppInfo,
    showIcon: Boolean,
    liquidGlassEnabled: Boolean,
    glassIconStyle: GlassIconStyle,
    labelFontSize: com.zenith.launcher.model.AppLabelFontSize,
    alignment: HomeAlignment,
    loadAppIcon: suspend (AppInfo) -> com.zenith.launcher.util.LoadedAppIcon?,
    onClick: (Rect?) -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    unreadCount: Int = 0,
) {
    val interactionSource = remember { MutableInteractionSource() }
    var itemBounds by remember { mutableStateOf<Rect?>(null) }
    val rowBg = if (liquidGlassEnabled) {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.52f)
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = when (alignment) {
            HomeAlignment.START -> Arrangement.Start
            HomeAlignment.CENTER -> Arrangement.Center
        },
        modifier = modifier
            .fillMaxWidth()
            .onGloballyPositioned { coords -> itemBounds = coords.toAndroidRect() }
            .springPressScale(interactionSource, pressedScale = 0.98f)
            .clip(com.zenith.launcher.ui.theme.ZenithShapes.CardCompact)
            .background(rowBg)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = { onClick(itemBounds) },
                onLongClick = onLongClick,
            )
            .padding(
                horizontal = if (showIcon) 14.dp else 18.dp,
                vertical = if (showIcon) 11.dp else 14.dp,
            ),
    ) {
        if (showIcon) {
            AppIconView(
                app = app,
                loadIcon = loadAppIcon,
                size = 34.dp,
                glassStyle = GlassIconStyle.STANDARD,
            )
            Spacer(modifier = Modifier.width(14.dp))
        }

        Text(
            text = app.displayLabel,
            style = MaterialTheme.typography.titleLarge.copy(
                fontSize = labelFontSize.listSp.sp,
                lineHeight = (labelFontSize.listSp + labelFontSize.lineHeightExtraSp + 2f).sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = (-0.15).sp,
            ),
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.96f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = if (alignment == HomeAlignment.START) Modifier.weight(1f) else Modifier,
        )

        if (unreadCount > 0) {
            UnreadGlassDot(
                count = unreadCount,
                modifier = Modifier.padding(end = 6.dp),
            )
        }

        if (alignment == HomeAlignment.START) {
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.35f),
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FolderGlassListItem(
    folder: ResolvedFolder,
    showIcon: Boolean,
    liquidGlassEnabled: Boolean,
    labelFontSize: com.zenith.launcher.model.AppLabelFontSize,
    alignment: HomeAlignment,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    unreadCount: Int = 0,
    loadAppIcon: (suspend (AppInfo) -> com.zenith.launcher.util.LoadedAppIcon?)? = null,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val rowBg = if (liquidGlassEnabled) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = when (alignment) {
            HomeAlignment.START -> Arrangement.Start
            HomeAlignment.CENTER -> Arrangement.Center
        },
        modifier = modifier
            .fillMaxWidth()
            .springPressScale(interactionSource, pressedScale = 0.98f)
            .clip(com.zenith.launcher.ui.theme.ZenithShapes.CardCompact)
            .background(rowBg)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .padding(
                horizontal = if (showIcon) 14.dp else 18.dp,
                vertical = if (showIcon) 11.dp else 14.dp,
            ),
    ) {
        if (showIcon) {
            if (loadAppIcon != null && folder.apps.isNotEmpty()) {
                val preview = folder.apps.take(4)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.10f))
                        .padding(3.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            preview.getOrNull(0)?.let {
                                AppIconView(app = it, loadIcon = loadAppIcon, size = 13.dp, glassStyle = GlassIconStyle.STANDARD)
                            } ?: Spacer(modifier = Modifier.size(13.dp))
                            preview.getOrNull(1)?.let {
                                AppIconView(app = it, loadIcon = loadAppIcon, size = 13.dp, glassStyle = GlassIconStyle.STANDARD)
                            } ?: Spacer(modifier = Modifier.size(13.dp))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            preview.getOrNull(2)?.let {
                                AppIconView(app = it, loadIcon = loadAppIcon, size = 13.dp, glassStyle = GlassIconStyle.STANDARD)
                            } ?: Spacer(modifier = Modifier.size(13.dp))
                            preview.getOrNull(3)?.let {
                                AppIconView(app = it, loadIcon = loadAppIcon, size = 13.dp, glassStyle = GlassIconStyle.STANDARD)
                            } ?: Spacer(modifier = Modifier.size(13.dp))
                        }
                    }
                }
            } else {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.08f)),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Folder,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.width(14.dp))
        }
        Column(
            horizontalAlignment = if (alignment == HomeAlignment.CENTER) Alignment.CenterHorizontally else Alignment.Start,
            modifier = if (alignment == HomeAlignment.START) Modifier.weight(1f) else Modifier,
        ) {
            Text(
                text = folder.name,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontSize = labelFontSize.listSp.sp,
                    lineHeight = (labelFontSize.listSp + labelFontSize.lineHeightExtraSp + 2f).sp,
                    fontWeight = FontWeight.Medium,
                ),
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.96f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${folder.apps.size} apps",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.56f),
            )
        }
        if (folder.appearance.showUnreadBadge && unreadCount > 0) {
            UnreadGlassDot(
                count = unreadCount,
                modifier = Modifier.padding(end = 6.dp),
            )
        }
        if (alignment == HomeAlignment.START) {
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.35f),
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun EmptyFavoritesPrompt(
    alignment: Alignment.Horizontal,
    liquidGlassEnabled: Boolean,
    onOpenDrawer: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Column(
        horizontalAlignment = alignment,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(horizontal = 6.dp, vertical = 12.dp),
    ) {
        Text(
            text = "A calmer home screen",
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Light),
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.86f),
        )
        Text(
            text = "Swipe left to see all apps, or swipe up to search and pin favorites here.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.56f),
        )
        Spacer(modifier = Modifier.height(6.dp))
        LiquidGlassSurface(
            shape = RoundedCornerShape(999.dp),
            prominence = LiquidGlassProminence.REGULAR,
            tint = MaterialTheme.colorScheme.primary,
            enabled = liquidGlassEnabled,
            interactive = true,
            interactionSource = interactionSource,
            modifier = Modifier.clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onOpenDrawer,
            ),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 11.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Apps,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(17.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Pin favorite apps",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }
        }
    }
}

@Composable
private fun GesturePreviewPill(
    action: GestureAction,
    isArmed: Boolean,
    liquidGlassEnabled: Boolean,
) {
    val contentColor = if (isArmed) {
        MaterialTheme.colorScheme.onBackground
    } else {
        MaterialTheme.colorScheme.onBackground.copy(alpha = 0.78f)
    }

    LiquidGlassSurface(
        shape = RoundedCornerShape(999.dp),
        prominence = if (isArmed) LiquidGlassProminence.PROMINENT else LiquidGlassProminence.REGULAR,
        tint = if (isArmed) MaterialTheme.colorScheme.primary else null,
        enabled = liquidGlassEnabled,
        modifier = Modifier.animateContentSize(
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMedium,
            ),
        ),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 11.dp),
        ) {
            Icon(
                imageVector = iconForGesture(action),
                contentDescription = null,
                tint = if (isArmed) MaterialTheme.colorScheme.primary else contentColor,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = action.label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (isArmed) FontWeight.SemiBold else FontWeight.Medium,
                color = contentColor,
            )
        }
    }
}

private fun iconForGesture(action: GestureAction): ImageVector = when (action) {
    GestureAction.APP_DRAWER -> Icons.Rounded.Apps
    GestureAction.SEARCH -> Icons.Rounded.Search
    GestureAction.CONTROL_CENTER -> Icons.Rounded.Tune
    GestureAction.APP_SWITCHER -> Icons.Rounded.ViewCarousel
    GestureAction.NOTIFICATIONS -> Icons.Rounded.Notifications
    GestureAction.QUICK_NOTES -> Icons.Rounded.EditNote
    GestureAction.FOCUS_MODE -> Icons.Rounded.DoNotDisturbOn
    GestureAction.LOCK_SCREEN -> Icons.Rounded.Lock
    GestureAction.CAMERA -> Icons.Rounded.CameraAlt
    GestureAction.DIAL -> Icons.Rounded.Phone
    GestureAction.SETTINGS -> Icons.Rounded.Settings
    GestureAction.NONE -> Icons.Rounded.Apps
}
