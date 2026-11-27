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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.Alignment
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.FormatBold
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
private fun FontChips(selected: FontRef?, onPick: (FontRef) -> Unit) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        items(bundledFonts.size) { i ->
            val (name, ref) = bundledFonts[i]
            FilterChip(selected = selected == ref, onClick = { onPick(ref) }, label = { Text(name) })
        }
    }
}

/** Shows the note's styles in the text field. Offsets don't change, so the mapping is the identity. */
private class NoteStyles(private val doc: NoteDoc, private val baseSize: Float) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val styled = AnnotatedString.Builder(text.text).apply {
            if (doc.text == text.text) {
                for (r in doc.runs) {
                    val s = r.style
                    addStyle(
                        SpanStyle(
                            fontWeight = if (s.bold) FontWeight.Bold else null,
                            fontStyle = if (s.italic) FontStyle.Italic else null,
                            textDecoration = listOfNotNull(TextDecoration.Underline.takeIf { s.underline }, TextDecoration.LineThrough.takeIf { s.strike })
                                .takeIf { it.isNotEmpty() }?.let { TextDecoration.combine(it) },
                            color = s.color?.let { Color(it.value) } ?: Color.Unspecified,
                            fontSize = s.size?.let { (it / baseSize).em } ?: androidx.compose.ui.unit.TextUnit.Unspecified,
                        ),
                        r.start.coerceIn(0, text.length), r.end.coerceIn(0, text.length),
                    )
                }
                // Headings show bold in the field too.
                val starts = doc.lineStarts()
                doc.lineTexts().forEachIndexed { i, t ->
                    if (doc.line(i).kind == LineKind.Heading && t.isNotEmpty()) addStyle(SpanStyle(fontWeight = FontWeight.Bold, fontSize = 1.2.em), starts[i], starts[i] + t.length)
                }
            }
        }.toAnnotatedString()
        return TransformedText(styled, OffsetMapping.Identity)
    }
}

/** The Write tab: what the note says, and a button to open the full-screen editor. */
@Composable
private fun NoteWriter(layer: Layer.Notes, edit: (String?, (Layer.Notes) -> Layer.Notes) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            "${layer.doc.lineCount} lines. On the home screen the note scrolls, and tapping a checklist item ticks it.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        androidx.compose.material3.Button(onClick = { open = true }, modifier = Modifier.fillMaxWidth()) { Text("Edit note") }
    }
    if (open) {
        androidx.compose.ui.window.Dialog(
            onDismissRequest = { open = false },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
        ) {
            androidx.compose.material3.Surface(Modifier.fillMaxSize()) {
                NoteEditor(layer, edit, onDone = { open = false })
            }
        }
    }
}

/**
 * Full-screen note editor. The toolbar sits at the top so it stays in view above the keyboard;
 * the text fills the rest. Styles apply to the selection, or to the word the cursor is in.
 */
