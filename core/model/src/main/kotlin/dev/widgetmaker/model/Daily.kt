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
import dev.widgetmaker.model.MixKit.poly
import dev.widgetmaker.model.MixKit.NL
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
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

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
                r(24f, 8f, 288f, 262f, s(WHITE), 26f, sh = true, name = "Card").copy(
                    booleanOps = listOf(BooleanOp(PathOp.Cutout, ShapeSpec.Ellipse, Frame(-30f, 180f, 136f, 136f))),
                ),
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
        da("glass_tiles", "Glass tiles: time, forecast, battery", 4, 3, Clock, Date, Weather, Battery) {
            fun glass(x: Float, y: Float, w: Float, h: Float, rd: Float, name: String) = Glass.frostedLook(r(x, y, w, h, null, rd, name = name))
            fun day(n: Int) = D(DataFormat.withShift("dd", n.toLong(), 'd'))
            fun wkd(n: Int) = D(DataFormat.withShift("EEE", n.toLong(), 'd'))
            val font = "plusjakartasans"
            listOf(
                glass(6f, 4f, 96f, 64f, 22f, "Time tile"),
                t(6f, 10f, 96f, 26f, 20f, T("a"), wt = 800, font = font),
                t(6f, 36f, 96f, 24f, 17f, T("hh:mm"), wt = 700, font = font),
                glass(112f, 4f, 96f, 64f, 22f, "Date tile"),
                t(112f, 10f, 96f, 26f, 20f, D("dd"), wt = 800, font = font),
                t(112f, 36f, 96f, 24f, 16f, D("EEEE"), wt = 700, font = font),
                glass(218f, 4f, 96f, 64f, 22f, "Weather tile"),
                sky(253f, 9f, 26f, 26f),
                t(218f, 38f, 96f, 24f, 16f, Tmp, Deg, wt = 700, font = font),
                glass(6f, 78f, 150f, 156f, 24f, "Forecast card"),
            ) + (1..4).flatMap { n ->
                val y = 84f + (n - 1) * 37f
                listOfNotNull(
                    t(12f, y + 6f, 24f, 22f, 12f, day(n), wt = 700, font = font),
                    t(36f, y + 6f, 36f, 22f, 12f, wkd(n), wt = 700, font = font, cs = Upper),
                    sky(74f, y + 6f, 22f, 22f, tint = null, day = n),
                    t(96f, y + 6f, 56f, 22f, 12f, w(WeatherField.Low, n), P("/"), w(WeatherField.High, n), wt = 500, font = font, al = R),
                    if (n < 4) line(14f, y + 35f, 134f, 1f, 0x80FFFFFF) else null,
                )
            } + listOf(
                glass(166f, 78f, 148f, 156f, 24f, "Battery card"),
                t(178f, 84f, 110f, 46f, 40f, Bat, wt = 800, font = font, al = L, name = "Percent"),
                t(180f, 128f, 120f, 16f, 11f, TextSegment.Chip(DataRef.Battery(BatteryField.Charging)), wt = 600, font = font, al = L, name = "Charging"),
                Layer.Progress(
                    id = newId(), name = "Battery level", frame = Frame(186f, 152f, 98f, 40f), source = DataRef.Battery(),
                    shape = ShapeSpec.Rectangle(CornerRadii.all(13f)), fill = s(0xFF4CF07E), track = s(0x40FFFFFF),
                ),
                r(285f, 164f, 6f, 16f, s(0x80FFFFFF), corners = CornerRadii(0f, 4f, 4f, 0f), name = "Battery tip"),
                ic("plug", 226f, 196f, 18f, 18f, 0xCCFFFFFF),
                line(234.5f, 213f, 1.5f, 21f, 0xCCFFFFFF),
            )
        },
        da("folder_week", "Folder with days and forecast", 4, 4, Clock, Date, Weather) {
            val pink = 0xFFE91E63L
            val font = "plusjakartasans"
            listOf(
                Glass.frostedLook(r(10f, 10f, 300f, 240f, null, 28f, name = "Glass card"), tint = Argb.hex(0xFF888888)),
            ) + (0 until 6).flatMap { i ->
                val x = 20f + i * 47f
                listOf(
                    o(x, 20f, 40f, 40f, s(if (i == 0) pink else 0x26FFFFFF), name = if (i == 0) "Today" else "Day $i"),
                    t(x, 20f, 40f, 40f, 16f, D(DataFormat.withShift("d", i.toLong(), 'd')), wt = 700, col = if (i == 0) WHITE else 0xCCFFFFFF, font = font),
                )
            } + listOf(
                t(110f, 66f, 190f, 28f, 21f, D("MMMM yyyy"), wt = 700, col = 0xD9FFFFFF, font = font, al = R),
                t(110f, 94f, 190f, 20f, 14f, P("Good "), D("daypart"), wt = 500, col = 0xD9FFFFFF, font = font, al = R),
                r(10f, 114f, 136f, 60f, s(0xFF000000), 24f, name = "Folder tab"),
                r(10f, 140f, 300f, 170f, s(0xFF000000), 24f, name = "Folder"),
                t(24f, 120f, 120f, 24f, 20f, T("HH:mm"), wt = 700, col = 0xFFE0E0E0, font = font, al = L),
                t(24f, 142f, 180f, 30f, 24f, D("EEEE"), wt = 700, col = 0xFFE0E0E0, font = font, al = L),
                t(24f, 172f, 220f, 20f, 14f, P("It's "), Cond, wt = 400, col = 0x99FFFFFF, font = font, al = L),
                r(20f, 200f, 64f, 100f, s(0xFF1C1C1E), 18f, st = sk(1f, 0x22FFFFFF), name = "Today tile"),
                t(20f, 206f, 64f, 14f, 9f, P("Today's"), wt = 700, col = 0x80FFFFFF, font = font),
                sky(32f, 228f, 40f, 40f, tint = null),
                t(20f, 272f, 64f, 20f, 14f, Tmp, Deg, wt = 400, col = 0x99FFFFFF, font = font),
                r(92f, 200f, 208f, 100f, s(0xFF141414), 20f, st = sk(1f, 0x22FFFFFF), name = "Forecast panel"),
            ) + (1..4).flatMap { n ->
                val x = 98f + (n - 1) * 50f
                listOf(
                    r(x, 206f, 46f, 88f, s(0xFF2A2A2C), 23f, name = "Day $n pill"),
                    t(x, 216f, 46f, 14f, 9f, D(DataFormat.withShift("EEE", n.toLong(), 'd')), wt = 700, col = 0xB3FFFFFF, font = font, cs = Upper),
                    sky(x + 9f, 236f, 28f, 28f, tint = null, day = n),
                    t(x, 270f, 46f, 14f, 8f, w(WeatherField.Low, n), P("/"), w(WeatherField.High, n), wt = 500, col = 0xB3FFFFFF, font = font),
                )
            }
        },
        da("blocky_day", "Blocky weekday", 4, 2, Clock, Date) {
            listOf(
                t(196f, 34f, 100f, 26f, 18f, T("HH:mm"), wt = 600, col = 0xFFF2F23C, font = "orbitron", al = R).glow(0x40000000, 4f),
                t(16f, 58f, 288f, 58f, 50f, D("EEEE"), wt = 900, font = "orbitron", cs = Upper).glow(0x40000000, 6f),
                t(40f, 116f, 260f, 30f, 22f, D("ord:d"), P(" "), D("MMMM"), wt = 300, font = "outfit", al = L).glow(0x40000000, 4f),
            )
        },
        da("mint_pills", "Mint pills: time, battery, forecast", 4, 2, Clock, Date, Weather, Battery) {
            val ink = 0xFF0E2A20L
            val soft = 0xFF3B5E50L
            fun pill(y: Float, h: Float, name: String) = r(8f, y, 304f, h, lin(0xE6CFEBDD, 0xCCA9D8C2, 0f), h / 2f, st = sk(1.2f, 0xB3FFFFFF), name = name)
                .copy(shadows = listOf(Shadow(c(0x26000000), 0f, 3f, 10f)))
            listOf(
                pill(8f, 64f, "Top pill"),
                o(18f, 16f, 48f, 48f, s(0xFF1E8A62), name = "Day circle"),
                t(18f, 16f, 48f, 48f, 22f, D("d"), wt = 700, font = "outfit"),
                t(76f, 14f, 140f, 28f, 21f, T("h:mm a"), wt = 700, col = ink, font = "outfit", al = L),
                t(76f, 40f, 150f, 20f, 13f, D("EEEE, d MMM"), wt = 400, col = soft, font = "outfit", al = L),
                ic("battery", 230f, 29f, 14f, 22f, ink),
                t(248f, 24f, 56f, 30f, 19f, Bat, wt = 600, col = ink, font = "outfit", al = L),
                pill(84f, 68f, "Forecast pill"),
                r(18f, 89f, 54f, 58f, s(0x73FFFFFF), 20f, st = sk(1f, 0x99FFFFFF), name = "Today highlight"),
            ) + (0..4).flatMap { n ->
                val x = 16f + n * 58f
                listOf(
                    t(x, 92f, 58f, 16f, 12f, if (n == 0) P("Today") else D(DataFormat.withShift("EEE", n.toLong(), 'd')), wt = if (n == 0) 600 else 400, col = ink, font = "outfit"),
                    sky(x + 19f, 110f, 20f, 18f, tint = 0xFF5C8C7A, day = n),
                    t(x, 128f, 58f, 18f, 14f, if (n == 0) Tmp else w(WeatherField.High, n), wt = 600, col = ink, font = "outfit"),
                )
            }
        },
        da("neo_battery_days", "Battery bar and four days", 4, 2, Battery, Date) {
            val pink = 0xFFFF00C8L
            val indigo = 0xFF3B3FA8L
            fun soft(l: Layer.Shape) = l.copy(shadows = listOf(Shadow(c(0x99000000), 3f, 4f, 8f), Shadow(c(0x14FFFFFF), -2f, -2f, 6f)))
            listOf(
                r(0f, 0f, 320f, 160f, s(0xFF141414), 24f, name = "Card"),
                t(16f, 12f, 180f, 28f, 20f, P("Battery lvl."), wt = 700, font = "outfit", al = L),
                ic("bolt", 240f, 16f, 18f, 18f),
                t(258f, 14f, 50f, 22f, 12f, Bat, col = 0xFF8E8E93, font = "outfit", al = R),
                soft(r(16f, 46f, 288f, 18f, s(0xFF1A1A1A), 9f, name = "Bar track")),
                Layer.Progress(
                    id = newId(), name = "Battery level", frame = Frame(16f, 46f, 288f, 18f), source = DataRef.Battery(),
                    shape = ShapeSpec.Pill, fill = lin(pink, indigo, 0f), track = s(0x00000000),
                ),
            ) + (0..3).flatMap { i ->
                val x = 16f + i * 76f
                listOf(
                    soft(r(x, 82f, 60f, 62f, if (i == 0) lin(pink, indigo, 90f) else s(0xFF161616), 16f, name = if (i == 0) "Today" else "Day $i")),
                    t(x, 90f, 60f, 26f, 19f, D(DataFormat.withShift("dd", i.toLong(), 'd')), wt = 700, font = "outfit"),
                    t(x, 116f, 60f, 18f, 12f, D(DataFormat.withShift("EEE", i.toLong(), 'd')), wt = 400, col = if (i == 0) 0xCCFFFFFF else 0xFF8E8E93, font = "outfit", cs = Upper),
                )
            }
        },
        da("leaf_glass_sun", "Glass clock with sunrise and sunset", 4, 2, Clock, Date) {
            listOf(
                Glass.frostedLook(r(4f, 4f, 312f, 152f, null, 22f, name = "Glass card"), tint = Argb.hex(0xFF9AA5A0)),
                t(4f, 10f, 312f, 64f, 58f, T("HH:mm"), wt = 200, font = "outfit"),
                t(4f, 74f, 312f, 22f, 15f, D("EEEE, MMMM d"), wt = 300, font = "outfit"),
                r(30f, 108f, 120f, 34f, lin(0xFFFF6A00, 0xFFEE0979, 0f), 17f, st = sk(2f, 0x33FFFFFF), name = "Sunrise pill"),
                ic("sun", 42f, 116f, 18f, 18f),
                t(64f, 108f, 82f, 34f, 12f, P("Sunrise "), TextSegment.Chip(DataRef.Sun(SunField.Sunrise24)), wt = 400, font = "outfit", al = L),
                r(170f, 108f, 120f, 34f, lin(0xFFB39DDB, 0xFF1E88E5, 0f), 17f, st = sk(2f, 0x33FFFFFF), name = "Sunset pill"),
                ic("moon", 182f, 116f, 18f, 18f),
                t(204f, 108f, 82f, 34f, 12f, P("Sunset "), TextSegment.Chip(DataRef.Sun(SunField.Sunset24)), wt = 400, font = "outfit", al = L),
            )
        },
        da("venn_time", "Two overlapping circles", 4, 2, Clock, Date, Weather) {
            listOf(
                r(8f, 16f, 304f, 128f, s(0xFFF2F2F2), 40f, name = "Card").glow(0x22000000, 16f, 4f),
                o(24f, 34f, 92f, 92f, lin(0xFFC6DD4A, 0xFF55A630, 135f), name = "Hour circle"),
                o(96f, 34f, 92f, 92f, lin(0xFFC9E8F5, 0xFF5AAACF, 135f), name = "Minute circle"),
                t(24f, 60f, 92f, 40f, 24f, T("HH"), wt = 700, col = 0xFF22313A, font = "outfit"),
                t(96f, 60f, 92f, 40f, 24f, T("mm"), wt = 700, col = 0xFF22313A, font = "outfit"),
                o(198f, 64f, 12f, 12f, lin(0xFFC6DD4A, 0xFF55A630, 135f)),
                t(214f, 60f, 94f, 20f, 10f, D("EEEE, d MMM yyyy"), col = 0xFF7A7F87, font = "outfit", al = L),
                o(198f, 86f, 12f, 12f, lin(0xFFC9E8F5, 0xFF5AAACF, 135f)),
                t(214f, 82f, 94f, 20f, 10f, Cond, P(" with "), Tmp, Deg, col = 0xFF7A7F87, font = "outfit", al = L),
            )
        },
        da("candy_time", "Candy gradient time", 4, 1, Clock) {
            listOf(
                t(0f, -6f, 320f, 92f, 84f, T("hh:mm"), T("a"), wt = 800, font = "baloo2",
                    fill = Fill.Linear(listOf(ColorStop(0f, c(0xFFF472F2)), ColorStop(0.5f, c(0xFFF7A06A)), ColorStop(1f, c(0xFFFFC107))), 0f))
                    .let { it.copy(style = it.style.copy(shadows = listOf(Shadow(c(0xFF1A1A1A), 4f, 4f, 0f)))) },
            )
        },
        da("pill_week", "Five day pills", 4, 2, Date) {
            listOf(r(0f, 0f, 320f, 160f, s(0xFFEBEBEB), 24f, name = "Card")) + (-2..2).flatMap { n ->
                val x = 14f + (n + 2) * 60f
                val today = n == 0
                val y = if (today) 62f else 52f
                listOfNotNull(
                    if (today) poly(x + 17f, 16f, 12f, 8f, 3, s(0xFF1A1A1A), rot = 180f, name = "Marker") else null,
                    t(x - 4f, if (today) 26f else 20f, 54f, 22f, 15f, D(DataFormat.withShift("EEE", n.toLong(), 'd')), col = 0xFF2A2A2A, font = "vt323", cs = Upper),
                    r(x, y, 46f, 86f, s(0xFF1B1C1E), 23f, name = "Day pill"),
                    o(x + 5f, y + 5f, 36f, 36f, s(if (today) 0xFFE01818 else 0xFF464646), name = "Day circle"),
                    t(x + 5f, y + 5f, 36f, 36f, 13f, D(DataFormat.withShift("dd", n.toLong(), 'd')), font = "spacemono"),
                )
            }
        },
        da("battery_capsule", "Yellow battery capsule", 4, 2, Battery) {
            listOf(
                r(8f, 12f, 304f, 136f, s(0xFFF2F2F2), 36f, name = "Card").glow(0x26000000, 14f, 4f),
                r(30f, 22f, 64f, 116f, s(0xFFF7F7F7), 32f, name = "Capsule well").glow(0x22000000, 8f, 2f),
                Layer.Progress(
                    id = newId(), name = "Battery level", frame = Frame(34f, 26f, 56f, 108f), source = DataRef.Battery(),
                    style = ProgressStyle.Bar(FillDirection.BottomToTop), shape = ShapeSpec.Pill,
                    fill = lin(0xFFFFDE3B, 0xFFEE9B40, 90f), track = s(0xFFE8E8E8),
                ),
                ic("bolt", 52f, 70f, 20f, 20f, 0xFF1A1A1A),
                t(112f, 46f, 190f, 34f, 24f, P("Battery Lvl."), wt = 800, col = 0xFF111111, font = "outfit", al = L),
                t(112f, 80f, 190f, 40f, 16f, Bat, P(", "), TextSegment.Chip(DataRef.Battery(BatteryField.Charging)), col = 0xFF4A4A4A, font = "outfit", al = L, lines = 2),
            )
        },
        da("sunset_date", "Sunset gradient date pill", 4, 1, Date) {
            listOf(
                r(8f, 8f, 304f, 64f, lin(0xFFFFE135, 0xFFF0457A, 0f), 32f, name = "Pill"),
                t(8f, 8f, 304f, 64f, 16f, D("EEEE, d MMM yyyy"), wt = 600, col = 0xFF141414, font = "outfit"),
            )
        },
        da("lcd_clock", "LCD clock", 4, 2, Clock) {
            listOf(
                r(10f, 14f, 300f, 132f, s(0xFFEDEDED), 34f, st = sk(4f, 0xFFFFFFFF), name = "Card").glow(0x22000000, 14f, 4f),
                t(30f, 38f, 220f, 84f, 74f, T("hh:mm"), font = "sharetechmono", col = 0xFF111111),
                o(256f, 58f, 14f, 14f, s(0xFFEF4A7A), name = "Dot"),
                t(250f, 80f, 40f, 22f, 15f, T("a"), wt = 700, col = 0xFF111111, font = "inter"),
            )
        },
        da("warm_stack", "Warm weather, battery and forecast", 4, 4, Weather, Battery, Date) {
            val divider = 0x99FFFFFFL
            listOf(
                r(8f, 10f, 304f, 98f, lin(0xFFFF4848, 0xFFFF8A2B, 0f), 22f, name = "Weather card"),
                sky(10f, -4f, 78f, 56f, tint = null),
                t(18f, 54f, 70f, 22f, 15f, P("↑ "), w(WeatherField.High), wt = 700, al = L),
                t(18f, 78f, 70f, 22f, 15f, P("↓ "), w(WeatherField.Low), wt = 700, al = L),
                t(150f, 10f, 150f, 52f, 46f, Tmp, wt = 400, al = R),
                t(110f, 62f, 190f, 20f, 14f, Cond, wt = 500, al = R),
                t(110f, 82f, 190f, 18f, 11f, City, wt = 400, col = 0xE6FFFFFF, al = R),
                r(8f, 118f, 304f, 88f, null, 20f, st = sk(2f, 0xFFFFFFFF), name = "Middle card"),
                r(18f, 128f, 118f, 68f, lin(0xFF3FC5F0, 0xFF1D4ED8, 0f), 18f, name = "Battery tile"),
                ic("battery", 26f, 146f, 22f, 32f, 0xCCE3F2FD),
                t(52f, 136f, 82f, 30f, 22f, Bat, wt = 600, al = L),
                t(52f, 164f, 82f, 18f, 11f, TextSegment.Chip(DataRef.Battery(BatteryField.Charging)), al = L),
                t(142f, 130f, 162f, 20f, 12f, P("Sunrise at "), TextSegment.Chip(DataRef.Sun(SunField.Sunrise)), al = R),
                t(142f, 152f, 162f, 20f, 12f, P("Sunset at "), TextSegment.Chip(DataRef.Sun(SunField.Sunset)), al = R),
                t(142f, 174f, 162f, 20f, 12f, P("Low tonight "), w(WeatherField.Low), al = R),
                r(8f, 216f, 304f, 96f, lin(0xFF7C9CFF, 0xFF1E3A8A, 0f), 22f, name = "Forecast card"),
            ) + (0..4).flatMap { n ->
                val x = 8f + n * 60.8f
                listOfNotNull(
                    t(x, 226f, 60.8f, 18f, 12f, D(DataFormat.withShift("EEE", n.toLong(), 'd')), wt = 700, cs = Upper),
                    sky(x + 18f, 248f, 26f, 26f, tint = null, day = n),
                    t(x, 280f, 60.8f, 20f, 14f, w(WeatherField.High, n), wt = 700),
                    if (n < 4) line(x + 60.8f, 230f, 1.5f, 66f, divider) else null,
                )
            }
        },
        da("tick_ring", "Tick ring clock", 3, 3, Clock, Date, Battery) {
            val size = 240f
            val cx = size / 2f
            val ticks = (0 until 60).map { i ->
                val a = 2 * PI * i / 60 - PI / 2
                val rr = 104f
                val x = cx + rr * cos(a).toFloat()
                val y = cx + rr * sin(a).toFloat()
                r(x - 1f, y - 5f, 2f, 10f, s(0xE6FFFFFF), 1f, rot = (i * 6f), name = "Tick")
            }
            listOf(o(4f, 4f, 232f, 232f, s(0x33FFFFFF), name = "Face")) + ticks + listOf(
                o(56f, 56f, 128f, 128f, null, st = sk(1f, 0xFFFFFFFF), name = "Inner ring"),
                t(56f, 78f, 128f, 18f, 11f, D("EEE"), P(" "), D("ord:d"), font = "spacemono"),
                t(60f, 98f, 120f, 40f, 32f, T("hh:mm"), wt = 700, font = "doto"),
                t(56f, 142f, 128f, 18f, 11f, T("a"), font = "spacemono"),
                t(186f, 106f, 44f, 30f, 9f, Bat, NL, P("batt."), font = "spacemono", lines = 2, al = L),
            )
        },
        da("dot_matrix", "Dot matrix clock with weather", 4, 2, Clock, Weather) {
            listOf(
                r(4f, 20f, 312f, 120f, s(0xFFD4D4D4), 60f, name = "Card"),
                r(4f, 20f, 66f, 120f, s(0xFFA9A9A9), 33f, name = "Side pill"),
                sky(14f, 30f, 46f, 40f, tint = 0xFF222222),
                t(4f, 92f, 66f, 22f, 15f, TextSegment.Chip(DataRef.Sun(SunField.Sunrise24)), col = 0xFF222222, font = "inter", wt = 300),
                o(33f, 120f, 8f, 8f, s(0xFF222222)),
                t(84f, 44f, 196f, 72f, 60f, T("hh:mm"), col = 0xFF141414, font = "doto", wt = 700),
                t(278f, 46f, 30f, 18f, 11f, T("a"), col = 0xFF222222, font = "inter", al = L),
            )
        },
        da("dusk_days", "Dusk weekday with five day circles", 4, 4, Date, Weather) {
            val white = 0xFFFFFFFFL
            listOf(
                r(0f, 0f, 320f, 320f, lin(0xFF234A85, 0xFFC4A096, 90f), 28f, name = "Card"),
                sky(126f, 14f, 68f, 54f, tint = null),
                t(0f, 70f, 320f, 40f, 34f, D("EEEE"), wt = 800, font = "lexend", cs = Upper, sp = 0.06f),
                line(159.25f, 116f, 1.5f, 24f, white),
            ) + listOf(-2 to 0f, -1 to 30f, 1 to 30f, 2 to 0f).flatMap { (n, dy) ->
                val cx = 160f + n * 52f + (if (n < 0) -18f else 18f)
                val d = if (dy == 0f) 44f else 38f
                val top = 150f + dy
                buildList {
                    add(o(cx - d / 2f, top, d, d, null, st = sk(1.5f, white), name = "Day ${if (n > 0) "+" else ""}$n"))
                    add(t(cx - d / 2f, top, d, d, if (d > 40f) 16f else 13f, D(DataFormat.withShift("dd", n.toLong(), 'd')), wt = 600, font = "lexend"))
                    add(line(cx - 0.75f, top + d + 8f, 1.5f, 34f, white))
                    if (n > 0) {
                        add(sky(cx - 14f, top + d + 48f, 28f, 26f, tint = null, day = n))
                        add(t(cx - 30f, top + d + 76f, 60f, 16f, 10f, w(WeatherField.Low, n), P("/"), w(WeatherField.High, n), col = 0xE6FFFFFF))
                    } else {
                        add(t(cx - 30f, top + d + 50f, 60f, 18f, 12f, D(DataFormat.withShift("EEE", n.toLong(), 'd')), wt = 600, col = 0xE6FFFFFF, cs = Upper))
                    }
                }
            } + listOf(
                o(136f, 148f, 48f, 48f, s(white), name = "Today"),
                t(136f, 148f, 48f, 48f, 18f, D("dd"), wt = 700, col = 0xFF222222, font = "lexend"),
                line(159.25f, 204f, 1.5f, 40f, white),
                t(100f, 248f, 120f, 44f, 40f, Tmp, wt = 500, font = "lexend"),
                t(80f, 292f, 160f, 18f, 12f, Cond, wt = 500, cs = Upper),
            )
        },
        da("rainbow_clock", "Rainbow ring clock", 3, 3, Clock) {
            val ring = Fill.Sweep(
                listOf(0f to 0xFFE5453AL, 0.25f to 0xFFF2B705L, 0.42f to 0xFF34A853L, 0.55f to 0xFF4FA3D9L, 0.75f to 0xFF4285F4L, 0.88f to 0xFF9B8FE8L, 1f to 0xFFE5453AL)
                    .map { (at, col) -> ColorStop(at, c(col)) },
                startAngle = -90f,
            )
            val marks = listOf(0xFFB23A2EL, 0xFFB23A2EL, 0xFFB5523AL, 0xFFC9A227L, 0xFF8E7A2AL, 0xFF2E7D45L, 0xFF5E87A8L, 0xFF3D6FB8L, 0xFF3D6FB8L, 0xFF3D6FB8L, 0xFF7672B8L, 0xFF9A3D35L)
            val cx = 120f
            val face = listOf(
                o(6f, 6f, 228f, 228f, ring, name = "Rainbow ring"),
                o(13f, 13f, 214f, 214f, s(0xFF303233), name = "Face"),
            )
            val ticks = (0 until 12).map { i ->
                val a = 2 * PI * i / 12 - PI / 2
                val rr = 82f
                val x = cx + rr * cos(a).toFloat()
                val y = cx + rr * sin(a).toFloat()
                when (i) {
                    0 -> poly(x - 14f, y - 12f, 28f, 26f, 3, s(marks[i]), rot = 180f, name = "Twelve")
                    3 -> t(x - 18f, y - 22f, 36f, 44f, 38f, P("3"), col = 0xFFE0B04AL, font = "kaushanscript", name = "Three")
                    6 -> r(x - 8f, y - 16f, 16f, 32f, s(marks[i]), 8f, name = "Six")
                    9 -> r(x - 16f, y - 8f, 32f, 16f, s(marks[i]), 8f, name = "Nine")
                    else -> o(x - 8f, y - 8f, 16f, 16f, s(marks[i]), name = "Dot")
                }
            }
            face + ticks + MixKit.hands(214f, 13f, 13f, hour = 0xFF6F8FE8, minute = 0xFFA3A6F2, second = 0xFFE3C44B, center = 0xFFE3C44B)
        },
        da("storage_ram_pills", "Storage and RAM pills", 4, 1) {
            fun pill(y: Float, field: DeviceField, label: DeviceField, icon: String, col: Long) = listOf(
                Layer.Progress(
                    id = newId(), name = "${field.label} bar", frame = Frame(8f, y, 304f, 32f), source = DataRef.Device(field),
                    shape = ShapeSpec.Pill, fill = s(col), track = s(0x99303438),
                ),
                ic(icon, 22f, y + 6f, 20f, 20f, 0xFFFFFFFF),
                t(150f, y, 146f, 32f, 19f, TextSegment.Chip(DataRef.Device(label)), wt = 500, al = R, font = "inter"),
            )
            pill(6f, DeviceField.StoragePercent, DeviceField.StorageUsed, "storage", 0xFF5BC3CF) +
                pill(42f, DeviceField.RamPercent, DeviceField.RamUsed, "memory", 0xFF3D8BF2)
        },
        da("dot_clock_battery", "Dot clock and battery", 4, 1, Clock, Battery) {
            val navy = 0xE6262B48L
            val dim = 0x40FFFFFFL
            val blue = 0xFF8FD3F7L
            listOf(
                r(2f, 4f, 186f, 72f, s(navy), 20f, name = "Clock card"),
                t(12f, 10f, 70f, 60f, 44f, P("88"), col = dim, font = "doto", wt = 900, al = R, name = "Unlit dots"),
                t(108f, 10f, 70f, 60f, 44f, P("88"), col = dim, font = "doto", wt = 900, al = L, name = "Unlit dots"),
                t(12f, 10f, 70f, 60f, 44f, T("HH"), col = 0xFFFFFFFF, font = "doto", wt = 900, al = R, name = "Hours"),
                t(82f, 10f, 26f, 60f, 44f, P(":"), col = blue, font = "doto", wt = 900, name = "Colon"),
                t(108f, 10f, 70f, 60f, 44f, T("mm"), col = 0xFFFFFFFF, font = "doto", wt = 900, al = L, name = "Minutes"),
                r(194f, 4f, 124f, 72f, s(navy), 20f, name = "Battery card"),
                t(200f, 8f, 112f, 38f, 30f, Bat, col = 0xFFFFFFFF, font = "doto", wt = 900, name = "Battery"),
            ) + listOf(50f, 60f).map { y ->
                Layer.Progress(
                    id = newId(), name = "Battery dots", frame = Frame(206f, y, 100f, 8f), source = DataRef.Battery(),
                    style = ProgressStyle.Bar(pattern = ProgressPattern.Dots, count = 13, gap = 0f), fill = s(blue), track = s(dim),
                )
            }
        },
        da("clay_weather", "Clay weather card", 3, 2, Weather) {
            val amber = 0xFFF5A742L
            listOf(
                r(0f, 0f, 240f, 160f, s(0xFF26282B), 28f, name = "Card"),
                sky(10f, 30f, 104f, 96f, tint = null, style = IconStyle.Clay),
                t(118f, 4f, 112f, 62f, 54f, Tmp, wt = 300, col = 0xFFF2F2F2, font = "inter", al = R, name = "Temperature"),
                t(118f, 64f, 112f, 44f, 17f, Cond, col = amber, font = "inter", al = L, lines = 2, lh = 1.1f, name = "Condition"),
                ic("location", 118f, 112f, 16f, 18f, amber),
                t(138f, 110f, 92f, 22f, 15f, City, col = 0xFFD9D9D9, font = "inter", al = L, name = "City"),
                t(16f, 134f, 120f, 18f, 11f, D("EEE d MMM"), col = 0xFF8A8D92, font = "inter", al = L, name = "Date"),
                t(130f, 134f, 96f, 18f, 11f, P("H "), w(WeatherField.High), P("  L "), w(WeatherField.Low), col = 0xFF8A8D92, font = "inter", al = R, name = "High and low"),
            )
        },
        da("amber_reflection", "Amber clock with reflection", 4, 2, Clock, Date) {
            val amber = 0xFFF2A65AL
            listOf(
                r(0f, 0f, 320f, 160f, lin(0xFF2E2A26, 0xFF121110, 90f), 28f, name = "Card"),
                t(8f, 0f, 304f, 80f, 76f, T("HH:mm"), wt = 300, col = amber, font = "outfit", name = "Time").glow(0xCCE07A20, 16f),
                t(8f, 56f, 304f, 80f, 76f, T("HH:mm"), wt = 300, font = "outfit", fill = lin(0x00F2A65A, 0x80F2A65A, 90f), name = "Reflection")
                    .let { it.copy(frame = it.frame.copy(flipY = true)) },
                r(0f, 100f, 320f, 60f, lin(0x00121110, 0xE6121110, 90f), corners = CornerRadii(0f, 0f, 28f, 28f), name = "Fade"),
                t(10f, 126f, 300f, 24f, 15f, D("EEEE, d MMMM"), wt = 500, col = 0xFFF4EDE4, font = "inter", cs = Upper, sp = 0.14f, name = "Date"),
            )
        },
        da("frost_dash", "Frosted weather, week and clock", 4, 4, Weather, Date, Clock, Battery) {
            val navy = 0xFF2D5A80L
            val ice = 0xFFDCE8F5L
            val card = Glass.frostedLook(r(10f, 2f, 300f, 258f, null, 34f, name = "Frosted card"), frost = 20f).copy(
                fill = Fill.Linear(listOf(ColorStop(0f, Argb.White.withAlpha(0.55f)), ColorStop(1f, Argb.White.withAlpha(0.32f))), angle = 120f),
                booleanOps = listOf(BooleanOp(PathOp.Cutout, ShapeSpec.Ellipse, Frame(-16f, 180f, 144f, 144f))),
            )
            listOf(
                card,
                r(20f, 12f, 280f, 88f, s(0x99D3E3F2), 26f, name = "Weather banner"),
                r(196f, 12f, 104f, 88f, s(0x99A9B9CE), 26f, name = "Sky panel"),
                r(20f, 82f, 176f, 18f, s(0xF2FFFFFF), corners = CornerRadii(0f, 0f, 0f, 26f), name = "Cloud base"),
                o(22f, 70f, 44f, 30f, s(0xF2FFFFFF), name = "Cloud"),
                o(54f, 60f, 56f, 40f, s(0xF2FFFFFF), name = "Cloud"),
                o(100f, 66f, 50f, 34f, s(0xF2FFFFFF), name = "Cloud"),
                o(140f, 72f, 50f, 28f, s(0xF2FFFFFF), name = "Cloud"),
                o(176f, 80f, 40f, 20f, s(0xF2FFFFFF), name = "Cloud"),
                sky(210f, 22f, 76f, 68f, tint = null, style = IconStyle.Clay),
                t(32f, 20f, 156f, 30f, 22f, Tmp, P(" "), Cond, wt = 600, col = navy, font = "lexend", al = L, name = "Weather"),
                t(32f, 48f, 156f, 18f, 13f, City, wt = 500, col = 0xFF4C6E8E, font = "lexend", al = L, name = "City"),
            ) + (0 until 6).flatMap { i ->
                val x = 20f + i * 47f
                val today = i == 0
                buildList {
                    if (today) add(r(x, 110f, 44f, 76f, s(navy), 22f, name = "Today"))
                    add(o(x + 5f, 115f, 34f, 34f, s(if (today) ice else 0xCCDCE8F5), name = "Day"))
                    add(t(x + 5f, 115f, 34f, 34f, 10f, D(if (today) "EEE" else "shift:+${i}d:EEE"), wt = 600, col = navy, font = "lexend", name = "Day name"))
                    add(t(x, 154f, 44f, 26f, 17f, D(if (today) "d" else "shift:+${i}d:d"), wt = 600, col = if (today) 0xFFFFFFFF else navy, font = "lexend", name = "Date"))
                }
            } + listOf(
                Layer.Progress(
                    id = newId(), name = "Battery ring", frame = Frame(170f, 196f, 56f, 56f), source = DataRef.Battery(),
                    style = ProgressStyle.Ring(thickness = 5f), fill = s(navy), track = s(0x00000000),
                ),
                o(179f, 205f, 38f, 38f, s(0xCCDCE8F5), name = "Battery dot"),
                ic("bolt", 189f, 215f, 18f, 18f, navy),
                o(240f, 198f, 52f, 52f, s(0x66FFFFFF), st = sk(3f, 0x99FFFFFF), name = "RAM dot"),
                t(240f, 207f, 52f, 34f, 12f, TextSegment.Chip(DataRef.Device(DeviceField.RamPercent)), NL, P("RAM"), wt = 600, col = navy, font = "lexend", lines = 2, lh = 1.05f, name = "RAM used"),
                o(2f, 190f, 128f, 128f, lin(0xFFF6C46A, 0xCCF3B455, 120f), name = "Clock rim").glow(0x33000000, 10f, 3f),
            ) + (0 until 36).map { i ->
                val a = 2 * PI * i / 36 - PI / 2
                o(66f + 57f * cos(a).toFloat() - 1.5f, 254f + 57f * sin(a).toFloat() - 1.5f, 3f, 3f, s(0xFF6B5430), name = "Rim dot")
            } + listOf(o(14f, 202f, 104f, 104f, s(navy), name = "Face")) +
                MixKit.hands(104f, 14f, 202f, hour = ice, minute = 0xFFFFFFFF, center = ice)
        },
        da("fun_fact", "Fun fact calendar", 2, 2, Date) { FunFactCalendar.layers() },
        da("soft_card", "Soft card: weather, date and time", 2, 2, Weather, Date, Clock) {
            val ink = 0xFF111214L
            listOf(
                r(0f, 0f, 160f, 160f, s(0xFFE9EAEE), 26f, name = "Card").glow(0x40000000, 10f, 4f),
                t(16f, 14f, 86f, 42f, 36f, Tmp, wt = 600, col = ink, font = "inter", al = L, name = "Temperature"),
                sky(104f, 16f, 44f, 36f, tint = null),
                ic("location", 16f, 58f, 14f, 14f, 0xFF55585EL),
                t(33f, 55f, 110f, 20f, 13f, City, wt = 400, col = 0xFF55585EL, font = "inter", al = L, name = "Place"),
                t(14f, 96f, 132f, 18f, 11f, D("EEE, MMMM d"), wt = 400, col = ink, font = "inter", al = R, name = "Date"),
                t(14f, 112f, 132f, 38f, 34f, T("h:mm"), wt = 500, col = ink, font = "inter", al = R, name = "Time"),
            )
        },
        da("today_four", "Today and the next four days", 4, 2, Weather, Date) {
            val cyan = 0xFF35D3E4L
            listOf(
                r(0f, 0f, 320f, 160f, lin(0xD9404E58, 0xD96B3F52, 20f), 28f, st = sk(1.5f, 0x5598E3DA), name = "Card"),
                r(10f, 10f, 122f, 140f, lin(0xFF3E8C94, 0xFF2C5763, 90f), 20f, st = sk(1f, 0x8840DCE0), name = "Today panel"),
                t(10f, 18f, 122f, 20f, 14f, P("Today"), wt = 500, col = cyan, font = "lexend", name = "Today"),
                sky(49f, 46f, 44f, 36f, tint = null),
                t(10f, 88f, 122f, 36f, 30f, Tmp, wt = 300, col = WHITE, font = "lexend", name = "Temperature"),
                t(10f, 124f, 122f, 16f, 10f, P("Low "), w(WeatherField.Low), wt = 300, col = 0xB3FFFFFFL, font = "lexend", name = "Low"),
            ) + (1..4).flatMap { i ->
                val y = 11f + (i - 1) * 36f
                listOf(
                    r(140f, y, 170f, 30f, s(0x1FFFFFFF), 10f, st = sk(1f, 0x14FFFFFF), name = "Day row"),
                    t(152f, y, 50f, 30f, 12f, D("shift:+${i}d:EEE"), wt = 400, col = 0xE6FFFFFFL, font = "lexend", al = L, name = "Day"),
                    sky(208f, y + 7f, 20f, 16f, tint = null, day = i),
                    t(244f, y, 56f, 30f, 13f, w(WeatherField.High, i), wt = 400, col = WHITE, font = "lexend", al = R, name = "High"),
                )
            }
        },
        da("arch_tiles", "Arch tiles: date, hour, minute, battery", 4, 2, Date, Clock, Battery) {
            val dark = 0xFF3A3A3AL
            fun tile(i: Int, col: Long, archTop: Boolean, big: TextSegment, label: String, small: TextSegment? = null): List<Layer> {
                val x = 14f + i * 76f
                val corners = if (archTop) CornerRadii(34f, 34f, 0f, 0f) else CornerRadii(0f, 0f, 34f, 34f)
                return listOf(
                    r(x, 31f, 68f, 98f, s(col), corners = corners, name = "Tile"),
                    t(x, 40f, 68f, 50f, 42f, big, wt = 600, col = WHITE, font = "oswald", name = "Number"),
                    t(x + 2f, 90f, 64f, 18f, 12f, small ?: P(label), wt = 500, col = WHITE, font = "oswald", sp = 0.12f, cs = Upper, name = label),
                )
            }
            tile(0, dark, false, D("d"), "Month", D("MMM-EEE")) +
                tile(1, 0xFF00A3FFL, true, T("HH"), "Hour") +
                tile(2, dark, false, T("mm"), "Min") +
                tile(3, 0xFFFF1A1AL, true, Bat, "Power")
        },
    )
}
