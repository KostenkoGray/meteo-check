package com.gray.meteocheck.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.gray.meteocheck.data.Coordinate
import com.gray.meteocheck.data.DanubeRiverRepository
import com.gray.meteocheck.data.RiverStation
import com.gray.meteocheck.data.RiverUiState
import com.gray.meteocheck.data.LocalStore
import com.gray.meteocheck.data.OpenMeteoRepository
import com.gray.meteocheck.data.SavedLocation
import com.gray.meteocheck.data.WeatherCache
import com.gray.meteocheck.data.WeatherFormatter
import com.gray.meteocheck.data.WeatherSnapshot
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.UUID
import kotlin.math.abs

data class WeatherUiState(
    val coordinateInput: String = "",
    val savedLocations: List<SavedLocation> = emptyList(),
    val weather: WeatherSnapshot? = null,
    val isLoading: Boolean = false,
    val error: String? = null,
    val showingCachedData: Boolean = false,
    val river: RiverUiState = RiverUiState()
)

class WeatherViewModel(application: Application) : AndroidViewModel(application) {
    private val store = LocalStore(application)
    private val repository = OpenMeteoRepository()
    private val riverRepository = DanubeRiverRepository()
    private var riverRequestJob: Job? = null
    private val mutableState = MutableStateFlow(
        WeatherUiState(
            coordinateInput = store.loadLastCoordinate(),
            savedLocations = store.loadSavedLocations()
        )
    )
    val uiState: StateFlow<WeatherUiState> = mutableState.asStateFlow()

    init {
        restoreCache()
    }

    fun updateCoordinateInput(value: String) {
        mutableState.update {
            it.copy(coordinateInput = value, weather = null, error = null, showingCachedData = false)
        }
    }

    fun setError(message: String) {
        mutableState.update { it.copy(error = message) }
    }

    fun useDeviceLocation(latitude: Double, longitude: Double) {
        val value = coordinateText(latitude, longitude)
        mutableState.update { it.copy(coordinateInput = value, weather = null, error = null) }
        store.saveLastCoordinate(value)
        refreshWeather()
    }

    fun refreshWeather() {
        val input = mutableState.value.coordinateInput.trim()
        val coordinate = parseCoordinate(input)
        if (coordinate == null) {
            setError("Введи координати у форматі широта, довгота. Наприклад: 46.4825, 30.7233")
            return
        }
        store.saveLastCoordinate(input)
        mutableState.update { it.copy(isLoading = true, error = null) }

        viewModelScope.launch {
            try {
                val snapshot = repository.fetch(coordinate.latitude, coordinate.longitude)
                store.saveCache(
                    WeatherCache(
                        latitude = coordinate.latitude,
                        longitude = coordinate.longitude,
                        savedAtMillis = snapshot.fetchedAtMillis,
                        weatherJson = snapshot.rawWeatherJson,
                        marineJson = snapshot.rawMarineJson
                    )
                )
                mutableState.update {
                    it.copy(
                        isLoading = false,
                        weather = snapshot,
                        error = null,
                        showingCachedData = false
                    )
                }
            } catch (error: Exception) {
                mutableState.update {
                    it.copy(
                        isLoading = false,
                        error = "Не вдалося оновити прогноз: " + (error.message ?: "перевір інтернет-з'єднання")
                    )
                }
            }
        }
    }

    fun saveCurrentLocation(name: String) {
        val coordinate = parseCoordinate(mutableState.value.coordinateInput)
        if (coordinate == null) {
            setError("Спочатку введи коректні координати")
            return
        }
        val cleanName = name.trim()
        if (cleanName.isBlank()) {
            setError("Вкажи назву точки")
            return
        }
        val existing = mutableState.value.savedLocations.firstOrNull {
            abs(it.latitude - coordinate.latitude) < 0.00001 &&
                abs(it.longitude - coordinate.longitude) < 0.00001
        }
        val updated = if (existing == null) {
            mutableState.value.savedLocations + SavedLocation(
                id = UUID.randomUUID().toString(),
                name = cleanName,
                latitude = coordinate.latitude,
                longitude = coordinate.longitude
            )
        } else {
            mutableState.value.savedLocations.map {
                if (it.id == existing.id) it.copy(name = cleanName) else it
            }
        }
        store.saveSavedLocations(updated)
        mutableState.update { it.copy(savedLocations = updated, error = null) }
    }

