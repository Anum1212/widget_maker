package dev.widgetmaker.editor.panels

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Colorize
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import dev.widgetmaker.model.Argb

/** Project-level color tools that every swatch row can reach. EditorScreen provides them. */
class ColorTools(
    val saved: List<Argb> = emptyList(),
    val save: (Argb) -> Unit = {},
    val remove: (Argb) -> Unit = {},
    /** Closes any picker, then the next canvas tap samples a color. */
    val eyedropper: ((Argb) -> Unit) -> Unit = {},
)

val LocalColorTools = staticCompositionLocalOf { ColorTools() }

val Palette = listOf(
    0xFFFFFFFF, 0xFF111111, 0xFF6C5CE7, 0xFF4F8CFF, 0xFF00CEC9, 0xFF00B894, 0xFFFDCB6E,
    0xFFFF9F2E, 0xFFFF7675, 0xFFFF5C93, 0xFFE6E9EF, 0xFF2D3436, 0x66FFFFFF, 0x33000000,
).map { Color(it) }

private val CheckerBrush = Brush.linearGradient(listOf(Color(0xFF9A9A9A), Color(0xFFDADADA)))
private val Rainbow = listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red)

/**
 * One row for picking a color: eyedropper, custom picker, the project's saved swatches, then the palette.
 * Long-press a saved swatch to remove it.
 */
@Composable
fun SwatchRow(selected: Color?, onPick: (Color) -> Unit, colors: List<Color> = Palette) {
    val tools = LocalColorTools.current
    var pickerOpen by remember { mutableStateOf(false) }
    val saved = tools.saved.map { it.toColor() }
    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        item {
            ToolDot(Modifier.background(MaterialTheme.colorScheme.surfaceContainerHighest), onClick = { tools.eyedropper { onPick(it.toColor()) } }) {
                Icon(Icons.Rounded.Colorize, "Pick a color from the screen", Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurface)
            }
        }
        item {
            ToolDot(Modifier.background(Brush.sweepGradient(Rainbow)), onClick = { pickerOpen = true }) {
                Icon(Icons.Rounded.Add, "Custom color", Modifier.size(18.dp), tint = Color.White)
            }
        }
        items(saved) { c -> Dot(c, selected, onPick, onLongPress = { tools.remove(c.toArgb32()) }) }
        if (saved.isNotEmpty()) item { Box(Modifier.size(width = 1.dp, height = 24.dp).background(MaterialTheme.colorScheme.outline)) }
        items(colors.filter { it !in saved }) { c -> Dot(c, selected, onPick) }
    }
    if (pickerOpen) {
        ColorPickerDialog(
            initial = selected ?: Color.White,
            onChange = onPick,
            onSave = { tools.save(it.toArgb32()) },
            onEyedropper = { pickerOpen = false; tools.eyedropper { onPick(it.toColor()) } },
            onDismiss = { pickerOpen = false },
        )
    }
}

