package com.zenith.launcher.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenith.launcher.model.DailyForecastItem
import com.zenith.launcher.model.HourlyForecastItem
import com.zenith.launcher.model.WeatherBackdropMode
import com.zenith.launcher.model.WeatherState
import com.zenith.launcher.ui.components.LiquidGlassProminence
import com.zenith.launcher.ui.components.LiquidGlassSurface
import com.zenith.launcher.ui.components.resolveActiveWeatherCondition

/**
 * Translucent Liquid Glass Weather Forecast Sheet opened by tapping the Home Weather Pill.
 * Displays current conditions, feels-like, High/Low, humidity, wind, sunrise/sunset,
 * next 12-hour forecast, and 5-day outlook.
 */
@Composable
fun LiquidGlassWeatherSheet(
    weatherState: WeatherState,
    weatherMode: WeatherBackdropMode,
    useFahrenheit: Boolean,
    liquidGlassEnabled: Boolean,
    onRefresh: () -> Unit,
    onRequestLocationPermission: () -> Unit,
    onToggleUnit: (Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val activeCondition = resolveActiveWeatherCondition(weatherMode, weatherState)
        ?: weatherState.condition

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.50f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 18.dp, vertical = 18.dp),
    ) {
        LiquidGlassSurface(
            shape = com.zenith.launcher.ui.theme.ZenithShapes.Dialog,
            prominence = LiquidGlassProminence.PROMINENT,
            enabled = liquidGlassEnabled,
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                ),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 18.dp),
            ) {
                // Header Row
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (weatherMode == WeatherBackdropMode.LIVE) {
                                weatherState.locationName ?: "Local Weather"
                            } else {
                                "Scene Preview · ${weatherMode.label}"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = "${activeCondition.glyph} ${weatherState.formattedTemperature(useFahrenheit) ?: "--°"}",
                                style = MaterialTheme.typography.displaySmall.copy(
                                    fontWeight = FontWeight.Light,
                                    letterSpacing = (-1.2).sp,
                                ),
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(
                                modifier = Modifier
                                    .weight(1f, fill = false)
                                    .padding(bottom = 6.dp),
                            ) {
                                Text(
                                    text = activeCondition.label,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.90f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                val hi = weatherState.formattedHigh(useFahrenheit)
                                val lo = weatherState.formattedLow(useFahrenheit)
                                val feels = weatherState.formattedApparentTemp(useFahrenheit)
                                val subParts = buildList {
                                    if (hi != null && lo != null) add("H:$hi  L:$lo")
                                    if (feels != null) add("Feels $feels")
                                }
                                if (subParts.isNotEmpty()) {
                                    Text(
                                        text = subParts.joinToString(" · "),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.65f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }

                    IconButton(onClick = { onToggleUnit(!useFahrenheit) }) {
                        Text(
                            text = if (useFahrenheit) "°F" else "°C",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    IconButton(onClick = onRefresh) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Refresh weather",
                            tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close forecast",
                            tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                // Location permission prompt if missing (animates smoothly out once granted)
                AnimatedVisibility(
                    visible = !weatherState.hasLocationPermission,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically(),
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        LiquidGlassSurface(
                            shape = com.zenith.launcher.ui.theme.ZenithShapes.CardCompact,
                            prominence = LiquidGlassProminence.SUBTLE,
                            tint = MaterialTheme.colorScheme.primary,
                            enabled = liquidGlassEnabled,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MyLocation,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "Allow coarse location for live skies & 5-day forecast",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.88f),
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(onClick = onRequestLocationPermission) {
                                    Text("Allow")
                                }
                            }
                        }
                    }
                }

                // Atmospheric Metric Chips
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    WeatherStatChip(
                        icon = Icons.Rounded.WaterDrop,
                        label = "Humidity",
                        value = weatherState.humidityPercent?.let { "$it%" } ?: "--",
                        liquidGlassEnabled = liquidGlassEnabled,
                        modifier = Modifier.weight(1f),
                    )
                    WeatherStatChip(
                        icon = Icons.Rounded.Air,
                        label = "Wind",
                        value = weatherState.formattedWind(useFahrenheit),
                        liquidGlassEnabled = liquidGlassEnabled,
                        modifier = Modifier.weight(1f),
                    )
                    if (weatherState.sunriseLabel != null || weatherState.sunsetLabel != null) {
                        val sunLabel = if (weatherState.isDay) {
                            if (weatherState.sunsetLabel != null) "Sunset" else "Sunrise"
                        } else {
                            if (weatherState.sunriseLabel != null) "Sunrise" else "Sunset"
                        }
                        val sunValue = if (weatherState.isDay) {
                            weatherState.sunsetLabel ?: weatherState.sunriseLabel ?: "--"
                        } else {
                            weatherState.sunriseLabel ?: weatherState.sunsetLabel ?: "--"
                        }
                        WeatherStatChip(
                            icon = Icons.Rounded.WbSunny,
                            label = sunLabel,
                            value = sunValue,
                            liquidGlassEnabled = liquidGlassEnabled,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                // Next 12 Hours Strip
                if (weatherState.hourlyForecast.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "NEXT 12 HOURS",
                        style = MaterialTheme.typography.labelSmall,
                        letterSpacing = 1.sp,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.56f),
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(horizontal = 2.dp),
                    ) {
                        itemsIndexed(
                            items = weatherState.hourlyForecast,
                            key = { idx, item -> "${item.hourLabel}_$idx" },
                        ) { _, item ->
                            HourlyPill(
                                item = item,
                                useFahrenheit = useFahrenheit,
                                liquidGlassEnabled = liquidGlassEnabled,
                            )
                        }
                    }
                }

                // 5-Day Outlook
                if (weatherState.dailyForecast.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(16.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.10f))
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "5-DAY OUTLOOK",
                        style = MaterialTheme.typography.labelSmall,
                        letterSpacing = 1.sp,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.56f),
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    val (globalMin, range) = remember(weatherState.dailyForecast) {
                        val min = weatherState.dailyForecast.minOf { it.minTempC }
                        val max = weatherState.dailyForecast.maxOf { it.maxTempC }
                        min to (max - min).coerceAtLeast(1.0)
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        weatherState.dailyForecast.forEach { day ->
                            DailyForecastRow(
                                day = day,
                                globalMin = globalMin,
                                globalRange = range,
                                useFahrenheit = useFahrenheit,
                            )
                        }
                    }
                } else if (weatherState.isLoading) {
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "Fetching hourly & 5-day forecast…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.65f),
                    )
                }
            }
        }
    }
}

