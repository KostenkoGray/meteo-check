package com.gray.meteocheck.ui

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import com.gray.meteocheck.data.ForecastPoint
import com.gray.meteocheck.data.RiverStation
import com.gray.meteocheck.data.RiverUiState
import com.gray.meteocheck.data.SavedLocation
import com.gray.meteocheck.data.WeatherFormatter
import com.gray.meteocheck.data.WeatherReading
import com.gray.meteocheck.data.WeatherSnapshot

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MeteoCheckScreen(viewModel: WeatherViewModel) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        if (selectedTab == 2) viewModel.refreshRiver()
    }
    var showSaveDialog by remember { mutableStateOf(false) }
    var showSavedDialog by remember { mutableStateOf(false) }
    var saveName by remember { mutableStateOf("") }
    var renameTarget by remember { mutableStateOf<SavedLocation?>(null) }
    var renameName by remember { mutableStateOf("") }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        if (permissions.values.any { it }) requestLocation(context, viewModel)
        else viewModel.setError("Доступ до геолокації не надано")
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            "METEO CHECK",
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.2.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            "«Капітошка»",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            )
        },
        bottomBar = {
            Text(
                "For НКа \"Нова Каховка\" by Gray",
                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    ) { insets ->
        Column(
            modifier = Modifier.fillMaxSize().padding(insets).padding(horizontal = 14.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = state.coordinateInput,
                    onValueChange = viewModel::updateCoordinateInput,
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    label = { Text("Координати WGS84") },
                    placeholder = { Text("46.4825, 30.7233") }
                )
                Button(
                    onClick = viewModel::refreshWeather,
                    enabled = !state.isLoading
                ) {
                    Text(if (state.isLoading) "CHECKING…" else "CHECK METEO")
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(onClick = {
                    val fine = context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) ==
                        PackageManager.PERMISSION_GRANTED
                    val coarse = context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) ==
                        PackageManager.PERMISSION_GRANTED
                    if (fine || coarse) requestLocation(context, viewModel)
                    else permissionLauncher.launch(
                        arrayOf(
                            Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION
                        )
                    )
                }) {
                    Text("GPS")
                }
                Spacer(Modifier.weight(1f))
                OutlinedButton(onClick = { showSavedDialog = true }) {
                    Text("Точки " + state.savedLocations.size)
                }
                OutlinedButton(
                    onClick = {
                        saveName = ""
                        showSaveDialog = true
                    },
                    enabled = state.coordinateInput.isNotBlank()
                ) {
                    Text("Зберегти")
                }
            }

            state.error?.let { message ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer
                    )
                ) {
                    Text(
                        message,
                        modifier = Modifier.padding(10.dp),
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            if (state.isLoading) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center
                ) {
                    CircularProgressIndicator()
                }
            }

            TabRow(selectedTabIndex = selectedTab) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }) {
                    Text(
                        "Поточні умови",
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        textAlign = TextAlign.Center
                    )
                }
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }) {
                    Text(
                        "Прогноз · 24 год",
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        textAlign = TextAlign.Center
                    )
                }
                Tab(selected = selectedTab == 2, onClick = {
                    selectedTab = 2
                    viewModel.refreshRiver()
                }) {
                    Text(
                        "Річка",
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        textAlign = TextAlign.Center
                    )
                }
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when (selectedTab) {
                    0 -> CurrentConditions(
                        snapshot = state.weather,
                        cached = state.showingCachedData,
                        onCopy = {
                            val report = viewModel.buildTextReport()
                            if (report != null) {
                                clipboard.setText(AnnotatedString(report))
                                Toast.makeText(context, "Погоду скопійовано", Toast.LENGTH_SHORT).show()
                            } else {
                                Toast.makeText(context, "Спочатку отримай погоду", Toast.LENGTH_SHORT).show()
                            }
                        }
                    )
                    1 -> ForecastConditions(state.weather)
                    else -> RiverConditionsScreen(
                        state = state.river,
                        onSelectStation = viewModel::selectRiverStation,
                        onRefresh = viewModel::refreshRiver
                    )
                }
            }
        }
    }

    if (showSaveDialog) {
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            title = { Text("Зберегти координати") },
            text = {
                OutlinedTextField(
                    value = saveName,
                    onValueChange = { saveName = it },
                    label = { Text("Назва точки") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.saveCurrentLocation(saveName)
                    showSaveDialog = false
                }) { Text("Зберегти") }
            },
            dismissButton = {
                TextButton(onClick = { showSaveDialog = false }) { Text("Скасувати") }
            }
        )
    }

    if (showSavedDialog) {
        AlertDialog(
            onDismissRequest = { showSavedDialog = false },
            title = { Text("Збережені координати") },
            text = {
                if (state.savedLocations.isEmpty()) {
                    Text("Поки немає збережених точок.")
                } else {
                    Column(
                        modifier = Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        state.savedLocations.forEach { location ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                TextButton(
                                    onClick = {
                                        showSavedDialog = false
                                        viewModel.selectSavedLocation(location)
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(horizontalAlignment = Alignment.Start) {
                                        Text(location.name, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            location.latitude.toString() + ", " + location.longitude,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                TextButton(onClick = {
                                    renameTarget = location
                                    renameName = location.name
                                    showSavedDialog = false
                                }) { Text("Назва") }
                                TextButton(onClick = { viewModel.deleteSavedLocation(location.id) }) {
                                    Text("×")
                                }
                            }
                            HorizontalDivider()
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSavedDialog = false }) { Text("Готово") }
            }
        )
    }

    renameTarget?.let { location ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Змінити назву точки") },
            text = {
                OutlinedTextField(
                    value = renameName,
                    onValueChange = { renameName = it },
                    singleLine = true,
                    label = { Text("Назва") }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.renameSavedLocation(location.id, renameName)
                    renameTarget = null
                }) { Text("Зберегти") }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text("Скасувати") }
            }
        )
    }
}

