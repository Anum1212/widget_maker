package dev.widgetmaker.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class CountdownTest {
    private val now = LocalDateTime.of(2026, 12, 13, 12, 24, 30)
    private val ny = CountdownEvent("New Year", "2027-01-01T00:00")
    private fun v(f: CountdownField, e: CountdownEvent = ny) = Countdowns.value(now, DataRef.Countdown(e, f))
    private fun all(l: List<Layer>): List<Layer> = l.flatMap { if (it is Layer.Group) listOf(it) + all(it.children) else listOf(it) }

    @Test fun splitsIntoDaysHoursMinutes() {
        // 18 days, 11 hours, 35.5 minutes: the half minute rounds up.
        assertEquals("18", v(CountdownField.Days).text)
        assertEquals("11", v(CountdownField.Hours).text)
        assertEquals("36", v(CountdownField.Minutes).text)
        assertEquals("18d 11h 36m", v(CountdownField.Left).text)
        assertEquals(18.0 * 24 + 11, v(CountdownField.TotalHours).number!!, 0.0)
        assertEquals("Fri, 1 Jan", v(CountdownField.When).text)
        assertEquals("New Year", v(CountdownField.Name).text)
    }

    @Test fun stopsAtZero() {
        val past = CountdownEvent("Gone", "2026-12-01T09:00")
        assertEquals("0", v(CountdownField.Days, past).text)
        assertEquals("Now", v(CountdownField.Left, past).text)
        assertEquals("05", v(CountdownField.Hours, CountdownEvent("Soon", "2026-12-13T17:30")).text)
    }

    @Test fun refreshesEveryMinute() {
        val p = Templates.gallery.first { it.key == "co_blocks" }.build()
        assertEquals(RefreshNeed.Minute, DataUsage.need(p))
    }

    @Test fun movingTheEventMovesEverything() {
        val p = Templates.gallery.first { it.key == "co_rings" }.build()
        val from = Countdowns.events(p).single()
        val bday = CountdownEvent("Birthday", "2027-03-14T09:00")
        val moved = Countdowns.move(p, from, bday, now)
        assertEquals(listOf(bday), Countdowns.events(moved))
        val days = all(moved.layers).filterIsInstance<Layer.Progress>().first { (it.source as DataRef.Countdown).field == CountdownField.Days }
        assertEquals(91f, days.max) // 90 days and 20-odd hours, rounded up
    }

    @Test fun gaugeCanCountDown() {
        val t = Gauge.countdown(ny, CountdownField.Hours, now)
        val p = Gauge.retarget(Templates.gallery.first { it.key == "ga_circle_plain" }.build(), GaugeSource.Battery.target, t)
        val layers = all(p.layers)
        val g = layers.filterIsInstance<Layer.Progress>().single()
        assertEquals(DataRef.Countdown(ny, CountdownField.Hours), g.source)
        assertEquals(24f, g.max)
        val texts = layers.filterIsInstance<Layer.Text>().flatMap { it.content }
        assertTrue(texts.contains(TextSegment.Plain("h")))
        assertTrue(texts.contains(TextSegment.Chip(DataRef.Countdown(ny, CountdownField.Name))))
        assertEquals("hourglass", layers.filterIsInstance<Layer.Icon>().single().icon)
    }
}
