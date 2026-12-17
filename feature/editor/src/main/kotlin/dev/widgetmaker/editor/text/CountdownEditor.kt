package dev.widgetmaker.editor.text

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.widgetmaker.editor.panels.Segmented
import dev.widgetmaker.model.CountdownEvent
import dev.widgetmaker.model.CountdownField
import dev.widgetmaker.model.CountdownUnit
import dev.widgetmaker.model.Countdowns
import dev.widgetmaker.model.DataFormat

/** The event a countdown counts to: its name, then its date and time, each opening the phone's own picker. */
@Composable
fun CountdownEventEditor(event: CountdownEvent, onChange: (CountdownEvent) -> Unit) {
    val context = LocalContext.current
    val at = event.time
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            event.name, { onChange(event.copy(name = it)) }, Modifier.fillMaxWidth(),
            label = { Text("Counting down to") }, singleLine = true,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = {
                android.app.DatePickerDialog(context, { _, y, m, d ->
                    onChange(event.copy(at = at.withYear(y).withMonth(m + 1).withDayOfMonth(d).toString()))
                }, at.year, at.monthValue - 1, at.dayOfMonth).show()
            }, modifier = Modifier.weight(1f)) { Text(DataFormat.dateTime(at, "d MMM yyyy")) }
            OutlinedButton(onClick = {
                android.app.TimePickerDialog(context, { _, h, min ->
                    onChange(event.copy(at = at.withHour(h).withMinute(min).toString()))
                }, at.hour, at.minute, android.text.format.DateFormat.is24HourFormat(context)).show()
            }) { Text(DataFormat.dateTime(at, if (android.text.format.DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm a")) }
        }
    }
}

/**
 * "What are you counting down to?" when a countdown design (or a gauge set to count down) is added.
 * With [askUnit], it asks whether the gauge runs over days, hours or minutes;
 * otherwise it asks how the design splits the time left ([CountdownUnit]).
 */
@Composable
fun CountdownDialog(askUnit: Boolean, onDismiss: () -> Unit, onDone: (CountdownEvent, CountdownField, CountdownUnit) -> Unit) {
    var event by remember { mutableStateOf(CountdownEvent.newYear()) }
    var unit by remember { mutableStateOf(CountdownField.Days) }
    var split by remember { mutableStateOf(CountdownUnit.Full) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("What are you counting down to?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                CountdownEventEditor(event) { event = it }
                if (!askUnit) {
                    Text("Count in", style = MaterialTheme.typography.labelLarge)
                    Segmented(listOf(CountdownUnit.Full to "All", CountdownUnit.Days to "Days", CountdownUnit.Hours to "Hours", CountdownUnit.Minutes to "Mins"), split) { split = it }
                    Text(
                        (if (split == CountdownUnit.Full) "Months, days, hours and minutes. " else "") + "Right now: " + Countdowns.describe(event, split) + ".",
                        style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (askUnit) {
                    Text("The gauge shows", style = MaterialTheme.typography.labelLarge)
                    Segmented(listOf(CountdownField.Days to "Days", CountdownField.Hours to "Hours", CountdownField.Minutes to "Minutes"), unit) { unit = it }
                    Text(
                        when (unit) {
                            CountdownField.Days -> "Full now, empty on the day."
                            CountdownField.Hours -> "Hours left in the day count, 24 to 0."
                            else -> "Minutes left in the hour count, 60 to 0."
                        },
                        style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = { onDone(event.copy(name = event.name.ifBlank { "Event" }), unit, split) }) { Text("Done") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
