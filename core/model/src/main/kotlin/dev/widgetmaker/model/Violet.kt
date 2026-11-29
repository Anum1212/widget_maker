package dev.widgetmaker.model

import dev.widgetmaker.model.geometry.Frame

/**
 * Near-black cards lit by a soft violet glow from one corner, violet rings and accents, and
 * white type in Space Grotesk.
 */
object Violet {
    private val ink = Argb.hex(0xFFF5F3FF)
    private val muted = Argb.hex(0xFF8E8AA3)
    private val violet = Argb.hex(0xFF9B6BFF)
    private val lilac = Argb.hex(0xFFC9B3FF)
    private val deep = Argb.hex(0xFF5B21D6)
    private const val FONT = "spacegrotesk"

    /** The card's fill: near-black with a violet glow centered at ([gx], [gy]) as fractions of the card. */
    fun glow(gx: Float, gy: Float, strength: Float = 1f) = Fill.Radial(
        listOf(
            ColorStop(0f, Argb.hex(0xFF4A1FA8).withAlpha(strength)),
            ColorStop(0.45f, Argb.hex(0xFF1D1530)),
            ColorStop(1f, Argb.hex(0xFF0E0D14)),
        ),
        centerX = gx, centerY = gy, radius = 0.95f,
    )

    private val ringFill = Fill.Sweep(listOf(ColorStop(0f, deep), ColorStop(0.6f, violet), ColorStop(1f, lilac)), startAngle = -90f)
    private val track = Fill.Solid(Argb.hex(0x2EFFFFFF))

    private fun card(w: Float, h: Float, gx: Float, gy: Float, radius: Float = 26f) = Layer.Shape(
        id = newId(), name = "Card", frame = Frame(6f, 6f, w - 12f, h - 12f), shape = ShapeSpec.Rectangle(CornerRadii.all(radius)),
        fill = glow(gx, gy), stroke = Stroke(1f, Fill.Solid(Argb.hex(0x1FFFFFFF))),
    )

    private fun text(name: String, f: Frame, size: Float, weight: Int, color: Argb, vararg segs: TextSegment, align: Alignment9 = Alignment9.CenterStart) =
        Layer.Text(
            id = newId(), name = name, frame = f, content = segs.toList(),
            style = TextStyleSpec(font = FontRef.BuiltIn(FONT), size = size, weight = weight, fill = Fill.Solid(color), align = align, autoFit = true, minSize = 6f),
        )

    private fun chip(ref: DataRef) = TextSegment.Chip(ref)
    private fun plain(s: String) = TextSegment.Plain(s)

    private fun ring(name: String, f: Frame, source: DataRef, max: Float, thickness: Float) = Layer.Progress(
        id = newId(), name = name, frame = f, source = source, min = 0f, max = max,
        style = ProgressStyle.Ring(thickness = thickness), fill = ringFill, track = track,
    )

    private fun project(name: String, cols: Int, rows: Int, vararg layers: Layer) = WidgetProject(
        id = newId(), name = name, width = cols * WidgetSize.CELL, height = rows * WidgetSize.CELL, gridColumns = cols, gridRows = rows, layers = layers.toList(),
    )

    /** The sky picture in violet duotone. */
    private fun sky(f: Frame): Layer.Group {
        val g = weatherArt(IconStyle.Duotone)
        return g.copy(frame = f, children = g.children.map { c -> (c.withBase(frame = Frame(0f, 0f, f.width, f.height)) as Layer.Icon).copy(fill = Fill.Solid(lilac)) })
    }

    fun clock() = project(
        "Violet clock", 2, 2,
        card(160f, 160f, 0.15f, 1.05f),
        text("Weekday", Frame(20f, 20f, 120f, 18f), 13f, 500, muted, chip(DataRef.Date("EEEE"))),
        text("Time", Frame(18f, 46f, 124f, 62f), 54f, 500, ink, chip(DataRef.Time("h:mm"))),
        text("Date", Frame(20f, 116f, 120f, 20f), 14f, 500, lilac, chip(DataRef.Date("d MMMM"))),
    )

