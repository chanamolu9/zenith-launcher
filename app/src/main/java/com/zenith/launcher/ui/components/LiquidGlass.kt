package com.zenith.launcher.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp

import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.drawscope.translate
import com.zenith.launcher.model.AppIconShape
import com.zenith.launcher.model.WeatherCondition

/** Draw-phase tilt state so tilt updates NEVER trigger composition across icons/cards. */
val LocalGlassTiltState = compositionLocalOf<State<Offset>> { mutableStateOf(Offset.Zero) }

/** Active weather condition for subtle raindrop / frost micro-glints on Liquid Glass rims. */
val LocalGlassWeatherCondition = compositionLocalOf<WeatherCondition?> { null }

/** Live Liquid Glass Studio frost intensity multiplier (0.55f..1.35f). */
val LocalGlassFrostLevel = compositionLocalOf { 1.0f }

/** Live Liquid Glass Studio dynamic sky accent tint (null when disabled). */
val LocalDynamicSkyAccent = compositionLocalOf<Color?> { null }

/** Live Liquid Glass Studio global app icon corner shape override. */
val LocalAppIconShape = compositionLocalOf { AppIconShape.ADAPTIVE }

/** Active icon pack package key so AppIconView re-fetches icons when pack changes. */
val LocalIconPackKey = compositionLocalOf { "" }

/** Whether unread notification badges show numeric counts instead of a subtle dot. */
val LocalShowUnreadBadgeCount = compositionLocalOf { false }

private val RainBeadPositions = floatArrayOf(0.18f, 0.44f, 0.76f)

/**
 * Optical prominence tiers inspired by iOS 26 Liquid Glass design guidelines,
 * implemented natively for Android Jetpack Compose with availability-safe fallbacks.
 */
enum class LiquidGlassProminence {
    /** Tier 1 · Clear Glass (16% scrim) for Home clock, weather/battery pills, and page dots. */
    CLEAR,
    /** Tier 2 · Subtle Glass (38% scrim) for App Drawer rows, Secondary Pages, and Frequent Dock. */
    SUBTLE,
    /** Tier 3 · Regular Glass (62% scrim) for Settings Hub, Submenus, and Now Playing. */
    REGULAR,
    /** Tier 4 · Prominent Glass (86% scrim) for App Actions Sheet, Text Fields, and Dialogs. */
    PROMINENT,
}

/**
 * Core Liquid Glass modifier — zero per-frame Brush/Shader allocations at 120Hz.
 */
