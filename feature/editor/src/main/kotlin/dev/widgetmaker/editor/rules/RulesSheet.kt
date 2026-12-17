package dev.widgetmaker.editor.rules

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import dev.widgetmaker.editor.EditorState
import dev.widgetmaker.editor.EditorViewModel
import dev.widgetmaker.editor.LocalDataSnapshot
import dev.widgetmaker.editor.panels.InfoTip
import dev.widgetmaker.editor.panels.LabeledSlider
import dev.widgetmaker.editor.panels.Segmented
import dev.widgetmaker.editor.panels.SwatchRow
import dev.widgetmaker.editor.panels.toArgb32
import dev.widgetmaker.editor.panels.toColor
import dev.widgetmaker.editor.text.chipColor
import dev.widgetmaker.editor.text.icon
import dev.widgetmaker.model.Argb
import dev.widgetmaker.model.BatteryField
import dev.widgetmaker.model.CalendarField
import dev.widgetmaker.model.CompareOp
import dev.widgetmaker.model.Condition
import dev.widgetmaker.model.DataRef
import dev.widgetmaker.model.DataSnapshot
import dev.widgetmaker.model.DataValue
import dev.widgetmaker.model.Effect
import dev.widgetmaker.model.Fill
import dev.widgetmaker.model.Layer
import dev.widgetmaker.model.MediaField
import dev.widgetmaker.model.Operand
import dev.widgetmaker.model.RuleEngine
import dev.widgetmaker.model.VisualRule
import dev.widgetmaker.model.WeatherField
import dev.widgetmaker.model.newId
import dev.widgetmaker.model.ruleLabel
import kotlin.math.roundToInt

// ---- What a condition can test ----------------------------------------------------------------

private enum class ValueKind { Number, Bool, Text }

private fun DataRef.kind(): ValueKind = when (this) {
    is DataRef.Battery -> if (field == BatteryField.Percent) ValueKind.Number else ValueKind.Bool
    is DataRef.Time -> ValueKind.Number
    is DataRef.Weather -> if (field == WeatherField.Condition) ValueKind.Text else ValueKind.Number
    is DataRef.NowPlaying -> if (field == MediaField.IsPlaying) ValueKind.Bool else ValueKind.Text
    is DataRef.Calendar -> if (field == CalendarField.MinutesUntil) ValueKind.Number else ValueKind.Text
    is DataRef.WidgetState -> ValueKind.Bool
    is DataRef.Date -> ValueKind.Text
    DataRef.Steps -> ValueKind.Number
    is DataRef.Device -> when {
        field.sample.bool != null -> ValueKind.Bool
        field.sample.number != null -> ValueKind.Number
        else -> ValueKind.Text
    }
    is DataRef.Alarm -> when (field) { dev.widgetmaker.model.AlarmField.IsSet -> ValueKind.Bool; dev.widgetmaker.model.AlarmField.When -> ValueKind.Number; else -> ValueKind.Text }
    is DataRef.Sun -> when (field) { dev.widgetmaker.model.SunField.IsDay -> ValueKind.Bool; dev.widgetmaker.model.SunField.DayProgress, dev.widgetmaker.model.SunField.DaylightLeft, dev.widgetmaker.model.SunField.MoonLight -> ValueKind.Number; else -> ValueKind.Text }
    DataRef.ScreenTime -> ValueKind.Number
    is DataRef.Countdown -> if (field == dev.widgetmaker.model.CountdownField.Name || field == dev.widgetmaker.model.CountdownField.When) ValueKind.Text else ValueKind.Number
    is DataRef.Timer -> when (field) {
        dev.widgetmaker.model.TimerField.Running -> ValueKind.Bool
        dev.widgetmaker.model.TimerField.Status, dev.widgetmaker.model.TimerField.Turns -> ValueKind.Text
        else -> ValueKind.Number
    }
}

