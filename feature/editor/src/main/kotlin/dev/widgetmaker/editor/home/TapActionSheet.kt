package dev.widgetmaker.editor.home

import android.content.Intent
import android.content.pm.PackageManager
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.LocalDrink
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.VolumeDown
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.LinearScale
import androidx.compose.material.icons.rounded.ToggleOn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import dev.widgetmaker.editor.EditorViewModel
import dev.widgetmaker.model.Layer
import dev.widgetmaker.model.MediaCommand
import dev.widgetmaker.model.TapAction
import dev.widgetmaker.model.SystemTarget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private data class AppEntry(val label: String, val packageName: String, val icon: ImageBitmap?)

/** Plain-English summary of a tap action, used in the sheet and the layer drawer. */
fun TapAction?.describe(appLabel: (String) -> String = { it }): String = when (this) {
    null -> "Nothing"
    is TapAction.LaunchApp -> "Opens ${appLabel(packageName)}"
    is TapAction.ToggleState -> "Switches “$key” on/off"
    is TapAction.Media -> when (command) {
        MediaCommand.PlayPause -> "Play / pause"
        MediaCommand.Next -> "Next song"
        MediaCommand.Previous -> "Previous song"
        MediaCommand.Back10 -> "Back 10 seconds"
        MediaCommand.Forward10 -> "Forward 10 seconds"
        MediaCommand.VolumeUp -> "Volume up"
        MediaCommand.VolumeDown -> "Volume down"
        MediaCommand.Mute -> "Mute / unmute"
        MediaCommand.RingUp -> "Ring volume up"
        MediaCommand.RingDown -> "Ring volume down"
        MediaCommand.SoundMode -> "Sound, vibrate or silent"
    }
    TapAction.OpenEditor -> "Opens Widget Studio"
    TapAction.OpenNote -> "Opens the note"
    TapAction.Seek -> "Opens a slider to move through the song"
    TapAction.DataPlan -> "Opens your data plan: size, reset and usage access"
    TapAction.WaterPlan -> "Opens your water goal and reminders"
    TapAction.WaterDrink -> "Logs a glass of water"
    TapAction.WaterUndo -> "Takes back a glass of water"
    TapAction.NextFact -> "Shows the next fun fact"
    is TapAction.Timer -> when (command) {
        dev.widgetmaker.model.TimerCommand.Toggle -> "Starts or pauses the timer"
        dev.widgetmaker.model.TimerCommand.Reset -> "Resets the timer"
        dev.widgetmaker.model.TimerCommand.Setup -> "Opens the timer setup"
    }
    is TapAction.OpenSystem -> "Opens ${target.label}"
    TapAction.Flashlight -> "Flashlight on / off"
}

