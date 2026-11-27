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
        assertEquals(320f, WidgetSize.blank(9, 0).width, 0.01f) // clamped to 4×1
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
        assertEquals(120f, r.x, 0.01f) // center 280 → 140, so x 120
        assertEquals(60f, r.y, 0.01f) // height didn't change
    }
}
