package dev.widgetmaker.model

import dev.widgetmaker.model.ScreenUse.Event
import dev.widgetmaker.model.ScreenUse.Kind.Off
import dev.widgetmaker.model.ScreenUse.Kind.Open
import dev.widgetmaker.model.ScreenUse.Kind.Pause
import dev.widgetmaker.model.ScreenUse.Kind.Stop
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenUseTest {
    private fun total(until: Long, vararg e: Event) = ScreenUse.byApp(ScreenUse.spans(e.toList(), until), 0, until)

    @Test fun movingBetweenScreensOfOneAppCountsOnce() = assertEquals(
        mapOf("a" to 90L),
        total(200, Event(10, Open, "a", "list"), Event(50, Pause, "a", "list"), Event(50, Open, "a", "page"), Event(51, Stop, "a", "list"), Event(100, Pause, "a", "page"), Event(101, Stop, "a", "page")),
    )

    @Test fun aLateStopDoesNotCloseTheSameScreenOpenedAgain() = assertEquals(
        mapOf("a" to 89L),
        total(200, Event(10, Open, "a", "page"), Event(50, Pause, "a", "page"), Event(51, Open, "a", "page"), Event(52, Stop, "a", "page"), Event(100, Pause, "a", "page")),
    )

    @Test fun aCrashOrTheScreenGoingOffEndsIt() {
        assertEquals("stopped with no pause", mapOf("a" to 40L), total(200, Event(10, Open, "a", "x"), Event(50, Stop, "a", "x")))
        assertEquals("display off", mapOf("a" to 40L), total(200, Event(10, Open, "a", "x"), Event(50, Off), Event(60, Pause, "a", "x")))
        assertEquals("still open", mapOf("a" to 190L), total(200, Event(10, Open, "a", "x")))
    }

    @Test fun anAppOpenOverMidnightIsSplitBetweenTheDays() {
        val spans = ScreenUse.spans(listOf(Event(80, Open, "a", "x"), Event(130, Pause, "a", "x")), 200)
        assertEquals(mapOf("a" to 20L), ScreenUse.byApp(spans, 0, 100))
        assertEquals(mapOf("a" to 30L), ScreenUse.byApp(spans, 100, 200))
    }

    @Test fun comparesInWords() = assertEquals(
        listOf("32m less than yesterday", "1h 5m more than yesterday", "Same as yesterday"),
        listOf(ScreenUse.change(100, 132), ScreenUse.change(165, 100), ScreenUse.change(9, 9)),
    )

    @Test fun barsFillToTheLongestDay() {
        assertEquals(listOf(50.0, 0.0, 100.0), ScreenUse.bars(listOf(60, null, 120)))
        assertEquals(listOf(0.0, 0.0), ScreenUse.bars(listOf(null, 0)))
    }

    @Test fun everyWidgetStaysInsideAndOpensScreenTime() {
        val designs = Templates.gallery.filter { it.pack == "Screen time" }
        assertEquals(8, designs.size)
        for (t in designs) for (ratio in listOf(null, 0.5f, 1f, 1.8f, 2.2f, 5f)) {
            val p = t.build().let { if (ratio == null) it else WidgetSize.stretchTo(it, ratio) }
            assertEquals(t.title, RefreshNeed.Hour, DataUsage.need(p))
            assertTrue(t.title, p.layers.all { it.tapAction == TapAction.OpenSystem(SystemTarget.ScreenTime) })
            p.layers.forEach { l ->
                assertTrue("${t.title} at $ratio: ${l.name} leaves the widget", l.frame.x >= -1f && l.frame.y >= -1f && l.frame.x + l.frame.width <= p.width + 1f && l.frame.y + l.frame.height <= p.height + 1f)
                if (l is Layer.Progress && l.style is ProgressStyle.Ring) assertEquals("${t.title} at $ratio", l.frame.width, l.frame.height, 0.5f)
            }
            // Bars and rings drawn on top of each other must stay exactly on top of each other.
            val parts = p.layers.filter { it.name.endsWith(" part") || it.name.endsWith(" arc") }.map { it.frame }
            assertTrue("${t.title} at $ratio: $parts", parts.toSet().size <= 1)
            val lefts = p.layers.filter { it is Layer.Text && it.style.align == Alignment9.CenterStart }.map { it.frame.x }
            if (t.gridColumns != 3 && lefts.isNotEmpty()) assertTrue("${t.title} at $ratio: $lefts", lefts.max() - lefts.min() < 2f)
        }
    }
}
