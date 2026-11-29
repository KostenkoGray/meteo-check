package com.gray.meteocheck.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WeatherFormatterTest {
    @Test fun convertsPressureToMillimetersOfMercury() {
        assertEquals(760.0, WeatherFormatter.pressureMmHg(1013.25)!!, 0.1)
    }

    @Test fun convertsVisibilityToWholeCables() {
        assertEquals(30, WeatherFormatter.visibilityCables(5556.0))
        assertEquals(20, WeatherFormatter.visibilityCables(3704.0))
        assertEquals(1, WeatherFormatter.visibilityCables(185.2))
    }

    @Test fun convertsCloudCoverToOctas() {
        assertEquals(8, WeatherFormatter.cloudOctas(100.0))
        assertEquals(0, WeatherFormatter.cloudOctas(0.0))
        assertEquals(4, WeatherFormatter.cloudOctas(50.0))
    }

    @Test fun formatsCombinedWindLine() {
        val value = WeatherReading(
            time = "",
            windSpeedMs = 6.0,
            windGustMs = 8.0,
            windDirectionDeg = 45.0
        )
        assertEquals("Пн. Сх. 6 м/с до 8 м/с", WeatherFormatter.windLabel(value))
    }

    @Test fun keepsMarineDataWhenLandGridCellIsCloser() {
        val weatherJson = """
            {
              "latitude": 46.0,
              "longitude": 31.0,
              "timezone": "Europe/Kyiv",
              "current": {"time": "2026-11-29T12:00", "temperature_2m": 12.0},
              "hourly": {
                "time": ["2026-11-29T12:00", "2026-11-29T13:00"],
                "temperature_2m": [12.0, 13.0],
                "visibility": [5556.0, 3704.0]
              }
            }
        """.trimIndent()
        val marineJson = """
            {
              "latitude": 46.0,
              "longitude": 31.01,
              "timezone": "Europe/Kyiv",
              "hourly": {
                "time": ["2026-11-29T12:00", "2026-11-29T13:00"],
                "wave_height": [0.6, 0.7],
                "ocean_current_velocity": [1.2, 1.3]
              }
            }
        """.trimIndent()

        val snapshot = OpenMeteoRepository().parse(
            weatherJson = weatherJson,
            marineJson = marineJson,
            latitude = 46.0,
            longitude = 31.0,
            fetchedAtMillis = 1L
        )

        assertTrue(snapshot.hasMarineData)
        assertEquals(0.6, snapshot.current.waveHeightMeters!!, 0.001)
        assertEquals(1.2, snapshot.current.currentSpeedKnots!!, 0.001)
    }

    @Test fun prefersCurrentMarineValuesOverHourlyFallback() {
        val weatherJson = """
            {
              "latitude": 46.0,
              "longitude": 31.0,
              "timezone": "Europe/Kyiv",
              "current": {"time": "2026-11-29T12:00", "temperature_2m": 12.0},
              "hourly": {
                "time": ["2026-11-29T12:00"],
                "temperature_2m": [12.0],
                "visibility": [5556.0]
              }
            }
        """.trimIndent()
        val marineJson = """
            {
              "latitude": 46.0,
              "longitude": 31.01,
              "timezone": "Europe/Kyiv",
              "current": {
                "time": "2026-11-29T12:00",
                "wave_height": 0.9,
                "ocean_current_velocity": 2.4
              },
              "hourly": {
                "time": ["2026-11-29T12:00"],
                "wave_height": [0.4],
                "ocean_current_velocity": [0.8]
              }
            }
        """.trimIndent()

        val snapshot = OpenMeteoRepository().parse(
            weatherJson = weatherJson,
            marineJson = marineJson,
            latitude = 46.0,
            longitude = 31.0,
            fetchedAtMillis = 1L
        )

        assertTrue(snapshot.hasMarineData)
        assertEquals(0.9, snapshot.current.waveHeightMeters!!, 0.001)
        assertEquals(2.4, snapshot.current.currentSpeedKnots!!, 0.001)
    }

    @Test fun formatsWeatherReportInRequestedLayout() {
        val reading = WeatherReading(
            time = "2026-11-29T16:00",
            temperatureC = -1.0,
            windSpeedMs = 6.0,
            windGustMs = 11.0,
            windDirectionDeg = 45.0,
            pressureHpa = 1037.2,
            visibilityMeters = 5556.0,
            cloudCoverPercent = 100.0,
            waveHeightMeters = 0.4
        )

        assertEquals(
            "Стан погодних умов на 16:00 29.11.2026\\n\\n" +
                "Температура повітря: -1 °C\\n" +
                "Стан води: 2 бали\\n" +
                "Вітер: Пн. Сх. 6 м/с з поривами до 11 м/с\\n" +
                "Тиск: 778 мм рт. ст.\\n" +
                "Видимість: 30 каб.\\n" +
                "Хмарність: 8 балів",
            WeatherFormatter.weatherReport(reading, hasMarineData = true)
        )
    }

    @Test fun mapsDouglasScale() {
        assertEquals(0, WeatherFormatter.douglasScale(0.0))
        assertEquals(3, WeatherFormatter.douglasScale(1.0))
        assertEquals(9, WeatherFormatter.douglasScale(15.0))
    }
}
