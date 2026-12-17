package dev.widgetmaker.editor.text

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.HourglassBottom
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.ToggleOn
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import dev.widgetmaker.editor.LocalDataSnapshot
import dev.widgetmaker.editor.theme.StudioColors
import dev.widgetmaker.model.BatteryField
import dev.widgetmaker.model.CalendarField
import dev.widgetmaker.model.DataRef
import dev.widgetmaker.model.DataSnapshot
import dev.widgetmaker.model.MediaField
import dev.widgetmaker.model.TextSegment
import dev.widgetmaker.model.WeatherField
import dev.widgetmaker.model.label

/**
 * How chips are edited: each chip is stored in the field as one private-use character
 * (U+E000 + index into [chips]). A VisualTransformation draws that character as a colored pill
 * ("Battery 76%"). One backspace deletes the whole chip, and the cursor can never land inside one.
 */
private const val CHIP_BASE = 0xE000

private fun isChip(c: Char) = c.code in CHIP_BASE until CHIP_BASE + 0x0FFF

internal fun encode(segments: List<TextSegment>): Pair<String, List<DataRef>> {
    val chips = mutableListOf<DataRef>()
    val sb = StringBuilder()
    for (s in segments) when (s) {
        is TextSegment.Plain -> sb.append(s.text.filterNot(::isChip))
        is TextSegment.Chip -> { sb.append((CHIP_BASE + chips.size).toChar()); chips += s.data }
    }
    return sb.toString() to chips
}

internal fun decode(text: String, chips: List<DataRef>): List<TextSegment> {
    val out = mutableListOf<TextSegment>()
    val run = StringBuilder()
    fun flush() { if (run.isNotEmpty()) { out += TextSegment.Plain(run.toString()); run.clear() } }
    for (c in text) {
        if (isChip(c)) {
            val ref = chips.getOrNull(c.code - CHIP_BASE) ?: continue
            flush(); out += TextSegment.Chip(ref)
        } else run.append(c)
    }
    flush()
    return out
}

fun DataRef.chipColor(): Color = when (this) {
    is DataRef.Time -> StudioColors.ChipTime
    is DataRef.Date -> StudioColors.ChipDate
    is DataRef.Battery -> StudioColors.ChipBattery
    is DataRef.Weather -> StudioColors.ChipWeather
    is DataRef.NowPlaying -> StudioColors.ChipMedia
    is DataRef.Calendar -> StudioColors.ChipCalendar
    is DataRef.Device -> StudioColors.ChipState
    DataRef.Steps -> StudioColors.ChipSteps
    is DataRef.WidgetState -> StudioColors.ChipState
    is DataRef.Alarm -> StudioColors.ChipTime
    is DataRef.Sun -> StudioColors.ChipWeather
    DataRef.ScreenTime -> StudioColors.ChipSteps
    is DataRef.Countdown -> StudioColors.ChipCalendar
    is DataRef.Timer -> StudioColors.ChipTime
}

fun DataRef.icon(): ImageVector = when (this) {
    is DataRef.Time -> Icons.Rounded.Schedule
    is DataRef.Date -> Icons.Rounded.CalendarToday
    is DataRef.Battery -> Icons.Rounded.BatteryStd
    is DataRef.Weather -> Icons.Rounded.WbSunny
    is DataRef.NowPlaying -> Icons.Rounded.MusicNote
    is DataRef.Calendar -> Icons.Rounded.Event
    is DataRef.Device -> Icons.Rounded.Tune
    DataRef.Steps -> Icons.AutoMirrored.Rounded.DirectionsWalk
    is DataRef.WidgetState -> Icons.Rounded.ToggleOn
    is DataRef.Alarm -> Icons.Rounded.Alarm
    is DataRef.Sun -> Icons.Rounded.WbTwilight
    DataRef.ScreenTime -> Icons.Rounded.PhoneAndroid
    is DataRef.Countdown -> Icons.Rounded.HourglassBottom
    is DataRef.Timer -> Icons.Rounded.Alarm
}

private class ChipTransformation(private val chips: List<DataRef>, private val data: DataSnapshot) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val o2t = IntArray(text.length + 1)
        val t2o = mutableListOf<Int>()
        val out = buildAnnotatedString {
            text.text.forEachIndexed { i, c ->
                o2t[i] = length
                val ref = if (isChip(c)) chips.getOrNull(c.code - CHIP_BASE) else null
                if (ref != null) {
                    val label = " ${ref.label} ${data.resolve(ref).text} "
                    withStyle(SpanStyle(background = ref.chipColor().copy(alpha = 0.28f), color = ref.chipColor(), fontWeight = FontWeight.SemiBold)) { append(label) }
                    repeat(label.length) { k -> t2o += if (k == 0) i else i + 1 }
                } else {
                    append(c)
                    t2o += i
                }
            }
            o2t[text.length] = length
        }
        t2o += text.length
        return TransformedText(out, object : OffsetMapping {
            override fun originalToTransformed(offset: Int) = o2t[offset.coerceIn(0, text.length)]
            override fun transformedToOriginal(offset: Int) = t2o[offset.coerceIn(0, t2o.lastIndex)]
        })
    }
}