    fun selectSavedLocation(location: SavedLocation) {
        val input = coordinateText(location.latitude, location.longitude)
        mutableState.update { it.copy(coordinateInput = input, weather = null, error = null) }
        store.saveLastCoordinate(input)
        refreshWeather()
    }

    fun renameSavedLocation(id: String, name: String) {
        val clean = name.trim()
        if (clean.isBlank()) return
        val updated = mutableState.value.savedLocations.map {
            if (it.id == id) it.copy(name = clean) else it
        }
        store.saveSavedLocations(updated)
        mutableState.update { it.copy(savedLocations = updated) }
    }

    fun deleteSavedLocation(id: String) {
        val updated = mutableState.value.savedLocations.filterNot { it.id == id }
        store.saveSavedLocations(updated)
        mutableState.update { it.copy(savedLocations = updated) }
    }

    fun selectRiverStation(station: RiverStation) {
        if (mutableState.value.river.selectedStation.slug == station.slug) {
            refreshRiver()
            return
        }
        mutableState.update {
            it.copy(river = it.river.copy(selectedStation = station, conditions = null, error = null))
        }
        refreshRiver()
    }

    fun refreshRiver() {
        val station = mutableState.value.river.selectedStation
        riverRequestJob?.cancel()
        mutableState.update {
            it.copy(river = it.river.copy(isLoading = true, error = null))
        }
        riverRequestJob = viewModelScope.launch {
            try {
                val conditions = riverRepository.fetch(station)
                mutableState.update { state ->
                    if (state.river.selectedStation.slug != station.slug) state
                    else state.copy(
                        river = state.river.copy(
                            conditions = conditions,
                            isLoading = false,
                            error = null
                        )
                    )
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                mutableState.update { state ->
                    if (state.river.selectedStation.slug != station.slug) state
                    else state.copy(
                        river = state.river.copy(
                            isLoading = false,
                            error = error.message ?: "Не вдалося отримати гідрологічні дані"
                        )
                    )
                }
            }
        }
    }

    fun buildTextReport(): String? {
        val snapshot = mutableState.value.weather ?: return null
        return WeatherFormatter.weatherReport(snapshot.current, snapshot.hasMarineData)
    }

    private fun restoreCache() {
        val coordinate = parseCoordinate(mutableState.value.coordinateInput) ?: return
        val cache = store.loadCache() ?: return
        if (abs(cache.latitude - coordinate.latitude) > 0.00001 ||
            abs(cache.longitude - coordinate.longitude) > 0.00001
        ) return
        runCatching {
            repository.parse(
                weatherJson = cache.weatherJson,
                marineJson = cache.marineJson,
                latitude = cache.latitude,
                longitude = cache.longitude,
                fetchedAtMillis = cache.savedAtMillis
            )
        }.onSuccess { snapshot ->
            mutableState.update { it.copy(weather = snapshot, showingCachedData = true) }
        }
    }

    private fun parseCoordinate(value: String): Coordinate? {
        val match = Regex("""^\s*(-?\d+(?:[.,]\d+)?)\s*[,;\s]\s*(-?\d+(?:[.,]\d+)?)\s*$""")
            .matchEntire(value) ?: return null
        val latitude = match.groupValues[1].replace(',', '.').toDoubleOrNull() ?: return null
        val longitude = match.groupValues[2].replace(',', '.').toDoubleOrNull() ?: return null
        if (latitude !in -90.0..90.0 || longitude !in -180.0..180.0) return null
        return Coordinate(latitude, longitude)
    }

    private fun coordinateText(latitude: Double, longitude: Double): String =
        String.format(Locale.US, "%.5f, %.5f", latitude, longitude)
}
