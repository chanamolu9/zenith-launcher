package com.zenith.launcher.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.zenith.launcher.model.WeatherBackdropMode
import com.zenith.launcher.model.WeatherCondition
import com.zenith.launcher.model.WeatherState
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Resolves the active [WeatherCondition] from the user's selected [WeatherBackdropMode]
 * and live [WeatherState]. Returns null when the weather backdrop is turned off.
 */
fun resolveActiveWeatherCondition(
    mode: WeatherBackdropMode,
    liveState: WeatherState,
): WeatherCondition? = when (mode) {
    WeatherBackdropMode.OFF -> null
    WeatherBackdropMode.LIVE -> liveState.condition
    WeatherBackdropMode.CLEAR_DAY -> WeatherCondition.CLEAR_DAY
    WeatherBackdropMode.CLEAR_NIGHT -> WeatherCondition.CLEAR_NIGHT
    WeatherBackdropMode.PARTLY_CLOUDY -> WeatherCondition.PARTLY_CLOUDY
    WeatherBackdropMode.CLOUDY -> WeatherCondition.CLOUDY
    WeatherBackdropMode.RAIN -> WeatherCondition.RAIN
    WeatherBackdropMode.SNOW -> WeatherCondition.SNOW
    WeatherBackdropMode.THUNDERSTORM -> WeatherCondition.THUNDERSTORM
    WeatherBackdropMode.FOG -> WeatherCondition.FOG
}

private data class CloudSpec(
    val xSeed: Float,
    val yFrac: Float,
    val radiusFrac: Float,
    val speed: Float,
    val alpha: Float,
    val puffs: Int,
)

private data class RainDropSpec(
    val xSeed: Float,
    val ySeed: Float,
    val lengthFrac: Float,
    val speed: Float,
    val strokeWidth: Float,
    val alpha: Float,
)

private data class SnowFlakeSpec(
    val xSeed: Float,
    val ySeed: Float,
    val radiusDp: Float,
    val fallSpeed: Float,
    val swayAmp: Float,
    val swayFreq: Float,
    val phase: Float,
    val alpha: Float,
)

private data class StarSpec(
    val xFrac: Float,
    val yFrac: Float,
    val radiusDp: Float,
    val twinkleSpeed: Float,
    val phase: Float,
)

/**
 * Live 60/120fps atmospheric Canvas weather background rendered behind Liquid Glass surfaces.
 * Automatically pauses frame updates when [animate] is false (e.g., launcher paused/hidden).
 */
