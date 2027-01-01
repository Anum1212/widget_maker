package dev.widgetmaker.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class FunFactsTest {
    private val day = LocalDate.of(2026, 12, 23)
    private val calendar get() = Templates.gallery.single { it.title == "Fun fact calendar" }.build()
    private fun flat(layers: List<Layer>): List<Layer> = layers.flatMap { listOf(it) + if (it is Layer.Group) flat(it.children) else emptyList() }

    @Test fun everyFactComesOnceBeforeAnyRepeats() {
        val n = FunFacts.all.size
        assertEquals(30, n)
        assertEquals(n, (0L until n).map { FunFacts.on(day.plusDays(it)).text }.toSet().size)
        assertTrue("short enough for the page", FunFacts.all.all { it.text.length <= 56 })
        assertTrue("a date before 1970 still works", FunFacts.on(LocalDate.of(1960, 1, 1)) in FunFacts.all)
    }

    @Test fun theArrowShowsTomorrowsFactAndANewCreature() {
        assertEquals(FunFacts.on(day.plusDays(1)), FunFacts.on(day, skipped = 1))
        for (i in 0L until 60) assertNotEquals(FunFacts.on(day.plusDays(i)).creature, FunFacts.on(day.plusDays(i + 1)).creature)
    }

    @Test fun thePictureMatchesTheFact() {
        for (c in SeaCreature.entries) {
            val data = PreviewSnapshot(SampleData, mapOf(DataRef.Device(DeviceField.FactCreature) to DataValue(c.label)))
            val shown = flat(calendar.layers).filterIsInstance<Layer.Icon>().filter { l -> l.name in SeaCreature.entries.map { it.label } && RuleEngine.apply(l, data).visible }
            assertEquals(listOf(c.icon), shown.map { it.icon })
            assertTrue(isKnownIcon(c.icon))
        }
    }

    @Test fun theSampleIsARealFact() {
        val fact = FunFacts.all.single { it.text == DeviceField.FactText.sample.text }
        assertEquals(fact.creature.label, DeviceField.FactCreature.sample.text)
    }

    @Test fun theCalendarChangesDailyAndItsCornerStaysPut() {
        assertEquals(RefreshNeed.Day, DataUsage.need(calendar))
        for (ratio in listOf(0.5f, 0.88f, 1.8f, 2.2f, 5f)) {
            val p = WidgetSize.stretchTo(calendar, ratio)
            val corner = p.layers.single { it.tapAction == TapAction.NextFact }.frame
            assertEquals("at $ratio", p.width, corner.x + corner.width, 0.5f)
            assertEquals("at $ratio", p.height, corner.y + corner.height, 0.5f)
            val fact = p.layers.single { it.name == "Fun fact" }.frame
            assertTrue("the fact runs under the corner at $ratio", fact.x + fact.width <= corner.x + 1f || fact.y + fact.height <= corner.y)
            val head = p.layers.single { it.name == "Header" }.frame
            assertEquals("at $ratio", 0f, head.y, 0.01f); assertEquals("at $ratio", p.width, head.width, 0.5f); assertEquals(60f, head.height, 0.01f)
        }
    }
}
