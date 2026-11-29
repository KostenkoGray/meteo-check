package com.gray.meteocheck.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

class LocalStore(context: Context) {
    private val preferences = context.getSharedPreferences("meteo_check_store", Context.MODE_PRIVATE)

    fun loadLastCoordinate(): String = preferences.getString(KEY_LAST_COORDINATE, "").orEmpty()

    fun saveLastCoordinate(value: String) {
        preferences.edit().putString(KEY_LAST_COORDINATE, value).apply()
    }

    fun loadSavedLocations(): List<SavedLocation> {
        val raw = preferences.getString(KEY_SAVED_LOCATIONS, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    add(
                        SavedLocation(
                            id = item.optString("id"),
                            name = item.optString("name"),
                            latitude = item.optDouble("latitude"),
                            longitude = item.optDouble("longitude")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveSavedLocations(locations: List<SavedLocation>) {
        val array = JSONArray()
        locations.forEach { location ->
            array.put(
                JSONObject()
                    .put("id", location.id)
                    .put("name", location.name)
                    .put("latitude", location.latitude)
                    .put("longitude", location.longitude)
            )
        }
        preferences.edit().putString(KEY_SAVED_LOCATIONS, array.toString()).apply()
    }

    fun loadCache(): WeatherCache? {
        val raw = preferences.getString(KEY_WEATHER_CACHE, null) ?: return null
        return runCatching {
            val json = JSONObject(raw)
            WeatherCache(
                latitude = json.getDouble("latitude"),
                longitude = json.getDouble("longitude"),
                savedAtMillis = json.getLong("savedAtMillis"),
                weatherJson = json.getString("weatherJson"),
                marineJson = json.optString("marineJson", "{}")
            )
        }.getOrNull()
    }

    fun saveCache(cache: WeatherCache) {
        val json = JSONObject()
            .put("latitude", cache.latitude)
            .put("longitude", cache.longitude)
            .put("savedAtMillis", cache.savedAtMillis)
            .put("weatherJson", cache.weatherJson)
            .put("marineJson", cache.marineJson)

        preferences.edit().putString(KEY_WEATHER_CACHE, json.toString()).apply()
    }

    companion object {
        private const val KEY_LAST_COORDINATE = "last_coordinate"
        private const val KEY_SAVED_LOCATIONS = "saved_locations"
        private const val KEY_WEATHER_CACHE = "weather_cache"
    }
}
