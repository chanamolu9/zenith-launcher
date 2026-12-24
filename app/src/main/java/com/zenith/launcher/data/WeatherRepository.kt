package com.zenith.launcher.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.zenith.launcher.model.DailyForecastItem
import com.zenith.launcher.model.HourlyForecastItem
import com.zenith.launcher.model.WeatherCondition
import com.zenith.launcher.model.WeatherState
import com.zenith.launcher.model.WmoWeatherMapper
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.coroutines.resume

/**
 * Pure-Kotlin mapper from NOAA National Weather Service `shortForecast` strings
 * into Zenith's [WeatherCondition]. Avoids falsely triggering Rain/Snow animations
 * for low-probability "Slight Chance" forecasts when skies are simply cloudy.
 */
object NwsConditionMapper {
    fun fromShortForecast(rawForecast: String, isDay: Boolean): WeatherCondition {
        val text = rawForecast.trim().lowercase(Locale.US)
        if (text.isEmpty()) {
            return if (isDay) WeatherCondition.PARTLY_CLOUDY else WeatherCondition.CLEAR_NIGHT
        }
        val isSlightChance = text.contains("slight chance")
        return when {
            text.contains("thunder") || text.contains("t-storm") -> WeatherCondition.THUNDERSTORM
            !isSlightChance && (
                text.contains("snow") || text.contains("flurr") ||
                    text.contains("blizzard") || text.contains("sleet") ||
                    text.contains("freezing") || text.contains("wintry")
                ) -> WeatherCondition.SNOW
            !isSlightChance && (
                text.contains("rain") || text.contains("shower") || text.contains("drizzle")
                ) -> WeatherCondition.RAIN
            text.contains("fog") || text.contains("mist") || text.contains("haze") || text.contains("smoke") -> WeatherCondition.FOG
            text.contains("partly cloudy") || text.contains("partly sunny") || text.contains("mostly sunny") || text.contains("mostly clear") ->
                WeatherCondition.PARTLY_CLOUDY
            text.contains("cloudy") || text.contains("overcast") -> WeatherCondition.CLOUDY
            isSlightChance -> WeatherCondition.CLOUDY
            text.contains("sunny") || text.contains("clear") || text.contains("fair") ->
                if (isDay) WeatherCondition.CLEAR_DAY else WeatherCondition.CLEAR_NIGHT
            else -> if (isDay) WeatherCondition.PARTLY_CLOUDY else WeatherCondition.CLEAR_NIGHT
        }
    }
}

/**
 * Pure-Kotlin parser for official NOAA National Weather Service (`api.weather.gov`)
 * `/points` and `/forecast/hourly` JSON payloads.
 */
object NwsWeatherParser {
    private val forecastHourlyRegex = Regex("\"forecastHourly\"\\s*:\\s*\"([^\"]+)\"")
    private val cityRegex = Regex("\"city\"\\s*:\\s*\"([^\"]+)\"")
    private val stateRegex = Regex("\"state\"\\s*:\\s*\"([^\"]+)\"")

    private val startTimeRegex = Regex("\"startTime\"\\s*:\\s*\"([^\"]+)\"")
    private val isDaytimeRegex = Regex("\"isDaytime\"\\s*:\\s*(true|false)")
    private val tempRegex = Regex("\"temperature\"\\s*:\\s*(-?\\d+(?:\\.\\d+)?)")
    private val tempUnitRegex = Regex("\"temperatureUnit\"\\s*:\\s*\"([FC])\"")
    private val shortForecastRegex = Regex("\"shortForecast\"\\s*:\\s*\"([^\"]+)\"")
    private val windSpeedRegex = Regex("\"windSpeed\"\\s*:\\s*\"([^\"]+)\"")
    private val humidityBlockRegex = Regex("\"relativeHumidity\"\\s*:\\s*\\{[^}]*\"value\"\\s*:\\s*(\\d+(?:\\.\\d+)?)")

    data class NwsPointInfo(
        val forecastHourlyUrl: String,
        val locationName: String?,
    )

