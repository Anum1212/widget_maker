package dev.widgetmaker.editor.gallery

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.widgetmaker.model.WidgetSize

/** Common sizes, as quick picks above the grid. */
private val Common = listOf(1 to 1, 2 to 2, 4 to 1, 4 to 2, 4 to 4, 5 to 2, 5 to 3, 5 to 4, 5 to 5, 1 to 4)

/**
 * A grid of home-screen cells, up to [WidgetSize.MAX] each way: tap a cell and the widget spans from the top-left corner to it.
 * Shows the size as "4 × 2" (columns × rows) and the canvas it gives.
 */
@Composable
fun SizeGrid(columns: Int, rows: Int, onPick: (Int, Int) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text("$columns × $rows", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
        Text(
            "$columns ${if (columns == 1) "column" else "columns"}, $rows ${if (rows == 1) "row" else "rows"}",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(16.dp))
        Column(
            Modifier.width(300.dp).clip(RoundedCornerShape(20.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest).padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            for (r in 1..WidgetSize.MAX) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (c in 1..WidgetSize.MAX) {
                    val on = c <= columns && r <= rows
                    Box(
                        Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(12.dp))
                            .background(if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface)
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                            .semantics { contentDescription = "$c by $r"; selected = c == columns && r == rows }
                            .clickable { onPick(c, r) },
                    )
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(Common) { (c, r) ->
                FilterChip(selected = c == columns && r == rows, onClick = { onPick(c, r) }, label = { Text("$c×$r") })
            }
        }
    }
}

/** A sheet with the size grid. [live] applies each tap at once (the editor); otherwise a button confirms. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SizeSheet(
    title: String,
    startColumns: Int,
    startRows: Int,
    confirm: String?,
    onDismiss: () -> Unit,
    note: String? = null,
    onPick: (Int, Int) -> Unit,
) {
    var c by remember { mutableIntStateOf(startColumns.coerceIn(1, WidgetSize.MAX)) }
    var r by remember { mutableIntStateOf(startRows.coerceIn(1, WidgetSize.MAX)) }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.fillMaxWidth())
            if (note != null) Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.fillMaxWidth().padding(top = 2.dp))
            Spacer(Modifier.height(16.dp))
            SizeGrid(c, r, onPick = { nc, nr -> c = nc; r = nr; if (confirm == null) onPick(nc, nr) })
            Spacer(Modifier.height(20.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                if (confirm != null) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    Spacer(Modifier.size(8.dp))
                    Button(onClick = { onPick(c, r) }) { Text(confirm) }
                } else {
                    Button(onClick = onDismiss) { Text("Done") }
                }
            }
        }
    }
}
