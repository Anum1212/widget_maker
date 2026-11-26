package dev.widgetmaker.editor.panels

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import dev.widgetmaker.model.Argb
import dev.widgetmaker.model.ColorStop
import dev.widgetmaker.model.Fill
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class FillKind(val label: String) { Solid("Solid"), Linear("Linear"), Radial("Radial"), Sweep("Sweep"), Corners("Corners") }

private fun Fill?.kind(): FillKind? = when (this) {
    null, is Fill.Solid -> FillKind.Solid
    is Fill.Linear -> FillKind.Linear
    is Fill.Radial -> FillKind.Radial
    is Fill.Sweep -> FillKind.Sweep
    is Fill.Mesh -> if (columns == 2 && rows == 2 && colors.size == 4) FillKind.Corners else null
}

private fun Fill?.stops(): List<ColorStop> = when (this) {
    is Fill.Linear -> stops
    is Fill.Radial -> stops
    is Fill.Sweep -> stops
    is Fill.Mesh -> listOf(ColorStop(0f, colors.first()), ColorStop(1f, colors.last()))
    is Fill.Solid -> listOf(ColorStop(0f, color), ColorStop(1f, Argb.hex(0xFF00CEC9)))
    null -> listOf(ColorStop(0f, Argb.White), ColorStop(1f, Argb.hex(0xFF00CEC9)))
}

private fun Fill.withStops(s: List<ColorStop>): Fill = when (this) {
    is Fill.Linear -> copy(stops = s)
    is Fill.Radial -> copy(stops = s)
    is Fill.Sweep -> copy(stops = s)
    else -> this
}

/** Solid color or a multi-stop linear, radial or sweep gradient. */
@Composable
fun FillEditor(fill: Fill?, onChange: (Fill, String) -> Unit) {
    var stopIndex by remember { mutableIntStateOf(0) }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Segmented(FillKind.entries.map { it to it.label }, fill.kind() ?: FillKind.Linear) { k ->
            val stops = fill.stops()
            stopIndex = 0
            onChange(
                when (k) {
                    FillKind.Solid -> Fill.Solid(stops.first().color)
                    FillKind.Linear -> Fill.Linear(stops, 45f)
                    FillKind.Radial -> Fill.Radial(stops)
                    FillKind.Sweep -> Fill.Sweep(stops)
                    // Four corners: the first color top left, the last bottom right, the in-betweens across the other two.
                    FillKind.Corners -> Fill.Mesh(2, 2, listOf(stops.first().color, colorAt(stops, 0.33f), colorAt(stops, 0.66f), stops.last().color))
                },
                "fillkind",
            )
        }
        when (fill) {
            is Fill.Mesh -> if (fill.kind() == FillKind.Corners) CornerControls(fill, stopIndex, { stopIndex = it }, onChange) else Text(
                "This layer uses a mesh gradient from a Style preset. Pick a type above to replace it.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            null, is Fill.Solid -> SwatchRow(fill.primaryColor(), { onChange(Fill.Solid(it.toArgb32()), "solid") })
            else -> GradientControls(fill, stopIndex, { stopIndex = it }, onChange)
        }
    }
}

@Composable
private fun GradientControls(fill: Fill, stopIndex: Int, setStop: (Int) -> Unit, onChange: (Fill, String) -> Unit) {
    val stops = fill.stops()
    val sel = stopIndex.coerceIn(0, stops.lastIndex)
    GradientStopsBar(stops, sel, onSelect = setStop, onChange = { s, k -> onChange(fill.withStops(s), k) })
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Stop ${sel + 1} of ${stops.size} · tap the bar to add one", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.weight(1f))
        if (stops.size > 2) TextButton(onClick = {
            onChange(fill.withStops(stops.filterIndexed { i, _ -> i != sel }), "rmstop")
            setStop(0)
        }) { Text("Remove") }
    }
    SwatchRow(stops[sel].color.toColor(), { c ->
        onChange(fill.withStops(stops.mapIndexed { i, s -> if (i == sel) s.copy(color = c.toArgb32()) else s }), "stopcolor$sel")
    })
    when (fill) {
        is Fill.Linear -> LabeledSlider("Direction", fill.angle, 0f..360f, { onChange(fill.copy(angle = it), "angle") }, { "${it.roundToInt()}°" })
        is Fill.Radial -> {
            LabeledSlider("Size", fill.radius * 100f, 5f..150f, { onChange(fill.copy(radius = it / 100f), "radius") }, { "${it.roundToInt()}%" })
            MoreOptions("radial") {
                LabeledSlider("Center across", fill.centerX * 100f, 0f..100f, { onChange(fill.copy(centerX = it / 100f), "cx") }, { "${it.roundToInt()}%" })
                LabeledSlider("Center down", fill.centerY * 100f, 0f..100f, { onChange(fill.copy(centerY = it / 100f), "cy") }, { "${it.roundToInt()}%" })
            }
        }
        is Fill.Sweep -> LabeledSlider("Start angle", fill.startAngle, 0f..360f, { onChange(fill.copy(startAngle = it), "start") }, { "${it.roundToInt()}°" })
        else -> Unit
    }
}

/**
 * Gradient preview with stop markers. Tap a marker to select it, tap elsewhere on the bar to add a stop,
 * and drag a marker to move it.
 */
