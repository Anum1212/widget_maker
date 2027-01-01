package dev.widgetmaker.model

import dev.widgetmaker.model.geometry.Frame
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// ---- Clock and calendar parts ----------------------------------------------------------------

/** One piece of the time or date, as its own element. */
enum class ClockPart(val label: String) {
    Hour("Hour"), Minute("Minutes"), Second("Seconds"), AmPm("AM / PM"),
    Weekday("Weekday"), Day("Day"), Month("Month"), Year("Year"), DayPart("Part of day"),
}

/** A format for a [ClockPart]. [pattern] goes into DataRef.Time or DataRef.Date (see DataFormat.dateTime). */
data class PartFormat(val pattern: String, val label: String)

object ClockParts {
    val formats: Map<ClockPart, List<PartFormat>> = mapOf(
        ClockPart.Hour to listOf(
            PartFormat("h", "12-hour"), PartFormat("hh", "12-hour, 2 digits"),
            PartFormat("H", "24-hour"), PartFormat("HH", "24-hour, 2 digits"),
            PartFormat("digit:hh:0", "First digit (12h)"), PartFormat("digit:hh:1", "Second digit (12h)"),
            PartFormat("digit:HH:0", "First digit (24h)"), PartFormat("digit:HH:1", "Second digit (24h)"),
        ),
        ClockPart.Minute to listOf(
            PartFormat("mm", "2 digits"), PartFormat("m", "No leading zero"),
            PartFormat("digit:mm:0", "First digit"), PartFormat("digit:mm:1", "Second digit"),
        ),
        ClockPart.Second to listOf(
            PartFormat("ss", "2 digits"), PartFormat("s", "No leading zero"),
            PartFormat("digit:ss:0", "First digit"), PartFormat("digit:ss:1", "Second digit"),
        ),
        ClockPart.AmPm to listOf(
            PartFormat("a", "AM / PM"), PartFormat("lower:a", "am / pm"),
            PartFormat("initial:a", "A / P"), PartFormat("lower:initial:a", "a / p"),
        ),
        ClockPart.Weekday to listOf(
            PartFormat("EEEE", "Full name"), PartFormat("EEE", "Short name"),
            PartFormat("two:EEEE", "Two letters"), PartFormat("initial:EEEE", "First letter"),
            PartFormat("upper:EEEE", "Full name, capitals"), PartFormat("upper:EEE", "Short name, capitals"),
            PartFormat("e", "Number (1–7)"),
        ),
        ClockPart.Day to listOf(
            PartFormat("d", "Number"), PartFormat("dd", "2 digits"), PartFormat("ord:d", "With suffix"), PartFormat("ord:s", "Suffix only"),
            PartFormat("digit:dd:0", "First digit"), PartFormat("digit:dd:1", "Second digit"),
            PartFormat("D", "Day of the year"), PartFormat("w", "Week of the year"),
        ),
        ClockPart.Month to listOf(
            PartFormat("MMMM", "Full name"), PartFormat("MMM", "Short name"), PartFormat("initial:MMMM", "First letter"),
            PartFormat("upper:MMMM", "Full name, capitals"), PartFormat("upper:MMM", "Short name, capitals"),
            PartFormat("M", "Number"), PartFormat("MM", "2 digits"),
        ),
        ClockPart.Year to listOf(PartFormat("yyyy", "Full"), PartFormat("yy", "Short"), PartFormat("2k:yy", "2K style")),
        ClockPart.DayPart to listOf(
            PartFormat("daypart", "Morning … Night"), PartFormat("lower:daypart", "morning … night"), PartFormat("upper:daypart", "MORNING … NIGHT"),
            PartFormat("daypct", "% of the day gone"),
        ),
    )

    private val timeParts = setOf(ClockPart.Hour, ClockPart.Minute, ClockPart.Second, ClockPart.AmPm, ClockPart.DayPart)

    fun ref(part: ClockPart, pattern: String = formats.getValue(part).first().pattern): DataRef =
        if (part in timeParts) DataRef.Time(pattern) else DataRef.Date(pattern)

    /** Which part a chip is, if it's a single part (null for combined formats like "EEE, MMM d"). */
    fun partOf(ref: DataRef): ClockPart? {
        val pattern = when (ref) {
            is DataRef.Time -> DataFormat.splitShift(ref.pattern).second
            is DataRef.Date -> DataFormat.splitShift(ref.pattern).second
            else -> return null
        }
        return formats.entries.firstOrNull { (_, list) -> list.any { it.pattern == pattern } }?.key
    }
}

// ---- Element library ---------------------------------------------------------------------------

enum class ElementCategory(val label: String) {
    Time("Time"), Date("Date"), Weather("Weather"), Calendar("Calendar"), Notes("Notes"), Music("Music"), Phone("Phone"), Sound("Sound"), System("Quick settings"), Clock("Clock face"), Glass("Glass"), Art("Art icons"), Icons("Icons"),
}

/** A ready-made piece the user drops onto the canvas. [build] makes a fresh layer at the origin. */
class Element(val key: String, val label: String, val category: ElementCategory, val build: () -> Layer)

object Elements {
    private val white = Fill.Solid(Argb.White)
    private val red = Argb.hex(0xFFE53935)
    private val tile = Argb.hex(0xFF2A2B33)

    private fun bar(name: String, f: DeviceField, color: Long) = Layer.Progress(
        id = newId(), name = name, frame = Frame(0f, 0f, 200f, 8f), source = DataRef.Device(f),
        fill = Fill.Solid(Argb.hex(color)), track = Fill.Solid(Argb.hex(0x33FFFFFF)),
    )

    private fun text(name: String, w: Float, h: Float, size: Float, vararg segs: TextSegment, weight: Int = 700, fill: Fill = white) =
        Layer.Text(id = newId(), name = name, frame = Frame(0f, 0f, w, h), content = segs.toList(), style = TextStyleSpec(size = size, weight = weight, fill = fill, autoFit = true, minSize = 6f))

    private fun part(part: ClockPart, w: Float, h: Float, size: Float, pattern: String? = null) =
        text(part.label, w, h, size, TextSegment.Chip(pattern?.let { ClockParts.ref(part, it) } ?: ClockParts.ref(part)))

