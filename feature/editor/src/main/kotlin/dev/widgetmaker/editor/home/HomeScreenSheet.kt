package dev.widgetmaker.editor.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.widgetmaker.editor.LocalHomeScreenHost

/** "Home screen" status: placed copies, redraw cadence, exact-clock access, and add-to-home-screen. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreenSheet(onDismiss: () -> Unit) {
    val host = LocalHomeScreenHost.current ?: return
    val ctx = LocalContext.current
    val status by host.status.collectAsState()
    LaunchedEffect(Unit) { host.refresh() }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.padding(horizontal = 20.dp).navigationBarsPadding().padding(bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Home screen", style = MaterialTheme.typography.titleMedium)
            Card(
                if (status.placed == 0) "Not on your home screen yet" else "On your home screen (${status.placed})",
                if (status.placed == 0) "Add it, then resize it like any widget. It redraws to fit." else "Long-press the widget and choose its settings to switch between Fit and Fill.",
            ) {
                if (status.canPin) FilledTonalButton(onClick = { host.pinWidget() }) { Text(if (status.placed == 0) "Add to home screen" else "Add another") }
            }
            Card("Updates", status.cadence) {
                if (!status.exactTicks) {
                    Text(
                        "Your clock may run up to a few minutes late. Allow “Alarms & reminders” to keep it exact. " +
                            "It still never wakes your phone, so it won't drain the battery.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    host.exactAlarmSettings()?.let { intent ->
                        FilledTonalButton(onClick = { runCatching { ctx.startActivity(intent) } }) { Text("Allow exact clock") }
                    }
                }
            }
        }
    }
}

@Composable
private fun Card(title: String, body: String, extra: @Composable () -> Unit = {}) {
    Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.labelLarge)
            Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            extra()
        }
    }
}
