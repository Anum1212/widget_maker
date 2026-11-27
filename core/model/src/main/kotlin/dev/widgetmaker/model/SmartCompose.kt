package dev.widgetmaker.model

import dev.widgetmaker.model.geometry.Frame

/** Something a widget can show. [chip] is the short name for pickers, [title] the longer one for cards. */
enum class Topic(val chip: String, val title: String) {
    Clock("Time", "Clock"),
    Date("Date", "Date"),
    Weather("Weather", "Weather"),
    Day("Sun", "Sun & daylight"),
    Battery("Battery", "Battery"),
    Music("Music", "Music"),
    Calendar("Calendar", "Calendar"),
    Steps("Steps", "Health & activity"),
    Notes("Notes", "Notes & lists"),
}

/** The look Smart Compose builds in. */
enum class ComposeStyle(val label: String) { Minimal("Minimal"), Glass("Glass"), Bento("Bento"), Neon("Neon"), Violet("Violet") }

/** A named canvas size in home-screen cells. */
class CanvasSize(val columns: Int, val rows: Int, val name: String) {
    val label: String get() = "$columns×$rows · $name"
}

/**
 * Builds an editable starting layout from 1–3 topics, a style and a size. Every piece is an
 * ordinary layer (text, shapes, rings, icons), so the result can be changed like any design.
 */
object SmartCompose {
    const val MAX_TOPICS = 3

    val canvases = listOf(
        CanvasSize(1, 1, "Mini"), CanvasSize(2, 1, "Pill"), CanvasSize(2, 2, "Square"),
        CanvasSize(4, 1, "Strip"), CanvasSize(4, 2, "Wide"), CanvasSize(2, 4, "Tall"),
        CanvasSize(4, 4, "Large"), CanvasSize(3, 1, "Medium pill"), CanvasSize(3, 2, "Medium card"),
        CanvasSize(3, 3, "Big square"), CanvasSize(4, 3, "Dashboard"),
    )

    /** The size a single topic looks best at, for its cards and suggestions. */
    fun suggestedSize(topic: Topic): Pair<Int, Int> = when (topic) {
        Topic.Battery, Topic.Steps, Topic.Day -> 2 to 2
        Topic.Notes -> 4 to 2
        else -> 4 to 1
    }

    fun defaultName(topics: List<Topic>): String = topics.joinToString(" & ") { it.chip }.ifBlank { "My widget" }

    private class Look(
        val ink: Argb, val muted: Argb, val accent: Argb, val font: String,
        val bigWeight: Int, val icons: IconStyle, val glow: Boolean = false,
    )

    private fun look(style: ComposeStyle) = when (style) {
        ComposeStyle.Minimal -> Look(Argb.hex(0xFF15171C), Argb.hex(0xFF7C818B), Argb.hex(0xFF2F6FED), "inter", 300, IconStyle.Line)
        ComposeStyle.Glass -> Look(Argb.hex(0xF7FFFFFF), Argb.hex(0xC8FFFFFF), Argb.hex(0xFFFFE08A), "sora", 400, IconStyle.Flat)
        ComposeStyle.Bento -> Look(Argb.White, Argb.hex(0xFF8B93A3), Argb.hex(0xFFFF6B4A), "plusjakartasans", 700, IconStyle.Line)
        ComposeStyle.Neon -> Look(Argb.hex(0xFFEFFFFF), Argb.hex(0xFF9C8FD9), Argb.hex(0xFF38F2FF), "tiltneon", 400, IconStyle.Line, glow = true)
        ComposeStyle.Violet -> Look(Argb.hex(0xFFF5F3FF), Argb.hex(0xFF8E8AA3), Argb.hex(0xFFB08BFF), "spacegrotesk", 500, IconStyle.Duotone)
    }

    private data class Box(val x: Float, val y: Float, val w: Float, val h: Float) {
        fun inset(d: Float) = Box(x + d, y + d, w - 2 * d, h - 2 * d)
        val frame get() = Frame(x, y, w, h)
    }