@Composable
private fun NoteEditor(layer: Layer.Notes, edit: (String?, (Layer.Notes) -> Layer.Notes) -> Unit, onDone: () -> Unit) {
    val doc = layer.doc
    var field by remember(layer.id) { mutableStateOf(TextFieldValue(doc.text)) }
    // Texts this field sent lately. The note catches up a moment later, so only a text the field
    // never sent (undo, a tick from the home screen) is an outside change worth copying in.
    val sent = remember(layer.id) { ArrayDeque(listOf(doc.text)) }
    // Undo and other outside changes replace the text; keep the cursor where it can be.
    LaunchedEffect(doc.text) {
        if (doc.text !in sent) {
            sent.addLast(doc.text)
            field = TextFieldValue(doc.text, TextRange(field.selection.start.coerceAtMost(doc.text.length), field.selection.end.coerceAtMost(doc.text.length)))
        }
    }
    val sel = field.selection
    val range: IntRange = if (!sel.collapsed) minOf(sel.start, sel.end) until maxOf(sel.start, sel.end) else wordAt(doc.text, sel.start)
    fun format(key: String, change: (NoteStyle) -> NoteStyle) = edit(key) { it.copy(doc = it.doc.format(range.first, range.last + 1, change)) }
    fun has(test: (NoteStyle) -> Boolean) = !range.isEmpty() && doc.all(range.first, range.last + 1, test)
    val firstLine = doc.lineAt(minOf(sel.start, sel.end))
    val lastLine = doc.lineAt(maxOf(sel.start, sel.end))

    Column(
        Modifier.fillMaxSize().systemBarsPadding().imePadding().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Edit note", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            androidx.compose.material3.TextButton(onClick = onDone) { Text("Done") }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            @Composable
            fun styleButton(icon: ImageVector, label: String, on: Boolean, change: (NoteStyle, Boolean) -> NoteStyle) =
                FilledIconToggleButton(checked = on, onCheckedChange = { v -> format("nfmt-$label") { change(it, v) } }, enabled = !range.isEmpty()) { Icon(icon, label) }
            @Composable
            fun kindButton(icon: ImageVector, label: String, k: LineKind) =
                FilledIconToggleButton(
                    checked = (firstLine..lastLine).all { doc.line(it).kind == k },
                    onCheckedChange = { edit(null) { it.copy(doc = it.doc.setKind(firstLine, lastLine, k)) } },
                ) { Icon(icon, label) }
            styleButton(Icons.Rounded.FormatBold, "Bold", has { it.bold }) { s, v -> s.copy(bold = v) }
            styleButton(Icons.Rounded.FormatItalic, "Italic", has { it.italic }) { s, v -> s.copy(italic = v) }
            styleButton(Icons.Rounded.FormatUnderlined, "Underline", has { it.underline }) { s, v -> s.copy(underline = v) }
            styleButton(Icons.Rounded.FormatStrikethrough, "Strikethrough", has { it.strike }) { s, v -> s.copy(strike = v) }
            Spacer(Modifier.width(8.dp))
            kindButton(Icons.Rounded.Title, "Heading", LineKind.Heading)
            kindButton(Icons.AutoMirrored.Rounded.FormatListBulleted, "Bullets", LineKind.Bullet)
            kindButton(Icons.Rounded.FormatListNumbered, "Numbered list", LineKind.Number)
            kindButton(Icons.Rounded.CheckBox, "Checklist", LineKind.Check)
            if (doc.line(firstLine).kind == LineKind.Check) {
                OutlinedButton(onClick = { edit(null) { it.copy(doc = it.doc.toggleChecked(firstLine)) } }) {
                    Text(if (doc.line(firstLine).checked) "Untick" else "Tick")
                }
            }
        }
        SwatchRow(null, { c -> if (!range.isEmpty()) format("nfcolor") { it.copy(color = c.toArgb32()) } })
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("Small" to 0.8f, "Normal" to 1f, "Large" to 1.3f, "Huge" to 1.7f).forEach { (name, k) ->
                val target = if (k == 1f) null else layer.size * k
                FilterChip(selected = has { it.size == target }, enabled = !range.isEmpty(), onClick = { format("nfsize") { it.copy(size = target) } }, label = { Text(name) })
            }
            OutlinedButton(onClick = { format("nfclear") { NoteStyle.Plain } }, enabled = !range.isEmpty()) { Text("Clear") }
        }
        FontChips(null) { f -> if (!range.isEmpty()) format("nffont") { it.copy(font = if (f == layer.font) null else f) } }
        Text(
            if (range.isEmpty()) "Select words, or put the cursor in one, to style them." else "Styling “${doc.text.substring(range.first, range.last + 1).take(30)}”",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
            value = field,
            onValueChange = { v ->
                field = v
                sent.addLast(v.text)
                while (sent.size > 64) sent.removeFirst()
                if (v.text != doc.text) edit("note-text") { it.copy(doc = it.doc.edit(v.text)) }
            },
            visualTransformation = NoteStyles(doc, layer.size),
            placeholder = { Text("Write your note") },
            modifier = Modifier.fillMaxWidth().weight(1f),
        )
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

