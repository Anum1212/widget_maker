package dev.widgetmaker.model

import dev.widgetmaker.model.geometry.Frame
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Forty widgets that each bring several things together: clock with agenda, weather with the
 * week, notes under the date, rings for the day, month and year, the moon, and more.
 */
object Combos {
    // ---- Building blocks -------------------------------------------------------------------

    private fun c(hex: Long) = Argb.hex(hex)
    private fun solid(hex: Long) = Fill.Solid(Argb.hex(hex))
    private fun lin(a: Long, b: Long, angle: Float = 90f) = Fill.Linear(listOf(ColorStop(0f, c(a)), ColorStop(1f, c(b))), angle)
    private fun f(x: Float, y: Float, w: Float, h: Float) = Frame(x, y, w, h)

    private fun time(p: String, zone: String? = null) = TextSegment.Chip(DataRef.Time(p, zone))
    private fun date(p: String) = TextSegment.Chip(DataRef.Date(p))
    private fun wx(field: WeatherField) = TextSegment.Chip(DataRef.Weather(field))
    private fun sun(field: SunField) = TextSegment.Chip(DataRef.Sun(field))
    private fun cal(field: CalendarField) = TextSegment.Chip(DataRef.Calendar(field))
    private fun media(field: MediaField) = TextSegment.Chip(DataRef.NowPlaying(field))
    private fun alarm(field: AlarmField) = TextSegment.Chip(DataRef.Alarm(field))
    private val battery = TextSegment.Chip(DataRef.Battery())
    private fun plain(s: String) = TextSegment.Plain(s)

    private fun project(name: String, cols: Int, rows: Int, vararg layers: Layer) = WidgetProject(
        id = newId(), name = name, width = cols * WidgetSize.CELL, height = rows * WidgetSize.CELL, gridColumns = cols, gridRows = rows, layers = layers.toList(),
    )

    private fun rect(
        name: String, fr: Frame, fill: Fill?, r: Float = 0f, corners: CornerRadii? = null, stroke: Stroke? = null,
        shadow: Boolean = false, rules: List<VisualRule> = emptyList(), tap: TapAction? = null,
    ) = Layer.Shape(
        id = newId(), name = name, frame = fr, shape = ShapeSpec.Rectangle(corners ?: CornerRadii.all(r)), fill = fill, stroke = stroke, rules = rules, tapAction = tap,
        shadows = if (shadow) listOf(Shadow(c(0x22000000), 0f, 4f, 14f)) else emptyList(),
    )

    private fun oval(name: String, fr: Frame, fill: Fill?, shadow: Boolean = false, rules: List<VisualRule> = emptyList()) = Layer.Shape(
        id = newId(), name = name, frame = fr, shape = ShapeSpec.Ellipse, fill = fill, rules = rules,
        shadows = if (shadow) listOf(Shadow(c(0x22000000), 0f, 3f, 10f)) else emptyList(),
    )

    private fun card(w: Float, h: Float, fill: Fill, r: Float = 26f, shadow: Boolean = false, stroke: Stroke? = null) =
        rect("Card", f(6f, 6f, w - 12f, h - 12f), fill, r, stroke = stroke, shadow = shadow)

    private fun t(
        name: String, fr: Frame, size: Float, weight: Int, color: Long, vararg segs: TextSegment,
        font: String = "inter", align: Alignment9 = Alignment9.CenterStart, spacing: Float = 0f, italic: Boolean = false,
        lines: Int = 1, glow: Long? = null, rules: List<VisualRule> = emptyList(), visible: Boolean = true,
    ) = Layer.Text(
        id = newId(), name = name, frame = fr, content = segs.toList(), rules = rules, visible = visible,
        style = TextStyleSpec(
            font = FontRef.BuiltIn(font), size = size, weight = weight, italic = italic, fill = solid(color), letterSpacing = spacing,
            align = align, autoFit = true, minSize = 6f, maxLines = lines,
            shadows = glow?.let { listOf(Shadow(c(it), 0f, 0f, 10f)) } ?: emptyList(),
        ),
    )

    private fun bar(name: String, fr: Frame, source: DataRef, max: Float, fill: Fill, track: Long) = Layer.Progress(
        id = newId(), name = name, frame = fr, source = source, min = 0f, max = max, fill = fill, track = solid(track),
    )

    private fun ring(
        name: String, fr: Frame, source: DataRef, max: Float, thick: Float, fill: Fill, track: Long,
        start: Float = -90f, sweep: Float = 360f, knob: Float = 0f, knobFill: Fill? = null,
    ) = Layer.Progress(
        id = newId(), name = name, frame = fr, source = source, min = 0f, max = max,
        style = ProgressStyle.Ring(thickness = thick, startAngle = start, sweep = sweep, knob = knob, knobFill = knobFill), fill = fill, track = solid(track),
    )

    /** A 64×64 picture group fitted to [fr]; [tint] recolors line-style icons. */
    private fun fit(g: Layer.Group, fr: Frame, tint: Long? = null) = g.copy(
        frame = fr,
        children = g.children.map { ch ->
            val sized = ch.withBase(frame = f(0f, 0f, fr.width, fr.height))
            if (tint != null && sized is Layer.Icon) sized.copy(fill = solid(tint)) else sized
        },
    )

    private fun sky(fr: Frame, style: IconStyle = IconStyle.Flat, tint: Long? = null) = fit(weatherArt(style), fr, tint)
    private fun moon(fr: Frame) = fit(moonArt(), fr)
    private fun orb(fr: Frame) = fit(dayPartOrb(), fr)

    private fun icon(name: String, key: String, fr: Frame, color: Long, tap: TapAction? = null, rules: List<VisualRule> = emptyList()) =
        Layer.Icon(id = newId(), name = name, frame = fr, icon = key, fill = solid(color), tapAction = tap, rules = rules)

    private fun button(name: String, key: String, fr: Frame, bg: Long, fg: Long, action: TapAction) =
        Elements.iconButton(name, key, action, fr.width, c(bg), c(fg)).let { it.copy(frame = fr) }

    private fun playPause(fr: Frame, bg: Long, fg: Long) = Elements.playPauseButton(fr.width, c(bg), c(fg)).copy(frame = fr)

    /** Time played, bar and time left; tapping it opens the slider popup. */
    private fun timeline(fr: Frame, ink: Long, dim: Long, fill: Fill, track: Long, size: Float) =
        Elements.songTimeline(fr.width, fr.height, c(ink), c(dim), fill, solid(track), size).copy(frame = fr)

    private fun album(fr: Frame, r: Float) = Elements.albumArt(fr.width).copy(frame = fr, cornerRadii = CornerRadii.all(r))

    private fun note(fr: Frame, doc: NoteDoc, ink: Long, accent: Long, size: Float = 14f, font: String = "inter") =
        Layer.Notes(id = newId(), frame = fr, doc = doc, color = c(ink), accent = c(accent), size = size, font = FontRef.BuiltIn(font))

    private fun month(fr: Frame, font: String, text: Long, header: Long, today: Long, todayText: Long = 0xFFFFFFFF) = Layer.MonthGrid(
        id = newId(), frame = fr, font = FontRef.BuiltIn(font), textFill = solid(text), headerFill = solid(header),
        todayFill = solid(today), todayTextFill = solid(todayText),
    )

    /** Analog hands for a [dial]-sized face at ([x], [y]). */
    private fun hands(dial: Float, x: Float, y: Float, hour: Long, minute: Long, second: Long? = null, zone: String? = null): List<Layer> {
        val cx = dial / 2f
        fun hand(kind: ClockHand, color: Long, width: Float, length: Float, tail: Float = width / 2f): Layer.Group {
            val bar = Layer.Shape(id = newId(), name = kind.label, frame = f(cx - width / 2f, cx - length, width, length + tail), shape = ShapeSpec.Pill, fill = solid(color))
            return Layer.Group(id = newId(), name = kind.label, frame = f(x, y, dial, dial), children = listOf(bar), spin = kind, spinZone = zone)
        }
        return listOfNotNull(
            hand(ClockHand.Hour, hour, dial * 0.055f, dial * 0.25f),
            hand(ClockHand.Minute, minute, dial * 0.035f, dial * 0.37f),
            second?.let { hand(ClockHand.Second, it, dial * 0.015f, dial * 0.4f, tail = dial * 0.08f) },
            oval("Center", f(x + cx - dial * 0.04f, y + cx - dial * 0.04f, dial * 0.08f, dial * 0.08f), solid(second ?: hour)),
        )
    }

