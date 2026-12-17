package dev.widgetmaker.editor.gallery

import android.Manifest
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.Alignment
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.widgetmaker.editor.LocalDataSources
import kotlinx.coroutines.launch

/**
 * Asked once, on the first start: where the weather is for. Every widget shows the same weather,
 * so after this any weather widget the user adds shows real temperatures straight away.
 */
@Composable
fun WeatherSetup() {
    val sources = LocalDataSources.current ?: return
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("first_run", Context.MODE_PRIVATE) }
    val online by sources.onlineWeather.collectAsState()
    var open by remember { mutableStateOf(!prefs.getBoolean(ASKED, false) && !online.enabled) }
    if (!open) return

    var typingCity by remember { mutableStateOf(false) }
    var city by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    fun close() { prefs.edit().putBoolean(ASKED, true).apply(); open = false }

    val askLocation = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            sources.setOnlineWeather(true, true, "")
            close()
        } else {
            typingCity = true
            message = "No location, so type your city instead."
        }
    }

    AlertDialog(
        onDismissRequest = {},
        title = { Text("Weather on your widgets") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    if (typingCity) "Which city's weather should your widgets show?"
                    else "Widgets show the temperature and sky where you are. Only your rough location, or the city you type, goes to Open-Meteo, a free weather service, and to aqicn.org or Open-Meteo for air quality.",
                )
                if (typingCity) {
                    OutlinedTextField(city, { city = it; message = null }, label = { Text("City") }, singleLine = true)
                }
                message?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary) }
                Text(
                    "You can change this later from any weather text in the editor.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            Column(horizontalAlignment = Alignment.End) {
            if (typingCity) {
                TextButton(
                    enabled = city.isNotBlank() && !busy,
                    onClick = {
                        sources.setOnlineWeather(true, false, city.trim())
                        scope.launch {
                            busy = true
                            val error = sources.updateWeatherNow()
                            busy = false
                            if (error == null) close() else message = error
                        }
                    },
                ) { Text(if (busy) "Checking…" else "Use this city") }
            } else {
                TextButton(onClick = { askLocation.launch(Manifest.permission.ACCESS_COARSE_LOCATION) }) { Text("Use my location") }
                TextButton(onClick = { typingCity = true }) { Text("Type a city") }
            }
            TextButton(onClick = ::close) { Text("Not now") }
            }
        },
    )
}

private const val ASKED = "weather_asked"
