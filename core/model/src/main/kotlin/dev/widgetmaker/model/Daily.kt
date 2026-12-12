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
import dev.widgetmaker.model.MixKit.P
import dev.widgetmaker.model.MixKit.R
import dev.widgetmaker.model.MixKit.T
import dev.widgetmaker.model.MixKit.Tmp
import dev.widgetmaker.model.MixKit.Weather
import dev.widgetmaker.model.MixKit.c
import dev.widgetmaker.model.MixKit.ic
import dev.widgetmaker.model.MixKit.lin
import dev.widgetmaker.model.MixKit.line
import dev.widgetmaker.model.MixKit.o
import dev.widgetmaker.model.MixKit.r
import dev.widgetmaker.model.MixKit.s
import dev.widgetmaker.model.MixKit.sk
import dev.widgetmaker.model.MixKit.sky
import dev.widgetmaker.model.MixKit.t
import dev.widgetmaker.model.TextCase.Lower
import dev.widgetmaker.model.TextCase.Upper
import dev.widgetmaker.model.geometry.Frame
import kotlin.math.atan2
import kotlin.math.hypot

/**
 * The Daily set: everyday date, time and weather layouts. A weather card with the week and a
 * clock, script weekdays, a month strip, a glowing bar, a five-day forecast, a hand-lettered
 * clock, a sideways weekday, a timeline, two bubble shapes and a spaced-out date.
 * English names, temperatures in °C.
 */
internal object DailySet {
    private const val WHITE = 0xFFFFFFFFL
    private const val INK = 0xFF1C1C1E

    private fun da(key: String, title: String, cols: Int, rows: Int, vararg topics: Topic, build: () -> List<Layer>) =
        MixKit.Design(key, title, cols, rows, topics.toSet(), pack = "Daily", build = build)

    private fun w(field: WeatherField, day: Int = 0) = TextSegment.Chip(DataRef.Weather(field, day = day))
    private val Deg = P("C")

    private fun pill(x: Float, y: Float, w: Float, h: Float, fill: Fill, name: String = "Pill") =
        Layer.Shape(id = newId(), name = name, frame = Frame(x, y, w, h), shape = ShapeSpec.Pill, fill = fill)

    private fun Layer.Shape.glow(col: Long, blur: Float, dy: Float = 0f) = copy(shadows = listOf(Shadow(c(col), 0f, dy, blur)))
    private fun Layer.Text.glow(col: Long = 0x66000000, blur: Float = 6f) = copy(style = style.copy(shadows = listOf(Shadow(c(col), 0f, 1f, blur))))

    /** Two black circles joined by a thick neck, top-right and bottom-left. */
    private fun bubbles(): List<Layer> {
        val a = 104f to 56f
        val b = 70f to 168f
        val len = hypot(a.first - b.first, a.second - b.second)
        val angle = Math.toDegrees(atan2((a.first - b.first).toDouble(), (b.second - a.second).toDouble())).toFloat()
        val neck = 100f
        val ink = s(0xFF050505)
        return listOf(
            o(a.first - 48f, a.second - 48f, 96f, 96f, ink, name = "Top bubble"),
            o(b.first - 62f, b.second - 62f, 124f, 124f, ink, name = "Bottom bubble"),
            Layer.Shape(id = newId(), name = "Neck", frame = Frame((a.first + b.first) / 2f - neck / 2f, (a.second + b.second) / 2f - len / 2f, neck, len, angle), shape = ShapeSpec.Pill, fill = ink),
        )
    }