    /** [count] dots around a dial of size [dial] at ([x], [y]); every third is larger. */
    private fun ticks(dial: Float, x: Float, y: Float, color: Long, count: Int = 12): List<Layer> = (0 until count).map { i ->
        val a = 2 * PI * i / count - PI / 2
        val big = i % 3 == 0
        val d = if (big) dial * 0.045f else dial * 0.025f
        val r = dial / 2f - dial * 0.08f
        oval("Tick ${i + 1}", f(x + dial / 2f + (r * cos(a)).toFloat() - d / 2f, y + dial / 2f + (r * sin(a)).toFloat() - d / 2f, d, d), solid(color))
    }

    private fun face(dial: Float, x: Float, y: Float, fill: Long, tick: Long, hour: Long, minute: Long, second: Long? = null, zone: String? = null): List<Layer> =
        listOf(oval("Face", f(x, y, dial, dial), solid(fill), shadow = true)) + ticks(dial, x, y, tick) + hands(dial, x, y, hour, minute, second, zone)

    private val isDay = Condition.Compare(DataRef.Sun(SunField.IsDay), CompareOp.Equals, Operand.Bool(true))
    private val beforeNoon = Condition.Compare(DataRef.Time("HH:mm"), CompareOp.Less, Operand.Number(12.0))
    private fun showWhen(cond: Condition) = listOf(VisualRule(newId(), cond, listOf(Effect.SetVisible(true))))

    /** "Good morning / afternoon / evening" in one spot, one shown at a time. */
    private fun greeting(fr: Frame, size: Float, weight: Int, color: Long, font: String): List<Layer> = listOf(
        t("Morning", fr, size, weight, color, plain("Good morning"), font = font, rules = showWhen(Condition.AllOf(listOf(isDay, beforeNoon))), visible = false),
        t("Afternoon", fr, size, weight, color, plain("Good afternoon"), font = font, rules = showWhen(Condition.AllOf(listOf(isDay, Condition.Not(beforeNoon)))), visible = false),
        t("Evening", fr, size, weight, color, plain("Good evening"), font = font, rules = showWhen(Condition.Not(isDay)), visible = false),
    )

    /** The seven days as dots with letters, today filled in. */
    private fun week(x: Float, y: Float, step: Float, d: Float, today: Long, letter: Long, todayLetter: Long, font: String, size: Float = d * 0.45f): List<Layer> =
        DayOfWeek.entries.flatMapIndexed { i, day ->
            val name = day.getDisplayName(TextStyle.SHORT, Locale.getDefault())
            val now = Condition.Compare(DataRef.Date("EEE"), CompareOp.Equals, Operand.Text(name))
            val fr = f(x + i * step, y, d, d)
            listOf(
                oval("$name dot", fr, solid(0x00000000), rules = listOf(VisualRule(newId(), now, listOf(Effect.SetFill(solid(today)))))),
                t(name, fr, size, 600, letter, plain(name.take(1).uppercase()), font = font, align = Alignment9.Center, rules = listOf(VisualRule(newId(), now, listOf(Effect.SetFill(solid(todayLetter)))))),
            )
        }

    private fun on(field: DeviceField) = Condition.Compare(DataRef.Device(field), CompareOp.Equals, Operand.Bool(true))

    // ---- The forty -------------------------------------------------------------------------

    fun morningBrief() = project(
        "Morning brief", 4, 2,
        card(320f, 160f, lin(0xFFE8F1FB, 0xFFF7F9FC), shadow = true),
        *greeting(f(22f, 18f, 200f, 26f), 20f, 600, 0xFF1B2A41, "dmsans").toTypedArray(),
        t("Date", f(22f, 44f, 200f, 18f), 13f, 500, 0xFF5B6B82, date("EEEE, d MMMM"), font = "dmsans"),
        rect("Divider", f(22f, 72f, 276f, 1f), solid(0xFFD3DDEA)),
        sky(f(22f, 86f, 44f, 44f)),
        t("Temperature", f(74f, 84f, 80f, 28f), 24f, 600, 0xFF1B2A41, wx(WeatherField.Temperature), font = "dmsans"),
        t("Conditions", f(74f, 112f, 86f, 16f), 12f, 500, 0xFF5B6B82, wx(WeatherField.Condition), font = "dmsans"),
        t("Next label", f(170f, 84f, 128f, 16f), 11f, 700, 0xFF3E7BFA, plain("Next"), font = "dmsans"),
        t("Event", f(170f, 100f, 128f, 22f), 15f, 600, 0xFF1B2A41, cal(CalendarField.Title), font = "dmsans"),
        t("When", f(170f, 122f, 128f, 16f), 12f, 500, 0xFF5B6B82, cal(CalendarField.When), font = "dmsans"),
    )

    fun desk() = project(
        "Desk", 4, 4,
        card(320f, 320f, solid(0xFF111318), 28f),
        t("Time", f(24f, 22f, 190f, 70f), 64f, 600, 0xFFFFFFFF, time("h:mm"), font = "manrope"),
        t("Date", f(26f, 92f, 190f, 20f), 15f, 500, 0xFF9AA3B2, date("EEEE, d MMM"), font = "manrope"),
        sky(f(234f, 26f, 60f, 60f)),
        t("Temperature", f(222f, 90f, 84f, 22f), 18f, 600, 0xFFFFFFFF, wx(WeatherField.Temperature), font = "manrope", align = Alignment9.Center),
        rect("Divider", f(24f, 126f, 272f, 1f), solid(0xFF2A2E37)),
        note(f(24f, 140f, 272f, 140f), NoteSamples.checklistDoc("Today", "Reply to Ana", "Design review at 3", "Pick up the parcel", "Stretch for 10 minutes", "Plan the weekend"), 0xFFE9ECF1, 0xFF7DD3A7, 15f, "manrope"),
        bar("Battery", f(24f, 292f, 272f, 6f), DataRef.Battery(), 100f, solid(0xFF7DD3A7), 0xFF2A2E37),
    )

    fun analogAgenda() = project(
        "Analog agenda", 4, 2,
        card(320f, 160f, solid(0xFFEEF0F3)),
        *face(128f, 18f, 16f, 0xFFFFFFFF, 0xFFC4CAD4, 0xFF1E2430, 0xFF1E2430, 0xFFE4572E).toTypedArray(),
        t("Next label", f(164f, 28f, 140f, 16f), 12f, 700, 0xFFE4572E, plain("Next up")),
        t("Event", f(164f, 46f, 140f, 44f), 18f, 600, 0xFF1E2430, cal(CalendarField.Title), lines = 2),
        t("When", f(164f, 92f, 140f, 18f), 13f, 500, 0xFF6B7280, cal(CalendarField.When)),
        t("Date", f(164f, 120f, 140f, 18f), 13f, 500, 0xFF6B7280, date("EEE, d MMM")),
    )

    fun moonNight() = project(
        "Moon tonight", 2, 2,
        card(160f, 160f, lin(0xFF0D1B2A, 0xFF1B263B)),
        moon(f(46f, 16f, 68f, 68f)),
        t("Phase", f(12f, 92f, 136f, 22f), 15f, 600, 0xFFF4E9C8, sun(SunField.MoonPhase), font = "sora", align = Alignment9.Center),
        t("Lit", f(12f, 114f, 136f, 18f), 12f, 500, 0xFF8FA3BF, sun(SunField.MoonLight), plain(" lit"), font = "sora", align = Alignment9.Center),
    )