@Composable
fun WeatherBackdrop(
    condition: WeatherCondition,
    isDay: Boolean,
    isDarkTheme: Boolean,
    animate: Boolean,
    modifier: Modifier = Modifier,
    tilt: Offset = Offset.Zero,
    tiltState: androidx.compose.runtime.State<Offset>? = null,
) {
    var timeSec by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(animate) {
        if (!animate) return@LaunchedEffect
        // Lock to native display VSync (60/90/120Hz) so the sky canvas never fights
        // LTPO Adaptive Refresh Rate (ARR) or creates 30fps-vs-120Hz frame-pacing judder.
        var lastNanos = 0L
        while (true) {
            withFrameNanos { frameNanos ->
                if (lastNanos == 0L) {
                    lastNanos = frameNanos
                } else {
                    val elapsed = frameNanos - lastNanos
                    val dt = (elapsed / 1_000_000_000f).coerceIn(0f, 0.05f)
                    timeSec += dt
                    lastNanos = frameNanos
                }
            }
        }
    }

    val clouds = remember {
        val rng = Random(42)
        List(11) { i ->
            val layer = i % 3
            CloudSpec(
                xSeed = rng.nextFloat(),
                yFrac = 0.05f + layer * 0.14f + rng.nextFloat() * 0.18f,
                radiusFrac = 0.16f + (2 - layer) * 0.06f + rng.nextFloat() * 0.07f,
                speed = 0.010f + layer * 0.008f + rng.nextFloat() * 0.006f,
                alpha = 0.14f + layer * 0.05f,
                puffs = 4 + (i % 3),
            )
        }
    }

    val rainDrops = remember {
        val rng = Random(108)
        List(85) { i ->
            val depth = (i % 3) / 2f
            RainDropSpec(
                xSeed = rng.nextFloat(),
                ySeed = rng.nextFloat(),
                lengthFrac = 0.024f + depth * 0.028f + rng.nextFloat() * 0.015f,
                speed = 0.72f + depth * 0.65f + rng.nextFloat() * 0.25f,
                strokeWidth = 1.0f + depth * 1.4f,
                alpha = 0.18f + depth * 0.30f,
            )
        }
    }

    val snowFlakes = remember {
        val rng = Random(314)
        List(68) { i ->
            val depth = (i % 3) / 2f
            SnowFlakeSpec(
                xSeed = rng.nextFloat(),
                ySeed = rng.nextFloat(),
                radiusDp = 1.6f + depth * 2.8f + rng.nextFloat() * 1.1f,
                fallSpeed = 0.045f + depth * 0.065f + rng.nextFloat() * 0.02f,
                swayAmp = 14f + rng.nextFloat() * 24f,
                swayFreq = 0.6f + rng.nextFloat() * 0.9f,
                phase = rng.nextFloat() * (2f * PI.toFloat()),
                alpha = 0.30f + depth * 0.45f,
            )
        }
    }

    val stars = remember {
        val rng = Random(777)
        List(60) {
            StarSpec(
                xFrac = rng.nextFloat(),
                yFrac = rng.nextFloat() * 0.78f,
                radiusDp = 0.7f + rng.nextFloat() * 1.5f,
                twinkleSpeed = 0.9f + rng.nextFloat() * 2.2f,
                phase = rng.nextFloat() * (2f * PI.toFloat()),
            )
        }
    }

    val clouds5 = remember(clouds) { clouds.take(5) }
    val clouds6 = remember(clouds) { clouds.take(6) }
    val clouds7 = remember(clouds) { clouds.take(7) }
    val clouds8 = remember(clouds) { clouds.take(8) }

    val softPuffBitmap = remember { createSoftRadialPuffBitmap(128) }
    val boltPath = remember { Path() }

    val (targetTop, targetMid, targetBottom) = skyPaletteFor(condition, isDay, isDarkTheme)
    val topColor by animateColorAsState(targetTop, tween(900), label = "skyTop")
    val midColor by animateColorAsState(targetMid, tween(900), label = "skyMid")
    val bottomColor by animateColorAsState(targetBottom, tween(900), label = "skyBottom")

    val skyBrush = remember(topColor, midColor, bottomColor) {
        Brush.verticalGradient(
            colorStops = arrayOf(
                0.0f to topColor,
                0.52f to midColor,
                1.0f to bottomColor,
            ),
        )
    }
    val veilBrush = remember(isDarkTheme) {
        val veilColor = if (isDarkTheme) Color.Black else Color.White
        val veilAlpha = if (isDarkTheme) 0.16f else 0.10f
        Brush.verticalGradient(
            colorStops = arrayOf(
                0.0f to veilColor.copy(alpha = veilAlpha * 0.6f),
                0.45f to Color.Transparent,
                1.0f to veilColor.copy(alpha = veilAlpha * 1.4f),
            ),
        )
    }

    val sunTint = remember { ColorFilter.tint(Color(0xFFFFE59E)) }
    val moonTint = remember { ColorFilter.tint(Color(0xFFC4DAFF)) }
    val fogTint = remember { ColorFilter.tint(Color(0xFFD8E2EC)) }
    val flashTint = remember { ColorFilter.tint(Color(0xFFD8EBFF)) }
    val snowTint = remember { ColorFilter.tint(Color(0xFFF0F7FF)) }
    val cloudDayTint = remember { ColorFilter.tint(Color(0xFFE8F1FF)) }
    val cloudNightTint = remember { ColorFilter.tint(Color(0xFF9EB4D8)) }
    val cloudOvercastDayTint = remember { ColorFilter.tint(Color(0xFFD8E1EC)) }
    val cloudOvercastNightTint = remember { ColorFilter.tint(Color(0xFF8C9BB2)) }
    val cloudRainTint = remember { ColorFilter.tint(Color(0xFF6B7F99)) }
    val cloudStormTint = remember { ColorFilter.tint(Color(0xFF5D6F8A)) }
    val cloudSnowTint = remember { ColorFilter.tint(Color(0xFFCBD8EB)) }

    Canvas(modifier = modifier.fillMaxSize()) {
        val liveTilt = tiltState?.value ?: tilt
        val px = liveTilt.x * 8.dp.toPx()
        val py = liveTilt.y * 6.dp.toPx()

        // 1. Atmospheric multi-stop sky gradient (cached brush -> 0 allocations)
        drawRect(brush = skyBrush)

        // 2. Condition-specific atmospheric animation layers with subtle 3D tilt parallax
        when (condition) {
            WeatherCondition.CLEAR_DAY -> {
                drawSunAtmosphere(timeSec, softPuffBitmap, sunTint, parallax = Offset(px * 0.8f, py * 0.8f))
            }

            WeatherCondition.CLEAR_NIGHT -> {
                drawNightSky(timeSec, stars, softPuffBitmap, moonTint, parallax = Offset(px * 0.55f, py * 0.55f))
            }

            WeatherCondition.PARTLY_CLOUDY -> {
                if (isDay) {
                    drawSunAtmosphere(timeSec, softPuffBitmap, sunTint, intensity = 0.7f, parallax = Offset(px * 0.5f, py * 0.5f))
                } else {
                    drawNightSky(timeSec, stars, softPuffBitmap, moonTint, starIntensity = 0.65f, parallax = Offset(px * 0.45f, py * 0.45f))
                }
                drawDriftingClouds(
                    timeSec = timeSec,
                    clouds = clouds6,
                    puffBitmap = softPuffBitmap,
                    cloudColorFilter = if (isDay) cloudDayTint else cloudNightTint,
                    densityScale = 0.85f,
                    parallax = Offset(px * 1.15f, py * 0.95f),
                )
            }

            WeatherCondition.CLOUDY -> {
                drawDriftingClouds(
                    timeSec = timeSec,
                    clouds = clouds,
                    puffBitmap = softPuffBitmap,
                    cloudColorFilter = if (isDay) cloudOvercastDayTint else cloudOvercastNightTint,
                    densityScale = 1.2f,
                    parallax = Offset(px * 1.2f, py),
                )
            }

            WeatherCondition.FOG -> {
                drawDriftingClouds(
                    timeSec = timeSec * 0.55f,
                    clouds = clouds5,
                    puffBitmap = softPuffBitmap,
                    cloudColorFilter = fogTint,
                    densityScale = 1.1f,
                    parallax = Offset(px, py * 0.8f),
                )
                drawFogBands(timeSec, softPuffBitmap, fogTint, parallax = Offset(px * 1.3f, py * 0.6f))
            }

            WeatherCondition.RAIN -> {
                drawDriftingClouds(
                    timeSec = timeSec * 1.25f,
                    clouds = clouds7,
                    puffBitmap = softPuffBitmap,
                    cloudColorFilter = cloudRainTint,
                    densityScale = 1.0f,
                    parallax = Offset(px, py * 0.8f),
                )
                drawRainStreaks(timeSec, rainDrops, windSlant = 0.14f + liveTilt.x * 0.08f, intensity = 1f)
            }

            WeatherCondition.THUNDERSTORM -> {
                val flash = lightningIntensity(timeSec)
                drawDriftingClouds(
                    timeSec = timeSec * 1.6f,
                    clouds = clouds8,
                    puffBitmap = softPuffBitmap,
                    cloudColorFilter = cloudStormTint,
                    densityScale = 1.15f,
                    parallax = Offset(px, py * 0.8f),
                )
                if (flash > 0.02f) {
                    drawLightningFlash(timeSec, flash, softPuffBitmap, flashTint, boltPath)
                }
                drawRainStreaks(timeSec * 1.22f, rainDrops, windSlant = 0.22f + liveTilt.x * 0.08f, intensity = 1.25f)
            }

            WeatherCondition.SNOW -> {
                drawDriftingClouds(
                    timeSec = timeSec * 0.65f,
                    clouds = clouds5,
                    puffBitmap = softPuffBitmap,
                    cloudColorFilter = cloudSnowTint,
                    densityScale = 0.75f,
                    parallax = Offset(px * 0.9f, py * 0.7f),
                )
                drawSnowFall(timeSec, snowFlakes, softPuffBitmap, snowTint, parallaxX = px * 1.35f)
            }
        }

        // 3. Subtle readability veil so clock numerals & Liquid Glass cards stay crisp
        drawRect(brush = veilBrush)
    }
}

