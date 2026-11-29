package com.gray.meteocheck.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.time.Duration
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.TimeUnit
import kotlin.math.abs

class OpenMeteoRepository {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .callTimeout(25, TimeUnit.SECONDS)
        .build()

    suspend fun fetch(latitude: Double, longitude: Double): WeatherSnapshot = coroutineScope {
        val weatherRequest = async { requestJson(weatherUrl(latitude, longitude)) }
        val marineRequest = async {
            runCatching { requestJson(marineUrl(latitude, longitude)) }.getOrDefault("{}")
        }
        val weatherJson = weatherRequest.await()
        val marineJson = marineRequest.await()
        parse(weatherJson, marineJson, latitude, longitude, System.currentTimeMillis())
    }

    fun parse(
        weatherJson: String,
        marineJson: String,
        latitude: Double,
        longitude: Double,
        fetchedAtMillis: Long
    ): WeatherSnapshot {
        val weather = JSONObject(weatherJson)
        val marine = runCatching { JSONObject(marineJson) }.getOrDefault(JSONObject())
        val currentWeather = weather.optJSONObject("current") ?: JSONObject()
        val currentMarine = marine.optJSONObject("current") ?: JSONObject()
        val hourlyWeather = weather.optJSONObject("hourly") ?: JSONObject()
        val hourlyMarine = marine.optJSONObject("hourly") ?: JSONObject()

        val currentTime = currentWeather.optString("time").ifBlank {
            LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME)
        }
        val target = WeatherFormatter.parseDateTime(currentTime) ?: LocalDateTime.now()
        val weatherIndex = nearestIndex(hourlyWeather.optJSONArray("time"), target)
        val marineIndex = nearestIndex(hourlyMarine.optJSONArray("time"), target)

        val seaLat = marine.optDouble("latitude", Double.NaN)
        val seaLon = marine.optDouble("longitude", Double.NaN)
        val seaDistance = if (seaLat.isFinite() && seaLon.isFinite()) {
            distanceKm(latitude, longitude, seaLat, seaLon)
        } else Double.POSITIVE_INFINITY

        val marineHasValues = hasValue(currentMarine, "wave_height") ||
            hasValue(currentMarine, "ocean_current_velocity") ||
            hasArrayValue(hourlyMarine, "wave_height") ||
            hasArrayValue(hourlyMarine, "ocean_current_velocity")
        // The Marine API was explicitly asked for a sea grid cell. Do not compare it
        // with the separate land forecast cell: that comparison hides valid sea data
        // whenever the land cell happens to be closer (common near coastlines).
        // Keep a generous distance guard for inland locations with only a remote sea cell.
        val hasMarine = marineHasValues &&
            (!seaDistance.isFinite() || seaDistance <= 30.0)

        fun currentValue(key: String): Double? =
            currentWeather.value(key) ?: hourlyWeather.valueAt(key, weatherIndex)

        val current = WeatherReading(
            time = currentTime,
            temperatureC = currentValue("temperature_2m"),
            windSpeedMs = currentValue("wind_speed_10m"),
            windGustMs = currentValue("wind_gusts_10m"),
            windDirectionDeg = currentValue("wind_direction_10m"),
            pressureHpa = currentValue("pressure_msl"),
            visibilityMeters = hourlyWeather.valueAt("visibility", weatherIndex),
            cloudCoverPercent = currentValue("cloud_cover"),
            waveHeightMeters = if (hasMarine) {
                currentMarine.value("wave_height") ?: hourlyMarine.valueAt("wave_height", marineIndex)
            } else null,
            currentSpeedKnots = if (hasMarine) {
                currentMarine.value("ocean_current_velocity")
                    ?: hourlyMarine.valueAt("ocean_current_velocity", marineIndex)
            } else null
        )