    fun yearProgress() = project(
        "Year so far", 4, 1,
        card(320f, 80f, solid(0xFFFFFFFF), 22f, shadow = true),
        t("Year", f(22f, 12f, 90f, 28f), 22f, 700, 0xFF111111, date("yyyy"), font = "spacegrotesk"),
        t("Day", f(22f, 40f, 90f, 18f), 12f, 500, 0xFF7A7A7A, plain("Day "), date("D"), font = "spacegrotesk"),
        t("Label", f(118f, 14f, 180f, 16f), 11f, 500, 0xFF7A7A7A, plain("Year so far"), font = "spacegrotesk"),
        bar("Year bar", f(118f, 36f, 180f, 10f), DataRef.Date("D"), 365f, solid(0xFFFF5A36), 0xFFEFEFEF),
        t("Month", f(118f, 50f, 180f, 16f), 11f, 600, 0xFFFF5A36, date("MMMM"), font = "spacegrotesk", align = Alignment9.CenterEnd),
    )

    fun timeRings(): WidgetProject {
        fun col(x: Float, name: String, src: DataRef, max: Float, color: Long, inner: TextSegment, label: String) = listOf(
            ring("$name ring", f(x, 22f, 76f, 76f), src, max, 7f, solid(color), 0xFFE7E7E4),
            t("$name value", f(x + 8f, 48f, 60f, 24f), 15f, 700, 0xFF1A1A1A, inner, font = "outfit", align = Alignment9.Center),
            t("$name label", f(x, 106f, 76f, 18f), 12f, 500, 0xFF7C7C78, plain(label), font = "outfit", align = Alignment9.Center),
        )
        return project(
            "Day, month, year", 4, 2,
            card(320f, 160f, solid(0xFFF7F7F5)),
            *col(26f, "Day", DataRef.Time("HH:mm"), 24f, 0xFFFF6B57, time("h:mm"), "Today").toTypedArray(),
            *col(122f, "Month", DataRef.Date("d"), 31f, 0xFF4C8DFF, date("d MMM"), "This month").toTypedArray(),
            *col(218f, "Year", DataRef.Date("D"), 365f, 0xFF2EC27E, date("yyyy"), "This year").toTypedArray(),
        )
    }

    fun weatherWeek() = project(
        "Weather and week", 4, 2,
        card(320f, 160f, lin(0xFF5B8DEF, 0xFF86B3F7)),
        sky(f(22f, 18f, 52f, 52f)),
        t("Temperature", f(84f, 16f, 100f, 38f), 30f, 600, 0xFFFFFFFF, wx(WeatherField.Temperature), font = "outfit"),
        t("Conditions", f(84f, 52f, 130f, 18f), 13f, 500, 0xFFE3EDFF, wx(WeatherField.Condition), font = "outfit"),
        t("Date", f(190f, 22f, 110f, 18f), 13f, 600, 0xFFFFFFFF, date("EEE, d MMM"), font = "outfit", align = Alignment9.CenterEnd),
        *week(24f, 98f, 40f, 30f, 0xFFFFFFFF, 0xFFE3EDFF, 0xFF3D6FD8, "outfit").toTypedArray(),
    )

    fun musicClock() = project(
        "Music and time", 4, 2,
        card(320f, 160f, solid(0xFF1A1A1F)),
        album(f(18f, 18f, 72f, 72f), 14f),
        t("Song", f(102f, 22f, 200f, 22f), 17f, 600, 0xFFFFFFFF, media(MediaField.Title)),
        t("Lyric", f(102f, 46f, 200f, 18f), 13f, 500, 0xFFA0A0AA, media(MediaField.LyricOrArtist)),
        timeline(f(102f, 70f, 200f, 16f), 0xFFFFFFFF, 0xFF8A8A93, solid(0xFFFFFFFF), 0x33FFFFFF, 10f),
        t("Time", f(18f, 98f, 150f, 38f), 32f, 600, 0xFFFFFFFF, time("h:mm")),
        t("Weekday", f(20f, 134f, 150f, 14f), 11f, 500, 0xFFA0A0AA, date("EEEE")),
        button("Previous", "previous", f(196f, 108f, 32f, 32f), 0xFF2A2A31, 0xFFFFFFFF, TapAction.Media(MediaCommand.Previous)),
        playPause(f(234f, 106f, 36f, 36f), 0xFFFFFFFF, 0xFF1A1A1F),
        button("Next", "next", f(276f, 108f, 32f, 32f), 0xFF2A2A31, 0xFFFFFFFF, TapAction.Media(MediaCommand.Next)),
    )

    fun statsTrio() = project(
        "Time, battery, daylight", 4, 2,
        card(320f, 160f, solid(0xFFFFFFFF), shadow = true),
        t("Time", f(22f, 22f, 140f, 54f), 46f, 700, 0xFF111111, time("h:mm"), font = "outfit"),
        t("Date", f(24f, 76f, 140f, 18f), 13f, 500, 0xFF7A7A7A, date("EEEE, d MMM"), font = "outfit"),
        sky(f(22f, 104f, 32f, 32f)),
        t("Temperature", f(60f, 106f, 90f, 26f), 18f, 600, 0xFF111111, wx(WeatherField.Temperature), font = "outfit"),
        ring("Battery ring", f(172f, 28f, 62f, 62f), DataRef.Battery(), 100f, 6f, solid(0xFF2EC27E), 0xFFEDEDED),
        t("Battery", f(172f, 48f, 62f, 22f), 13f, 700, 0xFF111111, battery, font = "outfit", align = Alignment9.Center),
        t("Battery label", f(172f, 96f, 62f, 14f), 10f, 500, 0xFF7A7A7A, plain("Battery"), font = "outfit", align = Alignment9.Center),
        ring("Daylight ring", f(244f, 28f, 62f, 62f), DataRef.Sun(SunField.DayProgress), 100f, 6f, solid(0xFFFF8A3D), 0xFFEDEDED),
        t("Daylight left", f(248f, 48f, 54f, 22f), 11f, 700, 0xFF111111, TextSegment.Chip(DataRef.Sun(SunField.DaylightLeft)), font = "outfit", align = Alignment9.Center),
        t("Daylight label", f(244f, 96f, 62f, 14f), 10f, 500, 0xFF7A7A7A, plain("Daylight"), font = "outfit", align = Alignment9.Center),
    )

    fun monthWeather() = project(
        "Month and weather", 4, 3,
        card(320f, 240f, solid(0xFFFBFBFD), 28f, shadow = true),
        t("Weekday", f(24f, 20f, 170f, 24f), 18f, 700, 0xFFE5484D, date("EEEE"), font = "plusjakartasans"),
        t("Date", f(24f, 44f, 170f, 18f), 13f, 500, 0xFF8A8F99, date("d MMMM yyyy"), font = "plusjakartasans"),
        sky(f(214f, 18f, 42f, 42f)),
        t("Temperature", f(256f, 24f, 50f, 30f), 20f, 600, 0xFF1C1E24, wx(WeatherField.Temperature), font = "plusjakartasans", align = Alignment9.CenterEnd),
        month(f(18f, 72f, 284f, 154f), "plusjakartasans", 0xFF1C1E24, 0xFF8A8F99, 0xFFE5484D),
    )

    fun sunMoon() = project(
        "Sun and moon", 4, 2,
        card(320f, 160f, lin(0xFF1E3C72, 0xFF2A5298)),
        ring("Sun path", f(60f, 26f, 200f, 200f), DataRef.Sun(SunField.DayProgress), 100f, 3f, solid(0xFFFFD166), 0x33FFFFFF, start = 180f, sweep = 180f, knob = 16f, knobFill = solid(0xFFFFD166)),
        t("Daylight", f(110f, 78f, 100f, 24f), 16f, 600, 0xFFFFFFFF, sun(SunField.DaylightLeft), font = "urbanist", align = Alignment9.Center),
        t("Sunrise", f(10f, 130f, 100f, 16f), 12f, 500, 0xFFCFE0FF, sun(SunField.Sunrise), font = "urbanist", align = Alignment9.Center),
        t("Sunset", f(210f, 130f, 100f, 16f), 12f, 500, 0xFFCFE0FF, sun(SunField.Sunset), font = "urbanist", align = Alignment9.Center),
        moon(f(268f, 14f, 36f, 36f)),
    )

