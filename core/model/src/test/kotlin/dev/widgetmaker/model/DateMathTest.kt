package dev.widgetmaker.model

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime

class DateMathTest {
    private val t = LocalDateTime.of(2026, 12, 12, 23, 30) // a Saturday

    @Test fun shiftsMoveTheTime() {
        assertEquals("Sunday", DataFormat.dateTime(t, "shift:+1d:EEEE"))
        assertEquals("Friday", DataFormat.dateTime(t, "shift:-1d:EEEE"))
        assertEquals("01", DataFormat.dateTime(t, "shift:+2h:HH"))
        assertEquals("45", DataFormat.dateTime(t, "shift:+15m:mm"))
        assertEquals("January", DataFormat.dateTime(t, "shift:1M:MMMM"))
        assertEquals("2025", DataFormat.dateTime(t, "shift:-1y:yyyy"))
    }

    @Test fun shiftsSplitAndRebuild() {
        assertEquals("+2h" to "HH", DataFormat.splitShift("shift:+2h:HH"))
        assertEquals("" to "HH", DataFormat.splitShift("HH"))
        assertEquals("shift:-3d:EEE", DataFormat.withShift("EEE", -3, 'd'))
        assertEquals("EEE", DataFormat.withShift("shift:+1d:EEE", 0, 'd'))
        assertEquals(ClockPart.Hour, ClockParts.partOf(DataRef.Time("shift:+1h:HH")))
    }

    @Test fun customFormatsWork() {
        assertEquals("12/12/26", DataFormat.dateTime(t, "dd/MM/yy"))
        assertEquals("12.12.2026", DataFormat.dateTime(t, "d.M.yyyy"))
        assertEquals("20261212", DataFormat.dateTime(t, "yyyyMMdd"))
        assertEquals("23:30", DataFormat.dateTime(t, "HH:mm"))
    }

    @Test fun suffixPartOfDayAndPercent() {
        assertEquals("th", DataFormat.dateTime(t, "ord:s"))
        assertEquals("97", DataFormat.dateTime(t, "daypct"))
        assertEquals("night", DataFormat.dateTime(t, "lower:daypart"))
    }

    @Test fun forecastDayMovesTheWholeIcon() {
        val art = weatherArt(IconStyle.Flat, 0)
        assertEquals(0, Forecast.dayOf(art))
        assertEquals(2, Forecast.dayOf(Forecast.setDay(art, 2)))
    }
}
