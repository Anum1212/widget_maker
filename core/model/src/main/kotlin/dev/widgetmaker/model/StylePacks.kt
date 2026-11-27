package dev.widgetmaker.model

import dev.widgetmaker.model.geometry.Frame

/**
 * Four style packs, each built only from ordinary elements so every piece stays editable:
 * Clay (soft and squishy), Neon (glowing tubes on midnight), Bold Pop (loud color, heavy type)
 * and Dot Matrix (monochrome with a red signal, dot type).
 */
object StylePacks {
    // ---- Shared helpers ----------------------------------------------------------------------

    private fun text(
        name: String, frame: Frame, size: Float, weight: Int, color: Argb, vararg segs: TextSegment,
        font: String? = null, align: Alignment9 = Alignment9.Center, look: TextLook = TextLook.Plain, spacing: Float = 0f,
        case: TextCase = TextCase.AsTyped,
    ): Layer.Text {
        val base = TextStyleSpec(
            font = font?.let { FontRef.BuiltIn(it) } ?: FontRef.BuiltIn(), size = size, weight = weight, fill = Fill.Solid(color),
            align = align, autoFit = true, minSize = 6f, letterSpacing = spacing, case = case,
        )
        return Layer.Text(id = newId(), name = name, frame = frame, content = segs.toList(), style = TextLooks.apply(base, look))
    }

    private fun chip(ref: DataRef) = TextSegment.Chip(ref)
    private fun plain(s: String) = TextSegment.Plain(s)

    private fun card(frame: Frame, preset: SurfacePreset, radius: Float = 32f, shape: ShapeSpec = ShapeSpec.Rectangle(CornerRadii.all(radius)), name: String = "Card") =
        SurfacePresets.apply(Layer.Shape(id = newId(), name = name, frame = frame, shape = shape), preset)

    private fun flat(frame: Frame, color: Long, radius: Float = 32f, name: String = "Card", shape: ShapeSpec = ShapeSpec.Rectangle(CornerRadii.all(radius))) =
        Layer.Shape(id = newId(), name = name, frame = frame, shape = shape, fill = Fill.Solid(Argb.hex(color)))

    private fun icon(key: String, frame: Frame, color: Long, name: String = key) =
        Layer.Icon(id = newId(), name = name, frame = frame, icon = key, fill = Fill.Solid(Argb.hex(color)))

    /** Half-circle daylight arc: the progress runs from sunrise to sunset, with the sun riding its end. */
    fun daylightArc(frame: Frame, track: Long, line: Long, sun: Long, thickness: Float = 5f, knob: Float = 16f) = Layer.Progress(
        id = newId(), name = "Daylight arc", frame = frame, source = DataRef.Sun(SunField.DayProgress), min = 0f, max = 100f,
        style = ProgressStyle.Ring(thickness = thickness, startAngle = 180f, sweep = 180f, roundCaps = true, knob = knob, knobFill = Fill.Solid(Argb.hex(sun))),
        fill = Fill.Solid(Argb.hex(line)), track = Fill.Solid(Argb.hex(track)),
    )

    private fun wordClock(frame: Frame, lit: Long, dim: Long, font: String, weight: Int, glow: Boolean = false) = Layer.WordClock(
        id = newId(), frame = frame, font = FontRef.BuiltIn(font), weight = weight,
        litFill = Fill.Solid(Argb.hex(lit)), dimFill = Fill.Solid(Argb.hex(dim)), glow = glow,
    )

    /** A clock hand that spins with the time, drawn as a pill pointing up from the dial center. */
    private fun hand(hand: ClockHand, dial: Float, length: Float, width: Float, color: Long, glow: Long? = null): Layer.Group {
        val c = dial / 2f
        val pill = Layer.Shape(
            id = newId(), name = hand.label, frame = Frame(c - width / 2f, c - length, width, length + width / 2f), shape = ShapeSpec.Pill,
            fill = Fill.Solid(Argb.hex(color)), shadows = glow?.let { listOf(Shadow(Argb.hex(it), 0f, 0f, 8f)) } ?: emptyList(),
        )
        return Layer.Group(id = newId(), name = hand.label, frame = Frame(0f, 0f, dial, dial), children = listOf(pill), spin = hand)
    }

