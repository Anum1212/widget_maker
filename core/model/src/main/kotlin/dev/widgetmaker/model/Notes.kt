package dev.widgetmaker.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * How a stretch of note text looks. Null fields follow the notes layer (its font, size, color).
 * [size] is in design units.
 */
@Serializable
data class NoteStyle(
    val bold: Boolean = false,
    val italic: Boolean = false,
    val underline: Boolean = false,
    val strike: Boolean = false,
    val color: Argb? = null,
    val size: Float? = null,
    val font: FontRef? = null,
) {
    val isPlain: Boolean get() = this == Plain

    companion object {
        val Plain = NoteStyle()
    }
}

/** [style] covers the characters from [start] (inclusive) to [end] (exclusive). */
@Serializable
data class NoteRun(val start: Int, val end: Int, val style: NoteStyle)

/** What a line is: plain text, a heading, a bullet, a numbered item or a checklist item. */
@Serializable
enum class LineKind(val label: String) {
    @SerialName("text") Text("Text"),
    @SerialName("heading") Heading("Heading"),
    @SerialName("bullet") Bullet("Bullet"),
    @SerialName("number") Number("Numbered"),
    @SerialName("check") Check("Checklist"),
}

@Serializable
data class NoteLine(val kind: LineKind = LineKind.Text, val checked: Boolean = false)

/**
 * Rich note text. Lines are split by '\n' and [lines] has one entry per line. [runs] hold the
 * styled stretches (plain text has none) and never overlap.
 */
@Serializable
data class NoteDoc(
    val text: String = "",
    val runs: List<NoteRun> = emptyList(),
    val lines: List<NoteLine> = listOf(NoteLine()),
) {
    val lineCount: Int get() = text.count { it == '\n' } + 1

    fun line(i: Int): NoteLine = lines.getOrElse(i) { NoteLine() }

    /** Start offset of every line. */
    fun lineStarts(): List<Int> = buildList {
        add(0)
        text.forEachIndexed { i, c -> if (c == '\n') add(i + 1) }
    }

    /** The line holding [offset]. */
    fun lineAt(offset: Int): Int = text.take(offset.coerceIn(0, text.length)).count { it == '\n' }

    /** Each line's text, without the '\n'. */
    fun lineTexts(): List<String> = text.split('\n')

    /** The style of every character. */
    fun styles(): Array<NoteStyle> {
        val out = Array(text.length) { NoteStyle.Plain }
        for (r in runs) for (i in r.start.coerceAtLeast(0) until r.end.coerceAtMost(text.length)) out[i] = r.style
        return out
    }

    /** Runs that touch line [i], in that line's own offsets. */
    fun runsForLine(i: Int): List<NoteRun> {
        val starts = lineStarts()
        val s = starts.getOrElse(i) { return emptyList() }
        val e = starts.getOrNull(i + 1)?.minus(1) ?: text.length
        return runs.filter { it.end > s && it.start < e }.map { NoteRun((it.start - s).coerceAtLeast(0), (it.end - s).coerceAtMost(e - s), it.style) }
    }

    /**
     * The text after an edit. Styles and line kinds follow the text: typed characters take the
     * style of the character before them, and a new line continues the kind of the line it was
     * split from (a bullet makes another bullet, a ticked item an unticked one).
     */
    fun edit(newText: String): NoteDoc {
        if (newText == text) return this
        var prefix = 0
        val maxPrefix = minOf(text.length, newText.length)
        while (prefix < maxPrefix && text[prefix] == newText[prefix]) prefix++
        var suffix = 0
        while (suffix < text.length - prefix && suffix < newText.length - prefix && text[text.length - 1 - suffix] == newText[newText.length - 1 - suffix]) suffix++
        val removed = text.substring(prefix, text.length - suffix)
        val inserted = newText.substring(prefix, newText.length - suffix)

        val old = styles()
        val carry = when {
            prefix > 0 -> old[prefix - 1]
            text.length - suffix < text.length -> old[text.length - suffix]
            else -> NoteStyle.Plain
        }
        val styles = old.copyOfRange(0, prefix).toList() + List(inserted.length) { carry } + old.copyOfRange(text.length - suffix, text.length).toList()

        val line = lineAt(prefix)
        val gone = removed.count { it == '\n' }
        val added = inserted.count { it == '\n' }
        val kept = lines.take(lineCount).let { it + List(lineCount - it.size) { NoteLine() } }.toMutableList()
        repeat(gone) { if (line + 1 < kept.size) kept.removeAt(line + 1) }
        val from = kept.getOrElse(line) { NoteLine() }
        repeat(added) { kept.add(line + 1, NoteLine(from.kind.let { if (it == LineKind.Heading) LineKind.Text else it })) }
        return build(newText, styles, kept)
    }

    /** Changes the style of [start]..[end] with [change]. */
    fun format(start: Int, end: Int, change: (NoteStyle) -> NoteStyle): NoteDoc {
        val a = start.coerceIn(0, text.length)
        val b = end.coerceIn(a, text.length)
        if (a == b) return this
        val s = styles()
        for (i in a until b) s[i] = change(s[i])
        return build(text, s.toList(), lines)
    }

    /** True when every character in [start]..[end] passes [test]. */
    fun all(start: Int, end: Int, test: (NoteStyle) -> Boolean): Boolean {
        val a = start.coerceIn(0, text.length)
        val b = end.coerceIn(a, text.length)
        if (a == b) return false
        val s = styles()
        return (a until b).all { test(s[it]) }
    }

    /** Sets the kind of every line from [fromLine] to [toLine]. Picking the kind they already have turns them back to text. */
    fun setKind(fromLine: Int, toLine: Int, kind: LineKind): NoteDoc {
        val range = fromLine..toLine
        val allSame = range.all { line(it).kind == kind }
        val target = if (allSame) LineKind.Text else kind
        val next = List(lineCount) { i -> if (i in range) line(i).copy(kind = target, checked = line(i).checked && target == LineKind.Check) else line(i) }
        return copy(lines = next)
    }

    /** Ticks or unticks a checklist line. Other lines are left alone. */
    fun toggleChecked(i: Int): NoteDoc {
        if (line(i).kind != LineKind.Check) return this
        return copy(lines = List(lineCount) { j -> if (j == i) line(j).copy(checked = !line(j).checked) else line(j) })
    }

    companion object {
        /** Packs per-character [styles] back into runs. */
        fun build(text: String, styles: List<NoteStyle>, lines: List<NoteLine>): NoteDoc {
            val runs = mutableListOf<NoteRun>()
            var i = 0
            while (i < styles.size) {
                var j = i
                while (j < styles.size && styles[j] == styles[i]) j++
                if (!styles[i].isPlain) runs += NoteRun(i, j, styles[i])
                i = j
            }
            val count = text.count { it == '\n' } + 1
            return NoteDoc(text, runs, lines.take(count) + List((count - lines.size).coerceAtLeast(0)) { NoteLine() })
        }

        /** Lines of plain text, all of one [kind]. */
        fun of(kind: LineKind, vararg items: String) = NoteDoc(items.joinToString("\n"), lines = items.map { NoteLine(kind) })
    }
}

