package dev.widgetmaker.model

import dev.widgetmaker.model.geometry.Corner
import dev.widgetmaker.model.geometry.Frame
import dev.widgetmaker.model.geometry.Rect
import dev.widgetmaker.model.geometry.SnapEngine
import dev.widgetmaker.model.geometry.Transforms
import dev.widgetmaker.model.geometry.Vec2
import dev.widgetmaker.model.serialization.WidgetJson
import dev.widgetmaker.model.tree.LayerTree
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelTest {
    private val eps = 1e-3f

    @Test fun jsonRoundTrip() {
        val p = Templates.starter()
        val json = WidgetJson.encode(p)
        assertTrue(json.contains("\"type\": \"chip\""))
        assertTrue(json.contains("#")) // colors are hex strings
        assertEquals(p, WidgetJson.decode(json))
    }

    @Test fun unknownKeysAreIgnored() {
        val json = """{"id":"a","futureField":42,"layers":[{"type":"shape","id":"s","frame":{"x":0,"y":0,"width":10,"height":10},"newThing":true}]}"""
        val p = WidgetJson.decode(json)
        assertEquals(1, p.layers.size)
    }

    @Test fun resizeKeepsOppositeCornerFixedWhenRotated() {
        val f = Frame(100f, 100f, 80f, 40f, rotation = 30f)
        val anchorBefore = f.toParent().map(Vec2(0f, 0f)) // top-left stays put when dragging bottom-right
        val dragged = f.toParent().map(Vec2(80f, 40f)) + Vec2(20f, 10f)
        val r = Transforms.resizeFromCorner(f, Corner.BottomRight, dragged)
        val anchorAfter = r.toParent().map(Vec2(0f, 0f))
        assertEquals(anchorBefore.x, anchorAfter.x, eps)
        assertEquals(anchorBefore.y, anchorAfter.y, eps)
        assertEquals(30f, r.rotation, eps)
    }

    @Test fun snapsToContainerCenter() {
        val container = Rect(0f, 0f, 300f, 150f)
        val moving = Rect(97f, 20f, 197f, 60f) // centerX = 147, container center = 150
        val r = SnapEngine.snapMove(moving, emptyList(), container, threshold = 5f)
        assertEquals(3f, r.dx, eps)
        assertTrue(r.guides.any { it.x1 == 150f && it.x2 == 150f })
    }

    @Test fun snapsToEqualSpacing() {
        val a = Rect(0f, 0f, 40f, 40f)
        val b = Rect(60f, 0f, 100f, 40f) // gap 20
        val moving = Rect(118f, 0f, 158f, 40f) // gap 18 to b → should snap to 20
        val r = SnapEngine.snapMove(moving, listOf(a, b), Rect(-1000f, -1000f, 1000f, 1000f), threshold = 4f)
        assertEquals(2f, r.dx, eps)
    }

    @Test fun ruleTurnsRingRedWhenBatteryLow() {
        val ring = Templates.starter().layers.first { it.name == "Battery ring" }
        val low = DataSnapshot { if (it is DataRef.Battery) DataValue("12%", 12.0) else SampleData.resolve(it) }
        val applied = RuleEngine.apply(ring, low) as Layer.Shape
        assertEquals(Fill.Solid(Argb.hex(0xFFFF5252)), applied.fill)
        assertEquals(ring, RuleEngine.apply(ring, SampleData)) // 76% → unchanged
    }

    @Test fun hitTestPicksTopmostAndRespectsRotationAndLock() {
        val bottom = Layer.Shape(id = "b", frame = Frame(0f, 0f, 100f, 100f))
        val top = Layer.Shape(id = "t", frame = Frame(40f, 40f, 100f, 20f, rotation = 90f))
        val layers = listOf(bottom, top)
        assertEquals("t", LayerTree.hitTest(layers, Vec2(90f, 10f))?.layer?.id) // inside rotated bar
        assertEquals("b", LayerTree.hitTest(layers, Vec2(10f, 10f))?.layer?.id)
        val locked = listOf(bottom, top.copy(locked = true))
        assertEquals("b", LayerTree.hitTest(locked, Vec2(90f, 10f))?.layer?.id)
        assertNull(LayerTree.hitTest(layers, Vec2(500f, 500f)))
    }

    @Test fun nestedGroupPlacement() {
        val child = Layer.Shape(id = "c", frame = Frame(10f, 10f, 20f, 20f))
        val group = Layer.Group(id = "g", frame = Frame(100f, 100f, 50f, 50f), children = listOf(child))
        val placed = assertNotNull(LayerTree.place(listOf(group), "c")).let { LayerTree.place(listOf(group), "c")!! }
        val origin = placed.world.map(Vec2(0f, 0f))
        assertEquals(110f, origin.x, eps)
        assertEquals(110f, origin.y, eps)
        assertEquals("g", placed.parent?.id)
    }

    @Test fun reorderAndFlatten() {
        val l = listOf(Layer.Shape(id = "a", frame = Frame(0f, 0f, 1f, 1f)), Layer.Shape(id = "b", frame = Frame(0f, 0f, 1f, 1f)))
        val r = LayerTree.reorder(l, "a", 1)
        assertEquals(listOf("b", "a"), r.map { it.id })
        assertEquals(listOf("a", "b"), LayerTree.flatten(r).map { it.layer.id }) // top-most first
    }
}
