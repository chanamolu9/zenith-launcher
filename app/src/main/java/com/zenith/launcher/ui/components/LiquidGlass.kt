package com.zenith.launcher.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

import androidx.compose.runtime.compositionLocalOf
import com.zenith.launcher.model.WeatherCondition

/** Normalized (-1..1) phone tilt vector powering tilt-reactive Liquid Glass specular highlights. */
val LocalGlassTilt = compositionLocalOf { Offset.Zero }

/** Active weather condition for subtle raindrop / frost micro-glints on Liquid Glass rims. */
val LocalGlassWeatherCondition = compositionLocalOf<WeatherCondition?> { null }

/**
 * Optical prominence tiers inspired by iOS 26 Liquid Glass design guidelines,
 * implemented natively for Android Jetpack Compose with availability-safe fallbacks.
 */
enum class LiquidGlassProminence {
    /** Tier 1 · Clear Glass (16% scrim) for Home clock, weather/battery pills, and page dots. */
    CLEAR,
    /** Tier 2 · Subtle Glass (38% scrim) for App Drawer rows, Secondary Pages, and Frequent Dock. */
    SUBTLE,
    /** Tier 3 · Regular Glass (62% scrim) for Control Center, Settings Hub, Submenus, and Now Playing. */
    REGULAR,
    /** Tier 4 · Prominent Glass (86% scrim) for App Actions Sheet, Text Fields, and Dialogs. */
    PROMINENT,
}

/**
 * Core Liquid Glass modifier.
 *
 * Guidelines applied:
 * - Apply after layout/size modifiers so clipping and specular rims align crisply.
 * - Enable [interactive] only for tappable or focusable controls to provide tactile
 *   spring compression and specular touch illumination.
 * - Uses consistent translucent depth following the 4-tier Liquid Glass Sky Matrix,
 *   tilt-reactive directional specular rim highlights, weather-aware micro-glints,
 *   and inner top-edge refraction sheen.
 */
