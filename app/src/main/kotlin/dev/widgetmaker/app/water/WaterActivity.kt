package dev.widgetmaker.app.water

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.widgetmaker.app.widget.StudioWidgetProvider
import dev.widgetmaker.editor.theme.StudioTheme
import dev.widgetmaker.model.Water
import dev.widgetmaker.model.WaterMode
import dev.widgetmaker.model.WaterPlan
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * The popup a water widget opens over the home screen: today's amount, then the two ways to be
 * reminded (to reach a daily goal, or every so often), the glass size and the hours.
 */
class WaterActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            StudioTheme(dark = true) {
                Box(
                    Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f))
                        .clickable(remember { MutableInteractionSource() }, null) { finish() },
                    contentAlignment = Alignment.BottomCenter,
                ) { WaterCard(WaterLog.get(applicationContext), onDone = ::finish) }
            }
        }
    }

    override fun finish() {
        super.finish()
        @Suppress("DEPRECATION") overridePendingTransition(0, android.R.anim.fade_out)
    }

    companion object {
        fun intent(context: Context): Intent = Intent(context, WaterActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WaterCard(log: WaterLog, onDone: () -> Unit) {
    val context = LocalContext.current
    // Edited here and saved by the button, so a half-typed goal never reaches the widget.
    var plan by remember { mutableStateOf(log.plan) }
    var goalText by remember { mutableStateOf(Water.plainLitres(plan.goalMl)) }
    var drunk by remember { mutableIntStateOf(log.drunkMl) }
    val wasOn = remember { log.plan.on }
    val typed = Water.parseLitres(goalText)
    val goalOk = typed != null && Water.goalOk(typed)
    val dim = MaterialTheme.colorScheme.onSurfaceVariant

    fun save(on: Boolean) {
        WaterReminders.save(context, plan.copy(on = on))
        onDone()
    }
    // Reminders are notifications. Saved either way; if they're refused the popup says so next time.
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { save(true) }
    val allowed = remember { context.getSystemService(NotificationManager::class.java).areNotificationsEnabled() }

    Surface(
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.statusBarsPadding().widthIn(max = 520.dp).fillMaxWidth().clickable(remember { MutableInteractionSource() }, null) {},
    ) {
        Column(
            Modifier.navigationBarsPadding().imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Water today", style = MaterialTheme.typography.titleMedium, color = dim)
                    Text(Water.litres(drunk), style = MaterialTheme.typography.headlineMedium)
                }
                IconButton(enabled = drunk > 0, onClick = { WaterReminders.undo(context); StudioWidgetProvider.refreshAll(context.applicationContext); drunk = log.drunkMl }) { Sign("−", "Take back a glass") }
                FilledTonalButton(onClick = {
                    WaterReminders.drink(context)
                    StudioWidgetProvider.refreshAll(context.applicationContext)
                    drunk = log.drunkMl
                }) { Text("Add ${log.plan.glassMl} ml") }
            }

            Text("Remind me", style = MaterialTheme.typography.titleMedium)
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                listOf(WaterMode.Goal to "By daily goal", WaterMode.Interval to "At an interval").forEachIndexed { i, (mode, label) ->
                    SegmentedButton(plan.mode == mode, { plan = plan.copy(mode = mode) }, SegmentedButtonDefaults.itemShape(i, 2)) { Text(label) }
                }
            }
            if (plan.mode == WaterMode.Interval) {
                Stepper("Every", Water.span(plan.everyMin), { plan = plan.copy(everyMin = plan.everyMin - 15) }, { plan = plan.copy(everyMin = plan.everyMin + 15) },
                    canLess = plan.everyMin > Water.MIN_GAP, canMore = plan.everyMin < Water.MAX_GAP)
            }
            OutlinedTextField(
                value = goalText,
                onValueChange = { v ->
                    goalText = v.filter { it.isDigit() || it == '.' || it == ',' }.take(5)
                    Water.parseLitres(goalText)?.takeIf(Water::goalOk)?.let { plan = plan.copy(goalMl = it) }
                },
                label = { Text("Daily goal") }, suffix = { Text("litres") }, singleLine = true, isError = !goalOk,
                supportingText = {
                    Text(
                        if (goalOk) "WHO figures: about 2.2 L for women and 2.9 L for men, food included. More in heat or hard work."
                        else "Enter ${Water.plainLitres(Water.MIN_GOAL)} to ${Water.plainLitres(Water.MAX_GOAL)} litres, the range in WHO's figures for adults.",
                    )
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
            )

            Column {
                Text("Glass size", style = MaterialTheme.typography.bodyLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Water.glasses.forEach { ml -> FilterChip(plan.glassMl == ml, { plan = plan.copy(glassMl = ml) }, { Text("$ml ml") }) }
                }
            }
            // At least two hours between the first and last reminder, all within one day.
            Column {
                Stepper("From", clock(log, plan.fromMin), { plan = plan.copy(fromMin = plan.fromMin - 30) }, { plan = plan.copy(fromMin = plan.fromMin + 30) },
                    canLess = plan.fromMin > 0, canMore = plan.fromMin + 120 < plan.toMin)
                Stepper("Until", clock(log, plan.toMin), { plan = plan.copy(toMin = plan.toMin - 30) }, { plan = plan.copy(toMin = plan.toMin + 30) },
                    canLess = plan.toMin - 120 > plan.fromMin, canMore = plan.toMin < 23 * 60 + 30)
            }
            Text(summary(plan), style = MaterialTheme.typography.bodyMedium)
            Text("If a doctor has given you a fluid limit, follow that instead.", style = MaterialTheme.typography.bodySmall, color = dim)
            if (wasOn && !allowed) {
                Text("Notifications are off for Widget Studio, so reminders can't show.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                TextButton(onClick = {
                    context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
                    onDone()
                }) { Text("Open notification settings") }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                TextButton(enabled = goalOk, onClick = { save(false) }) { Text(if (wasOn) "Turn off" else "Track only") }
                Button(enabled = goalOk, onClick = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !allowed) ask.launch(Manifest.permission.POST_NOTIFICATIONS) else save(true)
                }) { Text(if (wasOn) "Save" else "Start reminders") }
            }
        }
    }
}

private fun clock(log: WaterLog, min: Int) = log.clock(LocalDate.now().atTime(min / 60, min % 60))

/** What the choices come to, in one line. */
private fun summary(plan: WaterPlan): String = when (plan.mode) {
    WaterMode.Goal -> {
        val glasses = (plan.goalMl + plan.glassMl - 1) / plan.glassMl
        val gap = Water.gap(plan, 0, LocalDateTime.now().toLocalDate().atTime(plan.fromMin / 60, plan.fromMin % 60))
        "$glasses glasses a day, about one every ${Water.span(gap)}. Reminders come closer together if you fall behind, and stop once you reach the goal."
    }
    WaterMode.Interval -> "A reminder every ${Water.span(plan.everyMin)}. Logging a glass starts the wait again."
}

@Composable
private fun Stepper(label: String, value: String, less: () -> Unit, more: () -> Unit, canLess: Boolean, canMore: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        IconButton(onClick = less, enabled = canLess) { Sign("−", "$label, less") }
        Text(value, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center, modifier = Modifier.widthIn(min = 92.dp))
        IconButton(onClick = more, enabled = canMore) { Sign("+", "$label, more") }
    }
}

/** A plus or minus drawn as text, read out as [says]. */
@Composable
private fun Sign(sign: String, says: String) =
    Text(sign, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.clearAndSetSemantics { contentDescription = says })