/** The data a rule can react to, in the order the picker shows them. */
private val RuleData: List<DataRef> = listOf(
    DataRef.Battery(BatteryField.Percent),
    DataRef.Battery(BatteryField.Charging),
    DataRef.Time("HH:mm"),
    DataRef.Weather(WeatherField.Temperature),
    DataRef.Weather(WeatherField.Condition),
    DataRef.Weather(WeatherField.Sky),
    DataRef.NowPlaying(MediaField.IsPlaying),
    DataRef.NowPlaying(MediaField.Title),
    DataRef.Steps,
    DataRef.Device(dev.widgetmaker.model.DeviceField.WifiOn),
    DataRef.Device(dev.widgetmaker.model.DeviceField.DoNotDisturb),
    DataRef.Device(dev.widgetmaker.model.DeviceField.RingerMode),
    DataRef.Device(dev.widgetmaker.model.DeviceField.DarkMode),
    DataRef.Device(dev.widgetmaker.model.DeviceField.BluetoothOn),
    DataRef.Calendar(CalendarField.MinutesUntil),
    DataRef.Calendar(CalendarField.Title),
    DataRef.Date("EEEE"),
)

private fun opsFor(k: ValueKind): List<CompareOp> = when (k) {
    ValueKind.Number -> listOf(CompareOp.Less, CompareOp.LessOrEqual, CompareOp.Greater, CompareOp.GreaterOrEqual, CompareOp.Equals, CompareOp.NotEquals)
    ValueKind.Bool -> listOf(CompareOp.Equals, CompareOp.NotEquals)
    ValueKind.Text -> listOf(CompareOp.Equals, CompareOp.NotEquals, CompareOp.Contains)
}

private fun opLabel(op: CompareOp, k: ValueKind) = when {
    k == ValueKind.Bool && op == CompareOp.Equals -> "is"
    k == ValueKind.Bool && op == CompareOp.NotEquals -> "is not"
    k == ValueKind.Text && op == CompareOp.Equals -> "is"
    k == ValueKind.Text && op == CompareOp.NotEquals -> "is not"
    else -> op.symbol
}

private fun defaultCompare(ref: DataRef): Condition.Compare = when (ref.kind()) {
    ValueKind.Number -> Condition.Compare(
        ref, CompareOp.Less,
        Operand.Number(
            when (ref) {
                is DataRef.Time -> 18.0
                is DataRef.Weather -> 10.0
                is DataRef.Calendar -> 15.0
                else -> 20.0
            },
        ),
    )
    ValueKind.Bool -> Condition.Compare(ref, CompareOp.Equals, Operand.Bool(true))
    ValueKind.Text -> Condition.Compare(ref, CompareOp.Contains, Operand.Text(if (ref is DataRef.Date) "Saturday" else ""))
}

/** The UI edits one level: all/any of a list of comparisons. Deeper trees are shown read-only. */
private data class Flat(val any: Boolean, val parts: List<Condition.Compare>)

private fun Condition.flatten(): Flat? = when (this) {
    is Condition.Compare -> Flat(false, listOf(this))
    is Condition.AllOf -> conditions.filterIsInstance<Condition.Compare>().takeIf { it.size == conditions.size }?.let { Flat(false, it) }
    is Condition.AnyOf -> conditions.filterIsInstance<Condition.Compare>().takeIf { it.size == conditions.size }?.let { Flat(true, it) }
    is Condition.Not -> null
}

private fun Flat.toCondition(): Condition = when {
    parts.size == 1 -> parts.single()
    any -> Condition.AnyOf(parts)
    else -> Condition.AllOf(parts)
}

// ---- What a rule can change --------------------------------------------------------------------

private enum class EffectKind(val label: String) {
    Color("Change color"), Outline("Outline color"), Fade("Fade"), Visibility("Show or hide"), Rotate("Rotate"), Move("Move")
}

private fun Effect.kind(): EffectKind = when (this) {
    is Effect.SetFill -> EffectKind.Color
    is Effect.SetStrokeColor -> EffectKind.Outline
    is Effect.SetOpacity -> EffectKind.Fade
    is Effect.SetVisible -> EffectKind.Visibility
    is Effect.SetRotation -> EffectKind.Rotate
    is Effect.Offset -> EffectKind.Move
}

private fun EffectKind.default(): Effect = when (this) {
    EffectKind.Color -> Effect.SetFill(Fill.Solid(Argb.hex(0xFFFF5252)))
    EffectKind.Outline -> Effect.SetStrokeColor(Argb.hex(0xFFFF5252))
    EffectKind.Fade -> Effect.SetOpacity(0.4f)
    EffectKind.Visibility -> Effect.SetVisible(false)
    EffectKind.Rotate -> Effect.SetRotation(15f)
    EffectKind.Move -> Effect.Offset(0f, 8f)
}

