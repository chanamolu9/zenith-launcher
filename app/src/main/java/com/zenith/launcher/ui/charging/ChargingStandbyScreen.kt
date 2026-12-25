package com.zenith.launcher.ui.charging

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenith.launcher.model.DeviceStatus
import com.zenith.launcher.model.WeatherState
import com.zenith.launcher.service.MediaPlaybackState
import com.zenith.launcher.util.ZenithUxMath
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * OLED-optimized StandBy Charging Screen (Portrait & Landscape Desk-Clock modes):
 * - True-black OLED canvas with cached ambient radial glow (zero per-frame brush allocation)
 * - Smooth animated Lissajous pixel-shift every 45 seconds to eliminate burn-in risk
 * - Tabular-numeral (`tnum`) clock, date, circular battery charging arc, weather, unread count & Now Playing
 * - Automatically adapts into a side-by-side nightstand layout in landscape orientation
 */
@Composable
fun ChargingStandbyScreen(
    deviceStatus: DeviceStatus,
    weatherState: WeatherState,
    useFahrenheit: Boolean,
    use24HourClock: Boolean,
    unreadTotal: Int,
    nowPlaying: MediaPlaybackState?,
    isPreview: Boolean = false,
    onDismiss: () -> Unit = {},
) {
    var shiftStep by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(45_000L)
            shiftStep = (shiftStep + 1) % 16
        }
    }
    val (targetShiftX, targetShiftY) = remember(shiftStep) {
        ZenithUxMath.oledBurnInShiftDp(shiftStep, maxOffsetDp = 10f)
    }
    val animatedShiftX by animateFloatAsState(
        targetValue = targetShiftX,
        animationSpec = tween(durationMillis = 1200),
        label = "oledShiftX",
    )
    val animatedShiftY by animateFloatAsState(
        targetValue = targetShiftY,
        animationSpec = tween(durationMillis = 1200),
        label = "oledShiftY",
    )

    val date = remember(deviceStatus.currentTimeMillis) { Date(deviceStatus.currentTimeMillis) }
    val locale = Locale.getDefault()
    val timeFmt = remember(use24HourClock, locale) {
        SimpleDateFormat(if (use24HourClock) "HH:mm" else "h:mm", locale)
    }
    val amPmFmt = remember(locale) { SimpleDateFormat("a", locale) }
    val dateFmt = remember(locale) { SimpleDateFormat("EEEE, MMM d", locale) }

    val timeText = remember(date, timeFmt) { timeFmt.format(date) }
    val amPm = remember(date, use24HourClock, amPmFmt, locale) {
        if (use24HourClock) "" else amPmFmt.format(date).uppercase(locale)
    }
    val dateText = remember(date, dateFmt) { dateFmt.format(date) }

    val batteryFraction by animateFloatAsState(
        targetValue = (deviceStatus.batteryPercent.coerceIn(0, 100)) / 100f,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "standbyBatteryArc",
    )
    val accent = if (deviceStatus.isCharging) Color(0xFF34D399) else androidx.compose.material3.MaterialTheme.colorScheme.primary
    val dimText = Color(0xFFE2E8F0).copy(alpha = 0.88f)
    val subText = Color(0xFF94A3B8).copy(alpha = 0.82f)

    BoxWithConstraints(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .drawWithCache {
                val glowBrush = Brush.radialGradient(
                    colors = listOf(accent.copy(alpha = 0.14f), Color.Transparent),
                    center = Offset(size.width * 0.5f, size.height * 0.46f),
                    radius = size.minDimension * 0.65f,
                )
                onDrawBehind {
                    drawCircle(brush = glowBrush)
                }
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            )
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        val isLandscape = maxWidth > maxHeight

        val shiftModifier = Modifier.graphicsLayer {
            translationX = animatedShiftX.dp.toPx()
            translationY = animatedShiftY.dp.toPx()
        }

        if (isLandscape) {
            // Side-by-side Landscape Nightstand StandBy layout
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = shiftModifier.padding(horizontal = 32.dp, vertical = 12.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(40.dp),
                ) {
                    StandbyBatteryRing(
                        batteryPercent = deviceStatus.batteryPercent,
                        isCharging = deviceStatus.isCharging,
                        batteryFraction = batteryFraction,
                        accent = accent,
                        dimText = dimText,
                        ringSize = 148.dp,
                    )

                    Column(horizontalAlignment = Alignment.Start) {
                        StandbyClockDisplay(
                            timeText = timeText,
                            amPm = amPm,
                            dateText = dateText,
                            weatherState = weatherState,
                            useFahrenheit = useFahrenheit,
                            dimText = dimText,
                            subText = subText,
                            clockFontSizeSp = 76f,
                        )
                        StandbyPillsRow(
                            unreadTotal = unreadTotal,
                            nowPlaying = nowPlaying,
                            accent = accent,
                            dimText = dimText,
                        )
                    }
                }

                if (isPreview) {
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "Tap anywhere to exit preview · Enable under Android Display → Screen saver → Zenith StandBy",
                        fontSize = 11.sp,
                        color = subText.copy(alpha = 0.68f),
                        textAlign = TextAlign.Center,
                    )
                }
            }
        } else {
            // Classic Portrait StandBy layout
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = shiftModifier.padding(horizontal = 32.dp),
            ) {
                StandbyBatteryRing(
                    batteryPercent = deviceStatus.batteryPercent,
                    isCharging = deviceStatus.isCharging,
                    batteryFraction = batteryFraction,
                    accent = accent,
                    dimText = dimText,
                    ringSize = 164.dp,
                )

                Spacer(modifier = Modifier.height(28.dp))

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    StandbyClockDisplay(
                        timeText = timeText,
                        amPm = amPm,
                        dateText = dateText,
                        weatherState = weatherState,
                        useFahrenheit = useFahrenheit,
                        dimText = dimText,
                        subText = subText,
                        clockFontSizeSp = 72f,
                    )
                    StandbyPillsRow(
                        unreadTotal = unreadTotal,
                        nowPlaying = nowPlaying,
                        accent = accent,
                        dimText = dimText,
                    )
                }

                if (isPreview) {
                    Spacer(modifier = Modifier.height(28.dp))
                    Text(
                        text = "Tap anywhere to exit preview · Enable under Android Display → Screen saver → Zenith StandBy",
                        fontSize = 11.sp,
                        color = subText.copy(alpha = 0.68f),
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }

        if (isPreview) {
            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(16.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Close charging preview",
                    tint = subText,
                )
            }
        }
    }
}