    fun build(topics: List<Topic>, style: ComposeStyle, columns: Int, rows: Int, name: String = defaultName(topics)): WidgetProject {
        val picked = topics.distinct().take(MAX_TOPICS).ifEmpty { listOf(Topic.Clock) }
        val w = columns * WidgetSize.CELL
        val h = rows * WidgetSize.CELL
        val lk = look(style)
        val outer = Box(6f, 6f, w - 12f, h - 12f)
        val radius = (minOf(outer.w, outer.h) * 0.22f).coerceIn(14f, 30f)
        val layers = mutableListOf<Layer>(background(style, outer, radius))
        val bento = style == ComposeStyle.Bento
        val boxes = split(if (bento) outer.inset(6f) else outer, picked.size, gap = if (bento) 6f else 0f)
        picked.zip(boxes).forEachIndexed { i, (topic, b) ->
            if (bento) {
                layers += Layer.Shape(
                    id = newId(), name = "${topic.title} tile", frame = b.frame,
                    shape = ShapeSpec.Rectangle(CornerRadii.all((radius - 6f).coerceAtLeast(10f))), fill = Fill.Solid(Argb.hex(0xFF1D2129)),
                )
            } else if (i > 0) {
                layers += divider(boxes[i - 1], b, lk)
            }
            layers += block(topic, b.inset(if (minOf(b.w, b.h) < 70f) 8f else if (minOf(b.w, b.h) < 90f) 11f else 14f), lk)
        }
        return WidgetProject(id = newId(), name = name, width = w, height = h, gridColumns = columns, gridRows = rows, layers = layers)
    }

    private fun background(style: ComposeStyle, b: Box, radius: Float): Layer.Shape {
        val base = Layer.Shape(id = newId(), name = "Card", frame = b.frame, shape = ShapeSpec.Rectangle(CornerRadii.all(radius)))
        return when (style) {
            ComposeStyle.Minimal -> base.copy(fill = Fill.Solid(Argb.hex(0xFFF3F4F6)), shadows = listOf(Shadow(Argb.hex(0x22000000), 0f, 3f, 12f)))
            ComposeStyle.Glass -> Glass.frostedLook(base)
            ComposeStyle.Bento -> base.copy(fill = Fill.Solid(Argb.hex(0xFF0E1014)))
            ComposeStyle.Violet -> base.copy(fill = Violet.glow(0.1f, 1.05f), stroke = Stroke(1f, Fill.Solid(Argb.hex(0x1FFFFFFF))))
            ComposeStyle.Neon -> base.copy(
                fill = Fill.Solid(Argb.hex(0xFF0B0820)),
                stroke = Stroke(1.5f, Fill.Linear(listOf(ColorStop(0f, Argb.hex(0xAA38F2FF)), ColorStop(1f, Argb.hex(0xAAFF4FD8))), 0f)),
                shadows = listOf(Shadow(Argb.hex(0x5538F2FF), 0f, 0f, 14f)),
            )
        }
    }

    /** Splits [b] into [n] areas: side by side when wide, stacked when tall, one big and two small for three. */
    private fun split(b: Box, n: Int, gap: Float): List<Box> {
        fun cols(r: Box, k: Int): List<Box> { val cw = (r.w - gap * (k - 1)) / k; return (0 until k).map { Box(r.x + it * (cw + gap), r.y, cw, r.h) } }
        fun rows(r: Box, k: Int): List<Box> { val rh = (r.h - gap * (k - 1)) / k; return (0 until k).map { Box(r.x, r.y + it * (rh + gap), r.w, rh) } }
        return when {
            n <= 1 -> listOf(b)
            n == 2 -> if (b.w >= b.h) cols(b, 2) else rows(b, 2)
            b.w >= b.h * 2.2f -> cols(b, 3)
            b.w >= b.h -> cols(b, 2).let { (left, right) -> listOf(left) + rows(right, 2) }
            b.h >= b.w * 2.2f -> rows(b, 3)
            else -> rows(b, 2).let { (top, bottom) -> listOf(top) + cols(bottom, 2) }
        }
    }

    /** A hairline between two neighbouring areas, inset from the card's edges. */
    private fun divider(a: Box, b: Box, lk: Look): Layer.Shape {
        val color = Fill.Solid(lk.muted.withAlpha(0.3f))
        val f = if (b.x > a.x + 1f) Frame(b.x, b.y + 14f, 1f, b.h - 28f) else Frame(b.x + 14f, b.y, b.w - 28f, 1f)
        return Layer.Shape(id = newId(), name = "Divider", frame = f, fill = color)
    }

