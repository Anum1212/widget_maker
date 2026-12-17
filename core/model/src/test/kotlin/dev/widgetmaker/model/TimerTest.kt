package dev.widgetmaker.model

import dev.widgetmaker.model.serialization.WidgetJson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TimerTest {
    private fun v(t: TimerRun, f: TimerField, now: Long) = Timers.resolve(t, f, now)

    @Test fun timeIsCappedAtADay() {
        assertEquals(TimerRun.MAX_SEC, TimerRun().set(1_000_000).setSec)
        assertEquals(0, TimerRun().set(-5).setSec)
    }

    @Test fun startPauseResumeKeepTime() {
        val t = TimerRun().set(900).start(0L)
        assertEquals("15:00", v(t, TimerField.Left, 0L).text)
        assertEquals("14:59", v(t, TimerField.Left, 1_000L).text)
        // Pressing Start again changes nothing.
        assertEquals(t, t.start(5_000L))
        val paused = t.toggle(60_000L)
        assertFalse(paused.running)
        assertEquals("14:00", v(paused, TimerField.Left, 999_999L).text)
        val resumed = paused.toggle(100_000L)
        assertEquals("13:59", v(resumed, TimerField.Left, 101_000L).text)
    }

    @Test fun finishesThenStartsOver() {
        val t = TimerRun().set(10).start(0L)
        assertTrue(t.done(10_000L))
        assertEquals("Done", v(t, TimerField.Status, 10_000L).text)
        assertEquals("00:00", v(t, TimerField.Left, 20_000L).text)
        val again = t.toggle(30_000L)
        assertEquals("00:10", v(again, TimerField.Left, 30_000L).text)
    }

    @Test fun anUnsetTimerCannotStart() {
        assertFalse(TimerRun().start(0L).running)
        assertEquals("00:00", v(TimerRun(), TimerField.Left, 0L).text)
    }

    @Test fun hourglassTurnsEveryFiveMinutes() {
        // 12 minutes: two full glasses of 300 grains, then 120.
        val t = TimerRun().set(720).start(0L)
        assertEquals(Timers.Glass(0, 3, 300, 0, 1f), Timers.glass(t, 0L))
        assertEquals(Timers.Glass(0, 3, 300, 299, 1f), Timers.glass(t, 299_500L))
        val turning = Timers.glass(t, 300_450L)
        assertEquals(1, turning.index)
        assertTrue(turning.flip in 0.4f..0.6f)
        assertEquals(1f, Timers.glass(t, 301_000L).flip)
        assertEquals(120, Timers.glass(t, 600_000L + 2_000L).sand)
        assertEquals("1 more turn", v(t, TimerField.Turns, 400_000L).text)
        assertEquals("", v(t, TimerField.Turns, 650_000L).text)
        // Done: the last glass has all run through.
        assertEquals(Timers.Glass(2, 3, 120, 120, 1f), Timers.glass(t, 800_000L))
    }

    @Test fun placedTimersStartAtZero() {
        for (tpl in TimerSet.templates) {
            val p = TimerSet.fresh(tpl.build())
            assertEquals(tpl.key, TimerRun(), p.timer)
            assertEquals(p, WidgetJson.decode(WidgetJson.encode(p)))
        }
    }
}
