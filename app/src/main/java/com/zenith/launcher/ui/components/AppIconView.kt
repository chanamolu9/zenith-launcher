package com.zenith.launcher.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.zenith.launcher.data.ZenithIconMemoryCache
import com.zenith.launcher.model.AppInfo
import com.zenith.launcher.model.GlassIconStyle
import com.zenith.launcher.util.IconContour
import com.zenith.launcher.util.LoadedAppIcon
import kotlin.math.roundToInt

private val CachedFrostedColorFilter: ColorFilter = ColorFilter.colorMatrix(
    ColorMatrix().apply { setToSaturation(0.28f) }
)

/**
 * Renders an app icon whose Liquid Glass lens dynamically adapts its exact shape
 * (Circle, exact measured Squircle corner radius, or unboxed Freeform) to each app's
 * own silhouette — engineered for zero-jank 120Hz scrolling:
 * - Reads cached icons synchronously on Frame 0 via [ZenithIconMemoryCache] (zero placeholder flash!)
 * - Reads tilt strictly in the draw phase via [LocalGlassTiltState] (zero recompositions!)
 * - Caches ALL outlines, strokes, brushes & ColorFilter (zero per-frame allocations!)
 * - Replaces heavy hardware `Modifier.shadow` layers with a lightweight optical edge ring
 */
