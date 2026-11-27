package dev.widgetmaker.model

import dev.widgetmaker.model.geometry.Frame
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Twenty quiet widgets for the clock, weather, the day and the date. Each one has its own
 * palette and typeface and shows one thing well, with little else around it.
 */
object Clean {
    // ---- Building blocks -------------------------------------------------------------------

    private fun solid(hex: Long) = Fill.Solid(Argb.hex(hex))
    private fun time(p: String) = TextSegment.Chip(DataRef.Time(p))
    private fun date(p: String) = TextSegment.Chip(DataRef.Date(p))
    private fun weather(f: WeatherField) = TextSegment.Chip(DataRef.Weather(f))
    private fun sun(f: SunField) = TextSegment.Chip(DataRef.Sun(f))
    private fun plain(s: String) = TextSegment.Plain(s)

    /** A soft shadow so text stays readable straight on the wallpaper. */
    private val lift = listOf(Shadow(Argb.hex(0x66000000), 0f, 1f, 6f))

    private fun project(name: String, cols: Int, rows: Int, vararg layers: Layer) = WidgetProject(
        id = newId(), name = name, width = cols * WidgetSize.CELL, height = rows * WidgetSize.CELL,
        gridColumns = cols, gridRows = rows, layers = layers.toList(),
    )

    private fun shape(name: String, frame: Frame, fill: Fill?, spec: ShapeSpec = ShapeSpec.Rectangle(), shadow: Boolean = false, rules: List<VisualRule> = emptyList()) = Layer.Shape(
        id = newId(), name = name, frame = frame, shape = spec, fill = fill, rules = rules,
        shadows = if (shadow) listOf(Shadow(Argb.hex(0x24000000), 0f, 3f, 12f)) else emptyList(),
    )

    private fun card(w: Float, h: Float, fill: Fill, radius: Float, shadow: Boolean = false) =
        shape("Card", Frame(6f, 6f, w - 12f, h - 12f), fill, ShapeSpec.Rectangle(CornerRadii.all(radius)), shadow)

    private fun text(
        name: String, frame: Frame, size: Float, weight: Int, color: Long, vararg segs: TextSegment,
        font: String = "inter", align: Alignment9 = Alignment9.Center, spacing: Float = 0f,
        italic: Boolean = false, shadow: Boolean = false, rules: List<VisualRule> = emptyList(),
    ) = Layer.Text(
        id = newId(), name = name, frame = frame, content = segs.toList(), rules = rules,
        style = TextStyleSpec(
            font = FontRef.BuiltIn(font), size = size, weight = weight, italic = italic, fill = solid(color),
            letterSpacing = spacing, align = align, autoFit = true, minSize = 6f, shadows = if (shadow) lift else emptyList(),
        ),
    )

    /** A clock hand in a [dial]-sized spinning group placed at ([x], [y]). */
    private fun hand(kind: ClockHand, dial: Float, x: Float, y: Float, color: Long, width: Float, length: Float, tail: Float = width / 2f): Layer.Group {
        val c = dial / 2f
        val bar = shape(kind.label, Frame(c - width / 2f, c - length, width, length + tail), solid(color), ShapeSpec.Pill)
        return Layer.Group(id = newId(), name = kind.label, frame = Frame(x, y, dial, dial), children = listOf(bar), spin = kind)
    }

    private fun dot(name: String, cx: Float, cy: Float, d: Float, color: Long) =
        shape(name, Frame(cx - d / 2f, cy - d / 2f, d, d), solid(color), ShapeSpec.Ellipse)

    /** A picture group (64×64 inside) shrunk or grown to [frame]. */
    private fun fit(g: Layer.Group, frame: Frame) =
        g.copy(frame = frame, children = g.children.map { it.withBase(frame = Frame(0f, 0f, frame.width, frame.height)) })

    private val day = Condition.Compare(DataRef.Sun(SunField.IsDay), CompareOp.Equals, Operand.Bool(true))
    private val beforeNoon = Condition.Compare(DataRef.Time("HH:mm"), CompareOp.Less, Operand.Number(12.0))
    private fun showWhen(c: Condition) = listOf(VisualRule(newId(), c, listOf(Effect.SetVisible(true))))

    // ---- Clock -----------------------------------------------------------------------------

