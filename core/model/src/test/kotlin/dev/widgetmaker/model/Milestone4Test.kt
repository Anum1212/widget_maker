package dev.widgetmaker.model

import dev.widgetmaker.model.geometry.Frame
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Milestone4Test {
    private val eps = 1e-3f

    @Test fun fitAndFillPlacement() {
        // 320×160 design into a 400×400 area.
        val fit = Placement.compute(ScaleMode.Fit, 320f, 160f, 400f, 400f)
        assertEquals(1.25f, fit.scale, eps)
        assertEquals(0f, fit.offsetX, eps)
        assertEquals(100f, fit.offsetY, eps)
        val fill = Placement.compute(ScaleMode.Fill, 320f, 160f, 400f, 400f)
        assertEquals(2.5f, fill.scale, eps)
        assertEquals(-200f, fill.offsetX, eps)
        assertEquals(0f, fill.offsetY, eps)
    }

    @Test fun tapTargetsFollowTransformsAndRules() {
        val tap = TapAction.Media(MediaCommand.PlayPause)
        val rotated = Layer.Shape(id = "r", frame = Frame(100f, 50f, 40f, 20f, rotation = 90f), tapAction = tap)
        val child = Layer.Shape(id = "c", frame = Frame(10f, 10f, 20f, 20f), tapAction = TapAction.OpenEditor)
        val group = Layer.Group(id = "g", frame = Frame(200f, 20f, 60f, 60f), children = listOf(child))
        val hidden = Layer.Shape(
            id = "h", frame = Frame(0f, 0f, 10f, 10f), tapAction = TapAction.OpenEditor,
            rules = listOf(VisualRule("x", Condition.Compare(DataRef.Battery(), CompareOp.Greater, Operand.Number(50.0)), listOf(Effect.SetVisible(false)))),
        )
        val p = WidgetProject(id = "p", layers = listOf(hidden, rotated, group))
        val t = TapTargets.collect(p, SampleData) // battery 76% → "h" is hidden
        assertEquals(listOf("r", "c"), t.map { it.layerId })
        val r = t[0].bounds // 40×20 rotated 90° around (120,60) → 20×40
        assertEquals(110f, r.left, eps); assertEquals(40f, r.top, eps)
        assertEquals(130f, r.right, eps); assertEquals(80f, r.bottom, eps)
        val c = t[1].bounds
        assertEquals(210f, c.left, eps); assertEquals(30f, c.top, eps)
    }

    @Test fun tapTargetsClipToWidget() {
        val off = Layer.Shape(id = "o", frame = Frame(300f, 140f, 50f, 50f), tapAction = TapAction.OpenEditor)
        val t = TapTargets.collect(WidgetProject(id = "p", layers = listOf(off)), SampleData).single()
        assertEquals(320f, t.bounds.right, eps)
        assertEquals(160f, t.bounds.bottom, eps)
    }

    @Test fun refreshNeedFollowsContent() {
        fun text(vararg refs: DataRef) = WidgetProject(id = "p", layers = listOf(Layer.Text(id = "t", frame = Frame(0f, 0f, 1f, 1f), content = refs.map { TextSegment.Chip(it) })))
        assertEquals(RefreshNeed.Minute, DataUsage.need(Templates.starter()))
        assertEquals(RefreshNeed.Minute, DataUsage.need(text(DataRef.Time("h:mm a"))))
        assertEquals(RefreshNeed.Hour, DataUsage.need(text(DataRef.Time("a"))))
        assertEquals(RefreshNeed.Day, DataUsage.need(text(DataRef.Date())))
        assertEquals(RefreshNeed.Minute, DataUsage.need(text(DataRef.Calendar(CalendarField.When))))
        assertEquals(RefreshNeed.Events, DataUsage.need(text(DataRef.Battery(), DataRef.NowPlaying())))
    }

    @Test fun signatureChangesOnlyWhenVisibleDataChanges() {
        val p = Templates.starter()
        val a = DataUsage.signature(p, SampleData)
        assertEquals(a, DataUsage.signature(p, SampleData))
        val low = PreviewSnapshot(SampleData, mapOf<DataRef, DataValue>(DataRef.Battery() to DataValue("12%", 12.0)))
        assertNotEquals(a, DataUsage.signature(p, low))
        // A value the design doesn't use doesn't count.
        val song = PreviewSnapshot(SampleData, mapOf<DataRef, DataValue>(DataRef.NowPlaying() to DataValue("Other song")))
        assertEquals(a, DataUsage.signature(p, song))
        assertTrue(DataUsage.refs(p).contains(DataRef.Battery()))
    }
}