@Composable
private fun ToolDot(modifier: Modifier, onClick: () -> Unit, content: @Composable () -> Unit) {
    Box(
        Modifier.size(36.dp).clip(CircleShape).then(modifier).border(1.dp, MaterialTheme.colorScheme.outline, CircleShape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { content() }
}

@Composable
private fun Dot(c: Color, selected: Color?, onPick: (Color) -> Unit, onLongPress: (() -> Unit)? = null) {
    val isSel = selected != null && c.toArgb() == selected.toArgb()
    Box(
        Modifier.size(36.dp).clip(CircleShape).background(CheckerBrush).background(c)
            .border(if (isSel) 2.5.dp else 1.dp, if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline, CircleShape)
            .pointerInput(c, onLongPress) { detectTapGestures(onTap = { onPick(c) }, onLongPress = onLongPress?.let { f -> { f() } }) },
        contentAlignment = Alignment.Center,
    ) {
        if (isSel) Icon(Icons.Rounded.Check, null, tint = if (c.luminance() > 0.5f) Color.Black else Color.White, modifier = Modifier.size(18.dp))
    }
}

/** A full picker: saturation/brightness square, hue bar, opacity bar and hex field. Changes apply live. */
@Composable
fun ColorPickerDialog(initial: Color, onChange: (Color) -> Unit, onSave: (Color) -> Unit, onEyedropper: () -> Unit, onDismiss: () -> Unit) {
    val hsv = remember { FloatArray(3).also { android.graphics.Color.colorToHSV(initial.toArgb(), it) } }
    var hue by remember { mutableFloatStateOf(hsv[0]) }
    var sat by remember { mutableFloatStateOf(hsv[1]) }
    var value by remember { mutableFloatStateOf(hsv[2]) }
    var alpha by remember { mutableFloatStateOf(initial.alpha) }
    val color = Color(android.graphics.Color.HSVToColor((alpha * 255).toInt(), floatArrayOf(hue, sat, value)))
    var hex by remember { mutableStateOf(toHex(initial)) }
    var saved by remember { mutableStateOf(false) }

    fun emit() {
        val c = Color(android.graphics.Color.HSVToColor((alpha * 255).toInt(), floatArrayOf(hue, sat, value)))
        hex = toHex(c)
        saved = false
        onChange(c)
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("Custom color", style = MaterialTheme.typography.titleMedium)
                // Saturation (x) × brightness (y) square.
                Canvas(
                    Modifier.fillMaxWidth().height(180.dp).clip(RoundedCornerShape(14.dp))
                        .pointerInput(Unit) {
                            fun set(o: Offset) {
                                sat = (o.x / size.width).coerceIn(0f, 1f)
                                value = 1f - (o.y / size.height).coerceIn(0f, 1f)
                                emit()
                            }
                            detectTapGestures { set(it) }
                        }
                        .pointerInput(Unit) {
                            detectDragGestures { ch, _ ->
                                sat = (ch.position.x / size.width).coerceIn(0f, 1f)
                                value = 1f - (ch.position.y / size.height).coerceIn(0f, 1f)
                                emit()
                            }
                        },
                ) {
                    drawRect(Brush.horizontalGradient(listOf(Color.White, Color.hsv(hue, 1f, 1f))))
                    drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))
                    val p = Offset(sat * size.width, (1f - value) * size.height)
                    drawCircle(Color.White, 10.dp.toPx(), p, style = Stroke(3.dp.toPx()))
                    drawCircle(Color.Black.copy(alpha = 0.4f), 11.5.dp.toPx(), p, style = Stroke(1.dp.toPx()))
                }
                SliderBar(Brush.horizontalGradient(Rainbow), hue / 360f) { hue = it * 360f; emit() }
                SliderBar(Brush.horizontalGradient(listOf(color.copy(alpha = 0f), color.copy(alpha = 1f))), alpha, checker = true) { alpha = it; emit() }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(CheckerBrush).background(color))
                    Spacer(Modifier.width(12.dp))
                    OutlinedTextField(
                        value = hex,
                        onValueChange = { t ->
                            hex = t
                            parseHex(t)?.let { c ->
                                val h = FloatArray(3).also { android.graphics.Color.colorToHSV(c.toArgb(), it) }
                                hue = h[0]; sat = h[1]; value = h[2]; alpha = c.alpha
                                onChange(c)
                            }
                        },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                        modifier = Modifier.weight(1f),
                        label = { Text("Hex") },
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    FilledTonalButton(onClick = onEyedropper) {
                        Icon(Icons.Rounded.Colorize, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Pick")
                    }
                    FilledTonalButton(onClick = { onSave(color); saved = true }, enabled = !saved) { Text(if (saved) "Saved" else "Save swatch") }
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = onDismiss) { Text("Done") }
                }
            }
        }
    }
}

@Composable
private fun SliderBar(brush: Brush, fraction: Float, checker: Boolean = false, onChange: (Float) -> Unit) {
    Canvas(
        Modifier.fillMaxWidth().height(28.dp).clip(RoundedCornerShape(14.dp))
            .then(if (checker) Modifier.background(CheckerBrush) else Modifier)
            .pointerInput(Unit) { detectTapGestures { onChange((it.x / size.width).coerceIn(0f, 1f)) } }
            .pointerInput(Unit) { detectDragGestures { ch, _ -> onChange((ch.position.x / size.width).coerceIn(0f, 1f)) } },
    ) {
        drawRect(brush)
        val x = fraction.coerceIn(0f, 1f) * size.width
        drawCircle(Color.White, size.height / 2f - 2.dp.toPx(), Offset(x.coerceIn(size.height / 2f, size.width - size.height / 2f), size.height / 2f), style = Stroke(3.dp.toPx()))
    }
}

private fun toHex(c: Color) = "#%08X".format(c.toArgb())

private fun parseHex(t: String): Color? {
    val s = t.trim().removePrefix("#")
    val v = when (s.length) {
        6 -> s.toLongOrNull(16)?.let { it or 0xFF000000 }
        8 -> s.toLongOrNull(16)
        else -> null
    } ?: return null
    return Color(v.toInt())
}