    private fun project(name: String, w: Float, h: Float, cols: Int, rows: Int, vararg layers: Layer) =
        WidgetProject(id = newId(), name = name, width = w, height = h, gridColumns = cols, gridRows = rows, layers = layers.toList())

    private val hour = ClockParts.ref(ClockPart.Hour, "h")
    private val hour2 = ClockParts.ref(ClockPart.Hour, "HH")
    private val minute = ClockParts.ref(ClockPart.Minute)

    // ---- Clay -------------------------------------------------------------------------------

    private const val rose = 0xFF8A3D55
    private const val roseSoft = 0xB38A3D55

    /** A deep rose clay badge with a light top edge, for dates and buttons. */
    private fun clayBadge(frame: Frame, radius: Float) = Layer.Shape(
        id = newId(), name = "Badge", frame = frame, shape = ShapeSpec.Rectangle(CornerRadii.all(radius)),
        fill = Fill.Linear(listOf(ColorStop(0f, Argb.hex(0xFFF08AA6)), ColorStop(1f, Argb.hex(0xFFD9557A))), angle = 120f),
        shadows = listOf(
            Shadow(Argb.hex(0x4DB0506A), 2f, 6f, 12f),
            Shadow(Argb.hex(0x99FFFFFF), -3f, -3f, 6f, inside = true),
            Shadow(Argb.hex(0x40801030), 3f, 4f, 8f, inside = true),
        ),
    )

    fun clayTime() = project(
        "Clay Time", 320f, 160f, 4, 2,
        card(Frame(8f, 8f, 304f, 144f), SurfacePreset.Clay, 40f),
        text("Time", Frame(26f, 22f, 190f, 112f), 84f, 700, Argb.hex(rose), chip(DataRef.Time("h:mm")), font = "fredoka", align = Alignment9.CenterStart, look = TextLook.Clay),
        clayBadge(Frame(222f, 30f, 72f, 100f), 24f),
        text("Weekday", Frame(222f, 40f, 72f, 26f), 16f, 700, Argb.White, chip(ClockParts.ref(ClockPart.Weekday, "upper:EEE")), font = "fredoka"),
        text("Day", Frame(222f, 64f, 72f, 50f), 38f, 700, Argb.White, chip(ClockParts.ref(ClockPart.Day, "d")), font = "fredoka"),
    )

    fun clayHero(): WidgetProject {
        fun pill(y: Float, iconKey: String, ref: DataRef, name: String) = listOf(
            card(Frame(204f, y, 100f, 38f), SurfacePreset.Clay, 19f, name = "$name pill"),
            icon(iconKey, Frame(216f, y + 10f, 18f, 18f), rose, "$name icon"),
            text(name, Frame(238f, y + 6f, 58f, 26f), 15f, 700, Argb.hex(rose), chip(ref), font = "fredoka", align = Alignment9.CenterStart),
        )
        return project(
            "Clay Hero", 320f, 160f, 4, 2,
            card(Frame(8f, 8f, 304f, 144f), SurfacePreset.Clay, 40f),
            text("Time", Frame(24f, 18f, 170f, 88f), 70f, 700, Argb.hex(rose), chip(DataRef.Time("h:mm")), font = "fredoka", align = Alignment9.CenterStart, look = TextLook.Clay),
            text("Date", Frame(26f, 106f, 170f, 22f), 14f, 600, Argb.hex(roseSoft), chip(DataRef.Date("EEEE, d MMMM")), font = "fredoka", align = Alignment9.CenterStart),
            *(pill(18f, "sun", DataRef.Weather(WeatherField.Temperature), "Weather") + pill(61f, "battery", DataRef.Battery(BatteryField.Percent), "Battery") +
                pill(104f, "alarm", DataRef.Alarm(AlarmField.Time24), "Alarm")).toTypedArray(),
        )
    }