@Composable
fun Modifier.liquidGlass(
    shape: Shape = com.zenith.launcher.ui.theme.ZenithShapes.Section,
    prominence: LiquidGlassProminence = LiquidGlassProminence.REGULAR,
    tint: Color? = null,
    enabled: Boolean = true,
    interactive: Boolean = false,
    interactionSource: MutableInteractionSource? = null,
): Modifier {
    val colorScheme = MaterialTheme.colorScheme
    val isDark = colorScheme.background.luminance() < 0.45f
    val tiltState = LocalGlassTiltState.current
    val weatherCondition = LocalGlassWeatherCondition.current
    val frostLevel = LocalGlassFrostLevel.current.coerceIn(0.55f, 1.35f)
    val skyAccent = LocalDynamicSkyAccent.current
    val hasInteractionPress = interactive && interactionSource != null
    val isPressed = if (hasInteractionPress) {
        interactionSource!!.collectIsPressedAsState().value
    } else {
        false
    }

    val pressScale = if (hasInteractionPress) {
        animateFloatAsState(
            targetValue = if (isPressed) 0.968f else 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMedium,
            ),
            label = "glassPressScale",
        )
    } else {
        null
    }
    val pressGlow = if (hasInteractionPress) {
        animateFloatAsState(
            targetValue = if (isPressed) 1f else 0f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMedium,
            ),
            label = "glassPressGlow",
        )
    } else {
        null
    }

    if (!enabled) {
        val fallbackFill by animateColorAsState(
            targetValue = tint?.copy(alpha = 0.16f)
                ?: colorScheme.onBackground.copy(alpha = if (isPressed) 0.09f else 0.05f),
            label = "fallbackFill",
        )
        return this
            .then(
                if (pressScale != null) {
                    Modifier.graphicsLayer {
                        val s = pressScale.value
                        scaleX = s
                        scaleY = s
                    }
                } else {
                    Modifier
                }
            )
            .clip(shape)
            .drawWithCache {
                val outline = shape.createOutline(size, layoutDirection, this)
                onDrawBehind {
                    drawOutline(outline = outline, color = fallbackFill)
                }
            }
    }

    val baseHighlight = Color.White
    val baseShadow = if (isDark) Color.Black else colorScheme.onBackground
    val frostedBackdrop = if (isDark) {
        val baseAlpha = when (prominence) {
            LiquidGlassProminence.CLEAR -> 0.16f
            LiquidGlassProminence.SUBTLE -> 0.38f
            LiquidGlassProminence.REGULAR -> 0.62f
            LiquidGlassProminence.PROMINENT -> 0.86f
        }
        com.zenith.launcher.ui.theme.ZenithTokens.glassFill(
            colorScheme,
            isDark,
            (baseAlpha * frostLevel).coerceIn(0.08f, 0.95f),
        )
    } else {
        val baseAlpha = when (prominence) {
            LiquidGlassProminence.CLEAR -> 0.42f
            LiquidGlassProminence.SUBTLE -> 0.62f
            LiquidGlassProminence.REGULAR -> 0.78f
            LiquidGlassProminence.PROMINENT -> 0.92f
        }
        com.zenith.launcher.ui.theme.ZenithTokens.glassFill(
            colorScheme,
            isDark,
            (baseAlpha * frostLevel).coerceIn(0.24f, 0.97f),
        )
    }

    val topFillAlpha = when (prominence) {
        LiquidGlassProminence.CLEAR -> if (isDark) 0.08f else 0.40f
        LiquidGlassProminence.SUBTLE -> if (isDark) 0.10f else 0.50f
        LiquidGlassProminence.REGULAR -> if (isDark) 0.13f else 0.62f
        LiquidGlassProminence.PROMINENT -> if (isDark) 0.16f else 0.72f
    }
    val bottomFillAlpha = when (prominence) {
        LiquidGlassProminence.CLEAR -> if (isDark) 0.025f else 0.20f
        LiquidGlassProminence.SUBTLE -> if (isDark) 0.04f else 0.28f
        LiquidGlassProminence.REGULAR -> if (isDark) 0.055f else 0.36f
        LiquidGlassProminence.PROMINENT -> if (isDark) 0.07f else 0.48f
    }
    val rimTopAlpha = when (prominence) {
        LiquidGlassProminence.CLEAR -> if (isDark) 0.22f else 0.78f
        LiquidGlassProminence.SUBTLE -> if (isDark) 0.26f else 0.85f
        LiquidGlassProminence.REGULAR -> if (isDark) 0.34f else 0.92f
        LiquidGlassProminence.PROMINENT -> if (isDark) 0.46f else 0.98f
    }
    val rimBottomAlpha = when (prominence) {
        LiquidGlassProminence.CLEAR -> if (isDark) 0.08f else 0.14f
        LiquidGlassProminence.SUBTLE -> if (isDark) 0.10f else 0.18f
        LiquidGlassProminence.REGULAR -> if (isDark) 0.14f else 0.24f
        LiquidGlassProminence.PROMINENT -> if (isDark) 0.20f else 0.30f
    }

    val tintOverlay = tint ?: skyAccent ?: colorScheme.primary
    val tintAlpha = when {
        tint != null && prominence == LiquidGlassProminence.PROMINENT -> if (isDark) 0.24f else 0.20f
        tint != null -> if (isDark) 0.18f else 0.14f
        skyAccent != null -> if (isDark) 0.10f else 0.08f
        else -> if (isDark) 0.035f else 0.03f
    }

    return this
        .then(
            if (pressScale != null) {
                Modifier.graphicsLayer {
                    val s = pressScale.value
                    scaleX = s
                    scaleY = s
                }
            } else {
                Modifier
            }
        )
        .clip(shape)
        .then(
            if (interactive && interactionSource == null) {
                Modifier.reactiveGlassTouch(
                    enabled = true,
                    pressedScale = 0.968f,
                    glowColor = tintOverlay,
                    glowAlpha = 0.20f,
                )
            } else {
                Modifier
            }
        )
        .drawWithCache {
            val outline = shape.createOutline(size, layoutDirection, this)
            val strokeWidthPx = 1.dp.toPx()

            val bodyGradient = Brush.verticalGradient(
                colors = listOf(
                    baseHighlight.copy(alpha = topFillAlpha.coerceAtMost(0.92f)),
                    baseHighlight.copy(alpha = bottomFillAlpha.coerceAtMost(0.84f)),
                ),
            )

            val tintGradient = Brush.linearGradient(
                colors = listOf(
                    tintOverlay.copy(alpha = tintAlpha.coerceAtMost(0.45f)),
                    tintOverlay.copy(alpha = (tintAlpha * 0.45f).coerceAtMost(0.25f)),
                ),
                start = Offset(0f, 0f),
                end = Offset(size.width, size.height),
            )

            val topSheen = Brush.verticalGradient(
                colorStops = arrayOf(
                    0.0f to baseHighlight.copy(alpha = if (isDark) 0.14f else 0.36f),
                    0.35f to baseHighlight.copy(alpha = 0.02f),
                    1.0f to Color.Transparent,
                ),
            )

            val cachedPressGlowBrush = Brush.radialGradient(
                colors = listOf(
                    baseHighlight.copy(alpha = 0.18f),
                    Color.Transparent,
                ),
                center = Offset(size.width * 0.5f, size.height * 0.5f),
                radius = (size.maxDimension * 0.72f).coerceAtLeast(1f),
            )

            val tiltSheenRadius = (size.maxDimension * 0.68f).coerceAtLeast(1f)
            val tiltBaseX = size.width * 0.5f
            val tiltBaseY = size.height * 0.28f
            val cachedTiltSheenBrush = Brush.radialGradient(
                colors = listOf(
                    (skyAccent ?: baseHighlight).copy(alpha = if (isDark) 0.16f else 0.24f),
                    (skyAccent ?: baseHighlight).copy(alpha = if (isDark) 0.05f else 0.08f),
                    Color.Transparent,
                ),
                center = Offset.Zero,
                radius = tiltSheenRadius,
            )

            // Zero-allocation rotating specular rim reflection powered by Shader localMatrix
            val rimShader = android.graphics.LinearGradient(
                0f,
                0f,
                size.width.coerceAtLeast(1f),
                size.height.coerceAtLeast(1f),
                intArrayOf(
                    android.graphics.Color.argb(
                        ((rimTopAlpha.coerceAtMost(1f)) * 255f).toInt(),
                        255, 255, 255,
                    ),
                    android.graphics.Color.argb(
                        ((rimTopAlpha * 0.28f).coerceIn(0f, 1f) * 255f).toInt(),
                        255, 255, 255,
                    ),
                    android.graphics.Color.argb(
                        ((if (isDark) 0.12f else 0.08f) * 255f).toInt(),
                        if (isDark) 0 else 16,
                        if (isDark) 0 else 19,
                        if (isDark) 0 else 26,
                    ),
                    android.graphics.Color.argb(
                        ((rimBottomAlpha.coerceIn(0f, 1f)) * 255f).toInt(),
                        255, 255, 255,
                    ),
                ),
                floatArrayOf(0.0f, 0.38f, 0.72f, 1.0f),
                android.graphics.Shader.TileMode.CLAMP,
            )
            val rimMatrix = android.graphics.Matrix()
            val dynamicRimBrush = androidx.compose.ui.graphics.ShaderBrush(rimShader)

            val frostBrush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0.0f to Color(0xFFE6F4FF).copy(alpha = 0.22f),
                    0.20f to Color.Transparent,
                    1.0f to Color.Transparent,
                ),
            )
            val frostStroke = Stroke(width = 1.6.dp.toPx())
            val rimStroke = Stroke(width = strokeWidthPx)

            val showRainGlints = prominence != LiquidGlassProminence.SUBTLE &&
                (weatherCondition == WeatherCondition.RAIN || weatherCondition == WeatherCondition.THUNDERSTORM)
            val showFrostRim = prominence != LiquidGlassProminence.SUBTLE &&
                weatherCondition == WeatherCondition.SNOW

            onDrawBehind {
                // Zero per-frame Brush/Array allocations at 120Hz!
                val tilt = tiltState.value
                val glow = pressGlow?.value ?: 0f

                // 0. Smoked / frosted readability backing behind optical glass
                drawOutline(outline = outline, color = frostedBackdrop)
                // 1. Translucent optical body
                drawOutline(outline = outline, brush = bodyGradient)
                // 2. Subtle Material You / Dynamic Sky accent tint refraction
                drawOutline(outline = outline, brush = tintGradient)
                // 3. Upper surface light sheen + seamless tilt-reactive circular highlight (zero rect cutoff!)
                drawOutline(outline = outline, brush = topSheen)
                if (tilt.x != 0f || tilt.y != 0f) {
                    translate(
                        left = tiltBaseX + tilt.x * size.width * 0.30f,
                        top = tiltBaseY + tilt.y * size.height * 0.22f,
                    ) {
                        drawCircle(
                            brush = cachedTiltSheenBrush,
                            radius = tiltSheenRadius,
                            center = Offset.Zero,
                        )
                    }
                }
                // 4. Interactive radial touch glow when pressed (cached brush + alpha)
                if (glow > 0.01f) {
                    drawOutline(outline = outline, brush = cachedPressGlowBrush, alpha = glow)
                }
                // 5. Crisp directional tilt-reactive specular rim border (zero per-frame allocations!)
                rimMatrix.reset()
                if (tilt.x != 0f || tilt.y != 0f) {
                    rimMatrix.setTranslate(
                        tilt.x * size.width * 0.26f,
                        tilt.y * size.height * 0.20f,
                    )
                    rimMatrix.postRotate(
                        tilt.x * 28f,
                        size.width * 0.5f,
                        size.height * 0.5f,
                    )
                }
                rimShader.setLocalMatrix(rimMatrix)
                drawOutline(outline = outline, brush = dynamicRimBrush, style = rimStroke)
                // 6. Weather-reactive micro-glints along upper glass edge
                if (showRainGlints && size.width > 90f) {
                    val beadY = 2.5.dp.toPx()
                    for (frac in RainBeadPositions) {
                        val bx = size.width * frac + tilt.x * 4.dp.toPx()
                        drawCircle(
                            color = Color(0xFFD8EEFF).copy(alpha = 0.24f),
                            radius = 2.2.dp.toPx(),
                            center = Offset(bx, beadY),
                        )
                        drawCircle(
                            color = Color.White.copy(alpha = 0.55f),
                            radius = 0.9.dp.toPx(),
                            center = Offset(bx - 0.6.dp.toPx(), beadY - 0.6.dp.toPx()),
                        )
                    }
                } else if (showFrostRim) {
                    drawOutline(outline = outline, brush = frostBrush, style = frostStroke)
                }
            }
        }
}

