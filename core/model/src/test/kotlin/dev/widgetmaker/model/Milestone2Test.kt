package dev.widgetmaker.model

import dev.widgetmaker.model.geometry.Frame
import dev.widgetmaker.model.geometry.Vec2
import dev.widgetmaker.model.serialization.WidgetJson
import org.junit.Assert.assertEquals
import org.junit.Test

class Milestone2Test {
    private val eps = 1e-3f

    @Test fun progressFractionFollowsBatteryAndClamps() {
        val p = Layer.Progress(id = "p", frame = Frame(0f, 0f, 100f, 10f))
        assertEquals(0.76f, p.fraction(SampleData), eps)
        val over = DataSnapshot { DataValue("150", 150.0) }
        assertEquals(1f, p.fraction(over), eps)
        val text = DataSnapshot { DataValue("n/a") }
        assertEquals(0f, p.fraction(text), eps)
    }

    @Test fun ruleCanRecolorProgressFill() {
        val red = Fill.Solid(Argb.hex(0xFFFF0000))
        val p = Layer.Progress(
            id = "p", frame = Frame(0f, 0f, 100f, 10f),
            rules = listOf(VisualRule("r", Condition.Compare(DataRef.Battery(), CompareOp.Greater, Operand.Number(50.0)), listOf(Effect.SetFill(red)))),
        )
        assertEquals(red, (RuleEngine.apply(p, SampleData) as Layer.Progress).fill)
    }

    @Test fun combineKeepsOtherShapeInPlaceInTargetSpace() {
        val target = Layer.Shape(id = "t", frame = Frame(100f, 100f, 80f, 40f, rotation = 90f))
        val other = Layer.Shape(id = "o", frame = Frame(130f, 110f, 20f, 20f, rotation = 30f), shape = ShapeSpec.Ellipse)
        val merged = ShapeOps.combine(target, other, PathOp.Cutout)
        val op = merged.booleanOps.single()
        // The op's center, mapped back through the target's transform, lands on the other shape's center.
        val back = target.frame.toParent().map(op.frame.center)
        assertEquals(other.frame.centerX, back.x, eps)
        assertEquals(other.frame.centerY, back.y, eps)
        assertEquals(-60f, op.frame.rotation, eps)
        assertEquals(PathOp.Cutout, op.op)
        assertEquals(ShapeSpec.Ellipse, op.shape)
    }

    @Test fun newTypesRoundTrip() {
        val p = WidgetProject(
            id = "x",
            swatches = listOf(Argb.hex(0xFF123456)),
            assets = listOf(Asset("f1", AssetKind.Font, "fonts/f1.ttf", "Inter")),
            layers = listOf(
                Layer.Progress(id = "a", frame = Frame(0f, 0f, 10f, 10f), style = ProgressStyle.Ring(thickness = 4f, sweep = 270f)),
                Layer.Progress(id = "b", frame = Frame(0f, 0f, 10f, 10f), shape = ShapeSpec.Squircle(), style = ProgressStyle.Bar(FillDirection.BottomToTop)),
                Layer.Image(id = "i", frame = Frame(0f, 0f, 10f, 10f), assetId = "img", mask = ShapeSpec.Star()),
                Layer.Text(id = "t", frame = Frame(0f, 0f, 10f, 10f), style = TextStyleSpec(font = FontRef.Asset("f1"))),
            ),
        )
        assertEquals(p, WidgetJson.decode(WidgetJson.encode(p)))
    }

    @Test fun oldFilesWithoutNewFieldsStillLoad() {
        val v1 = """{"id":"old","layers":[{"type":"shape","id":"s","frame":{"x":0,"y":0,"width":10,"height":10}}]}"""
        val p = WidgetJson.decode(v1)
        assertEquals(emptyList<Argb>(), p.swatches)
        assertEquals(Vec2(5f, 5f), p.layers.single().frame.center)
    }
}