private fun kindsFor(layer: Layer): List<EffectKind> = when (layer) {
    is Layer.Shape, is Layer.Text -> EffectKind.entries
    is Layer.Progress -> EffectKind.entries - EffectKind.Outline
    else -> EffectKind.entries - EffectKind.Color - EffectKind.Outline
}

// ---- Sheet ---------------------------------------------------------------------------------------

/**
 * The visual rule builder: "If [Battery %] [<] [20] → [Change color] [red]".
 * Live preview controls let the user try values without waiting for them to happen.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RulesSheet(layer: Layer, state: EditorState, vm: EditorViewModel, onDismiss: () -> Unit) {
    val rules = layer.rules
    fun update(i: Int, r: VisualRule, key: String? = null) = vm.setRules(rules.mapIndexed { j, old -> if (j == i) r else old }, key)
    // On/off switches (from "Switch on/off" tap actions) can drive rules too.
    val dataOptions = RuleData + dev.widgetmaker.model.DataUsage.toggleKeys(state.project).map { DataRef.WidgetState(it) }

    ModalBottomSheet(
        onDismissRequest = { vm.clearPreview(); onDismiss() },
        // Opens at half height so the widget stays in view while you try values. Drag up for more room.
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false),
        scrimColor = Color.Black.copy(alpha = 0.15f), // keep the widget visible so changes can be seen
    ) {
        Column(
            Modifier.padding(horizontal = 20.dp).navigationBarsPadding().padding(bottom = 16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Rules for ${layer.name}", style = MaterialTheme.typography.titleMedium)
                InfoTip("Rules", "Rules change how this layer looks when something happens, for example turning red when the battery is low.")
            }
            if (rules.isEmpty()) {
                Text(
                    "No rules yet. Add one to make this layer react to live data.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            // First, so it stays in reach while the sheet is half open over the widget.
            if (rules.isNotEmpty()) PreviewControls(rules, state, vm)
            rules.forEachIndexed { i, rule ->
                RuleCard(
                    index = i, rule = rule, layer = layer, dataOptions = dataOptions,
                    onChange = { r, key -> update(i, r, key) },
                    onDelete = { vm.setRules(rules.filterIndexed { j, _ -> j != i }) },
                )
            }
            FilledTonalButton(onClick = {
                val effect = (kindsFor(layer).first()).default()
                vm.setRules(rules + VisualRule(newId(), defaultCompare(RuleData.first()), listOf(effect)))
            }) {
                Icon(Icons.Rounded.Add, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Add rule")
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RuleCard(index: Int, rule: VisualRule, layer: Layer, dataOptions: List<DataRef>, onChange: (VisualRule, String?) -> Unit, onDelete: () -> Unit) {
    val data = LocalDataSnapshot.current
    val matches = rule.enabled && RuleEngine.evaluate(rule.condition, data)
    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Rule ${index + 1}", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                Text(
                    if (matches) "● Active now" else "○ Not active",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (matches) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.width(8.dp))
                Switch(rule.enabled, { onChange(rule.copy(enabled = it), null) })
                IconButton(onClick = onDelete) { Icon(Icons.Rounded.DeleteOutline, "Delete rule") }
            }

            // IF
            val flat = rule.condition.flatten()
            if (flat == null) {
                Text("This rule has an advanced condition that can't be edited here yet.", style = MaterialTheme.typography.bodySmall)
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("If", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    if (flat.parts.size > 1) {
                        Spacer(Modifier.width(12.dp))
                        Box(Modifier.width(180.dp)) {
                            Segmented(listOf(false to "all match", true to "any match"), flat.any) { onChange(rule.copy(condition = flat.copy(any = it).toCondition()), null) }
                        }
                    }
                }
                flat.parts.forEachIndexed { ci, c ->
                    ConditionRow(
                        dataOptions,
                        c,
                        onChange = { nc, key -> onChange(rule.copy(condition = flat.copy(parts = flat.parts.mapIndexed { j, o -> if (j == ci) nc else o }).toCondition()), key) },
                        onRemove = if (flat.parts.size > 1) {
                            { onChange(rule.copy(condition = flat.copy(parts = flat.parts.filterIndexed { j, _ -> j != ci }).toCondition()), null) }
                        } else null,
                    )
                }
                TextButton(onClick = { onChange(rule.copy(condition = flat.copy(parts = flat.parts + defaultCompare(RuleData[2])).toCondition()), null) }) {
                    Text("+ and also…")
                }
            }

            // THEN
            Text("Then", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            rule.effects.forEachIndexed { ei, e ->
                EffectRow(
                    e, kindsFor(layer),
                    onChange = { ne, key -> onChange(rule.copy(effects = rule.effects.mapIndexed { j, o -> if (j == ei) ne else o }), key) },
                    onRemove = if (rule.effects.size > 1) {
                        { onChange(rule.copy(effects = rule.effects.filterIndexed { j, _ -> j != ei }), null) }
                    } else null,
                )
            }
            val unused = kindsFor(layer).filter { k -> rule.effects.none { it.kind() == k } }
            if (unused.isNotEmpty()) {
                TextButton(onClick = { onChange(rule.copy(effects = rule.effects + unused.first().default()), null) }) { Text("+ change something else") }
            }
        }
    }
}

/** A tappable pill that opens a menu, used for every "slot" in a rule sentence. */
@Composable
private fun <T> Pill(text: String, options: List<T>, label: (T) -> String, onPick: (T) -> Unit, leading: (@Composable () -> Unit)? = null, color: Color? = null) {
    var open by remember { mutableStateOf(false) }
    Box {
        AssistChip(
            onClick = { open = true },
            label = { Text(text, maxLines = 1) },
            leadingIcon = leading,
            trailingIcon = { Icon(Icons.Rounded.ExpandMore, null, Modifier.size(16.dp)) },
            shape = CircleShape,
            colors = AssistChipDefaults.assistChipColors(containerColor = (color ?: MaterialTheme.colorScheme.primary).copy(alpha = 0.14f)),
            border = null,
        )
        DropdownMenu(open, onDismissRequest = { open = false }) {
            options.forEach { o -> DropdownMenuItem(text = { Text(label(o)) }, onClick = { onPick(o); open = false }) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ConditionRow(dataOptions: List<DataRef>, c: Condition.Compare, onChange: (Condition.Compare, String?) -> Unit, onRemove: (() -> Unit)?) {
    val kind = c.data.kind()
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Pill(
            c.data.ruleLabel, dataOptions, { it.ruleLabel }, { onChange(defaultCompare(it), null) },
            leading = { Icon(c.data.icon(), null, Modifier.size(18.dp), tint = c.data.chipColor()) }, color = c.data.chipColor(),
        )
        Pill(opLabel(c.op, kind), opsFor(kind), { opLabel(it, kind) }, { onChange(c.copy(op = it), null) })
        when (kind) {
            ValueKind.Number -> {
                val v = (c.value as? Operand.Number)?.value ?: 0.0
                var text by remember(c.data) { mutableStateOf(trim(v)) }
                OutlinedTextField(
                    value = text,
                    onValueChange = { t -> text = t; t.toDoubleOrNull()?.let { onChange(c.copy(value = Operand.Number(it)), "num") } },
                    singleLine = true, modifier = Modifier.width(96.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    suffix = { Text(unitFor(c.data)) },
                )
            }
            ValueKind.Bool -> {
                val v = (c.value as? Operand.Bool)?.value ?: true
                Pill(if (v) "yes" else "no", listOf(true, false), { if (it) "yes" else "no" }, { onChange(c.copy(value = Operand.Bool(it)), null) })
            }
            ValueKind.Text -> {
                var text by remember(c.data) { mutableStateOf((c.value as? Operand.Text)?.value ?: "") }
                OutlinedTextField(
                    value = text, onValueChange = { text = it; onChange(c.copy(value = Operand.Text(it)), "text") },
                    singleLine = true, modifier = Modifier.width(150.dp), placeholder = { Text("text") },
                )
            }
        }
        if (onRemove != null) IconButton(onClick = onRemove, Modifier.size(32.dp)) { Icon(Icons.Rounded.Close, "Remove condition", Modifier.size(18.dp)) }
    }
}

private fun trim(v: Double) = if (v % 1.0 == 0.0) v.toLong().toString() else v.toString()

private fun unitFor(ref: DataRef) = when (ref) {
    is DataRef.Battery -> "%"
    is DataRef.Time -> "h"
    is DataRef.Weather -> "°"
    is DataRef.Calendar -> "min"
    DataRef.Steps -> "steps"
    else -> ""
}

@Composable
private fun EffectRow(e: Effect, kinds: List<EffectKind>, onChange: (Effect, String?) -> Unit, onRemove: (() -> Unit)?) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Pill(e.kind().label, kinds, { it.label }, { if (it != e.kind()) onChange(it.default(), null) })
            Spacer(Modifier.weight(1f))
            if (onRemove != null) IconButton(onClick = onRemove, Modifier.size(32.dp)) { Icon(Icons.Rounded.Close, "Remove change", Modifier.size(18.dp)) }
        }
        when (e) {
            is Effect.SetFill -> SwatchRow((e.fill as? Fill.Solid)?.color?.toColor(), { onChange(Effect.SetFill(Fill.Solid(it.toArgb32())), "fill") })
            is Effect.SetStrokeColor -> SwatchRow(e.color.toColor(), { onChange(Effect.SetStrokeColor(it.toArgb32()), "stroke") })
            is Effect.SetOpacity -> LabeledSlider("Opacity", e.opacity * 100f, 0f..100f, { onChange(Effect.SetOpacity(it / 100f), "opacity") }, { "${it.roundToInt()}%" })
            is Effect.SetVisible -> Segmented(listOf(true to "Show", false to "Hide"), e.visible) { onChange(Effect.SetVisible(it), null) }
            is Effect.SetRotation -> LabeledSlider("Angle", e.degrees, -180f..180f, { onChange(Effect.SetRotation(it), "rot") }, { "${it.roundToInt()}°" })
            is Effect.Offset -> {
                LabeledSlider("Across", e.dx, -60f..60f, { onChange(e.copy(dx = it), "dx") })
                LabeledSlider("Down", e.dy, -60f..60f, { onChange(e.copy(dy = it), "dy") })
            }
        }
    }
}

/** "Try it out": sliders and switches for exactly the values these rules read. */
@Composable
private fun PreviewControls(rules: List<VisualRule>, state: EditorState, vm: EditorViewModel) {
    val refs = rules.mapNotNull { it.condition.flatten() }.flatMap { f -> f.parts.map { it.data } }.distinct()
        .filter { it.kind() != ValueKind.Text }
    if (refs.isEmpty()) return
    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Try it out", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                if (state.previewOverrides.isNotEmpty()) TextButton(onClick = vm::clearPreview) { Text("Back to live") }
            }
            Text("Pretend a value has changed to see your rules on the canvas. This doesn't affect the real widget.", style = MaterialTheme.typography.bodySmall)
            refs.forEach { ref -> PreviewControl(ref, state.previewOverrides[ref], LocalDataSnapshot.current, vm) }
        }
    }
}

