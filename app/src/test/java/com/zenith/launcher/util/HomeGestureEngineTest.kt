package com.zenith.launcher.util

import com.zenith.launcher.model.AppFolder
import com.zenith.launcher.model.AppInfo
import com.zenith.launcher.model.FocusMode
import com.zenith.launcher.model.GestureAction
import com.zenith.launcher.model.LauncherSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeGestureEngineTest {

    private val defaultConfig = GestureActionsConfig(
        swipeUp = GestureAction.APP_DRAWER,
        swipeDown = GestureAction.SEARCH,
        swipeLeft = GestureAction.CAMERA,
        swipeRight = GestureAction.QUICK_NOTES,
        doubleTap = GestureAction.LOCK_SCREEN,
    )

    private fun app(pkg: String, label: String) = AppInfo(
        packageName = pkg,
        activityName = "$pkg.Main",
        originalLabel = label,
    )

    @Test
    fun verticalSwipeUpAndDownWorkBeforeAndAfterAddingFolder() {
        val sampleApps = (1..10).map { app("com.example.app$it", "App $it") }
        val baseSettings = LauncherSettings(
            favoriteKeys = sampleApps.take(4).map { it.componentKey },
        )

        // 1. Swipe UP & DOWN before folder creation
        val beforeUp = HomeGestureEngine.updateVertical(
            previous = VerticalGestureSnapshot(),
            deltaY = -200f,
            triggerThresholdPx = 150f,
            maxOffsetPx = 80f,
            isDraggingGridItem = false,
            isOverlayOpen = false,
            config = defaultConfig,
        )
        assertTrue(beforeUp.armed)
        assertEquals(
            GestureAction.APP_DRAWER,
            HomeGestureEngine.resolveVerticalEnd(beforeUp, isDraggingGridItem = false, isOverlayOpen = false, config = defaultConfig),
        )

        val beforeDown = HomeGestureEngine.updateVertical(
            previous = VerticalGestureSnapshot(),
            deltaY = 200f,
            triggerThresholdPx = 150f,
            maxOffsetPx = 80f,
            isDraggingGridItem = false,
            isOverlayOpen = false,
            config = defaultConfig,
        )
        assertEquals(
            GestureAction.SEARCH,
            HomeGestureEngine.resolveVerticalEnd(beforeDown, isDraggingGridItem = false, isOverlayOpen = false, config = defaultConfig),
        )

        // 2. Add a folder grouping two favorites together
        val folder = AppFolder(
            id = "folder_1",
            name = "Essentials",
            appKeys = sampleApps.take(2).map { it.componentKey },
            onHomePage = true,
        )
        val afterSettings = baseSettings.copy(folders = listOf(folder))
        val projected = LauncherStateProjector.project(sampleApps, afterSettings, "")
        val visibleKeys = projected.homePageItems.map { it.stableKey }.toSet()

        // Drag state pointing to a moved app MUST reset cleanly once it enters the folder
        assertTrue(
            HomeGestureEngine.shouldResetDragState(
                draggingKey = sampleApps[0].componentKey,
                visibleStableKeys = visibleKeys,
                isOverlayOpen = false,
            )
        )

        // 3. Swipe UP & DOWN still work identically after adding the folder
        val afterUp = HomeGestureEngine.updateVertical(
            previous = VerticalGestureSnapshot(),
            deltaY = -220f,
            triggerThresholdPx = 150f,
            maxOffsetPx = 80f,
            isDraggingGridItem = false,
            isOverlayOpen = false,
            config = defaultConfig,
        )
        assertEquals(
            GestureAction.APP_DRAWER,
            HomeGestureEngine.resolveVerticalEnd(afterUp, isDraggingGridItem = false, isOverlayOpen = false, config = defaultConfig),
        )

        val afterDown = HomeGestureEngine.updateVertical(
            previous = VerticalGestureSnapshot(),
            deltaY = 220f,
            triggerThresholdPx = 150f,
            maxOffsetPx = 80f,
            isDraggingGridItem = false,
            isOverlayOpen = false,
            config = defaultConfig,
        )
        assertEquals(
            GestureAction.SEARCH,
            HomeGestureEngine.resolveVerticalEnd(afterDown, isDraggingGridItem = false, isOverlayOpen = false, config = defaultConfig),
        )
    }

    @Test
    fun horizontalOverscrollTriggersOnOuterEdgesAndSinglePageOnly() {
        // On page 0 of 3: swiping RIGHT triggers swipeRight; swiping LEFT does NOT overscroll
        val rightOnFirst = HomeGestureEngine.updateHorizontalOverscroll(
            previous = HorizontalOverscrollSnapshot(),
            unconsumedDeltaX = 180f,
            currentPage = 0,
            totalPages = 3,
            triggerThresholdPx = 140f,
            maxOffsetPx = 70f,
            isDraggingGridItem = false,
            isOverlayOpen = false,
            config = defaultConfig,
        )
        assertTrue(rightOnFirst.armed)
        assertEquals(
            GestureAction.QUICK_NOTES,
            HomeGestureEngine.resolveHorizontalEnd(rightOnFirst, false, false, defaultConfig),
        )

        val leftOnFirstOfThree = HomeGestureEngine.updateHorizontalOverscroll(
            previous = HorizontalOverscrollSnapshot(),
            unconsumedDeltaX = -180f,
            currentPage = 0,
            totalPages = 3,
            triggerThresholdPx = 140f,
            maxOffsetPx = 70f,
            isDraggingGridItem = false,
            isOverlayOpen = false,
            config = defaultConfig,
        )
        assertFalse(leftOnFirstOfThree.armed)
        assertNull(HomeGestureEngine.resolveHorizontalEnd(leftOnFirstOfThree, false, false, defaultConfig))

        // On last page (2 of 3): swiping LEFT triggers swipeLeft
        val leftOnLast = HomeGestureEngine.updateHorizontalOverscroll(
            previous = HorizontalOverscrollSnapshot(),
            unconsumedDeltaX = -180f,
            currentPage = 2,
            totalPages = 3,
            triggerThresholdPx = 140f,
            maxOffsetPx = 70f,
            isDraggingGridItem = false,
            isOverlayOpen = false,
            config = defaultConfig,
        )
        assertEquals(
            GestureAction.CAMERA,
            HomeGestureEngine.resolveHorizontalEnd(leftOnLast, false, false, defaultConfig),
        )

        // Single page (page 0 of 1): BOTH Left & Right fire cleanly!
        val singleLeft = HomeGestureEngine.updateHorizontalOverscroll(
            previous = HorizontalOverscrollSnapshot(),
            unconsumedDeltaX = -160f,
            currentPage = 0,
            totalPages = 1,
            triggerThresholdPx = 140f,
            maxOffsetPx = 70f,
            isDraggingGridItem = false,
            isOverlayOpen = false,
            config = defaultConfig,
        )
        assertEquals(
            GestureAction.CAMERA,
            HomeGestureEngine.resolveHorizontalEnd(singleLeft, false, false, defaultConfig),
        )
        val singleRight = HomeGestureEngine.updateHorizontalOverscroll(
            previous = HorizontalOverscrollSnapshot(),
            unconsumedDeltaX = 160f,
            currentPage = 0,
            totalPages = 1,
            triggerThresholdPx = 140f,
            maxOffsetPx = 70f,
            isDraggingGridItem = false,
            isOverlayOpen = false,
            config = defaultConfig,
        )
        assertEquals(
            GestureAction.QUICK_NOTES,
            HomeGestureEngine.resolveHorizontalEnd(singleRight, false, false, defaultConfig),
        )
    }

    @Test
    fun pageIndexClampsAndDragResetsWhenFolderShrinksPagesOrFocusChanges() {
        assertEquals(0, HomeGestureEngine.clampPageIndex(currentPage = 2, totalPages = 1))
        assertEquals(1, HomeGestureEngine.clampPageIndex(currentPage = 3, totalPages = 2))
        assertEquals(1, HomeGestureEngine.clampPageIndex(currentPage = 1, totalPages = 3))

        // Dragging item disappears when Focus Mode mutes it -> reset required
        assertTrue(
            HomeGestureEngine.shouldResetDragState(
                draggingKey = "com.instagram.android/.Main",
                visibleStableKeys = setOf("com.android.chrome/.Main"),
                isOverlayOpen = false,
            )
        )
        // Overlay opens while dragging valid key -> reset required
        assertTrue(
            HomeGestureEngine.shouldResetDragState(
                draggingKey = "com.android.chrome/.Main",
                visibleStableKeys = setOf("com.android.chrome/.Main"),
                isOverlayOpen = true,
            )
        )
        // Still dragging a valid item with no overlay -> keep dragging
        assertFalse(
            HomeGestureEngine.shouldResetDragState(
                draggingKey = "com.android.chrome/.Main",
                visibleStableKeys = setOf("com.android.chrome/.Main"),
                isOverlayOpen = false,
            )
        )
    }

    @Test
    fun overlaysAndActiveGridDragSuppressAccidentalSwipes() {
        val whileDragging = HomeGestureEngine.updateVertical(
            previous = VerticalGestureSnapshot(),
            deltaY = -300f,
            triggerThresholdPx = 120f,
            maxOffsetPx = 60f,
            isDraggingGridItem = true,
            isOverlayOpen = false,
            config = defaultConfig,
        )
        assertFalse(whileDragging.armed)
        assertNull(HomeGestureEngine.resolveVerticalEnd(whileDragging, true, false, defaultConfig))

        val whileOverlayOpen = HomeGestureEngine.updateVertical(
            previous = VerticalGestureSnapshot(),
            deltaY = 300f,
            triggerThresholdPx = 120f,
            maxOffsetPx = 60f,
            isDraggingGridItem = false,
            isOverlayOpen = true,
            config = defaultConfig,
        )
        assertFalse(whileOverlayOpen.armed)
        assertNull(HomeGestureEngine.resolveVerticalEnd(whileOverlayOpen, false, true, defaultConfig))
    }

    @Test
    fun disabledGestureNeverArmsEvenPastThreshold() {
        val disabled = defaultConfig.copy(swipeUp = GestureAction.NONE)
        val snap = HomeGestureEngine.updateVertical(
            previous = VerticalGestureSnapshot(),
            deltaY = -500f,
            triggerThresholdPx = 100f,
            maxOffsetPx = 60f,
            isDraggingGridItem = false,
            isOverlayOpen = false,
            config = disabled,
        )
        assertFalse(snap.armed)
        assertEquals(0f, snap.progress, 0.0001f)
        assertNull(HomeGestureEngine.resolveVerticalEnd(snap, false, false, disabled))
        assertNotNull(HomeGestureEngine.actionFor(SwipeDirection.DOWN, disabled))
    }

    @Test
    fun focusModeMutationStillAllowsEdgeOverscrollAfterPageCountDrops() {
        val apps = (1..36).map { app("com.social$it", "Social $it") } +
            listOf(app("com.android.settings", "Settings"))
        val initial = LauncherStateProjector.project(
            rawApps = apps,
            settings = LauncherSettings(activeFocusMode = FocusMode.STANDARD, secondaryGridRows = 5, homeGridColumns = 4),
            searchQuery = "",
        )
        assertTrue(initial.secondaryPages.size >= 2)

        val clampedAfterShrink = HomeGestureEngine.clampPageIndex(
            currentPage = initial.secondaryPages.size,
            totalPages = 1,
        )
        assertEquals(0, clampedAfterShrink)
        val overscrollAfter = HomeGestureEngine.updateHorizontalOverscroll(
            previous = HorizontalOverscrollSnapshot(),
            unconsumedDeltaX = -200f,
            currentPage = clampedAfterShrink,
            totalPages = 1,
            triggerThresholdPx = 120f,
            maxOffsetPx = 60f,
            isDraggingGridItem = false,
            isOverlayOpen = false,
            config = defaultConfig,
        )
        assertEquals(
            GestureAction.CAMERA,
            HomeGestureEngine.resolveHorizontalEnd(overscrollAfter, false, false, defaultConfig),
        )
    }
}