    data class NwsHourlyPeriod(
        val startTimeIso: String,
        val temperatureC: Double,
        val isDay: Boolean,
        val condition: WeatherCondition,
        val humidityPercent: Int?,
        val windSpeedKmh: Double?,
    )

    fun parsePoints(json: String): NwsPointInfo? {
        val hourlyUrl = forecastHourlyRegex.find(json)?.groupValues?.getOrNull(1) ?: return null
        val city = cityRegex.find(json)?.groupValues?.getOrNull(1)?.trim()
        val state = stateRegex.find(json)?.groupValues?.getOrNull(1)?.trim()
        val locName = when {
            !city.isNullOrEmpty() && !state.isNullOrEmpty() -> "$city, $state"
            !city.isNullOrEmpty() -> city
            else -> null
        }
        return NwsPointInfo(
            forecastHourlyUrl = hourlyUrl,
            locationName = locName,
        )
    }

    fun parseHourlyPeriods(json: String, maxPeriods: Int = 12): List<NwsHourlyPeriod> {
        val periodsKeyIdx = json.indexOf("\"periods\"")
        if (periodsKeyIdx < 0) return emptyList()
        val arrStart = json.indexOf('[', periodsKeyIdx)
        if (arrStart < 0) return emptyList()

        val objects = extractTopLevelObjectsInArray(json, arrStart, maxPeriods)
        return objects.mapNotNull { obj ->
            val startTime = startTimeRegex.find(obj)?.groupValues?.getOrNull(1) ?: return@mapNotNull null
            val rawTemp = tempRegex.find(obj)?.groupValues?.getOrNull(1)?.toDoubleOrNull() ?: return@mapNotNull null
            val unit = tempUnitRegex.find(obj)?.groupValues?.getOrNull(1) ?: "F"
            val tempC = if (unit == "F") (rawTemp - 32.0) * 5.0 / 9.0 else rawTemp
            val isDay = (isDaytimeRegex.find(obj)?.groupValues?.getOrNull(1) ?: "true") == "true"
            val shortForecast = shortForecastRegex.find(obj)?.groupValues?.getOrNull(1).orEmpty()
            val humidity = humidityBlockRegex.find(obj)?.groupValues?.getOrNull(1)?.toDoubleOrNull()?.toInt()
            val windMph = windSpeedRegex.find(obj)?.groupValues?.getOrNull(1)?.let { ws ->
                Regex("\\d+").findAll(ws).mapNotNull { it.value.toDoubleOrNull() }.lastOrNull()
            }

            NwsHourlyPeriod(
                startTimeIso = startTime,
                temperatureC = tempC,
                isDay = isDay,
                condition = NwsConditionMapper.fromShortForecast(shortForecast, isDay),
                humidityPercent = humidity,
                windSpeedKmh = windMph?.let { it * 1.60934 },
            )
        }
    }

    private fun extractTopLevelObjectsInArray(src: String, arrayStartIdx: Int, limit: Int): List<String> {
        val result = mutableListOf<String>()
        var i = arrayStartIdx + 1
        var inString = false
        var escaped = false
        var depth = 0
        var objStart = -1

        while (i < src.length && result.size < limit) {
            val ch = src[i]
            if (inString) {
                if (escaped) {
                    escaped = false
                } else if (ch == '\\') {
                    escaped = true
                } else if (ch == '"') {
                    inString = false
                }
            } else {
                when (ch) {
                    '"' -> inString = true
                    '{' -> {
                        if (depth == 0) objStart = i
                        depth++
                    }
                    '}' -> {
                        depth--
                        if (depth == 0 && objStart >= 0) {
                            result += src.substring(objStart, i + 1)
                            objStart = -1
                        }
                    }
                    ']' -> if (depth == 0) break
                }
            }
            i++
        }
        return result
    }
}

/**
 * Pure-Kotlin parser for Open-Meteo's `current`, `hourly`, and `daily` JSON blocks.
 * Includes precipitation/cloud-cover sanity checks so trace forecast model noise
 * (e.g. 0.0 cm snowfall or 0.1 mm drizzle under overcast skies) does not falsely
 * trigger Snow or Rain animations.
 */
