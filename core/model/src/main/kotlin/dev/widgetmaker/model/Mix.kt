package dev.widgetmaker.model

import dev.widgetmaker.model.geometry.Frame
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Building blocks for the Mix set: bold typographic widgets that sit straight on the wallpaper.
 * Each design is a short list of layers in a 80-unit-per-cell canvas.
 */
internal object MixKit {
    const val W = 0xFFFFFFFF
    const val DARK = 0xFF2B2B2B
    val C = Alignment9.Center
    val L = Alignment9.CenterStart
    val R = Alignment9.CenterEnd

    fun c(h: Long) = Argb.hex(h)
    fun s(h: Long): Fill = Fill.Solid(c(h))
    fun lin(a: Long, b: Long, angle: Float = 0f): Fill = Fill.Linear(listOf(ColorStop(0f, c(a)), ColorStop(1f, c(b))), angle)
    fun rad(vararg h: Long): Fill = Fill.Radial(h.mapIndexed { i, v -> ColorStop(i / (h.size - 1f).coerceAtLeast(1f), c(v)) }, 0.35f, 0.3f, 0.75f)
    val clear: Fill = Fill.Solid(Argb.Transparent)
    fun sk(w: Float, h: Long) = Stroke(w, s(h), StrokeAlign.Center)
    fun skf(w: Float, fill: Fill) = Stroke(w, fill, StrokeAlign.Center)

    fun T(p: String, zone: String? = null) = TextSegment.Chip(DataRef.Time(p, zone))
    fun D(p: String) = TextSegment.Chip(DataRef.Date(p))
    val Tmp = TextSegment.Chip(DataRef.Weather(WeatherField.Temperature))
    val Cond = TextSegment.Chip(DataRef.Weather(WeatherField.Condition))
    val City = TextSegment.Chip(DataRef.Weather(WeatherField.City))
    val Bat = TextSegment.Chip(DataRef.Battery())
    fun P(s: String) = TextSegment.Plain(s)
    val NL = TextSegment.Plain("\n")

    fun t(
        x: Float, y: Float, w: Float, h: Float, size: Float, vararg segs: TextSegment,
        wt: Int = 400, col: Long = W, font: String = "inter", al: Alignment9 = C, sp: Float = 0f,
        cs: TextCase = TextCase.AsTyped, lines: Int = 1, fill: Fill? = null, stroke: Stroke? = null,
        rot: Float = 0f, it: Boolean = false, lh: Float = 1.2f, name: String = "Text", curve: Float = 0f,
    ) = Layer.Text(
        id = newId(), name = name, frame = Frame(x, y, w, h, rot), content = segs.toList(),
        style = TextStyleSpec(
            font = FontRef.BuiltIn(font), size = size, weight = wt, italic = it, fill = fill ?: s(col), stroke = stroke,
            letterSpacing = sp, lineHeight = lh, align = al, case = cs, autoFit = true, minSize = 5f, maxLines = lines, curve = curve,
        ),
    )

    fun r(
        x: Float, y: Float, w: Float, h: Float, fill: Fill?, rd: Float = 0f, st: Stroke? = null,
        corners: CornerRadii? = null, rot: Float = 0f, sh: Boolean = false, name: String = "Shape",
    ) = Layer.Shape(
        id = newId(), name = name, frame = Frame(x, y, w, h, rot), shape = ShapeSpec.Rectangle(corners ?: CornerRadii.all(rd)),
        fill = fill ?: clear, stroke = st, shadows = if (sh) listOf(Shadow(c(0x40000000), 0f, 3f, 8f)) else emptyList(),
    )

    fun o(x: Float, y: Float, w: Float, h: Float, fill: Fill?, st: Stroke? = null, sh: Boolean = false, name: String = "Circle") = Layer.Shape(
        id = newId(), name = name, frame = Frame(x, y, w, h), shape = ShapeSpec.Ellipse, fill = fill ?: clear, stroke = st,
        shadows = if (sh) listOf(Shadow(c(0x40000000), 0f, 3f, 8f)) else emptyList(),
    )

