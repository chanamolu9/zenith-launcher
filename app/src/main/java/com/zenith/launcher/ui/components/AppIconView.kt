package com.zenith.launcher.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.zenith.launcher.model.AppInfo
import com.zenith.launcher.model.GlassIconStyle
import com.zenith.launcher.util.IconContour
import com.zenith.launcher.util.LoadedAppIcon
import kotlin.math.roundToInt

/**
 * Renders an app icon whose Liquid Glass lens dynamically adapts its exact shape
 * (Circle, exact measured Squircle corner radius, or unboxed Freeform) to each app's
 * own silhouette — zero stray square corners or oversized enclosures.
 */
@Composable
fun AppIconView(
    app: AppInfo,
    loadIcon: suspend (AppInfo) -> LoadedAppIcon?,
    modifier: Modifier = Modifier,
    size: Dp = 32.dp,
    glassStyle: GlassIconStyle = GlassIconStyle.STANDARD,
) {
    val loaded by produceState<LoadedAppIcon?>(initialValue = null, key1 = app.componentKey) {
        value = loadIcon(app)
    }

    val contour = loaded?.contour ?: IconContour.CIRCLE
    val measuredRadiusPct = ((loaded?.cornerRadiusFraction ?: 0.5f) * 100f).roundToInt().coerceIn(14, 50)

    val dynamicShape = when (contour) {
        IconContour.CIRCLE -> CircleShape
        IconContour.SQUIRCLE -> RoundedCornerShape(percent = measuredRadiusPct)
        IconContour.FREEFORM -> CircleShape
    }

    val applyGlassPlate = glassStyle != GlassIconStyle.STANDARD && contour != IconContour.FREEFORM
    val primaryTint = MaterialTheme.colorScheme.primary
    val tilt = LocalGlassTilt.current
    val frostedMatrix = ColorMatrix().apply {
        setToSaturation(0.28f)
    }

    val containerModifier = modifier
        .size(size)
        .then(
            if (applyGlassPlate) {
                Modifier
                    .shadow(
                        elevation = 5.dp,
                        shape = dynamicShape,
                        ambientColor = Color.Black.copy(alpha = 0.42f),
                        spotColor = Color.Black.copy(alpha = 0.52f),
                    )
                    .clip(dynamicShape)
                    .background(
                        if (glassStyle == GlassIconStyle.FROSTED_GLASS) {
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
                    )
                    .drawWithContent {
                        drawContent()

                        val outline = dynamicShape.createOutline(this.size, layoutDirection, this)
                        val isFrosted = glassStyle == GlassIconStyle.FROSTED_GLASS

                        // 1. Subtle glass depth wash hugging the icon's true silhouette
                        if (isFrosted) {
                            drawOutline(
                                outline = outline,
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = 0.22f),
                                        primaryTint.copy(alpha = 0.10f),
                                        Color.Black.copy(alpha = 0.14f),
                                    ),
                                ),
                            )
                        } else {
                            drawOutline(
                                outline = outline,
                                brush = Brush.verticalGradient(
                                    colorStops = arrayOf(
                                        0.0f to Color.White.copy(alpha = 0.10f),
                                        0.55f to Color.Transparent,
                                        1.0f to Color.Black.copy(alpha = 0.14f),
                                    ),
                                ),
                            )
                        }

                        // 2. Tilt-reactive curved glossy upper meniscus dome reflection inside the icon contour
                        val meniscusShiftX = tilt.x * this.size.width * 0.14f
                        val meniscusShiftY = tilt.y * this.size.height * 0.08f
                        drawOval(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = if (isFrosted) 0.54f else 0.44f),
                                    Color.White.copy(alpha = if (isFrosted) 0.14f else 0.08f),
                                    Color.Transparent,
                                ),
                                startY = meniscusShiftY,
                                endY = this.size.height * 0.52f + meniscusShiftY,
                            ),
                            topLeft = Offset(
                                this.size.width * 0.08f + meniscusShiftX,
                                -this.size.height * 0.10f + meniscusShiftY,
                            ),
                            size = Size(this.size.width * 0.84f, this.size.height * 0.52f),
                        )

                        // 3. Crisp 1.4dp tilt-reactive directional specular glass rim matching the exact icon contour
                        val rimShiftX = tilt.x * this.size.width * 0.42f
                        val rimShiftY = tilt.y * this.size.height * 0.36f
                        val rimBrush = Brush.linearGradient(
                            colorStops = arrayOf(
                                0.0f to Color.White.copy(alpha = 0.88f),
                                0.32f to Color.White.copy(alpha = 0.34f),
                                0.66f to Color.Black.copy(alpha = 0.16f),
                                1.0f to Color.White.copy(alpha = 0.50f),
                            ),
                            start = Offset(rimShiftX, rimShiftY),
                            end = Offset(this.size.width + rimShiftX * 0.5f, this.size.height + rimShiftY * 0.5f),
                        )
                        drawOutline(
                            outline = outline,
                            brush = rimBrush,
                            style = Stroke(width = 1.4.dp.toPx()),
                        )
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
                contour == IconContour.FREEFORM -> 0.94f
                glassStyle == GlassIconStyle.CRYSTAL_LENS -> 0.88f
                else -> 0.74f
            }
            Image(
                bitmap = bitmap,
                contentDescription = null,
                contentScale = if (contour == IconContour.FREEFORM) ContentScale.Fit else ContentScale.Crop,
                alpha = iconAlpha,
                colorFilter = if (glassStyle == GlassIconStyle.FROSTED_GLASS) {
                    ColorFilter.colorMatrix(frostedMatrix)
                } else {
                    null
                },
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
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
