package dev.widgetmaker.model

import dev.widgetmaker.model.MixKit.Bat
import dev.widgetmaker.model.MixKit.Battery
import dev.widgetmaker.model.MixKit.C
import dev.widgetmaker.model.MixKit.City
import dev.widgetmaker.model.MixKit.Clock
import dev.widgetmaker.model.MixKit.Cond
import dev.widgetmaker.model.MixKit.D
import dev.widgetmaker.model.MixKit.DARK
import dev.widgetmaker.model.MixKit.Date
import dev.widgetmaker.model.MixKit.L
import dev.widgetmaker.model.MixKit.NL
import dev.widgetmaker.model.MixKit.P
import dev.widgetmaker.model.MixKit.R
import dev.widgetmaker.model.MixKit.T
import dev.widgetmaker.model.MixKit.Tmp
import dev.widgetmaker.model.MixKit.W
import dev.widgetmaker.model.MixKit.Weather
import dev.widgetmaker.model.MixKit.clear
import dev.widgetmaker.model.MixKit.d
import dev.widgetmaker.model.MixKit.hands
import dev.widgetmaker.model.MixKit.ic
import dev.widgetmaker.model.MixKit.lin
import dev.widgetmaker.model.MixKit.line
import dev.widgetmaker.model.MixKit.o
import dev.widgetmaker.model.MixKit.poly
import dev.widgetmaker.model.MixKit.r
import dev.widgetmaker.model.MixKit.rad
import dev.widgetmaker.model.MixKit.s
import dev.widgetmaker.model.MixKit.sk
import dev.widgetmaker.model.MixKit.skf
import dev.widgetmaker.model.MixKit.sky
import dev.widgetmaker.model.MixKit.t
import dev.widgetmaker.model.TextCase.Lower
import dev.widgetmaker.model.TextCase.Upper