    fun notesDate() = project(
        "Date and list", 4, 3,
        card(320f, 240f, solid(0xFFF3F0FF), 26f),
        t("Day", f(22f, 16f, 60f, 56f), 46f, 700, 0xFF5B3CC4, date("d"), font = "sora"),
        t("Weekday", f(86f, 22f, 210f, 22f), 16f, 600, 0xFF2B2540, date("EEEE"), font = "sora"),
        t("Month", f(86f, 44f, 210f, 16f), 12f, 500, 0xFF7A7395, date("MMMM yyyy"), font = "sora"),
        note(f(22f, 82f, 276f, 142f), NoteSamples.checklistDoc("To do", "Send the invoice", "Water the plants", "Call the dentist", "Return the library books", "Order a birthday gift"), 0xFF2B2540, 0xFF5B3CC4, 14f, "sora"),
    )

    fun shoppingList() = project(
        "Shopping list", 2, 4,
        card(160f, 320f, solid(0xFFE8F5E9), 24f),
        note(f(18f, 18f, 124f, 284f), NoteSamples.checklistDoc("Shopping", "Bread", "Eggs", "Spinach", "Lemons", "Rice", "Olive oil", "Coffee", "Yogurt", "Tomatoes", "Dish soap"), 0xFF1B4332, 0xFF2D6A4F, 14f, "nunito"),
    )

    fun journal() = project(
        "Journal", 4, 4,
        card(320f, 320f, solid(0xFF1F3B2D), 28f),
        t("Weekday", f(24f, 20f, 272f, 40f), 32f, 500, 0xFFF1EDE4, date("EEEE"), font = "playfairdisplay", italic = true),
        t("Date", f(26f, 60f, 272f, 18f), 13f, 500, 0xFFB8C4B0, date("d MMMM yyyy"), font = "lora"),
        rect("Divider", f(24f, 88f, 272f, 1f), solid(0xFF3C5A49)),
        note(f(24f, 100f, 272f, 200f), NoteSamples.richDoc(c(0xFFE9C46A)), 0xFFF1EDE4, 0xFFE9C46A, 15f, "lora"),
    )

    fun worldClocks(): WidgetProject {
        val cities = listOf("Here" to null, "London" to "Europe/London", "New York" to "America/New_York", "Tokyo" to "Asia/Tokyo")
        val cols = cities.flatMapIndexed { i, (name, zone) ->
            val x = 14f + i * 74f
            listOfNotNull(
                t("$name label", f(x, 30f, 70f, 16f), 11f, 600, 0xFF8A99A8, plain(name), font = "dmsans", align = Alignment9.Center),
                t("$name time", f(x, 50f, 70f, 32f), 22f, 600, 0xFFFFFFFF, time("h:mm", zone), font = "dmsans", align = Alignment9.Center),
                t("$name AM/PM", f(x, 84f, 70f, 14f), 10f, 600, 0xFF5C6B7A, time("a", zone), font = "dmsans", align = Alignment9.Center),
                if (i > 0) rect("Divider", f(x - 2f, 36f, 1f, 60f), solid(0xFF24313D)) else null,
            )
        }
        return project(
            "World clocks", 4, 2,
            card(320f, 160f, solid(0xFF101820), 24f),
            *cols.toTypedArray(),
            t("Date", f(14f, 120f, 292f, 18f), 12f, 500, 0xFF8A99A8, date("EEEE, d MMMM"), font = "dmsans", align = Alignment9.Center),
        )
    }

    fun twoDials() = project(
        "Here and Tokyo", 4, 2,
        card(320f, 160f, solid(0xFFF0EEE9)),
        *face(124f, 22f, 18f, 0xFFFFFFFF, 0xFFD6D2C8, 0xFF22201C, 0xFF22201C, 0xFFD1495B).toTypedArray(),
        t("Here", f(22f, 102f, 124f, 14f), 10f, 600, 0xFF8C877C, plain("HERE"), align = Alignment9.Center, spacing = 0.12f),
        *face(124f, 174f, 18f, 0xFF22201C, 0xFF4A463F, 0xFFF0EEE9, 0xFFF0EEE9, 0xFFD1495B, zone = "Asia/Tokyo").toTypedArray(),
        t("Tokyo", f(174f, 102f, 124f, 14f), 10f, 600, 0xFF8C877C, plain("TOKYO"), align = Alignment9.Center, spacing = 0.12f),
    )

    fun focusThree() = project(
        "Top three", 4, 2,
        card(320f, 160f, solid(0xFF0F172A), 24f),
        t("Time", f(22f, 22f, 120f, 46f), 38f, 600, 0xFFFFFFFF, time("h:mm"), font = "sora"),
        t("Date", f(22f, 68f, 120f, 16f), 12f, 500, 0xFF94A3B8, date("EEE, d MMM"), font = "sora"),
        t("Label", f(22f, 116f, 120f, 16f), 11f, 600, 0xFF38BDF8, plain("Today's three"), font = "sora"),
        note(f(150f, 20f, 154f, 122f), NoteDoc.of(LineKind.Number, "Write the brief", "Review designs", "Gym at 6"), 0xFFE2E8F0, 0xFF38BDF8, 14f, "sora"),
    )

    fun weatherDetail() = project(
        "Weather in full", 4, 2,
        card(320f, 160f, lin(0xFF3A7BD5, 0xFF00B4DB, 120f)),
        sky(f(20f, 18f, 60f, 60f)),
        t("Temperature", f(90f, 14f, 110f, 50f), 44f, 300, 0xFFFFFFFF, wx(WeatherField.Temperature), font = "outfit"),
        t("Conditions", f(92f, 62f, 130f, 18f), 14f, 500, 0xFFFFFFFF, wx(WeatherField.Condition), font = "outfit"),
        t("City", f(92f, 82f, 130f, 16f), 12f, 500, 0xFFD7ECFF, wx(WeatherField.City), font = "outfit"),
        t("High", f(222f, 22f, 82f, 18f), 13f, 600, 0xFFFFFFFF, plain("High "), wx(WeatherField.High), font = "outfit", align = Alignment9.CenterEnd),
        t("Low", f(222f, 42f, 82f, 18f), 13f, 500, 0xFFD7ECFF, plain("Low "), wx(WeatherField.Low), font = "outfit", align = Alignment9.CenterEnd),
        rect("Divider", f(20f, 112f, 280f, 1f), solid(0x40FFFFFF)),
        t("Sunrise", f(20f, 122f, 140f, 18f), 12f, 500, 0xFFFFFFFF, plain("Sunrise "), sun(SunField.Sunrise), font = "outfit"),
        t("Sunset", f(160f, 122f, 140f, 18f), 12f, 500, 0xFFFFFFFF, plain("Sunset "), sun(SunField.Sunset), font = "outfit", align = Alignment9.CenterEnd),
    )

    fun dayCard(): WidgetProject {
        val dots = DayOfWeek.entries.mapIndexed { i, day ->
            val name = day.getDisplayName(TextStyle.SHORT, Locale.getDefault())
            oval("$name dot", f(20f + i * 18f, 118f, 12f, 12f), solid(0xFFEDEDED), rules = listOf(VisualRule(newId(), Condition.Compare(DataRef.Date("EEE"), CompareOp.Equals, Operand.Text(name)), listOf(Effect.SetFill(solid(0xFFFF4D4F))))))
        }
        return project(
            "Day card", 2, 2,
            card(160f, 160f, solid(0xFFFFFFFF), shadow = true),
            t("Weekday", f(18f, 16f, 124f, 18f), 13f, 700, 0xFFFF4D4F, date("EEEE"), font = "figtree"),
            t("Day", f(16f, 32f, 128f, 58f), 52f, 700, 0xFF111111, date("d"), font = "figtree"),
            bar("Month bar", f(18f, 98f, 124f, 6f), DataRef.Date("d"), 31f, solid(0xFFFF4D4F), 0xFFF1F1F1),
            *dots.toTypedArray(),
        )
    }

