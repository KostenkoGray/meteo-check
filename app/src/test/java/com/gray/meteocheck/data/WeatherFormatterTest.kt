package com.gray.meteocheck.data

import org.junit.Assert.assertEquals
import org.junit.Test

class WeatherFormatterTest {
    @Test fun convertsPressureToMillimetersOfMercury() {
        assertEquals(760.0, WeatherFormatter.pressureMmHg(1013.25)!!, 0.1)
    }

    @Test fun convertsVisibilityToCables() {
        assertEquals(1.0, WeatherFormatter.visibilityCables(185.2)!!, 0.001)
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

    @Test fun mapsDouglasScale() {
        assertEquals(0, WeatherFormatter.douglasScale(0.0))
        assertEquals(3, WeatherFormatter.douglasScale(1.0))
        assertEquals(9, WeatherFormatter.douglasScale(15.0))
    }
}