    /** A round play / pause button that shows ▶ while paused and ❚❚ while playing. */
    fun playPauseButton(size: Float = 56f, bg: Argb = red, fg: Argb = Argb.White): Layer.Group {
        val playing = Condition.Compare(DataRef.NowPlaying(MediaField.IsPlaying), CompareOp.Equals, Operand.Bool(true))
        val b = iconButton("Play / pause", "play", TapAction.Media(MediaCommand.PlayPause), size, bg, fg)
        val playIcon = (b.children[1] as Layer.Icon).copy(rules = listOf(VisualRule(newId(), playing, listOf(Effect.SetVisible(false)))))
        val pauseIcon = (b.children[1] as Layer.Icon).copy(id = newId(), name = "Pause icon", icon = "pause", visible = false, rules = listOf(VisualRule(newId(), playing, listOf(Effect.SetVisible(true)))))
        return b.copy(children = listOf(b.children[0], playIcon, pauseIcon))
    }

    /**
     * Time played, song bar and time left ("1:24 ━━━━ -2:36") in a [w]×[h] row. Tapping the row opens
     * the slider popup, since home-screen widgets can't be dragged.
     */
    fun songTimeline(
        w: Float = 220f, h: Float = 16f, text: Argb = Argb.White, dim: Argb = Argb.hex(0xB3FFFFFF),
        fill: Fill = Fill.Solid(Argb.White), track: Fill = Fill.Solid(Argb.hex(0x33FFFFFF)), size: Float = 10f,
        font: FontRef = FontRef.BuiltIn("inter"), barHeight: Float = 3f,
    ): Layer.Group {
        val label = size * 3.4f
        fun time(name: String, x: Float, field: MediaField, color: Argb, align: Alignment9) = Layer.Text(
            id = newId(), name = name, frame = Frame(x, 0f, label, h), content = listOf(TextSegment.Chip(DataRef.NowPlaying(field))),
            style = TextStyleSpec(font = font, size = size, weight = 600, fill = Fill.Solid(color), align = align, autoFit = true, minSize = 6f),
        )
        return Layer.Group(
            id = newId(), name = "Song timeline", frame = Frame(0f, 0f, w, h), tapAction = TapAction.Seek,
            children = listOf(
                time("Time played", 0f, MediaField.Position, text, Alignment9.CenterStart),
                Layer.Progress(
                    id = newId(), name = "Song progress", frame = Frame(label + 4f, (h - barHeight) / 2f, w - label * 2 - 8f, barHeight),
                    source = DataRef.NowPlaying(MediaField.Progress), fill = fill, track = track,
                ),
                time("Time left", w - label, MediaField.Remaining, dim, Alignment9.CenterEnd),
            ),
        )
    }

    /** "Up next: …" from the playing app's queue; hidden when the app doesn't share one. */
    fun upNext(w: Float = 200f, h: Float = 16f, size: Float = 11f, color: Argb = Argb.hex(0x99FFFFFF), font: FontRef = FontRef.BuiltIn("inter")) = Layer.Text(
        id = newId(), name = "Up next", frame = Frame(0f, 0f, w, h),
        content = listOf(TextSegment.Plain("Up next: "), TextSegment.Chip(DataRef.NowPlaying(MediaField.UpNext))),
        style = TextStyleSpec(font = font, size = size, weight = 500, fill = Fill.Solid(color), align = Alignment9.CenterStart, autoFit = true, minSize = 6f, maxLines = 1),
        rules = listOf(VisualRule(newId(), Condition.Compare(DataRef.NowPlaying(MediaField.UpNext), CompareOp.Equals, Operand.Text("")), listOf(Effect.SetVisible(false)))),
    )

    /** "AQI 152 Unhealthy" in a pill colored by the US AQI band. Grey with "AQI —" until a reading arrives. */
    fun aqiPill(w: Float = 120f, h: Float = 24f, size: Float = 11f, font: FontRef = FontRef.BuiltIn("inter")): Layer.Group {
        val aqi = DataRef.Weather(WeatherField.Aqi)
        val bands = AqiBand.entries.zipWithNext { prev, band -> band to prev.upTo + 1 }.let { listOf(AqiBand.Good to 0) + it }
        fun rules(effect: (AqiBand) -> Effect) = bands.map { (band, from) ->
            VisualRule(newId(), Condition.Compare(aqi, CompareOp.GreaterOrEqual, Operand.Number(from.toDouble())), listOf(effect(band)))
        }
        return Layer.Group(
            id = newId(), name = "Air quality", frame = Frame(0f, 0f, w, h),
            children = listOf(
                Layer.Shape(
                    id = newId(), name = "Air quality pill", frame = Frame(0f, 0f, w, h), shape = ShapeSpec.Pill,
                    fill = Fill.Solid(Argb.hex(0xFFB0B4BA)), rules = rules { Effect.SetFill(Fill.Solid(Argb.hex(it.color))) },
                ),
                Layer.Text(
                    id = newId(), name = "Air quality", frame = Frame(h * 0.4f, 0f, w - h * 0.8f, h),
                    content = listOf(TextSegment.Plain("AQI "), TextSegment.Chip(aqi), TextSegment.Plain("  "), TextSegment.Chip(DataRef.Weather(WeatherField.AqiLevel))),
                    style = TextStyleSpec(font = font, size = size, weight = 700, fill = Fill.Solid(Argb.hex(0xFF2A2D33)), autoFit = true, minSize = 6f, maxLines = 1),
                    rules = rules { Effect.SetFill(Fill.Solid(Argb.hex(it.ink))) },
                ),
            ),
        )
    }

    /** Humidity, wind and rain now in one row, each with a small icon ("62%  11 km/h  0.0 mm"). */
    fun weatherMetrics(
        w: Float = 210f, h: Float = 16f, size: Float = 11f, color: Argb = Argb.White, iconColor: Argb = color,
        font: FontRef = FontRef.BuiltIn("inter"),
    ): Layer.Group {
        val each = w / 3f
        val items = listOf("drop" to WeatherField.Humidity, "wind" to WeatherField.Wind, "umbrella" to WeatherField.Precipitation)
        return Layer.Group(
            id = newId(), name = "Humidity, wind and rain", frame = Frame(0f, 0f, w, h),
            children = items.flatMapIndexed { i, (icon, field) ->
                val x = i * each
                val s = h * 0.8f
                listOf(
                    Layer.Icon(id = newId(), name = "${DataRef.Weather(field).label} icon", frame = Frame(x, (h - s) / 2f, s, s), icon = icon, fill = Fill.Solid(iconColor)),
                    Layer.Text(
                        id = newId(), name = DataRef.Weather(field).label, frame = Frame(x + s + 3f, 0f, each - s - 5f, h),
                        content = listOf(TextSegment.Chip(DataRef.Weather(field))),
                        style = TextStyleSpec(font = font, size = size, weight = 600, fill = Fill.Solid(color), align = Alignment9.CenterStart, autoFit = true, minSize = 6f, maxLines = 1),
                    ),
                )
            },
        )
    }

