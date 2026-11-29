package com.gray.meteocheck.data

data class RiverStation(
    val title: String,
    val slug: String,
    val riverSection: String,
    val riverKilometre: String
) {
    companion object {
        val all = listOf(
            RiverStation("Рені", "reni", "Дунай", "127,1"),
            RiverStation("Ізмаїл", "izmail", "Кілійське гирло", "93,6"),
            RiverStation("Кілія", "kiliya", "Кілійське гирло", "47"),
            RiverStation("Вилкове", "vilkove", "Кілійське гирло", "18")
        )
    }
}

data class RiverConditions(
    val station: RiverStation,
    val waterLevelCm: Double?,
    val levelObservedAt: String?,
    val levelChange24hCm: Double?,
    val levelChange7dCm: Double?,
    val waterTemperatureC: Double?,
    val temperatureObservedAt: String?,
    val lowNavigationLevelCm: Double?,
    val highNavigationLevelCm: Double?,
    val readingStatus: String?,
    val readingAgeHours: Int?,
    val sourceName: String?,
    val attributionUrl: String?,
    val fetchedAtMillis: Long
)

data class RiverUiState(
    val selectedStation: RiverStation = RiverStation.all.first(),
    val conditions: RiverConditions? = null,
    val isLoading: Boolean = false,
    val error: String? = null
)