@Composable
private fun WeatherStatChip(
    icon: ImageVector,
    label: String,
    value: String,
    liquidGlassEnabled: Boolean,
    modifier: Modifier = Modifier,
) {
    LiquidGlassSurface(
        shape = com.zenith.launcher.ui.theme.ZenithShapes.CardCompact,
        prominence = LiquidGlassProminence.SUBTLE,
        enabled = liquidGlassEnabled,
        modifier = modifier,
    ) {
        Column(
            horizontalAlignment = Alignment.Start,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 11.dp, vertical = 9.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(13.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.60f),
                )
            }
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.94f),
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun HourlyPill(
    item: HourlyForecastItem,
    useFahrenheit: Boolean,
    liquidGlassEnabled: Boolean,
) {
    val isNow = item.hourLabel == "Now"
    LiquidGlassSurface(
        shape = RoundedCornerShape(18.dp),
        prominence = if (isNow) LiquidGlassProminence.REGULAR else LiquidGlassProminence.SUBTLE,
        tint = if (isNow) MaterialTheme.colorScheme.primary else null,
        enabled = liquidGlassEnabled,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            Text(
                text = item.hourLabel,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (isNow) FontWeight.Bold else FontWeight.Medium,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = if (isNow) 0.96f else 0.68f),
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = item.condition.glyph,
                fontSize = 18.sp,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = item.formattedTemp(useFahrenheit),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.94f),
            )
        }
    }
}

@Composable
private fun DailyForecastRow(
    day: DailyForecastItem,
    globalMin: Double,
    globalRange: Double,
    useFahrenheit: Boolean,
) {
    val startFrac = ((day.minTempC - globalMin) / globalRange).toFloat().coerceIn(0f, 0.85f)
    val endFrac = ((day.maxTempC - globalMin) / globalRange).toFloat().coerceIn(startFrac + 0.12f, 1f)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = day.dayLabel,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (day.dayLabel == "Today") FontWeight.SemiBold else FontWeight.Normal,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.92f),
            modifier = Modifier.width(54.dp),
        )
        Text(
            text = day.condition.glyph,
            fontSize = 16.sp,
            modifier = Modifier.width(30.dp),
        )
        Text(
            text = day.formattedMin(useFahrenheit),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.60f),
            modifier = Modifier.width(34.dp),
        )
        // Liquid Glass temperature range bar
        Box(
            modifier = Modifier
                .weight(1f)
                .height(6.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.12f)),
        ) {
            Row(modifier = Modifier.fillMaxSize()) {
                if (startFrac > 0.005f) {
                    Spacer(modifier = Modifier.weight(startFrac))
                }
                Box(
                    modifier = Modifier
                        .weight((endFrac - startFrac).coerceAtLeast(0.10f))
                        .height(6.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    Color(0xFF64B5F6),
                                    MaterialTheme.colorScheme.primary,
                                    Color(0xFFFFB74D),
                                ),
                            ),
                        ),
                )
                val trailing = (1f - endFrac)
                if (trailing > 0.005f) {
                    Spacer(modifier = Modifier.weight(trailing))
                }
            }
        }
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = day.formattedMax(useFahrenheit),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.94f),
            modifier = Modifier.width(34.dp),
        )
    }
}
