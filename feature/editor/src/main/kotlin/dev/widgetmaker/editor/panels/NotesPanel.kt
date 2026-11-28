package dev.widgetmaker.editor.panels

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.Alignment
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.FormatBold
import androidx.compose.material.icons.rounded.FormatColorText
import androidx.compose.material.icons.rounded.FormatItalic
import androidx.compose.material.icons.rounded.FormatListNumbered
import androidx.compose.material.icons.rounded.FormatStrikethrough
import androidx.compose.material.icons.rounded.FormatUnderlined
import androidx.compose.material.icons.rounded.Title
import androidx.compose.material3.FilledIconToggleButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import dev.widgetmaker.editor.EditorState
import dev.widgetmaker.editor.EditorViewModel
import dev.widgetmaker.model.Argb
import dev.widgetmaker.model.FontRef
import dev.widgetmaker.model.Layer
import dev.widgetmaker.model.LineKind
import dev.widgetmaker.model.NoteDoc
import dev.widgetmaker.model.NoteStyle

enum class NotesTab(val label: String) { Write("Write"), Look("Look"), Size("Size") }

@Composable
fun NotesPanel(layer: Layer.Notes, tab: NotesTab, state: EditorState, vm: EditorViewModel) {
    fun edit(k: String?, f: (Layer.Notes) -> Layer.Notes) = vm.editSelected(k) { f(it as Layer.Notes) }
    when (tab) {
        NotesTab.Write -> NoteWriter(layer, ::edit)
        NotesTab.Look -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Font", style = MaterialTheme.typography.labelLarge)
            FontChips(layer.font) { f -> edit(null) { it.copy(font = f) } }
            LabeledSlider("Text size", layer.size, 9f..40f, { v -> edit("nsize") { it.copy(size = v) } })
            LabeledSlider("Line spacing", layer.lineSpacing * 100f, 90f..200f, { v -> edit("nspace") { it.copy(lineSpacing = v / 100f) } }, { "${it.toInt()}%" })
            Text("Text color", style = MaterialTheme.typography.labelLarge)
            SwatchRow(Color(layer.color.value), { c -> edit("ncolor") { it.copy(color = c.toArgb32()) } })
            Text("Bullets and checkboxes", style = MaterialTheme.typography.labelLarge)
            SwatchRow(Color(layer.accent.value), { c -> edit("naccent") { it.copy(accent = c.toArgb32()) } })
            Text("Ticked items", style = MaterialTheme.typography.labelLarge)
            Segmented(listOf(true to "Cross out", false to "Keep as is"), layer.strikeChecked) { v -> edit(null) { it.copy(strikeChecked = v) } }
        }
        NotesTab.Size -> SizeTab(layer, state.project, vm)
    }
}

private val bundledFonts: List<Pair<String, FontRef>> by lazy {
    listOf("Sans" to FontRef.BuiltIn(), "Serif" to FontRef.BuiltIn("serif"), "Mono" to FontRef.BuiltIn("mono")) +
        dev.widgetmaker.render.BundledFonts.all.map { it.name to FontRef.BuiltIn(it.key) }
}

@Composable
internal fun FontChips(selected: FontRef?, onPick: (FontRef) -> Unit) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        items(bundledFonts.size) { i ->
            val (name, ref) = bundledFonts[i]
            FilterChip(selected = selected == ref, onClick = { onPick(ref) }, label = { Text(name) })
        }
    }
}

/**
 * Shows the note in the text field as it will look: styles, bold headings, and a checkbox,
 * bullet or number in front of each list line. The marks are display only, so the cursor skips
 * over them and the text itself never contains them.
 */
