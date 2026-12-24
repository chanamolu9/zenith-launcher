package com.zenith.launcher.data

import com.zenith.launcher.model.WeatherCondition
import com.zenith.launcher.model.WeatherState
import com.zenith.launcher.model.WmoWeatherMapper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class WeatherMappingAndParserTest {

    @Test
    fun mapsWmoCodesToExpectedConditions() {
        assertEquals(WeatherCondition.CLEAR_DAY, WmoWeatherMapper.fromWmoCode(0, isDay = true))
        assertEquals(WeatherCondition.CLEAR_NIGHT, WmoWeatherMapper.fromWmoCode(0, isDay = false))
        assertEquals(WeatherCondition.PARTLY_CLOUDY, WmoWeatherMapper.fromWmoCode(2, isDay = true))
        assertEquals(WeatherCondition.CLOUDY, WmoWeatherMapper.fromWmoCode(3, isDay = true))
        assertEquals(WeatherCondition.FOG, WmoWeatherMapper.fromWmoCode(45, isDay = true))
        assertEquals(WeatherCondition.RAIN, WmoWeatherMapper.fromWmoCode(63, isDay = true))
        assertEquals(WeatherCondition.SNOW, WmoWeatherMapper.fromWmoCode(75, isDay = false))
        assertEquals(WeatherCondition.THUNDERSTORM, WmoWeatherMapper.fromWmoCode(95, isDay = false))
    }

    @Test
    fun parsesOpenMeteoCurrentJsonCleanly() {
        val sampleJson = """
            {
              "latitude": 37.77,
              "longitude": -122.42,
              "current": {
                "time": "2026-12-24T18:00",
                "interval": 900,
                "temperature_2m": 12.4,
                "weather_code": 61,
                "is_day": 1,
                "wind_speed_10m": 14.2
              }
            }
        """.trimIndent()

        val parsed = OpenMeteoParser.parseCurrent(sampleJson)
        assertNotNull(parsed)
        assertEquals(12.4, parsed!!.temperatureC, 0.001)
        assertEquals(61, parsed.weatherCode)
        assertEquals(true, parsed.isDay)
        assertEquals(14.2, parsed.windSpeedKmh, 0.001)
    }

    @Test
    fun returnsNullOnMalformedJsonAndFormatsTemperatures() {
        assertNull(OpenMeteoParser.parseCurrent("{}"))
        val state = WeatherState(temperatureC = 0.0)
        assertEquals("32°", state.formattedTemperature(useFahrenheit = true))
        assertEquals("0°", state.formattedTemperature(useFahrenheit = false))
    }

    @Test
    fun suppressesFalsePositiveSnowAndTraceDrizzleInOpenMeteo() {
        val falseSnowJson = """
            {
              "current": {
                "temperature_2m": 2.2,
                "weather_code": 71,
                "is_day": 1,
                "wind_speed_10m": 15.0,
                "precipitation": 0.0,
                "rain": 0.0,
                "snowfall": 0.0,
                "cloud_cover": 100
              }
            }
        """.trimIndent()
        val parsedSnow = OpenMeteoParser.parseCurrent(falseSnowJson)!!
        assertEquals(WeatherCondition.CLOUDY, parsedSnow.resolveCondition())

        val traceDrizzleJson = """
            {
              "current": {
                "temperature_2m": 3.5,
                "weather_code": 51,
                "is_day": 1,
                "wind_speed_10m": 19.5,
                "precipitation": 0.10,
                "rain": 0.10,
                "snowfall": 0.0,
                "cloud_cover": 100
              }
            }
        """.trimIndent()
        val parsedDrizzle = OpenMeteoParser.parseCurrent(traceDrizzleJson)!!
        assertEquals(WeatherCondition.CLOUDY, parsedDrizzle.resolveCondition())
    }

    @Test
    fun parsesNwsPointsAndHourlyCloudyForecast() {
        val pointsJson = """
            {
              "properties": {
                "forecastHourly": "https://api.weather.gov/gridpoints/FFC/58,108/forecast/hourly",
                "relativeLocation": {
                  "properties": {
                    "city": "Cumming",
                    "state": "GA"
                  }
                }
              }
            }
        """.trimIndent()

        val pt = NwsWeatherParser.parsePoints(pointsJson)
        assertNotNull(pt)
        assertEquals("Cumming, GA", pt!!.locationName)
        assertEquals("https://api.weather.gov/gridpoints/FFC/58,108/forecast/hourly", pt.forecastHourlyUrl)

        val hourlyJson = """
            {
              "properties": {
                "periods": [
                  {
                    "startTime": "2026-12-24T14:00:00-05:00",
                    "isDaytime": true,
                    "temperature": 40,
                    "temperatureUnit": "F",
                    "relativeHumidity": { "value": 64 },
                    "windSpeed": "15 mph",
                    "shortForecast": "Cloudy"
                  },
                  {
                    "startTime": "2026-12-24T15:00:00-05:00",
                    "isDaytime": true,
                    "temperature": 39,
                    "temperatureUnit": "F",
                    "relativeHumidity": { "value": 63 },
                    "windSpeed": "10 to 15 mph",
                    "shortForecast": "Slight Chance Light Rain"
                  }
                ]
              }
            }
        """.trimIndent()

        val periods = NwsWeatherParser.parseHourlyPeriods(hourlyJson)
        assertEquals(2, periods.size)
        assertEquals(WeatherCondition.CLOUDY, periods[0].condition)
        assertEquals(4.44, periods[0].temperatureC, 0.05)
        assertEquals(64, periods[0].humidityPercent)
        // Slight Chance should remain Cloudy, not false heavy rain
        assertEquals(WeatherCondition.CLOUDY, periods[1].condition)
    }
}
