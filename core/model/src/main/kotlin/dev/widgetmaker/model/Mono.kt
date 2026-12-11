package dev.widgetmaker.model

import dev.widgetmaker.model.MixKit.C
import dev.widgetmaker.model.MixKit.City
import dev.widgetmaker.model.MixKit.Clock
import dev.widgetmaker.model.MixKit.Cond
import dev.widgetmaker.model.MixKit.D
import dev.widgetmaker.model.MixKit.Date
import dev.widgetmaker.model.MixKit.L
import dev.widgetmaker.model.MixKit.P
import dev.widgetmaker.model.MixKit.R
import dev.widgetmaker.model.MixKit.T
import dev.widgetmaker.model.MixKit.Tmp
import dev.widgetmaker.model.MixKit.Weather
import dev.widgetmaker.model.MixKit.c
import dev.widgetmaker.model.MixKit.clear
import dev.widgetmaker.model.MixKit.hands
import dev.widgetmaker.model.MixKit.lin
import dev.widgetmaker.model.MixKit.o
import dev.widgetmaker.model.MixKit.r
import dev.widgetmaker.model.MixKit.s
import dev.widgetmaker.model.MixKit.sk
import dev.widgetmaker.model.MixKit.t
import dev.widgetmaker.model.TextCase.Upper
import dev.widgetmaker.model.geometry.Frame
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * The Mono set: charcoal cards with white type and one touch of red, dot-matrix suns, a red
 * core clock, split digits, pills and a brushed-silver tall clock.
 */
internal object Mono {
    private const val RED = 0xFFE0242B
    private const val WHITE = 0xFFF4F4F4
    private const val GREY = 0xFF6E6E70
    private const val CARD = 0xFF262627
    private const val INK = 0xFF141414

    private fun mo(key: String, title: String, cols: Int, rows: Int, vararg topics: Topic, build: () -> List<Layer>) =
        MixKit.Design(key, title, cols, rows, topics.toSet(), pack = "Mono", build = build)

    private fun card(x: Float, y: Float, w: Float, h: Float, rd: Float = 28f) =
        r(x, y, w, h, lin(0xFF2E2E2F, 0xFF1F1F20, 90f), rd, sk(1f, 0x14FFFFFF), name = "Card")

    private fun pill(x: Float, y: Float, w: Float, h: Float, fill: Fill, st: Stroke? = null) = Layer.Shape(
        id = newId(), name = "Pill", frame = Frame(x, y, w, h), shape = ShapeSpec.Pill, fill = fill, stroke = st,
        shadows = listOf(Shadow(c(0x59000000), 0f, 4f, 10f)),
    )

    /** A sun drawn in dots: a round patch of dots ringed by eight loose ones. */
    private fun dotSun(x: Float, y: Float, size: Float, col: Long = WHITE): Layer.Group {
        val d = size * 0.1f
        val step = size * 0.125f
        val start = size / 2f - step * 2f - d / 2f
        val core = (0 until 5).flatMap { i ->
            (0 until 5).mapNotNull { j ->
                if ((i == 0 || i == 4) && (j == 0 || j == 4)) null else o(start + i * step, start + j * step, d, d, s(col))
            }
        }
        val rays = (0 until 8).map { k ->
            val a = 2 * PI * k / 8
            val rr = size * 0.46f
            o(size / 2f + (rr * cos(a)).toFloat() - d / 2f, size / 2f + (rr * sin(a)).toFloat() - d / 2f, d, d, s(col))
        }
        return Layer.Group(id = newId(), name = "Dot sun", frame = Frame(x, y, size, size), children = core + rays)
    }

    private fun w(field: WeatherField, day: Int = 0) = TextSegment.Chip(DataRef.Weather(field, day = day))