object OpenMeteoParser {
    private val currentBlockRegex = Regex("\"current\"\\s*:\\s*\\{([^}]*)\\}")
    private val hourlyBlockRegex = Regex("\"hourly\"\\s*:\\s*\\{([^}]*)\\}")
    private val dailyBlockRegex = Regex("\"daily\"\\s*:\\s*\\{([^}]*)\\}")

    private val currentTimeRegex = Regex("\"time\"\\s*:\\s*\"([^\"]+)\"")
    private val tempRegex = Regex("\"temperature_2m\"\\s*:\\s*(-?\\d+(?:\\.\\d+)?)")
    private val apparentTempRegex = Regex("\"apparent_temperature\"\\s*:\\s*(-?\\d+(?:\\.\\d+)?)")
    private val humidityRegex = Regex("\"relative_humidity_2m\"\\s*:\\s*(\\d+)")
    private val codeRegex = Regex("\"weather_code\"\\s*:\\s*(\\d+)")
    private val isDayRegex = Regex("\"is_day\"\\s*:\\s*(\\d+)")
    private val windRegex = Regex("\"wind_speed_10m\"\\s*:\\s*(-?\\d+(?:\\.\\d+)?)")
    private val precipRegex = Regex("\"precipitation\"\\s*:\\s*(-?\\d+(?:\\.\\d+)?)")
    private val rainRegex = Regex("\"rain\"\\s*:\\s*(-?\\d+(?:\\.\\d+)?)")
    private val snowfallRegex = Regex("\"snowfall\"\\s*:\\s*(-?\\d+(?:\\.\\d+)?)")
    private val cloudCoverRegex = Regex("\"cloud_cover\"\\s*:\\s*(-?\\d+(?:\\.\\d+)?)")

    data class ParsedWeather(
        val temperatureC: Double,
        val weatherCode: Int,
        val isDay: Boolean,
        val windSpeedKmh: Double,
        val apparentTempC: Double? = null,
        val humidityPercent: Int? = null,
        val currentTimeIso: String? = null,
        val precipitationMm: Double? = null,
        val rainMm: Double? = null,
        val snowfallCm: Double? = null,
        val cloudCoverPct: Int? = null,
    ) {
        /**
         * Resolves the real visual weather condition, suppressing false-positive trace
         * snow/drizzle from coarse NWP forecast models when actual precipitation is ~0.
         */
        fun resolveCondition(): WeatherCondition {
            val raw = WmoWeatherMapper.fromWmoCode(weatherCode, isDay)
            val fallbackSky = when {
                (cloudCoverPct ?: 80) >= 75 -> WeatherCondition.CLOUDY
                (cloudCoverPct ?: 80) >= 30 -> WeatherCondition.PARTLY_CLOUDY
                else -> if (isDay) WeatherCondition.CLEAR_DAY else WeatherCondition.CLEAR_NIGHT
            }
            if (raw == WeatherCondition.SNOW && snowfallCm != null && snowfallCm < 0.05) {
                return if ((rainMm ?: 0.0) >= 0.25) WeatherCondition.RAIN else fallbackSky
            }
            if (raw == WeatherCondition.RAIN && weatherCode in setOf(51, 53, 56, 61, 80)) {
                val actualPrecip = maxOf(precipitationMm ?: 0.0, rainMm ?: 0.0)
                if ((precipitationMm != null || rainMm != null) && actualPrecip < 0.25) {
                    return fallbackSky
                }
            }
            return raw
        }
    }

    data class ParsedForecast(
        val current: ParsedWeather,
        val todayHighC: Double? = null,
        val todayLowC: Double? = null,
        val sunriseLabel: String? = null,
        val sunsetLabel: String? = null,
        val hourly: List<HourlyForecastItem> = emptyList(),
        val daily: List<DailyForecastItem> = emptyList(),
    )