    /** A round button: colored circle plus an icon, with a tap action on the whole group. */
    fun iconButton(name: String, icon: String, action: TapAction?, size: Float = 56f, bg: Argb = tile, fg: Argb = Argb.White): Layer.Group {
        val inset = size * 0.26f
        return Layer.Group(
            id = newId(), name = name, frame = Frame(0f, 0f, size, size), tapAction = action,
            children = listOf(
                Layer.Shape(id = newId(), name = "$name background", frame = Frame(0f, 0f, size, size), shape = ShapeSpec.Ellipse, fill = Fill.Solid(bg)),
                Layer.Icon(id = newId(), name = "$name icon", frame = Frame(inset, inset, size - inset * 2, size - inset * 2), icon = icon, fill = Fill.Solid(fg)),
            ),
        )
    }

    /**
     * A quick-settings tile: rounded square plus an icon. The square turns red while [state] is on,
     * and a tap opens [target]'s settings (or runs [action]).
     */
    private fun quickTile(name: String, icon: String, state: DeviceField?, target: SystemTarget?, action: TapAction? = null): Layer.Group {
        val s = 64f
        val bg = Layer.Shape(
            id = newId(), name = "$name tile", frame = Frame(0f, 0f, s, s), shape = ShapeSpec.Rectangle(CornerRadii.all(20f)), fill = Fill.Solid(tile),
            rules = if (state == null) emptyList() else listOf(
                VisualRule(newId(), Condition.Compare(DataRef.Device(state), CompareOp.Equals, Operand.Bool(true)), listOf(Effect.SetFill(Fill.Solid(red)))),
            ),
        )
        return Layer.Group(
            id = newId(), name = name, frame = Frame(0f, 0f, s, s),
            tapAction = action ?: target?.let { TapAction.OpenSystem(it) },
            children = listOf(bg, Layer.Icon(id = newId(), name = "$name icon", frame = Frame(18f, 18f, 28f, 28f), icon = icon, fill = white)),
        )
    }


    /**
     * A flip-clock card: a rounded card, the value, a hinge line and two side clips. It flips over
     * whenever its value changes ([Layer.Group.flip]). Change the text's chip to flip anything.
     */
    fun flipCard(
        name: String, ref: DataRef, size: Float = 120f,
        card: Argb = Argb.hex(0xFFF2F2D8), ink: Argb = Argb.hex(0xFF6E7A2C), hinge: Argb = Argb.hex(0xFF6E7A2C),
    ): Layer.Group {
        val h = size * 1.05f
        val digits = Layer.Text(
            id = newId(), name = name, frame = Frame(0f, 0f, size, h), content = listOf(TextSegment.Chip(ref)),
            style = TextStyleSpec(size = size * 0.72f, weight = 800, fill = Fill.Solid(ink), autoFit = true, minSize = 8f, letterSpacing = -0.02f),
        )
        val clip = Argb.hex(0xFFD6D9A8)
        return Layer.Group(
            id = newId(), name = "$name card", frame = Frame(0f, 0f, size, h), flip = true,
            children = listOf(
                Layer.Shape(id = newId(), name = "Card", frame = Frame(0f, 0f, size, h), shape = ShapeSpec.Rectangle(CornerRadii.all(size * 0.12f)), fill = Fill.Solid(card)),
                digits,
                Layer.Shape(id = newId(), name = "Hinge", frame = Frame(0f, h / 2f - 1f, size, 2f), shape = ShapeSpec.Rectangle(), fill = Fill.Solid(hinge)),
                Layer.Shape(id = newId(), name = "Left clip", frame = Frame(0f, h / 2f - size * 0.07f, size * 0.06f, size * 0.14f), shape = ShapeSpec.Rectangle(CornerRadii.all(2f)), fill = Fill.Solid(clip)),
                Layer.Shape(id = newId(), name = "Right clip", frame = Frame(size * 0.94f, h / 2f - size * 0.07f, size * 0.06f, size * 0.14f), shape = ShapeSpec.Rectangle(CornerRadii.all(2f)), fill = Fill.Solid(clip)),
            ),
        )
    }
    /** The cover of the song that's playing (a music note while nothing plays). */
    fun albumArt(size: Float = 96f, round: Boolean = false) = Layer.Image(
        id = newId(), name = "Album art", frame = Frame(0f, 0f, size, size), live = LiveImage.AlbumArt,
        mask = if (round) ShapeSpec.Ellipse else null, cornerRadii = if (round) CornerRadii.Zero else CornerRadii.all(size / 6f),
    )

    /** A clock hand in a dial-sized group that spins. The hand points up from the center. */
    fun hand(hand: ClockHand, dial: Float = 140f): Layer.Group {
        val c = dial / 2f
        val (length, width, color) = when (hand) {
            ClockHand.Hour -> Triple(dial * 0.26f, 10f, Argb.White)
            ClockHand.Minute -> Triple(dial * 0.4f, 7f, Argb.hex(0xFFDDDDDD))
            ClockHand.Second -> Triple(dial * 0.44f, 2.5f, red)
        }
        val tail = if (hand == ClockHand.Second) dial * 0.1f else width / 2f
        val parts = mutableListOf<Layer>(
            Layer.Shape(
                id = newId(), name = hand.label, frame = Frame(c - width / 2f, c - length, width, length + tail),
                shape = ShapeSpec.Pill, fill = Fill.Solid(color),
            ),
        )
        if (hand == ClockHand.Second) parts += Layer.Shape(id = newId(), name = "Center", frame = Frame(c - 5f, c - 5f, 10f, 10f), shape = ShapeSpec.Ellipse, fill = Fill.Solid(red))
        return Layer.Group(id = newId(), name = hand.label, frame = Frame(0f, 0f, dial, dial), children = parts, spin = hand)
    }

    /** 12 (or 60) dots around a dial. */
    fun dialDots(dial: Float = 140f, count: Int = 12): Layer.Group {
        val c = dial / 2f
        val r = dial / 2f - 8f
        val dots = (0 until count).map { i ->
            val a = 2 * PI * i / count - PI / 2
            val big = i % (count / 4).coerceAtLeast(1) == 0
            val d = if (big) 6f else 3.5f
            Layer.Shape(
                id = newId(), name = "Dot ${i + 1}", frame = Frame(c + (r * cos(a)).toFloat() - d / 2f, c + (r * sin(a)).toFloat() - d / 2f, d, d),
                shape = ShapeSpec.Ellipse, fill = white,
            )
        }
        return Layer.Group(id = newId(), name = "Dial dots", frame = Frame(0f, 0f, dial, dial), children = dots)
    }

