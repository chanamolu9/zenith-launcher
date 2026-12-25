package com.zenith.launcher.ui.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenith.launcher.model.ClockStyle
import com.zenith.launcher.model.DeviceStatus
import com.zenith.launcher.model.HomeAlignment
import com.zenith.launcher.ui.components.springPressScale
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ClockWidget(
    deviceStatus: DeviceStatus,
    weatherState: com.zenith.launcher.model.WeatherState,
    weatherMode: com.zenith.launcher.model.WeatherBackdropMode,
    useFahrenheit: Boolean,
    clockStyle: ClockStyle,
    use24HourClock: Boolean,
    showDate: Boolean,
    showBattery: Boolean,
    liquidGlassEnabled: Boolean,
    alignment: HomeAlignment,
    onClockClick: () -> Unit,
    onDateClick: () -> Unit,
    onWeatherClick: () -> Unit,
    modifier: Modifier = Modifier,
    activeFocusLabel: String? = null,
    onFocusClick: () -> Unit = {},
) {
    val date = remember(deviceStatus.currentTimeMillis) { Date(deviceStatus.currentTimeMillis) }
    val locale = Locale.getDefault()

    val hoursStr = remember(date, use24HourClock) {
        SimpleDateFormat(if (use24HourClock) "HH" else "h", locale).format(date)
    }
    val minutesStr = remember(date) {
        SimpleDateFormat("mm", locale).format(date)
    }
    val amPmStr = remember(date, use24HourClock) {
        if (use24HourClock) "" else SimpleDateFormat("a", locale).format(date).lowercase(locale)
    }
    val dateStr = remember(date) {
        SimpleDateFormat("EEE, MMM d", locale).format(date)
    }

    val showWeatherPill = weatherMode != com.zenith.launcher.model.WeatherBackdropMode.OFF
    val clockInteraction = remember { MutableInteractionSource() }
    val clockModifier = Modifier
        .springPressScale(clockInteraction, pressedScale = 0.97f)
        .clickable(
            interactionSource = clockInteraction,
            indication = null,
            onClick = onClockClick,
        )

    @Composable
    fun ClockDisplay(align: Alignment.Horizontal) {
        when (clockStyle) {
            ClockStyle.MINIMAL -> {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    modifier = clockModifier,
                ) {
                    AnimatedTimeText(
                        text = "$hoursStr:$minutesStr",
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontWeight = FontWeight.ExtraLight,
                            fontSize = 40.sp,
                            lineHeight = 42.sp,
                            letterSpacing = (-1.6).sp,
                        ),
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    if (amPmStr.isNotEmpty()) {
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = amPmStr,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = FontWeight.Light,
                            ),
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.56f),
                            modifier = Modifier.padding(bottom = 5.dp),
                        )
                    }
                }
            }

            ClockStyle.BOLD_STACK -> {
                val paddedHours = if (use24HourClock) hoursStr else hoursStr.padStart(2, '0')
                Column(
                    horizontalAlignment = align,
                    modifier = clockModifier,
                ) {
                    AnimatedTimeText(
                        text = paddedHours,
                        style = TextStyle(
                            fontSize = 36.sp,
                            lineHeight = 33.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-1.6).sp,
                        ),
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    AnimatedTimeText(
                        text = minutesStr,
                        style = TextStyle(
                            fontSize = 36.sp,
                            lineHeight = 33.sp,
                            fontWeight = FontWeight.ExtraLight,
                            letterSpacing = (-1.6).sp,
                        ),
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            ClockStyle.EDITORIAL -> {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    modifier = clockModifier,
                ) {
                    AnimatedTimeText(
                        text = "$hoursStr:$minutesStr",
                        style = TextStyle(
                            fontFamily = FontFamily.Serif,
                            fontWeight = FontWeight.Normal,
                            fontSize = 38.sp,
                            lineHeight = 40.sp,
                            letterSpacing = (-0.5).sp,
                        ),
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    if (amPmStr.isNotEmpty()) {
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = amPmStr,
                            fontFamily = FontFamily.Serif,
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.56f),
                            modifier = Modifier.padding(bottom = 5.dp),
                        )
                    }
                }
            }

            ClockStyle.MONO -> {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    modifier = clockModifier,
                ) {
                    AnimatedTimeText(
                        text = "$hoursStr:$minutesStr",
                        style = TextStyle(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Light,
                            fontSize = 34.sp,
                            lineHeight = 38.sp,
                            letterSpacing = (-1.0).sp,
                        ),
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    if (amPmStr.isNotEmpty()) {
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = amPmStr.uppercase(locale),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.88f),
                            modifier = Modifier.padding(bottom = 6.dp),
                        )
                    }
                }
            }
        }
    }

    if (alignment == HomeAlignment.START) {
        // Space-maximized Figma v2.4 header: Compact Clock + inline Date · Focus on left, CLEAR Weather + Battery pills on right
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = modifier,
        ) {
            Column(horizontalAlignment = Alignment.Start) {
                ClockDisplay(Alignment.Start)
                if (showDate || !activeFocusLabel.isNullOrBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        if (showDate) {
                            val dateInteraction = remember { MutableInteractionSource() }
                            Text(
                                text = dateStr,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontWeight = FontWeight.Medium,
                                    letterSpacing = 0.15.sp,
                                ),
                                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.78f),
                                modifier = Modifier
                                    .springPressScale(dateInteraction, pressedScale = 0.96f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable(
                                        interactionSource = dateInteraction,
                                        indication = null,
                                        onClick = onDateClick,
                                    )
                                    .padding(vertical = 1.dp),
                            )
                        }
                        if (!activeFocusLabel.isNullOrBlank()) {
                            Text(
                                text = "· $activeFocusLabel",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable(onClick = onFocusClick)
                                    .padding(vertical = 1.dp),
                            )
                        }
                    }
                }
            }

            if (showWeatherPill || showBattery) {
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (showWeatherPill) {
                        WeatherPill(
                            weatherState = weatherState,
                            weatherMode = weatherMode,
                            useFahrenheit = useFahrenheit,
                            liquidGlassEnabled = liquidGlassEnabled,
                            onClick = onWeatherClick,
                        )
                    }
                    if (showBattery) {
                        BatteryPill(
                            percent = deviceStatus.batteryPercent,
                            isCharging = deviceStatus.isCharging,
                            liquidGlassEnabled = liquidGlassEnabled,
                        )
                    }
                }
            }
        }
    } else {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = modifier,
        ) {
            ClockDisplay(Alignment.CenterHorizontally)
            if (showDate || showBattery || showWeatherPill || !activeFocusLabel.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    if (showDate) {
                        val dateInteraction = remember { MutableInteractionSource() }
                        Text(
                            text = dateStr,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontWeight = FontWeight.Medium,
                                letterSpacing = 0.15.sp,
                            ),
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.78f),
                            modifier = Modifier
                                .springPressScale(dateInteraction, pressedScale = 0.96f)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(
                                    interactionSource = dateInteraction,
                                    indication = null,
                                    onClick = onDateClick,
                                )
                                .padding(vertical = 1.dp),
                        )
                    }

                    if (!activeFocusLabel.isNullOrBlank()) {
                        Text(
                            text = "· $activeFocusLabel",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(onClick = onFocusClick),
                        )
                    }

                    if (showBattery) {
                        BatteryPill(
                            percent = deviceStatus.batteryPercent,
                            isCharging = deviceStatus.isCharging,
                            liquidGlassEnabled = liquidGlassEnabled,
                        )
                    }

                    if (showWeatherPill) {
                        WeatherPill(
                            weatherState = weatherState,
                            weatherMode = weatherMode,
                            useFahrenheit = useFahrenheit,
                            liquidGlassEnabled = liquidGlassEnabled,
                            onClick = onWeatherClick,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AnimatedTimeText(
    text: String,
    style: TextStyle,
    color: Color,
) {
    AnimatedContent(
        targetState = text,
        transitionSpec = {
            (slideInVertically(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            ) { it / 3 } + fadeIn()) togetherWith
                (slideOutVertically { -it / 3 } + fadeOut()) using SizeTransform(clip = false)
        },
        label = "clockTime",
    ) { value ->
        Text(
            text = value,
            style = style,
            color = color,
        )
    }
}

@Composable
private fun BatteryPill(
    percent: Int,
    isCharging: Boolean,
    liquidGlassEnabled: Boolean,
) {
    val icon = when {
        isCharging -> Icons.Rounded.BatteryChargingFull
        percent <= 15 -> Icons.Rounded.BatteryAlert
        percent >= 90 -> Icons.Rounded.BatteryFull
        else -> Icons.Rounded.BatteryStd
    }
    val tint = when {
        isCharging -> Color(0xFFF59E0B)
        percent <= 15 -> MaterialTheme.colorScheme.error
        else -> Color(0xFFF59E0B).copy(alpha = 0.90f)
    }

    com.zenith.launcher.ui.components.LiquidGlassSurface(
        shape = RoundedCornerShape(999.dp),
        prominence = com.zenith.launcher.ui.components.LiquidGlassProminence.CLEAR,
        tint = if (isCharging) Color(0xFFF59E0B) else null,
        enabled = liquidGlassEnabled,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = "Battery $percent%",
                tint = tint,
                modifier = Modifier.size(12.dp),
            )
            Spacer(modifier = Modifier.width(3.dp))
            Text(
                text = "$percent%",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.88f),
            )
        }
    }
}