    fun poly(x: Float, y: Float, w: Float, h: Float, sides: Int, fill: Fill?, st: Stroke? = null, rot: Float = 0f, name: String = "Polygon") = Layer.Shape(
        id = newId(), name = name, frame = Frame(x, y, w, h, rot), shape = ShapeSpec.Polygon(sides), fill = fill ?: clear, stroke = st,
    )

    fun line(x: Float, y: Float, w: Float, h: Float = 1.5f, col: Long = W, fill: Fill? = null) =
        Layer.Shape(id = newId(), name = "Line", frame = Frame(x, y, w, h), fill = fill ?: s(col))

    fun ic(key: String, x: Float, y: Float, w: Float, h: Float, col: Long = W) =
        Layer.Icon(id = newId(), name = key, frame = Frame(x, y, w, h), icon = key, fill = s(col))

    /** The sky picture that follows the weather. [tint] draws it as white (or colored) lines. */
    fun sky(x: Float, y: Float, w: Float, h: Float, tint: Long? = W, style: IconStyle = if (tint != null) IconStyle.Line else IconStyle.Flat, day: Int = 0): Layer.Group {
        val g = weatherArt(style, day)
        return g.copy(
            frame = Frame(x, y, w, h),
            children = g.children.map { ch ->
                val sized = ch.withBase(frame = Frame(0f, 0f, w, h))
                if (tint != null && sized is Layer.Icon) sized.copy(fill = s(tint)) else sized
            },
        )
    }

    /** Clock hands for a [dial]-sized face at ([x], [y]). */
    fun hands(dial: Float, x: Float, y: Float, hour: Long, minute: Long, second: Long? = null, center: Long? = null): List<Layer> {
        val cx = dial / 2f
        fun hand(kind: ClockHand, color: Long, width: Float, length: Float, tail: Float = width / 2f): Layer.Group {
            val bar = Layer.Shape(id = newId(), name = kind.label, frame = Frame(cx - width / 2f, cx - length, width, length + tail), shape = ShapeSpec.Pill, fill = s(color))
            return Layer.Group(id = newId(), name = kind.label, frame = Frame(x, y, dial, dial), children = listOf(bar), spin = kind)
        }
        val dot = dial * 0.09f
        return listOfNotNull(
            hand(ClockHand.Hour, hour, dial * 0.06f, dial * 0.25f),
            hand(ClockHand.Minute, minute, dial * 0.04f, dial * 0.37f),
            second?.let { hand(ClockHand.Second, it, dial * 0.018f, dial * 0.4f, tail = dial * 0.08f) },
            o(x + cx - dot / 2f, y + cx - dot / 2f, dot, dot, s(center ?: second ?: hour)),
        )
    }

    /** Dots around a dial; every third one larger. */
    fun ticks(dial: Float, x: Float, y: Float, col: Long): List<Layer> = (0 until 12).map { i ->
        val a = 2 * PI * i / 12 - PI / 2
        val d = if (i % 3 == 0) dial * 0.05f else dial * 0.028f
        val rr = dial / 2f - dial * 0.09f
        o(x + dial / 2f + (rr * cos(a)).toFloat() - d / 2f, y + dial / 2f + (rr * sin(a)).toFloat() - d / 2f, d, d, s(col))
    }

    fun project(name: String, cols: Int, rows: Int, layers: List<Layer>) = WidgetProject(
        id = newId(), name = name, width = cols * WidgetSize.CELL, height = rows * WidgetSize.CELL, gridColumns = cols, gridRows = rows, layers = layers,
    )

    class Design(val key: String, val title: String, val cols: Int, val rows: Int, val topics: Set<Topic>, val pack: String = "Mix", keyPrefix: String? = null, val build: () -> List<Layer>) {
        private val prefix = keyPrefix ?: if (pack == "Mix") "mx" else pack.lowercase().take(2)
        fun template() = Template("${prefix}_$key", title, pack, cols, rows, { project(title, cols, rows, build()) }, pack = pack, topics = topics)
    }

    fun d(key: String, title: String, cols: Int, rows: Int, vararg topics: Topic, build: () -> List<Layer>) = Design(key, title, cols, rows, topics.toSet(), build = build)

    val Clock = Topic.Clock
    val Date = Topic.Date
    val Weather = Topic.Weather
    val Battery = Topic.Battery
}
