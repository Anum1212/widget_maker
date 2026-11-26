package dev.widgetmaker.model

import dev.widgetmaker.model.geometry.Frame

/**
 * Neon glass pieces: a dark see-through tint with soft colored glows in two corners, clipped to
 * the card, under a lit rim. Every part is an ordinary layer, so each glow can be moved, recolored,
 * softened or deleted, and the whole card can be resized.
 */
object Glass {
    val pink = Argb.hex(0xFFE040FB)
    val blue = Argb.hex(0xFF448AFF)
    private val ink = Argb.hex(0xF2FFFFFF)
    private val dim = Argb.hex(0xB3E6DDFF)

    /** A soft colored circle. Several behind or inside a card blend into a glowing gradient. */
    fun glow(color: Argb, frame: Frame, softness: Float = 28f, strength: Float = 0.6f) = Layer.Shape(
        id = newId(), name = "Glow", frame = frame, shape = ShapeSpec.Ellipse, fill = Fill.Solid(color),
        blur = softness, opacity = strength,
    )

    /**
     * The card: [w]×[h] with [radius] corners (or a circle when [round]). [top] glows from the top
     * left corner and [bottom] from the bottom right.
     */
    fun card(
        w: Float = 150f, h: Float = 150f, radius: Float = 28f, round: Boolean = false,
        top: Argb = pink, bottom: Argb = blue, name: String = "Glass card",
    ): Layer.Group {
        val outline = if (round) ShapeSpec.Ellipse else ShapeSpec.Rectangle(CornerRadii.all(radius))
        val tint = Layer.Shape(
            id = newId(), name = "Tint", frame = Frame(0f, 0f, w, h), shape = ShapeSpec.Rectangle(),
            // A corner gradient: deep violet, a little see-through so the wallpaper tints it.
            fill = Fill.Mesh(2, 2, listOf(Argb.hex(0xD92A1A5E), Argb.hex(0xD9180F3D), Argb.hex(0xD9130D33), Argb.hex(0xD9301566))),
        )
        val glows = Layer.Group(
            id = newId(), name = "Glows", frame = Frame(0f, 0f, w, h), mask = outline,
            children = listOf(
                tint,
                glow(top, Frame(-w * 0.3f, -h * 0.3f, w * 0.75f, h * 0.75f), softness = w * 0.2f, strength = 0.55f),
                glow(bottom, Frame(w * 0.55f, h * 0.55f, w * 0.75f, h * 0.75f), softness = w * 0.2f, strength = 0.5f),
            ),
        )
        val rim = Layer.Shape(
            id = newId(), name = "Rim", frame = Frame(0f, 0f, w, h), shape = outline, fill = Fill.Solid(Argb.Transparent),
            // Light runs around the edge: bright at the glowing corners, faint between them.
            stroke = Stroke(
                1.5f,
                Fill.Linear(listOf(ColorStop(0f, top.withAlpha(0.95f)), ColorStop(0.5f, Argb.hex(0x33FFFFFF)), ColorStop(1f, bottom.withAlpha(0.95f))), angle = 45f),
            ),
            shadows = listOf(
                // Kept tight: the launcher cuts the widget off at its edge, a few units away.
                Shadow(top.withAlpha(0.45f), -1f, -1f, 6f),
                Shadow(bottom.withAlpha(0.45f), 1f, 1f, 6f),
                Shadow(Argb.hex(0x40FFFFFF), 0f, 0f, 8f, inside = true),
            ),
        )
        return Layer.Group(id = newId(), name = name, frame = Frame(0f, 0f, w, h), children = listOf(glows, rim))
    }

    private fun text(name: String, frame: Frame, size: Float, weight: Int, color: Argb, vararg segs: TextSegment, align: Alignment9 = Alignment9.Center) =
        Layer.Text(
            id = newId(), name = name, frame = frame, content = segs.toList(),
            style = TextStyleSpec(size = size, weight = weight, fill = Fill.Solid(color), align = align, autoFit = true, minSize = 6f,
                shadows = listOf(Shadow(Argb.hex(0x66B06CFF), 0f, 0f, 10f))),
        )

    private fun at(card: Layer.Group, x: Float, y: Float) = card.withBase(frame = card.frame.copy(x = x, y = y))

