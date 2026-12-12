package dev.widgetmaker.editor.panels

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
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
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.widgetmaker.editor.EditorState
import dev.widgetmaker.editor.EditorViewModel
import dev.widgetmaker.editor.LayerThumbnail
import dev.widgetmaker.editor.rules.RulesSheet
import dev.widgetmaker.editor.home.TapActionSheet
import androidx.compose.runtime.remember
import dev.widgetmaker.model.Argb
import dev.widgetmaker.model.CrossAlign
import dev.widgetmaker.model.DataRef
import dev.widgetmaker.model.Fill
import dev.widgetmaker.model.GroupLayout
import dev.widgetmaker.model.Layer
import dev.widgetmaker.model.iconStyle
import dev.widgetmaker.model.ProgressStyle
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
            when {
                state.isMulti -> MultiPanel(state, vm)
                layer == null -> AddPanel(vm)
                else -> LayerPanel(layer, state, vm, maxHeight)
            }
        }
    }
}

@Composable
private fun LayerPanel(layer: Layer, state: EditorState, vm: EditorViewModel, maxHeight: Dp) {
    val tabs: List<String> = when (layer) {
        is Layer.Shape -> ShapeTab.entries.map { it.label }
        is Layer.Text -> TextTab.entries.map { it.label }
        is Layer.Group -> GroupTab.entries.map { it.label }
        is Layer.Image -> ImageTab.entries.map { it.label }
        is Layer.Progress -> ProgressTab.entries.map { it.label }
        is Layer.Icon -> IconTab.entries.map { it.label }
        is Layer.MonthGrid -> MonthTab.entries.map { it.label }
        is Layer.WordClock -> WordTab.entries.map { it.label }
        is Layer.Notes -> NotesTab.entries.map { it.label }
    } + "Glass" // every layer: opacity, blur and frost
    val kind = layer::class.simpleName ?: "Layer"
    val tabIndex = (state.panelTabs[kind] ?: 0).coerceIn(0, tabs.lastIndex)

    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(dev.widgetmaker.editor.ThumbBackdrop)) {
            LayerThumbnail(layer, Modifier.fillMaxSize())
        }
        Spacer(Modifier.size(12.dp))
        Text(layer.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        var tapOpen by remember { mutableStateOf(false) }
        IconButton(onClick = { tapOpen = true }) {
            BadgedBox(badge = { if (layer.tapAction != null) Badge() }) { Icon(Icons.Rounded.TouchApp, "When tapped") }
        }
        if (tapOpen) TapActionSheet(layer, vm, onDismiss = { tapOpen = false })
        var rulesOpen by remember { mutableStateOf(false) }
        IconButton(onClick = { rulesOpen = true }) {
            BadgedBox(badge = { if (layer.rules.isNotEmpty()) Badge { Text(layer.rules.size.toString()) } }) {
                Icon(Icons.Rounded.Bolt, "Rules")
            }
        }
        if (rulesOpen) RulesSheet(layer, state, vm, onDismiss = { rulesOpen = false })
        IconButton(onClick = vm::duplicateSelected) { Icon(Icons.Rounded.ContentCopy, "Duplicate") }
        IconButton(onClick = vm::deleteSelected) { Icon(Icons.Rounded.DeleteOutline, "Delete") }
        IconButton(onClick = { vm.select(null) }) { Icon(Icons.Rounded.Close, "Done") }
    }
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 8.dp)) {
        items(tabs.size) { i ->
            FilterChip(
                selected = i == tabIndex, onClick = { vm.setPanelTab(kind, i) }, label = { Text(tabs[i]) },
                shape = CircleShape,
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
            )
        }
    }
    Column(Modifier.heightIn(max = maxHeight).verticalScroll(rememberScrollState()).padding(bottom = 4.dp)) {
        if (tabIndex == tabs.lastIndex) GlassTab(layer, vm) else when (layer) {
            is Layer.Shape -> ShapePanel(layer, ShapeTab.entries[tabIndex], state.project, vm)
            is Layer.Text -> TextPanel(layer, TextTab.entries[tabIndex], state.project, vm, state.editTextRequest)
            is Layer.Group -> GroupPanel(layer, GroupTab.entries[tabIndex], state, vm)
            is Layer.Image -> ImagePanel(layer, ImageTab.entries[tabIndex], state, vm)
            is Layer.Progress -> ProgressPanel(layer, ProgressTab.entries[tabIndex], state, vm)
            is Layer.Icon -> IconPanel(layer, IconTab.entries[tabIndex], state, vm)
            is Layer.MonthGrid -> MonthPanel(layer, MonthTab.entries[tabIndex], state, vm)
            is Layer.WordClock -> WordClockPanel(layer, WordTab.entries[tabIndex], state, vm)
            is Layer.Notes -> NotesPanel(layer, NotesTab.entries[tabIndex], state, vm)
        }
    }
}