    fun bentoSix(): WidgetProject {
        fun tile(name: String, fr: Frame) = rect("$name tile", fr, solid(0xFF1C1E24), 18f)
        return project(
            "Bento six", 4, 4,
            rect("Back", f(6f, 6f, 308f, 308f), solid(0xFF0E0F12), 28f),
            tile("Time", f(14f, 14f, 180f, 120f)),
            t("Time", f(28f, 34f, 156f, 56f), 46f, 700, 0xFFFFFFFF, time("h:mm"), font = "plusjakartasans"),
            t("Weekday", f(30f, 94f, 156f, 18f), 13f, 500, 0xFF8B93A3, date("EEEE"), font = "plusjakartasans"),
            tile("Weather", f(200f, 14f, 106f, 120f)),
            sky(f(214f, 26f, 44f, 44f), IconStyle.Line, 0xFFFF6B4A),
            t("Temperature", f(214f, 78f, 84f, 30f), 24f, 700, 0xFFFFFFFF, wx(WeatherField.Temperature), font = "plusjakartasans"),
            t("Conditions", f(214f, 106f, 84f, 16f), 11f, 500, 0xFF8B93A3, wx(WeatherField.Condition), font = "plusjakartasans"),
            tile("Battery", f(14f, 140f, 106f, 106f)),
            ring("Battery ring", f(31f, 157f, 72f, 72f), DataRef.Battery(), 100f, 7f, solid(0xFFFF6B4A), 0xFF2B2F38),
            t("Battery", f(31f, 182f, 72f, 22f), 15f, 700, 0xFFFFFFFF, battery, font = "plusjakartasans", align = Alignment9.Center),
            tile("Date", f(126f, 140f, 180f, 52f)),
            t("Date", f(140f, 140f, 152f, 52f), 16f, 600, 0xFFFFFFFF, date("d MMMM yyyy"), font = "plusjakartasans"),
            tile("Sunset", f(126f, 198f, 180f, 48f)),
            t("Sunset", f(140f, 198f, 152f, 48f), 15f, 600, 0xFFFFFFFF, plain("Sunset  "), TextSegment.Chip(DataRef.Sun(SunField.Sunset)), font = "plusjakartasans"),
            tile("Music", f(14f, 252f, 292f, 54f)),
            t("Song", f(28f, 258f, 200f, 22f), 14f, 600, 0xFFFFFFFF, media(MediaField.Title), font = "plusjakartasans"),
            t("Artist", f(28f, 280f, 200f, 18f), 11f, 500, 0xFF8B93A3, media(MediaField.Artist), font = "plusjakartasans"),
            playPause(f(262f, 263f, 32f, 32f), 0xFFFF6B4A, 0xFFFFFFFF),
        )
    }

    fun statusBar(): WidgetProject {
        fun state(name: String, key: String, x: Float, field: DeviceField, target: SystemTarget) =
            icon(name, key, f(x, 26f, 28f, 28f), 0xFFA4AAB4, TapAction.OpenSystem(target), listOf(VisualRule(newId(), on(field), listOf(Effect.SetFill(solid(0xFF1E6FFF))))))
        return project(
            "Status", 4, 1,
            rect("Card", f(6f, 8f, 308f, 64f), solid(0xFFF5F5F7), 32f, shadow = true),
            state("Wi-Fi", "wifi", 26f, DeviceField.WifiOn, SystemTarget.Wifi),
            state("Bluetooth", "bluetooth", 64f, DeviceField.BluetoothOn, SystemTarget.Bluetooth),
            state("Do Not Disturb", "dnd", 102f, DeviceField.DoNotDisturb, SystemTarget.DoNotDisturb),
            icon("Battery icon", "battery", f(150f, 28f, 24f, 24f), 0xFF2EC27E),
            t("Battery", f(176f, 20f, 60f, 40f), 16f, 600, 0xFF1C1C1E, battery),
            t("Time", f(226f, 20f, 76f, 40f), 20f, 700, 0xFF1C1C1E, time("h:mm"), align = Alignment9.CenterEnd),
        )
    }

    fun hoursBar(): WidgetProject {
        val marks = listOf(0, 6, 12, 18, 24).mapIndexed { i, hr ->
            t("$hr", f(16f + i * 69f - 6f, 132f, 24f, 14f), 10f, 500, 0xFF9A9A9A, plain("$hr"), font = "spacegrotesk", align = Alignment9.Center)
        }
        return project(
            "Hours of the day", 4, 2,
            card(320f, 160f, solid(0xFFFAFAFA), shadow = true),
            t("Time", f(22f, 20f, 180f, 58f), 52f, 700, 0xFF151515, time("HH:mm"), font = "spacegrotesk"),
            t("Date", f(24f, 80f, 180f, 18f), 13f, 500, 0xFF7A7A7A, date("EEEE, d MMM"), font = "spacegrotesk"),
            t("Sunrise", f(206f, 30f, 96f, 16f), 12f, 500, 0xFF7A7A7A, plain("Sunrise "), sun(SunField.Sunrise24), font = "spacegrotesk", align = Alignment9.CenterEnd),
            t("Sunset", f(206f, 50f, 96f, 16f), 12f, 500, 0xFF7A7A7A, plain("Sunset "), sun(SunField.Sunset24), font = "spacegrotesk", align = Alignment9.CenterEnd),
            bar("Day bar", f(22f, 116f, 276f, 10f), DataRef.Time("HH:mm"), 24f, solid(0xFF151515), 0xFFE6E6E6),
            *marks.toTypedArray(),
        )
    }

    fun calendarStrip() = project(
        "Calendar strip", 4, 2,
        card(320f, 160f, solid(0xFFFFFFFF), 24f, shadow = true),
        rect("Date block", f(6f, 6f, 96f, 148f), solid(0xFF5E5CE6), corners = CornerRadii(24f, 0f, 0f, 24f)),
        t("Weekday", f(6f, 26f, 96f, 20f), 15f, 600, 0xFFFFFFFF, date("EEE"), font = "figtree", align = Alignment9.Center),
        t("Day", f(6f, 46f, 96f, 58f), 50f, 700, 0xFFFFFFFF, date("d"), font = "figtree", align = Alignment9.Center),
        t("Month", f(6f, 106f, 96f, 18f), 13f, 500, 0xFFDCDBFF, date("MMMM"), font = "figtree", align = Alignment9.Center),
        t("Next label", f(118f, 20f, 186f, 16f), 11f, 700, 0xFF5E5CE6, plain("Next event"), font = "figtree"),
        t("Event", f(118f, 38f, 186f, 24f), 17f, 600, 0xFF1C1C1E, cal(CalendarField.Title), font = "figtree"),
        t("When", f(118f, 64f, 186f, 16f), 12f, 500, 0xFF8A8A8E, cal(CalendarField.When), font = "figtree"),
        *week(116f, 102f, 27f, 22f, 0xFF5E5CE6, 0xFF8A8A8E, 0xFFFFFFFF, "figtree").toTypedArray(),
    )

    fun stickyNote() = project(
        "Sticky note", 2, 2,
        rect("Paper", f(10f, 14f, 140f, 136f), solid(0xFFFFE066), 6f, shadow = true).let { it.copy(frame = it.frame.copy(rotation = -2f)) },
        rect("Tape", f(55f, 6f, 50f, 16f), solid(0xB3FFFFFF), 2f).let { it.copy(frame = it.frame.copy(rotation = 3f)) },
        note(f(22f, 30f, 116f, 112f), NoteDoc.of(LineKind.Check, "Milk", "Call Sam", "Gym"), 0xFF3D3000, 0xFFC77D00, 15f, "caveat"),
    )

    fun todoBattery() = project(
        "To-do and battery", 4, 2,
        card(320f, 160f, solid(0xFF12131A), 24f),
        note(f(20f, 16f, 180f, 128f), NoteSamples.checklistDoc("To do", "Answer emails", "Pay rent", "Book flights", "Buy batteries"), 0xFFEDEDF2, 0xFFF5A524, 14f),
        rect("Divider", f(210f, 24f, 1f, 112f), solid(0xFF2A2C36)),
        t("Time", f(220f, 22f, 86f, 32f), 24f, 600, 0xFFFFFFFF, time("h:mm"), align = Alignment9.Center),
        ring("Battery ring", f(233f, 66f, 60f, 60f), DataRef.Battery(), 100f, 6f, solid(0xFFF5A524), 0xFF2A2C36),
        t("Battery", f(233f, 86f, 60f, 20f), 13f, 700, 0xFFFFFFFF, battery, align = Alignment9.Center),
    )