    /** Stacked hour and minutes with the date, like a bedside clock. */
    fun clock(): WidgetProject = WidgetProject(
        id = newId(), name = "Glass clock", width = 160f, height = 160f, gridColumns = 2, gridRows = 2,
        layers = listOf(
            at(card(148f, 148f), 6f, 6f),
            text("Hour", Frame(20f, 16f, 120f, 50f), 46f, 300, ink, TextSegment.Chip(ClockParts.ref(ClockPart.Hour, "h"))),
            text("Minutes", Frame(20f, 64f, 120f, 50f), 46f, 300, ink, TextSegment.Chip(ClockParts.ref(ClockPart.Minute))),
            text("Date", Frame(16f, 118f, 128f, 22f), 14f, 500, dim, TextSegment.Chip(DataRef.Date("EEE, MMM d"))),
        ),
    )

    /** A charge ring with the percentage, and a bolt while charging. */
    fun battery(): WidgetProject {
        val ring = Layer.Progress(
            id = newId(), name = "Charge ring", frame = Frame(26f, 26f, 108f, 108f), source = DataRef.Battery(BatteryField.Percent),
            min = 0f, max = 100f, style = ProgressStyle.Ring(thickness = 7f),
            fill = Fill.Sweep(listOf(ColorStop(0f, blue), ColorStop(0.5f, Argb.hex(0xFFB06CFF)), ColorStop(1f, pink)), startAngle = -90f),
            track = Fill.Solid(Argb.hex(0x1FFFFFFF)),
        )
        val bolt = Layer.Icon(
            id = newId(), name = "Charging bolt", frame = Frame(70f, 42f, 20f, 20f), icon = "bolt", fill = Fill.Solid(Argb.hex(0xFF8AB4FF)),
            visible = false,
            rules = listOf(VisualRule(newId(), Condition.Compare(DataRef.Battery(BatteryField.Charging), CompareOp.Equals, Operand.Bool(true)), listOf(Effect.SetVisible(true)))),
        )
        return WidgetProject(
            id = newId(), name = "Glass battery", width = 160f, height = 160f, gridColumns = 2, gridRows = 2,
            layers = listOf(
                at(card(148f, 148f), 6f, 6f), ring, bolt,
                text("Percent", Frame(40f, 60f, 80f, 36f), 30f, 400, ink, TextSegment.Chip(DataRef.Battery(BatteryField.Percent))),
                text("State", Frame(40f, 96f, 80f, 18f), 12f, 500, dim, TextSegment.Chip(DataRef.Battery(BatteryField.Charging))),
            ),
        )
    }

    /** The sky icon, temperature, conditions and today's high and low. */
    fun weather(): WidgetProject {
        val icon = weatherIcon().let { it.withBase(frame = it.frame.copy(x = 54f, y = 14f)) }
        return WidgetProject(
            id = newId(), name = "Glass weather", width = 160f, height = 160f, gridColumns = 2, gridRows = 2,
            layers = listOf(
                at(card(148f, 148f, top = Argb.hex(0xFF7C4DFF), bottom = Argb.hex(0xFF40C4FF)), 6f, 6f), icon,
                text("Temperature", Frame(20f, 70f, 120f, 36f), 30f, 400, ink, TextSegment.Chip(DataRef.Weather(WeatherField.Temperature))),
                text("Conditions", Frame(16f, 104f, 128f, 18f), 13f, 500, dim, TextSegment.Chip(DataRef.Weather(WeatherField.Condition))),
                text(
                    "High and low", Frame(16f, 124f, 128f, 18f), 12f, 500, dim,
                    TextSegment.Plain("↑ "), TextSegment.Chip(DataRef.Weather(WeatherField.High)),
                    TextSegment.Plain("   ↓ "), TextSegment.Chip(DataRef.Weather(WeatherField.Low)),
                ),
            ),
        )
    }

    /** A wide card with a big time, small AM/PM and the date. */
    fun bigClock(): WidgetProject = WidgetProject(
        id = newId(), name = "Glass big clock", width = 320f, height = 160f, gridColumns = 4, gridRows = 2,
        layers = listOf(
            at(card(308f, 148f, radius = 32f), 6f, 6f),
            text("Time", Frame(24f, 26f, 230f, 76f), 66f, 300, ink, TextSegment.Chip(DataRef.Time("h:mm")), align = Alignment9.CenterEnd),
            text("AM/PM", Frame(258f, 70f, 44f, 24f), 16f, 500, dim, TextSegment.Chip(ClockParts.ref(ClockPart.AmPm)), align = Alignment9.CenterStart),
            text("Date", Frame(24f, 108f, 272f, 24f), 16f, 500, dim, TextSegment.Chip(DataRef.Date("EEE, MMM d"))),
        ),
    )

}
