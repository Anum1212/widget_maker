package dev.widgetmaker.editor.panels

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import dev.widgetmaker.editor.EditorViewModel
import dev.widgetmaker.editor.LayerThumbnail
import dev.widgetmaker.model.Argb
import dev.widgetmaker.model.BlendMode
import dev.widgetmaker.model.ColorStop
import dev.widgetmaker.model.CornerRadii
import dev.widgetmaker.model.Fill
import dev.widgetmaker.model.Layer
import dev.widgetmaker.model.Shadow
import dev.widgetmaker.model.ShapeSpec
import dev.widgetmaker.model.WidgetProject
import dev.widgetmaker.model.geometry.Frame
import dev.widgetmaker.model.tree.LayerTree
import dev.widgetmaker.model.resizedTo
import dev.widgetmaker.model.withBase
import kotlin.math.roundToInt

fun Color.toArgb32() = Argb(toArgb())
fun Argb.toColor() = Color(value)

fun Fill?.primaryColor(): Color? = when (this) {
    is Fill.Solid -> color.toColor()
    is Fill.Linear -> stops.firstOrNull()?.color?.toColor()
    is Fill.Radial -> stops.firstOrNull()?.color?.toColor()
    is Fill.Sweep -> stops.firstOrNull()?.color?.toColor()
    is Fill.Mesh -> colors.firstOrNull()?.toColor()
    null -> null
}

private enum class FillKind { Solid, Gradient }

/** Solid color or two-color gradient, in a single compact control. */
@Composable
fun FillEditor(fill: Fill?, onChange: (Fill, String) -> Unit) {
    val kind = if (fill is Fill.Solid || fill == null) FillKind.Solid else FillKind.Gradient
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Segmented(listOf(FillKind.Solid to "Solid", FillKind.Gradient to "Gradient"), kind) { k ->
            val base = fill.primaryColor() ?: Color.White
            when (k) {
                FillKind.Solid -> onChange(Fill.Solid(base.toArgb32()), "fillkind")
                FillKind.Gradient -> onChange(Fill.Linear(listOf(ColorStop(0f, base.toArgb32()), ColorStop(1f, Argb.hex(0xFF00CEC9))), 45f), "fillkind")
            }
        }
        when (fill) {
            is Fill.Linear -> {
                val a = fill.stops.firstOrNull()?.color ?: Argb.White
                val b = fill.stops.lastOrNull()?.color ?: Argb.White
                Box(
                    Modifier.fillMaxWidth().padding(vertical = 2.dp).height(28.dp).clip(RoundedCornerShape(14.dp))
                        .background(Brush.linearGradient(listOf(a.toColor(), b.toColor()), start = Offset.Zero, end = Offset.Infinite)),
                )
                Text("Start", style = MaterialTheme.typography.labelLarge)
                SwatchRow(a.toColor(), { onChange(fill.copy(stops = listOf(ColorStop(0f, it.toArgb32()), ColorStop(1f, b))), "gradA") })
                Text("End", style = MaterialTheme.typography.labelLarge)
                SwatchRow(b.toColor(), { onChange(fill.copy(stops = listOf(ColorStop(0f, a), ColorStop(1f, it.toArgb32()))), "gradB") })
                LabeledSlider("Direction", fill.angle, 0f..360f, { onChange(fill.copy(angle = it), "angle") }, { "${it.roundToInt()}°" })
            }
            is Fill.Radial, is Fill.Sweep, is Fill.Mesh -> {
                Text("This layer uses a special gradient from a Style preset. Pick a color to replace it.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                SwatchRow(null, { onChange(Fill.Solid(it.toArgb32()), "solid") })
            }
            else -> SwatchRow(fill.primaryColor(), { onChange(Fill.Solid(it.toArgb32()), "solid") })
        }
    }
}

/** Size, rotation and placement, shared by every layer type. */
@Composable
fun SizeTab(layer: Layer, project: WidgetProject, vm: EditorViewModel) {
    val f = layer.frame
    val parent = LayerTree.place(project.layers, layer.id)?.parent
    val maxW = (parent?.frame?.width ?: project.width) * 1.5f
    val maxH = (parent?.frame?.height ?: project.height) * 1.5f
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        LabeledSlider("Width", f.width, 4f..maxW, { w -> vm.editSelected("w") { it.resizedTo(f.copy(x = f.centerX - w / 2f, width = w)) } })
        LabeledSlider("Height", f.height, 4f..maxH, { h -> vm.editSelected("h") { it.resizedTo(f.copy(y = f.centerY - h / 2f, height = h)) } })
        LabeledSlider("Rotation", f.rotation, -180f..180f, { r -> vm.editSelected("rot") { it.withBase(frame = f.copy(rotation = r)) } }, { "${it.roundToInt()}°" })
        Row(verticalAlignment = Alignment.CenterVertically) {
            NineDotGrid(null, vm::alignSelected)
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text("Place", style = MaterialTheme.typography.labelLarge)
                Text(
                    "Tap a dot to snap this layer to that spot inside its ${if (parent != null) "group" else "widget"}.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.size(8.dp))
                if (layer !is Layer.Group) FilledTonalButton(onClick = vm::groupSelected) { Text("Make Freeform Group") }
            }
        }
        MoreOptions("size-${layer.id}") {
            LabeledSlider("Opacity", layer.opacity * 100f, 0f..100f, { o -> vm.editSelected("opacity") { it.withBase(opacity = o / 100f) } }, { "${it.roundToInt()}%" })
            BlendPicker(layer.blendMode) { m -> vm.editSelected { it.withBase(blendMode = m) } }
        }
    }
}