    fun clayDaylight() = project(
        "Clay Daylight", 160f, 160f, 2, 2,
        card(Frame(6f, 6f, 148f, 148f), SurfacePreset.Clay, 34f),
        text("Label", Frame(18f, 18f, 124f, 16f), 11f, 700, Argb.hex(roseSoft), plain("DAYLIGHT"), font = "fredoka", spacing = 0.12f),
        daylightArc(Frame(22f, 40f, 116f, 116f), 0x338A3D55, rose, 0xFFF59E0B, thickness = 6f, knob = 16f),
        text("Sunrise", Frame(14f, 104f, 66f, 22f), 16f, 700, Argb.hex(rose), chip(DataRef.Sun(SunField.Sunrise24)), font = "fredoka"),
        text("Sunset", Frame(80f, 104f, 66f, 22f), 16f, 700, Argb.hex(rose), chip(DataRef.Sun(SunField.Sunset24)), font = "fredoka"),
        text("Rise", Frame(14f, 126f, 66f, 14f), 10f, 600, Argb.hex(roseSoft), plain("RISE"), font = "fredoka"),
        text("Set", Frame(80f, 126f, 66f, 14f), 10f, 600, Argb.hex(roseSoft), plain("SET"), font = "fredoka"),
    )

    fun clayWordClock() = project(
        "Clay Word Clock", 160f, 160f, 2, 2,
        card(Frame(6f, 6f, 148f, 148f), SurfacePreset.Clay, 34f),
        wordClock(Frame(18f, 18f, 124f, 124f), rose, 0x2E8A3D55, "nunito", 800),
    )

    // ---- Neon -------------------------------------------------------------------------------

    private const val magenta = 0xFFFF3DF0
    private const val cyan = 0xFF33E6FF

    fun neonTube() = project(
        "Neon Tube", 320f, 160f, 4, 2,
        card(Frame(10f, 10f, 300f, 140f), SurfacePreset.NeonTube, 30f),
        text("Time", Frame(28f, 22f, 264f, 86f), 74f, 400, Argb.hex(magenta), chip(DataRef.Time("h:mm")), font = "tiltneon", look = TextLook.Neon),
        text("Date", Frame(28f, 108f, 264f, 24f), 16f, 400, Argb.hex(cyan), chip(DataRef.Date("EEEE, d MMMM")), font = "tiltneon", look = TextLook.Neon),
    )

    fun neonDial(): WidgetProject {
        val d = 140f
        val ring = Layer.Shape(
            id = newId(), name = "Ring", frame = Frame(10f, 10f, d, d), shape = ShapeSpec.Ellipse, fill = Fill.Solid(Argb.hex(0xF20A0820)),
            stroke = Stroke(2.5f, Fill.Solid(Argb.hex(cyan)), StrokeAlign.Inside),
            shadows = listOf(Shadow(Argb.hex(0x9933E6FF), 0f, 0f, 14f), Shadow(Argb.hex(0x6633E6FF), 0f, 0f, 10f, inside = true)),
        )
        fun at(g: Layer.Group) = g.withBase(frame = g.frame.copy(x = 10f, y = 10f))
        val center = Layer.Shape(id = newId(), name = "Center", frame = Frame(80f - 5f, 80f - 5f, 10f, 10f), shape = ShapeSpec.Ellipse, fill = Fill.Solid(Argb.hex(magenta)))
        return project(
            "Neon Dial", 160f, 160f, 2, 2, ring,
            at(Elements.dialDots(d, 12)).let { g -> (g as Layer.Group).copy(children = g.children.map { (it as? Layer.Shape)?.copy(fill = Fill.Solid(Argb.hex(cyan))) ?: it }) },
            at(hand(ClockHand.Hour, d, 36f, 6f, magenta, 0xCCFF3DF0)),
            at(hand(ClockHand.Minute, d, 54f, 4f, cyan, 0xCC33E6FF)),
            center,
        )
    }