/**
 * Reusable Liquid Glass surface box for cards, pills, and floating chrome.
 */
@Composable
fun LiquidGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = com.zenith.launcher.ui.theme.ZenithShapes.Section,
    prominence: LiquidGlassProminence = LiquidGlassProminence.REGULAR,
    tint: Color? = null,
    enabled: Boolean = true,
    interactive: Boolean = false,
    interactionSource: MutableInteractionSource? = null,
    contentAlignment: Alignment = Alignment.Center,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        contentAlignment = contentAlignment,
        modifier = modifier.liquidGlass(
            shape = shape,
            prominence = prominence,
            tint = tint,
            enabled = enabled,
            interactive = interactive,
            interactionSource = interactionSource,
        ),
        content = content,
    )
}

/**
 * Soft ambient radial light backdrop behind Liquid Glass surfaces when system wallpaper
 * is disabled, giving the glass real tonal contrast and optical depth without visual noise.
 */
@Composable
fun AmbientLiquidBackdrop(
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    if (!enabled) return
    val primary = MaterialTheme.colorScheme.primary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.45f
    val primaryAlpha = if (isDark) 0.14f else 0.12f
    val secondaryAlpha = if (isDark) 0.10f else 0.09f

    Box(
        modifier = modifier.drawWithCache {
            val topGlow = Brush.radialGradient(
                colors = listOf(
                    primary.copy(alpha = primaryAlpha),
                    Color.Transparent,
                ),
                center = Offset(size.width * 0.18f, size.height * 0.14f),
                radius = size.maxDimension * 0.58f,
            )
            val bottomGlow = Brush.radialGradient(
                colors = listOf(
                    tertiary.copy(alpha = secondaryAlpha),
                    Color.Transparent,
                ),
                center = Offset(size.width * 0.86f, size.height * 0.82f),
                radius = size.maxDimension * 0.54f,
            )
            onDrawBehind {
                drawRoundRect(
                    brush = topGlow,
                    cornerRadius = CornerRadius.Zero,
                )
                drawRoundRect(
                    brush = bottomGlow,
                    cornerRadius = CornerRadius.Zero,
                )
            }
        },
    )
}
