package com.gray.meteocheck.data

import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

data class Coordinate(
    val latitude: Double,
    val longitude: Double
)

data class SavedLocation(
    val id: String,
    val name: String,
    val latitude: Double,
    val longitude: Double
)

data class WeatherReading(
    val time: String,
    val temperatureC: Double? = null,
    val windSpeedMs: Double? = null,
    val windGustMs: Double? = null,
    val windDirectionDeg: Double? = null,
    val pressureHpa: Double? = null,
    val visibilityMeters: Double? = null,
    val cloudCoverPercent: Double? = null,
    val waveHeightMeters: Double? = null,
    val currentSpeedKnots: Double? = null
)

data class ForecastPoint(
    val timeLabel: String,
    val reading: WeatherReading
)

data class WeatherSnapshot(
    val requestedLatitude: Double,
    val requestedLongitude: Double,
    val fetchedAtMillis: Long,
    val timeZone: String,
    val current: WeatherReading,
    val forecast: List<ForecastPoint>,
    val hasMarineData: Boolean,
    val rawWeatherJson: String,
    val rawMarineJson: String
)

data class WeatherCache(
    val latitude: Double,
    val longitude: Double,
    val savedAtMillis: Long,
    val weatherJson: String,
    val marineJson: String
)

object WeatherFormatter {
    private const val HPA_PER_MMHG = 1.33322387415
    private const val METERS_PER_CABLE = 185.2

    private val compassPoints = listOf(
        "Пн.", "Пн. Сх.", "Сх.", "Пд. Сх.",
        "Пд.", "Пд. Зх.", "Зх.", "Пн. Зх."
    )

    fun pressureMmHg(pressureHpa: Double?): Double? =
        pressureHpa?.div(HPA_PER_MMHG)

    fun visibilityCables(visibilityMeters: Double?): Int? =
        visibilityMeters
            ?.takeIf { it.isFinite() && it >= 0.0 }
            ?.div(METERS_PER_CABLE)
            ?.roundToInt()

    fun cloudOctas(cloudCoverPercent: Double?): Int? =
        cloudCoverPercent?.let {
            (it.coerceIn(0.0, 100.0) / 12.5).roundToInt().coerceIn(0, 8)
        }

    fun directionName(degrees: Double?): String {
        if (degrees == null || !degrees.isFinite()) return "—"
        val normalized = ((degrees % 360.0) + 360.0) % 360.0
        val index = ((normalized + 22.5) / 45.0).toInt() % 8
        return compassPoints[index]
    }

    fun windLabel(reading: WeatherReading): String {
        val direction = directionName(reading.windDirectionDeg)
        val speed = reading.windSpeedMs?.roundToInt()?.toString() ?: "—"
        val gust = reading.windGustMs?.roundToInt()?.toString() ?: "—"
        return "$direction $speed м/с до $gust м/с"
    }

    // Douglas sea-state scale is derived from significant wave height.
    fun douglasScale(waveHeightMeters: Double?): Int? {
        val height = waveHeightMeters ?: return null
        if (!height.isFinite() || height < 0.0) return null
        return when {
            height == 0.0 -> 0
            height <= 0.1 -> 1
            height <= 0.5 -> 2
            height <= 1.25 -> 3
            height <= 2.5 -> 4
            height <= 4.0 -> 5
            height <= 6.0 -> 6
            height <= 9.0 -> 7
            height <= 14.0 -> 8
            else -> 9
        }
    }

    fun windReportLabel(reading: WeatherReading): String {
        val direction = directionName(reading.windDirectionDeg)
        val speed = integer(reading.windSpeedMs)
        val gust = integer(reading.windGustMs)
        return "$direction $speed м/с з поривами до $gust м/с"
    }

    fun weatherReport(reading: WeatherReading, hasMarineData: Boolean): String {
        val timestamp = parseDateTime(reading.time)
            ?.format(DateTimeFormatter.ofPattern("HH:mm dd.MM.yyyy"))
            ?: reading.time

        return buildString {
            appendLine("Стан погодних умов на $timestamp")
            appendLine()
            appendLine("Температура повітря: " + (reading.temperatureC?.let { integer(it) + " °C" } ?: "—"))
            if (hasMarineData) {
                appendLine("Стан води: " + (douglasScale(reading.waveHeightMeters)?.let { pointsLabel(it) } ?: "—"))
            }
            appendLine("Вітер: " + windReportLabel(reading))
            appendLine("Тиск: " + (pressureMmHg(reading.pressureHpa)?.let { integer(it) + " мм рт. ст." } ?: "—"))
            appendLine("Видимість: " + (visibilityCables(reading.visibilityMeters)?.let { "$it каб." } ?: "—"))
            append("Хмарність: " + (cloudOctas(reading.cloudCoverPercent)?.let { pointsLabel(it) } ?: "—"))
        }
    }

    fun pointsLabel(value: Int): String {
        val remainder100 = value % 100
        val noun = when {
            remainder100 in 11..14 -> "балів"
            value % 10 == 1 -> "бал"
            value % 10 in 2..4 -> "бали"
            else -> "балів"
        }
        return "$value $noun"
    }

    fun number(value: Double?, decimals: Int = 1): String {
        if (value == null || !value.isFinite()) return "—"
        return String.format(Locale("uk", "UA"), "%.${decimals}f", value)
    }

    fun integer(value: Double?): String =
        value?.takeIf { it.isFinite() }?.roundToInt()?.toString() ?: "—"

    fun dateTime(value: String): String {
        val parsed = parseDateTime(value) ?: return value
        return parsed.format(DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm"))
    }

    fun parseDateTime(value: String): LocalDateTime? {
        return runCatching { OffsetDateTime.parse(value).toLocalDateTime() }.getOrNull()
            ?: runCatching { LocalDateTime.parse(value.take(16)) }.getOrNull()
    }
}