    fun battery() = project(
        "Violet battery", 2, 2,
        card(160f, 160f, 0.5f, 1.1f),
        ring("Battery ring", Frame(30f, 30f, 100f, 100f), DataRef.Battery(), 100f, 9f),
        text("Percent", Frame(40f, 62f, 80f, 30f), 26f, 600, ink, chip(DataRef.Battery()), align = Alignment9.Center),
        text("Label", Frame(40f, 90f, 80f, 16f), 11f, 500, muted, plain("Battery"), align = Alignment9.Center),
    )

    fun daylight() = project(
        "Violet day left", 2, 2,
        card(160f, 160f, 1f, 0f),
        text("Label", Frame(20f, 20f, 120f, 18f), 13f, 500, muted, plain("Daylight")),
        text("Left", Frame(18f, 42f, 124f, 46f), 30f, 600, ink, chip(DataRef.Sun(SunField.DaylightLeft))),
        Layer.Progress(
            id = newId(), name = "Day bar", frame = Frame(20f, 104f, 120f, 8f), source = DataRef.Sun(SunField.DayProgress), min = 0f, max = 100f,
            fill = Fill.Linear(listOf(ColorStop(0f, deep), ColorStop(1f, lilac)), 0f), track = track,
        ),
        text("Sunset", Frame(20f, 118f, 120f, 18f), 12f, 500, lilac, plain("Sunset "), chip(DataRef.Sun(SunField.Sunset))),
    )

    fun weather() = project(
        "Violet weather", 4, 2,
        card(320f, 160f, 0.85f, 0.15f),
        text("City", Frame(24f, 24f, 170f, 18f), 13f, 500, muted, chip(DataRef.Weather(WeatherField.City))),
        text("Temperature", Frame(22f, 46f, 170f, 66f), 60f, 500, ink, chip(DataRef.Weather(WeatherField.Temperature))),
        text("Conditions", Frame(24f, 116f, 170f, 20f), 14f, 500, lilac, chip(DataRef.Weather(WeatherField.Condition))),
        sky(Frame(206f, 34f, 92f, 92f)),
    )

    fun date() = project(
        "Violet date", 2, 2,
        card(160f, 160f, 0f, 0f),
        text("Weekday", Frame(20f, 20f, 120f, 20f), 15f, 600, lilac, chip(DataRef.Date("EEEE"))),
        text("Day", Frame(16f, 40f, 128f, 80f), 76f, 500, ink, chip(DataRef.Date("d"))),
        text("Month", Frame(20f, 118f, 120f, 20f), 14f, 500, muted, chip(DataRef.Date("MMMM yyyy"))),
    )

    fun sun() = project(
        "Violet daylight", 4, 2,
        card(320f, 160f, 0.5f, 1.2f),
        Layer.Progress(
            id = newId(), name = "Sun path", frame = Frame(80f, 30f, 160f, 160f), source = DataRef.Sun(SunField.DayProgress), min = 0f, max = 100f,
            style = ProgressStyle.Ring(thickness = 4f, startAngle = 180f, sweep = 180f, knob = 16f, knobFill = Fill.Solid(lilac)),
            fill = Fill.Linear(listOf(ColorStop(0f, deep), ColorStop(1f, lilac)), 0f), track = track,
        ),
        text("Left", Frame(100f, 78f, 120f, 26f), 19f, 600, ink, chip(DataRef.Sun(SunField.DaylightLeft)), align = Alignment9.Center),
        text("Sunrise", Frame(36f, 118f, 90f, 18f), 12f, 500, muted, chip(DataRef.Sun(SunField.Sunrise)), align = Alignment9.Center),
        text("Sunset", Frame(194f, 118f, 90f, 18f), 12f, 500, muted, chip(DataRef.Sun(SunField.Sunset)), align = Alignment9.Center),
    )