    /** 12, 3, 6 and 9 around a dial. */
    fun dialNumbers(dial: Float = 140f): Layer.Group {
        val s = dial * 0.22f
        val c = dial / 2f
        val inset = 4f
        fun n(v: String, x: Float, y: Float) = text(v, s, s, s * 0.8f, TextSegment.Plain(v), weight = 800).let { it.copy(frame = it.frame.copy(x = x, y = y)) }
        return Layer.Group(
            id = newId(), name = "Dial numbers", frame = Frame(0f, 0f, dial, dial),
            children = listOf(
                n("12", c - s / 2f, inset), n("3", dial - s - inset, c - s / 2f),
                n("6", c - s / 2f, dial - s - inset), n("9", inset, c - s / 2f),
            ),
        )
    }

    val all: List<Element> = buildList {
        // Time: every part on its own, plus the usual combinations.
        add(Element("hour", "Hour", ElementCategory.Time) { part(ClockPart.Hour, 90f, 72f, 64f, "HH") })
        add(Element("minute", "Minutes", ElementCategory.Time) { part(ClockPart.Minute, 90f, 72f, 64f) })
        add(Element("second", "Seconds", ElementCategory.Time) { part(ClockPart.Second, 60f, 40f, 32f) })
        add(Element("ampm", "AM / PM", ElementCategory.Time) { part(ClockPart.AmPm, 56f, 30f, 22f) })
        add(Element("colon", "Colon", ElementCategory.Time) { text("Colon", 24f, 72f, 60f, TextSegment.Plain(":")) })
        add(Element("hhmm", "Hour:Minutes", ElementCategory.Time) { text("Clock", 170f, 72f, 64f, TextSegment.Chip(DataRef.Time("HH:mm"))) })
        add(Element("clock12", "12-hour clock", ElementCategory.Time) { text("Clock 12h", 190f, 60f, 48f, TextSegment.Chip(DataRef.Time("h:mm")), TextSegment.Plain(" "), TextSegment.Chip(DataRef.Time("a"))) })
        add(Element("seconds_clock", "With seconds", ElementCategory.Time) { text("Seconds clock", 200f, 56f, 44f, TextSegment.Chip(DataRef.Time("HH:mm:ss"))) })
        add(Element("stacked", "Stacked", ElementCategory.Time) {
            Layer.Group(
                id = newId(), name = "Stacked clock", frame = Frame(0f, 0f, 96f, 150f),
                layout = GroupLayout.AutoColumn(spacing = 0f),
                children = listOf(part(ClockPart.Hour, 96f, 72f, 68f, "HH"), part(ClockPart.Minute, 96f, 72f, 68f)),
            )
        })

        // Date parts in their default format (switch format from the chip sheet).
        add(Element("weekday", "Weekday", ElementCategory.Date) { part(ClockPart.Weekday, 160f, 36f, 28f) })
        add(Element("weekday_short", "Weekday (short)", ElementCategory.Date) { part(ClockPart.Weekday, 80f, 36f, 28f, "upper:EEE") })
        add(Element("day", "Day", ElementCategory.Date) { part(ClockPart.Day, 70f, 60f, 48f, "dd") })
        add(Element("day_ord", "Day (26th)", ElementCategory.Date) { part(ClockPart.Day, 90f, 44f, 34f, "ord:d") })
        add(Element("month", "Month", ElementCategory.Date) { part(ClockPart.Month, 150f, 36f, 28f) })
        add(Element("month_short", "Month (short)", ElementCategory.Date) { part(ClockPart.Month, 80f, 36f, 28f, "upper:MMM") })
        add(Element("year", "Year", ElementCategory.Date) { part(ClockPart.Year, 90f, 36f, 28f) })
        add(Element("full_date", "Full date", ElementCategory.Date) { text("Date", 240f, 32f, 22f, TextSegment.Chip(DataRef.Date("EEEE, MMMM d")), weight = 500) })
        add(Element("day_suffix", "Day suffix (th)", ElementCategory.Date) { part(ClockPart.Day, 40f, 30f, 22f, "ord:s") })
        add(Element("custom_date", "Custom date (dd/MM/yy)", ElementCategory.Date) { text("Custom date", 150f, 32f, 24f, TextSegment.Chip(DataRef.Date("dd/MM/yy")), weight = 500) })
        // Date math: any date or time chip can be moved by days, hours or minutes in its chip sheet.
        add(Element("tomorrow", "Tomorrow", ElementCategory.Date) { part(ClockPart.Weekday, 160f, 36f, 28f, "shift:+1d:EEEE") })
        add(Element("yesterday", "Yesterday", ElementCategory.Date) { part(ClockPart.Weekday, 160f, 36f, 28f, "shift:-1d:EEEE") })
        add(Element("tomorrow_short", "Tomorrow (short)", ElementCategory.Date) { part(ClockPart.Weekday, 70f, 36f, 28f, "shift:+1d:EEE") })
        add(Element("yesterday_short", "Yesterday (short)", ElementCategory.Date) { part(ClockPart.Weekday, 70f, 36f, 28f, "shift:-1d:EEE") })
        add(Element("day_plus2", "Day after tomorrow", ElementCategory.Date) { part(ClockPart.Weekday, 160f, 36f, 28f, "shift:+2d:EEEE") })
        add(Element("week_names", "Next 5 day names", ElementCategory.Date) {
            Layer.Group(
                id = newId(), name = "Next 5 days", frame = Frame(0f, 0f, 260f, 28f), layout = GroupLayout.AutoRow(spacing = 4f),
                children = (0..4).map { i -> text(if (i == 0) "Today" else "Day +$i", 48f, 28f, 16f, TextSegment.Chip(DataRef.Date(DataFormat.withShift("EEE", i.toLong(), 'd'))), weight = 600) },
            )
        })
        add(Element("hour_plus", "Hour + 1", ElementCategory.Time) { part(ClockPart.Hour, 90f, 72f, 64f, "shift:+1h:HH") })
        add(Element("minute_plus", "Minutes + 15", ElementCategory.Time) { part(ClockPart.Minute, 90f, 72f, 64f, "shift:+15m:mm") })
        add(Element("daypart", "Part of day", ElementCategory.Time) { part(ClockPart.DayPart, 180f, 36f, 28f) })
        add(Element("daypct", "% of the day", ElementCategory.Time) { text("Day gone", 160f, 30f, 20f, TextSegment.Chip(ClockParts.ref(ClockPart.DayPart, "daypct")), TextSegment.Plain("% of the day"), weight = 500) })

        // Weather: the icon switches by itself with the sky (sun, clouds, rain, storm, snow).
        add(Element("weather_icon", "Weather icon", ElementCategory.Weather) { weatherIcon() })
        add(Element("forecast_day", "Forecast day", ElementCategory.Weather) {
            val art = weatherArt(IconStyle.Flat, 1).let { g -> g.copy(frame = Frame(0f, 0f, 40f, 40f), children = g.children.map { it.withBase(frame = Frame(0f, 0f, 40f, 40f)) }) }
            Layer.Group(
                id = newId(), name = "Forecast day", frame = Frame(0f, 0f, 60f, 100f), layout = GroupLayout.AutoColumn(spacing = 4f),
                children = listOf(
                    text("Day", 60f, 20f, 15f, TextSegment.Chip(DataRef.Date("shift:+1d:EEE")), weight = 600),
                    art,
                    text("High", 60f, 22f, 17f, TextSegment.Chip(DataRef.Weather(WeatherField.High, day = 1)), weight = 600),
                ),
            )
        })
        add(Element("sun", "Sun", ElementCategory.Weather) { sun(56f) })
        add(Element("temp", "Temperature", ElementCategory.Weather) { text("Temperature", 90f, 56f, 48f, TextSegment.Chip(DataRef.Weather(WeatherField.Temperature))) })
        add(Element("sky_words", "Conditions", ElementCategory.Weather) { text("Conditions", 160f, 32f, 24f, TextSegment.Chip(DataRef.Weather(WeatherField.Condition))) })
        add(Element("city", "City", ElementCategory.Weather) { text("City", 140f, 28f, 20f, TextSegment.Chip(DataRef.Weather(WeatherField.City)), weight = 600) })
        add(Element("hilo", "High / low", ElementCategory.Weather) {
            text(
                "High / low", 150f, 28f, 20f,
                TextSegment.Plain("H "), TextSegment.Chip(DataRef.Weather(WeatherField.High)),
                TextSegment.Plain(" / L "), TextSegment.Chip(DataRef.Weather(WeatherField.Low)),
            )
        })
        add(Element("aqi", "Air quality", ElementCategory.Weather) { aqiPill() })
        add(Element("weather_metrics", "Humidity, wind, rain", ElementCategory.Weather) { weatherMetrics() })
        add(Element("humidity", "Humidity", ElementCategory.Weather) { text("Humidity", 90f, 28f, 20f, TextSegment.Chip(DataRef.Weather(WeatherField.Humidity))) })
        add(Element("wind", "Wind", ElementCategory.Weather) { text("Wind", 120f, 28f, 20f, TextSegment.Chip(DataRef.Weather(WeatherField.Wind))) })
        add(Element("rain_chance", "Chance of rain", ElementCategory.Weather) { text("Chance of rain", 90f, 28f, 20f, TextSegment.Chip(DataRef.Weather(WeatherField.RainChance))) })
        add(Element("pm", "PM2.5 / PM10", ElementCategory.Weather) {
            text(
                "PM2.5 / PM10", 190f, 28f, 16f,
                TextSegment.Plain("PM2.5 "), TextSegment.Chip(DataRef.Weather(WeatherField.Pm25)),
                TextSegment.Plain("  PM10 "), TextSegment.Chip(DataRef.Weather(WeatherField.Pm10)),
                weight = 600,
            )
        })

        // Calendar: month grid, big date pieces and the next event.
        add(Element("month_grid", "Month calendar", ElementCategory.Calendar) {
            Layer.MonthGrid(id = newId(), name = "Month calendar", frame = Frame(0f, 0f, 168f, 140f))
        })
        add(Element("year_title", "Year", ElementCategory.Calendar) { part(ClockPart.Year, 90f, 34f, 28f) })
        add(Element("date_stack", "21 Thu May", ElementCategory.Calendar) { dateStack() })
        add(Element("event_pill", "Next event", ElementCategory.Calendar) { eventPill() })
        add(Element("event_title", "Event title", ElementCategory.Calendar) { text("Event", 180f, 26f, 18f, TextSegment.Chip(DataRef.Calendar(CalendarField.Title)), weight = 600) })
        add(Element("event_time", "Event time", ElementCategory.Calendar) { text("Event time", 70f, 24f, 16f, TextSegment.Chip(DataRef.Calendar(CalendarField.StartTime24)), weight = 600) })
        add(Element("event_when", "Starts in", ElementCategory.Calendar) { text("Starts in", 110f, 24f, 16f, TextSegment.Chip(DataRef.Calendar(CalendarField.When)), weight = 500) })

        // Music: buttons are icon groups with media tap actions; text and progress follow the playing song.
        add(Element("play", "Play button", ElementCategory.Music) { iconButton("Play", "play", TapAction.Media(MediaCommand.PlayPause), bg = red) })
        add(Element("pause", "Pause button", ElementCategory.Music) { iconButton("Pause", "pause", TapAction.Media(MediaCommand.PlayPause), bg = red) })
        add(Element("playpause", "Play / pause", ElementCategory.Music) { playPauseButton() })
        add(Element("previous", "Back button", ElementCategory.Music) { iconButton("Previous", "previous", TapAction.Media(MediaCommand.Previous)) })
        add(Element("next", "Next button", ElementCategory.Music) { iconButton("Next", "next", TapAction.Media(MediaCommand.Next)) })
        add(Element("back10", "Back 10 seconds", ElementCategory.Music) { iconButton("Back 10 seconds", "back10", TapAction.Media(MediaCommand.Back10)) })
        add(Element("forward10", "Forward 10 seconds", ElementCategory.Music) { iconButton("Forward 10 seconds", "forward10", TapAction.Media(MediaCommand.Forward10)) })
        add(Element("song_timeline", "Song time and bar", ElementCategory.Music) { songTimeline() })
        add(Element("lyric", "Lyric line", ElementCategory.Music) { text("Lyric", 240f, 24f, 15f, TextSegment.Chip(DataRef.NowPlaying(MediaField.LyricOrArtist)), weight = 500) })
        add(Element("up_next", "Up next", ElementCategory.Music) { upNext() })
        add(Element("music_app", "Music app", ElementCategory.Music) { text("Music app", 140f, 18f, 12f, TextSegment.Chip(DataRef.NowPlaying(MediaField.App)), weight = 600, fill = Fill.Solid(Argb.hex(0x99FFFFFF))) })
        add(Element("time_left", "Time left", ElementCategory.Music) { text("Time left", 60f, 20f, 13f, TextSegment.Chip(DataRef.NowPlaying(MediaField.Remaining)), weight = 500) })
        add(Element("vol_up", "Volume up", ElementCategory.Music) { iconButton("Volume up", "volume_up", TapAction.Media(MediaCommand.VolumeUp), size = 44f) })
        add(Element("vol_down", "Volume down", ElementCategory.Music) { iconButton("Volume down", "volume_down", TapAction.Media(MediaCommand.VolumeDown), size = 44f) })
        add(Element("mute", "Mute", ElementCategory.Music) { iconButton("Mute", "mute", TapAction.Media(MediaCommand.Mute), size = 44f) })
        add(Element("album_art", "Album art", ElementCategory.Music) { albumArt() })
        add(Element("song", "Song title", ElementCategory.Music) { text("Song", 200f, 32f, 24f, TextSegment.Chip(DataRef.NowPlaying(MediaField.Title))) })
        add(Element("artist", "Artist", ElementCategory.Music) { text("Artist", 200f, 24f, 16f, TextSegment.Chip(DataRef.NowPlaying(MediaField.Artist)), weight = 500, fill = Fill.Solid(Argb.hex(0xB3FFFFFF))) })
        add(Element("album", "Album", ElementCategory.Music) { text("Album", 200f, 24f, 16f, TextSegment.Chip(DataRef.NowPlaying(MediaField.Album)), weight = 500) })
        add(Element("elapsed", "Song time", ElementCategory.Music) { text("Song time", 60f, 20f, 13f, TextSegment.Chip(DataRef.NowPlaying(MediaField.Position)), weight = 500) })
        add(Element("length", "Song length", ElementCategory.Music) { text("Song length", 60f, 20f, 13f, TextSegment.Chip(DataRef.NowPlaying(MediaField.Duration)), weight = 500) })
        add(Element("song_bar", "Song progress", ElementCategory.Music) {
            Layer.Progress(
                id = newId(), name = "Song progress", frame = Frame(0f, 0f, 200f, 6f), source = DataRef.NowPlaying(MediaField.Progress),
                fill = Fill.Solid(red), track = Fill.Solid(Argb.hex(0x40FFFFFF)),
            )
        })

        // Quick settings tiles: red while the setting is on, tap opens its settings.
        add(Element("qs_wifi", "Wi-Fi", ElementCategory.System) { quickTile("Wi-Fi", "wifi", DeviceField.WifiOn, SystemTarget.Wifi) })
        add(Element("qs_bt", "Bluetooth", ElementCategory.System) { quickTile("Bluetooth", "bluetooth", DeviceField.BluetoothOn, SystemTarget.Bluetooth) })
        add(Element("qs_data", "Mobile data", ElementCategory.System) { quickTile("Mobile data", "data", null, SystemTarget.MobileData) })
        add(Element("qs_torch", "Flashlight", ElementCategory.System) { quickTile("Flashlight", "flashlight", null, null, TapAction.Flashlight) })
        add(Element("qs_dnd", "Do Not Disturb", ElementCategory.System) { quickTile("Do Not Disturb", "dnd", DeviceField.DoNotDisturb, SystemTarget.DoNotDisturb) })
        add(Element("qs_sound", "Sound", ElementCategory.System) { quickTile("Sound", "volume_up", null, SystemTarget.Volume) })
        add(Element("qs_airplane", "Airplane", ElementCategory.System) { quickTile("Airplane", "airplane", DeviceField.AirplaneOn, SystemTarget.Airplane) })
        add(Element("qs_rotate", "Auto-rotate", ElementCategory.System) { quickTile("Auto-rotate", "rotate", DeviceField.AutoRotate, SystemTarget.Display) })
        add(Element("qs_location", "Location", ElementCategory.System) { quickTile("Location", "location", DeviceField.LocationOn, SystemTarget.Location) })
        add(Element("qs_alarm", "Alarm", ElementCategory.System) { quickTile("Alarm", "alarm", null, SystemTarget.Alarms) })
        add(Element("qs_saver", "Battery saver", ElementCategory.System) { quickTile("Battery saver", "battery", DeviceField.BatterySaver, SystemTarget.BatterySaver) })
        add(Element("qs_dark", "Dark theme", ElementCategory.System) { quickTile("Dark theme", "contrast", DeviceField.DarkMode, SystemTarget.Display) })

        // Clock face: drop several and they line up, because each is a 140×140 dial centered on the canvas.
        // Flip clock cards: each turns over when its value changes.
        add(Element("flip_hours", "Flip hours", ElementCategory.Clock) { flipCard("Hours", ClockParts.ref(ClockPart.Hour, "HH")) })
        add(Element("flip_minutes", "Flip minutes", ElementCategory.Clock) { flipCard("Minutes", ClockParts.ref(ClockPart.Minute, "mm")) })
        add(Element("flip_day", "Flip day", ElementCategory.Clock) { flipCard("Day", ClockParts.ref(ClockPart.Day, "d")) })
        // Word clock, world time, daylight, alarm and screen time.
        add(Element("word_clock", "Word clock", ElementCategory.Clock) { Layer.WordClock(id = newId(), frame = Frame(0f, 0f, 140f, 140f)) })
        add(Element("world_time", "World time", ElementCategory.Time) { text("New York time", 160f, 40f, 30f, TextSegment.Chip(DataRef.Time("h:mm a", "America/New_York"))) })
        add(Element("daylight", "Daylight arc", ElementCategory.Weather) { StylePacks.daylightArc(Frame(0f, 0f, 120f, 120f), 0x33FFFFFF, 0xFFFFFFFF, 0xFFFFC107) })
        add(Element("sunrise", "Sunrise", ElementCategory.Weather) { text("Sunrise", 120f, 32f, 22f, TextSegment.Chip(DataRef.Sun(SunField.Sunrise))) })
        add(Element("sunset", "Sunset", ElementCategory.Weather) { text("Sunset", 120f, 32f, 22f, TextSegment.Chip(DataRef.Sun(SunField.Sunset))) })
        add(Element("alarm", "Next alarm", ElementCategory.Time) { text("Alarm", 140f, 32f, 22f, TextSegment.Chip(DataRef.Alarm(AlarmField.Time))) })
        add(Element("screen_time", "Screen time", ElementCategory.System) { text("Screen time", 140f, 32f, 22f, TextSegment.Chip(DataRef.ScreenTime)) })

        // Phone: memory, storage, temperature and what it's connected to.
        fun dev(f: DeviceField) = TextSegment.Chip(DataRef.Device(f))
        val dim = Fill.Solid(Argb.hex(0xB3FFFFFF))
        add(Element("ram_used", "RAM used / total", ElementCategory.Phone) { text("RAM", 160f, 28f, 20f, dev(DeviceField.RamUsed), TextSegment.Plain(" / "), dev(DeviceField.RamTotal)) })
        add(Element("ram_pct", "RAM %", ElementCategory.Phone) { text("RAM %", 90f, 40f, 32f, dev(DeviceField.RamPercent)) })
        add(Element("ram_free", "RAM free", ElementCategory.Phone) { text("RAM free", 120f, 28f, 20f, dev(DeviceField.RamFree), TextSegment.Plain(" free"), weight = 500, fill = dim) })
        add(Element("storage_used", "Storage used / total", ElementCategory.Phone) { text("Storage", 170f, 28f, 20f, dev(DeviceField.StorageUsed), TextSegment.Plain(" / "), dev(DeviceField.StorageTotal)) })
        add(Element("storage_pct", "Storage %", ElementCategory.Phone) { text("Storage %", 90f, 40f, 32f, dev(DeviceField.StoragePercent)) })
        add(Element("storage_free", "Storage free", ElementCategory.Phone) { text("Storage free", 130f, 28f, 20f, dev(DeviceField.StorageFree), TextSegment.Plain(" free"), weight = 500, fill = dim) })
        add(Element("ram_bar", "RAM bar", ElementCategory.Phone) { bar("RAM bar", DeviceField.RamPercent, 0xFF7C9CFF) })
        add(Element("storage_bar", "Storage bar", ElementCategory.Phone) { bar("Storage bar", DeviceField.StoragePercent, 0xFF5EE0B5) })
        add(Element("phone_temp", "Phone temperature", ElementCategory.Phone) { text("Phone temperature", 90f, 40f, 32f, dev(DeviceField.PhoneTemp)) })
        add(Element("wifi_name", "Wi-Fi network", ElementCategory.Phone) { text("Wi-Fi network", 180f, 28f, 20f, dev(DeviceField.WifiName)) })
        add(Element("bt_name", "Bluetooth device", ElementCategory.Phone) { text("Bluetooth device", 180f, 28f, 20f, dev(DeviceField.BtName)) })
        add(Element("bt_battery", "Bluetooth battery", ElementCategory.Phone) { text("Bluetooth battery", 80f, 32f, 24f, dev(DeviceField.BtBattery)) })
        add(Element("bt_ring", "Earbuds battery ring", ElementCategory.Phone) {
            Layer.Group(
                id = newId(), name = "Earbuds battery", frame = Frame(0f, 0f, 64f, 64f),
                children = listOf(
                    Layer.Progress(id = newId(), name = "Earbuds ring", frame = Frame(0f, 0f, 64f, 64f), source = DataRef.Device(DeviceField.BtBattery),
                        fill = Fill.Solid(Argb.hex(0xFF5EE0B5)), track = Fill.Solid(Argb.hex(0x33FFFFFF)), style = ProgressStyle.Ring(thickness = 6f)),
                    Layer.Icon(id = newId(), name = "Earbuds icon", frame = Frame(18f, 18f, 28f, 28f), icon = "headphones", fill = white),
                ),
            )
        })
        addAll(SoundKit.elements())
        add(Element("hand_hour", "Hour hand", ElementCategory.Clock) { hand(ClockHand.Hour) })
        add(Element("hand_minute", "Minute hand", ElementCategory.Clock) { hand(ClockHand.Minute) })
        add(Element("hand_second", "Second hand", ElementCategory.Clock) { hand(ClockHand.Second) })
        add(Element("dial_dots", "Hour dots", ElementCategory.Clock) { dialDots() })
        add(Element("dial_minutes", "Minute dots", ElementCategory.Clock) { dialDots(count = 60) })
        add(Element("dial_numbers", "12 · 3 · 6 · 9", ElementCategory.Clock) { dialNumbers() })
        add(Element("dial_face", "Round face", ElementCategory.Clock) {
            Layer.Shape(id = newId(), name = "Face", frame = Frame(0f, 0f, 140f, 140f), shape = ShapeSpec.Ellipse, fill = Fill.Solid(tile))
        })

        // Neon glass: tinted see-through cards with corner glows, and soft glows to place anywhere.
        add(Element("glass_card", "Glass card", ElementCategory.Glass) { Glass.card() })
        add(Element("glass_wide", "Wide glass card", ElementCategory.Glass) { Glass.card(300f, 140f, radius = 30f) })
        add(Element("glass_circle", "Glass circle", ElementCategory.Glass) { Glass.card(140f, 140f, round = true, name = "Glass circle") })
        add(Element("glow_pink", "Pink glow", ElementCategory.Glass) { Glass.glow(Glass.pink, Frame(0f, 0f, 110f, 110f)) })
        add(Element("glow_blue", "Blue glow", ElementCategory.Glass) { Glass.glow(Glass.blue, Frame(0f, 0f, 110f, 110f)) })
        add(Element("frosted_card", "Frosted card", ElementCategory.Glass) { Glass.frosted() })
        add(Element("frosted_pill", "Frosted pill", ElementCategory.Glass) { Glass.frosted(220f, 64f, pill = true, name = "Frosted pill") })
        add(Element("frosted_red", "Red tinted glass", ElementCategory.Glass) { Glass.frosted(tint = Argb.hex(0xFFE53935), name = "Tinted glass") })

        // Notes: rich text with checklists that tick off on the home screen and scroll when long.
        add(Element("notes_check", "Checklist", ElementCategory.Notes) { NoteSamples.notes(Frame(0f, 0f, 220f, 150f), NoteSamples.checklistDoc()) })
        add(Element("notes_rich", "Rich note", ElementCategory.Notes) { NoteSamples.notes(Frame(0f, 0f, 220f, 150f), NoteSamples.richDoc()) })
        add(Element("notes_blank", "Empty note", ElementCategory.Notes) { NoteSamples.notes(Frame(0f, 0f, 220f, 120f), NoteDoc("Note")) })

        // Illustrated icons: the sky-following weather picture in every style, then each picture.
        IconStyle.entries.forEach { s ->
            add(Element("weather_art_${s.name.lowercase()}", "Weather · ${s.label}", ElementCategory.Art) { weatherArt(s).let { g -> g.copy(name = "Weather art (${s.label})") } })
        }
        add(Element("day_orb", "Time of day orb", ElementCategory.Art) { dayPartOrb() })
        add(Element("day_orb_paper", "Time of day orb · Paper cut", ElementCategory.Art) { dayPartOrb(IconStyle.Paper) })
        add(Element("moon_phase", "Moon phase", ElementCategory.Art) { moonArt() })
        (ArtIcons.all + ArtIcons.orbs + ArtIcons.moonPhases + ArtIcons.sea).forEach { a ->
            add(Element(a.key, a.label, ElementCategory.Art) { Layer.Icon(id = newId(), name = a.label, frame = Frame(0f, 0f, 64f, 64f), icon = a.key) })
        }

        // Plain icons, for decoration or your own buttons.
        IconSet.all.forEach { ic ->
            add(Element("icon_${ic.key}", ic.label, ElementCategory.Icons) { Layer.Icon(id = newId(), name = ic.label, frame = Frame(0f, 0f, 40f, 40f), icon = ic.key) })
        }
    }