@Composable
fun BlendPicker(selected: BlendMode, onPick: (BlendMode) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Blend mode", style = MaterialTheme.typography.labelLarge)
        InfoTip("Blend mode", "Changes how this layer mixes with the layers underneath, for example Multiply darkens and Screen lightens.") {
            drawRect(Color(0xFF4F8CFF), topLeft = Offset(size.width * 0.2f, size.height * 0.15f), size = androidx.compose.ui.geometry.Size(size.width * 0.35f, size.height * 0.7f))
            drawCircle(Color(0xFFFF5C93).copy(alpha = 0.7f), radius = size.height * 0.35f, center = Offset(size.width * 0.6f, size.height / 2f), blendMode = androidx.compose.ui.graphics.BlendMode.Multiply)
        }
    }
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(BlendMode.entries) { m ->
            ThumbnailTile(m.name, m == selected, { onPick(m) }, size = 52.dp) {
                Box(Modifier.fillMaxSize().padding(10.dp)) {
                    Box(Modifier.size(22.dp).clip(RoundedCornerShape(6.dp)).background(Color(0xFF4F8CFF)))
                    Box(
                        Modifier.align(Alignment.BottomEnd).size(22.dp).clip(RoundedCornerShape(11.dp))
                            .background(Color(0xFFFF5C93).copy(alpha = if (m == BlendMode.Normal) 1f else 0.6f)),
                    )
                }
            }
        }
    }
}

private val ShadowPresets: List<Pair<String, List<Shadow>>> = listOf(
    "None" to emptyList(),
    "Soft" to listOf(Shadow(Argb.hex(0x33000000), 0f, 6f, 18f)),
    "Lifted" to listOf(Shadow(Argb.hex(0x1F000000), 0f, 2f, 4f), Shadow(Argb.hex(0x40000000), 0f, 16f, 32f, spread = -6f)),
    "Glow" to listOf(Shadow(Argb.hex(0x996C5CE7), 0f, 0f, 24f)),
    "Hard" to listOf(Shadow(Argb.hex(0x66000000), 4f, 4f, 0f)),
)

/** Shadow controls. [shadows]/[onChange] cover both shape and text shadows. */
@Composable
fun ShadowTab(key: String, shadows: List<Shadow>, onChange: (List<Shadow>, String) -> Unit) {
    val main = shadows.lastOrNull()
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(ShadowPresets) { (name, preset) ->
                ThumbnailTile(name, preset == shadows, { onChange(preset, "preset") }, size = 56.dp) {
                    LayerThumbnail(
                        Layer.Shape(id = "p", frame = Frame(0f, 0f, 40f, 40f), shape = ShapeSpec.Rectangle(CornerRadii.all(10f)), fill = Fill.Solid(Argb.White), shadows = preset),
                        Modifier.fillMaxSize(), padding = 0.25f,
                    )
                }
            }
        }
        if (main != null) {
            fun upd(s: Shadow, k: String) = onChange(shadows.dropLast(1) + s, k)
            LabeledSlider("Blur", main.blur, 0f..60f, { upd(main.copy(blur = it), "blur") })
            LabeledSlider("Distance", main.dy, -30f..30f, { upd(main.copy(dy = it), "dy") })
            LabeledSlider("Strength", main.color.alpha / 2.55f, 0f..100f, { upd(main.copy(color = main.color.withAlpha(it / 100f)), "alpha") }, { "${it.roundToInt()}%" })
            MoreOptions("shadow-$key") {
                LabeledSlider("Sideways", main.dx, -30f..30f, { upd(main.copy(dx = it), "dx") })
                LabeledSlider("Spread", main.spread, -20f..20f, { upd(main.copy(spread = it), "spread") })
                Text("Shadow color", style = MaterialTheme.typography.labelLarge)
                SwatchRow(main.color.toColor().copy(alpha = 1f), { c -> upd(main.copy(color = c.toArgb32().withAlpha(main.color.alpha / 255f)), "scolor") })
            }
        }
    }
}