    fun strip() = project(
        "Violet strip", 4, 1,
        card(320f, 80f, 0f, 0.5f, radius = 22f),
        text("Time", Frame(22f, 6f, 120f, 68f), 34f, 500, ink, chip(DataRef.Time("h:mm"))),
        Layer.Shape(id = newId(), name = "Divider", frame = Frame(150f, 24f, 1f, 32f), fill = Fill.Solid(Argb.hex(0x33FFFFFF))),
        text("Date", Frame(166f, 18f, 132f, 22f), 15f, 600, lilac, chip(DataRef.Date("EEE, d MMM")), align = Alignment9.CenterEnd),
        text("Weather", Frame(166f, 40f, 132f, 20f), 13f, 500, muted, chip(DataRef.Weather(WeatherField.Temperature)), plain("  "), chip(DataRef.Weather(WeatherField.Condition)), align = Alignment9.CenterEnd),
    )

    fun dashboard(): WidgetProject {
        fun tile(name: String, f: Frame, gx: Float, gy: Float) = Layer.Shape(
            id = newId(), name = name, frame = f, shape = ShapeSpec.Rectangle(CornerRadii.all(18f)), fill = glow(gx, gy, 0.8f),
            stroke = Stroke(1f, Fill.Solid(Argb.hex(0x1FFFFFFF))),
        )
        return project(
            "Violet dashboard", 4, 2,
            tile("Time tile", Frame(6f, 6f, 168f, 148f), 0f, 1f),
            text("Weekday", Frame(22f, 22f, 140f, 18f), 13f, 500, muted, chip(DataRef.Date("EEEE"))),
            text("Time", Frame(20f, 48f, 142f, 62f), 52f, 500, ink, chip(DataRef.Time("h:mm"))),
            text("Date", Frame(22f, 118f, 140f, 18f), 13f, 500, lilac, chip(DataRef.Date("d MMMM"))),
            tile("Battery tile", Frame(180f, 6f, 134f, 71f), 1f, 0f),
            text("Battery", Frame(194f, 14f, 70f, 30f), 22f, 600, ink, chip(DataRef.Battery())),
            text("Battery label", Frame(194f, 44f, 70f, 16f), 11f, 500, muted, plain("Battery")),
            ring("Battery ring", Frame(264f, 20f, 40f, 40f), DataRef.Battery(), 100f, 5f),
            tile("Weather tile", Frame(180f, 83f, 134f, 71f), 1f, 1f),
            text("Temperature", Frame(194f, 91f, 70f, 30f), 22f, 600, ink, chip(DataRef.Weather(WeatherField.Temperature))),
            text("Conditions", Frame(194f, 121f, 70f, 16f), 11f, 500, muted, chip(DataRef.Weather(WeatherField.Condition))),
            sky(Frame(264f, 97f, 40f, 40f)),
        )
    }

    val templates: List<Template> = listOf(
        Template("v_clock", "Violet clock", "Time, weekday and date with a violet glow", 2, 2, ::clock, pack = "Violet", topics = setOf(Topic.Clock, Topic.Date)),
        Template("v_dash", "Violet dashboard", "Time, battery and weather in three tiles", 4, 2, ::dashboard, pack = "Violet", topics = setOf(Topic.Clock, Topic.Battery, Topic.Weather)),
        Template("v_weather", "Violet weather", "Temperature, city and a violet sky picture", 4, 2, ::weather, pack = "Violet", topics = setOf(Topic.Weather)),
        Template("v_strip", "Violet strip", "Time, date and weather in one line", 4, 1, ::strip, pack = "Violet", topics = setOf(Topic.Clock, Topic.Date, Topic.Weather)),
        Template("v_date", "Violet date", "The day, large, with the weekday and month", 2, 2, ::date, pack = "Violet", topics = setOf(Topic.Date)),
        Template("v_battery", "Violet battery", "Charge as a violet ring", 2, 2, ::battery, pack = "Violet", topics = setOf(Topic.Battery)),
        Template("v_dayleft", "Violet day left", "Daylight left, with a bar across the day and the sunset time", 2, 2, ::daylight, pack = "Violet", topics = setOf(Topic.Day)),
        Template("v_sun", "Violet daylight", "The sun's arc from sunrise to sunset", 4, 2, ::sun, pack = "Violet", topics = setOf(Topic.Day)),
    )
}
