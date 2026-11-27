package dev.widgetmaker.editor.text

import android.Manifest
import kotlinx.coroutines.launch
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.widgetmaker.editor.DataSource
import dev.widgetmaker.editor.LocalDataSnapshot
import dev.widgetmaker.editor.LocalDataSources
import dev.widgetmaker.editor.panels.Segmented
import dev.widgetmaker.model.BatteryField
import dev.widgetmaker.model.CalendarField
import dev.widgetmaker.model.ClockParts
import dev.widgetmaker.model.DataRef
import dev.widgetmaker.model.DataSnapshot
import dev.widgetmaker.model.MediaField
import dev.widgetmaker.model.TempUnit
import dev.widgetmaker.model.WeatherField
import dev.widgetmaker.model.label

/** Clock styles. The first two are the everyday 24-hour and 12-hour (AM/PM) clocks. */
val TimeStyles: List<Pair<String, String>> = listOf(
    "HH:mm" to "24-hour",
    "h:mm a" to "12-hour + AM/PM",
    "h:mm" to "12-hour",
    "a" to "AM/PM only",
    "HH:mm:ss" to "24-hour + seconds",
    "h:mm:ss a" to "12-hour + seconds",
    "H" to "Hour (24)",
    "h" to "Hour (12)",
    "mm" to "Minutes",
)

val DateStyles: List<String> = listOf(
    "EEE, MMM d", "EEEE", "EEEE, MMMM d", "MMM d", "d MMM yyyy",
    "dd/MM/yyyy", "MM/dd/yyyy", "yyyy-MM-dd", "d", "MMMM", "EEE",
)

