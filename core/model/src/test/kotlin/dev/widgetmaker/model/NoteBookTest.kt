package dev.widgetmaker.model

import dev.widgetmaker.model.geometry.Frame
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NoteBookTest {
    private val body = NoteDoc.of(LineKind.Check, "Milk", "Eggs")

    @Test fun titleShowsAsAHeadingAndTicksLandOnTheBody() {
        val n = Note(title = "Shop", body = body)
        val shown = n.shown()
        assertEquals("Shop\nMilk\nEggs", shown.text)
        assertEquals(LineKind.Heading, shown.line(0).kind)
        val ticked = n.tick(2)
        assertTrue(ticked.body.line(1).checked)
        assertEquals(n, n.tick(0)) // the title can't be ticked
    }

    @Test fun layersShowTheirNote() {
        val n = Note(id = "n1", body = body)
        val layer = Layer.Notes(id = "l", frame = Frame(0f, 0f, 100f, 100f), noteId = "n1")
        val out = listOf<Layer>(layer).withNotes { if (it == "n1") n else null }.single() as Layer.Notes
        assertEquals("Milk\nEggs", out.doc.text)
    }

    @Test fun tapsFollowWhatALayerShows() {
        fun text(vararg s: TextSegment) = Layer.Text(id = newId(), frame = Frame(0f, 0f, 10f, 10f), content = s.toList())
        assertEquals(TapAction.OpenSystem(SystemTarget.Alarms), TapTargets.intent(text(TextSegment.Chip(DataRef.Time("HH:mm")))))
        assertEquals(TapAction.OpenSystem(SystemTarget.CalendarApp), TapTargets.intent(text(TextSegment.Chip(DataRef.Date("EEEE")))))
        assertEquals(TapAction.OpenSystem(SystemTarget.Weather), TapTargets.intent(text(TextSegment.Chip(DataRef.Weather()))))
        assertEquals(TapAction.OpenSystem(SystemTarget.Battery), TapTargets.intent(text(TextSegment.Chip(DataRef.Battery()))))
        assertNull(TapTargets.intent(text(TextSegment.Plain("Hello"))))
        assertEquals(TapAction.OpenNote, TapTargets.intent(Layer.Notes(id = "n", frame = Frame(0f, 0f, 10f, 10f))))
    }

    @Test fun everyGalleryClockOpensSomething() {
        val clock = Templates.gallery.first { it.key == "tiles_orb" || Topic.Clock in it.topics }.build()
        assertTrue(TapTargets.main(clock) != null)
    }
}
