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
    val gallery: List<Template> = listOf(
        Template("starter", "Clock & battery", "Frosted card with time, date and a battery ring", 4, 2, ::starter),
        Template("minimal12", "Minimal 12-hour", "Big clock with AM/PM and the date, no card", 4, 2, ::minimal12h),
        Template("music", "Now playing", "Song, artist and play controls", 4, 2, ::nowPlaying),
        Template("weather", "Weather", "Temperature, sky, and the high and low for today", 2, 2, ::weather),
        Template("agenda", "Up next", "Your next calendar event and when it starts", 4, 2, ::upNext),
        Template("battery", "Battery bar", "Slim bar that turns red when low", 4, 1, ::batteryBar),
        Template("dayring", "Day ring", "A ring that fills as the day goes by", 2, 2, ::dayRing),
        Template("blank", "Blank", "Start from an empty canvas", 4, 2, ::blank),
    )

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
)