@Composable
private fun PreviewControl(ref: DataRef, override: DataValue?, live: DataSnapshot, vm: EditorViewModel) {
    val current = override ?: live.resolve(ref)
    when (ref.kind()) {
        ValueKind.Bool -> Row(verticalAlignment = Alignment.CenterVertically) {
            Text(ref.ruleLabel, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
            Switch(current.bool == true, { on ->
                vm.setPreview(
                    ref,
                    DataValue(
                        when (ref) {
                            is DataRef.Battery -> if (on) "Charging" else "On battery"
                            is DataRef.NowPlaying -> if (on) "Playing" else "Paused"
                            else -> if (on) "On" else "Off"
                        },
                        bool = on,
                    ),
                )
            })
        }
        else -> {
            val (range, fmt) = when (ref) {
                is DataRef.Battery -> 0f..100f to { v: Float -> "${v.roundToInt()}%" }
                is DataRef.Time -> 0f..23.99f to { v: Float -> "%02d:%02d".format(v.toInt(), ((v % 1f) * 60).toInt()) }
                is DataRef.Weather -> -20f..45f to { v: Float -> "${v.roundToInt()}°" }
                is DataRef.Calendar -> 0f..240f to { v: Float -> "${v.roundToInt()} min" }
                DataRef.Steps -> 0f..20000f to { v: Float -> "%,d".format(v.roundToInt()) }
                else -> 0f..100f to { v: Float -> v.roundToInt().toString() }
            }
            LabeledSlider(ref.ruleLabel, (current.number ?: 0.0).toFloat(), range, { v ->
                val n = if (ref is DataRef.Time) v.toDouble() else v.roundToInt().toDouble()
                vm.setPreview(ref, DataValue(fmt(v), number = n))
            }, { fmt(it) })
        }
    }
}