@Composable
private fun WeatherPill(
    weatherState: com.zenith.launcher.model.WeatherState,
    weatherMode: com.zenith.launcher.model.WeatherBackdropMode,
    useFahrenheit: Boolean,
    liquidGlassEnabled: Boolean,
    onClick: () -> Unit,
) {
    val activeCondition = com.zenith.launcher.ui.components.resolveActiveWeatherCondition(
        mode = weatherMode,
        liveState = weatherState,
    ) ?: return
    val interactionSource = remember { MutableInteractionSource() }

    val label = when {
        weatherMode == com.zenith.launcher.model.WeatherBackdropMode.LIVE && !weatherState.hasLocationPermission -> "Allow location"
        weatherMode == com.zenith.launcher.model.WeatherBackdropMode.LIVE -> {
            val temp = weatherState.formattedTemperature(useFahrenheit)
            if (temp != null) "$temp ${activeCondition.label}" else activeCondition.label
        }
        else -> activeCondition.label
    }

    val isDayNow = when (weatherMode) {
        com.zenith.launcher.model.WeatherBackdropMode.CLEAR_NIGHT -> false
        com.zenith.launcher.model.WeatherBackdropMode.CLEAR_DAY -> true
        else -> weatherState.isDay
    }
    val glyph = when (activeCondition) {
        com.zenith.launcher.model.WeatherCondition.CLEAR_DAY -> "☀"
        com.zenith.launcher.model.WeatherCondition.CLEAR_NIGHT -> "☾"
        com.zenith.launcher.model.WeatherCondition.PARTLY_CLOUDY -> if (isDayNow) "⛅" else "☁"
        com.zenith.launcher.model.WeatherCondition.CLOUDY -> "☁"
        com.zenith.launcher.model.WeatherCondition.FOG -> "🌫"
        com.zenith.launcher.model.WeatherCondition.RAIN -> "🌧"
        com.zenith.launcher.model.WeatherCondition.SNOW -> "❄"
        com.zenith.launcher.model.WeatherCondition.THUNDERSTORM -> "⛈"
    }

    com.zenith.launcher.ui.components.LiquidGlassSurface(
        shape = RoundedCornerShape(999.dp),
        prominence = com.zenith.launcher.ui.components.LiquidGlassProminence.CLEAR,
        enabled = liquidGlassEnabled,
        interactive = true,
        interactionSource = interactionSource,
        modifier = Modifier.clickable(
            interactionSource = interactionSource,
            indication = null,
            onClick = onClick,
        ),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
        ) {
            Text(
                text = "$glyph $label",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.90f),
            )
        }
    }
}
