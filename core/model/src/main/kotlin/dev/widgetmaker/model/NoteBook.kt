package dev.widgetmaker.model

import kotlinx.serialization.Serializable

/**
 * A note in the app's own notebook. Notes live apart from widget designs, so one note can be
 * written once and shown on any Notes widget (see [Layer.Notes.noteId]).
 */
@Serializable
data class Note(
    val id: String = newId(),
    val title: String = "",
    val body: NoteDoc = NoteDoc(),
    val updatedAt: Long = 0L,
) {
    val isEmpty: Boolean get() = title.isBlank() && body.text.isBlank()

    /** What a widget shows: the title as a heading line, then the body. */
    fun shown(): NoteDoc {
        if (title.isBlank()) return body
        val shift = title.length + 1
        return NoteDoc(
            text = title + "\n" + body.text,
            runs = body.runs.map { NoteRun(it.start + shift, it.end + shift, it.style) },
            lines = listOf(NoteLine(LineKind.Heading)) + List(body.lineCount) { body.line(it) },
        )
    }

    /** Ticks line [shownLine] of [shown], as tapped on the home screen. */
    fun tick(shownLine: Int): Note {
        val i = if (title.isBlank()) shownLine else shownLine - 1
        return if (i < 0) this else copy(body = body.toggleChecked(i))
    }

    /** A short plain-text preview for lists. */
    fun preview(maxLines: Int = 4): String = body.lineTexts().filter { it.isNotBlank() }.take(maxLines).joinToString("\n")
}

/** Notes layers that show a notebook note get its current text; the rest keep their own. */
fun List<Layer>.withNotes(lookup: (String) -> Note?): List<Layer> = map { l ->
    when (l) {
        is Layer.Notes -> l.noteId?.let(lookup)?.let { l.copy(doc = it.shown()) } ?: l
        is Layer.Group -> l.copy(children = l.children.withNotes(lookup))
        else -> l
    }
}