/**
 * Harmonious accent color extracted from the active live weather sky,
 * powering Live Liquid Glass Studio's optional Dynamic Sky Accent mode.
 */
fun skyAccentFor(condition: WeatherCondition?, isDay: Boolean): Color? = when (condition) {
    null -> null
    WeatherCondition.CLEAR_DAY -> Color(0xFF60B5FF)
    WeatherCondition.CLEAR_NIGHT -> Color(0xFF8BB3FF)
    WeatherCondition.PARTLY_CLOUDY -> if (isDay) Color(0xFF7EC0EE) else Color(0xFF8AA8D6)
    WeatherCondition.CLOUDY -> Color(0xFFA0B3C9)
    WeatherCondition.FOG -> Color(0xFFB5C4D4)
    WeatherCondition.RAIN -> Color(0xFF5FA8E8)
    WeatherCondition.THUNDERSTORM -> Color(0xFF8B9EFF)
    WeatherCondition.SNOW -> Color(0xFFC2E2FF)
}

private fun createSoftRadialPuffBitmap(sizePx: Int): androidx.compose.ui.graphics.ImageBitmap {
    val bmp = android.graphics.Bitmap.createBitmap(sizePx, sizePx, android.graphics.Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(bmp)
    val half = sizePx / 2f
    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        shader = android.graphics.RadialGradient(
            half,
            half,
            half,
            intArrayOf(
                android.graphics.Color.argb(255, 255, 255, 255),
                android.graphics.Color.argb(120, 255, 255, 255),
                android.graphics.Color.argb(0, 255, 255, 255),
            ),
            floatArrayOf(0f, 0.48f, 1f),
            android.graphics.Shader.TileMode.CLAMP,
        )
    }
    canvas.drawCircle(half, half, half, paint)
    return bmp.asImageBitmap()
}

