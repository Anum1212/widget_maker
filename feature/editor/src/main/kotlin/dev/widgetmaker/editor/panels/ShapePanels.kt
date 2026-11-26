package dev.widgetmaker.editor.panels

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke as DrawStroke
import androidx.compose.ui.unit.dp
import dev.widgetmaker.editor.EditorViewModel
import dev.widgetmaker.editor.LayerThumbnail
import dev.widgetmaker.editor.ThumbBackdrop
import dev.widgetmaker.model.Argb
import dev.widgetmaker.model.BooleanOp
import dev.widgetmaker.model.CornerRadii
import dev.widgetmaker.model.Fill
import dev.widgetmaker.model.Layer
import dev.widgetmaker.model.PathOp
import dev.widgetmaker.model.ShapeSpec
import dev.widgetmaker.model.Stroke
import dev.widgetmaker.model.SurfacePreset
import dev.widgetmaker.model.SurfacePresets
import dev.widgetmaker.model.WidgetProject
import dev.widgetmaker.model.geometry.Frame
import kotlin.math.min
import kotlin.math.roundToInt

enum class ShapeTab(val label: String) { Style("Style"), Shape("Shape"), Color("Color"), Size("Size"), Shadow("Shadow"), Effects("Effects") }

val ShapeChoices: List<Pair<String, ShapeSpec>> = listOf(
    "Rectangle" to ShapeSpec.Rectangle(CornerRadii.all(12f)),
    "Circle" to ShapeSpec.Ellipse,
    "Squircle" to ShapeSpec.Squircle(),
    "Pill" to ShapeSpec.Pill,
    "Hexagon" to ShapeSpec.Polygon(6, 4f),
    "Star" to ShapeSpec.Star(5, 0.5f, 2f),
    "Arch" to ShapeSpec.Arch(),
    "Blob" to ShapeSpec.Blob(seed = 7),
    "Cookie" to ShapeSpec.Cookie(),
)

private fun ShapeSpec.sameKind(o: ShapeSpec) = this::class == o::class

private val PresetNames = mapOf(
    SurfacePreset.FrostedGlass to "Frosted Glass",
    SurfacePreset.SoftShadowCard to "Soft Card",
    SurfacePreset.Neumorphic to "Neumorphic",
    SurfacePreset.CrispOutline to "Outline",
    SurfacePreset.LinearGradient to "Gradient",
    SurfacePreset.MeshGradient to "Mesh",
)

@Composable
fun ShapePanel(layer: Layer.Shape, tab: ShapeTab, project: WidgetProject, vm: EditorViewModel) {
    when (tab) {
        ShapeTab.Style -> StyleTab(layer, vm)
        ShapeTab.Shape -> ShapeGeometryTab(layer, vm)
        ShapeTab.Color -> FillEditor(layer.fill) { f, k -> vm.editSelected(k) { (it as Layer.Shape).copy(fill = f, surface = null) } }
        ShapeTab.Size -> SizeTab(layer, project, vm)
        ShapeTab.Shadow -> ShadowTab(layer.id, layer.shadows, allowInside = true) { s, k -> vm.editSelected("shadow-$k") { (it as Layer.Shape).copy(shadows = s) } }
        ShapeTab.Effects -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            LabeledSlider("Softness", layer.blur, 0f..60f, { b -> vm.editSelected("blur") { (it as Layer.Shape).copy(blur = b) } }, { if (it < 0.5f) "Sharp" else "${it.roundToInt()}" })
            Text(
                "Soft shapes melt into glows: drop a few soft colored circles behind a card, or inside a group set to Fit Inside Shape.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            AdjustControls(layer.adjust) { a, k -> vm.editSelected("adj-$k") { (it as Layer.Shape).copy(adjust = a) } }
        }
    }
}

@Composable
private fun StyleTab(layer: Layer.Shape, vm: EditorViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Surface style", style = MaterialTheme.typography.labelLarge)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(SurfacePreset.entries) { p ->
                ThumbnailTile(PresetNames.getValue(p), layer.surface == p, { vm.editSelected { SurfacePresets.apply(it as Layer.Shape, p) } }, size = 72.dp) {
                    // Each preview is rendered by the real renderer, on a backdrop that shows translucency.
                    LayerThumbnail(
                        Layer.Group(
                            id = "bg", frame = Frame(0f, 0f, 72f, 72f),
                            children = listOf(
                                Layer.Shape(id = "a", frame = Frame(0f, 0f, 72f, 72f), shape = ShapeSpec.Rectangle(), fill = Fill.Linear(listOf(dev.widgetmaker.model.ColorStop(0f, Argb.hex(0xFF3B2F7A)), dev.widgetmaker.model.ColorStop(1f, Argb.hex(0xFF0F4C5C))), 45f)),
                                Layer.Shape(id = "b", frame = Frame(36f, 4f, 30f, 30f), shape = ShapeSpec.Ellipse, fill = Fill.Solid(Argb.hex(0xFFFF7675))),
                                SurfacePresets.apply(Layer.Shape(id = "c", frame = Frame(12f, 18f, 48f, 36f), shape = ShapeSpec.Rectangle(CornerRadii.all(10f))), p),
                            ),
                        ),
                        Modifier.fillMaxSize(), padding = 0f,
                    )
                }
            }
        }
    }
}

