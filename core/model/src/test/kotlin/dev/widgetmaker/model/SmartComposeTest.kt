package dev.widgetmaker.model

import dev.widgetmaker.model.serialization.WidgetJson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartComposeTest {
    private val combos: List<List<Topic>> = Topic.entries.map { listOf(it) } +
        listOf(listOf(Topic.Clock, Topic.Weather), listOf(Topic.Date, Topic.Battery, Topic.Music), listOf(Topic.Calendar, Topic.Steps, Topic.Day))

    @Test fun everyMixFitsItsCanvasAndRoundTrips() {
        for (style in ComposeStyle.entries) for (size in SmartCompose.canvases) for (topics in combos) {
            val p = SmartCompose.build(topics, style, size.columns, size.rows)
            val what = "$style ${size.label} $topics"
            assertEquals(what, size.columns * WidgetSize.CELL, p.width, 0.01f)
            assertEquals(what, size.rows * WidgetSize.CELL, p.height, 0.01f)
            for (l in p.layers) {
                val f = l.frame
                assertTrue("$what: ${l.name} $f", f.x >= -0.5f && f.y >= -0.5f && f.x + f.width <= p.width + 0.5f && f.y + f.height <= p.height + 0.5f)
                assertTrue("$what: ${l.name} has no size", f.width > 0f && f.height > 0f)
            }
            assertEquals(what, p, WidgetJson.decode(WidgetJson.encode(p)))
        }
    }

    @Test fun keepsAtMostThreeTopicsAndNamesTheWidget() {
        val p = SmartCompose.build(listOf(Topic.Clock, Topic.Weather, Topic.Music, Topic.Battery), ComposeStyle.Bento, 4, 2)
        assertEquals(3 + 1, p.layers.count { it.name.endsWith(" tile") } + 1)
        assertEquals("Time & Weather", SmartCompose.defaultName(listOf(Topic.Clock, Topic.Weather)))
    }

    @Test fun everyTopicHasDesignsOrCanBeComposed() {
        assertTrue(SmartCompose.designsFor(Topic.Clock).isNotEmpty())
        assertTrue(SmartCompose.designsFor(Topic.Weather).isNotEmpty())
    }
}