    fun neonWordClock() = project(
        "Neon Word Clock", 160f, 160f, 2, 2,
        card(Frame(6f, 6f, 148f, 148f), SurfacePreset.NeonTube, 30f),
        wordClock(Frame(18f, 18f, 124f, 124f), magenta, 0x1FFFFFFF, "tiltneon", 400, glow = true),
    )

    fun neonWorld(): WidgetProject {
        fun city(x: Float, label: String, zone: String, color: Long) = listOf(
            text("$label label", Frame(x, 14f, 130f, 16f), 11f, 400, Argb.hex(0xB3FFFFFF), plain(label.uppercase()), font = "tiltneon", align = Alignment9.CenterStart, spacing = 0.1f),
            text("$label time", Frame(x, 30f, 130f, 36f), 28f, 400, Argb.hex(color), chip(DataRef.Time("h:mm a", zone)), font = "tiltneon", align = Alignment9.CenterStart, look = TextLook.Neon),
        )
        val divider = Layer.Shape(id = newId(), name = "Divider", frame = Frame(159f, 16f, 2f, 48f), shape = ShapeSpec.Pill, fill = Fill.Solid(Argb.hex(0x66FF3DF0)))
        return project(
            "Neon World", 320f, 80f, 4, 1,
            card(Frame(6f, 6f, 308f, 68f), SurfacePreset.NeonTube, shape = ShapeSpec.Pill),
            *(city(26f, "New York", "America/New_York", cyan) + city(176f, "Tokyo", "Asia/Tokyo", magenta)).toTypedArray(), divider,
        )
    }

    // ---- Bold Pop ---------------------------------------------------------------------------

    private const val ink = 0xFF141414
    private const val yellow = 0xFFFFD400
    private const val orange = 0xFFFF6A1F
    private const val purple = 0xFF7B4DFF

    fun popTime() = project(
        "Pop Time", 320f, 160f, 4, 2,
        flat(Frame(8f, 8f, 304f, 144f), yellow, 34f),
        text("Time", Frame(22f, 14f, 212f, 104f), 92f, 400, Argb.hex(ink), chip(DataRef.Time("h:mm")), font = "archivoblack", align = Alignment9.CenterStart, spacing = -0.03f),
        text("Date", Frame(24f, 114f, 220f, 24f), 16f, 800, Argb.hex(0xD9141414), chip(DataRef.Date("EEEE, d MMMM")), font = "outfit", align = Alignment9.CenterStart),
        Layer.Shape(id = newId(), name = "Badge", frame = Frame(232f, 18f, 70f, 70f), shape = ShapeSpec.Cookie(bumps = 12, depth = 0.1f), fill = Fill.Solid(Argb.hex(orange))),
        text("Weekday", Frame(236f, 26f, 62f, 24f), 16f, 400, Argb.White, chip(ClockParts.ref(ClockPart.Weekday, "upper:EEE")), font = "lilitaone"),
        text("Day", Frame(236f, 46f, 62f, 34f), 28f, 400, Argb.White, chip(ClockParts.ref(ClockPart.Day, "d")), font = "lilitaone"),
    )

    fun popStack() = project(
        "Pop Stack", 160f, 160f, 2, 2,
        flat(Frame(6f, 6f, 148f, 148f), purple, 30f),
        text("Hour", Frame(14f, 12f, 132f, 60f), 58f, 400, Argb.White, chip(hour2), font = "archivoblack"),
        text("Minutes", Frame(14f, 66f, 132f, 60f), 58f, 400, Argb.hex(yellow), chip(minute), font = "archivoblack"),
        text("Date", Frame(14f, 126f, 132f, 18f), 12f, 800, Argb.hex(0xD9FFFFFF), chip(DataRef.Date("EEE d MMM")), font = "outfit", case = TextCase.Upper, spacing = 0.08f),
    )