/** Finds the notes layer [id] anywhere in [layers] and changes it. */
fun List<Layer>.updateNotes(id: String, change: (Layer.Notes) -> Layer.Notes): List<Layer> = map { l ->
    when {
        l is Layer.Notes && l.id == id -> change(l)
        l is Layer.Group -> l.copy(children = l.children.updateNotes(id, change))
        else -> l
    }
}

/** Every notes layer, depth first. */
fun List<Layer>.allNotes(): List<Layer.Notes> = flatMap { l ->
    when (l) {
        is Layer.Notes -> listOf(l)
        is Layer.Group -> l.children.allNotes()
        else -> emptyList()
    }
}

/** Ready-made notes for the element library and the gallery. */
object NoteSamples {
    /** A heading and a few checklist items, one already ticked. */
    fun checklistDoc(title: String = "Today", vararg items: String = arrayOf("Water the plants", "Call the bank", "Buy oat milk", "Finish the report", "Book a haircut", "Back up the phone")): NoteDoc {
        val lines = listOf(NoteLine(LineKind.Heading)) + items.mapIndexed { i, _ -> NoteLine(LineKind.Check, checked = i == 0) }
        return NoteDoc((listOf(title) + items).joinToString("\n"), lines = lines)
    }

    /** A heading, bullets with bold and colored words, and a numbered list. */
    fun richDoc(accent: Argb = Argb.hex(0xFFFFB86B)): NoteDoc {
        val text = "Ideas\nTry the new ramen place\nCall Sam about the trip\nRead 20 pages tonight\nPlan\nPack light\nLeave by 8"
        val lines = listOf(
            NoteLine(LineKind.Heading), NoteLine(LineKind.Bullet), NoteLine(LineKind.Bullet), NoteLine(LineKind.Bullet),
            NoteLine(LineKind.Heading), NoteLine(LineKind.Number), NoteLine(LineKind.Number),
        )
        var doc = NoteDoc(text, lines = lines)
        fun style(word: String, change: (NoteStyle) -> NoteStyle) {
            val at = doc.text.indexOf(word)
            if (at >= 0) doc = doc.format(at, at + word.length, change)
        }
        style("ramen") { it.copy(bold = true) }
        style("Sam") { it.copy(color = accent, bold = true) }
        style("20 pages") { it.copy(underline = true) }
        style("light") { it.copy(italic = true) }
        return doc
    }

    fun notes(frame: dev.widgetmaker.model.geometry.Frame, doc: NoteDoc, color: Argb = Argb.White, accent: Argb = Argb.hex(0xFF9B6BFF), size: Float = 15f, font: FontRef = FontRef.BuiltIn()) =
        Layer.Notes(id = newId(), frame = frame, doc = doc, color = color, accent = accent, size = size, font = font)
}