@Composable
fun AppIconView(
    app: AppInfo,
    loadIcon: suspend (AppInfo) -> LoadedAppIcon?,
    modifier: Modifier = Modifier,
    size: Dp = 32.dp,
    glassStyle: GlassIconStyle = GlassIconStyle.STANDARD,
) {
    val iconPackKey = LocalIconPackKey.current
    val shapeOverride = LocalAppIconShape.current
    val cachedInitial = remember(app.componentKey, iconPackKey) { ZenithIconMemoryCache.get(app.componentKey) }
    var loaded by remember(app.componentKey, iconPackKey) {
        androidx.compose.runtime.mutableStateOf(cachedInitial)
    }
    androidx.compose.runtime.LaunchedEffect(app.componentKey, iconPackKey) {
        val currentCached = ZenithIconMemoryCache.get(app.componentKey)
        loaded = currentCached ?: loadIcon(app)
    }

    val contour = loaded?.contour ?: IconContour.CIRCLE
    val measuredRadiusPct = ((loaded?.cornerRadiusFraction ?: 0.5f) * 100f).roundToInt().coerceIn(14, 50)

    val dynamicShape = remember(contour, measuredRadiusPct, shapeOverride) {
        val forcedPct = shapeOverride.cornerPercent
        when {
            forcedPct == 50 -> CircleShape
            forcedPct != null -> RoundedCornerShape(percent = forcedPct)
            contour == IconContour.CIRCLE -> CircleShape
            contour == IconContour.SQUIRCLE -> RoundedCornerShape(percent = measuredRadiusPct)
            else -> CircleShape
        }
    }

    val applyGlassPlate = glassStyle != GlassIconStyle.STANDARD &&
        (shapeOverride.cornerPercent != null || contour != IconContour.FREEFORM)
    val primaryTint = LocalDynamicSkyAccent.current ?: MaterialTheme.colorScheme.primary
    val isDarkTheme = MaterialTheme.colorScheme.background.luminance() < 0.45f
    val tiltState = LocalGlassTiltState.current

    val containerModifier = modifier
        .size(size)
        .then(
            if (applyGlassPlate && glassStyle == GlassIconStyle.CLEAR_GLASS) {
                Modifier.clearGlassIconPlate(
                    shape = dynamicShape,
                    tiltState = tiltState,
                    isDark = isDarkTheme,
                )
            } else if (applyGlassPlate) {
                val isFrosted = glassStyle == GlassIconStyle.FROSTED_GLASS
                Modifier
                    .clip(dynamicShape)
                    .border(
                        width = 0.75.dp,
                        color = Color.Black.copy(alpha = 0.28f),
                        shape = dynamicShape,
                    )
                    .drawWithCache {
                        val outline = dynamicShape.createOutline(this.size, layoutDirection, this)
                        val strokeWidth = Stroke(width = 1.4.dp.toPx())
                        val backWash = if (isFrosted) {
                            Brush.linearGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.30f),
                                    primaryTint.copy(alpha = 0.14f),
                                    Color.White.copy(alpha = 0.10f),
                                ),
                            )
                        } else {
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.16f),
                                    Color.White.copy(alpha = 0.05f),
                                ),
                            )
                        }
                        val overlayWash = if (isFrosted) {
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.22f),
                                    primaryTint.copy(alpha = 0.10f),
                                    Color.Black.copy(alpha = 0.14f),
                                ),
                            )
                        } else {
                            Brush.verticalGradient(
                                colorStops = arrayOf(
                                    0.0f to Color.White.copy(alpha = 0.10f),
                                    0.55f to Color.Transparent,
                                    1.0f to Color.Black.copy(alpha = 0.14f),
                                ),
                            )
                        }
                        val domeRadius = this.size.maxDimension * 0.58f
                        val domeBaseX = this.size.width * 0.50f
                        val domeBaseY = this.size.height * 0.18f
                        val cachedMeniscusBrush = Brush.radialGradient(
                            colors = listOf(
                                Color.White.copy(alpha = if (isFrosted) 0.52f else 0.42f),
                                Color.White.copy(alpha = if (isFrosted) 0.16f else 0.10f),
                                Color.Transparent,
                            ),
                            center = Offset.Zero,
                            radius = domeRadius,
                        )
                        val rimShader = android.graphics.LinearGradient(
                            0f,
                            0f,
                            this.size.width.coerceAtLeast(1f),
                            this.size.height.coerceAtLeast(1f),
                            intArrayOf(
                                android.graphics.Color.argb((0.88f * 255f).toInt(), 255, 255, 255),
                                android.graphics.Color.argb((0.34f * 255f).toInt(), 255, 255, 255),
                                android.graphics.Color.argb((0.16f * 255f).toInt(), 0, 0, 0),
                                android.graphics.Color.argb((0.50f * 255f).toInt(), 255, 255, 255),
                            ),
                            floatArrayOf(0.0f, 0.32f, 0.66f, 1.0f),
                            android.graphics.Shader.TileMode.CLAMP,
                        )
                        val rimMatrix = android.graphics.Matrix()
                        val dynamicRimBrush = androidx.compose.ui.graphics.ShaderBrush(rimShader)

                        onDrawWithContent {
                            drawOutline(outline = outline, brush = backWash)
                            drawContent()
                            drawOutline(outline = outline, brush = overlayWash)

                            val tilt = tiltState.value
                            val domeShiftX = domeBaseX + tilt.x * this.size.width * 0.24f
                            val domeShiftY = domeBaseY + tilt.y * this.size.height * 0.18f
                            translate(left = domeShiftX, top = domeShiftY) {
                                drawCircle(
                                    brush = cachedMeniscusBrush,
                                    radius = domeRadius,
                                    center = Offset.Zero,
                                )
                            }

                            rimMatrix.reset()
                            if (tilt.x != 0f || tilt.y != 0f) {
                                rimMatrix.setRotate(
                                    tilt.x * 36f + tilt.y * 14f,
                                    this.size.width * 0.5f,
                                    this.size.height * 0.5f,
                                )
                            }
                            rimShader.setLocalMatrix(rimMatrix)
                            drawOutline(outline = outline, brush = dynamicRimBrush, style = strokeWidth)
                        }
                    }
            } else if (contour != IconContour.FREEFORM) {
                Modifier.clip(dynamicShape)
            } else {
                Modifier
            }
        )

    Box(
        contentAlignment = Alignment.Center,
        modifier = containerModifier,
    ) {
        val bitmap = loaded?.bitmap
        if (bitmap != null) {
            val iconAlpha = when {
                glassStyle == GlassIconStyle.STANDARD -> 1f
                glassStyle == GlassIconStyle.CLEAR_GLASS -> {
                    if (isDarkTheme) ClearGlassIconOptics.DarkIconAlpha else ClearGlassIconOptics.LightIconAlpha
                }
                contour == IconContour.FREEFORM -> 0.94f
                glassStyle == GlassIconStyle.CRYSTAL_LENS -> 0.88f
                else -> 0.74f
            }
            val iconColorFilter = when (glassStyle) {
                GlassIconStyle.CLEAR_GLASS -> {
                    if (isDarkTheme) ClearGlassIconOptics.darkGlyphFilter else ClearGlassIconOptics.lightGlyphFilter
                }
                GlassIconStyle.FROSTED_GLASS -> CachedFrostedColorFilter
                else -> null
            }
            Image(
                bitmap = bitmap,
                contentDescription = null,
                contentScale = if (contour == IconContour.FREEFORM) ContentScale.Fit else ContentScale.Crop,
                alpha = iconAlpha,
                colorFilter = iconColorFilter,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(dynamicShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)),
            ) {
                Text(
                    text = app.displayLabel.firstOrNull()?.uppercase() ?: "•",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