    fun popDaylight() = project(
        "Pop Daylight", 160f, 160f, 2, 2,
        flat(Frame(6f, 6f, 148f, 148f), orange, 30f),
        text("Label", Frame(18f, 16f, 124f, 16f), 11f, 800, Argb.hex(0xCC141414), plain("DAYLIGHT"), font = "outfit", align = Alignment9.CenterStart, spacing = 0.12f),
        daylightArc(Frame(22f, 40f, 116f, 116f), 0x33141414, ink, yellow, thickness = 4f, knob = 18f),
        text("Sunrise", Frame(14f, 104f, 66f, 24f), 18f, 400, Argb.hex(ink), chip(DataRef.Sun(SunField.Sunrise24)), font = "archivoblack"),
        text("Sunset", Frame(80f, 104f, 66f, 24f), 18f, 400, Argb.hex(ink), chip(DataRef.Sun(SunField.Sunset24)), font = "archivoblack"),
        text("Rise", Frame(14f, 128f, 66f, 14f), 9f, 800, Argb.hex(0xB3141414), plain("SUNRISE"), font = "outfit"),
        text("Set", Frame(80f, 128f, 66f, 14f), 9f, 800, Argb.hex(0xB3141414), plain("SUNSET"), font = "outfit"),
    )

    fun popHero(): WidgetProject {
        fun pill(y: Float, iconKey: String, ref: DataRef, name: String) = listOf(
            flat(Frame(200f, y, 104f, 36f), 0xFF2A2A2A, 18f, name = "$name pill"),
            icon(iconKey, Frame(212f, y + 9f, 18f, 18f), yellow, "$name icon"),
            text(name, Frame(236f, y + 5f, 62f, 26f), 15f, 800, Argb.White, chip(ref), font = "outfit", align = Alignment9.CenterStart),
        )
        return project(
            "Pop Hero", 320f, 160f, 4, 2,
            flat(Frame(8f, 8f, 304f, 144f), ink, 34f),
            text("Time", Frame(22f, 18f, 172f, 88f), 74f, 400, Argb.White, chip(DataRef.Time("h:mm")), font = "archivoblack", align = Alignment9.CenterStart),
            text("Date", Frame(24f, 106f, 172f, 22f), 14f, 600, Argb.hex(0xB3FFFFFF), chip(DataRef.Date("EEEE, d MMMM")), font = "outfit", align = Alignment9.CenterStart),
            *(pill(20f, "sun", DataRef.Weather(WeatherField.Temperature), "Weather") + pill(62f, "battery", DataRef.Battery(BatteryField.Percent), "Battery") +
                pill(104f, "alarm", DataRef.Alarm(AlarmField.Time24), "Alarm")).toTypedArray(),
        )
    }

    // ---- Dot Matrix -------------------------------------------------------------------------

    private const val signal = 0xFFFF2D2D

    fun ledBoard() = project(
        "LED Board", 320f, 160f, 4, 2,
        card(Frame(8f, 8f, 304f, 144f), SurfacePreset.DotMatrix, 30f),
        text("Time", Frame(22f, 16f, 276f, 94f), 88f, 800, Argb.hex(0xFFF2F2F2), chip(DataRef.Time("HH:mm")), font = "doto"),
        text("Date", Frame(22f, 110f, 276f, 28f), 22f, 800, Argb.hex(signal), chip(DataRef.Date("EEE d MMM")), font = "doto", case = TextCase.Upper, look = TextLook.Glow),
    )

    fun dotStack() = project(
        "Dot Stack", 160f, 160f, 2, 2,
        card(Frame(6f, 6f, 148f, 148f), SurfacePreset.DotMatrix, 30f),
        text("Hour", Frame(14f, 12f, 132f, 58f), 58f, 900, Argb.hex(0xFFF2F2F2), chip(hour2), font = "doto"),
        text("Minutes", Frame(14f, 66f, 132f, 58f), 58f, 900, Argb.hex(signal), chip(minute), font = "doto"),
        text("Weekday", Frame(14f, 126f, 132f, 18f), 13f, 800, Argb.hex(0xB3FFFFFF), chip(DataRef.Date("EEEE")), font = "doto", case = TextCase.Upper),
    )