@Composable
fun Modifier.liquidGlass(
    shape: Shape = RoundedCornerShape(22.dp),
    prominence: LiquidGlassProminence = LiquidGlassProminence.REGULAR,
    tint: Color? = null,
    enabled: Boolean = true,
    interactive: Boolean = false,
    interactionSource: MutableInteractionSource? = null,
): Modifier {
    val colorScheme = MaterialTheme.colorScheme
    val isDark = colorScheme.background.luminance() < 0.45f
    val tilt = LocalGlassTilt.current
    val weatherCondition = LocalGlassWeatherCondition.current
    val isPressed = if (interactive && interactionSource != null) {
        interactionSource.collectIsPressedAsState().value
    } else {
        false
    }

    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.968f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "glassPressScale",
    )
    val pressGlow by animateFloatAsState(
        targetValue = if (isPressed) 1f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "glassPressGlow",
    )

    if (!enabled) {
        // Clean non-glass fallback surface
        val fallbackFill by animateColorAsState(
            targetValue = tint?.copy(alpha = 0.16f)
                ?: colorScheme.onBackground.copy(alpha = if (isPressed) 0.09f else 0.05f),
            label = "fallbackFill",
        )
        return this
            .graphicsLayer {
                if (interactive) {
                    scaleX = pressScale
                    scaleY = pressScale
                }
            }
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
        val alpha = when (prominence) {
            LiquidGlassProminence.CLEAR -> 0.16f
            LiquidGlassProminence.SUBTLE -> 0.38f
            LiquidGlassProminence.REGULAR -> 0.62f
            LiquidGlassProminence.PROMINENT -> 0.86f
        }
        Color(0xFF0A1224).copy(alpha = alpha)
    } else {
        val alpha = when (prominence) {
            LiquidGlassProminence.CLEAR -> 0.42f
            LiquidGlassProminence.SUBTLE -> 0.62f
            LiquidGlassProminence.REGULAR -> 0.78f
            LiquidGlassProminence.PROMINENT -> 0.92f
        }
        Color(0xFFF6F9FF).copy(alpha = alpha)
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

    val tintOverlay = tint ?: colorScheme.primary
    val tintAlpha = when {
        tint != null && prominence == LiquidGlassProminence.PROMINENT -> if (isDark) 0.24f else 0.20f
        tint != null -> if (isDark) 0.18f else 0.14f
        else -> if (isDark) 0.035f else 0.03f
    }

    return this
        .graphicsLayer {
            if (interactive) {
                scaleX = pressScale
                scaleY = pressScale
            }
        }
        .clip(shape)
        .drawWithCache {
            val outline = shape.createOutline(size, layoutDirection, this)
            val strokeWidthPx = 1.dp.toPx()

            val bodyGradient = Brush.verticalGradient(
                colors = listOf(
                    baseHighlight.copy(alpha = (topFillAlpha + pressGlow * 0.07f).coerceAtMost(0.92f)),
                    baseHighlight.copy(alpha = (bottomFillAlpha + pressGlow * 0.04f).coerceAtMost(0.84f)),
                ),
            )

            val tintGradient = Brush.linearGradient(
                colors = listOf(
                    tintOverlay.copy(alpha = (tintAlpha + pressGlow * 0.08f).coerceAtMost(0.45f)),
                    tintOverlay.copy(alpha = (tintAlpha * 0.45f).coerceAtMost(0.25f)),
                ),
                start = Offset(0f, 0f),
                end = Offset(size.width, size.height),
            )

            // Top specular refraction sheen
            val topSheen = Brush.verticalGradient(
                colorStops = arrayOf(
                    0.0f to baseHighlight.copy(alpha = if (isDark) 0.14f + pressGlow * 0.10f else 0.36f),
                    0.35f to baseHighlight.copy(alpha = 0.02f),
                    1.0f to Color.Transparent,
                ),
            )

            // Tilt-reactive directional Liquid Glass specular rim stroke
            val shiftX = tilt.x * size.width * 0.36f
            val shiftY = tilt.y * size.height * 0.30f
            val rimStart = Offset(
                x = (0f + shiftX).coerceIn(-size.width * 0.35f, size.width * 0.65f),
                y = (0f + shiftY).coerceIn(-size.height * 0.30f, size.height * 0.55f),
            )
            val rimEnd = Offset(
                x = (size.width + shiftX * 0.6f),
                y = (size.height + shiftY * 0.6f),
            )
            val rimGradient = Brush.linearGradient(
                colorStops = arrayOf(
                    0.0f to baseHighlight.copy(alpha = (rimTopAlpha + pressGlow * 0.18f).coerceAtMost(1f)),
                    0.38f to baseHighlight.copy(alpha = rimTopAlpha * 0.28f),
                    0.72f to baseShadow.copy(alpha = if (isDark) 0.12f else 0.08f),
                    1.0f to baseHighlight.copy(alpha = rimBottomAlpha + pressGlow * 0.10f),
                ),
                start = rimStart,
                end = rimEnd,
            )

            val showRainGlints = prominence != LiquidGlassProminence.SUBTLE &&
                (weatherCondition == WeatherCondition.RAIN || weatherCondition == WeatherCondition.THUNDERSTORM)
            val showFrostRim = prominence != LiquidGlassProminence.SUBTLE &&
                weatherCondition == WeatherCondition.SNOW

            onDrawBehind {
                // 0. Smoked / frosted readability backing behind optical glass
                drawOutline(outline = outline, color = frostedBackdrop)
                // 1. Translucent optical body
                drawOutline(outline = outline, brush = bodyGradient)
                // 2. Subtle Material You / accent tint refraction
                drawOutline(outline = outline, brush = tintGradient)
                // 3. Upper surface light sheen
                drawOutline(outline = outline, brush = topSheen)
                // 4. Interactive radial touch glow when pressed
                if (pressGlow > 0.01f) {
                    val glowBrush = Brush.radialGradient(
                        colors = listOf(
                            baseHighlight.copy(alpha = 0.16f * pressGlow),
                            Color.Transparent,
                        ),
                        center = Offset(size.width * 0.5f, size.height * 0.5f),
                        radius = size.maxDimension * 0.72f,
                    )
                    drawOutline(outline = outline, brush = glowBrush)
                }
                // 5. Crisp tilt-reactive directional specular rim border
                drawOutline(
                    outline = outline,
                    brush = rimGradient,
                    style = Stroke(width = strokeWidthPx),
                )
                // 6. Weather-reactive micro-glints along upper glass edge
                if (showRainGlints && size.width > 90f) {
                    val beadY = 2.5.dp.toPx()
                    val beadPositions = floatArrayOf(0.18f, 0.44f, 0.76f)
                    for (frac in beadPositions) {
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
                    drawOutline(
                        outline = outline,
                        brush = Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.0f to Color(0xFFE6F4FF).copy(alpha = 0.22f),
                                0.20f to Color.Transparent,
                                1.0f to Color.Transparent,
                            ),
                        ),
                        style = Stroke(width = 1.6.dp.toPx()),
                    )
                }
            }
        }
}

/**
 * Composable container implementing the `GlassEffectContainer` pattern:
 * groups multiple related Liquid Glass elements with consistent spacing.
 */
@Composable
fun LiquidGlassRowContainer(
    modifier: Modifier = Modifier,
    spacing: Dp = 10.dp,
    verticalAlignment: Alignment.Vertical = Alignment.CenterVertically,
    horizontalArrangement: Arrangement.Horizontal = Arrangement.spacedBy(spacing),
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier = modifier,
        verticalAlignment = verticalAlignment,
        horizontalArrangement = horizontalArrangement,
        content = content,
    )
}

@Composable
fun LiquidGlassColumnContainer(
    modifier: Modifier = Modifier,
    spacing: Dp = 10.dp,
    horizontalAlignment: Alignment.Horizontal = Alignment.Start,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = horizontalAlignment,
        verticalArrangement = Arrangement.spacedBy(spacing),
        content = content,
    )
}

/**
 * Reusable Liquid Glass surface box for cards, pills, and floating chrome.
 */
@Composable
fun LiquidGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(22.dp),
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
 * Framed Liquid Glass icon badge used for home list view icons and recent apps.
 */
@Composable
fun LiquidGlassIconBadge(
    enabled: Boolean,
    modifier: Modifier = Modifier,
    badgeSize: Dp = 42.dp,
    shape: Shape = CircleShape,
    content: @Composable BoxScope.() -> Unit,
) {
    LiquidGlassSurface(
        shape = shape,
        prominence = LiquidGlassProminence.SUBTLE,
        enabled = enabled,
        interactive = false,
        contentAlignment = Alignment.Center,
        modifier = modifier.size(badgeSize),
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