    /** Sage card, four small marks and two charcoal hands. */
    fun sageAnalog(): WidgetProject {
        val ink = 0xFF2F3A33
        val marks = listOf(
            shape("12", Frame(78.5f - 1.5f, 16f, 3f, 11f), solid(ink), ShapeSpec.Pill),
            shape("6", Frame(78.5f - 1.5f, 133f, 3f, 11f), solid(ink), ShapeSpec.Pill),
            shape("9", Frame(16f, 78.5f - 1.5f, 11f, 3f), solid(ink), ShapeSpec.Pill),
            shape("3", Frame(133f, 78.5f - 1.5f, 11f, 3f), solid(ink), ShapeSpec.Pill),
        )
        return project(
            "Sage analog", 2, 2,
            card(160f, 160f, solid(0xFFE1E7DF), 34f),
            *marks.toTypedArray(),
            hand(ClockHand.Hour, 120f, 20f, 20f, ink, 7f, 30f),
            hand(ClockHand.Minute, 120f, 20f, 20f, ink, 4.5f, 46f),
            dot("Center", 80f, 80f, 11f, 0xFF7C9A82),
        )
    }

    /** Big serif time straight on the wallpaper, the date underneath. */
    fun serifTime() = project(
        "Serif time", 4, 2,
        text("Time", Frame(14f, 6f, 292f, 108f), 104f, 400, 0xFFFFFFFF, time("h:mm"), font = "instrumentserif", align = Alignment9.CenterStart, shadow = true),
        text("Date", Frame(20f, 112f, 280f, 26f), 17f, 500, 0xEEFFFFFF, date("EEEE, d MMMM"), align = Alignment9.CenterStart, shadow = true),
    )

    /** Hour over minutes, two greens on a deep forest card. */
    fun forestStack() = project(
        "Forest stack", 2, 2,
        card(160f, 160f, solid(0xFF1F2A24), 30f),
        text("Hours", Frame(6f, 14f, 148f, 66f), 62f, 600, 0xFFD9F2E3, time("hh"), font = "spacegrotesk", spacing = -0.02f),
        text("Minutes", Frame(6f, 76f, 148f, 66f), 62f, 600, 0xFF7FB89A, time("mm"), font = "spacegrotesk", spacing = -0.02f),
    )

    /** A pale round face whose coral ring fills as the day goes by. */
    fun dayRingClock() = project(
        "Day ring clock", 2, 2,
        shape("Face", Frame(6f, 6f, 148f, 148f), solid(0xFFF5F6F8), ShapeSpec.Ellipse, shadow = true),
        Layer.Progress(
            id = newId(), name = "Day ring", frame = Frame(20f, 20f, 120f, 120f), source = DataRef.Time("HH:mm"), min = 0f, max = 24f,
            style = ProgressStyle.Ring(thickness = 6f), fill = solid(0xFFF26B5B), track = solid(0xFFE3E5EA),
        ),
        text("Time", Frame(32f, 58f, 96f, 36f), 30f, 600, 0xFF22252B, time("h:mm"), font = "sora"),
        text("Weekday", Frame(32f, 92f, 96f, 18f), 13f, 400, 0xFF8B909A, date("EEEE"), font = "sora"),
    )

    /** Navy dial with twelve quiet dots, pale hands and an amber second hand. */
    fun navyDial(): WidgetProject {
        val dots = (0 until 12).map { i ->
            val a = 2 * PI * i / 12 - PI / 2
            dot("Dot ${i + 1}", 80f + 62f * cos(a).toFloat(), 80f + 62f * sin(a).toFloat(), if (i % 3 == 0) 6f else 3.5f, 0xFF4A5B82)
        }
        return project(
            "Navy dial", 2, 2,
            shape("Face", Frame(6f, 6f, 148f, 148f), solid(0xFF14213D), ShapeSpec.Ellipse),
            *dots.toTypedArray(),
            hand(ClockHand.Hour, 148f, 6f, 6f, 0xFFE5E5E5, 7f, 36f),
            hand(ClockHand.Minute, 148f, 6f, 6f, 0xFFE5E5E5, 4.5f, 54f),
            hand(ClockHand.Second, 148f, 6f, 6f, 0xFFFCA311, 2f, 58f, tail = 12f),
            dot("Center", 80f, 80f, 8f, 0xFFFCA311),
        )
    }

