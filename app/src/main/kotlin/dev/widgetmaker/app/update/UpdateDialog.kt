package dev.widgetmaker.app.update

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/** Offers a newer release, shows the download, and reports anything that went wrong. */
@Composable
fun UpdateDialog() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state by AppUpdater.state.collectAsState()
    when (val s = state) {
        AppUpdater.State.Idle -> Unit
        is AppUpdater.State.Available -> {
            // Read again whenever the app comes back, e.g. from the "install unknown apps" setting.
            var resumed by remember { mutableIntStateOf(0) }
            @Suppress("DEPRECATION") val owner = androidx.compose.ui.platform.LocalLifecycleOwner.current
            DisposableEffect(owner) {
                val obs = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) resumed++ }
                owner.lifecycle.addObserver(obs)
                onDispose { owner.lifecycle.removeObserver(obs) }
            }
            val canInstall = remember(resumed) { context.packageManager.canRequestPackageInstalls() }
            AlertDialog(
                onDismissRequest = AppUpdater::dismiss,
                title = { Text("Update to ${s.release.version}") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("You have ${AppUpdater.installedVersion(context)}.", style = MaterialTheme.typography.bodyMedium)
                        if (s.release.notes.isNotBlank()) Text(
                            s.release.notes.lines().filterNot { it.contains("Generated with") }.joinToString("\n").replace("**", "").trim(),
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.heightIn(max = 280.dp).verticalScroll(rememberScrollState()),
                        )
                        if (!canInstall) Text(
                            "First allow Widget Studio to install apps, then come back and tap Update.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary,
                        )
                    }
                },
                confirmButton = {
                    if (canInstall) TextButton(onClick = { scope.launch { AppUpdater.update(context, s.release) } }) { Text("Update") }
                    else TextButton(onClick = {
                        context.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}")))
                    }) { Text("Allow") }
                },
                dismissButton = { TextButton(onClick = AppUpdater::dismiss) { Text("Later") } },
            )
        }
        is AppUpdater.State.Downloading -> AlertDialog(
            onDismissRequest = {},
            title = { Text("Downloading ${s.release.version}") },
            text = { LinearProgressIndicator(progress = { s.progress }, modifier = Modifier.fillMaxWidth()) },
            confirmButton = {},
        )
        AppUpdater.State.Installing -> AlertDialog(
            onDismissRequest = AppUpdater::dismiss,
            title = { Text("Installing") },
            text = { Text("Confirm the update when Android asks. The app restarts when it's done.") },
            confirmButton = { TextButton(onClick = AppUpdater::dismiss) { Text("Hide") } },
        )
        is AppUpdater.State.Failed -> AlertDialog(
            onDismissRequest = AppUpdater::dismiss,
            title = { Text("Update didn't install") },
            text = { Text(s.message) },
            confirmButton = { TextButton(onClick = AppUpdater::dismiss) { Text("OK") } },
        )
    }
}