@Composable
private fun ShapeGeometryTab(layer: Layer.Shape, vm: EditorViewModel) {
    val spec = layer.shape
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(ShapeChoices) { (name, s) ->
                ThumbnailTile(name, spec.sameKind(s), { vm.editSelected { (it as Layer.Shape).copy(shape = s) } }, size = 56.dp) {
                    LayerThumbnail(Layer.Shape(id = "t", frame = Frame(0f, 0f, 40f, 40f), shape = s, fill = Fill.Solid(Argb.hex(0xFFB4A8FF))), Modifier.fillMaxSize(), padding = 0.2f)
                }
            }
        }
        val maxR = min(layer.frame.width, layer.frame.height) / 2f
        when (spec) {
            is ShapeSpec.Rectangle -> LabeledSlider("Corner roundness", spec.corners.max, 0f..maxR, vm::setUniformCorners)
            is ShapeSpec.Polygon -> {
                LabeledSlider("Sides", spec.sides.toFloat(), 3f..12f, { n -> vm.editSelected("sides") { (it as Layer.Shape).copy(shape = spec.copy(sides = n.roundToInt())) } })
                LabeledSlider("Corner roundness", spec.cornerRadius, 0f..maxR / 2f, { r -> vm.editSelected("pr") { (it as Layer.Shape).copy(shape = spec.copy(cornerRadius = r)) } })
            }
            is ShapeSpec.Star -> {
                LabeledSlider("Points", spec.points.toFloat(), 3f..12f, { n -> vm.editSelected("points") { (it as Layer.Shape).copy(shape = spec.copy(points = n.roundToInt())) } })
                LabeledSlider("Depth", (1f - spec.innerRatio) * 100f, 5f..90f, { d -> vm.editSelected("depth") { (it as Layer.Shape).copy(shape = spec.copy(innerRatio = 1f - d / 100f)) } }, { "${it.roundToInt()}%" })
            }
            is ShapeSpec.Squircle -> LabeledSlider("Smoothness", spec.exponent, 2f..10f, { e -> vm.editSelected("sq") { (it as Layer.Shape).copy(shape = spec.copy(exponent = e)) } }, { "%.1f".format(it) })
            is ShapeSpec.Blob -> {
                LabeledSlider("Wobble", spec.wobble * 100f, 0f..60f, { w -> vm.editSelected("wob") { (it as Layer.Shape).copy(shape = spec.copy(wobble = w / 100f)) } }, { "${it.roundToInt()}%" })
                FilledTonalButton(onClick = { vm.editSelected { (it as Layer.Shape).copy(shape = spec.copy(seed = spec.seed + 1)) } }) { Text("Shuffle shape") }
            }
            is ShapeSpec.Arch -> LabeledSlider("Bottom corners", spec.bottomRadius, 0f..maxR, { r -> vm.editSelected("arch") { (it as Layer.Shape).copy(shape = spec.copy(bottomRadius = r)) } })
            is ShapeSpec.Cookie -> {
                LabeledSlider("Scallops", spec.bumps.toFloat(), 4f..16f, { n -> vm.editSelected("bumps") { (it as Layer.Shape).copy(shape = spec.copy(bumps = n.roundToInt())) } })
                LabeledSlider("Depth", spec.depth * 100f, 2f..25f, { d -> vm.editSelected("cdepth") { (it as Layer.Shape).copy(shape = spec.copy(depth = d / 100f)) } }, { "${it.roundToInt()}%" })
            }
            ShapeSpec.Ellipse, ShapeSpec.Pill -> Unit
        }
        MoreOptions("shape-${layer.id}") {
            if (spec is ShapeSpec.Rectangle) CornerEditor(spec.corners, maxR) { c, k -> vm.editSelected(k) { (it as Layer.Shape).copy(shape = ShapeSpec.Rectangle(c)) } }
            CutoutEditor(layer, vm)
            CombineEditor(layer, vm)
            OutlineEditor(layer.stroke) { s, k -> vm.editSelected(k) { (it as Layer.Shape).copy(stroke = s) } }
        }
    }
}

private val OpLabels = listOf(PathOp.Merge to "Merge", PathOp.Cutout to "Cut out", PathOp.Intersect to "Overlap", PathOp.Exclude to "Exclude")

/**
 * Combines another shape into this one with a boolean op. The other layer becomes part of this
 * outline, and existing combinations can be removed. Drag their diamond handles on the canvas.
 */