    /** Hours on mustard, minutes on charcoal, each colour borrowing the other for its digits. */
    fun splitClock() = project(
        "Split clock", 4, 2,
        shape("Left", Frame(6f, 6f, 154f, 148f), solid(0xFFF2C14E), ShapeSpec.Rectangle(CornerRadii(26f, 0f, 0f, 26f))),
        shape("Right", Frame(160f, 6f, 154f, 148f), solid(0xFF23211F), ShapeSpec.Rectangle(CornerRadii(0f, 26f, 26f, 0f))),
        text("Hours", Frame(6f, 6f, 154f, 148f), 100f, 800, 0xFF23211F, time("hh"), font = "bricolagegrotesque", spacing = -0.04f),
        text("Minutes", Frame(160f, 6f, 154f, 148f), 100f, 800, 0xFFF2C14E, time("mm"), font = "bricolagegrotesque", spacing = -0.04f),
    )

    /** A slim row on the wallpaper: weekday and date on the left, tall thin time on the right. */
    fun tallTime() = project(
        "Tall time", 4, 1,
        text("Weekday", Frame(14f, 16f, 140f, 24f), 18f, 600, 0xFFFFFFFF, date("EEEE"), align = Alignment9.CenterStart, shadow = true),
        text("Date", Frame(14f, 40f, 140f, 22f), 15f, 400, 0xDDFFFFFF, date("d MMMM"), align = Alignment9.CenterStart, shadow = true),
        text("Time", Frame(150f, 2f, 164f, 76f), 70f, 300, 0xFFFFFFFF, time("HH:mm"), font = "bigshouldersdisplay", align = Alignment9.CenterEnd, shadow = true),
    )

    // ---- Weather ---------------------------------------------------------------------------

    /** Temperature on a clear blue sky card, with the sky's picture in the corner. */
    fun skyCard() = project(
        "Sky card", 2, 2,
        card(160f, 160f, Fill.Linear(listOf(ColorStop(0f, Argb.hex(0xFF3B6FD8)), ColorStop(1f, Argb.hex(0xFF78A9F2))), 90f), 30f),
        fit(weatherArt(), Frame(20f, 18f, 44f, 44f)),
        text("Temperature", Frame(18f, 64f, 124f, 62f), 60f, 300, 0xFFFFFFFF, weather(WeatherField.Temperature), font = "outfit", align = Alignment9.CenterStart),
        text("Conditions", Frame(22f, 124f, 120f, 18f), 14f, 400, 0xFFDCE8FF, weather(WeatherField.Condition), font = "outfit", align = Alignment9.CenterStart),
    )

    /** A dark slate pill: picture, temperature, and the conditions at the far end. */
    fun weatherPill() = project(
        "Weather pill", 4, 1,
        shape("Card", Frame(6f, 6f, 308f, 68f), solid(0xFF22303C), ShapeSpec.Pill),
        fit(weatherArt(), Frame(22f, 16f, 48f, 48f)),
        text("Temperature", Frame(80f, 6f, 80f, 68f), 30f, 500, 0xFFFFFFFF, weather(WeatherField.Temperature), font = "dmsans", align = Alignment9.CenterStart),
        text("Conditions", Frame(150f, 6f, 144f, 68f), 15f, 400, 0xFFA9B8C6, weather(WeatherField.Condition), font = "dmsans", align = Alignment9.CenterEnd),
    )

    /** A clay weather picture floating on the wallpaper, with the temperature under it. */
    fun floatingWeather() = project(
        "Floating weather", 2, 2,
        fit(weatherArt(IconStyle.Clay), Frame(38f, 10f, 84f, 84f)),
        text("Temperature", Frame(6f, 96f, 148f, 38f), 32f, 500, 0xFFFFFFFF, weather(WeatherField.Temperature), font = "outfit", shadow = true),
        text("Conditions", Frame(6f, 132f, 148f, 18f), 13f, 400, 0xEEFFFFFF, weather(WeatherField.Condition), font = "outfit", shadow = true),
    )

