package dev.widgetmaker.editor.notes

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.widgetmaker.editor.panels.RichNoteEditor
import dev.widgetmaker.model.LineKind
import dev.widgetmaker.model.Note

private val Accent = Color(0xFF5B5BF6)

/**
 * The notebook: every note, newest first. With [picking] it chooses the note a widget shows,
 * and [onPick] gets the tapped note.
 */
@Composable
fun NotesListScreen(
    book: NoteBookStore,
    picking: Boolean,
    onBack: () -> Unit,
    onOpen: (String) -> Unit,
    onPick: (String) -> Unit = {},
    /** The note the widget shows now, marked in the list. */
    selected: String? = null,
    /** A note made with "New note", before it opens. */
    onCreated: (String) -> Unit = {},
) {
    val notes by book.notes.collectAsState()
    BackHandler(onBack = onBack)
    Screen {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 4.dp, end = 16.dp, top = 8.dp, bottom = 4.dp)) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
                Column(Modifier.weight(1f).padding(start = 4.dp)) {
                    Text(if (picking) "Choose a note" else "Notes", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                    if (picking) Text("Tap a note to show it on the widget", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (notes.isEmpty()) {
                Column(
                    Modifier.fillMaxSize().padding(32.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(Icons.Rounded.Edit, null, Modifier.size(48.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.size(12.dp))
                    Text("No notes yet", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.size(4.dp))
                    Text(
                        "Write a note, then show it on any Notes widget.",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
                    )
                }
            } else {
                LazyVerticalStaggeredGrid(
                    columns = StaggeredGridCells.Adaptive(160.dp),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 112.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalItemSpacing = 12.dp,
                    modifier = Modifier.fillMaxSize().navigationBarsPadding(),
                ) {
                    items(notes, key = { it.id }) { n -> NoteCard(n, current = n.id == selected) { if (picking) onPick(n.id) else onOpen(n.id) } }
                }
            }
        }
        ExtendedFloatingActionButton(
            onClick = {
                val n = Note()
                book.save(n)
                onCreated(n.id)
                onOpen(n.id)
            },
            containerColor = Accent, contentColor = Color.White,
            icon = { Icon(Icons.Rounded.Add, null) }, text = { Text("New note") },
            modifier = Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(20.dp),
        )
    }
}

@Composable
private fun NoteCard(n: Note, current: Boolean = false, onClick: () -> Unit) {
    Surface(
        onClick = onClick, shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.fillMaxWidth(),
        border = if (current) androidx.compose.foundation.BorderStroke(2.dp, Accent) else null,
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (current) Text("On this widget", style = MaterialTheme.typography.labelMedium, color = Accent)
            if (n.title.isNotBlank()) Text(n.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            val lines = n.body.lineTexts().withIndex().filter { it.value.isNotBlank() }.take(8)
            if (lines.isEmpty() && n.title.isBlank()) Text("Empty note", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            for ((i, t) in lines) {
                val line = n.body.line(i)
                val mark = when (line.kind) {
                    LineKind.Check -> if (line.checked) "☑  " else "☐  "
                    LineKind.Bullet -> "•  "
                    else -> ""
                }
                Text(
                    mark + t, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    style = if (line.kind == LineKind.Heading) MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold) else MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textDecoration = if (line.checked) TextDecoration.LineThrough else null,
                )
            }
        }
    }
}

/** Writes one note. Every change saves; leaving an empty note throws it away. */
@Composable
fun NoteEditScreen(
    book: NoteBookStore, noteId: String, onBack: () -> Unit, onDeleted: () -> Unit = {},
    /** Set when opened from a widget: show a different note there. */
    onChangeNote: (() -> Unit)? = null,
) {
    var note by remember(noteId) { mutableStateOf(book.get(noteId) ?: Note(id = noteId)) }
    var confirmDelete by remember { mutableStateOf(false) }
    // A new note starts with the cursor in the title.
    val titleFocus = remember { androidx.compose.ui.focus.FocusRequester() }
    androidx.compose.runtime.LaunchedEffect(noteId) { if (note.isEmpty) runCatching { titleFocus.requestFocus() } }
    fun change(n: Note) { note = n; book.save(n) }
    val leave = {
        if (note.isEmpty) { book.delete(note.id); onDeleted() }
        onBack()
    }
    BackHandler(onBack = leave)
    Screen {
        Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp)) {
                IconButton(onClick = leave) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
                Spacer(Modifier.weight(1f))
                if (onChangeNote != null) {
                    TextButton(onClick = { if (note.isEmpty) book.delete(note.id); onChangeNote() }) {
                        Icon(Icons.Rounded.SwapHoriz, null, Modifier.size(20.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("Change note")
                    }
                }
                IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Rounded.Delete, "Delete note") }
            }
            Column(Modifier.fillMaxSize().padding(horizontal = 20.dp).navigationBarsPadding(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                BasicTextField(
                    value = note.title, onValueChange = { change(note.copy(title = it.replace("\n", " "))) },
                    textStyle = MaterialTheme.typography.headlineSmall.copy(color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary), singleLine = true,
                    modifier = Modifier.fillMaxWidth().focusRequester(titleFocus),
                    decorationBox = { inner ->
                        Box {
                            if (note.title.isEmpty()) Text("Title", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            inner()
                        }
                    },
                )
                RichNoteEditor(
                    doc = note.body, key = noteId, baseSize = 15f, baseFont = null,
                    update = { _, f -> change(note.copy(body = f(note.body))) },
                    placeholder = "Write your note here…", plainField = true,
                    modifier = Modifier.weight(1f).padding(bottom = 8.dp),
                )
            }
        }
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete this note?") },
            text = { Text("Widgets showing it go back to their own text.") },
            confirmButton = { TextButton(onClick = { confirmDelete = false; book.delete(note.id); onDeleted(); onBack() }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun Screen(content: @Composable androidx.compose.foundation.layout.BoxScope.() -> Unit) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onBackground) {
            Box(Modifier.fillMaxSize(), content = content)
        }
    }
}