@Composable
private fun CombineEditor(layer: Layer.Shape, vm: EditorViewModel) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Combine with another shape", style = MaterialTheme.typography.labelLarge)
        InfoTip("Combine shapes", "Merges two shapes into one outline, or uses one to cut, overlap or exclude the other.") {
            val c1 = Offset(size.width * 0.42f, size.height / 2f)
            val c2 = Offset(size.width * 0.58f, size.height / 2f)
            drawCircle(Color(0xFF7C6CFF), size.height * 0.32f, c1)
            drawCircle(Color(0xFF00C2FF).copy(alpha = 0.7f), size.height * 0.32f, c2)
        }
    }
    if (layer.booleanOps.isNotEmpty()) {
        layer.booleanOps.forEachIndexed { i, op ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${OpLabels.first { it.first == op.op }.second} · ${op.shape::class.simpleName}", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                TextButton(onClick = { vm.removeBooleanOp(i) }) { Text("Remove") }
            }
        }
    }
    val others = vm.combinableWithSelected()
    if (others.isEmpty()) {
        Text("Add another shape next to this one to combine them.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    var target by remember(layer.id) { mutableStateOf<String?>(null) }
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(others, key = { it.id }) { o ->
            ThumbnailTile(o.name, target == o.id, { target = o.id }, size = 56.dp) {
                Box(Modifier.fillMaxSize().background(ThumbBackdrop)) { LayerThumbnail(o, Modifier.fillMaxSize()) }
            }
        }
    }
    target?.let { id ->
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OpLabels.forEach { (op, label) ->
                FilledTonalButton(onClick = { vm.combineSelectedWith(id, op); target = null }, contentPadding = PaddingValues(horizontal = 10.dp)) { Text(label) }
            }
        }
    }
}

@Composable
private fun CornerEditor(c: CornerRadii, maxR: Float, onChange: (CornerRadii, String) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Each corner", style = MaterialTheme.typography.labelLarge)
        Spacer(Modifier.weight(1f))
        FilledTonalButton(onClick = { onChange(CornerRadii(c.max, 0f, c.max, 0f), "opp") }) { Text("Opposite corners") }
    }
    LabeledSlider("Top left", c.topStart, 0f..maxR, { onChange(c.copy(topStart = it), "tl") })
    LabeledSlider("Top right", c.topEnd, 0f..maxR, { onChange(c.copy(topEnd = it), "tr") })
    LabeledSlider("Bottom right", c.bottomEnd, 0f..maxR, { onChange(c.copy(bottomEnd = it), "br") })
    LabeledSlider("Bottom left", c.bottomStart, 0f..maxR, { onChange(c.copy(bottomStart = it), "bl") })
}

/** Cutout (punch-hole): a centered hole carved out with Path.Op.DIFFERENCE. */
@Composable
private fun CutoutEditor(layer: Layer.Shape, vm: EditorViewModel) {
    val cut = layer.booleanOps.firstOrNull { it.op == PathOp.Cutout }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Punch a hole", style = MaterialTheme.typography.labelLarge)
        InfoTip("Cutout", "Carves a shape out of this one, which makes rings, notches and windows.") {
            val r = size.height * 0.4f
            val c = Offset(size.width / 2f, size.height / 2f)
            drawCircle(Color(0xFF7C6CFF), r, c)
            drawCircle(Color(0xFF15161B), r * 0.55f, c)
            drawCircle(Color(0xFFB4A8FF), r * 0.55f, c, style = DrawStroke(2f))
        }
        Spacer(Modifier.weight(1f))
        Switch(checked = cut != null, onCheckedChange = { on ->
            vm.editSelected { l ->
                l as Layer.Shape
                if (on) {
                    val w = l.frame.width * 0.6f
                    val h = l.frame.height * 0.6f
                    l.copy(booleanOps = l.booleanOps + BooleanOp(PathOp.Cutout, if (l.shape is ShapeSpec.Rectangle) ShapeSpec.Rectangle((l.shape as ShapeSpec.Rectangle).corners) else l.shape, Frame((l.frame.width - w) / 2f, (l.frame.height - h) / 2f, w, h)))
                } else l.copy(booleanOps = l.booleanOps.filterNot { it.op == PathOp.Cutout })
            }
        })
    }
    if (cut != null) {
        val ratio = cut.frame.width / layer.frame.width.coerceAtLeast(1f)
        LabeledSlider("Hole size", ratio * 100f, 10f..95f, { pct ->
            vm.editSelected("hole") { l ->
                l as Layer.Shape
                val w = l.frame.width * pct / 100f
                val h = l.frame.height * pct / 100f
                l.copy(booleanOps = l.booleanOps.map { if (it.op == PathOp.Cutout) it.copy(frame = Frame((l.frame.width - w) / 2f, (l.frame.height - h) / 2f, w, h)) else it })
            }
        }, { "${it.roundToInt()}%" })
    }
}

@Composable
fun OutlineEditor(stroke: Stroke?, onChange: (Stroke?, String) -> Unit) {
    LabeledSlider("Outline", stroke?.width ?: 0f, 0f..12f, { w -> onChange(if (w < 0.25f) null else (stroke ?: Stroke(w)).copy(width = w), "stroke") }, { "%.1f".format(it) })
    if (stroke != null) SwatchRow(stroke.fill.primaryColor(), { onChange(stroke.copy(fill = Fill.Solid(it.toArgb32())), "strokecolor") })
}