    /** Now, today's high and today's low on pale blue. */
    fun highLow() = project(
        "High and low", 2, 1,
        card(160f, 80f, solid(0xFFEAF1F8), 22f),
        text("Temperature", Frame(18f, 6f, 76f, 68f), 38f, 300, 0xFF1E3A5F, weather(WeatherField.Temperature), font = "outfit", align = Alignment9.CenterStart),
        text("High", Frame(92f, 18f, 52f, 20f), 13f, 600, 0xFF1E3A5F, plain("H "), weather(WeatherField.High), font = "outfit", align = Alignment9.CenterEnd),
        text("Low", Frame(92f, 42f, 52f, 20f), 13f, 500, 0xFF6E86A3, plain("L "), weather(WeatherField.Low), font = "outfit", align = Alignment9.CenterEnd),
    )

    // ---- The day ---------------------------------------------------------------------------

    /** Sunrise and sunset at either end of a bar that fills with the daylight. */
    fun sunline() = project(
        "Sunline", 4, 1,
        card(320f, 80f, solid(0xFFFBE6D8), 22f),
        text("Sunrise", Frame(26f, 14f, 120f, 18f), 13f, 600, 0xFF8A4B2A, sun(SunField.Sunrise), font = "figtree", align = Alignment9.CenterStart),
        text("Sunset", Frame(174f, 14f, 120f, 18f), 13f, 600, 0xFF8A4B2A, sun(SunField.Sunset), font = "figtree", align = Alignment9.CenterEnd),
        Layer.Progress(
            id = newId(), name = "Daylight", frame = Frame(26f, 38f, 268f, 6f), source = DataRef.Sun(SunField.DayProgress), min = 0f, max = 100f,
            track = solid(0xFFEDCBB5), fill = solid(0xFFE0703A),
        ),
        text("Left", Frame(26f, 50f, 268f, 18f), 12f, 500, 0xFFB07A5A, sun(SunField.DaylightLeft), plain(" of daylight left"), font = "figtree", rules = showWhen(day)).copy(visible = false),
    )

    /** A half-circle sky track with the sun riding it from sunrise to sunset. */
    fun sunArc() = project(
        "Sun arc", 4, 2,
        card(320f, 160f, Fill.Linear(listOf(ColorStop(0f, Argb.hex(0xFF103B4A)), ColorStop(1f, Argb.hex(0xFF1D6273))), 90f), 26f),
        Layer.Progress(
            id = newId(), name = "Sun path", frame = Frame(80f, 30f, 160f, 160f), source = DataRef.Sun(SunField.DayProgress), min = 0f, max = 100f,
            style = ProgressStyle.Ring(thickness = 3f, startAngle = 180f, sweep = 180f, roundCaps = true, knob = 16f, knobFill = solid(0xFFFFD36E)),
            fill = solid(0xFFFFD36E), track = solid(0x33FFFFFF),
        ),
        text("Left", Frame(110f, 84f, 100f, 24f), 17f, 500, 0xFFFFFFFF, sun(SunField.DaylightLeft), font = "urbanist"),
        text("Sunrise", Frame(40f, 116f, 80f, 18f), 13f, 500, 0xFFB9D8E0, sun(SunField.Sunrise), font = "urbanist"),
        text("Sunset", Frame(200f, 116f, 80f, 18f), 13f, 500, 0xFFB9D8E0, sun(SunField.Sunset), font = "urbanist"),
    )

    /** A greeting that follows the time of day, with the matching orb. */
    fun greeting() = project(
        "Greeting", 2, 2,
        card(160f, 160f, solid(0xFFF1ECFA), 28f),
        fit(dayPartOrb(), Frame(20f, 20f, 44f, 44f)),
        text("Morning", Frame(20f, 78f, 124f, 28f), 20f, 500, 0xFF2C2340, plain("Good morning"), font = "lexend", align = Alignment9.CenterStart, rules = showWhen(Condition.AllOf(listOf(day, beforeNoon)))).copy(visible = false),
        text("Afternoon", Frame(20f, 78f, 124f, 28f), 20f, 500, 0xFF2C2340, plain("Good afternoon"), font = "lexend", align = Alignment9.CenterStart, rules = showWhen(Condition.AllOf(listOf(day, Condition.Not(beforeNoon))))).copy(visible = false),
        text("Evening", Frame(20f, 78f, 124f, 28f), 20f, 500, 0xFF2C2340, plain("Good evening"), font = "lexend", align = Alignment9.CenterStart, rules = showWhen(Condition.Not(day))).copy(visible = false),
        text("Time", Frame(20f, 108f, 124f, 20f), 15f, 400, 0xFF7D7393, time("h:mm"), plain(", "), date("EEEE"), font = "lexend", align = Alignment9.CenterStart),
    )