    fun weekProgress() = project(
        "Week so far", 4, 1,
        card(320f, 80f, solid(0xFF0B3D2E), 22f),
        t("Weekday", f(20f, 14f, 140f, 26f), 19f, 600, 0xFFE8F5EE, date("EEEE"), font = "figtree"),
        t("Week", f(20f, 40f, 140f, 18f), 12f, 500, 0xFF8FC9AE, plain("Week "), date("w"), plain(" of the year"), font = "figtree"),
        t("Label", f(170f, 16f, 130f, 14f), 10f, 500, 0xFF8FC9AE, plain("Week so far"), font = "figtree"),
        bar("Week bar", f(170f, 36f, 130f, 10f), DataRef.Date("e"), 7f, solid(0xFF6EE7B7), 0xFF1F5A45),
    )

    fun tearOff() = project(
        "Tear-off day", 2, 2,
        card(160f, 160f, solid(0xFFFFFFFF), 18f, shadow = true),
        rect("Header", f(6f, 6f, 148f, 40f), solid(0xFFE63946), corners = CornerRadii(18f, 18f, 0f, 0f)),
        oval("Ring left", f(42f, 2f, 8f, 12f), solid(0xFF1D1D1F)),
        oval("Ring right", f(110f, 2f, 8f, 12f), solid(0xFF1D1D1F)),
        t("Month", f(6f, 10f, 148f, 34f), 15f, 700, 0xFFFFFFFF, date("MMMM"), font = "oswald", align = Alignment9.Center),
        t("Day", f(6f, 46f, 148f, 68f), 62f, 600, 0xFF1D1D1F, date("d"), font = "oswald", align = Alignment9.Center),
        t("Weekday", f(6f, 114f, 148f, 22f), 14f, 500, 0xFF6B6B70, date("EEEE"), font = "oswald", align = Alignment9.Center),
    )

    fun nowPlayingBig() = project(
        "Now playing", 4, 2,
        card(320f, 160f, solid(0xFF0D0D0D), 24f),
        album(f(16f, 16f, 128f, 128f), 16f),
        t("Music app", f(158f, 16f, 148f, 14f), 10f, 600, 0xFF6E6E6E, media(MediaField.App)),
        t("Song", f(158f, 30f, 148f, 22f), 17f, 600, 0xFFFFFFFF, media(MediaField.Title)),
        t("Lyric", f(158f, 52f, 148f, 16f), 12f, 500, 0xFFA3A3A3, media(MediaField.LyricOrArtist)),
        Elements.upNext(148f, 14f, 10f, c(0xFF6E6E6E)).copy(frame = f(158f, 68f, 148f, 14f)),
        timeline(f(158f, 86f, 148f, 16f), 0xFFFFFFFF, 0xFF8A8A8A, solid(0xFFFFFFFF), 0x33FFFFFF, 9f),
        button("Previous", "previous", f(158f, 113f, 26f, 26f), 0xFF1F1F1F, 0xFFFFFFFF, TapAction.Media(MediaCommand.Previous)),
        button("Back 10 seconds", "back10", f(188f, 113f, 26f, 26f), 0x00000000, 0xFFBDBDBD, TapAction.Media(MediaCommand.Back10)),
        playPause(f(214f, 109f, 34f, 34f), 0xFFFFFFFF, 0xFF0D0D0D),
        button("Forward 10 seconds", "forward10", f(248f, 113f, 26f, 26f), 0x00000000, 0xFFBDBDBD, TapAction.Media(MediaCommand.Forward10)),
        button("Next", "next", f(278f, 113f, 26f, 26f), 0xFF1F1F1F, 0xFFFFFFFF, TapAction.Media(MediaCommand.Next)),
    )

    fun analogWeather() = project(
        "Dial and weather", 4, 2,
        card(320f, 160f, solid(0xFFEAF2F8)),
        *face(128f, 16f, 16f, 0xFFFFFFFF, 0xFFC5D5E4, 0xFF1D3557, 0xFF1D3557, 0xFFE63946).toTypedArray(),
        sky(f(166f, 22f, 56f, 56f)),
        t("Temperature", f(226f, 26f, 80f, 40f), 32f, 600, 0xFF1D3557, wx(WeatherField.Temperature), align = Alignment9.CenterEnd),
        t("Conditions", f(166f, 88f, 140f, 18f), 14f, 600, 0xFF1D3557, wx(WeatherField.Condition)),
        t("High and low", f(166f, 110f, 140f, 16f), 12f, 500, 0xFF5C7A99, plain("H "), wx(WeatherField.High), plain("   L "), wx(WeatherField.Low)),
    )

    fun batteryRingClock() = project(
        "Battery clock", 2, 2,
        oval("Face", f(6f, 6f, 148f, 148f), solid(0xFF121212)),
        ring("Battery ring", f(16f, 16f, 128f, 128f), DataRef.Battery(), 100f, 6f, Fill.Sweep(listOf(ColorStop(0f, c(0xFF3DDC84)), ColorStop(1f, c(0xFFB9F6CA)))), 0xFF262626),
        icon("Charging", "bolt", f(72f, 34f, 16f, 16f), 0xFF8BE28B, rules = listOf(VisualRule(newId(), Condition.Compare(DataRef.Battery(BatteryField.Charging), CompareOp.Equals, Operand.Bool(true)), listOf(Effect.SetVisible(true))))).copy(visible = false),
        t("Time", f(30f, 54f, 100f, 34f), 28f, 600, 0xFFFFFFFF, time("h:mm"), align = Alignment9.Center),
        t("Battery", f(30f, 90f, 100f, 16f), 12f, 600, 0xFF9AE6B4, battery, align = Alignment9.Center),
    )

    fun dailyPlanner() = project(
        "Daily planner", 4, 4,
        card(320f, 320f, solid(0xFFF8FAFC), 28f, shadow = true),
        t("Weekday", f(24f, 20f, 200f, 26f), 21f, 700, 0xFF0F172A, date("EEEE")),
        t("Date", f(24f, 46f, 200f, 18f), 13f, 500, 0xFF64748B, date("d MMMM")),
        sky(f(236f, 20f, 34f, 34f)),
        t("Temperature", f(270f, 24f, 36f, 26f), 15f, 600, 0xFF0F172A, wx(WeatherField.Temperature), align = Alignment9.CenterEnd),
        rect("Next card", f(20f, 78f, 280f, 64f), solid(0xFFE0E7FF), 16f),
        t("Starts", f(34f, 88f, 120f, 16f), 12f, 700, 0xFF4338CA, cal(CalendarField.StartTime)),
        t("Event", f(34f, 106f, 252f, 24f), 16f, 600, 0xFF1E1B4B, cal(CalendarField.Title)),
        note(f(24f, 158f, 272f, 140f), NoteSamples.checklistDoc("Plan", "Morning run", "Deep work until noon", "Lunch with Leo", "Groceries on the way home"), 0xFF0F172A, 0xFF4F46E5, 14f),
    )

    fun neonNight() = project(
        "Neon night", 4, 2,
        card(320f, 160f, solid(0xFF07060F), 24f, stroke = Stroke(1.5f, Fill.Linear(listOf(ColorStop(0f, c(0xAAFF4FD8)), ColorStop(1f, c(0xAA38F2FF))), 0f))),
        t("Time", f(20f, 20f, 190f, 70f), 60f, 400, 0xFFFF4FD8, time("h:mm"), font = "tiltneon", glow = 0xAAFF4FD8),
        t("Date", f(22f, 96f, 190f, 20f), 15f, 400, 0xFF38F2FF, date("EEEE, d MMM"), font = "tiltneon", glow = 0x9938F2FF),
        moon(f(228f, 24f, 72f, 72f)),
        t("Phase", f(206f, 108f, 110f, 18f), 12f, 400, 0xFFB8B5FF, sun(SunField.MoonPhase), font = "tiltneon", align = Alignment9.Center),
    )

