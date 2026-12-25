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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenith.launcher.model.ClockStyle
import com.zenith.launcher.model.DeviceStatus
import com.zenith.launcher.model.HomeAlignment
import com.zenith.launcher.ui.components.reactiveGlassTouch
import com.zenith.launcher.ui.components.springPressScale
import com.zenith.launcher.ui.theme.ZenithShapes
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ClockWidget(
    deviceStatus: DeviceStatus,
    weatherState: com.zenith.launcher.model.WeatherState,
    weatherMode: com.zenith.launcher.model.WeatherBackdropMode,
    useFahrenheit: Boolean,
    clockStyle: ClockStyle,
    use24HourClock: Boolean,
    showDate: Boolean,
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

    val hourFmt = remember(use24HourClock, locale) {
        SimpleDateFormat(if (use24HourClock) "HH" else "h", locale)
    }
    val minFmt = remember(locale) { SimpleDateFormat("mm", locale) }
    val amPmFmt = remember(locale) { SimpleDateFormat("a", locale) }
    val dateFmt = remember(locale) { SimpleDateFormat("EEE, MMM d", locale) }

    val hoursStr = remember(date, hourFmt) { hourFmt.format(date) }
    val minutesStr = remember(date, minFmt) { minFmt.format(date) }
    val amPmStr = remember(date, use24HourClock, amPmFmt, locale) {
        if (use24HourClock) "" else amPmFmt.format(date).lowercase(locale)
    }
    val dateStr = remember(date, dateFmt) { dateFmt.format(date) }

    val showWeatherPill = weatherMode != com.zenith.launcher.model.WeatherBackdropMode.OFF
    val haptics = androidx.compose.ui.platform.LocalHapticFeedback.current
    val clockInteraction = remember { MutableInteractionSource() }
    val clockModifier = Modifier
        .clip(RoundedCornerShape(14.dp))
        .reactiveGlassTouch(
            pressedScale = 0.95f,
            glowColor = MaterialTheme.colorScheme.primary,
            glowAlpha = 0.24f,
        )
        .clickable(
            interactionSource = clockInteraction,
            indication = null,
            onClick = {
                haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                onClockClick()
            },
        )
        .padding(horizontal = 6.dp, vertical = 3.dp)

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
        // Space-maximized Figma header: Compact Clock + inline Date · Focus on left, CLEAR Weather pill on right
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
                                    .clip(ZenithShapes.Pill)
                                    .reactiveGlassTouch(
                                        pressedScale = 0.94f,
                                        glowColor = MaterialTheme.colorScheme.primary,
                                        glowAlpha = 0.22f,
                                    )
                                    .clickable(
                                        interactionSource = dateInteraction,
                                        indication = null,
                                        onClick = {
                                            haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                                            onDateClick()
                                        },
                                    )
                                    .padding(horizontal = 8.dp, vertical = 5.dp),
                            )
                        }
                        if (!activeFocusLabel.isNullOrBlank()) {
                            val focusInteraction = remember { MutableInteractionSource() }
                            Text(
                                text = "· $activeFocusLabel",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .springPressScale(focusInteraction, pressedScale = 0.96f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable(
                                        interactionSource = focusInteraction,
                                        indication = null,
                                        onClick = onFocusClick,
                                    )
                                    .padding(vertical = 1.dp),
                            )
                        }
                    }
                }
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
    } else {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = modifier,
        ) {
            ClockDisplay(Alignment.CenterHorizontally)
            if (showDate || showWeatherPill || !activeFocusLabel.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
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
                                .clip(ZenithShapes.Pill)
                                .reactiveGlassTouch(
                                    pressedScale = 0.94f,
                                    glowColor = MaterialTheme.colorScheme.primary,
                                    glowAlpha = 0.22f,
                                )
                                .clickable(
                                    interactionSource = dateInteraction,
                                    indication = null,
                                    onClick = {
                                        haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                                        onDateClick()
                                    },
                                )
                                .padding(horizontal = 8.dp, vertical = 5.dp),
                        )
                    }

                    if (!activeFocusLabel.isNullOrBlank()) {
                        val focusInteraction = remember { MutableInteractionSource() }
                        Text(
                            text = "· $activeFocusLabel",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .springPressScale(focusInteraction, pressedScale = 0.96f)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(
                                    interactionSource = focusInteraction,
                                    indication = null,
                                    onClick = onFocusClick,
                                ),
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
    val glyph = if (activeCondition == com.zenith.launcher.model.WeatherCondition.PARTLY_CLOUDY && !isDayNow) {
        "☁"
    } else {
        activeCondition.glyph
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
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
