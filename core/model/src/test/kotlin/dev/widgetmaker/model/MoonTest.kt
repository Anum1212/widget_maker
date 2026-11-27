package dev.widgetmaker.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneOffset

class MoonTest {
    private val utc = ZoneOffset.UTC

    @Test fun knownFullAndNewMoons() {
        // Full moon 25 Jan 2024 17:54 UTC; new moon 11 Jan 2024 11:57 UTC.
        assertEquals("Full moon", MoonCalc.value(LocalDateTime.of(2024, 1, 25, 18, 0), utc, SunField.MoonPhase).text)
        assertEquals("New moon", MoonCalc.value(LocalDateTime.of(2024, 1, 11, 12, 0), utc, SunField.MoonPhase).text)
        val full = MoonCalc.value(LocalDateTime.of(2024, 1, 25, 18, 0), utc, SunField.MoonLight).number!!
        assertTrue("lit $full", full > 98)
    }

    @Test fun firstQuarterIsHalfLit() {
        // First quarter 18 Jan 2024 03:52 UTC.
        assertEquals("First quarter", MoonCalc.value(LocalDateTime.of(2024, 1, 18, 4, 0), utc, SunField.MoonPhase).text)
        assertEquals(50.0, MoonCalc.value(LocalDateTime.of(2024, 1, 18, 4, 0), utc, SunField.MoonLight).number!!, 5.0)
    }

    @Test fun everyPhaseHasAPicture() {
        assertEquals(8, ArtIcons.moonPhases.size)
        ArtIcons.moonPhases.forEach { assertTrue(isKnownIcon(it.key)) }
    }

    @Test fun numericDatesCarryNumbers() {
        val v = DataFormat.date(LocalDateTime.of(2026, 3, 1, 9, 0), DataRef.Date("D"))
        assertEquals(60.0, v.number!!, 0.0)
    }
}
