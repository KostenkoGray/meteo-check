package com.gray.meteocheck.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DanubeRiverRepositoryTest {
    @Test
    fun parsesLatestGaugeLevelAndWaterTemperature() {
        val station = RiverStation.all.first()
        val stationJson = """
            {
              "slug": "reni",
              "ldc_cm": 68,
              "hdc_cm": 524,
              "water_temperature_c": {
                "value": 11.4,
                "observed_at": "2026-11-29T08:00:00Z",
                "source": "hydro"
              },
              "reading_state": {
                "status": "fresh",
                "last_reading": "2026-11-29T08:00:00Z",
                "age_hours": 2,
                "threshold_hours": 48
              },
              "quality": {
                "source": "hydro",
                "source_name": "Ukrhydromet",
                "status": "fresh",
                "age_hours": 2,
                "threshold_hours": 48,
                "datum": "national"
              },
              "_attribution": {
                "source": "DanubeAlert",
                "url": "https://danubealert.arcm.ro/en/history/reni"
              }
            }
        """.trimIndent()
        val observationsJson = """
            {
              "station": "reni",
              "interval": "raw",
              "source": "hydro",
              "data": [
                {"observed_at": "2026-11-28T08:00:00Z", "level_cm": 49},
                {"observed_at": "2026-11-29T08:00:00Z", "level_cm": 55}
              ]
            }
        """.trimIndent()

        val result = DanubeRiverRepository().parse(
            station = station,
            stationJson = stationJson,
            observationsJson = observationsJson,
            fetchedAtMillis = 123L
        )

        assertEquals(55.0, result.waterLevelCm!!, 0.001)
        assertEquals("2026-11-29T08:00:00Z", result.levelObservedAt)
        assertEquals(11.4, result.waterTemperatureC!!, 0.001)
        assertEquals("2026-11-29T08:00:00Z", result.temperatureObservedAt)
        assertEquals(68.0, result.lowNavigationLevelCm!!, 0.001)
        assertEquals(524.0, result.highNavigationLevelCm!!, 0.001)
        assertEquals("fresh", result.readingStatus)
        assertEquals(2, result.readingAgeHours)
        assertEquals("Ukrhydromet", result.sourceName)
        assertEquals("https://danubealert.arcm.ro/en/history/reni", result.attributionUrl)
    }

    @Test
    fun leavesUnavailableMeasurementsNull() {
        val result = DanubeRiverRepository().parse(
            station = RiverStation.all[2],
            stationJson = """{"slug":"kiliya","water_temperature_c":null}""",
            observationsJson = """{"station":"kiliia","data":[]}""",
            fetchedAtMillis = 123L
        )

        assertNull(result.waterLevelCm)
        assertNull(result.levelObservedAt)
        assertNull(result.waterTemperatureC)
        assertNull(result.lowNavigationLevelCm)
        assertNull(result.highNavigationLevelCm)
    }
}
