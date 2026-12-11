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

    /** Starter designs offered in the "New widget" gallery. Each build makes fresh ids. */
    val gallery: List<Template> = TwelveHour.withTwins(listOf(
        Template("tilesorb", "Tiles & orb", "Time on white tiles over a dark card, with the date, weather and a time-of-day orb", 4, 2, ::tilesAndOrb, pack = "Tiles"),
        Template("tiles12h", "Tiles 12-hour", "12-hour time on tiles flush with a dark card, and an orb for morning, evening or night", 4, 2, ::tiles12h, pack = "Tiles"),
    ) + Clean.templates + Violet.templates + Combos.templates + Mix.templates + Digital.designs.map { it.template() } + LiquidGlass.designs.map { it.template() } + Mono.designs.map { it.template() } + Neon.designs.map { it.template() })

    /** The designs a fresh install starts with, in the widget list. */
    fun preinstalled(): List<WidgetProject> = listOf(tilesAndOrb(), tiles12h())

    // A blank canvas isn't a template: the gallery offers it first, with a size picker (WidgetSize.blank).

    /**
     * Light weather card with the auto weather icon, temperature, city, conditions and high/low.
     * The scene at the bottom turns grey when it rains. Swap it for your own photos, one per sky,
     * each shown by a rule (Sky = Rain, and so on).
     */
    fun weatherCard(): WidgetProject {
        val ink = Argb.hex(0xFF6D4C41)
        val card = Layer.Shape(id = newId(), name = "Card", frame = Frame(4f, 4f, 312f, 152f), shape = ShapeSpec.Rectangle(CornerRadii.all(26f)), fill = Fill.Solid(Argb.hex(0xFFFDEEE6)))
        fun t(name: String, frame: Frame, size: Float, weight: Int, align: Alignment9, vararg segs: TextSegment) = Layer.Text(
            id = newId(), name = name, frame = frame, content = segs.toList(),
            style = TextStyleSpec(size = size, weight = weight, fill = Fill.Solid(ink), align = align, autoFit = true, minSize = 9f),
        )
        val icon = weatherIcon().resizedTo(Frame(16f, 12f, 60f, 60f))
        val temp = t("Temperature", Frame(84f, 10f, 100f, 44f), 38f, 700, Alignment9.CenterStart, TextSegment.Chip(DataRef.Weather(WeatherField.Temperature)))
        val city = t("City", Frame(86f, 52f, 110f, 22f), 15f, 600, Alignment9.CenterStart, TextSegment.Chip(DataRef.Weather(WeatherField.City)))
        val sky = t("Conditions", Frame(184f, 12f, 120f, 30f), 20f, 700, Alignment9.CenterEnd, TextSegment.Chip(DataRef.Weather(WeatherField.Condition)))
        val hilo = t(
            "High / low", Frame(174f, 44f, 130f, 22f), 15f, 600, Alignment9.CenterEnd,
            TextSegment.Plain("H "), TextSegment.Chip(DataRef.Weather(WeatherField.High)), TextSegment.Plain(" / L "), TextSegment.Chip(DataRef.Weather(WeatherField.Low)),
        )
        val rainy = Condition.AnyOf(listOf(Sky.Rain, Sky.Thunder, Sky.Snow, Sky.Cloudy, Sky.Fog).map { Condition.Compare(DataRef.Weather(WeatherField.Sky), CompareOp.Equals, Operand.Text(it.name)) })
        fun grey(c: Long) = listOf(VisualRule(newId(), rainy, listOf(Effect.SetFill(Fill.Solid(Argb.hex(c))))))
        val scene = Layer.Group(
            id = newId(), name = "Scene", frame = Frame(4f, 84f, 312f, 72f), mask = ShapeSpec.Rectangle(CornerRadii(0f, 0f, 26f, 26f)),
            children = listOf(
                Layer.Shape(id = newId(), name = "Sky", frame = Frame(0f, 0f, 312f, 72f), shape = ShapeSpec.Rectangle(),
                    fill = Fill.Linear(listOf(ColorStop(0f, Argb.hex(0xFFFDEEE6)), ColorStop(1f, Argb.hex(0xFFFFE0B2))), 90f), rules = grey(0xFFE3E5EA)),
                Layer.Shape(id = newId(), name = "Far hill", frame = Frame(-30f, 22f, 200f, 90f), shape = ShapeSpec.Blob(seed = 4, lobes = 7, wobble = 0.2f), fill = Fill.Solid(Argb.hex(0xFFE0A458)), rules = grey(0xFF9AA59A)),
                Layer.Shape(id = newId(), name = "Near hill", frame = Frame(110f, 34f, 230f, 80f), shape = ShapeSpec.Blob(seed = 9, lobes = 7, wobble = 0.2f), fill = Fill.Solid(Argb.hex(0xFFC98B3F)), rules = grey(0xFF7E8C80)),
                Layer.Shape(id = newId(), name = "Sea", frame = Frame(200f, 52f, 130f, 30f), shape = ShapeSpec.Rectangle(), fill = Fill.Solid(Argb.hex(0xFF1E88E5)), rules = grey(0xFF5F7E99)),
            ),
        )
        return WidgetProject(id = newId(), name = "Weather card", layers = listOf(card, scene, icon, temp, city, sky, hilo))
    }

    /** Light-blue "your day": big date, weather, next event and the month, each with its own tap. */
    fun yourDay(): WidgetProject {
        val ink = Argb.hex(0xFF1F4E79)
        val card = Layer.Shape(id = newId(), name = "Card", frame = Frame(4f, 4f, 312f, 152f), shape = ShapeSpec.Rectangle(CornerRadii.all(26f)), fill = Fill.Solid(Argb.hex(0xFFE3EEFA)))
        fun t(name: String, frame: Frame, size: Float, weight: Int, vararg segs: TextSegment, align: Alignment9 = Alignment9.CenterStart) = Layer.Text(
            id = newId(), name = name, frame = frame, content = segs.toList(),
            style = TextStyleSpec(size = size, weight = weight, fill = Fill.Solid(ink), align = align, autoFit = true, minSize = 8f),
        )
        val day = t("Day", Frame(18f, 12f, 74f, 70f), 64f, 700, TextSegment.Chip(ClockParts.ref(ClockPart.Day, "d")))
            .copy(tapAction = TapAction.OpenSystem(SystemTarget.CalendarApp))
        val icon = weatherIcon().resizedTo(Frame(96f, 18f, 26f, 26f))
        val temp = t("Temperature", Frame(124f, 18f, 60f, 26f), 18f, 500, TextSegment.Chip(DataRef.Weather(WeatherField.Temperature)))
        val monthDay = t(
            "Month, weekday", Frame(98f, 46f, 90f, 26f), 17f, 500,
            TextSegment.Chip(ClockParts.ref(ClockPart.Month, "MMM")), TextSegment.Plain(", "), TextSegment.Chip(ClockParts.ref(ClockPart.Weekday, "EEE")),
        )
        val event = eventPill(bg = Argb.hex(0x1F1F4E79), ink = ink).resizedTo(Frame(16f, 94f, 166f, 50f))
        val year = t("Year", Frame(190f, 8f, 120f, 22f), 18f, 700, TextSegment.Chip(ClockParts.ref(ClockPart.Year)), align = Alignment9.Center)
        val grid = Layer.MonthGrid(
            id = newId(), name = "Month calendar", frame = Frame(190f, 30f, 120f, 120f),
            textFill = Fill.Solid(ink), headerFill = Fill.Solid(ink), todayFill = Fill.Solid(ink), todayTextFill = Fill.Solid(Argb.White),
            textScale = 0.55f, tapAction = TapAction.OpenSystem(SystemTarget.CalendarApp),
        )
        return WidgetProject(id = newId(), name = "Your day", layers = listOf(card, day, icon, temp, monthDay, event, year, grid))
    }

    /** Built from elements: hexagon face, 12·3·6·9, hour and minute hands, and a date dot. */
    fun hexAnalog(): WidgetProject {
        val mint = Argb.hex(0xFFDDF5E6)
        val ink = Argb.hex(0xFF2E6B47)
        val face = Layer.Shape(id = newId(), name = "Face", frame = Frame(4f, 4f, 152f, 152f, rotation = 90f), shape = ShapeSpec.Polygon(6, 10f), fill = Fill.Solid(mint))
        fun recolor(l: Layer, c: Argb): Layer = when (l) {
            is Layer.Text -> l.copy(style = l.style.copy(fill = Fill.Solid(c)))
            is Layer.Shape -> l.copy(fill = Fill.Solid(c))
            is Layer.Group -> l.copy(children = l.children.map { recolor(it, c) })
            else -> l
        }
        fun centered(l: Layer.Group) = l.copy(frame = l.frame.copy(x = 10f, y = 10f))
        val numbers = centered(recolor(Elements.dialNumbers(140f), ink) as Layer.Group)
        val hour = centered(recolor(Elements.hand(ClockHand.Hour, 140f), ink) as Layer.Group)
        val minute = centered(recolor(Elements.hand(ClockHand.Minute, 140f), Argb.hex(0xFF3C8A5B)) as Layer.Group)
        val dot = Layer.Shape(id = newId(), name = "Date dot", frame = Frame(108f, 112f, 16f, 16f), shape = ShapeSpec.Ellipse, fill = Fill.Solid(Argb.hex(0xFF3A7D96)))
        return WidgetProject(id = newId(), name = "Hex analog", width = 160f, height = 160f, gridColumns = 2, gridRows = 2, layers = listOf(face, numbers, hour, minute, dot))
    }

    /** Built from quick-settings tile elements, laid out in a 4×2 grid on a dark card. */
    fun bentoQuickSettings(): WidgetProject {
        val card = Layer.Shape(id = newId(), name = "Card", frame = Frame(4f, 4f, 312f, 152f), shape = ShapeSpec.Rectangle(CornerRadii.all(28f)), fill = Fill.Solid(Argb.hex(0xFF1B1C22)))
        val keys = listOf("qs_wifi", "qs_bt", "qs_data", "qs_torch", "qs_dnd", "qs_sound", "qs_airplane", "qs_rotate")
        val tiles = keys.mapIndexed { i, k ->
            val t = Elements.all.first { it.key == k }.build()
            t.withBase(frame = t.frame.copy(x = 18f + (i % 4) * 74f, y = 12f + (i / 4) * 72f))
        }
        return WidgetProject(id = newId(), name = "Bento quick settings", layers = listOf(card) + tiles)
    }

    /** Built from time parts: hour and minutes stacked, the weekday in red. */
    fun stackedClock(): WidgetProject {
        val card = Layer.Shape(id = newId(), name = "Card", frame = Frame(4f, 4f, 152f, 152f), shape = ShapeSpec.Rectangle(CornerRadii.all(30f)), fill = Fill.Solid(Argb.hex(0xFF1B1C22)))
        fun part(name: String, ref: DataRef, y: Float, size: Float, color: Argb, weight: Int) = Layer.Text(
            id = newId(), name = name, frame = Frame(16f, y, 128f, size * 1.1f), content = listOf(TextSegment.Chip(ref)),
            style = TextStyleSpec(size = size, weight = weight, fill = Fill.Solid(color), autoFit = true),
        )
        return WidgetProject(
            id = newId(), name = "Stacked clock", width = 160f, height = 160f, gridColumns = 2, gridRows = 2,
            layers = listOf(
                card,
                part("Hour", ClockParts.ref(ClockPart.Hour, "HH"), 18f, 52f, Argb.White, 800),
                part("Minutes", ClockParts.ref(ClockPart.Minute), 70f, 52f, Argb.White, 800),
                part("Weekday", ClockParts.ref(ClockPart.Weekday), 124f, 18f, Argb.hex(0xFFE53935), 600),
            ),
        )
    }

    /** Built from music elements: art circle, song and artist, and previous / play-pause / next. */
    fun musicBar(): WidgetProject {
        val pill = Layer.Shape(id = newId(), name = "Bar", frame = Frame(4f, 6f, 312f, 68f), shape = ShapeSpec.Pill, fill = Fill.Solid(Argb.hex(0xFF1B1C22)))
        val art = Elements.albumArt(52f, round = true).let { it.withBase(frame = it.frame.copy(x = 14f, y = 14f)) }
        fun el(key: String) = Elements.all.first { it.key == key }.build()
        val song = el("song").let { (it as Layer.Text).copy(frame = Frame(76f, 16f, 110f, 26f), style = it.style.copy(size = 18f, align = Alignment9.CenterStart)) }
        val artist = el("artist").let { (it as Layer.Text).copy(frame = Frame(76f, 40f, 110f, 20f), style = it.style.copy(size = 13f, align = Alignment9.CenterStart)) }
        val prev = el("previous").resizedTo(Frame(190f, 22f, 36f, 36f))
        val play = el("playpause").resizedTo(Frame(228f, 16f, 48f, 48f))
        val next = el("next").resizedTo(Frame(278f, 22f, 36f, 36f))
        return WidgetProject(id = newId(), name = "Music bar", height = 80f, gridRows = 1, layers = listOf(pill, art, song, artist, prev, play, next))
    }

    /** Two flip cards on an olive slab: hours and minutes turn over as the time changes. */
    fun flipClock(): WidgetProject {
        val slab = Layer.Shape(
            id = newId(), name = "Slab", frame = Frame(4f, 8f, 312f, 144f), shape = ShapeSpec.Rectangle(CornerRadii.all(22f)),
            fill = Fill.Solid(Argb.hex(0xFF7A8436)), shadows = listOf(Shadow(Argb.hex(0x40000000), 0f, 4f, 12f)),
        )
        fun card(name: String, part: ClockPart, pattern: String, x: Float) =
            Elements.flipCard(name, ClockParts.ref(part, pattern), size = 130f).let { it.withBase(frame = it.frame.copy(x = x, y = 11.75f)) }
        return WidgetProject(
            id = newId(), name = "Flip clock",
            layers = listOf(slab, card("Hours", ClockPart.Hour, "HH", 14f), card("Minutes", ClockPart.Minute, "mm", 176f)),
        )
    }

    /**
     * Two white time tiles standing over the top edge of a dark card, with the date, weekday and
     * conditions under them, and a time-of-day orb with the temperature on the right.
     */
    fun tilesAndOrb(): WidgetProject {
        val card = Layer.Shape(
            id = newId(), name = "Card", frame = Frame(6f, 56f, 308f, 98f), shape = ShapeSpec.Rectangle(CornerRadii.all(12f)),
            fill = Fill.Radial(listOf(ColorStop(0f, Argb.hex(0xFF404040)), ColorStop(1f, Argb.hex(0xFF050505))), centerX = 0.42f, centerY = 0.4f, radius = 0.62f),
            shadows = listOf(Shadow(Argb.hex(0x59000000), 0f, 4f, 10f)),
        )
        val ink = Fill.Solid(Argb.hex(0xFF3C3C3C))
        fun tile(name: String, x: Float) = Layer.Shape(
            id = newId(), name = "$name tile", frame = Frame(x, 14f, 74f, 74f), shape = ShapeSpec.Rectangle(CornerRadii.all(8f)),
            fill = Fill.Solid(Argb.hex(0xFFF8F8F8)), shadows = listOf(Shadow(Argb.hex(0x33000000), 0f, 2f, 6f)),
        )
        fun digits(name: String, x: Float, pattern: String) = text(
            name, Frame(x, 14f, 74f, 74f), TextStyleSpec(size = 50f, weight = 200, fill = ink, letterSpacing = -0.02f),
            TextSegment.Chip(DataRef.Time(pattern)),
        )
        fun line(name: String, y: Float, seg: TextSegment) = text(
            name, Frame(22f, y, 164f, 18f),
            TextStyleSpec(size = 14f, weight = 400, case = TextCase.Upper, letterSpacing = 0.14f), seg,
        )
        val temp = text(
            "Temperature", Frame(196f, 122f, 100f, 26f), TextStyleSpec(size = 21f, weight = 400, letterSpacing = 0.08f),
            TextSegment.Chip(DataRef.Weather(WeatherField.Temperature)), TextSegment.Plain("C"),
        )
        return WidgetProject(
            id = newId(), name = "Tiles & orb",
            layers = listOf(
                card, tile("Hours", 22f), tile("Minutes", 112f), digits("Hours", 22f, "HH"), digits("Minutes", 112f, "mm"),
                line("Date", 92f, TextSegment.Chip(DataRef.Date("dd/MM/yyyy"))),
                line("Weekday", 112f, TextSegment.Chip(DataRef.Date("EEEE"))),
                line("Conditions", 132f, TextSegment.Chip(DataRef.Weather(WeatherField.Condition))),
                dayOrb(Frame(222f, 64f, 48f, 48f)), temp,
            ),
        )
    }

    /** The time-of-day orb ([dayPartOrb]) fitted to [frame]. */
    private fun dayOrb(frame: Frame) = dayPartOrb().let { g ->
        g.copy(frame = frame, children = g.children.map { it.withBase(frame = Frame(0f, 0f, frame.width, frame.height)) })
    }

    /**
     * 12-hour time (no AM/PM) on two tiles that sit flush with the card's left edge: the hour tile
     * has one big rounded corner, the minute tile rounds only at the bottom. The orb follows the
     * time of day.
     */
    fun tiles12h(): WidgetProject {
        val card = Layer.Shape(
            id = newId(), name = "Card", frame = Frame(6f, 50f, 308f, 104f),
            shape = ShapeSpec.Rectangle(CornerRadii(topStart = 0f, topEnd = 0f, bottomEnd = 14f, bottomStart = 14f)),
            fill = Fill.Radial(listOf(ColorStop(0f, Argb.hex(0xFF404040)), ColorStop(1f, Argb.hex(0xFF0A0A0A))), centerX = 0.48f, centerY = 0.5f, radius = 0.62f),
            shadows = listOf(Shadow(Argb.hex(0x59000000), 0f, 4f, 10f)),
        )
        val paper = Fill.Solid(Argb.hex(0xFFF8F8F8))
        val ink = Fill.Solid(Argb.hex(0xFF3C3C3C))
        val hourTile = Layer.Shape(
            id = newId(), name = "Hours tile", frame = Frame(6f, 4f, 80f, 82f),
            shape = ShapeSpec.Rectangle(CornerRadii(topStart = 14f, topEnd = 0f, bottomEnd = 5f, bottomStart = 0f)), fill = paper,
        )
        val minuteTile = Layer.Shape(
            id = newId(), name = "Minutes tile", frame = Frame(104f, 4f, 86f, 82f),
            shape = ShapeSpec.Rectangle(CornerRadii(topStart = 0f, topEnd = 0f, bottomEnd = 5f, bottomStart = 5f)), fill = paper,
        )
        fun digits(name: String, frame: Frame, pattern: String) = text(
            name, frame, TextStyleSpec(size = 60f, weight = 200, fill = ink, letterSpacing = -0.02f, autoFit = true),
            TextSegment.Chip(DataRef.Time(pattern)),
        )
        fun line(name: String, y: Float, seg: TextSegment) = text(
            name, Frame(14f, y, 164f, 20f),
            TextStyleSpec(size = 15f, weight = 400, case = TextCase.Upper, letterSpacing = 0.14f), seg,
        )
        val temp = text(
            "Temperature", Frame(196f, 120f, 116f, 28f), TextStyleSpec(size = 23f, weight = 400, letterSpacing = 0.08f),
            TextSegment.Chip(DataRef.Weather(WeatherField.Temperature)), TextSegment.Plain("C"),
        )
        return WidgetProject(
            id = newId(), name = "Tiles 12-hour",
            layers = listOf(
                card, hourTile, minuteTile,
                digits("Hours", Frame(8f, 4f, 76f, 82f), "hh"), digits("Minutes", Frame(106f, 4f, 82f, 82f), "mm"),
                line("Date", 90f, TextSegment.Chip(DataRef.Date("dd/MM/yyyy"))),
                line("Weekday", 111f, TextSegment.Chip(DataRef.Date("EEEE"))),
                line("Conditions", 132f, TextSegment.Chip(DataRef.Weather(WeatherField.Condition))),
                dayOrb(Frame(226f, 58f, 56f, 56f)), temp,
            ),
        )
    }

    fun blank() = WidgetProject(id = newId(), name = "Blank widget")

    private fun card(w: Float, h: Float, radius: Float = 28f, preset: SurfacePreset = SurfacePreset.FrostedGlass) = SurfacePresets.apply(
        Layer.Shape(id = newId(), name = "Card", frame = Frame(6f, 6f, w - 12f, h - 12f), shape = ShapeSpec.Rectangle(CornerRadii.all(radius))),
        preset,
    )

    private fun text(name: String, frame: Frame, style: TextStyleSpec, vararg segs: TextSegment) =
        Layer.Text(id = newId(), name = name, frame = frame, content = segs.toList(), style = style)

    private val dim = Fill.Solid(Argb.hex(0xB3FFFFFF))

    fun minimal12h(): WidgetProject {
        val time = text(
            "Clock", Frame(16f, 22f, 240f, 80f),
            TextStyleSpec(size = 72f, weight = 300, align = Alignment9.CenterStart, autoFit = true, letterSpacing = -0.03f),
            TextSegment.Chip(DataRef.Time("h:mm")),
        )
        val ampm = text(
            "AM/PM", Frame(250f, 40f, 60f, 30f),
            TextStyleSpec(size = 22f, weight = 600, align = Alignment9.CenterStart, fill = dim),
            TextSegment.Chip(DataRef.Time("a")),
        )
        val date = text(
            "Date", Frame(20f, 108f, 280f, 30f),
            TextStyleSpec(size = 18f, weight = 500, align = Alignment9.CenterStart, fill = dim, case = TextCase.Upper, letterSpacing = 0.12f),
            TextSegment.Chip(DataRef.Date("EEEE, MMMM d")),
        )
        return WidgetProject(id = newId(), name = "Minimal 12-hour", layers = listOf(time, ampm, date))
    }

    fun nowPlaying(): WidgetProject {
        val bg = SurfacePresets.apply(
            Layer.Shape(id = newId(), name = "Card", frame = Frame(6f, 6f, 308f, 148f), shape = ShapeSpec.Rectangle(CornerRadii.all(28f))),
            SurfacePreset.MeshGradient,
        )
        val title = text(
            "Song", Frame(24f, 22f, 272f, 40f),
            TextStyleSpec(size = 26f, weight = 700, align = Alignment9.CenterStart, autoFit = true, minSize = 14f),
            TextSegment.Chip(DataRef.NowPlaying(MediaField.Title)),
        )
        // Dimmed while paused, full strength while playing.
        val playing = VisualRule(
            newId(),
            Condition.Compare(DataRef.NowPlaying(MediaField.IsPlaying), CompareOp.Equals, Operand.Bool(true)),
            listOf(Effect.SetOpacity(1f)),
        )
        val artist = text(
            "Artist", Frame(24f, 62f, 272f, 24f),
            TextStyleSpec(size = 16f, weight = 500, align = Alignment9.CenterStart, fill = dim),
            TextSegment.Chip(DataRef.NowPlaying(MediaField.Artist)),
        ).copy(opacity = 0.6f, rules = listOf(playing))
        fun button(name: String, x: Float, glyph: String, cmd: MediaCommand, big: Boolean = false): List<Layer> {
            val size = if (big) 48f else 38f
            val y = 98f + (48f - size) / 2f
            val circle = Layer.Shape(
                id = newId(), name = "$name button", frame = Frame(x, y, size, size), shape = ShapeSpec.Ellipse,
                fill = Fill.Solid(Argb.hex(if (big) 0xFFFFFFFF else 0x40FFFFFF)), tapAction = TapAction.Media(cmd),
            )
            val label = text(
                name, Frame(x, y, size, size),
                TextStyleSpec(size = if (big) 22f else 16f, weight = 700, fill = Fill.Solid(Argb.hex(if (big) 0xFF2D3436 else 0xFFFFFFFF))),
                TextSegment.Plain(glyph),
            )
            return listOf(circle, label)
        }
        val controls = button("Previous", 24f, "⏮", MediaCommand.Previous) +
            button("Play", 72f, "⏯", MediaCommand.PlayPause, big = true) +
            button("Next", 130f, "⏭", MediaCommand.Next)
        return WidgetProject(id = newId(), name = "Now playing", layers = listOf(bg, title, artist) + controls)
    }

    fun weather(): WidgetProject {
        val bg = Layer.Shape(
            id = newId(), name = "Card", frame = Frame(6f, 6f, 148f, 148f), shape = ShapeSpec.Squircle(5f),
            fill = Fill.Linear(listOf(ColorStop(0f, Argb.hex(0xFF4F8CFF)), ColorStop(1f, Argb.hex(0xFF00CEC9))), 120f),
            shadows = listOf(Shadow(Argb.hex(0x33000000), 0f, 6f, 16f)),
        )
        val temp = text(
            "Temperature", Frame(18f, 18f, 124f, 64f),
            TextStyleSpec(size = 54f, weight = 300, align = Alignment9.CenterStart, autoFit = true),
            TextSegment.Chip(DataRef.Weather(WeatherField.Temperature)),
        )
        val sky = text(
            "Sky", Frame(20f, 84f, 120f, 24f),
            TextStyleSpec(size = 16f, weight = 600, align = Alignment9.CenterStart),
            TextSegment.Chip(DataRef.Weather(WeatherField.Condition)),
        )
        val hiLo = text(
            "High / low", Frame(20f, 110f, 120f, 22f),
            TextStyleSpec(size = 14f, weight = 500, align = Alignment9.CenterStart, fill = dim),
            TextSegment.Plain("H "), TextSegment.Chip(DataRef.Weather(WeatherField.High)),
            TextSegment.Plain("  L "), TextSegment.Chip(DataRef.Weather(WeatherField.Low)),
        )
        return WidgetProject(id = newId(), name = "Weather", width = 160f, height = 160f, gridColumns = 2, gridRows = 2, layers = listOf(bg, temp, sky, hiLo))
    }

    fun upNext(): WidgetProject {
        val bg = card(320f, 160f, preset = SurfacePreset.SoftShadowCard)
        val ink = Fill.Solid(Argb.hex(0xFF2D3436))
        val red = Fill.Solid(Argb.hex(0xFFE05555))
        val accent = Layer.Shape(id = newId(), name = "Accent", frame = Frame(24f, 28f, 6f, 104f), shape = ShapeSpec.Pill, fill = red)
        val label = text(
            "Label", Frame(44f, 26f, 250f, 22f),
            TextStyleSpec(size = 14f, weight = 700, align = Alignment9.CenterStart, fill = red, case = TextCase.Upper, letterSpacing = 0.1f),
            TextSegment.Plain("Up next"),
        )
        val title = text(
            "Event", Frame(44f, 50f, 250f, 56f),
            TextStyleSpec(size = 26f, weight = 700, align = Alignment9.CenterStart, fill = ink, autoFit = true, maxLines = 2, minSize = 14f),
            TextSegment.Chip(DataRef.Calendar(CalendarField.Title)),
        )
        val whenText = text(
            "When", Frame(44f, 108f, 250f, 24f),
            TextStyleSpec(size = 16f, weight = 500, align = Alignment9.CenterStart, fill = Fill.Solid(Argb.hex(0xFF636E72))),
            TextSegment.Chip(DataRef.Calendar(CalendarField.When)),
        )
        return WidgetProject(id = newId(), name = "Up next", layers = listOf(bg, accent, label, title, whenText))
    }

    fun batteryBar(): WidgetProject {
        val bg = card(320f, 80f, radius = 24f)
        val label = text(
            "Label", Frame(24f, 14f, 140f, 24f),
            TextStyleSpec(size = 15f, weight = 600, align = Alignment9.CenterStart, fill = dim),
            TextSegment.Plain("Battery"),
        )
        val pct = text(
            "Percent", Frame(196f, 14f, 100f, 24f),
            TextStyleSpec(size = 16f, weight = 700, align = Alignment9.CenterEnd),
            TextSegment.Chip(DataRef.Battery()),
        )
        val low = VisualRule(
            newId(), Condition.Compare(DataRef.Battery(), CompareOp.Less, Operand.Number(20.0)),
            listOf(Effect.SetFill(Fill.Solid(Argb.hex(0xFFFF5252)))),
        )
        val bar = Layer.Progress(
            id = newId(), name = "Battery bar", frame = Frame(24f, 44f, 272f, 16f),
            fill = Fill.Linear(listOf(ColorStop(0f, Argb.hex(0xFF55EFC4)), ColorStop(1f, Argb.hex(0xFF00B894))), 0f),
            rules = listOf(low),
        )
        return WidgetProject(id = newId(), name = "Battery bar", height = 80f, gridRows = 1, layers = listOf(bg, label, pct, bar))
    }

    fun dayRing(): WidgetProject {
        val bg = Layer.Shape(id = newId(), name = "Card", frame = Frame(6f, 6f, 148f, 148f), shape = ShapeSpec.Ellipse, fill = Fill.Solid(Argb.hex(0xFF15161B)))
        val ring = Layer.Progress(
            id = newId(), name = "Day ring", frame = Frame(16f, 16f, 128f, 128f),
            source = DataRef.Time("HH:mm"), min = 0f, max = 24f,
            style = ProgressStyle.Ring(thickness = 12f),
            fill = Fill.Sweep(listOf(ColorStop(0f, Argb.hex(0xFFFDCB6E)), ColorStop(1f, Argb.hex(0xFFFF7675)))),
            track = Fill.Solid(Argb.hex(0x26FFFFFF)),
        )
        val day = text(
            "Day", Frame(30f, 52f, 100f, 34f),
            TextStyleSpec(size = 26f, weight = 700, autoFit = true),
            TextSegment.Chip(DataRef.Date("EEE")),
        )
        val time = text(
            "Time", Frame(30f, 86f, 100f, 22f),
            TextStyleSpec(size = 15f, weight = 500, fill = dim),
            TextSegment.Chip(DataRef.Time("h:mm a")),
        )
        return WidgetProject(id = newId(), name = "Day ring", width = 160f, height = 160f, gridColumns = 2, gridRows = 2, layers = listOf(bg, ring, day, time))
    }
}

/** A starter design in the gallery. [build] makes a fresh copy with new ids. */
class Template(
    val key: String,
    val title: String,
    val description: String,
    val gridColumns: Int,
    val gridRows: Int,
    val build: () -> WidgetProject,
    /** The style pack it belongs to, for grouping in the gallery. */
    val pack: String = "Starters",
    /** What it shows, for the topic pages in "Build a widget". Empty = worked out from [pack]. */
    val topics: Set<Topic> = emptySet(),
)
