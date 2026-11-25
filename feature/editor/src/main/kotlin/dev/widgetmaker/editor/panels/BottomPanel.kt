package dev.widgetmaker.editor.panels

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.widgetmaker.editor.EditorState
import dev.widgetmaker.editor.EditorViewModel
import dev.widgetmaker.editor.LayerThumbnail
import dev.widgetmaker.model.Argb
import dev.widgetmaker.model.CrossAlign
import dev.widgetmaker.model.DataRef
import dev.widgetmaker.model.Fill
import dev.widgetmaker.model.GroupLayout
import dev.widgetmaker.model.Layer
import dev.widgetmaker.model.ShapeSpec
import dev.widgetmaker.model.TextSegment
import dev.widgetmaker.model.geometry.Frame

/**
 * The contextual bottom sheet. With nothing selected it shows "Add". With a layer selected it
 * shows up to five essential tabs for that layer type. EditorScreen slides it away during drags.
 */
@Composable
fun BottomPanel(state: EditorState, vm: EditorViewModel, maxHeight: Dp, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 2.dp,
        shadowElevation = 16.dp,
    ) {
        Column(Modifier.navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 12.dp)) {
            Box(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 6.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.size(width = 36.dp, height = 4.dp).clip(CircleShape).background(MaterialTheme.colorScheme.outline))
            }
            val layer = state.selected
            if (layer == null) AddPanel(vm) else LayerPanel(layer, state, vm, maxHeight)
        }
    }
}

@Composable
private fun LayerPanel(layer: Layer, state: EditorState, vm: EditorViewModel, maxHeight: Dp) {
    val tabs: List<String> = when (layer) {
        is Layer.Shape -> ShapeTab.entries.map { it.label }
        is Layer.Text -> TextTab.entries.map { it.label }
        is Layer.Group -> GroupTab.entries.map { it.label }
        is Layer.Image -> listOf("Size")
    }
    var tabIndex by rememberSaveable(layer::class.simpleName) { mutableStateOf(if (layer is Layer.Text) 0 else 0) }
    if (tabIndex > tabs.lastIndex) tabIndex = 0
    LaunchedEffect(state.editTextRequest) { if (state.editTextRequest > 0 && layer is Layer.Text) tabIndex = 0 }

    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(dev.widgetmaker.editor.ThumbBackdrop)) {
            LayerThumbnail(layer, Modifier.fillMaxSize())
        }
        Spacer(Modifier.size(12.dp))
        Text(layer.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        IconButton(onClick = vm::duplicateSelected) { Icon(Icons.Rounded.ContentCopy, "Duplicate") }
        IconButton(onClick = vm::deleteSelected) { Icon(Icons.Rounded.DeleteOutline, "Delete") }
        IconButton(onClick = { vm.select(null) }) { Icon(Icons.Rounded.Close, "Done") }
    }
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 8.dp)) {
        items(tabs.size) { i ->
            FilterChip(
                selected = i == tabIndex, onClick = { tabIndex = i }, label = { Text(tabs[i]) },
                shape = CircleShape,
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
            )
        }
    }
    Column(Modifier.heightIn(max = maxHeight).verticalScroll(rememberScrollState()).padding(bottom = 4.dp)) {
        when (layer) {
            is Layer.Shape -> ShapePanel(layer, ShapeTab.entries[tabIndex], state.project, vm)
            is Layer.Text -> TextPanel(layer, TextTab.entries[tabIndex], state.project, vm, state.editTextRequest)
            is Layer.Group -> GroupPanel(layer, GroupTab.entries[tabIndex], state, vm)
            is Layer.Image -> SizeTab(layer, state.project, vm)
        }
    }
}

// ---- Add ------------------------------------------------------------------------------------

@Composable
private fun AddPanel(vm: EditorViewModel) {
    Text("Add to widget", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(bottom = 10.dp))
    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            ThumbnailTile("Text", false, { vm.addText() }) {
                Icon(Icons.Rounded.TextFields, null, modifier = Modifier.size(28.dp), tint = MaterialTheme.colorScheme.primary)
            }
        }
        item {
            ThumbnailTile("Clock", false, { vm.addText(listOf(TextSegment.Chip(DataRef.Time())), "Clock") }) {
                Text("12:30", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            }
        }
        items(ShapeChoices) { (name, spec) ->
            ThumbnailTile(name, false, { vm.addShape(spec, name) }) {
                LayerThumbnail(Layer.Shape(id = "t", frame = Frame(0f, 0f, 40f, if (spec is ShapeSpec.Pill || spec is ShapeSpec.Rectangle) 28f else 40f), shape = spec, fill = Fill.Solid(Argb.hex(0xFFB4A8FF))), Modifier.fillMaxSize(), padding = 0.2f)
            }
        }
        item {
            ThumbnailTile("Ring", false, vm::addRing) {
                Canvas(Modifier.size(36.dp)) { drawCircle(Color(0xFFB4A8FF), size.minDimension / 2f, style = androidx.compose.ui.graphics.drawscope.Stroke(size.minDimension * 0.2f)) }
            }
        }
        item {
            ThumbnailTile("Auto-Row", false, vm::addAutoRow) { Canvas(Modifier.size(40.dp)) { drawLayoutDiagram(GroupLayout.AutoRow()) } }
        }
    }
    Text(
        "Tap a layer on the canvas to edit it. Drag to move, pull a corner to resize, twist with two fingers to rotate.",
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 12.dp),
    )
}

// ---- Group ----------------------------------------------------------------------------------