@Composable
private fun StandbyBatteryRing(
    batteryPercent: Int,
    isCharging: Boolean,
    batteryFraction: Float,
    accent: Color,
    dimText: Color,
    ringSize: Dp,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(ringSize),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = 9.dp.toPx()
            val inset = stroke / 2f
            val arcSize = Size(size.width - stroke, size.height - stroke)
            drawArc(
                color = Color.White.copy(alpha = 0.10f),
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
            drawArc(
                color = accent,
                startAngle = -90f,
                sweepAngle = 360f * batteryFraction,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (isCharging) {
                Icon(
                    imageVector = Icons.Rounded.BatteryChargingFull,
                    contentDescription = "Charging",
                    tint = accent,
                    modifier = Modifier.size(22.dp),
                )
            }
            Text(
                text = "$batteryPercent%",
                style = TextStyle(
                    fontSize = 34.sp,
                    fontWeight = FontWeight.Light,
                    fontFeatureSettings = "tnum",
                ),
                color = dimText,
            )
            Text(
                text = if (isCharging) "CHARGING" else "STANDBY",
                fontSize = 10.sp,
                letterSpacing = 1.6.sp,
                fontWeight = FontWeight.SemiBold,
                color = accent,
            )
        }
    }
}

@Composable
private fun StandbyClockDisplay(
    timeText: String,
    amPm: String,
    dateText: String,
    weatherState: WeatherState,
    useFahrenheit: Boolean,
    dimText: Color,
    subText: Color,
    clockFontSizeSp: Float,
) {
    Row(verticalAlignment = Alignment.Bottom) {
        Text(
            text = timeText,
            style = TextStyle(
                fontSize = clockFontSizeSp.sp,
                lineHeight = (clockFontSizeSp + 4f).sp,
                fontWeight = FontWeight.ExtraLight,
                letterSpacing = (-2.5).sp,
                fontFeatureSettings = "tnum",
            ),
            color = dimText,
        )
        if (amPm.isNotEmpty()) {
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = amPm,
                fontSize = 16.sp,
                fontWeight = FontWeight.Light,
                color = subText,
                modifier = Modifier.padding(bottom = 12.dp),
            )
        }
    }

    Spacer(modifier = Modifier.height(4.dp))
    Text(
        text = buildString {
            append(dateText)
            val temp = weatherState.formattedTemperature(useFahrenheit)
            if (temp != null) append("  ·  $temp ${weatherState.condition.label}")
        },
        fontSize = 15.sp,
        color = subText,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun StandbyPillsRow(
    unreadTotal: Int,
    nowPlaying: MediaPlaybackState?,
    accent: Color,
    dimText: Color,
) {
    if (unreadTotal <= 0 && nowPlaying == null) return
    Spacer(modifier = Modifier.height(18.dp))
    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (unreadTotal > 0) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .background(Color.White.copy(alpha = 0.08f), RoundedCornerShape(999.dp))
                    .padding(horizontal = 14.dp, vertical = 7.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.NotificationsActive,
                    contentDescription = null,
                    tint = Color(0xFF8EC5FF),
                    modifier = Modifier.size(15.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "$unreadTotal unread",
                    fontSize = 13.sp,
                    color = dimText,
                    maxLines = 1,
                )
            }
        }
        if (nowPlaying != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .widthIn(max = 220.dp)
                    .background(Color.White.copy(alpha = 0.08f), RoundedCornerShape(999.dp))
                    .padding(horizontal = 14.dp, vertical = 7.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.MusicNote,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(15.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = nowPlaying.title,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = dimText,
                )
            }
        }
    }
}