    fun parseCurrent(json: String): ParsedWeather? {
        val block = currentBlockRegex.find(json)?.groupValues?.getOrNull(1) ?: return null
        val temp = tempRegex.find(block)?.groupValues?.getOrNull(1)?.toDoubleOrNull() ?: return null
        val code = codeRegex.find(block)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: return null
        val isDay = (isDayRegex.find(block)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 1) == 1
        val wind = windRegex.find(block)?.groupValues?.getOrNull(1)?.toDoubleOrNull() ?: 8.0
        val apparent = apparentTempRegex.find(block)?.groupValues?.getOrNull(1)?.toDoubleOrNull()
        val humidity = humidityRegex.find(block)?.groupValues?.getOrNull(1)?.toIntOrNull()
        val timeIso = currentTimeRegex.find(block)?.groupValues?.getOrNull(1)
        val precip = precipRegex.find(block)?.groupValues?.getOrNull(1)?.toDoubleOrNull()
        val rain = rainRegex.find(block)?.groupValues?.getOrNull(1)?.toDoubleOrNull()
        val snowfall = snowfallRegex.find(block)?.groupValues?.getOrNull(1)?.toDoubleOrNull()
        val cloudCover = cloudCoverRegex.find(block)?.groupValues?.getOrNull(1)?.toDoubleOrNull()?.toInt()
        return ParsedWeather(
            temperatureC = temp,
            weatherCode = code,
            isDay = isDay,
            windSpeedKmh = wind,
            apparentTempC = apparent,
            humidityPercent = humidity,
            currentTimeIso = timeIso,
            precipitationMm = precip,
            rainMm = rain,
            snowfallCm = snowfall,
            cloudCoverPct = cloudCover,
        )
    }

    fun parseForecast(json: String): ParsedForecast? {
        val current = parseCurrent(json) ?: return null
        val hourlyItems = parseHourly(json, current.currentTimeIso)
        val dailyParsed = parseDaily(json)

        return ParsedForecast(
            current = current,
            todayHighC = dailyParsed.items.firstOrNull()?.maxTempC,
            todayLowC = dailyParsed.items.firstOrNull()?.minTempC,
            sunriseLabel = dailyParsed.sunriseLabel,
            sunsetLabel = dailyParsed.sunsetLabel,
            hourly = hourlyItems,
            daily = dailyParsed.items,
        )
    }

    private fun parseHourly(json: String, currentTimeIso: String?): List<HourlyForecastItem> {
        val block = hourlyBlockRegex.find(json)?.groupValues?.getOrNull(1) ?: return emptyList()
        val times = extractStringArray(block, "time")
        val temps = extractDoubleArray(block, "temperature_2m")
        val codes = extractIntArray(block, "weather_code")
        val isDays = extractIntArray(block, "is_day")

        val count = minOf(times.size, temps.size, codes.size)
        if (count == 0) return emptyList()

        val currentPrefix = currentTimeIso?.take(13)
        val startIdx = if (currentPrefix != null) {
            times.indexOfFirst { it.startsWith(currentPrefix) }.takeIf { it >= 0 } ?: 0
        } else {
            0
        }

        val result = mutableListOf<HourlyForecastItem>()
        val endIdx = minOf(count, startIdx + 12)
        for (i in startIdx until endIdx) {
            val isDayFlag = if (i < isDays.size) isDays[i] == 1 else true
            val hourLabel = if (i == startIdx && currentPrefix != null) {
                "Now"
            } else {
                formatIsoHour(times[i])
            }
            result += HourlyForecastItem(
                hourLabel = hourLabel,
                temperatureC = temps[i],
                condition = WmoWeatherMapper.fromWmoCode(codes[i], isDayFlag),
                isDay = isDayFlag,
            )
        }
        return result
    }

    private data class DailyParsedResult(
        val items: List<DailyForecastItem>,
        val sunriseLabel: String?,
        val sunsetLabel: String?,
    )