    fun inCategory(c: ElementCategory) = all.filter { it.category == c }
}

// ---- Weather and calendar pieces -----------------------------------------------------------------

private fun skyIs(vararg skies: Sky): Condition {
    val each = skies.map { Condition.Compare(DataRef.Weather(WeatherField.Sky), CompareOp.Equals, Operand.Text(it.name)) }
    return if (each.size == 1) each.single() else Condition.AnyOf(each)
}

/** Hidden unless the sky is one of [skies]. */
private fun <T : Layer> T.onlyWhen(vararg skies: Sky): Layer =
    withBase(visible = false).withRules(listOf(VisualRule(newId(), skyIs(*skies), listOf(Effect.SetVisible(true)))))

/** A scalloped yellow sun with an orange rim, like Material 3's weather art. */
fun sun(size: Float, x: Float = 0f, y: Float = 0f) = Layer.Shape(
    id = newId(), name = "Sun", frame = Frame(x, y, size, size), shape = ShapeSpec.Cookie(9, 0.09f),
    fill = Fill.Solid(Argb.hex(0xFFFFC107)), stroke = Stroke(size * 0.06f, Fill.Solid(Argb.hex(0xFFE8710A)), StrokeAlign.Inside),
)

/**
 * One 64×64 group with a picture for every sky. Rules show only the one that matches:
 * sun, sun behind a cloud, cloud, rain, storm, snow or fog.
 */