/** The chips offered in the Insert Data bar. */
val InsertableData: List<DataRef> = listOf(
    DataRef.Time("HH:mm"),
    DataRef.Time("h:mm a"),
    DataRef.Date("EEE, MMM d"),
    DataRef.Battery(BatteryField.Percent),
    DataRef.Steps,
    DataRef.Weather(WeatherField.Temperature),
    DataRef.NowPlaying(MediaField.Title),
    DataRef.NowPlaying(MediaField.Artist),
    DataRef.Calendar(CalendarField.Title),
    DataRef.Calendar(CalendarField.When),
    DataRef.Weather(WeatherField.Condition),
    DataRef.Date("EEEE"),
    DataRef.Date("EEE"),
    DataRef.Date("shift:+1d:EEEE"),
    DataRef.Date("shift:+1d:EEE"),
    DataRef.Date("MMMM"),
    DataRef.Date("yyyy"),
    DataRef.NowPlaying(MediaField.Position),
    DataRef.Time("h:mm a", "America/New_York"),
    DataRef.Alarm(dev.widgetmaker.model.AlarmField.Time),
    DataRef.Sun(dev.widgetmaker.model.SunField.Sunrise),
    DataRef.Sun(dev.widgetmaker.model.SunField.Sunset),
    DataRef.Sun(dev.widgetmaker.model.SunField.DaylightLeft),
    DataRef.ScreenTime,
    DataRef.Countdown(dev.widgetmaker.model.CountdownEvent.newYear(), dev.widgetmaker.model.CountdownField.Left),
    DataRef.Countdown(dev.widgetmaker.model.CountdownEvent.newYear(), dev.widgetmaker.model.CountdownField.Days),
    DataRef.Timer(dev.widgetmaker.model.TimerField.Left),
)

/**
 * Plain text and live data chips in one field, with an "Insert Data" bar underneath.
 * The chips already in the text are listed too; tap one to change its format (12/24-hour, date style, units).
 */
@Composable
fun ChipTextField(
    segments: List<TextSegment>,
    onChange: (List<TextSegment>) -> Unit,
    focusRequest: Int = 0,
    modifier: Modifier = Modifier,
    /** Project-specific chips, such as on/off switches set up as tap actions. */
    extraData: List<DataRef> = emptyList(),
) {
    val data = LocalDataSnapshot.current
    val (initialText, initialChips) = remember { encode(segments) }
    var chips by remember { mutableStateOf(initialChips) }
    var value by remember { mutableStateOf(TextFieldValue(initialText, TextRange(initialText.length))) }
    var formatting by remember { mutableStateOf<Int?>(null) }

    // Pick up outside changes (undo, or another layer selected) without fighting the user's typing.
    LaunchedEffect(segments) {
        if (decode(value.text, chips) != segments) {
            val (t, c) = encode(segments)
            chips = c
            value = TextFieldValue(t, TextRange(t.length))
        }
    }
    val focus = remember { FocusRequester() }
    LaunchedEffect(focusRequest) { if (focusRequest > 0) runCatching { focus.requestFocus() } }

    fun insert(ref: DataRef) {
        val newChips = chips + ref
        val ch = (CHIP_BASE + newChips.lastIndex).toChar().toString()
        val sel = value.selection
        val t = value.text.replaceRange(sel.min, sel.max, ch)
        chips = newChips
        value = TextFieldValue(t, TextRange(sel.min + 1))
        onChange(decode(t, newChips))
    }

    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
            value = value,
            onValueChange = { v -> value = v; onChange(decode(v.text, chips)) },
            visualTransformation = remember(chips, data) { ChipTransformation(chips, data) },
            modifier = Modifier.fillMaxWidth().focusRequester(focus),
            placeholder = { Text("Type text, then add live data below") },
            shape = MaterialTheme.shapes.medium,
        )
        // Chips in the text, in reading order, keyed by their index in [chips].
        val present = value.text.filter(::isChip).map { it.code - CHIP_BASE }.filter { it in chips.indices }
        if (present.isNotEmpty()) {
            Text("In this text · tap to change the format", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(present) { idx -> DataChip(chips[idx], data, onClick = { formatting = idx }) }
            }
        }
        Text("Insert Data", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(extraData + InsertableData) { ref -> DataChip(ref, data, onClick = { insert(ref) }) }
        }
    }

    formatting?.let { idx ->
        val ref = chips.getOrNull(idx) ?: return@let
        ChipFormatSheet(
            ref = ref,
            onChange = { updated ->
                val newChips = chips.toMutableList().also { it[idx] = updated }
                chips = newChips
                onChange(decode(value.text, newChips))
            },
            onDismiss = { formatting = null },
        )
    }
}

@Composable
fun DataChip(ref: DataRef, data: DataSnapshot, onClick: () -> Unit) {
    AssistChip(
        onClick = onClick,
        label = { Text("${ref.label}  ${data.resolve(ref).text}", maxLines = 1) },
        leadingIcon = { Box(Modifier.size(20.dp).padding(1.dp)) { Icon(ref.icon(), null, tint = ref.chipColor()) } },
        shape = CircleShape,
        colors = AssistChipDefaults.assistChipColors(containerColor = ref.chipColor().copy(alpha = 0.14f)),
        border = null,
    )
}