@Composable
private fun CurrentConditions(
    snapshot: WeatherSnapshot?,
    cached: Boolean,
    onCopy: () -> Unit
) {
    if (snapshot == null) {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Введи координати або натисни GPS", style = MaterialTheme.typography.titleMedium)
            Text(
                "Поточні погодні умови з’являться тут після запиту.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
        return
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("ПОТОЧНІ УМОВИ", fontWeight = FontWeight.Bold)
            Text(
                if (cached) "Кешовані дані" else "Оновлено " + timeOf(snapshot.fetchedAtMillis),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        MetricCard(
            "Температура повітря",
            snapshot.current.temperatureC?.let { WeatherFormatter.integer(it) + " °C" } ?: "—",
            large = true
        )
        MetricCard("Вітер", WeatherFormatter.windLabel(snapshot.current), large = true)

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MetricCard(
                "Атмосферний тиск",
                WeatherFormatter.pressureMmHg(snapshot.current.pressureHpa)
                    ?.let { WeatherFormatter.integer(it) + " мм рт. ст." } ?: "—",
                modifier = Modifier.weight(1f)
            )
            MetricCard(
                "Видимість",
                WeatherFormatter.visibilityCables(snapshot.current.visibilityMeters)
                    ?.let { "$it каб." } ?: "—",
                modifier = Modifier.weight(1f)
            )
        }

        MetricCard(
            "Хмарність",
            WeatherFormatter.cloudOctas(snapshot.current.cloudCoverPercent)?.let { WeatherFormatter.pointsLabel(it) } ?: "—"
        )

        if (snapshot.hasMarineData) {
            Text("МОРСЬКІ УМОВИ", fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricCard(
                    "Висота хвиль",
                    snapshot.current.waveHeightMeters?.let { WeatherFormatter.integer(it * 100.0) + " см" } ?: "—",
                    modifier = Modifier.weight(1f)
                )
                MetricCard(
                    "Стан води",
                    WeatherFormatter.douglasScale(snapshot.current.waveHeightMeters)
                        ?.let { WeatherFormatter.pointsLabel(it) } ?: "—",
                    modifier = Modifier.weight(1f)
                )
            }
            MetricCard(
                "Швидкість течії",
                snapshot.current.currentSpeedKnots?.let { WeatherFormatter.number(it, 1) + " вузла" } ?: "—"
            )
        }

        Button(onClick = onCopy, modifier = Modifier.fillMaxWidth()) {
            Text("Копіювати поточну погоду")
        }

        Text(
            "Дані прогнозних моделей Open-Meteo. Морські показники, особливо течії біля узбережжя, не є навігаційним джерелом. Перевіряй їх за офіційними навігаційними матеріалами.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            "Weather data by Open-Meteo · open-meteo.com",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun RiverConditionsScreen(
    state: RiverUiState,
    onSelectStation: (RiverStation) -> Unit,
    onRefresh: () -> Unit
) {
    val uriHandler = LocalUriHandler.current
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("ГІДРОЛОГІЧНІ УМОВИ", fontWeight = FontWeight.Bold)
            OutlinedButton(onClick = onRefresh, enabled = !state.isLoading) {
                Text("Оновити")
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RiverStation.all.forEach { station ->
                if (station.slug == state.selectedStation.slug) {
                    Button(onClick = { onSelectStation(station) }) {
                        Text(station.title)
                    }
                } else {
                    OutlinedButton(onClick = { onSelectStation(station) }) {
                        Text(station.title)
                    }
                }
            }
        }

        Text(
            "${state.selectedStation.riverSection} · км ${state.selectedStation.riverKilometre}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        if (state.isLoading) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center
            ) {
                CircularProgressIndicator()
            }
        }

        state.error?.let { message ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer
                )
            ) {
                Text(
                    message,
                    modifier = Modifier.padding(10.dp),
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }

        val conditions = state.conditions
        if (conditions == null && !state.isLoading && state.error == null) {
            Text(
                "Отримай дані для вибраного гідропоста.",
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (conditions != null) {
            MetricCard(
                "Рівень води",
                conditions.waterLevelCm?.let { WeatherFormatter.number(it, 0) + " см" } ?: "Немає даних",
                large = true
            )
            conditions.levelObservedAt?.let { observedAt ->
                Text(
                    "Виміряно: " + riverTime(observedAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricCard(
                    "Зміна за 24 години",
                    conditions.levelChange24hCm?.let { formatLevelChange(it) } ?: "Немає даних",
                    modifier = Modifier.weight(1f)
                )
                MetricCard(
                    "Зміна за 7 днів",
                    conditions.levelChange7dCm?.let { formatLevelChange(it) } ?: "Немає даних",
                    modifier = Modifier.weight(1f)
                )
            }

            if (conditions.lowNavigationLevelCm != null || conditions.highNavigationLevelCm != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    conditions.lowNavigationLevelCm?.let { value ->
                        MetricCard(
                            "LDC · нижній рівень",
                            WeatherFormatter.number(value, 0) + " см",
                            modifier = Modifier.weight(1f)
                        )
                    }
                    conditions.highNavigationLevelCm?.let { value ->
                        MetricCard(
                            "HDC · верхній рівень",
                            WeatherFormatter.number(value, 0) + " см",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            val freshnessLabel = when (conditions.readingStatus) {
                "fresh" -> "Дані гідропоста актуальні"
                "stale" -> "Дані гідропоста застарілі"
                "missing" -> "Гідропост не передав останніх вимірювань"
                else -> null
            }
            freshnessLabel?.let {
                Text(
                    it + (conditions.readingAgeHours?.let { age -> " · давність: ${age} год" } ?: ""),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Text(
                "Зміна рівня розрахована за фактичними добовими вимірюваннями гідропоста. Рівень відраховується від нуля місцевого водоміра й не є глибиною під судном.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            TextButton(
                onClick = {
                    uriHandler.openUri(
                        conditions.attributionUrl ?: "https://danubealert.arcm.ro/en/"
                    )
                }
            ) {
                Text(
                    "Джерело: DanubeAlert" +
                        (conditions.sourceName?.let { " · $it" } ?: "")
                )
            }
        }

        Spacer(Modifier.height(8.dp))
    }
}

private fun formatLevelChange(value: Double): String {
    val rounded = kotlin.math.round(value).toInt()
    val sign = when {
        rounded > 0 -> "+"
        rounded < 0 -> "−"
        else -> ""
    }
    return "$sign$rounded см"
}

private fun riverTime(value: String): String {
    val parsed = WeatherFormatter.parseDateTime(value) ?: return value
    return parsed.format(java.time.format.DateTimeFormatter.ofPattern("HH:mm dd.MM.yyyy"))
}

@Composable
private fun MetricCard(
    title: String,
    value: String,
    modifier: Modifier = Modifier.fillMaxWidth(),
    large: Boolean = false
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 11.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                value,
                style = if (large) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun ForecastConditions(snapshot: WeatherSnapshot?) {
    if (snapshot == null || snapshot.forecast.isEmpty()) {
        Column(
            modifier = Modifier.fillMaxSize().padding(top = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("Спочатку отримай поточну погоду", style = MaterialTheme.typography.titleMedium)
            Text(
                "Прогноз буде показаний з кроком 4 години на наступні 24 години.",
                modifier = Modifier.padding(top = 8.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
        return
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        Text("ПРОГНОЗ НА НАСТУПНІ 24 ГОДИНИ", fontWeight = FontWeight.Bold)
        Text(
            "Крок — 4 години. Час місцевий для вибраних координат.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Column(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ForecastCell("Параметр", true, 116)
                snapshot.forecast.forEach { ForecastCell(it.timeLabel, true, 104) }
            }
            HorizontalDivider()
            ForecastRow("Температура", snapshot.forecast) {
                it.temperatureC?.let { value -> WeatherFormatter.integer(value) + " °C" } ?: "—"
            }
            ForecastRow("Вітер", snapshot.forecast) { WeatherFormatter.windLabel(it) }
            ForecastRow("Тиск", snapshot.forecast) {
                WeatherFormatter.pressureMmHg(it.pressureHpa)
                    ?.let { value -> WeatherFormatter.integer(value) + " мм" } ?: "—"
            }
            ForecastRow("Видимість", snapshot.forecast) {
                WeatherFormatter.visibilityCables(it.visibilityMeters)
                    ?.let { value -> "$value каб." } ?: "—"
            }
            ForecastRow("Хмарність", snapshot.forecast) {
                WeatherFormatter.cloudOctas(it.cloudCoverPercent)?.let { value -> value.toString() + "/8" } ?: "—"
            }
            if (snapshot.hasMarineData) {
                HorizontalDivider()
                ForecastRow("Хвилі", snapshot.forecast) {
                    it.waveHeightMeters?.let { value -> WeatherFormatter.integer(value * 100.0) + " см" } ?: "—"
                }
                ForecastRow("Стан води", snapshot.forecast) {
                    WeatherFormatter.douglasScale(it.waveHeightMeters)?.let { value -> value.toString() + " б." } ?: "—"
                }
                ForecastRow("Течія", snapshot.forecast) {
                    it.currentSpeedKnots?.let { value -> WeatherFormatter.number(value, 1) + " kt" } ?: "—"
                }
            }
        }

        Text(
            "Дані: Open-Meteo. Прогнозні значення можуть відрізнятися від фактичних умов.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ForecastRow(label: String, points: List<ForecastPoint>, value: (WeatherReading) -> String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        ForecastCell(label, false, 116)
        points.forEach { ForecastCell(value(it.reading), false, 104) }
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
}

@Composable
private fun ForecastCell(text: String, header: Boolean, width: Int) {
    Text(
        text = text,
        modifier = Modifier.width(width.dp).padding(horizontal = 5.dp, vertical = 10.dp),
        style = if (header) MaterialTheme.typography.labelMedium else MaterialTheme.typography.bodySmall,
        color = if (header) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        fontWeight = if (header) FontWeight.Bold else FontWeight.Normal,
        textAlign = TextAlign.Center,
        maxLines = 3
    )
}

private fun timeOf(timestamp: Long): String =
    java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault()).format(java.util.Date(timestamp))

@SuppressLint("MissingPermission")
private fun requestLocation(context: Context, viewModel: WeatherViewModel) {
    val client = LocationServices.getFusedLocationProviderClient(context)
    try {
        val cancellation = CancellationTokenSource()
        client.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, cancellation.token)
            .addOnSuccessListener { location ->
                if (location != null) {
                    viewModel.useDeviceLocation(location.latitude, location.longitude)
                } else {
                    client.lastLocation
                        .addOnSuccessListener { last ->
                            if (last != null) viewModel.useDeviceLocation(last.latitude, last.longitude)
                            else viewModel.setError("Не вдалося визначити місце. Перевір GPS.")
                        }
                        .addOnFailureListener { viewModel.setError("Помилка GPS: " + it.localizedMessage) }
                }
            }
            .addOnFailureListener { viewModel.setError("Помилка GPS: " + it.localizedMessage) }
    } catch (error: Exception) {
        viewModel.setError("Геолокація недоступна: " + error.localizedMessage)
    }
}