    private fun parseDaily(json: String): DailyParsedResult {
        val block = dailyBlockRegex.find(json)?.groupValues?.getOrNull(1)
            ?: return DailyParsedResult(emptyList(), null, null)

        val dates = extractStringArray(block, "time")
        val codes = extractIntArray(block, "weather_code")
        val maxTemps = extractDoubleArray(block, "temperature_2m_max")
        val minTemps = extractDoubleArray(block, "temperature_2m_min")
        val sunrises = extractStringArray(block, "sunrise")
        val sunsets = extractStringArray(block, "sunset")

        val count = minOf(dates.size, codes.size, maxTemps.size, minTemps.size)
        val items = mutableListOf<DailyForecastItem>()
        for (i in 0 until minOf(count, 5)) {
            items += DailyForecastItem(
                dayLabel = if (i == 0) "Today" else formatIsoDay(dates[i]),
                condition = WmoWeatherMapper.fromWmoCode(codes[i], isDay = true),
                maxTempC = maxTemps[i],
                minTempC = minTemps[i],
            )
        }

        return DailyParsedResult(
            items = items,
            sunriseLabel = sunrises.firstOrNull()?.let(::formatIsoClockTime),
            sunsetLabel = sunsets.firstOrNull()?.let(::formatIsoClockTime),
        )
    }

    private fun extractArrayContent(block: String, key: String): String? {
        val regex = Regex("\"$key\"\\s*:\\s*\\[([^\\]]*)\\]")
        return regex.find(block)?.groupValues?.getOrNull(1)
    }

    private fun extractStringArray(block: String, key: String): List<String> {
        val raw = extractArrayContent(block, key) ?: return emptyList()
        return Regex("\"([^\"]+)\"").findAll(raw).map { it.groupValues[1] }.toList()
    }

    private fun extractDoubleArray(block: String, key: String): List<Double> {
        val raw = extractArrayContent(block, key) ?: return emptyList()
        return raw.split(',').mapNotNull { it.trim().toDoubleOrNull() }
    }

    private fun extractIntArray(block: String, key: String): List<Int> {
        val raw = extractArrayContent(block, key) ?: return emptyList()
        return raw.split(',').mapNotNull { it.trim().toIntOrNull() }
    }

    internal fun formatIsoHour(iso: String): String {
        val hour = iso.substringAfter('T', "").take(2).toIntOrNull() ?: return iso
        return when {
            hour == 0 -> "12a"
            hour < 12 -> "${hour}a"
            hour == 12 -> "12p"
            else -> "${hour - 12}p"
        }
    }

    private fun formatIsoClockTime(iso: String): String {
        val timePart = iso.substringAfter('T', "")
        val hour = timePart.take(2).toIntOrNull() ?: return timePart
        val minute = timePart.drop(3).take(2).padStart(2, '0')
        val suffix = if (hour < 12) "AM" else "PM"
        val h12 = when {
            hour == 0 -> 12
            hour > 12 -> hour - 12
            else -> hour
        }
        return "$h12:$minute $suffix"
    }

    private fun formatIsoDay(isoDate: String): String {
        return runCatching {
            val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val date = parser.parse(isoDate) ?: return isoDate
            SimpleDateFormat("EEE", Locale.US).format(date)
        }.getOrDefault(isoDate)
    }
}

/**
 * Hybrid Weather Repository:
 * - For US locations, queries official NOAA National Weather Service (`api.weather.gov`)
 *   for hyper-local 2.5km grid current conditions, hourly outlook, and City/State name
 *   (matching Pixel/Google Weather accuracy) combined with Open-Meteo for 5-day High/Low,
 *   feels-like, and sunrise/sunset.
 * - Globally (and as fallback), uses Open-Meteo with trace precipitation/snowfall sanity
 *   checks so false-positive snow/drizzle never overrides real skies.
 */