fun weatherIcon(): Layer.Group {
    fun icon(name: String, key: String, color: Long, x: Float, y: Float, s: Float) =
        Layer.Icon(id = newId(), name = name, frame = Frame(x, y, s, s), icon = key, fill = Fill.Solid(Argb.hex(color)))
    val gray = 0xFF9AA0A6
    val blue = 0xFF1A73E8
    val parts = listOf(
        sun(54f, 5f, 5f).onlyWhen(Sky.Clear),
        sun(40f, 2f, 2f).onlyWhen(Sky.PartlyCloudy),
        icon("Small cloud", "cloud", 0xFFE8EAED, 18f, 22f, 44f).onlyWhen(Sky.PartlyCloudy),
        icon("Cloud", "cloud", gray, 2f, 4f, 60f).onlyWhen(Sky.Cloudy, Sky.Fog),
        icon("Rain cloud", "cloud", gray, 6f, -4f, 52f).onlyWhen(Sky.Rain, Sky.Thunder),
        icon("Drop 1", "drop", blue, 8f, 36f, 16f).onlyWhen(Sky.Rain),
        icon("Drop 2", "drop", blue, 24f, 42f, 16f).onlyWhen(Sky.Rain),
        icon("Drop 3", "drop", blue, 40f, 36f, 16f).onlyWhen(Sky.Rain),
        icon("Lightning", "bolt", 0xFFFBBC04, 20f, 32f, 28f).onlyWhen(Sky.Thunder),
        icon("Snow", "snow", 0xFF8AB4F8, 6f, 6f, 52f).onlyWhen(Sky.Snow),
    )
    return Layer.Group(id = newId(), name = "Weather icon", frame = Frame(0f, 0f, 64f, 64f), children = parts)
}