/** Format and source settings for one data chip. Changes apply live. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChipFormatSheet(ref: DataRef, onChange: (DataRef) -> Unit, onDismiss: () -> Unit) {
    val data = LocalDataSnapshot.current
    var current by remember { mutableStateOf(ref) }
    fun set(r: DataRef) { current = r; onChange(r) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.padding(horizontal = 20.dp).navigationBarsPadding().padding(bottom = 16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(current.icon(), null, tint = current.chipColor())
                Spacer(Modifier.width(10.dp))
                Text(current.label, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Text(data.resolve(current).text, style = MaterialTheme.typography.titleMedium, color = current.chipColor(), fontWeight = FontWeight.Bold)
            }
            when (val r = current) {
                is DataRef.Time, is DataRef.Date -> {
                    // A single part (hour, weekday, month…) offers just its own formats; combined clocks get every style.
                    val part = ClockParts.partOf(r)
                    if (part != null) {
                        Text("${part.label} format", style = MaterialTheme.typography.labelLarge)
                        StyleGrid(ClockParts.formats.getValue(part).map { ClockParts.ref(part, it.pattern) to it.label }, r, data) { set(it) }
                    } else if (r is DataRef.Time) {
                        StyleGrid(TimeStyles.map { (p, name) -> DataRef.Time(p) to name }, r, data) { set(it) }
                    } else {
                        StyleGrid(DateStyles.map { DataRef.Date(it) to null }, r, data) { set(it) }
                    }
                    // World clocks: the same chip in another city's time.
                    ZonePicker(if (r is DataRef.Time) r.zone else (r as DataRef.Date).zone) { z ->
                        set(if (r is DataRef.Time) r.copy(zone = z) else (r as DataRef.Date).copy(zone = z))
                    }
                }
                is DataRef.Battery -> Segmented(listOf(BatteryField.Percent to "Percent", BatteryField.Charging to "Charging"), r.field) { set(r.copy(field = it)) }
                is DataRef.Weather -> {
                    StyleGrid(WeatherField.entries.map { DataRef.Weather(it, r.unit) to DataRef.Weather(it).label }, r, data) { set(it) }
                    if (r.field in listOf(WeatherField.Temperature, WeatherField.High, WeatherField.Low)) {
                        Segmented(listOf(TempUnit.Celsius to "°C", TempUnit.Fahrenheit to "°F"), r.unit) { set(r.copy(unit = it)) }
                    }
                    WeatherSource()
                }
                is DataRef.NowPlaying -> {
                    StyleGrid(MediaField.entries.map { DataRef.NowPlaying(it) to DataRef.NowPlaying(it).label }, r, data) { set(it) }
                    MediaSource()
                }
                is DataRef.Calendar -> {
                    StyleGrid(CalendarField.entries.map { DataRef.Calendar(it) to DataRef.Calendar(it).label }, r, data) { set(it) }
                    CalendarSource()
                }
                is DataRef.WidgetState -> Text("Changes when this widget's toggle tap action fires.", style = MaterialTheme.typography.bodyMedium)
                DataRef.Steps -> StepsSource()
                is DataRef.Device -> StyleGrid(dev.widgetmaker.model.DeviceField.entries.map { DataRef.Device(it) to it.label }, r, data) { set(it) }
                is DataRef.Alarm -> {
                    StyleGrid(dev.widgetmaker.model.AlarmField.entries.map { DataRef.Alarm(it) to it.label }, r, data) { set(it) }
                    Text("The next alarm set in your clock app. No permission needed.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                is DataRef.Sun -> {
                    StyleGrid(dev.widgetmaker.model.SunField.entries.map { DataRef.Sun(it) to it.label }, r, data) { set(it) }
                    SunSource()
                }
                DataRef.ScreenTime -> ScreenTimeSource()
            }
        }
    }
}

/** Tiles that show each style rendered with live data ("1:45 PM", "Wednesday"). */
@Composable
private fun <T : DataRef> StyleGrid(options: List<Pair<T, String?>>, selected: DataRef, data: DataSnapshot, onPick: (T) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        options.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { (ref, name) ->
                    val isSel = ref == selected
                    Surface(
                        onClick = { onPick(ref) },
                        shape = MaterialTheme.shapes.medium,
                        color = if (isSel) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.weight(1f),
                    ) {
                        Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                            Text(data.resolve(ref).text, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (name != null) Text(name, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                        }
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun SourceCard(title: String, detail: String, connected: Boolean, action: (@Composable () -> Unit)?) {
    Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                (if (connected) "● " else "○ ") + title, style = MaterialTheme.typography.labelLarge,
                color = if (connected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            action?.invoke()
        }
    }
}

@Composable
fun MediaSource() {
    val sources = LocalDataSources.current ?: return
    val ctx = LocalContext.current
    val status = sources.status.collectAsState().value[DataSource.Media] ?: return
    SourceCard("Media", status.detail, status.connected, if (status.connected) null else {
        { FilledTonalButton(onClick = { runCatching { ctx.startActivity(sources.mediaAccessIntent()) } }) { Text("Allow access") } }
    })
}

@Composable
fun CalendarSource() {
    val sources = LocalDataSources.current ?: return
    val status = sources.status.collectAsState().value[DataSource.Calendar] ?: return
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { sources.refresh() }
    SourceCard("Calendar", status.detail, status.connected, if (status.connected) null else {
        { FilledTonalButton(onClick = { ask.launch(Manifest.permission.READ_CALENDAR) }) { Text("Allow calendar") } }
    })
}

@Composable
fun WeatherSource() {
    val sources = LocalDataSources.current ?: return
    val status = sources.status.collectAsState().value[DataSource.Weather] ?: return
    var temp by remember { mutableStateOf("") }
    var high by remember { mutableStateOf("") }
    var low by remember { mutableStateOf("") }
    var sky by remember { mutableStateOf("") }
    var city by remember { mutableStateOf("") }
    val online by sources.onlineWeather.collectAsState()
    var cityText by remember(online.city) { mutableStateOf(online.city) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    // Rough location only. Without it, online weather falls back to a city the user types.
    val askLocation = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        sources.setOnlineWeather(true, granted, cityText)
        message = if (granted) null else "Without location, pick a city instead."
    }
    SourceCard("Weather", status.detail, status.connected) {
        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Online weather", style = MaterialTheme.typography.titleSmall)
                Text(
                    "From Open-Meteo: free, no account. Only your rough location, or the city you pick, is sent.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            androidx.compose.material3.Switch(
                checked = online.enabled,
                onCheckedChange = { on ->
                    if (on && online.useLocation) askLocation.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                    else sources.setOnlineWeather(on, online.useLocation, cityText)
                },
            )
        }
        if (online.enabled) {
            dev.widgetmaker.editor.panels.Segmented(listOf(true to "My location", false to "A city"), online.useLocation) { useLocation ->
                if (useLocation) askLocation.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                else sources.setOnlineWeather(true, false, cityText)
            }
            if (!online.useLocation) {
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(cityText, { cityText = it }, Modifier.weight(1f), label = { Text("City") }, singleLine = true)
                    FilledTonalButton(onClick = { sources.setOnlineWeather(true, false, cityText) }, enabled = cityText.isNotBlank() && cityText.trim() != online.city) { Text("Use") }
                }
            }
            FilledTonalButton(
                onClick = { scope.launch { busy = true; message = sources.updateWeatherNow() ?: "Updated just now."; busy = false } },
                enabled = !busy,
            ) { Text(if (busy) "Updating…" else "Update now") }
            (message ?: online.error.takeIf { it.isNotBlank() })?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            }
            Text("It updates by itself about every hour.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        androidx.compose.material3.HorizontalDivider(Modifier.padding(vertical = 6.dp))
        Text(
            "Or type today's weather in °C. Weather apps that share with Gadgetbridge can also send it.",
            style = MaterialTheme.typography.bodySmall,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val num = KeyboardOptions(keyboardType = KeyboardType.Number)
            OutlinedTextField(temp, { temp = it }, Modifier.weight(1f), label = { Text("Now") }, singleLine = true, keyboardOptions = num)
            OutlinedTextField(high, { high = it }, Modifier.weight(1f), label = { Text("High") }, singleLine = true, keyboardOptions = num)
            OutlinedTextField(low, { low = it }, Modifier.weight(1f), label = { Text("Low") }, singleLine = true, keyboardOptions = num)
        }
        OutlinedTextField(sky, { sky = it }, Modifier.fillMaxWidth(), label = { Text("Sky (e.g. Sunny)") }, singleLine = true)
        OutlinedTextField(city, { city = it }, Modifier.fillMaxWidth(), label = { Text("City (optional)") }, singleLine = true)
        FilledTonalButton(
            onClick = { temp.toDoubleOrNull()?.let { sources.setManualWeather(it, high.toDoubleOrNull(), low.toDoubleOrNull(), sky.trim(), city.trim()) } },
            enabled = temp.toDoubleOrNull() != null,
        ) { Text("Save weather") }
    }
}

@Composable
fun StepsSource() {
    val sources = LocalDataSources.current ?: return
    val status = sources.status.collectAsState().value[DataSource.Steps] ?: return
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { sources.refresh() }
    val canAsk = android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q
    SourceCard("Steps", status.detail, status.connected, if (status.connected || !canAsk) null else {
        { FilledTonalButton(onClick = { ask.launch(Manifest.permission.ACTIVITY_RECOGNITION) }) { Text("Allow step counting") } }
    })
}

/** Picks a city's time for world clocks; "Here" is the phone's own time. */
@Composable
private fun ZonePicker(zone: String?, onPick: (String?) -> Unit) {
    Text("Time zone", style = MaterialTheme.typography.labelLarge)
    androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        item { androidx.compose.material3.FilterChip(selected = zone == null, onClick = { onPick(null) }, label = { Text("Here") }) }
        items(dev.widgetmaker.model.Places.cities.distinctBy { it.zone }.size) { i ->
            val city = dev.widgetmaker.model.Places.cities.distinctBy { it.zone }[i]
            androidx.compose.material3.FilterChip(selected = zone == city.zone, onClick = { onPick(city.zone) }, label = { Text(city.name) })
        }
    }
}

/** Where sunrise and sunset are for: the time zone's city, or one the user picks. */
@Composable
fun SunSource() {
    val sources = LocalDataSources.current ?: return
    val status = sources.status.collectAsState().value[DataSource.Sun]
    SourceCard("Sunrise and sunset", status?.detail ?: sources.place().name, true, null)
    Text("Place", style = MaterialTheme.typography.labelLarge)
    val current = sources.place()
    androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        item {
            androidx.compose.material3.FilterChip(selected = sources.placeIsAuto, onClick = { sources.setPlace(null) }, label = { Text("Automatic") })
        }
        items(dev.widgetmaker.model.Places.cities.size) { i ->
            val city = dev.widgetmaker.model.Places.cities[i]
            androidx.compose.material3.FilterChip(
                selected = !sources.placeIsAuto && current.name == city.name,
                onClick = { sources.setPlace(city) }, label = { Text(city.name) },
            )
        }
    }
}

/** Screen time needs "Usage access", a switch in Settings. */
@Composable
fun ScreenTimeSource() {
    val sources = LocalDataSources.current ?: return
    val status = sources.status.collectAsState().value[DataSource.ScreenTime] ?: return
    val ctx = androidx.compose.ui.platform.LocalContext.current
    SourceCard("Screen time", status.detail, status.connected, if (status.connected) null else {
        { FilledTonalButton(onClick = { runCatching { ctx.startActivity(sources.usageAccessIntent()) } }) { Text("Open Usage access") } }
    })
}