    private fun text(name: String, f: Frame, size: Float, weight: Int, color: Argb, lk: Look, vararg segs: TextSegment, align: Alignment9 = Alignment9.CenterStart) =
        Layer.Text(
            id = newId(), name = name, frame = f, content = segs.toList(),
            style = TextStyleSpec(
                font = FontRef.BuiltIn(lk.font), size = size, weight = weight, fill = Fill.Solid(color), align = align,
                autoFit = true, minSize = 6f, shadows = if (lk.glow) listOf(Shadow(color.withAlpha(0.7f), 0f, 0f, 8f)) else emptyList(),
            ),
        )

    private fun chip(ref: DataRef) = TextSegment.Chip(ref)

    /**
     * One topic in [b]: an optional accent label, a big value and a small caption, with an
     * optional picture or ring beside them (or above them when the area is narrow).
     */
    private fun block(topic: Topic, b: Box, lk: Look): List<Layer> {
        if (topic == Topic.Notes) {
            // A checklist filling the area; it scrolls and ticks off on the home screen.
            return listOf(
                Layer.Notes(
                    id = newId(), frame = b.frame, doc = NoteSamples.checklistDoc("Notes", "Buy flowers", "Call mum", "Finish the slides", "Book the dentist"),
                    font = FontRef.BuiltIn(lk.font), color = lk.ink, accent = lk.accent, size = (minOf(b.w, b.h) * 0.12f).coerceIn(11f, 16f),
                ),
            )
        }
        val label: TextSegment?
        val big: List<TextSegment>
        val small: List<TextSegment>
        var visual: ((Frame) -> Layer)? = null
        when (topic) {
            Topic.Clock -> { label = null; big = listOf(chip(DataRef.Time("h:mm"))); small = listOf(chip(DataRef.Date("EEE, d MMM"))) }
            Topic.Date -> { label = chip(DataRef.Date("EEEE")); big = listOf(chip(DataRef.Date("d"))); small = listOf(chip(DataRef.Date("MMMM yyyy"))) }
            Topic.Weather -> {
                label = null; big = listOf(chip(DataRef.Weather(WeatherField.Temperature))); small = listOf(chip(DataRef.Weather(WeatherField.Condition)))
                visual = { f -> weatherIcon(f, lk) }
            }
            Topic.Day -> {
                label = null; big = listOf(chip(DataRef.Sun(SunField.DaylightLeft))); small = listOf(TextSegment.Plain("Sunset "), chip(DataRef.Sun(SunField.Sunset)))
                visual = { f -> ring("Daylight", f, DataRef.Sun(SunField.DayProgress), 100f, lk) }
            }
            Topic.Battery -> {
                label = null; big = listOf(chip(DataRef.Battery())); small = listOf(TextSegment.Plain("Battery"))
                visual = { f -> ring("Battery ring", f, DataRef.Battery(), 100f, lk) }
            }
            Topic.Music -> {
                label = null; big = listOf(chip(DataRef.NowPlaying(MediaField.Title))); small = listOf(chip(DataRef.NowPlaying(MediaField.Artist)))
                visual = { f ->
                    Layer.Icon(id = newId(), name = "Play / pause", frame = f, icon = "play", fill = Fill.Solid(lk.accent), tapAction = TapAction.Media(MediaCommand.PlayPause))
                }
            }
            Topic.Calendar -> {
                label = null; big = listOf(chip(DataRef.Calendar(CalendarField.Title))); small = listOf(chip(DataRef.Calendar(CalendarField.When)))
                visual = { f -> dateBadge(f, lk) }
            }
            Topic.Notes -> { label = null; big = emptyList(); small = emptyList() } // drawn above
            Topic.Steps -> {
                label = null; big = listOf(chip(DataRef.Steps)); small = listOf(TextSegment.Plain("steps today"))
                visual = { f -> ring("Steps ring", f, DataRef.Steps, 10000f, lk) }
            }
        }

        val out = mutableListOf<Layer>()
        var area = b
        val v = visual
        if (v != null) {
            if (b.w >= b.h * 1.25f) {
                // Wide: the picture sits at the right, the words take the rest.
                val s = minOf(b.h, b.w * 0.38f)
                out += v(Frame(b.x + b.w - s, b.y + (b.h - s) / 2f, s, s))
                area = Box(b.x, b.y, b.w - s - 8f, b.h)
            } else if (b.h >= 90f) {
                // Narrow but tall: the picture on top, the words below.
                val s = minOf(b.w, b.h) * 0.36f
                out += v(Frame(b.x, b.y, s, s))
                area = Box(b.x, b.y + s + 4f, b.w, b.h - s - 4f)
            }
        }
        // Wide but short (a strip): the value on the left, its caption at the right.
        if (area.h < 52f && area.w >= 150f) {
            val bigW = area.w * 0.5f
            out += text(topic.title, Frame(area.x, area.y, bigW, area.h), area.h * 0.8f, lk.bigWeight, lk.ink, lk, *big.toTypedArray())
            val caption = listOfNotNull(label?.let { listOf(it, TextSegment.Plain("  ")) }).flatten() + small
            out += text(
                "${topic.title} detail", Frame(area.x + bigW + 6f, area.y, area.w - bigW - 6f, area.h), (area.h * 0.4f).coerceAtMost(14f), 500,
                lk.muted, lk, *caption.toTypedArray(), align = Alignment9.CenterEnd,
            )
            return out
        }
        // Small areas keep just the big value.
        val roomy = area.h >= 52f
        val parts = buildList {
            if (label != null && area.h >= 76f) add(0.24f to "label")
            add((if (roomy) 0.52f else 1f) to "big")
            if (roomy) add(0.24f to "small")
        }
        val total = parts.sumOf { it.first.toDouble() }.toFloat()
        var y = area.y
        for ((share, kind) in parts) {
            val hh = area.h * share / total
            val f = Frame(area.x, y, area.w, hh)
            out += when (kind) {
                "label" -> text("${topic.title} label", f, (hh * 0.7f).coerceAtMost(16f), 600, lk.accent, lk, label!!)
                "big" -> text(topic.title, f, hh * 0.86f, lk.bigWeight, lk.ink, lk, *big.toTypedArray())
                else -> text("${topic.title} detail", f, (hh * 0.62f).coerceAtMost(15f), 500, lk.muted, lk, *small.toTypedArray())
            }
            y += hh
        }
        return out
    }