enum class GroupTab(val label: String) { Layout("Layout"), Mask("Fit Inside Shape"), Size("Size") }

private fun DrawScope.drawLayoutDiagram(layout: GroupLayout) {
    val c = Color(0xFFB4A8FF)
    val r = CornerRadius(3.dp.toPx())
    when (layout) {
        GroupLayout.Freeform -> {
            drawRoundRect(c, Offset(size.width * 0.05f, size.height * 0.1f), Size(size.width * 0.45f, size.height * 0.35f), r)
            drawRoundRect(c.copy(alpha = 0.7f), Offset(size.width * 0.35f, size.height * 0.45f), Size(size.width * 0.55f, size.height * 0.4f), r)
        }
        is GroupLayout.AutoRow -> repeat(3) { i ->
            drawRoundRect(c.copy(alpha = 1f - i * 0.25f), Offset(size.width * (0.04f + i * 0.33f), size.height * 0.3f), Size(size.width * 0.26f, size.height * 0.4f), r)
        }
        is GroupLayout.AutoColumn -> repeat(3) { i ->
            drawRoundRect(c.copy(alpha = 1f - i * 0.25f), Offset(size.width * 0.2f, size.height * (0.04f + i * 0.33f)), Size(size.width * 0.6f, size.height * 0.26f), r)
        }
    }
}

private val MaskChoices: List<Pair<String, ShapeSpec?>> = listOf(
    "None" to null,
    "Rounded" to ShapeSpec.Rectangle(dev.widgetmaker.model.CornerRadii.all(20f)),
    "Circle" to ShapeSpec.Ellipse,
    "Squircle" to ShapeSpec.Squircle(),
    "Hexagon" to ShapeSpec.Polygon(6, 4f),
    "Arch" to ShapeSpec.Arch(),
    "Blob" to ShapeSpec.Blob(seed = 3),
)

@Composable
private fun GroupPanel(group: Layer.Group, tab: GroupTab, state: EditorState, vm: EditorViewModel) {
    fun edit(k: String?, f: (Layer.Group) -> Layer.Group) = vm.editSelected(k) { f(it as Layer.Group) }
    when (tab) {
        GroupTab.Layout -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val options = listOf<Pair<String, GroupLayout>>("Freeform" to GroupLayout.Freeform, "Auto-Row" to GroupLayout.AutoRow(), "Auto-Column" to GroupLayout.AutoColumn())
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                options.forEach { (name, l) ->
                    ThumbnailTile(name, l::class == group.layout::class, { if (l::class != group.layout::class) edit(null) { it.copy(layout = l) } }) {
                        Canvas(Modifier.size(40.dp)) { drawLayoutDiagram(l) }
                    }
                }
            }
            val desc = when (group.layout) {
                GroupLayout.Freeform -> "Layers stay wherever you drag them."
                is GroupLayout.AutoRow -> "Layers line up side by side with even gaps. Reorder them in the Layers drawer."
                is GroupLayout.AutoColumn -> "Layers stack top to bottom with even gaps. Reorder them in the Layers drawer."
            }
            Text(desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            when (val l = group.layout) {
                is GroupLayout.AutoRow -> {
                    LabeledSlider("Gap", l.spacing, 0f..48f, { v -> edit("gap") { it.copy(layout = l.copy(spacing = v)) } })
                    LabeledSlider("Padding", l.padding, 0f..32f, { v -> edit("pad") { it.copy(layout = l.copy(padding = v)) } })
                    Segmented(listOf(CrossAlign.Start to "Top", CrossAlign.Center to "Middle", CrossAlign.End to "Bottom"), l.align) { a -> edit(null) { it.copy(layout = l.copy(align = a)) } }
                }
                is GroupLayout.AutoColumn -> {
                    LabeledSlider("Gap", l.spacing, 0f..48f, { v -> edit("gap") { it.copy(layout = l.copy(spacing = v)) } })
                    LabeledSlider("Padding", l.padding, 0f..32f, { v -> edit("pad") { it.copy(layout = l.copy(padding = v)) } })
                    Segmented(listOf(CrossAlign.Start to "Left", CrossAlign.Center to "Center", CrossAlign.End to "Right"), l.align) { a -> edit(null) { it.copy(layout = l.copy(align = a)) } }
                }
                GroupLayout.Freeform -> Unit
            }
        }
        GroupTab.Mask -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Fit Inside Shape", style = MaterialTheme.typography.labelLarge)
                InfoTip("Fit Inside Shape", "Everything in this group is trimmed to the shape you pick, the way a photo fits a frame.") {
                    val c = Offset(size.width / 2f, size.height / 2f)
                    drawRect(Color(0xFF4F8CFF).copy(alpha = 0.25f), Offset(size.width * 0.2f, 4f), Size(size.width * 0.6f, size.height - 8f))
                    drawCircle(Color(0xFF4F8CFF), size.height * 0.38f, c)
                }
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(MaskChoices) { (name, spec) ->
                    ThumbnailTile(name, group.mask?.let { m -> spec != null && m::class == spec::class } ?: (spec == null), { edit(null) { it.copy(mask = spec) } }, size = 56.dp) {
                        if (spec == null) Text("—", style = MaterialTheme.typography.titleMedium)
                        else LayerThumbnail(Layer.Shape(id = "m", frame = Frame(0f, 0f, 40f, 40f), shape = spec, fill = Fill.Solid(Argb.hex(0xFF4F8CFF))), Modifier.fillMaxSize(), padding = 0.2f)
                    }
                }
            }
        }
        GroupTab.Size -> SizeTab(group, state.project, vm)
    }
}