    fun clayDay() = project(
        "Clay day", 4, 2,
        SurfacePresets.apply(rect("Card", f(6f, 6f, 308f, 148f), solid(0xFFF3C7B6), 30f), SurfacePreset.Clay),
        sky(f(18f, 26f, 92f, 92f), IconStyle.Clay),
        t("Time", f(122f, 22f, 180f, 54f), 46f, 800, 0xFF6B2E1F, time("h:mm"), font = "fredoka"),
        t("Date", f(124f, 78f, 180f, 18f), 14f, 600, 0xFF8A4A38, date("EEEE, d MMM"), font = "fredoka"),
        t("Weather", f(124f, 102f, 180f, 24f), 16f, 600, 0xFF6B2E1F, wx(WeatherField.Temperature), plain("  "), wx(WeatherField.Condition), font = "fredoka"),
    )

    fun glassAgenda() = project(
        "Glass agenda", 4, 2,
        Glass.frosted(308f, 148f, 30f).withBase(frame = f(6f, 6f, 308f, 148f)),
        t("Time", f(22f, 20f, 150f, 50f), 40f, 600, 0xFFFFFFFF, time("h:mm")),
        t("Date", f(24f, 70f, 150f, 18f), 13f, 500, 0xE6FFFFFF, date("EEEE, d MMM")),
        orb(f(24f, 100f, 34f, 34f)),
        t("Temperature", f(64f, 104f, 100f, 26f), 17f, 600, 0xFFFFFFFF, wx(WeatherField.Temperature)),
        rect("Divider", f(176f, 22f, 1f, 116f), solid(0x4DFFFFFF)),
        t("Next label", f(190f, 22f, 116f, 14f), 11f, 700, 0xFFFFE08A, plain("Next")),
        t("Event", f(190f, 40f, 116f, 40f), 15f, 600, 0xFFFFFFFF, cal(CalendarField.Title), lines = 2),
        t("When", f(190f, 84f, 116f, 16f), 12f, 500, 0xE6FFFFFF, cal(CalendarField.When)),
    )

    fun wordDate() = project(
        "Words and date", 4, 2,
        card(320f, 160f, solid(0xFF111111), 24f),
        Layer.WordClock(id = newId(), frame = f(16f, 16f, 128f, 128f), font = FontRef.BuiltIn("spacegrotesk"), litFill = solid(0xFFFFFFFF), dimFill = solid(0x26FFFFFF)),
        t("Weekday", f(160f, 30f, 146f, 22f), 18f, 600, 0xFFFFFFFF, date("EEEE"), font = "spacegrotesk"),
        t("Day", f(160f, 52f, 146f, 58f), 50f, 700, 0xFFFFB703, date("d"), font = "spacegrotesk"),
        t("Month", f(160f, 110f, 146f, 18f), 13f, 500, 0xFF888888, date("MMMM yyyy"), font = "spacegrotesk"),
    )

    fun ideasBoard() = project(
        "Ideas", 4, 3,
        card(320f, 240f, solid(0xFFFFFFFF), 24f, shadow = true),
        rect("Accent", f(6f, 6f, 8f, 228f), solid(0xFFFF7A59), corners = CornerRadii(24f, 0f, 0f, 24f)),
        t("Date", f(28f, 18f, 280f, 16f), 11f, 600, 0xFFFF7A59, date("EEEE, d MMMM"), font = "worksans"),
        note(f(28f, 40f, 276f, 186f), NoteSamples.richDoc(c(0xFFFF7A59)), 0xFF22252B, 0xFFFF7A59, 15f, "worksans"),
    )

    fun minimalStack() = project(
        "Quiet stack", 2, 4,
        card(160f, 320f, solid(0xFFF4F4F2), 28f),
        t("Hours", f(18f, 20f, 124f, 76f), 72f, 300, 0xFF1A1A1A, time("hh"), font = "outfit"),
        t("Minutes", f(18f, 92f, 124f, 76f), 72f, 300, 0xFF9A9A96, time("mm"), font = "outfit"),
        rect("Divider", f(20f, 182f, 120f, 1f), solid(0xFFDADAD6)),
        t("Weekday", f(20f, 194f, 120f, 20f), 15f, 600, 0xFF1A1A1A, date("EEEE"), font = "outfit"),
        t("Date", f(20f, 214f, 120f, 18f), 13f, 500, 0xFF7A7A76, date("d MMMM"), font = "outfit"),
        sky(f(18f, 248f, 40f, 40f)),
        t("Temperature", f(64f, 252f, 78f, 32f), 22f, 500, 0xFF1A1A1A, wx(WeatherField.Temperature), font = "outfit"),
    )

    fun tallWeather() = project(
        "Tall weather", 2, 4,
        card(160f, 320f, lin(0xFF4A6CF7, 0xFF8EA6FF), 28f),
        t("City", f(18f, 20f, 124f, 18f), 13f, 600, 0xFFE4E9FF, wx(WeatherField.City), font = "sora"),
        sky(f(34f, 46f, 92f, 92f), IconStyle.Clay),
        t("Temperature", f(14f, 146f, 132f, 56f), 48f, 300, 0xFFFFFFFF, wx(WeatherField.Temperature), font = "sora", align = Alignment9.Center),
        t("Conditions", f(14f, 202f, 132f, 18f), 14f, 500, 0xFFFFFFFF, wx(WeatherField.Condition), font = "sora", align = Alignment9.Center),
        rect("Divider", f(30f, 232f, 100f, 1f), solid(0x55FFFFFF)),
        t("High", f(18f, 244f, 124f, 18f), 13f, 500, 0xFFFFFFFF, plain("High "), wx(WeatherField.High), font = "sora", align = Alignment9.Center),
        t("Low", f(18f, 264f, 124f, 18f), 13f, 500, 0xFFE4E9FF, plain("Low "), wx(WeatherField.Low), font = "sora", align = Alignment9.Center),
        t("Time", f(18f, 288f, 124f, 16f), 11f, 500, 0xFFE4E9FF, time("h:mm"), plain("  "), date("EEE"), font = "sora", align = Alignment9.Center),
    )

    fun habitWeek() = project(
        "Habits", 4, 3,
        card(320f, 240f, solid(0xFF101826), 26f),
        t("Label", f(24f, 20f, 160f, 22f), 17f, 700, 0xFFFFFFFF, plain("This week"), font = "figtree"),
        t("Date", f(180f, 22f, 116f, 18f), 12f, 500, 0xFF8796AD, date("EEE d MMM"), font = "figtree", align = Alignment9.CenterEnd),
        *week(24f, 52f, 40f, 30f, 0xFF4ADE80, 0xFF8796AD, 0xFF0B1220, "figtree").toTypedArray(),
        note(f(24f, 96f, 272f, 130f), NoteSamples.checklistDoc("Daily", "Drink 2 L of water", "Walk 8,000 steps", "Read before bed", "No phone after 11"), 0xFFE5ECF5, 0xFF4ADE80, 14f, "figtree"),
    )

    fun sleepCard() = project(
        "Night", 4, 2,
        card(320f, 160f, lin(0xFF0B1026, 0xFF1D2350)),
        moon(f(22f, 22f, 64f, 64f)),
        t("Phase", f(22f, 94f, 120f, 18f), 13f, 600, 0xFFF4E9C8, sun(SunField.MoonPhase), font = "lexend"),
        t("Lit", f(22f, 112f, 120f, 16f), 11f, 500, 0xFF8C95C8, sun(SunField.MoonLight), plain(" lit"), font = "lexend"),
        t("Alarm label", f(160f, 26f, 146f, 16f), 11f, 600, 0xFF8C95C8, plain("Alarm"), font = "lexend"),
        t("Alarm", f(160f, 42f, 146f, 38f), 30f, 500, 0xFFFFFFFF, alarm(AlarmField.Time), font = "lexend"),
        t("Alarm day", f(160f, 82f, 146f, 16f), 12f, 500, 0xFFC5CBF0, alarm(AlarmField.Day), plain("  "), alarm(AlarmField.When), font = "lexend"),
        t("Sunrise", f(160f, 112f, 146f, 16f), 11f, 500, 0xFF8C95C8, plain("Sunrise "), sun(SunField.Sunrise), font = "lexend"),
    )