    private fun ring(name: String, f: Frame, source: DataRef, max: Float, lk: Look) = Layer.Progress(
        id = newId(), name = name, frame = f, source = source, min = 0f, max = max,
        style = ProgressStyle.Ring(thickness = (f.width * 0.11f).coerceIn(3f, 10f)),
        fill = Fill.Solid(lk.accent), track = Fill.Solid(lk.muted.withAlpha(0.25f)),
    )

    /** The sky picture, drawn in the look's icon style and ink. */
    private fun weatherIcon(f: Frame, lk: Look): Layer.Group {
        val g = weatherArt(lk.icons)
        val ink = Fill.Solid(if (lk.icons == IconStyle.Line) lk.accent else lk.ink)
        return g.copy(
            frame = f,
            children = g.children.map { c -> (c.withBase(frame = Frame(0f, 0f, f.width, f.height)) as Layer.Icon).copy(fill = ink) },
        )
    }

    /** A little accent square with today's day number, like a calendar page. */
    private fun dateBadge(f: Frame, lk: Look): Layer.Group {
        val s = minOf(f.width, f.height)
        return Layer.Group(
            id = newId(), name = "Date badge", frame = Frame(f.x + (f.width - s) / 2f, f.y + (f.height - s) / 2f, s, s),
            children = listOf(
                Layer.Shape(id = newId(), name = "Badge", frame = Frame(0f, 0f, s, s), shape = ShapeSpec.Rectangle(CornerRadii.all(s * 0.24f)), fill = Fill.Solid(lk.accent)),
                Layer.Text(
                    id = newId(), name = "Day", frame = Frame(0f, 0f, s, s), content = listOf(chip(DataRef.Date("d"))),
                    style = TextStyleSpec(font = FontRef.BuiltIn(lk.font), size = s * 0.5f, weight = 700, fill = Fill.Solid(Argb.White), autoFit = true),
                ),
            ),
        )
    }

    /** Gallery designs that show [topic]. */
    fun designsFor(topic: Topic): List<Template> = Templates.gallery.filter { t ->
        if (t.topics.isNotEmpty()) return@filter topic in t.topics
        when (t.pack) {
            "Tiles" -> topic == Topic.Clock || topic == Topic.Weather
            "Clock" -> topic == Topic.Clock
            "Weather" -> topic == Topic.Weather
            "Day" -> topic == Topic.Day
            "Date" -> topic == Topic.Date
            else -> false
        }
    }
}