    val designs = listOf(
        da("week_weather", "Weather, week and clock", 4, 4, Weather, Date, Clock, Battery) {
            val brown = 0xFF5A2A22L
            val pale = 0xFFE6ECEFL
            val cell = 272f / 7f
            val header = listOf(
                r(24f, 8f, 288f, 262f, s(WHITE), 26f, sh = true, name = "Card"),
                r(32f, 16f, 272f, 100f, lin(0xFF1B8FDB, 0xFF77CFF3, 0f), 20f, name = "Sky"),
                o(222f, 22f, 82f, 82f, s(0x33FFFFFF), name = "Sun glow"),
                sky(238f, 38f, 50f, 50f, tint = null),
            ) + listOf(28f to 40f, 58f to 54f, 104f to 44f, 140f to 36f, 168f to 30f).mapIndexed { i, (x, d) ->
                o(x, 116f - d * 0.62f + (if (i == 1) -6f else 0f), d, d, s(WHITE), name = "Cloud")
            } + listOf(
                t(40f, 26f, 66f, 44f, 40f, Tmp, wt = 800, font = "nunito", al = L),
                t(108f, 32f, 120f, 16f, 11f, Cond, wt = 800, font = "nunito", cs = Upper, al = L),
                t(108f, 48f, 120f, 14f, 10f, City, wt = 500, font = "nunito", al = L),
            )
            val week = (0..6).flatMap { i ->
                val back = 6 - i
                val x = 32f + i * cell
                val p = if (back == 0) "" else "shift:-${back}d:"
                if (back == 0) listOf(
                    r(x + 3f, 124f, cell - 6f, 68f, s(brown), (cell - 6f) / 2f, name = "Today"),
                    o(x + 6f, 128f, cell - 12f, cell - 12f, s(WHITE), name = "Today circle"),
                    t(x + 6f, 128f, cell - 12f, cell - 12f, 11f, D("d"), wt = 800, col = brown, font = "nunito"),
                    t(x, 168f, cell, 16f, 11f, D("EEE"), wt = 800, font = "nunito"),
                ) else listOf(
                    o(x + 5f, 129f, cell - 10f, cell - 10f, s(pale), name = "Day circle"),
                    t(x + 5f, 129f, cell - 10f, cell - 10f, 10f, D("${p}d"), wt = 700, col = 0xFF33414A, font = "nunito"),
                    t(x, 168f, cell, 16f, 10f, D("${p}EEE"), wt = 500, col = 0xFF9AA5AB, font = "nunito"),
                )
            }
            fun gauge(x: Float, icon: String, src: DataRef, vararg label: TextSegment) = listOf(
                Layer.Progress(id = newId(), name = "Gauge", frame = Frame(x, 196f, 46f, 46f), source = src, fill = s(brown), track = s(pale),
                    style = ProgressStyle.Ring(thickness = 3f, roundCaps = true)),
                o(x + 9f, 205f, 28f, 28f, s(pale), name = "Gauge face"),
                ic(icon, x + 15f, 211f, 16f, 16f, INK),
                t(x - 22f, 246f, 90f, 14f, 9f, *label, wt = 500, col = 0xFF9AA5AB, font = "nunito"),
            )
            val dial = 116f
            val face = listOf(
                o(4f, 198f, dial, dial, s(brown), st = sk(4f, WHITE), sh = true, name = "Face"),
            ) + MixKit.ticks(dial, 4f, 198f, 0xCCFFFFFF) + MixKit.hands(dial, 4f, 198f, hour = 0xFFF2A64A, minute = 0xFFF2A64A) + listOf(
                r(36f, 274f, 52f, 20f, null, 4f, st = sk(1.5f, WHITE), name = "Time box"),
                t(36f, 274f, 52f, 20f, 11f, T("HH:mm"), wt = 800, font = "nunito"),
            )
            header + week +
                gauge(176f, "bolt", DataRef.Battery(BatteryField.Percent), P("Level "), Bat) +
                gauge(246f, "storage", DataRef.Device(DeviceField.StoragePercent), P("Used "), TextSegment.Chip(DataRef.Device(DeviceField.StorageUsed))) +
                face
        },
        da("script_day", "Script weekday", 4, 2, Clock, Date) {
            listOf(
                r(0f, 0f, 320f, 160f, lin(0xFFFF4E6A, 0xFF6A3FD0, 30f), 28f, name = "Card"),
                t(0f, 20f, 320f, 30f, 24f, T("HH:mm"), wt = 600, col = INK, font = "outfit", sp = 0.06f),
                t(16f, 46f, 288f, 76f, 66f, D("EEEE"), col = INK, font = "kaushanscript"),
                t(0f, 122f, 320f, 22f, 16f, D("d MMM yyyy"), wt = 600, col = INK, font = "outfit", sp = 0.08f),
            )
        },
        da("month_strip", "Month and the week around today", 4, 2, Date, Clock) {
            val grad = lin(0xFFC40BF0, 0xFFFF4E1A, 90f)
            val cell = 296f / 7f
            listOf(
                r(0f, 0f, 320f, 160f, s(0xFFF3F3F5), 26f, sh = true, name = "Card"),
                t(22f, 18f, 186f, 46f, 30f, D("MMMM yyyy"), wt = 300, col = INK, font = "inter", al = L),
                r(216f, 22f, 88f, 36f, grad, 18f, name = "Time pill").glow(0x55A040FF, 10f, 3f),
                t(216f, 22f, 88f, 36f, 18f, T("HH : mm"), wt = 300, font = "inter"),
            ) + (0..6).flatMap { i ->
                val n = i - 3
                val p = when { n == 0 -> ""; n > 0 -> "shift:+${n}d:"; else -> "shift:${n}d:" }
                val x = 12f + i * cell
                val today = n == 0
                listOfNotNull(
                    if (today) r(x + 3f, 74f, cell - 6f, 78f, grad, 20f, name = "Today").glow(0x55A040FF, 12f, 4f) else null,
                    t(x, 84f, cell, 24f, 15f, D("${p}EEE"), wt = if (today) 500 else 300, col = if (today) INK else 0xFF7A7A7A, font = "inter"),
                    t(x, 112f, cell, 26f, 17f, D("${p}dd"), wt = if (today) 500 else 300, col = if (today) INK else 0xFF7A7A7A, font = "inter"),
                )
            }
        },
        da("glow_bar", "Clock, date and weather bar", 4, 1, Clock, Date, Weather) {
            listOf(
                r(18f, 54f, 284f, 18f, lin(0xFF3D8BFF, 0xFF5CC8FF, 0f), 5f, name = "Glow").glow(0xAA3D8BFF, 18f),
                r(8f, 6f, 304f, 58f, s(0xFF2E2E2E), 14f, name = "Card"),
                t(16f, 10f, 94f, 50f, 46f, T("HH:mm"), wt = 200, font = "inter", al = L),
                t(112f, 16f, 104f, 20f, 13f, D("EEEE"), wt = 300, font = "inter", al = L),
                t(112f, 34f, 104f, 20f, 12f, D("d MMMM yyyy"), wt = 300, font = "inter", al = L),
                sky(216f, 17f, 34f, 34f, tint = null),
                t(252f, 10f, 56f, 50f, 30f, Tmp, Deg, wt = 200, font = "inter", al = R),
            )
        },
        da("forecast_glow", "Five-day forecast", 4, 2, Weather, Date) {
            val col = 0xD9FFFFFFL
            listOf(
                r(0f, 0f, 320f, 160f, lin(0xFFFF6A1A, 0xFFE81BC7, 30f), 22f, name = "Card"),
                t(6f, 16f, 96f, 36f, 30f, Tmp, Deg, wt = 300, font = "poppins"),
                sky(28f, 54f, 52f, 52f, tint = null),
                t(6f, 112f, 96f, 30f, 11f, Cond, wt = 400, col = col, font = "poppins", cs = Lower, lines = 2),
            ) + (0..4).flatMap { i ->
                val x = 104f + i * 42f
                val p = if (i == 0) "" else "shift:+${i}d:"
                listOf(
                    t(x, 16f, 42f, 14f, 9f, D("${p}d MMM"), wt = 400, col = col, font = "poppins"),
                    sky(x + 9f, 34f, 24f, 24f, tint = WHITE, day = i),
                    t(x, 66f, 42f, 14f, 9f, P("↑"), w(WeatherField.High, i), wt = 400, col = col, font = "poppins"),
                    t(x, 80f, 42f, 14f, 9f, P("↓"), w(WeatherField.Low, i), wt = 400, col = col, font = "poppins"),
                    t(x + 1f, 98f, 40f, 26f, 8f, w(WeatherField.Condition, i), wt = 400, col = col, font = "poppins", cs = Lower, lines = 2),
                )
            }
        },
        da("marker_clock", "Hand-lettered clock", 4, 3, Clock, Date) {
            val ink = 0xFFA9CDEBL
            val navy = 0xFF0F2347L
            listOf(
                r(0f, 0f, 320f, 240f, s(navy), 26f, name = "Card"),
                t(62f, 26f, 116f, 124f, 124f, T("HH"), wt = 700, col = ink, font = "caveat", rot = -4f),
                t(166f, 70f, 22f, 60f, 64f, P(":"), wt = 700, col = ink, font = "caveat"),
                t(176f, 96f, 104f, 130f, 130f, T("mm"), wt = 700, col = ink, font = "caveat", rot = 4f),
                t(178f, 18f, 132f, 46f, 36f, D("MMMM"), wt = 700, col = ink, font = "caveat", cs = Upper),
                o(266f, 70f, 40f, 40f, s(ink), name = "Day circle"),
                t(266f, 70f, 40f, 40f, 26f, D("d"), wt = 700, col = navy, font = "caveat"),
                t(22f, 148f, 110f, 22f, 18f, P("TODAY IS"), wt = 700, col = ink, font = "caveat", al = L),
                pill(14f, 172f, 144f, 42f, s(ink), "Day pill"),
                t(14f, 172f, 144f, 42f, 26f, D("EEEE"), wt = 700, col = navy, font = "caveat", cs = Upper, rot = -3f),
            )
        },
        da("script_date", "Battery, time and a script date", 4, 3, Clock, Date, Battery) {
            val ink = 0xFF2A2A2AL
            listOf(
                r(0f, 0f, 320f, 240f, lin(0xFFC9B6F2, 0xFFF29A8A, 30f), 26f, name = "Card"),
                pill(16f, 16f, 84f, 34f, s(0xFF333333), "Battery pill"),
                ic("bolt", 28f, 25f, 16f, 16f, WHITE),
                t(46f, 16f, 48f, 34f, 15f, Bat, wt = 600, font = "figtree"),
                t(16f, 62f, 200f, 62f, 58f, T("HH:mm"), wt = 800, col = ink, font = "figtree", al = L),
                t(16f, 124f, 280f, 64f, 56f, D("EEEE"), col = ink, font = "greatvibes", al = L),
                t(16f, 186f, 290f, 40f, 32f, D("ord:d"), P(" "), D("MMMM"), P(" "), D("yyyy"), wt = 700, col = ink, font = "figtree", al = L),
            )
        },
        da("sideways_day", "Sideways weekday", 2, 4, Date) {
            listOf(
                r(0f, 0f, 160f, 320f, s(0xFFEDEDED), 24f, name = "Card"),
                t(-100f, 114f, 312f, 92f, 86f, D("EEEE"), wt = 500, col = 0xFF151515, font = "orbitron", cs = Upper, rot = -90f),
                t(-8f, 152f, 264f, 16f, 10f, D("d MMMM yyyy"), wt = 500, col = 0xFF3A3A3A, font = "orbitron", cs = Upper, sp = 0.6f, rot = -90f),
            )
        },
        da("timeline", "Time, date, weather and battery timeline", 3, 4, Clock, Date, Weather, Battery) {
            val f = "orbitron"
            listOf(
                o(16f, 22f, 52f, 52f, s(0xFF2FBF71), name = "Clock circle").glow(0x40000000, 6f, 2f),
                ic("clock", 30f, 36f, 24f, 24f, WHITE),
                Layer.Shape(id = newId(), name = "Line", frame = Frame(41f, 74f, 1.5f, 226f), fill = s(0xCCFFFFFF)),
                o(38.5f, 146f, 7f, 7f, s(WHITE), name = "Dot"),
                o(38.5f, 222f, 7f, 7f, s(WHITE), name = "Dot"),
                t(78f, 28f, 156f, 40f, 24f, T("lower:hh:mma"), wt = 700, font = f, al = L).glow(),
                t(78f, 96f, 156f, 30f, 20f, P("Today"), wt = 700, font = f, al = L).glow(),
                t(78f, 124f, 156f, 16f, 10f, D("EEEE, MMM.dd"), wt = 500, font = f, al = L).glow(),
                t(78f, 172f, 156f, 30f, 20f, Tmp, Deg, wt = 700, font = f, al = L).glow(),
                t(78f, 200f, 156f, 16f, 10f, P("In "), City, wt = 500, font = f, al = L).glow(),
                t(78f, 248f, 156f, 30f, 20f, Bat, wt = 700, font = f, al = L).glow(),
                t(78f, 276f, 156f, 16f, 10f, P("Battery left"), wt = 500, font = f, al = L).glow(),
            )
        },
        da("bubble_date", "Date in two bubbles", 2, 3, Date) {
            bubbles() + listOf(
                t(62f, 14f, 84f, 84f, 66f, D("d"), wt = 700, font = "bigshouldersdisplay"),
                t(14f, 122f, 112f, 76f, 76f, D("EEE"), wt = 800, font = "bigshouldersdisplay", al = L),
                t(18f, 196f, 100f, 20f, 14f, D("MMMM"), wt = 600, font = "inter", al = L),
            )
        },
        da("bubble_weather", "Weather in two bubbles", 2, 3, Weather) {
            bubbles() + listOf(
                sky(70f, 22f, 68f, 68f, tint = null),
                t(14f, 122f, 112f, 76f, 76f, Tmp, wt = 800, font = "bigshouldersdisplay", al = L),
                t(18f, 196f, 104f, 20f, 13f, Cond, wt = 600, font = "inter", cs = Upper, al = L),
            )
        },
        da("spaced_red", "Spaced weekday and red PM", 4, 2, Clock, Date) {
            val red = 0xFFE53935L
            listOf(
                r(0f, 0f, 320f, 160f, lin(0xFF0A0A0A, 0xFF2A0707, 90f), 24f, name = "Card"),
            ) + (0 until 9).map { i -> line(0f, 12f + i * 16f, 320f, 1f, 0x0FFFFFFF) } + listOf(
                t(0f, 20f, 320f, 32f, 22f, D("EEEE"), wt = 600, font = "montserrat", cs = Upper, sp = 0.35f),
                line(20f, 79f, 84f, 1f, 0xCCFFFFFF),
                line(216f, 79f, 84f, 1f, 0xCCFFFFFF),
                t(108f, 66f, 66f, 28f, 17f, T("h:mm"), wt = 700, font = "montserrat", al = R),
                t(179f, 66f, 32f, 28f, 17f, T("a"), wt = 700, col = red, font = "montserrat", al = L),
                t(14f, 108f, 196f, 32f, 22f, D("MMMM"), wt = 600, font = "montserrat", cs = Upper, sp = 0.35f, al = R),
                t(228f, 108f, 70f, 32f, 22f, D("dd"), wt = 600, col = red, font = "montserrat", sp = 0.2f, al = L),
            )
        },
    )
}