@Composable
private fun GradientStopsBar(stops: List<ColorStop>, selected: Int, onSelect: (Int) -> Unit, onChange: (List<ColorStop>, String) -> Unit) {
    val current by rememberUpdatedState(stops)
    val primary = MaterialTheme.colorScheme.primary
    Canvas(
        Modifier.fillMaxWidth().height(44.dp)
            .pointerInput(Unit) {
                detectTapGestures { o ->
                    val x = (o.x / size.width).coerceIn(0f, 1f)
                    val near = current.withIndex().minByOrNull { abs(it.value.position - x) }
                    if (near != null && abs(near.value.position - x) * size.width < 18.dp.toPx()) onSelect(near.index)
                    else {
                        onChange(current + ColorStop(x, colorAt(current, x)), "addstop")
                        onSelect(current.size)
                    }
                }
            }
            .pointerInput(Unit) {
                var dragging = -1
                detectDragGestures(
                    onDragStart = { o ->
                        val x = o.x / size.width
                        dragging = current.withIndex().minByOrNull { abs(it.value.position - x) }
                            ?.takeIf { abs(it.value.position - x) * size.width < 28.dp.toPx() }?.index ?: -1
                        if (dragging >= 0) onSelect(dragging)
                    },
                    onDrag = { ch, _ ->
                        if (dragging >= 0) {
                            val x = (ch.position.x / size.width).coerceIn(0f, 1f)
                            onChange(current.mapIndexed { i, s -> if (i == dragging) s.copy(position = x) else s }, "movestop$dragging")
                        }
                    },
                )
            },
    ) {
        val sorted = stops.sortedBy { it.position }
        val top = 8.dp.toPx()
        val barH = size.height - 16.dp.toPx()
        val brush = if (sorted.size < 2) Brush.horizontalGradient(listOf(sorted[0].color.toColor(), sorted[0].color.toColor()))
        else Brush.horizontalGradient(*sorted.map { it.position to it.color.toColor() }.toTypedArray())
        val radius = CornerRadius(barH / 2f)
        drawRoundRect(Brush.linearGradient(listOf(Color(0xFF9A9A9A), Color(0xFFDADADA))), Offset(0f, top), Size(size.width, barH), radius)
        drawRoundRect(brush, Offset(0f, top), Size(size.width, barH), radius)
        stops.forEachIndexed { i, s ->
            val c = Offset(s.position * size.width, size.height / 2f)
            val r = if (i == selected) 12.dp.toPx() else 9.dp.toPx()
            drawCircle(s.color.toColor().copy(alpha = 1f), r, c)
            drawCircle(Color.White, r, c, style = Stroke(3.dp.toPx()))
            if (i == selected) drawCircle(primary, r + 2.dp.toPx(), c, style = Stroke(2.dp.toPx()))
        }
    }
}

private fun colorAt(stops: List<ColorStop>, x: Float): Argb {
    val s = stops.sortedBy { it.position }
    if (x <= s.first().position) return s.first().color
    if (x >= s.last().position) return s.last().color
    val b = s.indexOfFirst { it.position >= x }
    val a = s[b - 1]
    val t = (x - a.position) / (s[b].position - a.position).coerceAtLeast(1e-4f)
    return lerp(a.color.toColor(), s[b].color.toColor(), t).toArgb32()
}

private val CornerNames = listOf("Top left", "Top right", "Bottom left", "Bottom right")

/**
 * A corner gradient: one color in each corner, blended smoothly across the shape. Tap a corner
 * to pick its color. Translucent colors let what's underneath show through, for tinted glass.
 */
@Composable
private fun CornerControls(fill: Fill.Mesh, selected: Int, setSelected: (Int) -> Unit, onChange: (Fill, String) -> Unit) {
    val sel = selected.coerceIn(0, 3)
    val primary = MaterialTheme.colorScheme.primary
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        // A live preview with a tappable dot in each corner.
        Canvas(
            Modifier.height(96.dp).fillMaxWidth(0.45f).pointerInput(Unit) {
                detectTapGestures { o -> setSelected((if (o.x > size.width / 2f) 1 else 0) + (if (o.y > size.height / 2f) 2 else 0)) }
            },
        ) {
            val c = fill.colors.map { it.toColor() }
            // One-pixel rows, each a left-to-right blend, so see-through colors don't double up at seams.
            val rows = size.height.toInt().coerceAtLeast(1)
            for (y in 0 until rows) {
                val v = (y + 0.5f) / rows
                drawRect(
                    Brush.horizontalGradient(listOf(lerp(c[0], c[2], v), lerp(c[1], c[3], v)), 0f, size.width),
                    Offset(0f, y.toFloat()), Size(size.width, 1f),
                )
            }
            val r = 11.dp.toPx()
            val pts = listOf(Offset(r + 4f, r + 4f), Offset(size.width - r - 4f, r + 4f), Offset(r + 4f, size.height - r - 4f), Offset(size.width - r - 4f, size.height - r - 4f))
            pts.forEachIndexed { k, p ->
                drawCircle(c[k].copy(alpha = 1f), r, p)
                drawCircle(if (k == sel) primary else Color.White, r, p, style = Stroke(if (k == sel) 3.dp.toPx() else 1.5.dp.toPx()))
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(CornerNames[sel], style = MaterialTheme.typography.titleSmall)
            Text("Tap a corner to change its color", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    SwatchRow(fill.colors[sel].toColor(), { c ->
        onChange(fill.copy(colors = fill.colors.mapIndexed { i, a -> if (i == sel) c.toArgb32().withAlpha(a.alpha / 255f) else a }), "corner$sel")
    })
    LabeledSlider("See-through", (1f - fill.colors[sel].alpha / 255f) * 100f, 0f..100f, { t ->
        onChange(fill.copy(colors = fill.colors.mapIndexed { i, a -> if (i == sel) a.withAlpha(1f - t / 100f) else a }), "corneralpha$sel")
    }, { "${it.roundToInt()}%" })
}
