package dev.widgetmaker.editor.gallery

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.widgetmaker.model.ComposeStyle
import dev.widgetmaker.model.SmartCompose
import dev.widgetmaker.model.Template
import dev.widgetmaker.model.Topic
import dev.widgetmaker.model.WidgetProject

/** Behind design previews: a dark, neutral wallpaper stand-in. */
private val PreviewBack = Color(0xFF24262D)

/**
 * "New widget": Smart Compose straight away (topics, a style and a size), or an empty canvas.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewWidgetSheet(onDismiss: () -> Unit, onBlank: () -> Unit, onCreate: (WidgetProject) -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        ComposePage(listOf(Topic.Clock, Topic.Weather), onBack = onDismiss, onBlank = onBlank, onCreate = onCreate)
    }
}

@Composable
private fun Header(title: String) {
    Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 12.dp))
}

/** A design drawn on the dark preview backdrop. */
@Composable
private fun Preview(project: WidgetProject, modifier: Modifier, padding: Int = 10) {
    Box(modifier.clip(RoundedCornerShape(16.dp)).background(PreviewBack)) {
        DesignPreview(project, Modifier.fillMaxSize().padding(padding.dp))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ComposePage(start: List<Topic>, onBack: () -> Unit, onBlank: () -> Unit, onCreate: (WidgetProject) -> Unit) {
    var topics by remember { mutableStateOf(start) }
    var style by remember { mutableStateOf(ComposeStyle.Bento) }
    var canvas by remember { mutableStateOf(SmartCompose.canvases.first { it.columns == 4 && it.rows == 2 }) }
    var name by remember { mutableStateOf<String?>(null) }
    val shownName = name ?: SmartCompose.defaultName(topics)
    val preview = remember(topics, style, canvas) { SmartCompose.build(topics, style, canvas.columns, canvas.rows) }

    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 16.dp)) {
        Header("New widget")
        // The empty canvas comes first; its size is picked next.
        Surface(
            onClick = onBlank, shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.padding(horizontal = 20.dp).fillMaxWidth(),
        ) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.AddCircleOutline, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
                Column(Modifier.padding(start = 14.dp)) {
                    Text("Start with an empty canvas", style = MaterialTheme.typography.titleMedium)
                    Text("Pick a size, then add elements yourself.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Row(Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.AutoAwesome, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
            Text("Smart Compose", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 8.dp))
        }
        Text(
            "Pick 1–3 topics, a style and a size. You get a layout you can change in every detail.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 20.dp).padding(bottom = 12.dp),
        )
        Preview(preview, Modifier.padding(horizontal = 20.dp).fillMaxWidth().height(170.dp), padding = 14)

        Section("Topics (1–${SmartCompose.MAX_TOPICS})")
        FlowRow(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Topic.entries.filter { it != Topic.Steps }.forEach { t ->
                val on = t in topics
                FilterChip(
                    selected = on,
                    onClick = {
                        topics = when {
                            on && topics.size > 1 -> topics - t
                            !on && topics.size < SmartCompose.MAX_TOPICS -> topics + t
                            else -> topics
                        }
                    },
                    enabled = on || topics.size < SmartCompose.MAX_TOPICS,
                    label = { Text(t.chip) },
                )
            }
        }

        Section("Visual style")
        FlowRow(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ComposeStyle.entries.forEach { s -> FilterChip(selected = s == style, onClick = { style = s }, label = { Text(s.label) }) }
        }

        Section("Choose your canvas")
        val perRow = 3
        Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SmartCompose.canvases.chunked(perRow).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { c ->
                        CanvasCard(c.columns, c.rows, c.label, c == canvas, Modifier.weight(1f)) { canvas = c }
                    }
                    repeat(perRow - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }

        Section("Name")
        OutlinedTextField(
            value = shownName, onValueChange = { name = it }, singleLine = true,
            modifier = Modifier.padding(horizontal = 20.dp).fillMaxWidth(),
        )
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("Cancel") }
            Spacer(Modifier.width(8.dp))
            Button(onClick = { onCreate(SmartCompose.build(topics, style, canvas.columns, canvas.rows, shownName.ifBlank { SmartCompose.defaultName(topics) })) }) {
                Text("Start building")
            }
        }
    }
}

@Composable
private fun Section(title: String) {
    Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 10.dp))
}

/** A canvas size as a little grid of its cells, with its name. */
@Composable
private fun CanvasCard(columns: Int, rows: Int, label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        onClick = onClick, modifier = modifier.height(96.dp), shape = RoundedCornerShape(16.dp),
        color = if (selected) scheme.primaryContainer else scheme.surfaceContainerHigh,
        border = if (selected) androidx.compose.foundation.BorderStroke(1.5.dp, scheme.primary) else null,
    ) {
        Column(Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Box(Modifier.height(40.dp), contentAlignment = Alignment.Center) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    repeat(rows) {
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            repeat(columns) {
                                Box(Modifier.size(8.dp).clip(RoundedCornerShape(2.dp)).background(if (selected) scheme.primary else scheme.outline))
                            }
                        }
                    }
                }
            }
            Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 2, modifier = Modifier.padding(top = 6.dp))
        }
    }
}
