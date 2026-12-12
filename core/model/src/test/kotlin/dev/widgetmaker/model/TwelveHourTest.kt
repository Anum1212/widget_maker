package dev.widgetmaker.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TwelveHourTest {
    @Test
    fun patterns() {
        assertEquals("hh:mm", TwelveHour.pattern("HH:mm"))
        assertEquals("h:mm", TwelveHour.pattern("H:mm"))
        assertEquals("hhmm", TwelveHour.pattern("HHmm"))
        assertEquals("'H' h", TwelveHour.pattern("'H' H"))
        assertEquals("words:h", TwelveHour.pattern("words:h"))
    }

    @Test
    fun everyTwentyFourHourClockHasATwin() {
        val byKey = Templates.gallery.associateBy { it.key }
        val clocks = Templates.gallery.filter { !it.key.endsWith("_12h") && TwelveHour.shows24(it.build()) }
        assertEquals("Update TwelveHour.keys", clocks.map { it.key }.toSet(), TwelveHour.keys)
        for (t in clocks) {
            val twin = byKey["${t.key}_12h"]
            assertNotNull(t.key, twin)
            assertFalse(twin!!.title, TwelveHour.shows24(twin.build()))
            assertEquals(t.pack, twin.pack)
        }
        val titles = Templates.gallery.groupingBy { it.title }.eachCount()
        for (t in clocks) assertEquals(t.title, 1, titles["${t.title} (12-hour)"])
    }
}