// ---- Add ------------------------------------------------------------------------------------

@Composable
private fun AddPanel(vm: EditorViewModel) {
    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> uri?.let(vm::importImage) }
    var category by rememberSaveable { mutableStateOf<String?>(null) } // null = Basics
    Text("Add to widget", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(bottom = 6.dp))
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 10.dp)) {
        item {
            FilterChip(selected = category == null, onClick = { category = null }, label = { Text("Basics") }, shape = CircleShape)
        }
        items(dev.widgetmaker.model.ElementCategory.entries) { c ->
            FilterChip(selected = category == c.name, onClick = { category = c.name }, label = { Text(c.label) }, shape = CircleShape)
        }
    }
    category?.let { name ->
        ElementRow(dev.widgetmaker.model.ElementCategory.valueOf(name), vm)
        return
    }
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
        item {
            ThumbnailTile("Clock 12h", false, { vm.addText(listOf(TextSegment.Chip(DataRef.Time("h:mm a"))), "Clock 12h") }) {
                Text(
                    buildAnnotatedString {
                        append("12:30")
                        withStyle(SpanStyle(fontSize = 10.sp)) { append(" PM") }
                    },
                    fontSize = 15.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, maxLines = 1, softWrap = false,
                )
            }
        }
        item {
            ThumbnailTile("Photo", false, { pickImage.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                Icon(Icons.Rounded.Image, null, modifier = Modifier.size(28.dp), tint = MaterialTheme.colorScheme.primary)
            }
        }
        item {
            ThumbnailTile("Battery bar", false, { vm.addProgress(ring = false) }) {
                LayerThumbnail(Layer.Progress(id = "pb", frame = Frame(0f, 0f, 48f, 14f)), Modifier.fillMaxSize(), padding = 0.15f)
            }
        }
        item {
            ThumbnailTile("Battery ring", false, { vm.addProgress(ring = true) }) {
                LayerThumbnail(Layer.Progress(id = "pr", frame = Frame(0f, 0f, 40f, 40f), style = ProgressStyle.Ring(thickness = 6f)), Modifier.fillMaxSize(), padding = 0.2f)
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

enum class GroupTab(val label: String) { Layout("Layout"), Mask("Fit Inside Shape"), Effects("Effects"), Size("Size") }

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


@Composable
private fun GroupPanel(group: Layer.Group, tab: GroupTab, state: EditorState, vm: EditorViewModel) {
    fun edit(k: String?, f: (Layer.Group) -> Layer.Group) = vm.editSelected(k) { f(it as Layer.Group) }
    when (tab) {
        GroupTab.Layout -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (group.iconStyle() != null) IconStylePicker(group, vm)
            ClockHandPicker(group, vm)
            // Weather icons and groups of weather text can show a later day of the forecast.
            dev.widgetmaker.model.Forecast.dayOf(group)?.let { day ->
                Text("Forecast day", style = MaterialTheme.typography.labelLarge)
                Segmented(dev.widgetmaker.editor.text.ForecastDays, day) { d -> edit(null) { dev.widgetmaker.model.Forecast.setDay(it, d) as Layer.Group } }
            }
            FlipPicker(group, vm)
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
            MaskPicker(group.mask) { m -> edit(null) { it.copy(mask = m) } }
        }
        GroupTab.Effects -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Colors for everything in this group", style = MaterialTheme.typography.labelLarge)
            AdjustControls(group.adjust) { a, k -> vm.editSelected("adj-$k") { (it as Layer.Group).copy(adjust = a) } }
        }
        GroupTab.Size -> SizeTab(group, state.project, vm)
    }
}
