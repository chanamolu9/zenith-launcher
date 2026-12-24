package com.zenith.launcher.model

import androidx.compose.runtime.Immutable
import kotlin.math.round

/**
 * Normalized visual weather conditions rendered by the live animated background.
 */
enum class WeatherCondition(val label: String) {
    CLEAR_DAY("Clear"),
    CLEAR_NIGHT("Clear Night"),
    PARTLY_CLOUDY("Partly Cloudy"),
    CLOUDY("Cloudy"),
    FOG("Fog"),
    RAIN("Rain"),
    SNOW("Snow"),
    THUNDERSTORM("Storm");

    val glyph: String
        get() = when (this) {
            CLEAR_DAY -> "☀"
            CLEAR_NIGHT -> "☾"
            PARTLY_CLOUDY -> "⛅"
            CLOUDY -> "☁"
            FOG -> "🌫"
            RAIN -> "🌧"
            SNOW -> "❄"
            THUNDERSTORM -> "⛈"
        }
}

/**
 * User setting controlling whether the weather background uses live location weather
 * or a manually previewed condition.
 */
enum class WeatherBackdropMode(val label: String) {
    LIVE("Live Location"),
    CLEAR_DAY("Clear Day"),
    CLEAR_NIGHT("Starry Night"),
    PARTLY_CLOUDY("Partly Cloudy"),
    CLOUDY("Cloudy"),
    RAIN("Rain"),
    SNOW("Snow"),
    THUNDERSTORM("Thunderstorm"),
    FOG("Fog"),
    OFF("Off"),
}

@Immutable
data class HourlyForecastItem(
    val hourLabel: String,
    val temperatureC: Double,
    val condition: WeatherCondition,
    val isDay: Boolean,
) {
    fun formattedTemp(useFahrenheit: Boolean): String = formatTempValue(temperatureC, useFahrenheit)
}

@Immutable
data class DailyForecastItem(
    val dayLabel: String,
    val condition: WeatherCondition,
    val maxTempC: Double,
    val minTempC: Double,
) {
    fun formattedMax(useFahrenheit: Boolean): String = formatTempValue(maxTempC, useFahrenheit)
    fun formattedMin(useFahrenheit: Boolean): String = formatTempValue(minTempC, useFahrenheit)
}

@Immutable
data class WeatherState(
    val condition: WeatherCondition = WeatherCondition.PARTLY_CLOUDY,
    val locationName: String? = null,
    val temperatureC: Double? = null,
    val apparentTempC: Double? = null,
    val humidityPercent: Int? = null,
    val isDay: Boolean = true,
    val windSpeedKmh: Double = 8.0,
    val todayHighC: Double? = null,
    val todayLowC: Double? = null,
    val sunriseLabel: String? = null,
    val sunsetLabel: String? = null,
    val hourlyForecast: List<HourlyForecastItem> = emptyList(),
    val dailyForecast: List<DailyForecastItem> = emptyList(),
    val lastUpdatedMillis: Long = 0L,
    val hasLocationPermission: Boolean = false,
    val isLoading: Boolean = false,
) {
    fun formattedTemperature(useFahrenheit: Boolean): String? =
        temperatureC?.let { formatTempValue(it, useFahrenheit) }

    fun formattedApparentTemp(useFahrenheit: Boolean): String? =
        apparentTempC?.let { formatTempValue(it, useFahrenheit) }

    fun formattedHigh(useFahrenheit: Boolean): String? =
        todayHighC?.let { formatTempValue(it, useFahrenheit) }

    fun formattedLow(useFahrenheit: Boolean): String? =
        todayLowC?.let { formatTempValue(it, useFahrenheit) }

    fun formattedWind(useFahrenheit: Boolean): String {
        return if (useFahrenheit) {
            "${round(windSpeedKmh * 0.621371).toInt()} mph"
        } else {
            "${round(windSpeedKmh).toInt()} km/h"
        }
    }
}

fun formatTempValue(tempC: Double, useFahrenheit: Boolean): String {
    val value = if (useFahrenheit) (tempC * 9.0 / 5.0 + 32.0) else tempC
    return "${round(value).toInt()}°"
}

/**
 * Maps WMO weather interpretation codes (returned by Open-Meteo) into [WeatherCondition].
 */
object WmoWeatherMapper {
    fun fromWmoCode(code: Int, isDay: Boolean): WeatherCondition = when (code) {
        0 -> if (isDay) WeatherCondition.CLEAR_DAY else WeatherCondition.CLEAR_NIGHT
        1, 2 -> WeatherCondition.PARTLY_CLOUDY
        3 -> WeatherCondition.CLOUDY
        45, 48 -> WeatherCondition.FOG
        51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82 -> WeatherCondition.RAIN
        71, 73, 75, 77, 85, 86 -> WeatherCondition.SNOW
        95, 96, 99 -> WeatherCondition.THUNDERSTORM
        else -> if (isDay) WeatherCondition.PARTLY_CLOUDY else WeatherCondition.CLEAR_NIGHT
    }
}