/** "When tapped on the home screen…" picker for one layer. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TapActionSheet(layer: Layer, vm: EditorViewModel, onDismiss: () -> Unit) {
    var pickingApp by remember { mutableStateOf(false) }
    var pickingSystem by remember { mutableStateOf(false) }
    val ctx = LocalContext.current
    fun set(a: TapAction?) = vm.setTapAction(a)

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.padding(horizontal = 20.dp).navigationBarsPadding().padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (pickingSystem) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { pickingSystem = false }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
                    Text("Open a phone setting", style = MaterialTheme.typography.titleMedium)
                }
                Text("Android lets apps open these screens, not switch them directly.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                SystemTarget.entries.forEach { t ->
                    Option(Icons.Rounded.Settings, t.label, null, layer.tapAction == TapAction.OpenSystem(t)) { set(TapAction.OpenSystem(t)); pickingSystem = false }
                }
                return@Column
            }
            if (pickingApp) {
                AppPicker(onBack = { pickingApp = false }, onPick = { set(TapAction.LaunchApp(it)); pickingApp = false })
                return@Column
            }
            Text("When “${layer.name}” is tapped", style = MaterialTheme.typography.titleMedium)
            Text("Works on the home screen. In the editor, taps still select layers.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            val current = layer.tapAction
            val appLabel = { pkg: String ->
                runCatching { ctx.packageManager.getApplicationLabel(ctx.packageManager.getApplicationInfo(pkg, 0)).toString() }.getOrDefault(pkg)
            }
            Option(Icons.Rounded.Block, "Nothing", null, current == null) { set(null) }
            Option(
                Icons.Rounded.Apps, "Open an app",
                (current as? TapAction.LaunchApp)?.let { current.describe(appLabel) } ?: "Pick from your apps",
                current is TapAction.LaunchApp,
            ) { pickingApp = true }
            Option(Icons.Rounded.PlayArrow, "Play / pause music", "Works with whichever app is playing", current == TapAction.Media(MediaCommand.PlayPause)) { set(TapAction.Media(MediaCommand.PlayPause)) }
            Option(Icons.Rounded.SkipNext, "Next song", null, current == TapAction.Media(MediaCommand.Next)) { set(TapAction.Media(MediaCommand.Next)) }
            Option(Icons.Rounded.SkipPrevious, "Previous song", null, current == TapAction.Media(MediaCommand.Previous)) { set(TapAction.Media(MediaCommand.Previous)) }
            Option(Icons.Rounded.Replay10, "Back 10 seconds", null, current == TapAction.Media(MediaCommand.Back10)) { set(TapAction.Media(MediaCommand.Back10)) }
            Option(Icons.Rounded.Forward10, "Forward 10 seconds", null, current == TapAction.Media(MediaCommand.Forward10)) { set(TapAction.Media(MediaCommand.Forward10)) }
            Option(Icons.Rounded.LinearScale, "Move through the song", "Opens a slider over the home screen", current == TapAction.Seek) { set(TapAction.Seek) }
            Option(Icons.Rounded.SwapVert, "Data plan", "Set the mobile plan size or reset the data count", current == TapAction.DataPlan) { set(TapAction.DataPlan) }
            Option(Icons.Rounded.WaterDrop, "Water goal", "Set the daily goal and how to be reminded", current == TapAction.WaterPlan) { set(TapAction.WaterPlan) }
            Option(Icons.Rounded.LocalDrink, "Drink a glass", "Adds one glass of water to today", current == TapAction.WaterDrink) { set(TapAction.WaterDrink) }
            Option(Icons.AutoMirrored.Rounded.Undo, "Take back a glass", "Removes one glass of water from today", current == TapAction.WaterUndo) { set(TapAction.WaterUndo) }
            Option(Icons.Rounded.Lightbulb, "Next fun fact", "For designs with a fun fact", current == TapAction.NextFact) { set(TapAction.NextFact) }
            val key = (current as? TapAction.ToggleState)?.key ?: layer.name.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-').ifBlank { "toggle" }
            Option(
                Icons.Rounded.ToggleOn, "Switch on / off",
                "Flips “$key”. Its On/Off chip appears under Insert Data, and rules can react to it.",
                current is TapAction.ToggleState,
            ) { set(TapAction.ToggleState(key)) }
            if (current is TapAction.ToggleState) {
                var text by remember(current.key) { mutableStateOf(current.key) }
                OutlinedTextField(
                    text, { text = it; if (it.isNotBlank()) set(TapAction.ToggleState(it.trim())) },
                    label = { Text("Switch name") }, singleLine = true, modifier = Modifier.fillMaxWidth().padding(start = 48.dp),
                )
            }
            Option(Icons.Rounded.VolumeUp, "Volume up", null, current == TapAction.Media(MediaCommand.VolumeUp)) { set(TapAction.Media(MediaCommand.VolumeUp)) }
            Option(Icons.Rounded.VolumeDown, "Volume down", null, current == TapAction.Media(MediaCommand.VolumeDown)) { set(TapAction.Media(MediaCommand.VolumeDown)) }
            Option(Icons.Rounded.VolumeOff, "Mute / unmute", null, current == TapAction.Media(MediaCommand.Mute)) { set(TapAction.Media(MediaCommand.Mute)) }
            Option(Icons.Rounded.NotificationsActive, "Ring volume up", null, current == TapAction.Media(MediaCommand.RingUp)) { set(TapAction.Media(MediaCommand.RingUp)) }
            Option(Icons.Rounded.Notifications, "Ring volume down", null, current == TapAction.Media(MediaCommand.RingDown)) { set(TapAction.Media(MediaCommand.RingDown)) }
            Option(Icons.Rounded.Vibration, "Sound \u2192 vibrate \u2192 silent", "Each tap moves to the next mode", current == TapAction.Media(MediaCommand.SoundMode)) { set(TapAction.Media(MediaCommand.SoundMode)) }
            Option(Icons.Rounded.FlashlightOn, "Flashlight on / off", null, current == TapAction.Flashlight) { set(TapAction.Flashlight) }
            Option(
                Icons.Rounded.Settings, "Open a phone setting",
                (current as? TapAction.OpenSystem)?.target?.label ?: "Wi-Fi, Bluetooth, volume…",
                current is TapAction.OpenSystem,
            ) { pickingSystem = true }
            Option(Icons.Rounded.Edit, "Open Widget Studio", null, current == TapAction.OpenEditor) { set(TapAction.OpenEditor) }
        }
    }
}

@Composable
private fun Option(icon: ImageVector, title: String, subtitle: String?, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick).padding(vertical = 8.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.labelLarge)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        RadioButton(selected, onClick)
    }
}

@Composable
private fun AppPicker(onBack: () -> Unit, onPick: (String) -> Unit) {
    val ctx = LocalContext.current
    val density = ctx.resources.displayMetrics.density
    val apps by produceState<List<AppEntry>?>(null) {
        value = withContext(Dispatchers.IO) {
            val pm = ctx.packageManager
            val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            pm.queryIntentActivities(launcher, PackageManager.MATCH_ALL)
                .distinctBy { it.activityInfo.packageName }
                .filter { it.activityInfo.packageName != ctx.packageName }
                .map { ri ->
                    AppEntry(
                        ri.loadLabel(pm).toString(), ri.activityInfo.packageName,
                        runCatching { ri.loadIcon(pm).toBitmap((40 * density).toInt(), (40 * density).toInt()).asImageBitmap() }.getOrNull(),
                    )
                }
                .sortedBy { it.label.lowercase() }
        }
    }
    var query by remember { mutableStateOf("") }
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
        Text("Open an app", style = MaterialTheme.typography.titleMedium)
    }
    OutlinedTextField(query, { query = it }, label = { Text("Search apps") }, singleLine = true, modifier = Modifier.fillMaxWidth())
    val list = apps
    if (list == null) {
        Text("Loading apps…", style = MaterialTheme.typography.bodySmall)
        return
    }
    LazyColumn(Modifier.heightIn(max = 420.dp)) {
        items(list.filter { query.isBlank() || it.label.contains(query, ignoreCase = true) }, key = { it.packageName }) { app ->
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { onPick(app.packageName) }.padding(vertical = 8.dp, horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(40.dp)) { app.icon?.let { Image(it, null, Modifier.size(40.dp)) } }
                Spacer(Modifier.width(14.dp))
                Text(app.label, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