private class NoteStyles(private val doc: NoteDoc, private val baseSize: Float, private val accent: Color) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        if (doc.text != text.text) return TransformedText(text, OffsetMapping.Identity)
        val lines = doc.lineTexts()
        var number = 0
        val marks = lines.indices.map { i ->
            val l = doc.line(i)
            if (l.kind == LineKind.Number) number++ else number = 0
            when (l.kind) {
                LineKind.Check -> if (l.checked) "☑  " else "☐  "
                LineKind.Bullet -> "•  "
                LineKind.Number -> "$number.  "
                else -> ""
            }
        }
        val starts = doc.lineStarts()
        // Characters added before each line (all marks up to and including that line's own).
        val before = marks.runningFold(0) { acc, m -> acc + m.length }.drop(1)
        fun shift(o: Int): Int = o + before[doc.lineAt(o)]

        val styled = AnnotatedString.Builder().apply {
            lines.forEachIndexed { i, t ->
                if (i > 0) append("\n")
                val m = marks[i]
                if (m.isNotEmpty()) withStyleSafe(SpanStyle(color = accent, fontWeight = FontWeight.Bold)) { append(m) }
                append(t)
            }
            for (r in doc.runs) {
                val s = r.style
                val a = r.start.coerceIn(0, text.length)
                val b = r.end.coerceIn(0, text.length)
                if (a >= b) continue
                addStyle(
                    SpanStyle(
                        fontWeight = if (s.bold) FontWeight.Bold else null,
                        fontStyle = if (s.italic) FontStyle.Italic else null,
                        textDecoration = listOfNotNull(TextDecoration.Underline.takeIf { s.underline }, TextDecoration.LineThrough.takeIf { s.strike })
                            .takeIf { it.isNotEmpty() }?.let { TextDecoration.combine(it) },
                        color = s.color?.let { Color(it.value) } ?: Color.Unspecified,
                        fontSize = s.size?.let { (it / baseSize).em } ?: androidx.compose.ui.unit.TextUnit.Unspecified,
                    ),
                    shift(a), shift(b - 1) + 1,
                )
            }
            lines.forEachIndexed { i, t ->
                if (t.isEmpty()) return@forEachIndexed
                val a = shift(starts[i])
                val b = a + t.length
                when {
                    doc.line(i).kind == LineKind.Heading -> addStyle(SpanStyle(fontWeight = FontWeight.Bold, fontSize = 1.2.em), a, b)
                    doc.line(i).checked -> addStyle(SpanStyle(textDecoration = TextDecoration.LineThrough, color = Color.Gray), a, b)
                }
            }
        }.toAnnotatedString()

        val mapping = object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int = shift(offset.coerceIn(0, text.length))
            override fun transformedToOriginal(offset: Int): Int {
                for (i in lines.indices) {
                    val lineStart = starts[i] + before[i] // first text character of line i, after its mark
                    val lineEnd = lineStart + lines[i].length
                    if (offset <= lineEnd) return (offset - before[i]).coerceIn(starts[i], starts[i] + lines[i].length)
                }
                return text.length
            }
        }
        return TransformedText(styled, mapping)
    }
}

private inline fun AnnotatedString.Builder.withStyleSafe(style: SpanStyle, block: AnnotatedString.Builder.() -> Unit) {
    val i = pushStyle(style)
    try { block() } finally { pop(i) }
}

/**
 * The Write tab: which note the widget shows. A note from the Notes list stays in step with it;
 * "Its own text" keeps a note that belongs to this design only.
 */
@Composable
private fun NoteWriter(layer: Layer.Notes, edit: (String?, (Layer.Notes) -> Layer.Notes) -> Unit) {
    val book = dev.widgetmaker.editor.notes.LocalNoteBook.current
    val notes by (book?.notes ?: kotlinx.coroutines.flow.MutableStateFlow(emptyList())).collectAsState()
    var openOwn by remember { mutableStateOf(false) }
    var openShared by remember { mutableStateOf<String?>(null) }
    val shown = layer.noteId?.let { id -> notes.firstOrNull { it.id == id } }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Shows", style = MaterialTheme.typography.labelLarge)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            item { FilterChip(selected = layer.noteId == null, onClick = { edit(null) { it.copy(noteId = null) } }, label = { Text("Its own text") }) }
            items(notes.size) { i ->
                val n = notes[i]
                FilterChip(
                    selected = layer.noteId == n.id, onClick = { edit(null) { it.copy(noteId = n.id) } },
                    label = { Text(n.title.ifBlank { n.preview(1).ifBlank { "Untitled" } }.take(24)) },
                )
            }
            if (book != null) item {
                androidx.compose.material3.AssistChip(
                    onClick = {
                        val n = dev.widgetmaker.model.Note()
                        book.save(n)
                        edit(null) { it.copy(noteId = n.id) }
                        openShared = n.id
                    },
                    label = { Text("New note") },
                )
            }
        }
        Text(
            when {
                shown != null -> "This widget shows “${shown.title.ifBlank { "Untitled" }}” from your notes. Changes there show here, and ticks on the home screen save to it."
                layer.noteId != null -> "The chosen note was deleted, so the widget shows its own text."
                else -> "${layer.doc.lineCount} lines that belong to this design. On the home screen the note scrolls, and tapping a checklist item ticks it."
            },
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        androidx.compose.material3.Button(
            onClick = { if (shown != null) openShared = shown.id else openOwn = true },
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Edit note") }
    }
    if (openOwn || openShared != null) {
        androidx.compose.ui.window.Dialog(
            onDismissRequest = { openOwn = false; openShared = null },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
        ) {
            androidx.compose.material3.Surface(Modifier.fillMaxSize()) {
                val shared = openShared
                if (shared != null && book != null) {
                    dev.widgetmaker.editor.notes.NoteEditScreen(book, shared, onBack = { openShared = null }, onDeleted = { edit(null) { it.copy(noteId = null) } })
                } else {
                    NoteEditor(layer, edit, onDone = { openOwn = false })
                }
            }
        }
    }
}

