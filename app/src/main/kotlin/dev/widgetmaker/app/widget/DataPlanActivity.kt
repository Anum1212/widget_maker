package dev.widgetmaker.app.widget

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.runtime.DisposableEffect
import dev.widgetmaker.app.providers.DataUsage
import dev.widgetmaker.app.providers.PhoneExtras
import dev.widgetmaker.editor.theme.StudioTheme
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * The popup a data gauge opens over the home screen: how much mobile and Wi-Fi data is used,
 * the plan size, a monthly restart, a reset, and (when missing) a way to allow usage access.
 */
class DataPlanActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val usage = DataUsage.get(applicationContext)
        val changed = { StudioWidgetProvider.refreshAll(applicationContext) }
        setContent {
            StudioTheme(dark = true) {
                Box(
                    Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f))
                        .clickable(remember { MutableInteractionSource() }, null) { finish() },
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    PlanCard(usage, changed, onAccess = { startActivity(PhoneExtras(this@DataPlanActivity).usageAccessIntent()) }, onDone = ::finish)
                }
            }
        }
    }

    override fun finish() {
        super.finish()
        @Suppress("DEPRECATION") overridePendingTransition(0, android.R.anim.fade_out)
    }
}

@Composable
private fun PlanCard(usage: DataUsage, changed: () -> Unit, onAccess: () -> Unit, onDone: () -> Unit) {
    // Bumped after each change, and on coming back from Settings, so the numbers read again.
    var version by remember { mutableIntStateOf(0) }
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val obs = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) version++ }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs) }
    }
    // Read off the main thread: asking the phone for its records can take a moment.
    val loaded by androidx.compose.runtime.produceState<Pair<Map<DataUsage.Kind, DataUsage.Reading>, Boolean>?>(null, version) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { usage.read() to usage.hasFullCount }
    }
    val (readings, full) = loaded ?: return
    val bump = { version++; changed() }

    Surface(
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth().widthIn(max = 520.dp).clickable(remember { MutableInteractionSource() }, null) {},
    ) {
        Column(Modifier.navigationBarsPadding().imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 20.dp)) {
            Text("Data used", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(16.dp))
            Section(usage, readings.getValue(DataUsage.Kind.Mobile), "Mobile data", "Plan size", bump)
            HorizontalDivider(Modifier.padding(vertical = 18.dp))
            Section(usage, readings.getValue(DataUsage.Kind.Wifi), "Wi-Fi", "Gauge full at", bump)
            if (!full) {
                Spacer(Modifier.height(18.dp))
                Text(
                    "Counting only from when the widget was added. Allow usage access so the phone's own records give the full count.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(onClick = onAccess, contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) { Text("Allow usage access") }
            }
            Spacer(Modifier.height(12.dp))
            Button(onClick = onDone, modifier = Modifier.fillMaxWidth()) { Text("Done") }
        }
    }
}

@Composable
private fun Section(usage: DataUsage, r: DataUsage.Reading, title: String, sizeLabel: String, changed: () -> Unit) {
    val day = DateTimeFormatter.ofPattern("d MMM")
    val since = Instant.ofEpochMilli(r.since).atZone(ZoneId.systemDefault()).toLocalDate()
    val from = Instant.ofEpochMilli(r.from).atZone(ZoneId.systemDefault())
    val fromText = if (from.toLocalDate() == java.time.LocalDate.now()) "today at " + from.format(DateTimeFormatter.ofPattern("H:mm")) else from.format(day)
    Row(verticalAlignment = Alignment.Bottom) {
        Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        Text(DataUsage.size(r.gb), style = MaterialTheme.typography.headlineSmall)
    }
    Text(
        "of ${DataUsage.size(r.limitGb.toDouble())}, counting since $fromText",
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(Modifier.height(8.dp))
    LinearProgressIndicator(progress = { (r.percent / 100.0).toFloat() }, modifier = Modifier.fillMaxWidth())
    Spacer(Modifier.height(14.dp))
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        var text by remember(r.kind) { mutableStateOf(trim(r.limitGb)) }
        OutlinedTextField(
            value = text,
            onValueChange = { v ->
                text = v.filter { it.isDigit() || it == '.' }
                text.toFloatOrNull()?.takeIf { it > 0f }?.let { usage.setLimit(r.kind, it); changed() }
            },
            label = { Text(sizeLabel) }, suffix = { Text("GB") }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.width(150.dp),
        )
        OutlinedButton(onClick = { usage.reset(r.kind); changed() }) { Text("Reset count") }
    }
    Spacer(Modifier.height(8.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("Start again every month", style = MaterialTheme.typography.bodyLarge)
            Text("On the ${ordinal(since.dayOfMonth)}, the day this count began", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = r.monthly, onCheckedChange = { usage.setMonthly(r.kind, it); changed() })
    }
}

private fun trim(f: Float): String = if (f % 1f == 0f) f.toInt().toString() else f.toString()

private fun ordinal(n: Int): String = n.toString() + when {
    n % 100 in 11..13 -> "th"
    n % 10 == 1 -> "st"
    n % 10 == 2 -> "nd"
    n % 10 == 3 -> "rd"
    else -> "th"
}
