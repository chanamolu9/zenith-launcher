package com.zenith.launcher.ui.components

import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

/**
 * Allocation-free monochrome glyph treatment for Apple-style Clear Glass icons.
 *
 * Android launcher icons are normally flattened raster bitmaps, so the original
 * foreground/background layer separation is unavailable. These matrices preserve
 * luminance structure while collapsing chroma and applying a small mode-specific
 * silver/graphite lift. They are constructed once and reused by every icon.
 */
internal object ClearGlassIconOptics {
    private const val LumR = 0.2126f
    private const val LumG = 0.7152f
    private const val LumB = 0.0722f

    const val DarkBackingAlpha = 0.22f
    const val LightBackingAlpha = 0.32f
    const val DarkIconAlpha = 0.80f
    const val LightIconAlpha = 0.86f

    private fun luminanceGlyphMatrix(
        redScale: Float,
        greenScale: Float,
        blueScale: Float,
        redOffset: Float,
        greenOffset: Float,
        blueOffset: Float,
    ): ColorMatrix = ColorMatrix(
        floatArrayOf(
            LumR * redScale, LumG * redScale, LumB * redScale, 0f, redOffset,
            LumR * greenScale, LumG * greenScale, LumB * greenScale, 0f, greenOffset,
            LumR * blueScale, LumG * blueScale, LumB * blueScale, 0f, blueOffset,
            0f, 0f, 0f, 1f, 0f,
        ),
    )

    /** Luminous pearlescent silver-white glyph response for dark sky/wallpaper. */
    val darkGlyphFilter: ColorFilter = ColorFilter.colorMatrix(
        luminanceGlyphMatrix(
            redScale = 1.30f,
            greenScale = 1.36f,
            blueScale = 1.45f,
            redOffset = 30f,
            greenOffset = 34f,
            blueOffset = 42f,
        ),
    )

    /** Crisp smoked-graphite/slate glyph response for bright sky/wallpaper. */
    val lightGlyphFilter: ColorFilter = ColorFilter.colorMatrix(
        luminanceGlyphMatrix(
            redScale = 0.72f,
            greenScale = 0.76f,
            blueScale = 0.84f,
            redOffset = 12f,
            greenOffset = 14f,
            blueOffset = 18f,
        ),
    )
}

/**
 * Clear-glass plate approximation tuned for tiny launcher icons. Unlike a full
 * backdrop lens, this never captures neighboring pixels or runs a per-icon blur;
 * it layers physical edge cues inside the already-clipped silhouette.
 *
 * Ordering is deliberate: clip first, then cache every outline/brush/shader. The
 * only mutation in the draw phase is setLocalMatrix on the cached specular shader.
 */
internal fun Modifier.clearGlassIconPlate(
    shape: Shape,
    tiltState: State<Offset>,
    isDark: Boolean,
): Modifier = this
    .clip(shape)
    .drawWithCache {
        val outline = shape.createOutline(size, layoutDirection, this)
        val plateCenter = Offset(size.width * 0.50f, size.height * 0.46f)
        val plateRadius = size.minDimension.coerceAtLeast(1f) * 0.68f

        val backingBrush = Brush.radialGradient(
            colorStops = arrayOf(
                0.0f to (if (isDark) Color(0xFF101826) else Color.White).copy(
                    alpha = if (isDark) 0.18f else 0.26f,
                ),
                0.68f to (if (isDark) Color(0xFF121C2D) else Color.White).copy(
                    alpha = if (isDark) ClearGlassIconOptics.DarkBackingAlpha else ClearGlassIconOptics.LightBackingAlpha,
                ),
                1.0f to (if (isDark) Color(0xFF070C16) else Color(0xFFF5F9FF)).copy(
                    alpha = if (isDark) 0.28f else 0.38f,
                ),
            ),
            center = plateCenter,
            radius = plateRadius,
        )

        val innerGlassWash = Brush.verticalGradient(
            colorStops = arrayOf(
                0.0f to Color.White.copy(alpha = if (isDark) 0.055f else 0.14f),
                0.42f to Color.Transparent,
                1.0f to (if (isDark) Color.Black else Color(0xFF9FB2C9)).copy(
                    alpha = if (isDark) 0.055f else 0.045f,
                ),
            ),
        )

        val fresnelBrush = Brush.radialGradient(
            colorStops = arrayOf(
                0.0f to Color.Transparent,
                0.62f to Color.Transparent,
                0.84f to Color.White.copy(alpha = if (isDark) 0.060f else 0.105f),
                1.0f to Color.White.copy(alpha = if (isDark) 0.17f else 0.23f),
            ),
            center = Offset(size.width * 0.50f, size.height * 0.50f),
            radius = size.minDimension.coerceAtLeast(1f) * 0.58f,
        )

        val dispersionBrush = Brush.linearGradient(
            colorStops = arrayOf(
                0.0f to Color(0xFF9CEAFF).copy(alpha = if (isDark) 0.30f else 0.36f),
                0.27f to Color(0xFF9CEAFF).copy(alpha = 0.06f),
                0.55f to Color.Transparent,
                0.78f to Color(0xFFE7B2FF).copy(alpha = 0.045f),
                1.0f to Color(0xFFE7B2FF).copy(alpha = if (isDark) 0.18f else 0.24f),
            ),
            start = Offset.Zero,
            end = Offset(size.width, size.height),
        )

        val microBevelBrush = Brush.verticalGradient(
            colorStops = arrayOf(
                0.0f to Color.White.copy(alpha = if (isDark) 0.34f else 0.56f),
                0.42f to Color.Transparent,
                1.0f to Color.Black.copy(alpha = if (isDark) 0.30f else 0.18f),
            ),
        )

        val dispersionStroke = Stroke(width = 1.05.dp.toPx())
        val darkSeparationStroke = Stroke(width = 0.75.dp.toPx())
        val hairlineStroke = Stroke(width = 0.55.dp.toPx())

        val specularRadius = size.minDimension.coerceAtLeast(1f) * 0.72f
        val specularAlpha = if (isDark) 0.24f else 0.34f
        val specularShader = android.graphics.RadialGradient(
            0f,
            0f,
            specularRadius,
            intArrayOf(
                android.graphics.Color.argb((specularAlpha * 255f).toInt(), 255, 255, 255),
                android.graphics.Color.argb((specularAlpha * 0.36f * 255f).toInt(), 255, 255, 255),
                android.graphics.Color.argb(0, 255, 255, 255),
            ),
            floatArrayOf(0.0f, 0.42f, 1.0f),
            android.graphics.Shader.TileMode.CLAMP,
        )
        val specularBrush = ShaderBrush(specularShader)
        val specularMatrix = android.graphics.Matrix()

        onDrawWithContent {
            drawOutline(outline = outline, brush = backingBrush)
            drawContent()

            drawOutline(outline = outline, brush = innerGlassWash)
            drawOutline(outline = outline, brush = fresnelBrush)

            val tilt = tiltState.value
            specularMatrix.reset()
            specularMatrix.setTranslate(
                size.width * (0.50f + tilt.x * 0.20f),
                size.height * (0.20f + tilt.y * 0.15f),
            )
            specularShader.setLocalMatrix(specularMatrix)
            drawOutline(outline = outline, brush = specularBrush)

            drawOutline(outline = outline, brush = dispersionBrush, style = dispersionStroke)
            drawOutline(
                outline = outline,
                color = Color.Black.copy(alpha = if (isDark) 0.24f else 0.16f),
                style = darkSeparationStroke,
            )
            drawOutline(outline = outline, brush = microBevelBrush, style = hairlineStroke)
        }
    }
