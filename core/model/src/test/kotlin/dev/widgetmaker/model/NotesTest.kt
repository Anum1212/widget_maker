package dev.widgetmaker.model

import dev.widgetmaker.model.geometry.Frame
import dev.widgetmaker.model.serialization.WidgetJson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NotesTest {
    @Test fun typingAfterBoldStaysBold() {
        val doc = NoteDoc("Hello world").format(0, 5) { it.copy(bold = true) }
        val typed = doc.edit("Hello! world")
        assertTrue(typed.all(0, 6) { it.bold })
        assertFalse(typed.all(6, 12) { it.bold })
    }

    @Test fun deletingTextMovesStylesBack() {
        val doc = NoteDoc("abc def").format(4, 7) { it.copy(italic = true) }
        val cut = doc.edit("def")
        assertEquals(listOf(NoteRun(0, 3, NoteStyle(italic = true))), cut.runs)
    }

    @Test fun newLineContinuesTheList() {
        val doc = NoteDoc.of(LineKind.Bullet, "milk", "eggs")
        val more = doc.edit("milk\neggs\nbread")
        assertEquals(3, more.lineCount)
        assertEquals(LineKind.Bullet, more.line(2).kind)
    }

    @Test fun splittingATickedItemMakesAnUntickedOne() {
        val doc = NoteSamples.checklistDoc("List", "one", "two") // "one" starts ticked
        assertTrue(doc.line(1).checked)
        val split = doc.edit("List\none\nnew\ntwo")
        assertEquals(LineKind.Check, split.line(2).kind)
        assertFalse(split.line(2).checked)
        assertEquals(4, split.lines.size)
    }

    @Test fun joiningLinesDropsTheLaterLine() {
        val doc = NoteDoc("a\nb\nc", lines = listOf(NoteLine(LineKind.Heading), NoteLine(LineKind.Check), NoteLine(LineKind.Bullet)))
        val joined = doc.edit("ab\nc")
        assertEquals(listOf(LineKind.Heading, LineKind.Bullet), joined.lines.map { it.kind })
    }

    @Test fun kindsToggleAndOnlyChecklistItemsTick() {
        val doc = NoteDoc.of(LineKind.Text, "a", "b")
        val checks = doc.setKind(0, 1, LineKind.Check)
        assertTrue(checks.lines.all { it.kind == LineKind.Check })
        assertTrue(checks.toggleChecked(1).line(1).checked)
        assertEquals(LineKind.Text, checks.setKind(0, 1, LineKind.Check).line(0).kind)
        assertEquals(doc, doc.toggleChecked(0))
    }

    @Test fun formattingSplitsAndMergesRuns() {
        val doc = NoteDoc("abcdef").format(0, 6) { it.copy(color = Argb.White) }.format(2, 4) { it.copy(underline = true) }
        assertEquals(3, doc.runs.size)
        val cleared = doc.format(0, 6) { NoteStyle.Plain }
        assertTrue(cleared.runs.isEmpty())
    }

    @Test fun runsForLineUseLineOffsets() {
        val doc = NoteDoc("ab\ncdef").format(4, 6) { it.copy(bold = true) }
        assertEquals(listOf(NoteRun(1, 3, NoteStyle(bold = true))), doc.runsForLine(1))
    }

    @Test fun notesLayerRoundTripsAndTicksInsideGroups() {
        val notes = NoteSamples.notes(Frame(0f, 0f, 200f, 120f), NoteSamples.richDoc())
        val p = WidgetProject(id = "p", layers = listOf(Layer.Group(id = "g", frame = Frame(0f, 0f, 200f, 120f), children = listOf(notes))))
        assertEquals(p, WidgetJson.decode(WidgetJson.encode(p)))
        val check = NoteSamples.notes(Frame(0f, 0f, 200f, 120f), NoteSamples.checklistDoc())
        val ticked = listOf<Layer>(check).updateNotes(check.id) { it.copy(doc = it.doc.toggleChecked(2)) }
        assertTrue(ticked.allNotes().single().doc.line(2).checked)
    }
}