private fun skyPaletteFor(
    condition: WeatherCondition,
    isDay: Boolean,
    isDarkTheme: Boolean,
): Triple<Color, Color, Color> {
    if (!isDarkTheme && isDay) {
        return when (condition) {
            WeatherCondition.CLEAR_DAY -> Triple(Color(0xFF2B6CB0), Color(0xFF4C92D1), Color(0xFF9AC8EB))
            WeatherCondition.CLEAR_NIGHT -> Triple(Color(0xFF0A1024), Color(0xFF14213D), Color(0xFF1D2D4C))
            WeatherCondition.PARTLY_CLOUDY -> Triple(Color(0xFF396999), Color(0xFF608AB5), Color(0xFF9EBAD4))
            WeatherCondition.CLOUDY -> Triple(Color(0xFF475569), Color(0xFF64748B), Color(0xFF94A3B8))
            WeatherCondition.FOG -> Triple(Color(0xFF5A6778), Color(0xFF7B8794), Color(0xFFAAB5C0))
            WeatherCondition.RAIN -> Triple(Color(0xFF243447), Color(0xFF364B63), Color(0xFF4D627A))
            WeatherCondition.THUNDERSTORM -> Triple(Color(0xFF161E2E), Color(0xFF253047), Color(0xFF34415A))
            WeatherCondition.SNOW -> Triple(Color(0xFF3B536E), Color(0xFF5C7894), Color(0xFF9AB2C7))
        }
    }

    // Deep, atmospheric dark-adapted palettes that make Liquid Glass gleam
    return when (condition) {
        WeatherCondition.CLEAR_DAY -> Triple(Color(0xFF0D284B), Color(0xFF194575), Color(0xFF1E3A5F))
        WeatherCondition.CLEAR_NIGHT -> Triple(Color(0xFF040712), Color(0xFF0B1328), Color(0xFF070C1A))
        WeatherCondition.PARTLY_CLOUDY -> if (isDay) {
            Triple(Color(0xFF122640), Color(0xFF1E3A5A), Color(0xFF132234))
        } else {
            Triple(Color(0xFF091020), Color(0xFF142038), Color(0xFF0B111F))
        }
        WeatherCondition.CLOUDY -> Triple(Color(0xFF161C26), Color(0xFF252E3D), Color(0xFF141922))
        WeatherCondition.FOG -> Triple(Color(0xFF19212A), Color(0xFF2A3542), Color(0xFF1B242E))
        WeatherCondition.RAIN -> Triple(Color(0xFF0B1420), Color(0xFF142336), Color(0xFF0C1624))
        WeatherCondition.THUNDERSTORM -> Triple(Color(0xFF070B14), Color(0xFF121829), Color(0xFF090D18))
        WeatherCondition.SNOW -> Triple(Color(0xFF101D2E), Color(0xFF1F334A), Color(0xFF142233))
    }
}