        val forecast = (1..6).mapNotNull { step ->
            val future = target.plusHours(step * 4L)
            val wi = nearestIndex(hourlyWeather.optJSONArray("time"), future)
            if (wi < 0) return@mapNotNull null
            val mi = nearestIndex(hourlyMarine.optJSONArray("time"), future)
            val stamp = hourlyWeather.optJSONArray("time")?.optString(wi).orEmpty()
            val reading = WeatherReading(
                time = stamp,
                temperatureC = hourlyWeather.valueAt("temperature_2m", wi),
                windSpeedMs = hourlyWeather.valueAt("wind_speed_10m", wi),
                windGustMs = hourlyWeather.valueAt("wind_gusts_10m", wi),
                windDirectionDeg = hourlyWeather.valueAt("wind_direction_10m", wi),
                pressureHpa = hourlyWeather.valueAt("pressure_msl", wi),
                visibilityMeters = hourlyWeather.valueAt("visibility", wi),
                cloudCoverPercent = hourlyWeather.valueAt("cloud_cover", wi),
                waveHeightMeters = if (hasMarine && mi >= 0) hourlyMarine.valueAt("wave_height", mi) else null,
                currentSpeedKnots = if (hasMarine && mi >= 0) {
                    hourlyMarine.valueAt("ocean_current_velocity", mi)
                } else null
            )
            ForecastPoint(
                timeLabel = future.format(DateTimeFormatter.ofPattern("dd.MM HH:mm")),
                reading = reading
            )
        }

        return WeatherSnapshot(
            requestedLatitude = latitude,
            requestedLongitude = longitude,
            fetchedAtMillis = fetchedAtMillis,
            timeZone = weather.optString("timezone", "локальний час точки"),
            current = current,
            forecast = forecast,
            hasMarineData = hasMarine,
            rawWeatherJson = weatherJson,
            rawMarineJson = marineJson
        )
    }

    private suspend fun requestJson(url: String): String = withContext(Dispatchers.IO) {
        val request = Request.Builder().url(url).header("Accept", "application/json").build()
        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val reason = runCatching { JSONObject(body).optString("reason") }.getOrNull()
                throw IOException(reason?.takeIf { it.isNotBlank() } ?: "HTTP " + response.code)
            }
            if (body.isBlank()) throw IOException("Порожня відповідь сервера")
            body
        }
    }

    private fun weatherUrl(lat: Double, lon: Double): String =
        "https://api.open-meteo.com/v1/forecast?latitude=" + lat +
            "&longitude=" + lon +
            "&current=temperature_2m,wind_speed_10m,wind_gusts_10m,wind_direction_10m,pressure_msl,cloud_cover" +
            "&hourly=temperature_2m,wind_speed_10m,wind_gusts_10m,wind_direction_10m,pressure_msl,visibility,cloud_cover" +
            "&forecast_hours=30&timezone=auto&wind_speed_unit=ms&cell_selection=land"

    private fun marineUrl(lat: Double, lon: Double): String =
        "https://marine-api.open-meteo.com/v1/marine?latitude=" + lat +
            "&longitude=" + lon +
            "&current=wave_height,ocean_current_velocity" +
            "&hourly=wave_height,ocean_current_velocity" +
            "&forecast_hours=30&timezone=auto&wind_speed_unit=kn&cell_selection=sea"

    private fun nearestIndex(times: JSONArray?, target: LocalDateTime): Int {
        if (times == null || times.length() == 0) return -1
        var bestIndex = -1
        var bestDifference = Long.MAX_VALUE
        for (index in 0 until times.length()) {
            val time = WeatherFormatter.parseDateTime(times.optString(index)) ?: continue
            val difference = abs(Duration.between(target, time).toMinutes())
            if (difference < bestDifference) {
                bestIndex = index
                bestDifference = difference
            }
        }
        return bestIndex.takeIf { bestDifference <= 90L } ?: -1
    }

    private fun hasValue(json: JSONObject, key: String): Boolean = json.value(key) != null

    private fun hasArrayValue(json: JSONObject, key: String): Boolean {
        val array = json.optJSONArray(key) ?: return false
        return (0 until array.length()).any { !array.isNull(it) }
    }

    private fun distanceKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val sinLat = kotlin.math.sin(dLat / 2.0)
        val sinLon = kotlin.math.sin(dLon / 2.0)
        val a = sinLat * sinLat + kotlin.math.cos(Math.toRadians(lat1)) *
            kotlin.math.cos(Math.toRadians(lat2)) * sinLon * sinLon
        return 12742.0 * kotlin.math.asin(kotlin.math.sqrt(a.coerceIn(0.0, 1.0)))
    }

    private fun JSONObject.value(key: String): Double? {
        if (!has(key) || isNull(key)) return null
        return optDouble(key, Double.NaN).takeIf { it.isFinite() }
    }

    private fun JSONObject.valueAt(key: String, index: Int): Double? {
        if (index < 0) return null
        val array = optJSONArray(key) ?: return null
        if (index >= array.length() || array.isNull(index)) return null
        return array.optDouble(index, Double.NaN).takeIf { it.isFinite() }
    }
}
