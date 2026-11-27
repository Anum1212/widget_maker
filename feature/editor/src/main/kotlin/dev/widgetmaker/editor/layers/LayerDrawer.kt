package dev.widgetmaker.editor.layers

import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import dev.widgetmaker.editor.EditorState
import dev.widgetmaker.editor.EditorViewModel
import dev.widgetmaker.editor.LayerThumbnail
import dev.widgetmaker.editor.ThumbBackdrop
import dev.widgetmaker.model.GroupLayout
import dev.widgetmaker.model.Layer
import dev.widgetmaker.model.tree.LayerTree
import kotlin.math.roundToInt

private val RowHeight = 60.dp

/**
 * Slide-over layer list, top-most first. Each row has a live thumbnail drawn by the real
 * renderer, a drag handle, and visibility and lock toggles. Dragging the handle reorders the
 * layer among its siblings.
 */
@Composable
@OptIn(ExperimentalFoundationApi::class)
fun LayerDrawer(state: EditorState, vm: EditorViewModel, modifier: Modifier = Modifier) {
    val rows = remember(state.project.layers) { LayerTree.flatten(state.project.layers) }
    val rowPx = with(LocalDensity.current) { RowHeight.toPx() }
    var draggingId by remember { mutableStateOf<String?>(null) }
    var dragOffset by remember { mutableFloatStateOf(0f) }

    Surface(
        modifier = modifier.fillMaxHeight().width(312.dp),
        shape = RoundedCornerShape(topStart = 28.dp, bottomStart = 28.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shadowElevation = 24.dp,
    ) {
        Column(Modifier.statusBarsPadding().padding(top = 8.dp)) {
            Row(Modifier.padding(start = 20.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Layers", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                IconButton(onClick = { vm.setLayersOpen(false) }) { Icon(Icons.Rounded.Close, "Close layers") }
            }
            LazyColumn(Modifier.fillMaxSize().padding(horizontal = 8.dp)) {
                items(rows, key = { it.layer.id }) { row ->
                    val l = row.layer
                    val isDragging = draggingId == l.id
                    val selected = l.id in state.selectionIds
                    val inAutoLayout = row.parentId?.let { (LayerTree.find(state.project.layers, it) as? Layer.Group)?.layout != GroupLayout.Freeform } ?: false
                    Row(
                        Modifier
                            .zIndex(if (isDragging) 1f else 0f)
                            .graphicsLayer { translationY = if (isDragging) dragOffset else 0f }
                            .then(if (isDragging) Modifier.shadow(12.dp, RoundedCornerShape(16.dp)) else Modifier)
                            .fillMaxWidth().height(RowHeight)
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                when {
                                    isDragging -> MaterialTheme.colorScheme.surfaceContainerHighest
                                    selected -> MaterialTheme.colorScheme.primaryContainer
                                    else -> MaterialTheme.colorScheme.surfaceContainer
                                },
                            )
                            .combinedClickable(
                                onClickLabel = "Select", onLongClickLabel = if (selected) "Remove from selection" else "Add to selection",
                                onLongClick = { vm.toggleInSelection(l.id) },
                                onClick = { vm.select(l.id) },
                            )
                            .semantics { stateDescription = if (selected) "Selected" else "Not selected" }
                            .padding(start = (8 + row.depth * 18).dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Rounded.DragIndicator, "Drag to reorder",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(28.dp).pointerInput(l.id) {
                                detectVerticalDragGestures(
                                    onDragStart = { draggingId = l.id; dragOffset = 0f },
                                    onVerticalDrag = { ch, dy -> ch.consume(); dragOffset += dy },
                                    onDragEnd = {
                                        // The list is top-most first, so dragging up moves the layer toward the front.
                                        vm.reorderBy(l.id, -(dragOffset / rowPx).roundToInt())
                                        draggingId = null; dragOffset = 0f
                                    },
                                    onDragCancel = { draggingId = null; dragOffset = 0f },
                                )
                            },
                        )
                        Box(
                            Modifier.padding(horizontal = 6.dp).size(44.dp).clip(RoundedCornerShape(10.dp))
                                .background(ThumbBackdrop).alpha(if (l.visible) 1f else 0.4f),
                        ) { LayerThumbnail(l, Modifier.fillMaxSize()) }
                        Column(Modifier.weight(1f).padding(start = 4.dp)) {
                            Text(l.name, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                kindLabel(l, inAutoLayout), style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1,
                            )
                        }
                        IconButton(onClick = { vm.toggleVisible(l.id) }, modifier = Modifier.size(48.dp)) {
                            Icon(if (l.visible) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff, if (l.visible) "Hide" else "Show")
                        }
                        IconButton(onClick = { vm.toggleLocked(l.id) }, modifier = Modifier.size(48.dp)) {
                            Icon(
                                if (l.locked) Icons.Rounded.Lock else Icons.Rounded.LockOpen, if (l.locked) "Unlock" else "Lock",
                                tint = if (l.locked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                }
            }
        }
    }
}

private fun kindLabel(l: Layer, inAuto: Boolean): String = when (l) {
    is Layer.Shape -> "Shape"
    is Layer.Text -> "Text"
    is Layer.Image -> l.live?.label ?: "Image"
    is Layer.Icon -> "Icon · ${l.icon}"
    is Layer.MonthGrid -> "Month calendar"
    is Layer.WordClock -> "Word clock"
    is Layer.Notes -> "Notes · ${l.doc.lineCount} lines"
    is Layer.Progress -> if (l.style is dev.widgetmaker.model.ProgressStyle.Ring) "Progress ring" else "Progress bar"
    is Layer.Group -> when (l.layout) {
        GroupLayout.Freeform -> "Freeform Group · ${l.children.size}"
        is GroupLayout.AutoRow -> "Auto-Row · ${l.children.size}"
        is GroupLayout.AutoColumn -> "Auto-Column · ${l.children.size}"
    }
} + (if (inAuto) " · auto-placed" else "") + (if (l.tapAction != null) " · tappable" else "")