private fun DrawScope.drawSunAtmosphere(
    timeSec: Float,
    puffBitmap: androidx.compose.ui.graphics.ImageBitmap,
    tint: ColorFilter,
    intensity: Float = 1f,
    parallax: Offset = Offset.Zero,
) {
    val pulse = 1f + 0.05f * sin(timeSec * 0.7f)
    val sunCenterX = size.width * 0.82f + parallax.x
    val sunCenterY = size.height * 0.14f + parallax.y
    val r = (size.minDimension * 0.72f * pulse).toInt().coerceAtLeast(1)

    drawImage(
        image = puffBitmap,
        dstOffset = androidx.compose.ui.unit.IntOffset((sunCenterX - r).toInt(), (sunCenterY - r).toInt()),
        dstSize = androidx.compose.ui.unit.IntSize(r * 2, r * 2),
        alpha = (0.42f * intensity).coerceIn(0f, 1f),
        colorFilter = tint,
    )

    // Subtle sunlit floating light motes
    for (i in 0 until 12) {
        val phase = i * 1.37f
        val x = ((i * 0.09f + timeSec * 0.008f + 0.04f * sin(timeSec * 0.4f + phase)) % 1.1f) * size.width + parallax.x * 1.2f
        val y = ((i * 0.083f + 0.03f * cos(timeSec * 0.35f + phase)) % 0.85f) * size.height + parallax.y * 1.2f
        val moteAlpha = (0.06f + 0.08f * (0.5f + 0.5f * sin(timeSec * 1.1f + phase))) * intensity
        drawCircle(
            color = Color(0xFFFFF2C6).copy(alpha = moteAlpha),
            radius = (2f + (i % 3) * 1.5f).dp.toPx(),
            center = Offset(x, y),
        )
    }
}