    val templates: List<Template> = listOf(
        Template("x_brief", "Morning brief", "Greeting, date, weather and your next event", 4, 2, ::morningBrief, pack = "Combos", topics = setOf(Topic.Clock, Topic.Date, Topic.Weather, Topic.Calendar)),
        Template("x_desk", "Desk", "Big time, weather, a checklist that ticks off, and battery", 4, 4, ::desk, pack = "Combos", topics = setOf(Topic.Notes, Topic.Clock, Topic.Weather, Topic.Battery)),
        Template("x_analog_agenda", "Analog agenda", "A dial beside your next event", 4, 2, ::analogAgenda, pack = "Combos", topics = setOf(Topic.Clock, Topic.Calendar)),
        Template("x_moon", "Moon tonight", "Tonight's moon, its phase and how much is lit", 2, 2, ::moonNight, pack = "Combos", topics = setOf(Topic.Day)),
        Template("x_year", "Year so far", "How far through the year you are", 4, 1, ::yearProgress, pack = "Combos", topics = setOf(Topic.Date)),
        Template("x_rings", "Day, month, year", "Three rings that fill through the day, month and year", 4, 2, ::timeRings, pack = "Combos", topics = setOf(Topic.Clock, Topic.Date)),
        Template("x_weather_week", "Weather and week", "Weather above the seven days", 4, 2, ::weatherWeek, pack = "Combos", topics = setOf(Topic.Weather, Topic.Date)),
        Template("x_music_clock", "Music and time", "Album art, song, controls and the time", 4, 2, ::musicClock, pack = "Combos", topics = setOf(Topic.Music, Topic.Clock)),
        Template("x_stats", "Time, battery, daylight", "Time and weather with battery and daylight rings", 4, 2, ::statsTrio, pack = "Combos", topics = setOf(Topic.Clock, Topic.Battery, Topic.Day)),
        Template("x_month_weather", "Month and weather", "The month with today marked, and the weather", 4, 3, ::monthWeather, pack = "Combos", topics = setOf(Topic.Date, Topic.Weather)),
        Template("x_sun_moon", "Sun and moon", "The sun's arc and tonight's moon", 4, 2, ::sunMoon, pack = "Combos", topics = setOf(Topic.Day)),
        Template("x_notes_date", "Date and list", "The date over a checklist you tick on the home screen", 4, 3, ::notesDate, pack = "Combos", topics = setOf(Topic.Notes, Topic.Date)),
        Template("x_shopping", "Shopping list", "A tall list that scrolls and ticks off", 2, 4, ::shoppingList, pack = "Combos", topics = setOf(Topic.Notes)),
        Template("x_journal", "Journal", "The day in serif and a rich note", 4, 4, ::journal, pack = "Combos", topics = setOf(Topic.Notes, Topic.Date)),
        Template("x_world", "World clocks", "Here, London, New York and Tokyo", 4, 2, ::worldClocks, pack = "Combos", topics = setOf(Topic.Clock)),
        Template("x_two_dials", "Here and Tokyo", "Two dials, light and dark", 4, 2, ::twoDials, pack = "Combos", topics = setOf(Topic.Clock)),
        Template("x_three", "Top three", "The time and your three things for today", 4, 2, ::focusThree, pack = "Combos", topics = setOf(Topic.Notes, Topic.Clock)),
        Template("x_weather_full", "Weather in full", "Temperature, city, high and low, sunrise and sunset", 4, 2, ::weatherDetail, pack = "Combos", topics = setOf(Topic.Weather, Topic.Day)),
        Template("x_day_card", "Day card", "The day, a bar for the month and the week's dots", 2, 2, ::dayCard, pack = "Combos", topics = setOf(Topic.Date)),
        Template("x_bento", "Bento six", "Time, weather, battery, date, sunset and music", 4, 4, ::bentoSix, pack = "Combos", topics = setOf(Topic.Clock, Topic.Weather, Topic.Battery, Topic.Day, Topic.Music)),
        Template("x_status", "Status", "Wi-Fi, Bluetooth, Do Not Disturb, battery and time", 4, 1, ::statusBar, pack = "Combos", topics = setOf(Topic.Battery, Topic.Clock)),
        Template("x_hours", "Hours of the day", "Time with a bar through the day's 24 hours", 4, 2, ::hoursBar, pack = "Combos", topics = setOf(Topic.Clock, Topic.Day)),
        Template("x_cal_strip", "Calendar strip", "Today's date, next event and the week", 4, 2, ::calendarStrip, pack = "Combos", topics = setOf(Topic.Date, Topic.Calendar)),
        Template("x_sticky", "Sticky note", "A yellow note with a little checklist", 2, 2, ::stickyNote, pack = "Combos", topics = setOf(Topic.Notes)),
        Template("x_todo_battery", "To-do and battery", "A checklist beside the time and battery", 4, 2, ::todoBattery, pack = "Combos", topics = setOf(Topic.Notes, Topic.Battery, Topic.Clock)),
        Template("x_week", "Week so far", "The weekday and how far through the week you are", 4, 1, ::weekProgress, pack = "Combos", topics = setOf(Topic.Date)),
        Template("x_tear_off", "Tear-off day", "A paper calendar page for today", 2, 2, ::tearOff, pack = "Combos", topics = setOf(Topic.Date)),
        Template("x_now_playing", "Now playing", "Big album art, song and controls", 4, 2, ::nowPlayingBig, pack = "Combos", topics = setOf(Topic.Music)),
        Template("x_dial_weather", "Dial and weather", "An analog dial beside the weather", 4, 2, ::analogWeather, pack = "Combos", topics = setOf(Topic.Clock, Topic.Weather)),
        Template("x_battery_clock", "Battery clock", "The time inside a battery ring", 2, 2, ::batteryRingClock, pack = "Combos", topics = setOf(Topic.Battery, Topic.Clock)),
        Template("x_planner", "Daily planner", "Date, weather, next event and a plan to tick off", 4, 4, ::dailyPlanner, pack = "Combos", topics = setOf(Topic.Notes, Topic.Date, Topic.Calendar, Topic.Weather)),
        Template("x_neon_night", "Neon night", "Glowing time and date with the moon", 4, 2, ::neonNight, pack = "Combos", topics = setOf(Topic.Clock, Topic.Day)),
        Template("x_clay_day", "Clay day", "A clay sky picture with the time and weather", 4, 2, ::clayDay, pack = "Combos", topics = setOf(Topic.Clock, Topic.Weather)),
        Template("x_glass_agenda", "Glass agenda", "Time, the day's orb and your next event on glass", 4, 2, ::glassAgenda, pack = "Combos", topics = setOf(Topic.Clock, Topic.Calendar)),
        Template("x_words_date", "Words and date", "A word clock beside the date", 4, 2, ::wordDate, pack = "Combos", topics = setOf(Topic.Clock, Topic.Date)),
        Template("x_ideas", "Ideas", "A rich note with headings, bullets and numbers", 4, 3, ::ideasBoard, pack = "Combos", topics = setOf(Topic.Notes)),
        Template("x_quiet_stack", "Quiet stack", "Hour over minutes, the date and the weather", 2, 4, ::minimalStack, pack = "Combos", topics = setOf(Topic.Clock, Topic.Date, Topic.Weather)),
        Template("x_tall_weather", "Tall weather", "City, clay sky, temperature and high and low", 2, 4, ::tallWeather, pack = "Combos", topics = setOf(Topic.Weather)),
        Template("x_habits", "Habits", "The week and a daily checklist", 4, 3, ::habitWeek, pack = "Combos", topics = setOf(Topic.Notes, Topic.Date)),
        Template("x_night", "Night", "The moon, your alarm and sunrise", 4, 2, ::sleepCard, pack = "Combos", topics = setOf(Topic.Clock, Topic.Day)),
    )
}
