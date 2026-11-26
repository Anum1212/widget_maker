package dev.widgetmaker.editor.panels

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AlignHorizontalCenter
import androidx.compose.material.icons.rounded.AlignHorizontalLeft
import androidx.compose.material.icons.rounded.AlignHorizontalRight
import androidx.compose.material.icons.rounded.AlignVerticalBottom
import androidx.compose.material.icons.rounded.AlignVerticalCenter
import androidx.compose.material.icons.rounded.AlignVerticalTop
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.HorizontalDistribute
import androidx.compose.material.icons.rounded.VerticalDistribute
import androidx.compose.material.icons.rounded.Workspaces
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import dev.widgetmaker.editor.EditorState
import dev.widgetmaker.editor.EditorViewModel
import dev.widgetmaker.model.PathOp
import dev.widgetmaker.model.geometry.AlignEdge

private val AlignTiles: List<Triple<AlignEdge, ImageVector, String>> = listOf(
    Triple(AlignEdge.Left, Icons.Rounded.AlignHorizontalLeft, "Left"),
    Triple(AlignEdge.CenterX, Icons.Rounded.AlignHorizontalCenter, "Center"),
    Triple(AlignEdge.Right, Icons.Rounded.AlignHorizontalRight, "Right"),
    Triple(AlignEdge.Top, Icons.Rounded.AlignVerticalTop, "Top"),
    Triple(AlignEdge.CenterY, Icons.Rounded.AlignVerticalCenter, "Middle"),
    Triple(AlignEdge.Bottom, Icons.Rounded.AlignVerticalBottom, "Bottom"),
)

/** Shown while several layers are selected: line them up, space them out, group or combine them. */
@Composable
fun MultiPanel(state: EditorState, vm: EditorViewModel) {
    val count = state.selectionIds.size
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("$count layers selected", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        IconButton(onClick = vm::duplicateSelected) { Icon(Icons.Rounded.ContentCopy, "Duplicate all") }
        IconButton(onClick = vm::deleteSelected) { Icon(Icons.Rounded.DeleteOutline, "Delete all") }
        IconButton(onClick = { vm.select(null) }) { Icon(Icons.Rounded.Close, "Done") }
    }
    Text(
        "Drag any of them to move them together. Long-press a layer to add or remove it.",
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Align", style = MaterialTheme.typography.labelLarge)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(AlignTiles) { (edge, icon, label) ->
                ThumbnailTile(label, false, { vm.alignSelection(edge) }, size = 52.dp) { Icon(icon, "Align $label") }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Space evenly", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
            ThumbnailTile("Across", false, { vm.distributeSelection(horizontal = true) }, size = 52.dp) {
                Icon(Icons.Rounded.HorizontalDistribute, "Space evenly across")
            }
            ThumbnailTile("Down", false, { vm.distributeSelection(horizontal = false) }, size = 52.dp) {
                Icon(Icons.Rounded.VerticalDistribute, "Space evenly down")
            }
        }
        if (count < 3) {
            Text("Spacing evenly needs 3 or more layers.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        FilledTonalButton(onClick = vm::groupSelection) {
            Icon(Icons.Rounded.Workspaces, null, Modifier.size(18.dp)); Spacer(Modifier.size(8.dp)); Text("Make Freeform Group")
        }
        if (vm.canCombineSelection()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Combine shapes", style = MaterialTheme.typography.labelLarge)
                InfoTip("Combine shapes", "Turns the selected shapes into one outline: merged together, cut out of the bottom one, only where they overlap, or everything except the overlap.")
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(PathOp.Merge to "Merge", PathOp.Cutout to "Cut out", PathOp.Intersect to "Overlap", PathOp.Exclude to "Exclude").forEach { (op, label) ->
                    FilledTonalButton(onClick = { vm.combineSelection(op) }, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp)) { Text(label) }
                }
            }
        }
    }
}