private fun DrawScope.drawNightSky(
    timeSec: Float,
    stars: List<StarSpec>,
    puffBitmap: androidx.compose.ui.graphics.ImageBitmap,
    moonTint: ColorFilter,
    starIntensity: Float = 1f,
    parallax: Offset = Offset.Zero,
) {
    val moonX = size.width * 0.82f + parallax.x
    val moonY = size.height * 0.14f + parallax.y
    val r = (size.minDimension * 0.46f).toInt().coerceAtLeast(1)
    drawImage(
        image = puffBitmap,
        dstOffset = androidx.compose.ui.unit.IntOffset((moonX - r).toInt(), (moonY - r).toInt()),
        dstSize = androidx.compose.ui.unit.IntSize(r * 2, r * 2),
        alpha = (0.26f * starIntensity).coerceIn(0f, 1f),
        colorFilter = moonTint,
    )

    for (star in stars) {
        val twinkle = 0.30f + 0.70f * (0.5f + 0.5f * sin(timeSec * star.twinkleSpeed + star.phase))
        val depthScale = 0.4f + (star.radiusDp / 2.2f)
        drawCircle(
            color = Color(0xFFEAF2FF).copy(alpha = twinkle * 0.78f * starIntensity),
            radius = star.radiusDp.dp.toPx(),
            center = Offset(
                star.xFrac * size.width + parallax.x * depthScale,
                star.yFrac * size.height + parallax.y * depthScale,
            ),
        )
    }

    // Subtle occasional shooting star every ~9 seconds (zero Brush allocation: 2-segment alpha stroke)
    val cycle = timeSec % 9f
    if (cycle < 0.75f && starIntensity > 0.8f) {
        val p = cycle / 0.75f
        val start = Offset(size.width * (0.15f + p * 0.55f), size.height * (0.08f + p * 0.22f))
        val mid = Offset(start.x - size.width * 0.06f, start.y - size.height * 0.024f)
        val tail = Offset(start.x - size.width * 0.14f, start.y - size.height * 0.055f)
        val fade = sin(p * PI.toFloat())
        val stroke = 2.dp.toPx()
        drawLine(
            color = Color(0xFFEAF2FF).copy(alpha = 0.25f * fade),
            start = tail,
            end = mid,
            strokeWidth = stroke * 0.7f,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = Color(0xFFEAF2FF).copy(alpha = 0.75f * fade),
            start = mid,
            end = start,
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}

private fun DrawScope.drawDriftingClouds(
    timeSec: Float,
    clouds: List<CloudSpec>,
    puffBitmap: androidx.compose.ui.graphics.ImageBitmap,
    cloudColorFilter: ColorFilter,
    densityScale: Float,
    parallax: Offset = Offset.Zero,
) {
    val span = size.width * 1.5f
    for (cloud in clouds) {
        val progress = (cloud.xSeed + timeSec * cloud.speed) % 1f
        val depthBoost = 0.6f + cloud.alpha * 2.5f
        val cx = progress * span - size.width * 0.25f + parallax.x * depthBoost
        val cy = cloud.yFrac * size.height + parallax.y * depthBoost
        val baseR = cloud.radiusFrac * size.minDimension * densityScale
        val alpha = (cloud.alpha * densityScale).coerceAtMost(0.42f)

        // Multi-puff soft volumetric cloud silhouette using pre-baked radial puff (0 shader allocations!)
        for (p in 0 until cloud.puffs) {
            val offsetFrac = (p - (cloud.puffs - 1) / 2f)
            val puffX = cx + offsetFrac * baseR * 0.72f
            val puffY = cy + (if (p % 2 == 0) -baseR * 0.14f else baseR * 0.08f)
            val puffR = (baseR * (1.0f - kotlin.math.abs(offsetFrac) * 0.16f).coerceAtLeast(0.55f))
                .toInt().coerceAtLeast(1)

            drawImage(
                image = puffBitmap,
                dstOffset = androidx.compose.ui.unit.IntOffset((puffX - puffR).toInt(), (puffY - puffR).toInt()),
                dstSize = androidx.compose.ui.unit.IntSize(puffR * 2, puffR * 2),
                alpha = alpha,
                colorFilter = cloudColorFilter,
            )
        }
    }
}

private fun DrawScope.drawFogBands(
    timeSec: Float,
    puffBitmap: androidx.compose.ui.graphics.ImageBitmap,
    fogTint: ColorFilter,
    parallax: Offset = Offset.Zero,
) {
    val halfW = (size.width * 0.85f).toInt().coerceAtLeast(1)
    val bandH = (size.height * 0.22f).toInt().coerceAtLeast(1)
    for (i in 0 until 5) {
        val yBase = size.height * (0.20f + i * 0.17f) + parallax.y * (0.4f + i * 0.15f)
        val driftX = sin(timeSec * (0.18f + i * 0.05f) + i * 1.7f) * size.width * 0.14f + parallax.x * (0.5f + i * 0.18f)
        val centerX = size.width * 0.5f + driftX

        drawImage(
            image = puffBitmap,
            dstOffset = androidx.compose.ui.unit.IntOffset((centerX - halfW).toInt(), (yBase - bandH * 0.5f).toInt()),
            dstSize = androidx.compose.ui.unit.IntSize(halfW * 2, bandH),
            alpha = 0.16f,
            colorFilter = fogTint,
        )
    }
}

private fun DrawScope.drawRainStreaks(
    timeSec: Float,
    drops: List<RainDropSpec>,
    windSlant: Float,
    intensity: Float,
) {
    val dropColor = Color(0xFFCEE3FF)
    for (drop in drops) {
        val yProgress = (drop.ySeed + timeSec * drop.speed) % 1.15f - 0.1f
        val xProgress = (drop.xSeed - yProgress * windSlant + 1.2f) % 1.2f - 0.1f
        val startX = xProgress * size.width
        val startY = yProgress * size.height
        val len = drop.lengthFrac * size.height * intensity
        val midX = startX - len * 0.45f * windSlant
        val midY = startY + len * 0.45f
        val endX = startX - len * windSlant
        val endY = startY + len
        val stroke = drop.strokeWidth.dp.toPx()
        val tipAlpha = (drop.alpha * intensity).coerceAtMost(0.75f)

        // Two-segment tapered streak: soft upper tail + crisp tip with ZERO Brush allocations
        drawLine(
            color = dropColor.copy(alpha = tipAlpha * 0.35f),
            start = Offset(startX, startY),
            end = Offset(midX, midY),
            strokeWidth = stroke * 0.72f,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = dropColor.copy(alpha = tipAlpha),
            start = Offset(midX, midY),
            end = Offset(endX, endY),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}

private fun lightningIntensity(timeSec: Float): Float {
    val cycle = timeSec % 7.5f
    return when {
        cycle in 2.00f..2.12f -> 0.85f * sin(((cycle - 2.00f) / 0.12f) * PI.toFloat())
        cycle in 2.18f..2.34f -> 0.55f * sin(((cycle - 2.18f) / 0.16f) * PI.toFloat())
        else -> 0f
    }.coerceIn(0f, 1f)
}

private fun DrawScope.drawLightningFlash(
    timeSec: Float,
    intensity: Float,
    puffBitmap: androidx.compose.ui.graphics.ImageBitmap,
    flashTint: ColorFilter,
    boltPath: Path,
) {
    // Soft sky illumination glow (zero Brush allocation)
    val flashX = size.width * 0.65f
    val flashY = size.height * 0.18f
    val r = (size.maxDimension * 0.85f).toInt().coerceAtLeast(1)
    drawImage(
        image = puffBitmap,
        dstOffset = androidx.compose.ui.unit.IntOffset((flashX - r).toInt(), (flashY - r).toInt()),
        dstSize = androidx.compose.ui.unit.IntSize(r * 2, r * 2),
        alpha = (0.36f * intensity).coerceIn(0f, 1f),
        colorFilter = flashTint,
    )

    // Distant forked bolt silhouette using reused Path (0 allocations)
    val boltX = size.width * (0.35f + ((timeSec.toInt() % 3) * 0.18f))
    boltPath.reset()
    boltPath.moveTo(boltX, size.height * 0.04f)
    boltPath.lineTo(boltX - 18.dp.toPx(), size.height * 0.16f)
    boltPath.lineTo(boltX + 10.dp.toPx(), size.height * 0.21f)
    boltPath.lineTo(boltX - 12.dp.toPx(), size.height * 0.34f)
    drawPath(
        path = boltPath,
        color = Color(0xFFF0F7FF).copy(alpha = 0.65f * intensity),
        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round),
    )
}

private fun DrawScope.drawSnowFall(
    timeSec: Float,
    flakes: List<SnowFlakeSpec>,
    puffBitmap: androidx.compose.ui.graphics.ImageBitmap,
    snowTint: ColorFilter,
    parallaxX: Float = 0f,
) {
    for (flake in flakes) {
        val yProgress = (flake.ySeed + timeSec * flake.fallSpeed) % 1.12f - 0.06f
        val swayPx = sin(timeSec * flake.swayFreq + flake.phase) * flake.swayAmp.dp.toPx()
        val depthScale = 0.5f + flake.alpha
        val x = ((flake.xSeed * size.width + swayPx + parallaxX * depthScale) % size.width + size.width) % size.width
        val y = yProgress * size.height
        val r = (flake.radiusDp.dp.toPx() * 1.9f).toInt().coerceAtLeast(2)

        drawImage(
            image = puffBitmap,
            dstOffset = androidx.compose.ui.unit.IntOffset((x - r).toInt(), (y - r).toInt()),
            dstSize = androidx.compose.ui.unit.IntSize(r * 2, r * 2),
            alpha = flake.alpha.coerceIn(0f, 1f),
            colorFilter = snowTint,
        )
    }
}