    /** How much daylight is left, in one warm number. */
    fun daylightLeft() = project(
        "Daylight left", 2, 1,
        card(160f, 80f, solid(0xFF2D1E2F), 22f),
        text("Left", Frame(18f, 12f, 124f, 34f), 26f, 500, 0xFFFFD9A0, sun(SunField.DaylightLeft), font = "fraunces", align = Alignment9.CenterStart, rules = showWhen(day)).copy(visible = false),
        text("Sunrise", Frame(18f, 12f, 124f, 34f), 26f, 500, 0xFFFFD9A0, sun(SunField.Sunrise), font = "fraunces", align = Alignment9.CenterStart, rules = showWhen(Condition.Not(day))).copy(visible = false),
        text("Label", Frame(18f, 46f, 124f, 18f), 12f, 400, 0xFFBFA9C2, plain("of daylight left"), align = Alignment9.CenterStart, rules = showWhen(day)).copy(visible = false),
        text("Night label", Frame(18f, 46f, 124f, 18f), 12f, 400, 0xFFBFA9C2, plain("sunrise"), align = Alignment9.CenterStart, rules = showWhen(Condition.Not(day))).copy(visible = false),
    )

    // ---- The date --------------------------------------------------------------------------

    /** The day of the month, large and light, on plum. */
    fun plumDay() = project(
        "Plum day", 2, 2,
        card(160f, 160f, solid(0xFF2E2238), 30f),
        text("Day", Frame(6f, 18f, 148f, 94f), 88f, 300, 0xFFF3EAFB, date("d"), font = "fraunces"),
        text("Month", Frame(6f, 112f, 148f, 20f), 14f, 500, 0xFFC9B6E4, date("EEEE"), font = "fraunces", italic = true),
    )

    /** Weekday and date in a pale pill. */
    fun weekdayPill() = project(
        "Weekday pill", 4, 1,
        shape("Card", Frame(6f, 6f, 308f, 68f), solid(0xFFF2F4F7), ShapeSpec.Pill, shadow = true),
        text("Weekday", Frame(30f, 6f, 160f, 68f), 22f, 700, 0xFF1D2433, date("EEEE"), font = "manrope", align = Alignment9.CenterStart),
        text("Date", Frame(180f, 6f, 110f, 68f), 18f, 500, 0xFF6B7385, date("d MMM"), font = "manrope", align = Alignment9.CenterEnd),
    )

    /** The weekday in italic serif, the full date below, on dusty rose. */
    fun roseDate() = project(
        "Rose date", 4, 2,
        card(320f, 160f, solid(0xFFE8CFC7), 26f),
        text("Weekday", Frame(24f, 26f, 272f, 64f), 50f, 500, 0xFF4A2C2A, date("EEEE"), font = "playfairdisplay", italic = true, align = Alignment9.CenterStart),
        text("Date", Frame(26f, 98f, 272f, 24f), 16f, 500, 0xFF7A514C, date("d MMMM yyyy"), align = Alignment9.CenterStart),
    )

    /** Today on the left, the whole month on the right, on white. */
    fun monthCard() = project(
        "Month", 4, 2,
        card(320f, 160f, solid(0xFFFFFFFF), 26f, shadow = true),
        text("Weekday", Frame(26f, 24f, 120f, 20f), 15f, 600, 0xFFE0533D, date("EEEE"), font = "plusjakartasans", align = Alignment9.CenterStart),
        text("Day", Frame(22f, 44f, 120f, 74f), 66f, 700, 0xFF1C1E24, date("d"), font = "plusjakartasans", align = Alignment9.CenterStart),
        text("Month", Frame(26f, 116f, 120f, 18f), 13f, 500, 0xFF8A8F99, date("MMMM yyyy"), font = "plusjakartasans", align = Alignment9.CenterStart),
        Layer.MonthGrid(
            id = newId(), frame = Frame(152f, 18f, 152f, 124f), font = FontRef.BuiltIn("plusjakartasans"),
            textFill = solid(0xFF1C1E24), headerFill = solid(0xFF8A8F99), todayFill = solid(0xFFE0533D),
        ),
    )