/** Big day number with the weekday and month stacked beside it: "21 Thu / May". */
fun dateStack(color: Argb = Argb.White): Layer.Group {
    fun t(name: String, ref: DataRef, frame: Frame, size: Float, weight: Int) = Layer.Text(
        id = newId(), name = name, frame = frame, content = listOf(TextSegment.Chip(ref)),
        style = TextStyleSpec(size = size, weight = weight, fill = Fill.Solid(color), align = Alignment9.CenterStart, autoFit = true),
    )
    return Layer.Group(
        id = newId(), name = "Date", frame = Frame(0f, 0f, 150f, 70f),
        children = listOf(
            t("Day", ClockParts.ref(ClockPart.Day, "d"), Frame(0f, 0f, 76f, 70f), 64f, 700),
            t("Weekday", ClockParts.ref(ClockPart.Weekday, "EEE"), Frame(80f, 8f, 70f, 28f), 24f, 600),
            t("Month", ClockParts.ref(ClockPart.Month, "MMM"), Frame(80f, 36f, 70f, 28f), 24f, 500),
        ),
    )
}

/** Rounded pill with the next event's time and title on two lines. Tapping opens the calendar app. */
fun eventPill(bg: Argb = Argb.hex(0x33FFFFFF), ink: Argb = Argb.White): Layer.Group {
    val pill = Layer.Shape(id = newId(), name = "Pill", frame = Frame(0f, 0f, 180f, 48f), shape = ShapeSpec.Rectangle(CornerRadii.all(14f)), fill = Fill.Solid(bg))
    val text = Layer.Text(
        id = newId(), name = "Event", frame = Frame(8f, 4f, 164f, 40f),
        content = listOf(TextSegment.Chip(DataRef.Calendar(CalendarField.StartTime24)), TextSegment.Plain(" "), TextSegment.Chip(DataRef.Calendar(CalendarField.Title))),
        style = TextStyleSpec(size = 14f, weight = 500, fill = Fill.Solid(ink), maxLines = 2, autoFit = true, minSize = 9f),
    )
    return Layer.Group(id = newId(), name = "Next event", frame = Frame(0f, 0f, 180f, 48f), children = listOf(pill, text), tapAction = TapAction.OpenSystem(SystemTarget.CalendarApp))
}
