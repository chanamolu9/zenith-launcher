package com.zenith.launcher.ui.components

import android.graphics.Rect
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.semantics.Role
import kotlin.math.roundToInt

/**
 * Tactile spring scale feedback responding immediately to press/release.
 */
fun Modifier.springPressScale(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.96f,
): Modifier = composed {
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale = animateFloatAsState(
        targetValue = if (isPressed) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "pressScale",
    )
    graphicsLayer {
        val s = scale.value
        scaleX = s
        scaleY = s
    }
}

/**
 * Standard tactile click target with immediate spring compression and the theme ripple.
 */
fun Modifier.zenithClickable(
    enabled: Boolean = true,
    role: Role? = null,
    onClick: () -> Unit,
): Modifier = composed {
    val source = remember { MutableInteractionSource() }
    springPressScale(source, pressedScale = 0.98f).clickable(
        interactionSource = source,
        indication = LocalIndication.current,
        enabled = enabled,
        role = role,
        onClick = onClick,
    )
}

/**
 * Icon button with Zenith's shared tactile press scale.
 */
@Composable
fun ZenithMotionIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    IconButton(
        onClick = onClick,
        modifier = modifier.springPressScale(source),
        interactionSource = source,
        content = content,
    )
}

/**
 * Reactive Liquid Glass touch feedback:
 * - Tracks the exact finger contact point passively on [PointerEventPass.Initial] so it never
 *   steals clicks, long-presses, drags, or pager swipes.
 * - Combines damped spring press compression with a zero-allocation cached radial specular
 *   light bloom positioned at the touch point.
 */
fun Modifier.reactiveGlassTouch(
    enabled: Boolean = true,
    pressedScale: Float = 0.965f,
    glowColor: Color = Color.White,
    glowAlpha: Float = 0.24f,
): Modifier = composed {
    if (!enabled) return@composed this

    var isPressed by remember { mutableStateOf(false) }
    val touchOriginRef = remember { arrayOfNulls<Offset>(1) }

    val scaleState = animateFloatAsState(
        targetValue = if (isPressed) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "reactiveTouchScale",
    )
    val bloomState = animateFloatAsState(
        targetValue = if (isPressed) 1f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = if (isPressed) Spring.StiffnessHigh else Spring.StiffnessMediumLow,
        ),
        label = "reactiveTouchBloom",
    )

    this
        .pointerInput(Unit) {
            val slopSq = viewConfiguration.touchSlop * viewConfiguration.touchSlop
            awaitEachGesture {
                val down = awaitFirstDown(
                    requireUnconsumed = false,
                    pass = PointerEventPass.Initial,
                )
                val startPos = down.position
                touchOriginRef[0] = startPos
                isPressed = true
                // Immediately release press state once finger travels past touch slop (e.g., pager swipe / scroll)
                // so icons never stay shrunk or allocate gradients while swiping across pages!
                try {
                    while (true) {
                        val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                        val active = event.changes.firstOrNull { it.id == down.id }
                        if (active == null || !active.pressed) {
                            break
                        }
                        val dx = active.position.x - startPos.x
                        val dy = active.position.y - startPos.y
                        if (dx * dx + dy * dy > slopSq) {
                            break
                        }
                    }
                } finally {
                    isPressed = false
                }
            }
        }
        .graphicsLayer {
            val s = scaleState.value
            scaleX = s
            scaleY = s
        }
        .drawWithCache {
            val radius = (size.maxDimension * 0.85f).coerceAtLeast(36f)
            val cachedBloomBrush = Brush.radialGradient(
                colors = listOf(
                    glowColor.copy(alpha = glowAlpha),
                    glowColor.copy(alpha = glowAlpha * 0.25f),
                    Color.Transparent,
                ),
                center = Offset.Zero,
                radius = radius,
            )
            onDrawWithContent {
                drawContent()
                val bloom = bloomState.value
                val origin = touchOriginRef[0]
                if (bloom > 0.01f && origin != null) {
                    translate(left = origin.x, top = origin.y) {
                        drawCircle(
                            brush = cachedBloomBrush,
                            radius = radius,
                            center = Offset.Zero,
                            alpha = bloom,
                        )
                    }
                }
            }
        }
}

/**
 * Bounded directional glass press lean/grow physics (inspired by DroidGlass):
 * applies a subtle `min * tanh(0.05 * offset / min)` translation toward finger drag
 * strictly in the draw phase (`graphicsLayer`), intended ONLY for dominant floating
 * surfaces like Now Playing — never dense grid or drawer rows.
 */
fun Modifier.directionalGlassLean(
    enabled: Boolean = true,
    maxShiftDp: Float = 6f,
    pressedScale: Float = 1.018f,
): Modifier = composed {
    if (!enabled) return@composed this

    var targetOffset by remember { mutableStateOf(Offset.Zero) }
    var isPressed by remember { mutableStateOf(false) }

    val scaleState = animateFloatAsState(
        targetValue = if (isPressed) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = 0.8f,
            stiffness = 380f,
        ),
        label = "glassLeanScale",
    )
    val leanXState = animateFloatAsState(
        targetValue = targetOffset.x,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 380f),
        label = "glassLeanX",
    )
    val leanYState = animateFloatAsState(
        targetValue = targetOffset.y,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 380f),
        label = "glassLeanY",
    )

    this
        .pointerInput(maxShiftDp) {
            awaitEachGesture {
                val down = awaitFirstDown(
                    requireUnconsumed = false,
                    pass = PointerEventPass.Initial,
                )
                val origin = down.position
                val maxShiftPx = maxShiftDp * density
                isPressed = true
                try {
                    while (true) {
                        val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                        val active = event.changes.firstOrNull { it.id == down.id }
                        if (active == null || !active.pressed) break
                        val dx = active.position.x - origin.x
                        val dy = active.position.y - origin.y
                        val boundedX = (maxShiftPx * kotlin.math.tanh(0.05f * dx / maxShiftPx.coerceAtLeast(1f)))
                        val boundedY = (maxShiftPx * kotlin.math.tanh(0.05f * dy / maxShiftPx.coerceAtLeast(1f)))
                        targetOffset = Offset(boundedX, boundedY)
                    }
                } finally {
                    isPressed = false
                    targetOffset = Offset.Zero
                }
            }
        }
        .graphicsLayer {
            val s = scaleState.value
            scaleX = s
            scaleY = s
            translationX = leanXState.value
            translationY = leanYState.value
        }
}

/**
 * Converts Compose [LayoutCoordinates] into Android screen-space [Rect] for
 * native clip-reveal app launch transitions.
 */
fun LayoutCoordinates.toAndroidRect(): Rect {
    val b = boundsInWindow()
    return Rect(
        b.left.roundToInt(),
        b.top.roundToInt(),
        b.right.roundToInt(),
        b.bottom.roundToInt(),
    )
}