    fun dotAlarm() = project(
        "Dot Alarm", 160f, 80f, 2, 1,
        card(Frame(6f, 6f, 148f, 68f), SurfacePreset.DotMatrix, 22f),
        icon("alarm", Frame(18f, 24f, 28f, 28f), signal, "Alarm icon"),
        text("Day", Frame(54f, 14f, 94f, 18f), 12f, 800, Argb.hex(0xB3FFFFFF), chip(DataRef.Alarm(AlarmField.Day)), font = "doto", align = Alignment9.CenterStart, case = TextCase.Upper),
        text("Alarm", Frame(54f, 30f, 94f, 36f), 30f, 900, Argb.hex(0xFFF2F2F2), chip(DataRef.Alarm(AlarmField.Time24)), font = "doto", align = Alignment9.CenterStart),
    )

    fun dotDayRing() = project(
        "Dot Day Ring", 160f, 160f, 2, 2,
        card(Frame(6f, 6f, 148f, 148f), SurfacePreset.DotMatrix, 30f),
        Layer.Progress(
            id = newId(), name = "Daylight ring", frame = Frame(20f, 20f, 120f, 120f), source = DataRef.Sun(SunField.DayProgress), min = 0f, max = 100f,
            style = ProgressStyle.Ring(thickness = 6f, startAngle = -90f, sweep = 360f, roundCaps = true),
            fill = Fill.Solid(Argb.hex(signal)), track = Fill.Solid(Argb.hex(0x26FFFFFF)),
        ),
        text("Time", Frame(32f, 54f, 96f, 40f), 34f, 900, Argb.hex(0xFFF2F2F2), chip(DataRef.Time("h:mm")), font = "doto"),
        text("Left", Frame(32f, 94f, 96f, 16f), 11f, 800, Argb.hex(signal), chip(DataRef.Sun(SunField.DaylightLeft)), font = "doto", case = TextCase.Upper),
    )

    val templates: List<Template> = listOf(
        Template("clay_time", "Clay Time", "Big squishy time with a date badge", 4, 2, ::clayTime, pack = "Clay"),
        Template("clay_hero", "Clay Hero", "Time and date with weather, battery and alarm pills", 4, 2, ::clayHero, pack = "Clay"),
        Template("clay_daylight", "Clay Daylight", "Sunrise to sunset arc with the sun riding it", 2, 2, ::clayDaylight, pack = "Clay"),
        Template("clay_words", "Clay Word Clock", "The time spelled out in a letter grid", 2, 2, ::clayWordClock, pack = "Clay"),
        Template("neon_tube", "Neon Tube", "Glowing time and date on a midnight panel", 4, 2, ::neonTube, pack = "Neon"),
        Template("neon_dial", "Neon Dial", "An analog dial in glowing tubes", 2, 2, ::neonDial, pack = "Neon"),
        Template("neon_words", "Neon Word Clock", "Lit words glow, the rest stays dark", 2, 2, ::neonWordClock, pack = "Neon"),
        Template("neon_world", "Neon World", "New York and Tokyo side by side", 4, 1, ::neonWorld, pack = "Neon"),
        Template("pop_time", "Pop Time", "Heavy time on yellow with a date badge", 4, 2, ::popTime, pack = "Bold Pop"),
        Template("pop_stack", "Pop Stack", "Hour over minutes on purple", 2, 2, ::popStack, pack = "Bold Pop"),
        Template("pop_daylight", "Pop Daylight", "Sunrise and sunset on orange", 2, 2, ::popDaylight, pack = "Bold Pop"),
        Template("pop_hero", "Pop Hero", "Black card with weather, battery and alarm", 4, 2, ::popHero, pack = "Bold Pop"),
        Template("dot_board", "LED Board", "Dot-matrix time with a red date", 4, 2, ::ledBoard, pack = "Dot Matrix"),
        Template("dot_stack", "Dot Stack", "Hour over minutes in dots", 2, 2, ::dotStack, pack = "Dot Matrix"),
        Template("dot_alarm", "Dot Alarm", "Your next alarm", 2, 1, ::dotAlarm, pack = "Dot Matrix"),
        Template("dot_ring", "Dot Day Ring", "The day's daylight as a red ring", 2, 2, ::dotDayRing, pack = "Dot Matrix"),
    )
}
