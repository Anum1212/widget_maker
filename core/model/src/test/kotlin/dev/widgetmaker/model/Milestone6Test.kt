package dev.widgetmaker.model

import dev.widgetmaker.model.geometry.AlignEdge
import dev.widgetmaker.model.geometry.Arrange
import dev.widgetmaker.model.geometry.Frame
import dev.widgetmaker.model.geometry.Rect
import dev.widgetmaker.model.serialization.WidgetJson
import org.junit.Assert.assertEquals
import org.junit.Test

class Milestone6Test {
    private val eps = 1e-3f
    private val container = Rect(0f, 0f, 320f, 160f)

    @Test fun alignToUnionOfSelection() {
        val rects = listOf(Rect(10f, 10f, 50f, 30f), Rect(100f, 40f, 120f, 90f))
        val left = Arrange.align(rects, AlignEdge.Left, container)
        assertEquals(0f, left[0].x, eps)
        assertEquals(-90f, left[1].x, eps)
        val bottom = Arrange.align(rects, AlignEdge.Bottom, container)
        assertEquals(60f, bottom[0].y, eps)
        assertEquals(0f, bottom[1].y, eps)
        val centerX = Arrange.align(rects, AlignEdge.CenterX, container) // union 10..120 → center 65
        assertEquals(65f - 30f, centerX[0].x, eps)
        assertEquals(65f - 110f, centerX[1].x, eps)
    }

    @Test fun singleLayerAlignsToContainer() {
        val m = Arrange.align(listOf(Rect(10f, 10f, 50f, 30f)), AlignEdge.Right, container).single()
        assertEquals(270f, m.x, eps)
    }

    @Test fun distributeMakesEqualGaps() {
        // Unsorted input; widths 20, 40, 20; span 0..200 → gap (200 - 80) / 2 = 60.
        val rects = listOf(Rect(180f, 0f, 200f, 10f), Rect(0f, 0f, 20f, 10f), Rect(30f, 0f, 70f, 10f))
        val moves = Arrange.distribute(rects, horizontal = true)
        assertEquals(0f, moves[0].x, eps) // last stays
        assertEquals(0f, moves[1].x, eps) // first stays
        assertEquals(80f - 30f, moves[2].x, eps) // middle starts at 20 + 60
        assertEquals(listOf(0f, 0f), Arrange.distribute(rects.take(2), true).map { it.x })
    }

    @Test fun marqueeTouchesOverlappingOnly() {
        val rects = listOf(Rect(0f, 0f, 10f, 10f), Rect(20f, 20f, 30f, 30f), Rect(9f, 9f, 12f, 12f))
        assertEquals(listOf(0, 2), Arrange.touching(Rect(5f, 5f, 11f, 11f), rects))
    }

    @Test fun stepsChip() {
        assertEquals("Steps today", DataRef.Steps.label)
        assertEquals(6240.0, SampleData.resolve(DataRef.Steps).number!!, 0.0)
        val p = WidgetProject(id = "s", layers = listOf(Layer.Progress(id = "p", frame = Frame(0f, 0f, 10f, 10f), source = DataRef.Steps, max = 10000f)))
        assertEquals(p, WidgetJson.decode(WidgetJson.encode(p)))
        assertEquals(0.624f, (p.layers.single() as Layer.Progress).fraction(SampleData), eps)
        assertEquals(RefreshNeed.Events, DataUsage.need(p))
    }
}
