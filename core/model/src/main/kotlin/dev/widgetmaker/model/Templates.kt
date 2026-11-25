package dev.widgetmaker.model

import dev.widgetmaker.model.geometry.Frame
import java.util.UUID

fun newId(): String = UUID.randomUUID().toString().substring(0, 8)

/** The starter widget a new project opens with: a frosted card with a clock, date and battery chip. */
object Templates {
    fun starter(): WidgetProject {
        val card = SurfacePresets.apply(
            Layer.Shape(
                id = newId(), name = "Card", frame = Frame(8f, 8f, 304f, 144f),
                shape = ShapeSpec.Rectangle(CornerRadii.all(28f)),
            ),
            SurfacePreset.FrostedGlass,
        )
        val time = Layer.Text(
            id = newId(), name = "Clock", frame = Frame(28f, 26f, 180f, 64f),
            content = listOf(TextSegment.Chip(DataRef.Time("HH:mm"))),
            style = TextStyleSpec(size = 56f, weight = 700, align = Alignment9.CenterStart, autoFit = true, letterSpacing = -0.02f),
        )
        val date = Layer.Text(
            id = newId(), name = "Date", frame = Frame(30f, 94f, 180f, 28f),
            content = listOf(TextSegment.Chip(DataRef.Date("EEEE, MMM d"))),
            style = TextStyleSpec(size = 18f, weight = 500, fill = Fill.Solid(Argb.hex(0xCCFFFFFF)), align = Alignment9.CenterStart),
        )
        val ring = Layer.Shape(
            id = newId(), name = "Battery ring", frame = Frame(218f, 36f, 80f, 80f),
            shape = ShapeSpec.Ellipse,
            fill = Fill.Sweep(listOf(ColorStop(0f, Argb.hex(0xFF55EFC4)), ColorStop(1f, Argb.hex(0xFF00B894)))),
            booleanOps = listOf(BooleanOp(PathOp.Cutout, ShapeSpec.Ellipse, Frame(10f, 10f, 60f, 60f))),
            rules = listOf(
                VisualRule(
                    id = newId(),
                    condition = Condition.Compare(DataRef.Battery(), CompareOp.Less, Operand.Number(20.0)),
                    effects = listOf(Effect.SetFill(Fill.Solid(Argb.hex(0xFFFF5252)))),
                ),
            ),
        )
        val battery = Layer.Text(
            id = newId(), name = "Battery", frame = Frame(218f, 60f, 80f, 32f),
            content = listOf(TextSegment.Chip(DataRef.Battery())),
            style = TextStyleSpec(size = 18f, weight = 700),
        )
        return WidgetProject(id = newId(), name = "My first widget", layers = listOf(card, time, date, ring, battery))
    }
}