    /** The seven days in a row, today filled in. */
    fun weekDots(): WidgetProject {
        val today = DataRef.Date("EEE")
        val days = DayOfWeek.entries
        val step = 42f
        val start = 160f - (step * 6 + 30f) / 2f
        val layers = days.flatMapIndexed { i, d ->
            val name = d.getDisplayName(TextStyle.SHORT, Locale.getDefault())
            val isToday = Condition.Compare(today, CompareOp.Equals, Operand.Text(name))
            val x = start + i * step
            listOf(
                shape("$name dot", Frame(x, 25f, 30f, 30f), Fill.Solid(Argb.Transparent), ShapeSpec.Ellipse, rules = listOf(VisualRule(newId(), isToday, listOf(Effect.SetFill(solid(0xFF2B59C3)))))),
                text(name, Frame(x, 25f, 30f, 30f), 14f, 600, 0xFF8A90A0, plain(name.take(1).uppercase()), font = "figtree", rules = listOf(VisualRule(newId(), isToday, listOf(Effect.SetFill(solid(0xFFFFFFFF)))))),
            )
        }
        return project("Week", 4, 1, card(320f, 80f, solid(0xFFFFFFFF), 22f, shadow = true), *layers.toTypedArray())
    }

    val templates: List<Template> = listOf(
        Template("c_sage", "Sage analog", "Two hands and four marks on sage", 2, 2, ::sageAnalog, pack = "Clock"),
        Template("c_serif", "Serif time", "Big serif time and the date, right on your wallpaper", 4, 2, ::serifTime, pack = "Clock"),
        Template("c_forest", "Forest stack", "Hour over minutes in two greens", 2, 2, ::forestStack, pack = "Clock"),
        Template("c_ring", "Day ring clock", "The time inside a ring that fills as the day goes by", 2, 2, ::dayRingClock, pack = "Clock"),
        Template("c_navy", "Navy dial", "Analog dial with an amber second hand", 2, 2, ::navyDial, pack = "Clock"),
        Template("c_split", "Split clock", "Hours on mustard, minutes on charcoal", 4, 2, ::splitClock, pack = "Clock"),
        Template("c_tall", "Tall time", "Thin tall time with the weekday and date", 4, 1, ::tallTime, pack = "Clock"),
        Template("w_sky", "Sky card", "Temperature and conditions on a blue sky", 2, 2, ::skyCard, pack = "Weather"),
        Template("w_pill", "Weather pill", "Sky picture, temperature and conditions in a pill", 4, 1, ::weatherPill, pack = "Weather"),
        Template("w_float", "Floating weather", "A clay sky picture and the temperature on your wallpaper", 2, 2, ::floatingWeather, pack = "Weather"),
        Template("w_hilo", "High and low", "Now, today's high and today's low", 2, 1, ::highLow, pack = "Weather"),
        Template("d_sunline", "Sunline", "Sunrise, sunset and a bar of the daylight", 4, 1, ::sunline, pack = "Day"),
        Template("d_arc", "Sun arc", "The sun riding its arc from sunrise to sunset", 4, 2, ::sunArc, pack = "Day"),
        Template("d_greeting", "Greeting", "Good morning, afternoon or evening, with the orb", 2, 2, ::greeting, pack = "Day"),
        Template("d_left", "Daylight left", "How much daylight is left, or when the sun comes up", 2, 1, ::daylightLeft, pack = "Day"),
        Template("t_plum", "Plum day", "The day of the month, large, with the weekday", 2, 2, ::plumDay, pack = "Date"),
        Template("t_pill", "Weekday pill", "Weekday and date in a pale pill", 4, 1, ::weekdayPill, pack = "Date"),
        Template("t_rose", "Rose date", "Weekday in italic serif and the full date", 4, 2, ::roseDate, pack = "Date"),
        Template("t_month", "Month", "Today and the whole month", 4, 2, ::monthCard, pack = "Date"),
        Template("t_week", "Week", "The seven days with today filled in", 4, 1, ::weekDots, pack = "Date"),
    )
}