    val designs = listOf(
        mo("weather", "Dotted sun weather", 4, 2, Weather, Date) {
            listOf(
                card(4f, 4f, 312f, 152f),
                dotSun(22f, 18f, 52f),
                t(22f, 84f, 120f, 20f, 15f, City, wt = 500, font = "outfit", col = WHITE, al = L),
                t(20f, 102f, 120f, 46f, 42f, Tmp, wt = 500, font = "outfit", col = RED, al = L),
            ) + (0 until 11).map { i -> o(152f, 22f + i * 11.6f, 3f, 3f, s(0x55FFFFFF)) } + listOf(
                t(172f, 18f, 126f, 22f, 16f, Cond, wt = 500, font = "outfit", col = WHITE, al = L),
                t(172f, 40f, 126f, 18f, 12f, P("High "), w(WeatherField.High), P("  |  Low "), w(WeatherField.Low), wt = 400, font = "outfit", col = GREY, al = L),
            ) + (1..3).flatMap { i ->
                val y = 66f + (i - 1) * 26f
                listOf(
                    t(172f, y, 60f, 22f, 14f, D("next:$i:EEE"), wt = 500, font = "outfit", col = WHITE, al = L),
                    t(232f, y, 66f, 22f, 14f, w(WeatherField.Low, i), P("  "), w(WeatherField.High, i), wt = 500, font = "outfit", col = WHITE, al = R),
                )
            }
        },
        mo("dial", "Dot dial with a red day", 2, 2, Clock, Date) {
            listOf(
                Layer.Group(
                    id = newId(), name = "Dial", frame = Frame(6f, 6f, 148f, 148f), mask = ShapeSpec.Ellipse,
                    children = listOf(
                        o(0f, 0f, 148f, 148f, s(0xFF161616)),
                        o(70f, 64f, 150f, 150f, Fill.Radial(listOf(ColorStop(0f, c(0xFFE8262D)), ColorStop(0.7f, c(0xFFB0141B)), ColorStop(1f, c(0xFF3A0A0C))), 0.2f, 0.2f, 0.9f), name = "Red day"),
                    ),
                ),
                t(16f, 34f, 80f, 44f, 42f, T("HH"), wt = 900, font = "doto", col = WHITE),
                t(16f, 76f, 80f, 44f, 42f, T("mm"), wt = 900, font = "doto", col = WHITE),
                t(96f, 84f, 48f, 18f, 15f, D("EEE"), wt = 700, font = "outfit", col = WHITE, cs = Upper),
                t(96f, 102f, 48f, 18f, 15f, D("d"), wt = 700, font = "outfit", col = WHITE),
            )
        },
        mo("day_stack", "Day, date and thin red time", 2, 2, Clock, Date) {
            listOf(
                card(6f, 6f, 148f, 148f),
                t(18f, 14f, 126f, 44f, 42f, D("EEE"), wt = 800, font = "outfit", col = GREY, al = L, cs = Upper, sp = -0.02f),
                t(18f, 52f, 126f, 30f, 28f, D("ord:d"), wt = 800, font = "outfit", col = GREY, al = L, cs = Upper),
                t(14f, 80f, 132f, 46f, 44f, T("hh:mm"), wt = 200, font = "outfit", col = RED, al = L,
                    fill = clear, stroke = Stroke(1.4f, s(RED), StrokeAlign.Center)),
                t(18f, 120f, 126f, 30f, 28f, T("a"), wt = 200, font = "outfit", col = WHITE, al = L, cs = Upper),
            )
        },
        mo("split", "Split red digits", 4, 2, Clock, Date) {
            val half = Fill.Linear(listOf(ColorStop(0f, c(0x00000000)), ColorStop(0.55f, c(0x00000000)), ColorStop(0.55f, c(RED)), ColorStop(1f, c(RED))), 90f)
            listOf(
                t(10f, 6f, 300f, 24f, 18f, D("EEE, d MMM"), wt = 700, font = "outfit", col = WHITE),
                t(10f, 28f, 300f, 128f, 128f, T("hmm"), wt = 900, font = "outfit", fill = half, sp = 0.02f, name = "Red halves"),
                t(10f, 28f, 300f, 128f, 128f, T("hmm"), wt = 100, font = "outfit", col = WHITE, sp = 0.02f),
            )
        },
        mo("red_core", "Red core clock", 2, 2, Clock) {
            listOf(
                o(8f, 8f, 144f, 144f, lin(0xFF4A4A4C, 0xFF262628, 120f), sk(1.5f, 0xFF5A5A5C), sh = true, name = "Face"),
                o(36f, 36f, 88f, 88f, lin(0xFFF0352C, 0xFF4A0E0E, 0f), sk(2f, 0xFFFF3B30), name = "Red core"),
            ) + hands(144f, 8f, 8f, hour = 0xFFDADADA, minute = 0xFFF5F5F5, second = 0xFFFFFFFF, center = 0xFFFFFFFF)
        },
        mo("red_pill", "Red time pill", 2, 1, Clock) {
            listOf(
                pill(6f, 10f, 148f, 60f, lin(0xFF3A3A3C, 0xFF1A1A1B, 0f), Stroke(1.5f, lin(0x66FFFFFF, 0x14FFFFFF, 90f), StrokeAlign.Inside)),
                t(6f, 10f, 148f, 60f, 32f, T("hh:mm"), wt = 600, font = "outfit", col = 0xFFFF3B30),
            )
        },
        mo("date_pill", "Clock and date pill", 4, 1, Clock, Date) {
            listOf(o(6f, 6f, 68f, 68f, s(INK), sk(1.5f, 0xFF3A3A3A), sh = true, name = "Face")) +
                hands(68f, 6f, 6f, hour = 0xFF8A8A8A, minute = 0xFFF2F2F2, center = 0xFFF2F2F2) + listOf(
                    pill(86f, 9f, 228f, 62f, lin(0xFFFFFFFF, 0xFFBDBDBF, 90f), Stroke(2f, lin(0xFFFFFFFF, 0xFF8E8E90, 90f), StrokeAlign.Inside)),
                    t(86f, 9f, 228f, 62f, 28f, D("EEE d MMM"), wt = 800, font = "outfit", col = INK),
                )
        },
        mo("silver", "Tall digits on silver", 2, 2, Clock) {
            listOf(
                r(6f, 6f, 148f, 148f, Fill.Linear(listOf(ColorStop(0f, c(0xFFEDEEF0)), ColorStop(0.45f, c(0xFFB9BCC0)), ColorStop(0.7f, c(0xFFD8DADD)), ColorStop(1f, c(0xFF9DA0A5))), 110f), 30f, sk(1f, 0x66FFFFFF), sh = true, name = "Silver"),
                t(12f, 12f, 136f, 136f, 132f, T("HHmm"), wt = 500, font = "bigshouldersdisplay", col = INK, sp = -0.03f),
            )
        },
    )
}
