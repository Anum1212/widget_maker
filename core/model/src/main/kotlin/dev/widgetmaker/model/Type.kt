package dev.widgetmaker.model

import dev.widgetmaker.model.MixKit.Bat
import dev.widgetmaker.model.MixKit.Battery
import dev.widgetmaker.model.MixKit.C
import dev.widgetmaker.model.MixKit.City
import dev.widgetmaker.model.MixKit.Clock
import dev.widgetmaker.model.MixKit.Cond
import dev.widgetmaker.model.MixKit.D
import dev.widgetmaker.model.MixKit.Date
import dev.widgetmaker.model.MixKit.L
import dev.widgetmaker.model.MixKit.NL
import dev.widgetmaker.model.MixKit.P
import dev.widgetmaker.model.MixKit.R
import dev.widgetmaker.model.MixKit.T
import dev.widgetmaker.model.MixKit.Tmp
import dev.widgetmaker.model.MixKit.Weather
import dev.widgetmaker.model.MixKit.c
import dev.widgetmaker.model.MixKit.clear
import dev.widgetmaker.model.MixKit.ic
import dev.widgetmaker.model.MixKit.lin
import dev.widgetmaker.model.MixKit.line
import dev.widgetmaker.model.MixKit.o
import dev.widgetmaker.model.MixKit.r
import dev.widgetmaker.model.MixKit.s
import dev.widgetmaker.model.MixKit.sk
import dev.widgetmaker.model.MixKit.sky
import dev.widgetmaker.model.TextCase.Lower
import dev.widgetmaker.model.TextCase.Upper
import dev.widgetmaker.model.geometry.Frame
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * The Type set: widgets where the words do the work. A weather sentence in thin type, a script
 * month, a pixel weather screen, a thin orange clock, a half-outlined weekday and a big clock
 * over a day pill.
 */
internal object TypeSet {
    private const val WHITE = 0xFFFFFFFF
    private const val SOFT = 0xCCFFFFFF
    private const val ORANGE = 0xFFFF7A1A
    private const val PIXEL_BLUE = 0xFF2E9BE6
    private const val GREY = 0xFF8A8A8A

    private fun ty(key: String, title: String, cols: Int, rows: Int, vararg topics: Topic, build: () -> List<Layer>) =
        MixKit.Design(key, title, cols, rows, topics.toSet(), pack = "Type", build = build)

    /** Text with a soft shadow so it reads straight on a wallpaper. */
    private fun t(
        x: Float, y: Float, w: Float, h: Float, size: Float, vararg segs: TextSegment,
        wt: Int = 400, col: Long = WHITE, font: String = "outfit", al: Alignment9 = C, sp: Float = 0f,
        cs: TextCase = TextCase.AsTyped, lines: Int = 1, fill: Fill? = null, stroke: Stroke? = null, rot: Float = 0f, shadow: Boolean = true,
    ): Layer.Text {
        val l = MixKit.t(x, y, w, h, size, *segs, wt = wt, col = col, font = font, al = al, sp = sp, cs = cs, lines = lines, fill = fill, stroke = stroke, rot = rot)
        return if (shadow) l.copy(style = l.style.copy(shadows = listOf(Shadow(c(0x55000000), 0f, 1f, 5f)))) else l
    }

    private fun w(field: WeatherField, day: Int = 0) = TextSegment.Chip(DataRef.Weather(field, day = day))
    private val Hi = w(WeatherField.High)
    private val Lo = w(WeatherField.Low)

    /** [kid] seen only through a [w]×[h] window at ([x], [y]). */
    private fun window(x: Float, y: Float, w: Float, h: Float, kid: Layer) =
        Layer.Group(id = newId(), name = "Half", frame = Frame(x, y, w, h), mask = ShapeSpec.Rectangle(), children = listOf(kid))