/**
 * Full-screen note editor for a layer's own text. The toolbar sits at the top so it stays in
 * view above the keyboard; the text fills the rest.
 */
@Composable
private fun NoteEditor(layer: Layer.Notes, edit: (String?, (Layer.Notes) -> Layer.Notes) -> Unit, onDone: () -> Unit) {
    Column(Modifier.fillMaxSize().systemBarsPadding().imePadding().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Edit note", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            androidx.compose.material3.TextButton(onClick = onDone) { Text("Done") }
        }
        RichNoteEditor(
            doc = layer.doc, key = layer.id, baseSize = layer.size, baseFont = layer.font,
            update = { k, f -> edit(k) { it.copy(doc = f(it.doc)) } },
            modifier = Modifier.weight(1f),
        )
    }
}

/**
 * Rich text editing for a note: bold, italic, underline, strikethrough, color, size and font for
 * the selection (or the word the cursor is in), and headings, bullets, numbers and checklists
 * for lines. [update] applies a change to the latest note; [key] identifies the note.
 */
@Composable
fun RichNoteEditor(
    doc: NoteDoc, key: String, baseSize: Float, baseFont: FontRef?,
    update: (String?, (NoteDoc) -> NoteDoc) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "Write your note",
    plainField: Boolean = false,
) {
    var field by remember(key) { mutableStateOf(TextFieldValue(doc.text)) }
    // Texts this field sent lately. The note catches up a moment later, so only a text the field
    // never sent (undo, a tick from the home screen) is an outside change worth copying in.
    val sent = remember(key) { ArrayDeque(listOf(doc.text)) }
    LaunchedEffect(doc.text) {
        if (doc.text !in sent) {
            sent.addLast(doc.text)
            field = TextFieldValue(doc.text, TextRange(field.selection.start.coerceAtMost(doc.text.length), field.selection.end.coerceAtMost(doc.text.length)))
        }
    }
    val sel = field.selection
    val range: IntRange = if (!sel.collapsed) minOf(sel.start, sel.end) until maxOf(sel.start, sel.end) else wordAt(doc.text, sel.start)
    fun format(k: String, change: (NoteStyle) -> NoteStyle) = update(k) { it.format(range.first, range.last + 1, change) }
    fun has(test: (NoteStyle) -> Boolean) = !range.isEmpty() && doc.all(range.first, range.last + 1, test)
    val firstLine = doc.lineAt(minOf(sel.start, sel.end))
    val lastLine = doc.lineAt(maxOf(sel.start, sel.end))
    var colorsOpen by remember(key) { mutableStateOf(false) }

    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            @Composable
            fun styleButton(icon: ImageVector, label: String, on: Boolean, change: (NoteStyle, Boolean) -> NoteStyle) =
                FilledIconToggleButton(checked = on, onCheckedChange = { v -> format("nfmt-$label") { change(it, v) } }, enabled = !range.isEmpty(), modifier = Modifier.size(38.dp)) { Icon(icon, label) }
            @Composable
            fun kindButton(icon: ImageVector, label: String, k: LineKind) =
                FilledIconToggleButton(
                    checked = (firstLine..lastLine).all { doc.line(it).kind == k },
                    onCheckedChange = { update(null) { it.setKind(firstLine, lastLine, k) } },
                    modifier = Modifier.size(38.dp),
                ) { Icon(icon, label) }
            kindButton(Icons.Rounded.CheckBox, "Checklist", LineKind.Check)
            kindButton(Icons.AutoMirrored.Rounded.FormatListBulleted, "Bullets", LineKind.Bullet)
            kindButton(Icons.Rounded.FormatListNumbered, "Numbered list", LineKind.Number)
            kindButton(Icons.Rounded.Title, "Heading", LineKind.Heading)
            Spacer(Modifier.width(6.dp))
            styleButton(Icons.Rounded.FormatBold, "Bold", has { it.bold }) { s, v -> s.copy(bold = v) }
            styleButton(Icons.Rounded.FormatItalic, "Italic", has { it.italic }) { s, v -> s.copy(italic = v) }
            styleButton(Icons.Rounded.FormatUnderlined, "Underline", has { it.underline }) { s, v -> s.copy(underline = v) }
            FilledIconToggleButton(checked = colorsOpen, onCheckedChange = { colorsOpen = it }, modifier = Modifier.size(38.dp)) { Icon(Icons.Rounded.FormatColorText, "Text color") }
            styleButton(Icons.Rounded.FormatStrikethrough, "Strikethrough", has { it.strike }) { s, v -> s.copy(strike = v) }
            if (doc.line(firstLine).kind == LineKind.Check) {
                OutlinedButton(onClick = { update(null) { it.toggleChecked(firstLine) } }) {
                    Text(if (doc.line(firstLine).checked) "Untick" else "Tick")
                }
            }
        }
        // Text color: for the selection, or else the whole line the cursor is on.
        if (colorsOpen) {
            val target = if (!sel.collapsed) range else doc.lineStarts().let { s -> val a = s[firstLine]; val b = s.getOrNull(lastLine + 1)?.minus(1) ?: doc.text.length; a until b }
            fun paint(c: Argb?) { if (!target.isEmpty()) update("nfcolor") { it.format(target.first, target.last + 1) { st -> st.copy(color = c) } } }
            Row(verticalAlignment = Alignment.CenterVertically) {
                androidx.compose.foundation.layout.Box(Modifier.weight(1f)) { SwatchRow(null, { c -> paint(c.toArgb32()) }) }
                androidx.compose.material3.TextButton(onClick = { paint(null) }) { Text("Default") }
            }
            Text(
                if (!sel.collapsed) "Colors the selected text." else "Colors this line. Select words to color just those.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        // Size and font show once text is selected, keeping the toolbar short while typing.
        if (!range.isEmpty() && !sel.collapsed) {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("Small" to 0.8f, "Normal" to 1f, "Large" to 1.3f, "Huge" to 1.7f).forEach { (name, k) ->
                    val target = if (k == 1f) null else baseSize * k
                    FilterChip(selected = has { it.size == target }, onClick = { format("nfsize") { it.copy(size = target) } }, label = { Text(name) })
                }
                OutlinedButton(onClick = { format("nfclear") { NoteStyle.Plain } }) { Text("Clear") }
            }
            FontChips(null) { f -> format("nffont") { it.copy(font = if (f == baseFont) null else f) } }
        }
        Text(
            if (range.isEmpty()) "Select words, or put the cursor in one, to style them." else "Styling “${doc.text.substring(range.first, range.last + 1).take(30)}”",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        val onChange: (TextFieldValue) -> Unit = { v ->
            field = v
            sent.addLast(v.text)
            while (sent.size > 64) sent.removeFirst()
            if (v.text != doc.text) update("note-text") { it.edit(v.text) }
        }
        if (plainField) {
            androidx.compose.foundation.text.BasicTextField(
                value = field, onValueChange = onChange,
                visualTransformation = NoteStyles(doc, baseSize, MaterialTheme.colorScheme.primary),
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                cursorBrush = androidx.compose.ui.graphics.SolidColor(MaterialTheme.colorScheme.primary),
                modifier = Modifier.fillMaxWidth().weight(1f),
                decorationBox = { inner ->
                    androidx.compose.foundation.layout.Box {
                        if (field.text.isEmpty()) Text(placeholder, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        inner()
                    }
                },
            )
        } else {
            OutlinedTextField(
                value = field, onValueChange = onChange,
                visualTransformation = NoteStyles(doc, baseSize, MaterialTheme.colorScheme.primary),
                placeholder = { Text(placeholder) },
                modifier = Modifier.fillMaxWidth().weight(1f),
            )
        }
    }
}

/** The word around [offset], or an empty range when the cursor isn't in one. */
private fun wordAt(text: String, offset: Int): IntRange {
    if (text.isEmpty()) return IntRange.EMPTY
    var a = offset.coerceIn(0, text.length)
    var b = a
    while (a > 0 && text[a - 1].isLetterOrDigit()) a--
    while (b < text.length && text[b].isLetterOrDigit()) b++
    return if (a == b) IntRange.EMPTY else a until b
}