/** The Mix set, first half: clocks, dates and weather in bold type, pills, tags and bubbles. */
internal object MixA {
    val designs = listOf(
        d("orange", "Orange bubbles", 4, 1, Clock) {
            listOf(
                o(92f, 10f, 60f, 60f, rad(0xFFFFE259, 0xFFFFA751, 0xFFFF5E3A), sh = true),
                o(168f, 10f, 60f, 60f, rad(0xFFFFE259, 0xFFFFA751, 0xFFFF5E3A), sh = true),
                t(92f, 10f, 60f, 60f, 26f, T("hh"), wt = 800, font = "baloo2"),
                t(168f, 10f, 60f, 60f, 26f, T("mm"), wt = 800, font = "baloo2"),
                o(157f, 30f, 6f, 6f, s(0xFFFFA751)), o(157f, 44f, 6f, 6f, s(0xFFFFA751)),
            )
        },
        d("neon_rings", "Neon rings", 4, 1, Clock) {
            listOf(
                o(98f, 12f, 54f, 54f, null, skf(2.5f, lin(0xFFD500F9, 0xFFFF1744))),
                o(168f, 12f, 54f, 54f, null, skf(2.5f, lin(0xFFD500F9, 0xFFFF1744))),
                t(98f, 12f, 54f, 54f, 24f, T("hh"), wt = 600, col = 0xFF9CCC65, font = "comfortaa", stroke = sk(0.6f, 0xFF33691E)),
                t(168f, 12f, 54f, 54f, 24f, T("mm"), wt = 600, col = 0xFF9CCC65, font = "comfortaa", stroke = sk(0.6f, 0xFF33691E)),
                o(157f, 30f, 6f, 6f, null, sk(1.5f, 0xFFBA68C8)), o(157f, 44f, 6f, 6f, null, sk(1.5f, 0xFFFFA726)),
            )
        },
        d("gold_frame", "Gold frame", 2, 2, Clock, Date) {
            listOf(
                r(34f, 22f, 70f, 116f, null, st = sk(1.5f, 0xFFE0A526)),
                t(30f, 42f, 110f, 34f, 30f, T("hh:mm"), wt = 800, font = "poppins", sp = 0.04f),
                t(30f, 76f, 110f, 18f, 13f, D("EEEE"), wt = 700, font = "poppins", sp = 0.2f),
                t(30f, 94f, 110f, 18f, 12f, D("d MMMM"), wt = 700, font = "poppins", sp = 0.2f),
                t(30f, 112f, 110f, 18f, 12f, D("2k:yy"), wt = 700, font = "poppins", sp = 0.2f, cs = Lower),
            )
        },
        d("one_forty", "One forty nine", 4, 2, Clock) {
            listOf(
                t(60f, 24f, 200f, 56f, 48f, T("words:h"), wt = 400, font = "archivoblack", cs = Upper),
                r(60f, 86f, 200f, 30f, null, st = sk(1.5f, W)),
                t(70f, 86f, 150f, 30f, 15f, T("words:m"), font = "archivoblack", cs = Upper, al = L, sp = 0.08f),
                r(228f, 88f, 30f, 26f, s(0xFF3D5AFE)),
                t(228f, 88f, 30f, 26f, 14f, T("mm"), wt = 800, col = 0xFFFFEB3B, font = "archivoblack"),
            )
        },
        d("sat_dots", "Weekday and three dots", 2, 2, Date, Clock) {
            listOf(
                t(10f, 16f, 140f, 60f, 50f, D("EEE"), font = "archivoblack", cs = Upper),
                o(14f, 88f, 40f, 40f, s(0xFFF44336)), t(14f, 88f, 40f, 40f, 14f, D("dd"), wt = 800, col = DARK, font = "poppins"),
                o(60f, 88f, 40f, 40f, s(0xFFFFEB3B)), t(60f, 88f, 40f, 40f, 11f, D("MMM"), wt = 800, col = DARK, font = "poppins", cs = Upper),
                o(106f, 88f, 40f, 40f, s(0xFF18FFFF)), t(106f, 88f, 40f, 40f, 14f, T("mm"), wt = 800, col = DARK, font = "poppins"),
            )
        },
        d("label_pills", "Month, clock, day", 4, 2, Clock, Date) {
            val rows = listOf("Month," to D("MMMM"), "Clock," to T("hh:mm"), "day," to D("EEEE"))
            rows.flatMapIndexed { i, (label, value) ->
                val y = 28f + i * 36f
                listOf(
                    r(54f, y, 100f, 28f, null, 14f, sk(1.5f, W)),
                    t(54f, y, 100f, 28f, 14f, P(label), wt = 700, font = "comfortaa", sp = 0.08f),
                    r(160f, y, 106f, 28f, s(W), 14f),
                    t(160f, y, 106f, 28f, 14f, value, col = DARK, font = "bungee", cs = Upper),
                )
            }
        },
        d("haze_column", "Side weekday", 2, 2, Date, Weather) {
            listOf(
                t(-28f, 66f, 136f, 28f, 22f, D("EEEE"), wt = 600, font = "oswald", cs = Upper, sp = 0.06f, rot = -90f),
                line(56f, 12f, 1.5f, 136f),
                sky(70f, 14f, 32f, 30f),
                t(66f, 46f, 90f, 20f, 15f, Tmp, P(" "), Cond, font = "oswald", cs = Upper, al = L),
                t(66f, 66f, 90f, 46f, 40f, D("dd"), wt = 700, al = L),
                t(66f, 112f, 90f, 18f, 12f, T("hh : mm"), sp = 0.3f, al = L),
            )
        },
        d("oclock", "O'clock and minutes", 4, 2, Clock, Date) {
            listOf(
                t(40f, 34f, 62f, 50f, 44f, T("hh"), wt = 300, col = 0xFFFF5252, al = L),
                t(104f, 46f, 100f, 24f, 13f, P("O'CLOCK,"), col = 0xFF26C6DA, al = L, sp = 0.1f),
                line(40f, 86f, 172f, 1.2f, 0xFFFFC107),
                t(40f, 90f, 62f, 50f, 44f, T("mm"), wt = 300, col = 0xFFFF5252, al = L),
                t(104f, 104f, 100f, 24f, 13f, P("MINUTES,"), col = 0xFF26C6DA, al = L, sp = 0.1f),
                r(210f, 74f, 90f, 24f, null, 12f, sk(1.5f, 0xFFFFC107)),
                t(210f, 74f, 90f, 24f, 8f, D("EEEE"), cs = Upper, sp = 0.25f),
            )
        },
        d("now", "Now", 4, 2, Clock, Date) {
            listOf(
                t(36f, 40f, 76f, 70f, 60f, P("N"), font = "archivoblack"),
                o(118f, 46f, 60f, 60f, null, sk(5f, W)),
                *hands(60f, 118f, 46f, W, W).toTypedArray(),
                t(184f, 40f, 96f, 70f, 60f, P("W"), font = "archivoblack"),
                t(40f, 112f, 240f, 22f, 15f, D("EEE-dd-MMMM"), wt = 700, font = "oswald", cs = Upper, sp = 0.1f),
            )
        },
        d("stack_letters", "Letters down the side", 2, 2, Clock, Date) {
            listOf(
                t(40f, 10f, 24f, 140f, 13f, D("stack:EEEE"), wt = 700, font = "bungee", cs = Upper, lines = 10, lh = 1.0f),
                t(72f, 30f, 72f, 46f, 38f, T("hh"), wt = 300, al = L),
                line(72f, 80f, 70f, 1.2f),
                t(72f, 84f, 72f, 46f, 38f, T("mm"), wt = 300, al = L),
            )
        },
        d("apr_tue", "Month and day bubbles", 2, 2, Date, Clock) {
            listOf(
                o(70f, 12f, 78f, 78f, lin(0xFFF00000, 0xFF00BCD4, 90f), sk(4f, 0xFF3A3A3A)),
                t(70f, 26f, 78f, 18f, 14f, T("hh:mm"), wt = 800),
                line(90f, 46f, 38f, 1.5f),
                t(70f, 48f, 78f, 18f, 14f, D("dd"), wt = 800),
                o(10f, 50f, 102f, 102f, lin(0xFF7C4DFF, 0xFFFF2D55, 90f), sk(4f, 0xFF3A3A3A)),
                t(10f, 62f, 102f, 40f, 32f, D("MMM"), wt = 800, col = 0xFFE1C4FF, font = "baloo2"),
                line(24f, 102f, 74f, 2f, 0xFFFFD6E2),
                t(10f, 104f, 102f, 40f, 32f, D("EEE"), wt = 800, col = 0xFFFFD6E2, font = "baloo2"),
            )
        },
        d("its", "It's", 4, 2, Clock, Date, Weather) {
            listOf(
                t(30f, 34f, 140f, 90f, 62f, P("it's"), font = "archivoblack", al = R),
                line(178f, 40f, 1f, 80f),
                t(188f, 40f, 126f, 80f, 9f, D("EEEE"), NL, D("dd MMMM"), NL, T("hh:mm"), NL, Cond, NL, Tmp, P("C"), NL, D("2k:yy"),
                    cs = Upper, al = L, sp = 0.3f, lines = 6),
            )
        },
        d("friday_split", "Time over date and weather", 4, 2, Clock, Date, Weather, Battery) {
            listOf(
                t(60f, 20f, 200f, 54f, 48f, T("hh:mm"), wt = 300),
                t(60f, 72f, 200f, 18f, 12f, D("EEEE"), cs = Upper, sp = 0.4f),
                line(56f, 96f, 208f, 1f),
                line(160f, 100f, 1f, 40f),
                t(60f, 104f, 96f, 16f, 10f, D("d MMM yyyy")),
                t(60f, 122f, 96f, 16f, 9f, P("BATTERY  "), Bat),
                sky(176f, 100f, 28f, 22f),
                t(164f, 122f, 96f, 16f, 11f, Tmp, P("C"), sp = 0.2f),
            )
        },
        d("big_temp", "Big temperature", 4, 2, Weather, Clock) {
            listOf(
                t(20f, 52f, 96f, 34f, 30f, T("hh:mm"), wt = 300),
                t(20f, 86f, 96f, 14f, 9f, D("d MMM yyyy")),
                t(116f, 34f, 116f, 84f, 72f, Tmp, wt = 300),
                t(230f, 40f, 20f, 20f, 13f, P("C"), col = 0xFFFF5252),
                sky(252f, 48f, 40f, 32f),
                t(240f, 84f, 64f, 14f, 9f, Cond, cs = Upper, sp = 0.2f),
            )
        },
        d("thin_time_list", "Thin time and date", 4, 2, Clock, Date, Weather) {
            listOf(
                t(30f, 40f, 160f, 64f, 58f, T("hh:mm"), wt = 200),
                t(198f, 50f, 112f, 50f, 11f, D("EEEE"), NL, D("dd,MMMM"), NL, D("2k:yy"), cs = Upper, al = L, lines = 3),
                sky(54f, 104f, 26f, 22f, null),
                t(84f, 106f, 140f, 18f, 9f, Cond, P(","), Tmp, P("C"), cs = Upper, al = L),
            )
        },
        d("three_tiles", "Today, clock, weather", 4, 2, Clock, Weather) {
            listOf("TODAY", "CLOCK", "WEATHER").flatMapIndexed { i, label ->
                val x = 60f + i * 70f
                listOfNotNull(
                    r(x, 46f, 62f, 66f, lin(0xFF1E88E5, 0xFFE53935, 135f), 4f),
                    t(x, 48f, 62f, 12f, 7f, P(label), sp = 0.25f),
                    line(x + 8f, 62f, 46f, 1f),
                    when (i) {
                        0 -> sky(x + 14f, 68f, 34f, 34f)
                        1 -> t(x, 66f, 62f, 40f, 20f, T("hh:mm"), wt = 300)
                        else -> t(x, 66f, 62f, 40f, 20f, Tmp, P("C"), wt = 300)
                    },
                )
            }
        },
        d("spaced", "Spaced time", 4, 2, Clock, Date, Weather) {
            listOf(
                t(50f, 34f, 70f, 12f, 8f, Tmp, P("C"), sp = 0.3f),
                t(200f, 34f, 70f, 12f, 8f, D("2k:yy"), sp = 0.3f),
                t(30f, 46f, 260f, 64f, 52f, T("h : mm"), wt = 800, font = "poppins", sp = 0.3f),
                t(50f, 110f, 70f, 12f, 8f, D("MMMM"), cs = Upper, sp = 0.3f),
                t(200f, 110f, 70f, 12f, 8f, D("EEEE"), cs = Upper, sp = 0.3f),
            )
        },
        d("triangle", "Triangle", 4, 2, Clock, Date) {
            listOf(
                poly(100f, 10f, 120f, 140f, 3, null, sk(1.5f, W)),
                t(50f, 56f, 220f, 26f, 22f, D("EEEE"), wt = 300, cs = Upper, sp = 0.1f),
                t(110f, 84f, 100f, 24f, 18f, T("hh:mm"), sp = 0.2f),
                t(80f, 124f, 160f, 20f, 14f, D("dd,MMMM"), cs = Upper, sp = 0.2f),
            )
        },
        d("ruled", "Ruled time", 4, 2, Clock, Date) {
            listOf(
                line(64f, 38f, 70f, 1f), t(64f, 40f, 70f, 42f, 38f, T("hh")),
                t(64f, 80f, 70f, 42f, 38f, T("mm")), line(64f, 124f, 70f, 1f),
                t(146f, 48f, 140f, 66f, 16f, D("EEEE"), NL, D("d MMMM"), NL, D("yyyy"), wt = 300, font = "comfortaa", lines = 3),
            )
        },
        d("bars", "Colored bars", 4, 2, Date, Clock) {
            listOf(
                r(66f, 52f, 128f, 26f, s(0xFFFF3D3D)),
                t(66f, 52f, 128f, 26f, 13f, D("EEEE"), font = "playfairdisplay", cs = Upper, sp = 0.3f),
                r(198f, 52f, 60f, 26f, s(0xFF00BFA5)),
                t(198f, 52f, 60f, 26f, 13f, D("MMM"), wt = 800, cs = Upper),
                r(198f, 82f, 60f, 26f, s(0xFFFFD740)),
                t(198f, 82f, 60f, 26f, 14f, T("hh:mm"), wt = 800),
            )
        },
        d("tags", "Time with tags", 4, 2, Clock, Date, Weather) {
            listOf(
                t(30f, 48f, 136f, 44f, 38f, T("hh:mm"), wt = 800, font = "poppins"),
                t(30f, 92f, 136f, 14f, 9f, D("d MMM yyyy"), sp = 0.2f),
                r(174f, 48f, 104f, 24f, s(0xFF1E88E5)),
                t(174f, 48f, 104f, 24f, 10f, D("EEEE"), cs = Upper, sp = 0.15f),
                r(174f, 78f, 72f, 24f, s(0xFF7CB342)),
                t(174f, 78f, 72f, 24f, 10f, Tmp, P("C"), sp = 0.15f),
            )
        },
        d("haze_card", "Weather column", 2, 2, Weather, Clock) {
            listOf(
                r(40f, 6f, 80f, 148f, s(0xFFE0E0E0), 6f),
                t(40f, 10f, 80f, 28f, 20f, T("hh:mm"), wt = 300, col = 0xFF555555),
                line(46f, 40f, 68f, 1f, 0xFF9E9E9E),
                t(40f, 42f, 80f, 26f, 16f, Tmp, P("C"), col = 0xFF555555),
                line(46f, 70f, 68f, 1f, 0xFF9E9E9E),
                o(62f, 76f, 36f, 36f, s(0xFFFFA726), sk(1.5f, 0xFFE65100)),
                line(46f, 118f, 68f, 1f, 0xFF9E9E9E),
                t(40f, 122f, 80f, 26f, 15f, Cond, col = 0xFF555555, cs = Lower, sp = 0.15f),
            )
        },
        d("spelled", "Spelled out", 4, 2, Clock, Date, Weather) {
            listOf(
                r(46f, 18f, 228f, 32f, s(W), 3f, sh = true),
                t(46f, 18f, 228f, 32f, 19f, T("words:hm"), wt = 700, col = 0xFF2196F3, font = "baloo2"),
                r(66f, 54f, 188f, 28f, s(W), 3f, sh = true),
                t(66f, 54f, 188f, 28f, 16f, P("-"), D("EEEE"), P("-"), wt = 800, col = 0xFF8BC34A, cs = Upper),
                r(84f, 86f, 152f, 26f, s(W), 3f, sh = true),
                t(84f, 86f, 152f, 26f, 13f, Tmp, P("C "), Cond, wt = 800, col = 0xFFE91E63, cs = Upper),
                r(102f, 116f, 116f, 26f, s(W), 3f, sh = true),
                t(102f, 116f, 116f, 26f, 12f, D("dd MMMM"), wt = 800, col = 0xFF333333, cs = Upper),
            )
        },
        d("big_letter", "Big first letter", 4, 2, Date, Weather, Clock) {
            listOf(
                t(48f, 20f, 110f, 120f, 110f, D("initial:EEEE"), font = "archivoblack", cs = Upper),
                line(160f, 32f, 1.5f, 96f, fill = lin(0x00FFFFFF, 0xFF1A1A1A, 90f)),
                t(170f, 40f, 144f, 80f, 11f, D("EEEE"), NL, D("dd MMMM"), NL, Tmp, P(" "), Cond, NL, T("hh:mm"),
                    cs = Upper, al = L, sp = 0.3f, lines = 4, lh = 1.6f),
            )
        },
        d("sky_between", "Sky between the hours", 4, 2, Clock, Weather) {
            listOf(
                t(66f, 56f, 66f, 52f, 44f, T("hh"), wt = 300),
                o(134f, 56f, 52f, 52f, null, sk(2f, W)),
                sky(144f, 66f, 32f, 32f),
                t(188f, 56f, 66f, 52f, 44f, T("mm"), wt = 300),
                o(176f, 36f, 26f, 26f, null, sk(1.5f, W)),
                t(176f, 36f, 26f, 26f, 8f, Tmp),
                line(60f, 114f, 200f, 1f),
            )
        },
        d("pin", "Weather pin", 2, 2, Weather, Clock, Date) {
            listOf(
                r(62f, 48f, 36f, 36f, s(W), rot = 45f),
                o(44f, 6f, 72f, 72f, s(W)),
                r(44f, 6f, 72f, 36f, s(0xFF2F3140), corners = CornerRadii(36f, 36f, 0f, 0f)),
                sky(68f, 8f, 24f, 18f),
                t(44f, 26f, 72f, 14f, 7f, Cond, cs = Upper, sp = 0.25f),
                t(44f, 42f, 72f, 32f, 26f, Tmp, wt = 800, col = DARK),
                r(32f, 104f, 96f, 38f, s(0xFFCFCFCF), 19f),
                t(32f, 106f, 96f, 18f, 13f, T("hh : mm"), wt = 700, col = DARK, sp = 0.1f),
                line(48f, 124f, 64f, 1f, 0xFF888888),
                t(32f, 124f, 96f, 16f, 8f, D("EEEE"), col = DARK, cs = Upper, sp = 0.25f),
            )
        },
        d("month_grunge", "Month and time", 4, 2, Date, Clock) {
            listOf(
                t(30f, 30f, 180f, 100f, 80f, D("MMM"), font = "anton", cs = Upper, al = R),
                line(216f, 34f, 1.5f, 92f),
                t(224f, 34f, 72f, 44f, 36f, T("hh"), wt = 800, font = "anton", al = L),
                line(224f, 80f, 56f, 1.5f),
                t(224f, 82f, 72f, 44f, 36f, T("mm"), wt = 800, font = "anton", al = L),
            )
        },
        d("two_tone", "Two-tone time", 2, 2, Clock, Date, Weather) {
            listOf(
                t(10f, 6f, 140f, 12f, 8f, D("EEEE"), cs = Upper, sp = 0.3f),
                t(10f, 18f, 140f, 44f, 40f, T("hh"), wt = 300, col = 0xFF18E0FF),
                t(10f, 60f, 140f, 44f, 40f, T("mm"), wt = 300, col = 0xFFFF4B4B),
                sky(66f, 102f, 28f, 24f),
                t(10f, 132f, 52f, 12f, 6f, D("MMMM"), P(","), cs = Upper, sp = 0.2f, al = R),
                t(62f, 126f, 36f, 22f, 18f, Tmp, fill = lin(0xFFFF4B4B, 0xFF18E0FF)),
                t(98f, 132f, 52f, 12f, 6f, Cond, P(","), cs = Upper, sp = 0.2f, al = L),
                line(20f, 152f, 120f, 1.5f, fill = lin(0xFFFF4B4B, 0xFF18E0FF)),
            )
        },
        d("pills_three", "Three pills", 4, 1, Clock, Date, Weather) {
            listOf(
                r(12f, 26f, 88f, 28f, null, 14f, sk(1.5f, W)),
                t(12f, 26f, 88f, 28f, 11f, T("hh:mm"), sp = 0.2f),
                r(106f, 22f, 108f, 36f, s(W), 18f, sh = true),
                t(106f, 22f, 108f, 36f, 11f, D("EEEE"), wt = 800, col = DARK, cs = Upper, sp = 0.2f),
                r(220f, 26f, 88f, 28f, null, 14f, sk(1.5f, W)),
                t(226f, 26f, 56f, 28f, 11f, Tmp, P("C"), sp = 0.2f),
                ic("moon", 282f, 33f, 14f, 14f),
            )
        },
        d("hi", "Hi", 4, 2, Date, Clock, Weather) {
            listOf(
                t(26f, 32f, 120f, 96f, 76f, P("Hi,"), font = "archivoblack"),
                o(92f, 34f, 12f, 12f, s(0xFF4285F4)), o(104f, 46f, 9f, 9f, s(0xFFEA4335)), o(96f, 54f, 8f, 8f, s(0xFFFBBC05)),
                t(150f, 46f, 160f, 70f, 11f, P("today is "), D("EEEE"), NL, P("& time is "), T("hh:mm"), NL, P("weather is "), Tmp, P("C"), NL, P("condition "), Cond,
                    al = L, lines = 4, lh = 1.4f),
            )
        },
        d("is", "Today is", 4, 2, Date, Clock, Weather, Battery) {
            listOf(
                t(10f, 48f, 104f, 64f, 9f, P("TODAY"), NL, P("TIME"), NL, P("WEATHER"), NL, P("BATTERY"), al = R, sp = 0.3f, lines = 4, lh = 1.5f),
                t(118f, 28f, 88f, 104f, 76f, P("is"), font = "archivoblack"),
                t(208f, 48f, 108f, 64f, 9f, D("EEEE"), NL, T("hh:mm"), NL, Cond, NL, Bat, cs = Upper, al = L, sp = 0.3f, lines = 4, lh = 1.5f),
            )
        },
        d("its_day", "It's the day", 4, 2, Date, Clock) {
            listOf(
                t(36f, 26f, 186f, 50f, 40f, P("It's "), D("EEE"), font = "lilitaone", al = R),
                r(226f, 42f, 44f, 20f, s(0xFFFF5252)),
                t(226f, 42f, 44f, 20f, 10f, P("DAY"), wt = 700),
                line(40f, 78f, 232f, 2f, fill = lin(0xFFB23CFD, 0xFF1DE9B6)),
                r(40f, 88f, 96f, 28f, s(0xFFB23CFD), 14f),
                t(40f, 88f, 96f, 28f, 14f, T("hh:mm"), wt = 700, sp = 0.1f),
                r(144f, 88f, 128f, 28f, s(0xFF1DE9B6), 14f),
                t(144f, 88f, 128f, 28f, 11f, D("dd MMMM"), P(","), wt = 700, cs = Upper, sp = 0.15f),
            )
        },
        d("split_dial", "Split dial", 2, 2, Clock, Weather) {
            listOf(
                o(12f, 12f, 136f, 136f, Fill.Linear(listOf(ColorStop(0f, MixKit.c(0xFF19B5C4)), ColorStop(0.5f, MixKit.c(0xFF19B5C4)), ColorStop(0.5f, MixKit.c(0xFFE8161B)), ColorStop(1f, MixKit.c(0xFFE8161B))), 0f), sk(6f, 0xFF3A3A3A)),
                o(62f, 24f, 36f, 36f, s(0xFF2F3140)),
                sky(68f, 30f, 24f, 24f),
                o(62f, 102f, 36f, 36f, s(0xFF2F3140)),
                t(62f, 102f, 36f, 36f, 11f, Tmp, wt = 800),
                *hands(136f, 12f, 12f, W, W, center = 0xFF2F3140).toTypedArray(),
            )
        },
        d("bubble_weather", "Weather bubble", 2, 2, Weather) {
            listOf(
                o(28f, 42f, 104f, 104f, s(W), sk(3f, 0xFF00ACC1)),
                o(80f, 12f, 62f, 62f, s(0xFF00ACC1)),
                sky(92f, 24f, 38f, 38f),
                t(28f, 80f, 104f, 20f, 12f, Cond, P(","), col = 0xFF555555, cs = Upper, sp = 0.15f),
                line(46f, 102f, 68f, 1f, 0xFF999999),
                t(28f, 104f, 104f, 22f, 14f, Tmp, P("C"), col = 0xFF555555, sp = 0.1f),
            )
        },
        d("bubble_date", "Date bubble", 2, 2, Date, Clock) {
            listOf(
                o(28f, 42f, 104f, 104f, s(W), sk(3f, 0xFFFF3D5A)),
                o(80f, 12f, 62f, 62f, s(0xFFFF3D5A)),
                o(86f, 18f, 50f, 50f, null, sk(2.5f, W)),
                *hands(50f, 86f, 18f, W, W).toTypedArray(),
                t(28f, 80f, 104f, 20f, 11f, D("EEEE"), col = 0xFF555555, cs = Upper, sp = 0.15f),
                line(46f, 102f, 68f, 1f, 0xFF999999),
                t(28f, 104f, 104f, 22f, 12f, D("d MMM yyyy"), col = 0xFF555555),
            )
        },
        d("wed_clock_day", "Day around a clock", 4, 1, Date, Clock) {
            listOf(
                r(40f, 22f, 100f, 36f, s(0xFFFF1744), st = sk(2f, W)),
                t(40f, 22f, 90f, 36f, 18f, D("EEE"), P(","), font = "blackopsone", cs = Upper),
                r(180f, 22f, 100f, 36f, s(0xFF3D5AFE), st = sk(2f, W)),
                t(190f, 22f, 90f, 36f, 18f, P("DAY,"), font = "blackopsone"),
                o(128f, 8f, 64f, 64f, lin(0xFF651FFF, 0xFFFF1744, 0f), sk(3f, W)),
                *hands(64f, 128f, 8f, W, W).toTypedArray(),
            )
        },
        d("outline_day", "Outline weekday", 4, 2, Date, Clock, Weather) {
            listOf(
                r(96f, 28f, 128f, 20f, null, 10f, sk(1f, 0xFF3A3F4B)),
                t(178f, 30f, 42f, 16f, 9f, T("hh:mm"), col = 0xFF3FD0C8),
                t(70f, 50f, 180f, 60f, 56f, D("EEE"), font = "bungee", cs = Upper, fill = clear, stroke = skf(2f, lin(0xFF3FD0C8, 0xFFFF4B4B))),
                t(70f, 110f, 180f, 14f, 8f, Tmp, P("C,"), Cond, col = 0xFFFF4B4B, cs = Upper, sp = 0.2f),
            )
        },
        d("sun_day", "Weekday and sun", 4, 2, Date, Clock, Weather) {
            listOf(
                t(50f, 38f, 80f, 30f, 22f, D("EEE"), wt = 300, cs = Upper, sp = 0.1f),
                Layer.Icon(id = newId(), name = "Sun", frame = dev.widgetmaker.model.geometry.Frame(140f, 34f, 38f, 38f), icon = "art_sun"),
                t(186f, 38f, 90f, 30f, 22f, P("DAY"), wt = 300, sp = 0.1f),
                line(56f, 74f, 208f, 1f),
                t(30f, 90f, 70f, 14f, 8f, Cond, cs = Upper, sp = 0.2f, al = R),
                t(102f, 76f, 116f, 44f, 38f, T("hh:mm"), wt = 300),
                t(220f, 90f, 60f, 14f, 8f, D("MMM"), cs = Upper, sp = 0.2f, al = L),
            )
        },
        d("outline_mon", "Outline short day", 4, 2, Date) {
            listOf(
                o(156f, 28f, 10f, 10f, null, sk(1.2f, 0xFFB0BEC5)), o(164f, 36f, 7f, 7f, null, sk(1.2f, 0xFFB0BEC5)),
                t(60f, 40f, 200f, 60f, 54f, D("EEE"), font = "comfortaa", cs = Upper, fill = clear, stroke = skf(1.3f, lin(0xFF3FD0C8, 0xFFFF4B4B))),
                line(70f, 102f, 180f, 1.5f, fill = lin(0xFFFF4B4B, 0xFF3FD0C8)),
                t(60f, 108f, 200f, 24f, 16f, D("dd"), P(" - DAY - "), D("2k:yy"), P(","), wt = 600, col = 0xFF7A8090, cs = Upper),
            )
        },
        d("plate", "Name plate", 4, 1, Date, Clock) {
            listOf(
                r(46f, 18f, 228f, 44f, s(W), 3f, sk(2f, 0xFFDDDDDD)),
                r(52f, 22f, 28f, 36f, null, st = sk(1.2f, DARK)),
                t(52f, 22f, 28f, 36f, 10f, T("hh"), NL, T("mm"), col = DARK, lines = 2),
                t(84f, 18f, 150f, 44f, 24f, D("EEEE"), col = DARK, font = "kaushanscript"),
                r(240f, 22f, 28f, 36f, null, st = sk(1.2f, DARK)),
                t(240f, 22f, 28f, 36f, 9f, D("dd"), NL, D("MMM."), col = DARK, lines = 2),
            )
        },
        d("smoke_card", "Weather card", 2, 2, Weather) {
            listOf(
                r(30f, 14f, 92f, 112f, s(W), 8f),
                r(30f, 14f, 92f, 26f, s(0xFF1DB9AD), corners = CornerRadii(8f, 8f, 0f, 0f)),
                t(30f, 14f, 92f, 26f, 12f, Cond, cs = Upper, sp = 0.15f),
                t(30f, 44f, 92f, 56f, 44f, Tmp, wt = 300, col = 0xFF9E9E9E),
                o(92f, 92f, 46f, 46f, s(0xFF1DB9AD), sk(3f, W)),
                sky(102f, 102f, 26f, 26f),
            )
        },
        d("framed_list", "Framed list", 2, 2, Clock, Date, Weather) {
            listOf(
                r(24f, 6f, 112f, 118f, null, st = sk(1.5f, W)),
                t(24f, 10f, 112f, 30f, 24f, T("hh:mm")),
                line(36f, 42f, 88f, 1f),
                t(24f, 44f, 112f, 20f, 12f, D("EEEE"), cs = Upper, sp = 0.15f),
                line(36f, 66f, 88f, 1f),
                t(24f, 68f, 112f, 20f, 11f, D("dd-MMMM"), cs = Upper, sp = 0.15f),
                line(36f, 90f, 88f, 1f),
                t(24f, 92f, 112f, 18f, 10f, Tmp, P("-"), Cond, cs = Upper, sp = 0.15f),
                o(56f, 108f, 48f, 48f, s(0xFF2F3140), sk(2f, W)),
                sky(66f, 118f, 28f, 28f),
            )
        },
        d("big_date", "Big date", 4, 2, Date, Clock) {
            listOf(
                t(70f, 14f, 180f, 80f, 76f, D("dd"), font = "archivoblack", fill = lin(W, 0xFF9AA0AE, 90f)),
                t(70f, 82f, 180f, 28f, 24f, D("EEEE"), wt = 800, font = "poppins", cs = Upper),
                line(104f, 121f, 28f, 1.5f), line(188f, 121f, 28f, 1.5f),
                t(130f, 110f, 60f, 22f, 16f, T("hh:mm"), wt = 800, font = "poppins"),
            )
        },
        d("hello", "Hello note", 4, 2, Date, Weather, Clock) {
            listOf(
                r(86f, 46f, 170f, 68f, s(0xFFE0E0E0), 4f),
                line(98f, 54f, 1.5f, 52f, 0xFF9E9E9E),
                t(106f, 48f, 146f, 64f, 13f, P("Hello there!"), NL, P("today is "), D("d MMMM"), P(","), NL, P("weather is "), Tmp, P("C,"),
                    wt = 700, col = 0xFF666666, al = L, lines = 3),
                o(28f, 50f, 60f, 60f, s(W), sk(2f, DARK)),
                *hands(60f, 28f, 50f, DARK, DARK).toTypedArray(),
            )
        },
        d("place", "Weather and place", 2, 2, Weather) {
            listOf(
                t(20f, 6f, 120f, 50f, 44f, Tmp, wt = 300),
                sky(58f, 58f, 44f, 40f),
                ic("location", 72f, 102f, 16f, 16f),
                t(10f, 120f, 140f, 16f, 12f, City, sp = 0.15f),
                t(10f, 138f, 140f, 16f, 12f, Cond, cs = Lower, sp = 0.15f),
            )
        },
    )
}
