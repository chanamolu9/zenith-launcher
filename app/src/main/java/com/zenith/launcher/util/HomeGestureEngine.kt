package com.zenith.launcher.util

import com.zenith.launcher.model.GestureAction
import kotlin.math.abs
import kotlin.math.sign

enum class SwipeDirection {
    UP,
    DOWN,
    LEFT,
    RIGHT,
}

data class VerticalGestureSnapshot(
    val rawY: Float = 0f,
    val direction: SwipeDirection? = null,
    val armed: Boolean = false,
    val progress: Float = 0f,
    val dampedOffsetPx: Float = 0f,
)

data class HorizontalOverscrollSnapshot(
    val rawX: Float = 0f,
    val direction: SwipeDirection? = null,
    val armed: Boolean = false,
    val progress: Float = 0f,
    val dampedOffsetPx: Float = 0f,
)

data class GestureActionsConfig(
    val swipeUp: GestureAction = GestureAction.APP_DRAWER,
    val swipeDown: GestureAction = GestureAction.SEARCH,
    val swipeLeft: GestureAction = GestureAction.CAMERA,
    val swipeRight: GestureAction = GestureAction.QUICK_NOTES,
    val doubleTap: GestureAction = GestureAction.LOCK_SCREEN,
)

/**
 * Pure-Kotlin state machine governing Home screen vertical gestures, horizontal edge-overscroll
 * gestures (compatible with Multi-Page HorizontalPager), page-index clamping after mutations
 * (e.g., adding/deleting a folder or hiding apps), and stuck-drag recovery guards.
 */
object HomeGestureEngine {

    const val VERTICAL_SLOP_PX = 14f
    const val HORIZONTAL_OVERSCROLL_SLOP_PX = 18f

    fun actionFor(direction: SwipeDirection?, config: GestureActionsConfig): GestureAction =
        when (direction) {
            SwipeDirection.UP -> config.swipeUp
            SwipeDirection.DOWN -> config.swipeDown
            SwipeDirection.LEFT -> config.swipeLeft
            SwipeDirection.RIGHT -> config.swipeRight
            null -> GestureAction.NONE
        }

    fun updateVertical(
        previous: VerticalGestureSnapshot,
        deltaY: Float,
        triggerThresholdPx: Float,
        maxOffsetPx: Float,
        isDraggingGridItem: Boolean,
        isOverlayOpen: Boolean,
        config: GestureActionsConfig,
    ): VerticalGestureSnapshot {
        if (isDraggingGridItem || isOverlayOpen) return VerticalGestureSnapshot()

        val safeThreshold = triggerThresholdPx.coerceAtLeast(1f)
        val safeMax = maxOffsetPx.coerceAtLeast(1f)
        val rawY = previous.rawY + deltaY
        val absY = abs(rawY)
        val dir = when {
            absY < VERTICAL_SLOP_PX -> null
            rawY < 0f -> SwipeDirection.UP
            else -> SwipeDirection.DOWN
        }
        val candidate = actionFor(dir, config)
        val progress = if (candidate == GestureAction.NONE) {
            0f
        } else {
            (absY / safeThreshold).coerceIn(0f, 1f)
        }
        val armed = candidate != GestureAction.NONE && absY >= safeThreshold
        val damped = rawY.sign * (safeMax * (1f - 1f / (1f + absY / (safeMax * 2.2f))))
        return VerticalGestureSnapshot(
            rawY = rawY,
            direction = dir,
            armed = armed,
            progress = progress,
            dampedOffsetPx = damped,
        )
    }

    fun resolveVerticalEnd(
        snapshot: VerticalGestureSnapshot,
        isDraggingGridItem: Boolean,
        isOverlayOpen: Boolean,
        config: GestureActionsConfig,
    ): GestureAction? {
        if (isDraggingGridItem || isOverlayOpen) return null
        if (!snapshot.armed || snapshot.direction == null) return null
        val action = actionFor(snapshot.direction, config)
        return action.takeIf { it != GestureAction.NONE }
    }

    /**
     * Evaluates horizontal overscroll past the outer edges of the Home pager:
     * - Swiping RIGHT (deltaX > 0) past page 0 triggers [GestureActionsConfig.swipeRight].
     * - Swiping LEFT (deltaX < 0) past the last page triggers [GestureActionsConfig.swipeLeft].
     * - When there is only 1 page, both edges are immediately eligible.
     */
    fun updateHorizontalOverscroll(
        previous: HorizontalOverscrollSnapshot,
        unconsumedDeltaX: Float,
        currentPage: Int,
        totalPages: Int,
        triggerThresholdPx: Float,
        maxOffsetPx: Float,
        isDraggingGridItem: Boolean,
        isOverlayOpen: Boolean,
        config: GestureActionsConfig,
    ): HorizontalOverscrollSnapshot {
        if (isDraggingGridItem || isOverlayOpen || totalPages <= 0) {
            return HorizontalOverscrollSnapshot()
        }
        val safePage = clampPageIndex(currentPage, totalPages)
        val atFirstPage = safePage == 0
        val atLastPage = safePage == totalPages - 1
        val safeThreshold = triggerThresholdPx.coerceAtLeast(1f)
        val safeMax = maxOffsetPx.coerceAtLeast(1f)

        val candidateRaw = previous.rawX + unconsumedDeltaX
        // Reject overscroll going inward toward an existing neighboring page
        val rawX = when {
            candidateRaw > 0f && !atFirstPage -> 0f
            candidateRaw < 0f && !atLastPage -> 0f
            else -> candidateRaw
        }
        val absX = abs(rawX)
        val dir = when {
            absX < HORIZONTAL_OVERSCROLL_SLOP_PX -> null
            rawX > 0f && atFirstPage -> SwipeDirection.RIGHT
            rawX < 0f && atLastPage -> SwipeDirection.LEFT
            else -> null
        }
        val action = actionFor(dir, config)
        val progress = if (action == GestureAction.NONE) {
            0f
        } else {
            (absX / safeThreshold).coerceIn(0f, 1f)
        }
        val armed = action != GestureAction.NONE && absX >= safeThreshold
        val damped = rawX.sign * (safeMax * (1f - 1f / (1f + absX / (safeMax * 2.0f))))
        return HorizontalOverscrollSnapshot(
            rawX = rawX,
            direction = dir,
            armed = armed,
            progress = progress,
            dampedOffsetPx = damped,
        )
    }

    fun resolveHorizontalEnd(
        snapshot: HorizontalOverscrollSnapshot,
        isDraggingGridItem: Boolean,
        isOverlayOpen: Boolean,
        config: GestureActionsConfig,
    ): GestureAction? {
        if (isDraggingGridItem || isOverlayOpen) return null
        if (!snapshot.armed || snapshot.direction == null) return null
        val action = actionFor(snapshot.direction, config)
        return action.takeIf { it != GestureAction.NONE }
    }

    /** Ensures pager currentPage stays valid if adding a folder or hiding apps removes a page. */
    fun clampPageIndex(currentPage: Int, totalPages: Int): Int {
        if (totalPages <= 1) return 0
        return currentPage.coerceIn(0, totalPages - 1)
    }

    /**
     * Guards against stuck drag state after a list mutation (e.g., folder created, app moved
     * into a folder, Focus Mode switched, or overlay opened mid-drag).
     */
    fun shouldResetDragState(
        draggingKey: String?,
        visibleStableKeys: Set<String>,
        isOverlayOpen: Boolean,
    ): Boolean {
        if (draggingKey == null) return false
        if (isOverlayOpen) return true
        return draggingKey !in visibleStableKeys
    }
}