    val designs = listOf(
        ty("sentence", "Weather in a sentence", 4, 3, Clock, Weather, Date, Battery) {
            listOf(
                t(10f, 10f, 290f, 86f, 80f, T("HH"), P(" | "), T("mm"), wt = 200, font = "raleway", al = R),
                t(10f, 100f, 290f, 52f, 17f, P("it's "), Tmp, P(", "), Cond, P(" with a high of "), Hi, P(" and a low of "), Lo,
                    wt = 300, font = "raleway", col = SOFT, al = R, cs = Lower, lines = 2),
                t(10f, 156f, 290f, 36f, 28f, D("EEEE, MMMM"), P(" "), D("ord:d"), wt = 400, font = "raleway", al = R),
                t(10f, 196f, 290f, 28f, 19f, P("Battery "), Bat, wt = 300, font = "raleway", col = SOFT, al = R),
            )
        },
        ty("script_month", "Script month", 4, 2, Date, Clock, Weather) {
            listOf(
                t(8f, 6f, 94f, 82f, 80f, D("d"), wt = 800, al = R, sp = -0.04f),
                t(102f, 14f, 30f, 24f, 20f, D("ord:s"), font = "greatvibes", al = L),
                line(14f, 88f, 176f, 1f, SOFT),
                t(14f, 92f, 176f, 28f, 20f, D("EEEE"), wt = 700, al = L, sp = 0.28f, cs = Lower),
                t(14f, 122f, 176f, 16f, 10f, T("h:mm a"), wt = 600, al = L, sp = 0.35f, cs = Upper, col = SOFT),
                t(96f, 12f, 216f, 84f, 62f, D("MMMM"), font = "greatvibes", rot = -8f),
                line(198f, 96f, 1f, 54f, SOFT),
                t(206f, 94f, 108f, 58f, 10f, P("Today in "), City, P(": "), Cond, P(", "), Tmp, NL, P("High "), Hi, P(", low "), Lo,
                    wt = 500, col = SOFT, al = L, lines = 4),
            )
        },
        ty("pixel_weather", "Pixel weather screen", 4, 3, Weather, Battery, Topic.Day) {
            val grid = (1 until 20).map { i -> line(4f + i * 16f, 4f, 1f, 232f, 0x0AFFFFFF) } +
                (1 until 15).map { i -> line(4f, 4f + i * 16f, 312f, 1f, 0x0AFFFFFF) }
            val cx = 238f
            val cy = 214f
            val dots = (0..8).map { k ->
                val a = PI + PI * k / 8
                o(cx + (44 * cos(a)).toFloat() - 2f, cy + (44 * sin(a)).toFloat() - 2f, 4f, 4f, s(WHITE), name = "Dot")
            }
            listOf(r(4f, 4f, 312f, 232f, s(0xFF141414), 26f, sk(1f, 0x22FFFFFF), name = "Screen")) + grid + listOf(
                ic("sun", 18f, 16f, 16f, 16f, PIXEL_BLUE),
                line(40f, 16f, 2f, 16f, WHITE),
                t(48f, 14f, 120f, 20f, 12f, P("WEATHER"), font = "silkscreen", al = L, shadow = false),
                t(180f, 14f, 86f, 20f, 12f, Bat, font = "silkscreen", al = R, shadow = false),
                r(272f, 16f, 28f, 15f, clear, 4f, sk(1.5f, WHITE), name = "Battery"),
                Layer.Progress(
                    id = newId(), name = "Battery level", frame = Frame(274.5f, 18.5f, 23f, 10f), shape = ShapeSpec.Rectangle(CornerRadii.all(2f)),
                    track = s(0x00000000), fill = s(0xFF5BD13B),
                ),
                sky(18f, 40f, 24f, 24f, tint = 0xFFBFBFBF),
                t(50f, 40f, 256f, 24f, 12f, Cond, font = "silkscreen", col = GREY, al = L, cs = Upper, shadow = false),
                t(14f, 70f, 140f, 50f, 46f, Tmp, wt = 900, font = "doto", col = PIXEL_BLUE, al = L, shadow = false),
                t(18f, 124f, 44f, 16f, 11f, P("MIN"), font = "silkscreen", al = L, shadow = false),
                t(60f, 124f, 80f, 16f, 11f, Lo, font = "silkscreen", col = PIXEL_BLUE, al = L, shadow = false),
                t(18f, 142f, 44f, 16f, 11f, P("MAX"), font = "silkscreen", al = L, shadow = false),
                t(60f, 142f, 80f, 16f, 11f, Hi, font = "silkscreen", col = PIXEL_BLUE, al = L, shadow = false),
            ) + (0..3).flatMap { i ->
                val x = 162f + i * 38f
                val today = i == 0
                listOf(
                    Layer.Shape(
                        id = newId(), name = "Day", frame = Frame(x, 64f, 34f, 88f), shape = ShapeSpec.Pill,
                        fill = if (today) s(0x40FFFFFF) else clear, stroke = if (today) null else sk(1.2f, 0x66FFFFFF),
                    ),
                    sky(x + 5f, 74f, 24f, 24f, tint = null, day = i),
                    t(x, 102f, 34f, 16f, 10f, D(if (today) "EEE" else "next:$i:EEE"), font = "silkscreen", col = 0xFFDDDDDD, cs = Upper, shadow = false),
                    t(x, 120f, 34f, 20f, 13f, w(WeatherField.High, i), wt = 500, col = 0xFFDDDDDD, shadow = false),
                )
            } + listOf(
                t(18f, 172f, 140f, 14f, 10f, P("SUNSET"), font = "silkscreen", col = 0xFF6A6A6A, al = L, shadow = false),
                t(18f, 186f, 140f, 34f, 30f, TextSegment.Chip(DataRef.Sun(SunField.Sunset)), font = "vt323", al = L, shadow = false),
                line(166f, cy, 144f, 1f, 0x88FFFFFF),
            ) + dots + listOf(
                Layer.Progress(
                    id = newId(), name = "Sun path", frame = Frame(cx - 56f, cy - 56f, 112f, 112f), source = DataRef.Sun(SunField.DayProgress),
                    style = ProgressStyle.Ring(thickness = 1.5f, startAngle = 180f, sweep = 180f, knob = 10f, knobFill = s(0xFFB4A8FF)),
                    track = s(0x88FFFFFF), fill = s(WHITE),
                ),
            )
        },
        ty("orange_thin", "Thin orange clock", 4, 2, Clock, Date) {
            listOf(
                t(10f, 10f, 300f, 30f, 24f, D("EEE MMM d"), wt = 600, col = 0xFFF2C98A),
                t(6f, 38f, 308f, 118f, 112f, T("H:mm"), wt = 300, fill = lin(0xFFFFB04A, 0xFFF0781A, 90f)),
            )
        },
        ty("half_outline", "Half-outlined weekday", 4, 2, Date, Clock) {
            val word = { fill: Boolean -> t(0f, 0f, 304f, 84f, 84f, D("EEEE"), wt = 900, font = "montserrat",
                fill = if (fill) null else clear, stroke = if (fill) null else Stroke(2.5f, s(WHITE), StrokeAlign.Center), shadow = false) }
            listOf(
                t(10f, 6f, 300f, 26f, 18f, P("•  "), D("d MMM yyyy"), P("  •"), wt = 700),
                t(220f, 26f, 92f, 24f, 18f, T("HH:mm"), wt = 700, col = ORANGE, al = R),
                window(8f, 46f, 152f, 84f, word(true)),
                window(160f, 46f, 152f, 84f, word(false).let { it.copy(frame = it.frame.copy(x = -152f)) }),
                t(14f, 100f, 200f, 56f, 42f, D("daypart"), font = "greatvibes", col = ORANGE, al = L, rot = -6f),
            )
        },
        ty("alarm_stack", "Alarm, time and weather", 4, 4, Clock, Date, Weather) {
            listOf(
                ic("alarm", 92f, 8f, 20f, 20f, WHITE),
                t(116f, 6f, 150f, 24f, 16f, TextSegment.Chip(DataRef.Alarm(AlarmField.Day)), P(" "), TextSegment.Chip(DataRef.Alarm(AlarmField.Time)), wt = 600, font = "oswald", al = L),
                t(6f, 28f, 308f, 116f, 118f, T("H:mm"), wt = 200, sp = -0.01f),
                t(10f, 144f, 300f, 28f, 22f, D("EEE, MMMM d"), wt = 500, font = "oswald"),
                sky(128f, 178f, 64f, 64f, tint = WHITE),
                t(60f, 240f, 200f, 52f, 52f, Tmp, wt = 200),
                t(60f, 292f, 200f, 24f, 18f, City, wt = 600, font = "oswald"),
            )
        },
        ty("good_day", "Good morning card", 4, 2, Clock, Date, Topic.Calendar, Weather) {
            val tile = 0x26FFFFFFL
            listOf(
                Layer.Shape(
                    id = newId(), name = "Glass card", frame = Frame(4f, 4f, 312f, 152f), shape = ShapeSpec.Rectangle(CornerRadii.all(26f)),
                    fill = lin(0x40FFFFFF, 0x14FFFFFF, 120f), stroke = sk(1f, 0x55FFFFFF), frost = 12f,
                ),
                t(20f, 14f, 170f, 20f, 14f, P("Good "), TextSegment.Chip(ClockParts.ref(ClockPart.DayPart, "lower:daypart")), wt = 500, col = SOFT, al = L),
                t(18f, 32f, 172f, 52f, 50f, T("HH:mm"), wt = 600, al = L),
                t(20f, 84f, 172f, 20f, 14f, D("EEE, MMM d, yyyy"), wt = 500, col = SOFT, al = L),
                Layer.Progress(
                    id = newId(), name = "Day gone", frame = Frame(20f, 110f, 160f, 4f), source = DataRef.Time("HH:mm"), min = 0f, max = 24f,
                    track = s(0x55FFFFFF), fill = lin(0xFFFF9F43, 0xFFFFC56B, 0f),
                ),
                t(20f, 118f, 172f, 18f, 11f, TextSegment.Chip(ClockParts.ref(ClockPart.DayPart, "daypct")), P("% of the day completed"), wt = 500, col = SOFT, al = L),
                r(258f, 14f, 44f, 44f, s(tile), 12f, name = "Weather tile"),
                sky(266f, 22f, 28f, 28f, tint = WHITE),
                r(196f, 74f, 108f, 64f, s(tile), 14f, name = "Event tile"),
                ic("calendar", 206f, 95f, 22f, 22f, WHITE),
                t(234f, 74f, 64f, 64f, 12f, TextSegment.Chip(DataRef.Calendar(CalendarField.Title)), wt = 500, al = L, lines = 3),
            )
        },
        ty("tall_glass", "Tall see-through digits", 4, 4, Clock, Date) {
            listOf(
                t(10f, 8f, 300f, 28f, 20f, D("EEE MMM d"), wt = 500, col = SOFT),
                t(6f, 36f, 308f, 280f, 300f, T("HH:mm"), wt = 400, font = "bigshouldersdisplay", sp = -0.02f,
                    fill = s(0x4DFFFFFF), stroke = Stroke(2f, s(0xB3FFFFFF), StrokeAlign.Center)),
            )
        },
        ty("week_strip", "Date, clock and the week ahead", 4, 2, Date, Clock) {
            val dial = 96f
            listOf(
                t(8f, 6f, 170f, 104f, 104f, D("d"), wt = 600, font = "fredoka", al = L),
                Layer.Shape(id = newId(), name = "Month pill", frame = Frame(96f, 74f, 104f, 26f), shape = ShapeSpec.Pill, fill = s(0xFFF4728C)),
                t(96f, 74f, 104f, 26f, 13f, D("MMMM"), wt = 500, shadow = false),
                o(214f, 8f, dial, dial, s(0xFFF7F7F7), sh = true, name = "Face"),
            ) + MixKit.ticks(dial, 214f, 8f, 0xFF2A2A2A) + MixKit.hands(dial, 214f, 8f, hour = 0xFF151515, minute = 0xFF151515, second = 0xFFE53935) + listOf(
                t(8f, 120f, 60f, 26f, 16f, D("EEE"), wt = 800, cs = Upper),
                o(70f, 131f, 5f, 5f, s(SOFT), name = "Dot"),
            ) + (1..4).map { i ->
                t(8f + i * 62f + 14f, 120f, 60f, 26f, 16f, D("shift:+${i}d:EEE"), wt = 700, col = 0xBFFFFFFF, cs = Upper)
            }
        },
        ty("day_pill", "Big clock over a day pill", 4, 2, Clock, Date) {
            listOf(
                t(10f, 6f, 300f, 26f, 18f, D("d MMM yyyy"), wt = 800, font = "lexend", sp = 0.14f, cs = Upper),
                t(8f, 30f, 304f, 92f, 88f, T("HH:mm"), wt = 700, font = "unbounded", sp = -0.02f),
                Layer.Shape(id = newId(), name = "Day pill", frame = Frame(64f, 124f, 192f, 30f), shape = ShapeSpec.Pill, fill = lin(0xFFFF5A0A, 0x33FF5A0A, 0f)),
                t(64f, 124f, 192f, 30f, 14f, D("EEEE"), wt = 800, col = 0xFF151515, sp = 0.45f, cs = Upper, shadow = false),
            )
        },
    )
}
