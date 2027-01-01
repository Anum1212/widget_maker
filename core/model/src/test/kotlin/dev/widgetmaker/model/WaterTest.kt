package dev.widgetmaker.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class WaterTest {
    private fun at(h: Int, m: Int = 0, day: Int = 10) = LocalDateTime.of(2026, 6, day, h, m)
    private val goal = WaterPlan(on = true, mode = WaterMode.Goal)
    private val every = WaterPlan(on = true, mode = WaterMode.Interval, everyMin = 90)

    @Test fun goalStaysWithinTheWhoRange() {
        assertFalse(Water.goalOk(1999)); assertTrue(Water.goalOk(2000)); assertTrue(Water.goalOk(4500)); assertFalse(Water.goalOk(4501))
        assertEquals(2500, Water.parseLitres("2,5")); assertEquals(2250, Water.parseLitres("2.25")); assertNull(Water.parseLitres("."))
    }

    @Test fun litresReadPlainly() {
        assertEquals(listOf("0 L", "0.25 L", "1.5 L", "2 L", "0.33 L"), listOf(0, 250, 1500, 2000, 330).map(Water::litres))
        assertEquals(listOf("45 min", "1 h", "1 h 30 min"), listOf(45, 60, 90).map(Water::span))
    }

    @Test fun cupsReachTheGoalOnlyWhenItIsMet() {
        assertEquals(5 to 8, Water.cups(1250, 2000, 250))
        assertEquals(0 to 8, Water.cups(0, 2000, 250))
        assertEquals("the goal rounds up", 6 to 7, Water.cups(1980, 2000, 330))
        assertEquals("nearly there isn't there", 7 to 8, Water.cups(1950, 2000, 250))
        assertEquals("past the goal keeps counting", 10 to 8, Water.cups(2500, 2000, 250))
    }

    @Test fun offMeansNoReminder() = assertNull(Water.next(goal.copy(on = false), 0, null, at(12)))

    @Test fun intervalRunsFromTheLastDrinkOrReminder() {
        assertEquals(at(13, 30), Water.next(every, 500, at(12), at(12, 5)))
        assertEquals("nothing after the last hour", at(8, 0, 11), Water.next(every, 500, at(21), at(21, 5)))
        assertEquals("the last hour itself still counts", at(22), Water.next(every, 500, at(20, 30), at(20, 31)))
    }

    @Test fun goalSpreadsWhatIsLeftOverTheRestOfTheDay() {
        assertEquals("8 glasses over 14 hours", at(9, 45), Water.next(goal, 0, at(8), at(8)))
        assertEquals("4 left over 8 hours", at(16), Water.next(goal, 1000, at(14), at(14)))
        assertEquals("far behind: never under 30 minutes", at(21, 0), Water.next(goal, 0, at(20, 30), at(20, 30)))
    }

    @Test fun goalMetWaitsForTomorrow() {
        assertEquals(at(8, 0, 11), Water.next(goal, 2000, at(15), at(15)))
        assertEquals("an interval goes on past the goal", at(16, 30), Water.next(every, 2000, at(15), at(15)))
        assertEquals("but not past the top of the range", at(8, 0, 11), Water.next(every, 4500, at(15), at(15)))
    }

    @Test fun startsWithTheFirstHour() {
        assertEquals(at(8), Water.next(goal, 0, at(21, 0, 9), at(6)))
        assertEquals("an early glass doesn't use up the first reminder", at(8), Water.next(every, 250, at(7), at(7)))
        assertEquals("a missed one comes shortly", at(11, 1), Water.next(every, 0, at(21, 0, 9), at(11)))
        assertEquals("so does one missed later in the day", at(18, 1), Water.next(every, 0, at(12), at(18)))
        assertEquals("a clock set back doesn't lose it", at(12, 1), Water.next(every, 0, at(15), at(12)))
    }

    @Test fun nextIsAlwaysAheadAndInsideTheHours() {
        for (plan in listOf(goal, every, goal.copy(goalMl = 4500, glassMl = 150), every.copy(everyMin = 30)))
            for (drunk in listOf(0, 700, 1900, 4400)) for (m in 0 until 1440 step 7) for (ago in listOf(0L, 20, 400, 2000)) {
                val now = at(0).plusMinutes(m.toLong())
                val n = Water.next(plan, drunk, now.minusMinutes(ago), now)!!
                assertTrue("$now -> $n", n.isAfter(now))
                assertTrue("$now -> $n", n.hour * 60 + n.minute in plan.fromMin..plan.toMin)
            }
    }

    @Test fun waterWidgetsLogAGlassAndOpenTheSetup() {
        val designs = Templates.gallery.filter { it.pack == "Water" }
        assertEquals(5, designs.size)
        for (t in designs) for (ratio in listOf(null, 0.5f, 2.2f, 5f)) {
            val p = t.build().let { if (ratio == null) it else WidgetSize.stretchTo(it, ratio) }
            assertEquals(t.title, 1, p.layers.count { it.tapAction == TapAction.WaterDrink })
            assertTrue(t.title, p.layers.all { it.tapAction in setOf(TapAction.WaterDrink, TapAction.WaterUndo, TapAction.WaterPlan) })
            p.layers.forEach { l -> assertTrue("${t.title} at $ratio: ${l.name} leaves the widget", l.frame.x >= -1f && l.frame.y >= -1f && l.frame.x + l.frame.width <= p.width + 1f && l.frame.y + l.frame.height <= p.height + 1f) }
        }
    }

    @Test fun leftAlignedLinesStayLinedUpWhenStretched() {
        for (t in Templates.gallery.filter { it.pack == "Water" && it.gridColumns == 2 }) for (ratio in listOf(0.5f, 1f, 1.8f, 2.2f, 5f)) {
            val lefts = WidgetSize.stretchTo(t.build(), ratio).layers.filter { (it is Layer.Text && it.style.align == Alignment9.CenterStart) || it.name == "Next reminder" }.map { it.frame.x }
            if (lefts.isNotEmpty()) assertTrue("${t.title} at $ratio: $lefts", lefts.max() - lefts.min() < 2f)
        }
    }

    @Test fun theRingStaysRound() {
        for (ratio in listOf(0.5f, 1f, 1.8f, 2.2f, 5f)) {
            val ring = WidgetSize.stretchTo(Templates.gallery.single { it.title == "Water ring" }.build(), ratio).layers.single { it.name == "Water ring" }
            assertEquals("at $ratio", ring.frame.width, ring.frame.height, 0.5f)
        }
    }
}
