package com.gray.meteocheck.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.IOException
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.concurrent.TimeUnit

class DanubeRiverRepository {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .callTimeout(25, TimeUnit.SECONDS)
        .build()

    suspend fun fetch(station: RiverStation): RiverConditions = coroutineScope {
        val stationRequest = async { requestJson("$BASE_URL/stations/${station.slug}") }
        val observationsRequest = async { requestJson(observationsUrl(station)) }

        parse(
            station = station,
            stationJson = stationRequest.await(),
            observationsJson = observationsRequest.await(),
            fetchedAtMillis = System.currentTimeMillis()
        )
    }

    internal fun parse(
        station: RiverStation,
        stationJson: String,
        observationsJson: String,
        fetchedAtMillis: Long
    ): RiverConditions {
        val stationRoot = JSONObject(stationJson)
        val stationData = stationRoot.optJSONObject("data") ?: stationRoot
        val observationsRoot = JSONObject(observationsJson)
        val observations = observationsRoot.optJSONArray("data")

        val latestLevel = (0 until (observations?.length() ?: 0))
            .mapNotNull { index -> observations?.optJSONObject(index) }
            .filter { it.has("level_cm") && !it.isNull("level_cm") }
            .maxByOrNull { it.optString("observed_at") }

        val waterTemperature = stationData.optJSONObject("water_temperature_c")
        val freshness = stationData.optJSONObject("freshness")
        val readingState = stationData.optJSONObject("reading_state")
        val quality = stationData.optJSONObject("quality")
        val attribution = stationRoot.optJSONObject("_attribution")
            ?: stationData.optJSONObject("_attribution")

        return RiverConditions(
            station = station,
            waterLevelCm = latestLevel?.optDouble("level_cm")?.takeIf { it.isFinite() },
            levelObservedAt = latestLevel?.optString("observed_at")?.takeIf { it.isNotBlank() },
            waterTemperatureC = waterTemperature
                ?.optDouble("value")
                ?.takeIf { it.isFinite() },
            temperatureObservedAt = waterTemperature
                ?.optString("observed_at")
                ?.takeIf { it.isNotBlank() },
            lowNavigationLevelCm = stationData.optionalDouble("ldc_cm"),
            highNavigationLevelCm = stationData.optionalDouble("hdc_cm"),
            readingStatus = readingState?.optString("status")?.takeIf { it.isNotBlank() }
                ?: quality?.optString("status")?.takeIf { it.isNotBlank() },
            readingAgeHours = freshness?.optInt("age_minutes", -1)
                ?.takeIf { it >= 0 }
                ?.div(60)
                ?: readingState?.optInt("age_hours", -1)?.takeIf { it >= 0 }
                ?: quality?.optInt("age_hours", -1)?.takeIf { it >= 0 },
            sourceName = quality?.optString("source_name")?.takeIf { it.isNotBlank() },
            attributionUrl = attribution?.optString("url")?.takeIf { it.startsWith("http") },
            fetchedAtMillis = fetchedAtMillis
        )
    }

    private fun observationsUrl(station: RiverStation): String {
        val now = Instant.now()
        return "$BASE_URL/stations/${station.slug}/observations".toHttpUrl()
            .newBuilder()
            .addQueryParameter("from", now.minus(14, ChronoUnit.DAYS).toString())
            .addQueryParameter("to", now.toString())
            .addQueryParameter("interval", "raw")
            .build()
            .toString()
    }

    private suspend fun requestJson(url: String): String = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("User-Agent", "Kapitoshka-Android/0.2")
            .build()

        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val reason = runCatching { JSONObject(body).optString("detail") }.getOrNull()
                    ?.takeIf { it.isNotBlank() }
                throw IOException(reason ?: "DanubeAlert: HTTP ${response.code}")
            }
            if (body.isBlank()) throw IOException("Порожня відповідь DanubeAlert")
            body
        }
    }

    private fun JSONObject.optionalDouble(key: String): Double? {
        if (!has(key) || isNull(key)) return null
        return optDouble(key, Double.NaN).takeIf { it.isFinite() }
    }

    companion object {
        private const val BASE_URL = "https://danubealert.arcm.ro/api/v1"
    }
}
