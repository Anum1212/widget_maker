package dev.widgetmaker.model

import dev.widgetmaker.model.geometry.Frame
import org.junit.Test
import org.junit.Assert.assertEquals

class WidgetSizeTest {
    private fun shape(f: Frame) = Layer.Shape(id = newId(), name = "s", frame = f, shape = ShapeSpec.Rectangle())

    @Test
    fun blankUsesEightyUnitCells() {
        val p = WidgetSize.blank(1, 4)
        assertEquals(80f, p.width, 0.01f)
        assertEquals(320f, p.height, 0.01f)
        assertEquals(1, p.gridColumns)
        assertEquals(4, p.gridRows)
        assertEquals(480f, WidgetSize.blank(9, 0).width, 0.01f) // clamped to 6×1
    }

    @Test
    fun backgroundStretchesAndOthersKeepTheirPlace() {
        val bg = shape(Frame(8f, 8f, 304f, 144f))
        val right = shape(Frame(260f, 60f, 40f, 40f)) // near the right edge
        val p = WidgetProject(id = "p", width = 320f, height = 160f, layers = listOf(bg, right))
        val q = WidgetSize.resize(p, 2, 2)
        assertEquals(160f, q.width, 0.01f)
        assertEquals(Frame(8f, 8f, 144f, 144f), q.layers[0].frame)
        val r = q.layers[1].frame
        assertEquals(40f, r.width, 0.01f)
        assertEquals(40f, r.height, 0.01f)
        assertEquals(100f, r.x, 0.01f) // near the right edge: keeps its 20 gap
        assertEquals(60f, r.y, 0.01f) // height didn't change
    }

    @Test
    fun stretchingKeepsOverlappingLayersTogether() {
        val p = Templates.gallery.first { it.key == "da_week_weather" }.build()
        val q = WidgetSize.stretchTo(p, 1.5f)
        assertEquals(p.height * 1.5f, q.width, 0.01f)
        fun dx(name: String) = q.layers.first { it.name == name }.frame.x - p.layers.first { it.name == name }.frame.x
        assertEquals(dx("Face"), dx("Time box"), 0.01f)
        assertEquals(0f, dx("Face"), 0.01f) // the clock hugs the left edge, like the card's cutout
        assertEquals(p.height * 1.5f - p.width, dx("Today"), 0.01f) // today sits at the right edge
    }

    @Test
    fun trimmingDropsEmptySpace() {
        val small = shape(Frame(100f, 50f, 60f, 40f))
        val p = WidgetProject(id = "p", width = 320f, height = 160f, layers = listOf(small))
        val q = WidgetSize.trimmed(p)
        assertEquals(72f, q.width, 0.01f)
        assertEquals(52f, q.height, 0.01f)
        assertEquals(Frame(6f, 6f, 60f, 40f), q.layers[0].frame)
        // A design that already fills its canvas stays as it is.
        val full = WidgetProject(id = "f", width = 160f, height = 160f, layers = listOf(shape(Frame(0f, 0f, 160f, 160f))))
        assertEquals(full, WidgetSize.trimmed(full))
    }
}
