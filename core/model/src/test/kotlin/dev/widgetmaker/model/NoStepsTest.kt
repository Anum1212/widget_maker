package dev.widgetmaker.model

import dev.widgetmaker.model.geometry.Frame
import org.junit.Test
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame

class NoStepsTest {
    private fun text(vararg segs: TextSegment) = Layer.Text(id = newId(), frame = Frame(0f, 0f, 10f, 10f), content = segs.toList())
    private val steps = TextSegment.Chip(DataRef.Steps)

    @Test fun stepsBecomeDaylight() {
        val p = WidgetProject(
            id = "p",
            layers = listOf(
                text(steps, TextSegment.Plain(" steps")),
                text(steps),
                text(TextSegment.Plain("Steps today")),
                Layer.Group(
                    id = newId(), frame = Frame(0f, 0f, 10f, 10f),
                    children = listOf(Layer.Progress(id = newId(), frame = Frame(0f, 0f, 10f, 2f), source = DataRef.Steps, max = 10000f)),
                ),
            ),
        )
        val fixed = NoSteps.fix(p)
        assertFalse(NoSteps.shows(fixed.layers))
        val (withWord, bare, label) = fixed.layers.take(3).map { (it as Layer.Text).content }
        assertEquals(listOf(TextSegment.Plain("Sunset "), TextSegment.Chip(DataRef.Sun(SunField.Sunset))), withWord)
        assertEquals(listOf(TextSegment.Chip(DataRef.Sun(SunField.DaylightLeft))), bare)
        assertEquals(listOf(TextSegment.Plain("Daylight")), label)
        val bar = (fixed.layers[3] as Layer.Group).children.single() as Layer.Progress
        assertEquals(DataRef.Sun(SunField.DayProgress), bar.source)
        assertEquals(100f, bar.max)
    }

    @Test fun designsWithoutStepsAreLeftAlone() {
        val p = WidgetProject(id = "p", layers = listOf(text(TextSegment.Plain("Steps"))))
        assertSame(p, NoSteps.fix(p))
    }

    @Test fun noReadyMadeDesignShowsSteps() {
        Templates.gallery.forEach { assertFalse(it.title, NoSteps.shows(it.build().layers)) }
    }
}
