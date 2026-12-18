package dev.widgetmaker.model

import org.junit.Test
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue

class GalleryTabsTest {
    @Test
    fun timersAndCountdownsStayInTheirOwnTabs() {
        val clocks = SmartCompose.designsFor(Topic.Clock).map { it.pack }
        val dates = SmartCompose.designsFor(Topic.Date).map { it.pack }
        assertFalse("timers show under Clock", TimerSet.PACK in clocks)
        assertFalse("countdowns show under Date", CountdownSet.PACK in dates)
    }

    @Test
    fun tunesOnlyHoldsMusicPlayers() {
        val tunes = Templates.gallery.filter { it.pack == "Tunes" }
        assertTrue(tunes.isNotEmpty())
        assertTrue(tunes.filter { Topic.Music !in it.topics }.joinToString { it.title }, tunes.all { Topic.Music in it.topics })
    }

    @Test
    fun dataUsedWidgetsShowBothCountsAndOpenThePlan() {
        val designs = Templates.gallery.filter { it.pack == "Phone" && it.title.startsWith("Data used") }
        assertTrue(designs.size == 2)
        designs.forEach { t ->
            val p = t.build()
            val refs = DataUsage.refs(p)
            assertTrue(DataRef.Device(DeviceField.MobileDataUsed) in refs && DataRef.Device(DeviceField.WifiDataUsed) in refs)
            assertTrue(p.layers.all { it.tapAction == TapAction.DataPlan })
            assertTrue(DataUsage.need(p) == RefreshNeed.Minute)
        }
    }

    @Test
    fun dataUsedLabelsStayBesideTheirIconsWhenStretched() {
        val designs = Templates.gallery.filter { it.pack == "Phone" && it.title.startsWith("Data used") }
        for (t in designs) for (ratio in listOf(0.5f, 2.2f, 6f)) {
            val p = WidgetSize.stretchTo(t.build(), ratio)
            val icons = p.layers.filterIsInstance<Layer.Icon>()
            val labels = p.layers.filterIsInstance<Layer.Text>().filter { it.frame.height < 30f }
            assertTrue(icons.size == 2 && labels.size == 2)
            icons.zip(labels).forEach { (i, l) ->
                val gap = l.frame.x - (i.frame.x + i.frame.width)
                assertTrue("${t.title} at $ratio: label is $gap px from its icon", gap in 0f..12f)
                assertTrue("${t.title} at $ratio: label left its row", kotlin.math.abs(l.frame.y - i.frame.y) < 6f)
            }
        }
    }
}