class WeatherRepository(
    private val context: Context,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager

    private val _weatherState = MutableStateFlow(
        WeatherState(
            condition = defaultConditionForClock(),
            isDay = isCurrentlyDaytime(),
            hasLocationPermission = hasLocationPermission(),
        )
    )
    val weatherState: StateFlow<WeatherState> = _weatherState.asStateFlow()

    fun hasLocationPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
    }

    suspend fun refreshWeather(force: Boolean = false) {
        val hasPerm = hasLocationPermission()
        val current = _weatherState.value
        val now = System.currentTimeMillis()
        val isFresh = current.lastUpdatedMillis > 0L && (now - current.lastUpdatedMillis) < REFRESH_INTERVAL_MS

        if (!hasPerm) {
            _weatherState.value = current.copy(
                hasLocationPermission = false,
                isLoading = false,
                isDay = isCurrentlyDaytime(),
                condition = if (current.lastUpdatedMillis == 0L) defaultConditionForClock() else current.condition,
            )
            return
        }

        if (!force && isFresh && current.dailyForecast.isNotEmpty()) {
            if (!current.hasLocationPermission) {
                _weatherState.value = current.copy(hasLocationPermission = true)
            }
            return
        }

        _weatherState.value = current.copy(hasLocationPermission = true, isLoading = true)

        val merged = withContext(ioDispatcher) {
            val location = getBestCoarseLocation(preferFresh = force) ?: return@withContext null
            fetchHybridWeather(location.latitude, location.longitude)
        }

        if (merged != null) {
            _weatherState.value = merged
        } else {
            _weatherState.value = _weatherState.value.copy(
                hasLocationPermission = true,
                isLoading = false,
            )
        }
    }

    private suspend fun fetchHybridWeather(latitude: Double, longitude: Double): WeatherState? =
        coroutineScope {
            val openMeteoDeferred = async { fetchOpenMeteo(latitude, longitude) }
            val nwsDeferred = if (isWithinUsNwsCoverage(latitude, longitude)) {
                async { fetchNwsWeather(latitude, longitude) }
            } else {
                null
            }

            val openMeteo = openMeteoDeferred.await()
            val nws = nwsDeferred?.await()
            if (openMeteo == null && nws == null) return@coroutineScope null

            val nwsNow = nws?.periods?.firstOrNull()
            val omCur = openMeteo?.current

            val condition = nwsNow?.condition
                ?: omCur?.resolveCondition()
                ?: defaultConditionForClock()
            val tempC = nwsNow?.temperatureC ?: omCur?.temperatureC
            val isDay = nwsNow?.isDay ?: omCur?.isDay ?: isCurrentlyDaytime()
            val humidity = nwsNow?.humidityPercent ?: omCur?.humidityPercent
            val windKmh = nwsNow?.windSpeedKmh ?: omCur?.windSpeedKmh ?: 8.0

            val hourlyList = if (nws != null && nws.periods.isNotEmpty()) {
                nws.periods.mapIndexed { idx, period ->
                    HourlyForecastItem(
                        hourLabel = if (idx == 0) "Now" else OpenMeteoParser.formatIsoHour(period.startTimeIso),
                        temperatureC = period.temperatureC,
                        condition = period.condition,
                        isDay = period.isDay,
                    )
                }
            } else {
                openMeteo?.hourly.orEmpty()
            }

            WeatherState(
                condition = condition,
                locationName = nws?.locationName,
                temperatureC = tempC,
                apparentTempC = omCur?.apparentTempC,
                humidityPercent = humidity,
                isDay = isDay,
                windSpeedKmh = windKmh,
                todayHighC = openMeteo?.todayHighC,
                todayLowC = openMeteo?.todayLowC,
                sunriseLabel = openMeteo?.sunriseLabel,
                sunsetLabel = openMeteo?.sunsetLabel,
                hourlyForecast = hourlyList,
                dailyForecast = openMeteo?.daily.orEmpty(),
                lastUpdatedMillis = System.currentTimeMillis(),
                hasLocationPermission = true,
                isLoading = false,
            )
        }

    private fun isWithinUsNwsCoverage(lat: Double, lon: Double): Boolean =
        lat in 18.0..72.0 && lon in -180.0..-64.0

    private data class NwsBundle(
        val locationName: String?,
        val periods: List<NwsWeatherParser.NwsHourlyPeriod>,
    )

    private fun fetchNwsWeather(latitude: Double, longitude: Double): NwsBundle? {
        val pointsUrl = String.format(
            Locale.US,
            "https://api.weather.gov/points/%.4f,%.4f",
            latitude,
            longitude,
        )
        val pointsJson = httpGet(pointsUrl, userAgent = NWS_USER_AGENT) ?: return null
        val pointInfo = NwsWeatherParser.parsePoints(pointsJson) ?: return null
        val hourlyJson = httpGet(pointInfo.forecastHourlyUrl, userAgent = NWS_USER_AGENT) ?: return null
        val periods = NwsWeatherParser.parseHourlyPeriods(hourlyJson, maxPeriods = 12)
        if (periods.isEmpty()) return null
        return NwsBundle(locationName = pointInfo.locationName, periods = periods)
    }

    @SuppressLint("MissingPermission")
    private suspend fun getBestCoarseLocation(preferFresh: Boolean): Location? {
        val lm = locationManager ?: return null
        if (!hasLocationPermission()) return null

        val providers = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                lm.allProviders.contains(LocationManager.FUSED_PROVIDER)
            ) {
                add(LocationManager.FUSED_PROVIDER)
            }
            add(LocationManager.NETWORK_PROVIDER)
            add(LocationManager.PASSIVE_PROVIDER)
            add(LocationManager.GPS_PROVIDER)
        }

        var bestCached: Location? = null
        for (provider in providers) {
            val loc = runCatching { lm.getLastKnownLocation(provider) }.getOrNull() ?: continue
            if (bestCached == null || loc.time > bestCached.time) {
                bestCached = loc
            }
        }

        val now = System.currentTimeMillis()
        val cachedAgeMs = bestCached?.let { now - it.time } ?: Long.MAX_VALUE
        if (bestCached != null && !preferFresh && cachedAgeMs < MAX_CACHED_LOCATION_AGE_MS) {
            return bestCached
        }

        // Request a fresh fused/network coarse fix on Android 11+ when forced or cache is stale
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val provider = when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    lm.allProviders.contains(LocationManager.FUSED_PROVIDER) -> LocationManager.FUSED_PROVIDER
                lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER) -> LocationManager.NETWORK_PROVIDER
                else -> null
            }
            if (provider != null) {
                val fresh = withTimeoutOrNull(5_000L) {
                    suspendCancellableCoroutine { cont ->
                        runCatching {
                            lm.getCurrentLocation(provider, null, context.mainExecutor) { loc ->
                                if (cont.isActive) cont.resume(loc)
                            }
                        }.onFailure {
                            if (cont.isActive) cont.resume(null)
                        }
                    }
                }
                if (fresh != null) return fresh
            }
        }

        return bestCached
    }

    private fun fetchOpenMeteo(latitude: Double, longitude: Double): OpenMeteoParser.ParsedForecast? {
        val urlStr = String.format(
            Locale.US,
            "https://api.open-meteo.com/v1/forecast?latitude=%.4f&longitude=%.4f" +
                "&current=temperature_2m,relative_humidity_2m,apparent_temperature,weather_code,is_day,wind_speed_10m,precipitation,rain,snowfall,cloud_cover" +
                "&hourly=temperature_2m,weather_code,is_day" +
                "&daily=weather_code,temperature_2m_max,temperature_2m_min,sunrise,sunset" +
                "&forecast_days=5&timezone=auto",
            latitude,
            longitude,
        )
        val body = httpGet(urlStr) ?: return null
        return OpenMeteoParser.parseForecast(body)
    }

    private fun httpGet(urlStr: String, userAgent: String? = null): String? {
        return runCatching {
            val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8_000
                readTimeout = 8_000
                requestMethod = "GET"
                setRequestProperty("Accept", "application/geo+json, application/json")
                if (userAgent != null) {
                    setRequestProperty("User-Agent", userAgent)
                }
            }
            try {
                if (conn.responseCode in 200..299) {
                    conn.inputStream.bufferedReader().use { it.readText() }
                } else {
                    null
                }
            } finally {
                conn.disconnect()
            }
        }.getOrNull()
    }

    private fun isCurrentlyDaytime(): Boolean {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        return hour in 6..18
    }

    private fun defaultConditionForClock(): WeatherCondition {
        return if (isCurrentlyDaytime()) WeatherCondition.PARTLY_CLOUDY else WeatherCondition.CLEAR_NIGHT
    }

    companion object {
        private const val REFRESH_INTERVAL_MS = 15 * 60 * 1000L
        private const val MAX_CACHED_LOCATION_AGE_MS = 20 * 60 * 1000L
        private const val NWS_USER_AGENT = "ZenithLauncher/2.0 (Android)"
    }
}
