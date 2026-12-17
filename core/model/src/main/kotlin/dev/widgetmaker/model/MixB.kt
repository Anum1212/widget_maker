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
import dev.widgetmaker.model.MixKit.s
import dev.widgetmaker.model.MixKit.sk
import dev.widgetmaker.model.MixKit.skf
import dev.widgetmaker.model.MixKit.sky
import dev.widgetmaker.model.MixKit.t
import dev.widgetmaker.model.TextCase.Lower
import dev.widgetmaker.model.TextCase.Upper

/** The Mix set, second half: frames, ribbons, hexagons, script type and spelled-out times. */
internal object MixB {
    /** A small arrow pointing right: a bar and a triangle head. */
    private fun arrow(x: Float, y: Float): List<Layer> = listOf(
        r(x, y + 5f, 14f, 4f, s(W)),
        poly(x + 10f, y - 1f, 14f, 16f, 3, s(W), rot = 90f),
    )

    val designs = listOf(
        d("row_city", "Temperature, sky and time", 4, 2, Weather, Clock, Date) {
            listOf(
                t(24f, 46f, 76f, 44f, 38f, Tmp, wt = 200),
                t(24f, 90f, 76f, 12f, 7f, City, sp = 0.1f),
                sky(112f, 50f, 40f, 34f),
                t(102f, 90f, 60f, 12f, 7f, Cond, cs = Lower, sp = 0.1f),
                t(164f, 44f, 136f, 50f, 44f, T("hh:mm"), wt = 200),
                t(184f, 94f, 116f, 12f, 7f, D("d MMM yyyy"), sp = 0.1f),
            )
        },
        d("underline_tags", "Time over two tags", 4, 2, Clock, Weather, Date) {
            listOf(
                t(56f, 50f, 84f, 28f, 22f, T("hh:mm"), wt = 200),
                sky(146f, 50f, 32f, 28f),
                t(184f, 50f, 84f, 28f, 22f, Tmp, P("C"), wt = 200),
                line(56f, 82f, 210f, 1f),
                r(56f, 88f, 148f, 22f, s(W)),
                t(56f, 88f, 148f, 22f, 9f, D("EEEE"), wt = 800, col = DARK, cs = Upper, sp = 0.3f),
                r(206f, 88f, 60f, 22f, s(0xFFFF3B3B)),
                t(206f, 88f, 60f, 22f, 8f, D("dd-MMMM"), P(","), wt = 700),
            )
        },
        d("arrows", "Arrows", 2, 2, Clock, Date, Weather) {
            listOf(
                line(36f, 16f, 1.5f, 128f),
                *arrow(38f, 12f).toTypedArray(), *arrow(38f, 70f).toTypedArray(), *arrow(38f, 130f).toTypedArray(),
                t(46f, 28f, 104f, 30f, 22f, T("hh:mm"), wt = 800, font = "poppins", al = L),
                line(46f, 58f, 100f, 1f),
                t(46f, 60f, 104f, 14f, 8f, D("EEEE"), wt = 700, cs = Upper, sp = 0.3f, al = L),
                t(46f, 86f, 104f, 16f, 9f, D("dd MMMM"), wt = 700, cs = Upper, sp = 0.3f, al = L),
                line(46f, 104f, 100f, 1f),
                t(46f, 106f, 104f, 16f, 8f, Cond, P(","), Tmp, P("C"), wt = 700, cs = Upper, sp = 0.2f, al = L),
            )
        },
        d("friday_block", "Condensed date block", 4, 2, Date, Clock) {
            listOf(
                t(30f, 20f, 260f, 32f, 26f, D("EEEE"), wt = 700, font = "oswald", cs = Upper, sp = 0.12f),
                t(30f, 52f, 260f, 32f, 26f, D("dd MMM yyyy"), wt = 600, font = "oswald", cs = Upper, sp = 0.12f),
                t(30f, 86f, 260f, 56f, 50f, P("-"), T("hh:mm"), P("-"), wt = 700, font = "oswald"),
            )
        },
        d("gradient_day", "Gradient weekday", 4, 2, Date, Clock, Weather) {
            listOf(
                t(50f, 38f, 160f, 30f, 24f, T("hh:mm"), wt = 600, font = "oswald", sp = 0.1f),
                t(50f, 66f, 160f, 40f, 32f, D("EEEE"), font = "bungee", cs = Upper, fill = lin(0xFF4FC3F7, 0xFFFF7043)),
                t(50f, 104f, 160f, 22f, 16f, D("dd MMM yyyy"), wt = 600, font = "oswald", cs = Upper, sp = 0.1f),
                sky(212f, 34f, 70f, 70f, 0xFFFF8A65, IconStyle.Duotone),
            )
        },
        d("badge", "Round badge", 2, 2, Clock, Date) {
            listOf(
                o(18f, 18f, 124f, 124f, null, sk(5f, W)),
                o(26f, 26f, 108f, 108f, null, sk(1.5f, W)),
                t(18f, 46f, 124f, 32f, 28f, T("hh:mm"), wt = 800, font = "poppins"),
                r(36f, 80f, 88f, 18f, s(W)),
                t(36f, 80f, 88f, 18f, 8f, D("EEEE"), wt = 700, col = DARK, cs = Upper, sp = 0.3f),
                o(66f, 102f, 28f, 28f, s(0xFF2B2B2B), sk(1.5f, W)),
                t(66f, 102f, 28f, 28f, 9f, T("a"), wt = 700, cs = Upper),
            )
        },
        d("status_line", "Status line", 4, 1, Clock, Date, Weather) {
            listOf(
                t(16f, 28f, 70f, 24f, 11f, T("hh:mm"), sp = 0.3f),
                t(88f, 28f, 118f, 24f, 10f, D("EEEE"), P(","), Tmp, cs = Upper, sp = 0.2f),
                r(214f, 24f, 92f, 32f, lin(0xFF5B2EFF, 0xFFFF3D6E), 16f),
                ic("moon", 278f, 32f, 16f, 16f),
                t(222f, 24f, 50f, 32f, 10f, T("a"), wt = 700, cs = Upper),
            )
        },
        d("gradient_mon", "Gradient short day", 2, 2, Date, Clock) {
            listOf(
                t(10f, 22f, 140f, 60f, 50f, D("EEE"), font = "comfortaa", fill = lin(0xFFFF3D3D, 0xFF2EC4F0)),
                t(10f, 86f, 140f, 18f, 12f, D("dd.MMMM"), sp = 0.25f),
                t(10f, 106f, 140f, 18f, 13f, T("hh:mm"), sp = 0.3f),
            )
        },
        d("color_bubbles", "Color bubbles", 4, 2, Clock) {
            listOf(
                o(100f, 26f, 66f, 66f, s(0xFF2196F3)),
                o(150f, 32f, 60f, 60f, s(0xFFE91E63)),
                o(112f, 76f, 56f, 56f, s(0xFFFDD835)),
                o(156f, 70f, 58f, 58f, s(0xFF00C853)),
                t(80f, 50f, 160f, 60f, 48f, T("hh:mm"), wt = 800, font = "baloo2", stroke = sk(1.2f, 0xFF333333)),
            )
        },
        d("hex_day", "Hexagon day", 2, 2, Date, Weather) {
            listOf(
                poly(18f, 6f, 124f, 148f, 6, lin(0xFF3F51B5, 0xFFF44336, 90f), sk(2f, 0xFFB0B8FF)),
                t(18f, 30f, 124f, 18f, 14f, Tmp, P("C")),
                t(18f, 50f, 124f, 52f, 44f, D("EEE"), font = "anton", cs = Upper),
                line(42f, 102f, 76f, 3f),
                sky(66f, 110f, 28f, 26f),
            )
        },
        d("sun_day_big", "Short day and number", 4, 2, Date, Clock) {
            listOf(
                t(26f, 36f, 170f, 66f, 60f, D("EEE"), font = "archivoblack", cs = Upper, fill = lin(0xFFFF4B4B, 0xFF5C6BC0)),
                line(30f, 100f, 166f, 2f, fill = lin(0xFFFF4B4B, 0xFF5C6BC0)),
                t(26f, 104f, 176f, 20f, 13f, T("hh:mm"), P(" - "), D("dd-MMMM-yyyy"), wt = 300),
                t(204f, 38f, 90f, 36f, 32f, D("dd"), wt = 800),
                t(204f, 72f, 90f, 34f, 30f, P("day"), wt = 800),
            )
        },
        d("weather_is", "Today's weather is", 2, 2, Weather) {
            listOf(
                r(12f, 8f, 96f, 144f, null, st = sk(2f, W)),
                t(-36f, 66f, 120f, 22f, 13f, P("Today Weather is,"), font = "oswald", rot = -90f),
                t(40f, 10f, 108f, 26f, 16f, Cond, font = "oswald", cs = Upper),
                r(52f, 40f, 98f, 106f, s(W), st = sk(4f, W)),
                r(58f, 46f, 86f, 94f, null, st = sk(1.5f, DARK)),
                sky(82f, 56f, 38f, 34f, 0xFF3F51B5),
                line(66f, 94f, 70f, 2f, fill = lin(0xFFE53935, 0xFF3F51B5)),
                t(58f, 98f, 86f, 32f, 24f, Tmp, P("C"), wt = 800, fill = lin(0xFFE53935, 0xFF3F51B5)),
            )
        },
        d("diagonal_card", "Diagonal card", 2, 2, Date, Weather) {
            listOf(
                r(38f, 8f, 84f, 144f, s(0xFFE0E0E0), 8f, sk(2f, W)),
                t(46f, 12f, 60f, 32f, 28f, D("dd"), wt = 800, col = DARK, al = L),
                t(46f, 42f, 50f, 14f, 11f, D("MMM"), wt = 700, col = DARK, al = L),
                // The weekday runs between two lines, 30 apart, all at -58°.
                line(21f, 81.5f, 92f, 1f, DARK).let { it.copy(frame = it.frame.copy(rotation = -58f)) },
                t(24f, 75f, 112f, 30f, 20f, D("EEEE"), col = DARK, font = "kaushanscript", rot = -58f),
                line(46.7f, 97.5f, 92f, 1f, DARK).let { it.copy(frame = it.frame.copy(rotation = -58f)) },
                sky(98f, 96f, 18f, 18f, DARK),
                t(64f, 118f, 54f, 28f, 20f, Tmp, wt = 800, col = DARK, al = R),
            )
        },
        d("two_pills", "Two pills", 4, 2, Clock, Date, Weather) {
            listOf(
                r(140f, 82f, 110f, 38f, s(0xFF424242), 19f, sh = true),
                t(140f, 84f, 110f, 18f, 8f, D("dd-MMMM"), cs = Upper, sp = 0.3f),
                t(140f, 100f, 110f, 16f, 7f, Tmp, P("C-"), Cond, cs = Upper, sp = 0.3f),
                r(84f, 48f, 104f, 38f, s(0xFFE0E0E0), 19f, sh = true),
                t(84f, 50f, 104f, 20f, 13f, T("hh:mm"), wt = 700, col = 0xFF444444, sp = 0.1f),
                line(108f, 70f, 56f, 1f, 0xFF888888),
                t(84f, 70f, 104f, 14f, 7f, D("EEEE"), col = 0xFF444444, cs = Upper, sp = 0.3f),
            )
        },
        d("calendar_card", "Calendar card", 2, 2, Date) {
            listOf(
                r(30f, 10f, 96f, 124f, s(W), 8f),
                r(30f, 10f, 96f, 28f, s(0xFF1E88E5), corners = CornerRadii(8f, 8f, 0f, 0f), st = sk(2f, W)),
                t(30f, 10f, 96f, 28f, 12f, D("EEEE"), cs = Upper, sp = 0.12f),
                t(30f, 40f, 96f, 64f, 52f, D("MMM"), wt = 700, col = 0xFF9E9E9E, font = "oswald", cs = Upper),
                o(96f, 98f, 52f, 52f, s(0xFF1E88E5), sk(3f, W)),
                t(96f, 98f, 52f, 52f, 20f, D("dd"), wt = 800),
            )
        },
        d("pill_haze", "Time and weather pill", 4, 1, Clock, Date, Weather) {
            listOf(
                r(20f, 22f, 270f, 36f, s(W), 18f),
                r(240f, 22f, 50f, 36f, s(0xFF1DB9AD), corners = CornerRadii(0f, 18f, 18f, 0f)),
                t(36f, 22f, 90f, 22f, 16f, T("hh:mm"), col = 0xFF444444, al = L),
                t(36f, 42f, 110f, 14f, 7f, D("dd-EEE-MMMM"), col = 0xFF666666, al = L),
                sky(176f, 24f, 22f, 18f, 0xFF1DB9AD),
                t(160f, 42f, 56f, 12f, 6f, Cond, col = 0xFF666666, cs = Upper),
                t(240f, 22f, 50f, 36f, 12f, Tmp, wt = 700),
            )
        },
        d("forty_seven", "Hour and minutes in words", 4, 1, Clock) {
            listOf(
                o(64f, 12f, 56f, 56f, s(W), sh = true),
                t(64f, 12f, 56f, 56f, 28f, T("hh"), wt = 800, col = DARK, font = "oswald"),
                r(126f, 22f, 150f, 36f, s(W), 18f, sh = true),
                t(126f, 22f, 150f, 36f, 18f, T("words:m"), col = DARK, font = "dancingscript", wt = 700),
            )
        },
        d("outline_temp", "Outline temperature", 2, 2, Weather, Date) {
            listOf(
                t(10f, 18f, 132f, 76f, 66f, Tmp, font = "comfortaa", fill = clear, stroke = sk(2f, W)),
                o(118f, 10f, 30f, 30f, null, sk(1.5f, W)),
                sky(123f, 15f, 20f, 20f),
                t(10f, 92f, 140f, 28f, 22f, Cond, font = "kaushanscript"),
                t(10f, 118f, 140f, 30f, 22f, D("EEEE"), font = "kaushanscript"),
            )
        },
        d("apr_words", "Month in red", 4, 2, Date, Clock) {
            listOf(
                t(36f, 64f, 54f, 32f, 26f, D("dd"), wt = 700, font = "oswald", al = R),
                t(90f, 30f, 130f, 76f, 70f, D("MMM"), font = "anton", col = 0xFFFF4B4B, cs = Upper),
                t(220f, 64f, 64f, 32f, 26f, D("EEE"), wt = 700, font = "oswald", al = L),
                line(36f, 104f, 248f, 1.2f),
                t(36f, 106f, 248f, 26f, 17f, T("words:h"), P("-"), T("words:m"), font = "kaushanscript"),
            )
        },
        d("rain_day", "Weather and weekday", 2, 2, Weather, Date) {
            listOf(
                sky(52f, 8f, 56f, 52f, 0xFFF9A825, IconStyle.Duotone),
                t(10f, 62f, 140f, 42f, 34f, Tmp, wt = 800, fill = lin(0xFFFFD54F, 0xFFFF8A65, 90f)),
                t(10f, 104f, 140f, 34f, 26f, D("EEEE"), wt = 800, cs = Upper, fill = lin(0xFFB388FF, 0xFFFFD54F, 90f)),
            )
        },
        d("frame_tilt", "Frame and tilted time", 2, 2, Date, Clock) {
            listOf(
                r(12f, 6f, 112f, 148f, null, st = sk(2f, W)),
                t(-36f, 78f, 120f, 22f, 12f, D("dd-EEEE"), cs = Upper, sp = 0.2f, rot = -90f),
                t(48f, 8f, 104f, 30f, 20f, D("MMMM"), font = "oswald", cs = Upper),
                r(48f, 40f, 104f, 112f, s(W), st = sk(4f, W)),
                r(54f, 46f, 92f, 100f, null, st = sk(1.5f, DARK)),
                t(54f, 76f, 92f, 40f, 28f, T("hh:mm"), wt = 800, col = DARK, rot = -45f),
            )
        },
        d("flip_card", "Peeking hour", 2, 2, Clock, Date) {
            listOf(
                t(40f, 0f, 80f, 38f, 34f, T("hh"), wt = 300),
                r(42f, 40f, 76f, 116f, s(W), 8f),
                t(42f, 42f, 76f, 50f, 44f, T("mm"), wt = 300, col = 0xFF555555),
                t(42f, 94f, 76f, 16f, 8f, D("EEEE"), col = 0xFF777777, cs = Upper, sp = 0.2f),
                t(44f, 110f, 72f, 16f, 8f, D("dd MMMM"), col = 0xFF777777, cs = Upper, sp = 0.1f),
                t(42f, 126f, 76f, 16f, 8f, D("yyyy"), col = 0xFF777777, sp = 0.25f),
            )
        },
        d("minimalist", "Minimalist line", 4, 2, Clock, Date, Weather) {
            listOf(
                t(20f, 42f, 280f, 20f, 12f, T("words:h"), P("-"), T("words:m"), wt = 800, cs = Upper, sp = 0.3f),
                r(36f, 66f, 248f, 32f, null, 16f, skf(1.5f, lin(0xFF1DE9B6, 0xFFFF1744))),
                sky(50f, 72f, 20f, 20f, 0xFF1DE9B6),
                t(76f, 66f, 160f, 32f, 14f, Cond, cs = Upper, sp = 0.3f, fill = lin(0xFF1DE9B6, 0xFFFF1744)),
                t(236f, 66f, 40f, 32f, 12f, Tmp, col = 0xFFFF4B4B),
                t(20f, 104f, 280f, 20f, 12f, D("dd-EEEE-MMM"), wt = 800, cs = Upper, sp = 0.3f),
            )
        },
        d("circles", "Circles", 4, 2, Clock, Date, Weather, Battery) {
            listOf(
                o(98f, 12f, 44f, 44f, null, sk(2f, W)), sky(108f, 22f, 24f, 24f),
                o(78f, 58f, 46f, 46f, null, sk(2f, W)), t(78f, 58f, 46f, 46f, 15f, Tmp, wt = 700, font = "oswald"),
                o(126f, 46f, 80f, 80f, null, sk(2f, W)),
                t(126f, 56f, 80f, 14f, 8f, D("EEEE"), wt = 700, font = "oswald", cs = Upper),
                line(140f, 70f, 52f, 1f),
                t(126f, 72f, 80f, 28f, 22f, T("hh:mm"), wt = 700, font = "oswald"),
                line(140f, 100f, 52f, 1f),
                t(126f, 102f, 80f, 14f, 8f, D("dd-MMMM"), wt = 700, font = "oswald", cs = Upper),
                o(98f, 106f, 44f, 44f, null, sk(2f, W)), t(98f, 106f, 44f, 44f, 12f, Bat, wt = 700, font = "oswald"),
            )
        },
        d("label_stack", "Stacked labels", 4, 2, Date, Clock) {
            listOf(
                r(176f, 30f, 96f, 28f, s(0xFF2979FF)),
                t(176f, 30f, 96f, 28f, 20f, D("MMMM"), wt = 700, font = "oswald", cs = Upper),
                r(84f, 60f, 188f, 30f, s(0xFFFF5252)),
                t(84f, 60f, 188f, 30f, 20f, P("* "), D("EEEE"), P(" *"), font = "kaushanscript"),
                r(86f, 92f, 96f, 28f, s(0xFFFFD740)),
                t(86f, 92f, 96f, 28f, 20f, T("hh:mm"), wt = 800, col = 0xFF6D5A2B),
            )
        },
        d("big_hour", "Big hour", 2, 2, Clock, Date, Battery) {
            listOf(
                t(10f, 4f, 140f, 22f, 17f, D("EEEE"), wt = 300),
                t(10f, 24f, 140f, 16f, 12f, D("MMMM-dd")),
                t(10f, 38f, 140f, 68f, 64f, T("hh"), wt = 300),
                t(10f, 102f, 80f, 50f, 42f, T("mm"), wt = 300, al = R),
                t(94f, 106f, 50f, 20f, 15f, T("a"), cs = Upper, al = L),
                t(94f, 126f, 60f, 20f, 15f, Bat, al = L),
            )
        },
        d("round_list", "Round list", 2, 2, Clock, Date, Weather) {
            val rows = listOf(T("h:mm a") to (0xFF1DB9AD to "alarm"), D("EEEE") to (0xFF2979FF to "calendar"), Cond to (0xFFFF5252 to "sun"))
            listOf(o(8f, 8f, 144f, 144f, s(0xFFE8E8E8), sk(4f, 0xFF9E9E9E))) + rows.flatMapIndexed { i, (value, iconSpec) ->
                val y = 38f + i * 30f
                listOf(
                    r(26f, y, 108f, 24f, s(W), 12f),
                    t(32f, y, 76f, 24f, 8f, value, col = 0xFF666666, cs = Upper, sp = 0.15f),
                    o(110f, y, 24f, 24f, s(iconSpec.first)),
                    ic(iconSpec.second, 115f, y + 5f, 14f, 14f),
                )
            }
        },
        d("purple_tag", "Tilted day tag", 4, 2, Date, Clock) {
            listOf(
                r(112f, 50f, 110f, 42f, s(0xFFBA68C8), rot = 6f, sh = true),
                r(98f, 42f, 34f, 34f, s(0xFFBA68C8), st = sk(2.5f, W), rot = 6f),
                t(98f, 42f, 34f, 34f, 16f, D("dd"), wt = 700, rot = 6f),
                t(128f, 50f, 90f, 26f, 18f, D("EEEE"), font = "kaushanscript", rot = 6f),
                t(128f, 74f, 90f, 14f, 9f, T("hh:mm"), rot = 6f),
            )
        },
        d("cyan_tag", "Tilted weather tag", 4, 2, Weather) {
            listOf(
                r(112f, 50f, 110f, 42f, s(0xFF26C6DA), rot = 6f, sh = true),
                r(98f, 42f, 34f, 34f, s(0xFF26C6DA), st = sk(2.5f, W), rot = 6f),
                sky(104f, 48f, 22f, 22f),
                t(128f, 52f, 90f, 22f, 12f, Cond, cs = Upper, rot = 6f),
                line(140f, 74f, 70f, 1f).let { it.copy(frame = it.frame.copy(rotation = 6f)) },
                t(128f, 74f, 90f, 16f, 11f, Tmp, P("C"), rot = 6f),
            )
        },
        d("boxed_dots", "Boxed time and dots", 4, 2, Clock, Date, Weather) {
            val rows = listOf(D("EEEE") to 0xFFFF5252, Cond to 0xFF66BB6A, D("MMMM") to 0xFFFFCA28, Tmp to 0xFF42A5F5)
            listOf(
                r(56f, 54f, 98f, 50f, null, 2f, sk(1.5f, W)),
                t(56f, 54f, 98f, 50f, 36f, T("hh:mm"), wt = 700, font = "oswald"),
            ) + rows.flatMapIndexed { i, (value, col) ->
                val y = 56f + i * 12f
                listOf(o(162f, y + 3f, 5f, 5f, s(col)), t(170f, y, 110f, 12f, 7f, value, col = col, cs = Upper, sp = 0.3f, al = L))
            }
        },
        d("color_dial", "Color dial", 2, 2, Clock, Date) {
            listOf(
                o(30f, 4f, 100f, 100f, s(0xFFE0E0E0), skf(3f, lin(0xFFE53935, 0xFF1E88E5))),
                t(70f, 8f, 20f, 12f, 8f, P("12"), col = 0xFFE53935),
                t(112f, 48f, 16f, 12f, 8f, P("03"), col = 0xFF1E88E5),
                t(70f, 88f, 20f, 12f, 8f, P("06"), col = 0xFFE53935),
                t(32f, 48f, 16f, 12f, 8f, P("09"), col = 0xFF1E88E5),
                *hands(100f, 30f, 4f, 0xFFE53935, 0xFF1E88E5, center = W).toTypedArray(),
                t(6f, 110f, 148f, 18f, 11f, P("< "), D("EEEE"), P(" >"), wt = 800, cs = Upper, sp = 0.25f),
                t(6f, 130f, 148f, 18f, 11f, P("- "), D("dd MMMM"), P(" -"), wt = 800, cs = Upper, sp = 0.25f),
            )
        },
        d("mountain", "Mountain badge", 2, 2, Clock, Weather, Date) {
            listOf(
                o(30f, 4f, 100f, 100f, s(0xFFBDBDBD)),
                t(30f, 30f, 100f, 32f, 26f, T("hh:mm"), wt = 300, col = 0xFF555555),
                poly(42f, 62f, 56f, 52f, 3, s(W), sk(1.5f, DARK)),
                poly(72f, 70f, 42f, 40f, 3, s(W), sk(1.5f, DARK)),
                o(100f, 2f, 34f, 34f, s(0xFFFFA726)),
                sky(106f, 8f, 22f, 22f),
                t(6f, 110f, 148f, 16f, 9f, D("EEEE"), cs = Upper, sp = 0.3f),
                t(6f, 126f, 148f, 16f, 9f, Cond, P(" "), Tmp, P("C"), cs = Upper, sp = 0.3f),
            )
        },
        d("script_bubble", "Weekday with time bubble", 4, 2, Date, Clock) {
            listOf(
                r(182f, 34f, 66f, 26f, s(W), 3f),
                poly(190f, 56f, 12f, 12f, 3, s(W), rot = 180f),
                t(182f, 34f, 66f, 26f, 14f, T("hh:mm"), wt = 700, col = DARK),
                t(70f, 56f, 190f, 50f, 40f, D("EEEE"), font = "kaushanscript"),
                line(90f, 106f, 150f, 2f, fill = lin(0xFFFF9800, 0xFFE53935)),
            )
        },
        d("ampersand", "Ampersand", 4, 2, Date, Weather, Clock) {
            listOf(
                t(50f, 26f, 100f, 108f, 96f, P("&"), font = "playfairdisplay", fill = lin(0xFFFF9800, 0xFFE53935, 90f)),
                line(154f, 36f, 1f, 88f),
                t(164f, 42f, 146f, 76f, 10f, D("EEEE"), NL, Cond, NL, D("MMMM"), NL, T("hh:mm a"),
                    wt = 700, cs = Upper, al = L, sp = 0.3f, lines = 4, lh = 1.6f),
            )
        },
        d("weather_arrows", "Weather between tags", 4, 1, Weather) {
            listOf(
                r(56f, 32f, 60f, 16f, s(W), 2f),
                poly(112f, 32f, 14f, 16f, 3, s(W), rot = 90f),
                t(56f, 32f, 58f, 16f, 7f, Cond, col = DARK, cs = Upper),
                o(128f, 8f, 64f, 64f, s(W), sh = true),
                sky(138f, 18f, 44f, 44f, DARK),
                poly(194f, 32f, 14f, 16f, 3, s(W), rot = -90f),
                r(204f, 32f, 60f, 16f, s(W), 2f),
                t(206f, 32f, 58f, 16f, 7f, Tmp, P("C"), col = DARK),
            )
        },
        d("boxed_friday", "Boxed weekday", 4, 2, Date, Clock) {
            listOf(
                t(44f, 40f, 54f, 22f, 16f, D("MMM")),
                t(44f, 60f, 54f, 30f, 24f, D("dd")),
                r(50f, 92f, 42f, 22f, null, st = sk(1.5f, W)),
                t(50f, 92f, 42f, 22f, 12f, T("a"), cs = Upper),
                t(104f, 36f, 172f, 58f, 52f, T("hh:mm"), wt = 300),
                r(108f, 92f, 164f, 22f, null, st = sk(1.5f, W)),
                t(108f, 92f, 164f, 22f, 12f, D("EEEE"), wt = 800, cs = Upper, sp = 0.2f),
            )
        },
        d("battery_strip", "Battery strip", 4, 2, Clock, Date, Battery) {
            listOf(
                t(50f, 18f, 220f, 58f, 52f, T("hh:mm")),
                line(46f, 78f, 228f, 1.5f),
                t(46f, 82f, 228f, 26f, 18f, P("-"), D("EEE-dd-MMM"), P("-"), wt = 300, cs = Upper, sp = 0.12f),
                r(64f, 112f, 188f, 20f, s(0xFF00BCD4)),
                r(248f, 112f, 6f, 20f, s(0xFFFF5722)),
                t(64f, 112f, 184f, 20f, 11f, P("BATTERY IS  "), Bat, wt = 700, sp = 0.3f),
            )
        },
        d("blue_card", "Blue weather card", 2, 2, Date, Weather, Clock) {
            listOf(
                r(22f, 8f, 100f, 104f, s(0xFF2196F3), 6f),
                r(28f, 14f, 88f, 92f, null, 3f, sk(1.5f, W)),
                t(28f, 18f, 88f, 18f, 11f, D("EEEE"), font = "oswald", cs = Upper),
                t(28f, 36f, 88f, 18f, 11f, D("dd MMM yyyy"), font = "oswald", cs = Upper),
                t(28f, 54f, 88f, 18f, 11f, Cond, font = "oswald", cs = Upper),
                t(34f, 72f, 60f, 28f, 22f, Tmp, P("C"), font = "oswald", al = L),
                o(88f, 76f, 56f, 56f, s(W), sh = true),
                *hands(56f, 88f, 76f, DARK, DARK, second = 0xFFE53935).toTypedArray(),
            )
        },
        d("cloud_pill", "Clay sky and pill", 2, 2, Weather, Clock) {
            listOf(
                sky(36f, 0f, 88f, 80f, null, IconStyle.Clay),
                r(14f, 82f, 70f, 28f, s(0xFF2196F3), corners = CornerRadii(14f, 0f, 0f, 14f)),
                t(14f, 82f, 70f, 28f, 14f, T("hh:mm")),
                r(84f, 82f, 62f, 28f, s(W), corners = CornerRadii(0f, 14f, 14f, 0f)),
                t(84f, 84f, 62f, 12f, 7f, Cond, col = 0xFF555555, cs = Upper),
                t(84f, 96f, 62f, 12f, 7f, Tmp, P("C"), col = 0xFF555555),
            )
        },
        d("ribbon", "Ribbon", 2, 2, Clock, Date) {
            listOf(
                r(-20f, 58f, 200f, 44f, lin(0xFFE91E63, 0xFF2979FF), rot = -45f, sh = true),
                t(8f, 52f, 110f, 26f, 20f, T("hh:mm"), wt = 700, rot = -45f),
                t(40f, 60f, 110f, 28f, 20f, D("EEEE"), font = "kaushanscript", rot = -45f),
            )
        },
        d("wednesday_card", "Card with badges", 2, 2, Clock, Date, Weather) {
            listOf(
                r(30f, 38f, 98f, 80f, null, st = sk(1.5f, W)),
                t(34f, 42f, 90f, 20f, 14f, T("hh:mm")),
                r(32f, 64f, 94f, 26f, s(W)),
                t(32f, 64f, 94f, 26f, 18f, D("EEEE"), col = 0xFFE53935, font = "kaushanscript"),
                t(34f, 92f, 90f, 20f, 14f, D("dd MMM")),
                o(8f, 20f, 38f, 38f, s(0xFF555555), sk(1.5f, 0xFF888888)),
                sky(16f, 28f, 22f, 22f, 0xFFFFC107),
                poly(110f, 98f, 40f, 44f, 6, s(0xFF424242), sk(1.5f, 0xFF9E9E9E)),
                t(110f, 98f, 40f, 44f, 12f, Tmp),
            )
        },
        d("hex_clock", "Hexagon clock", 2, 2, Clock, Date) {
            listOf(
                poly(38f, 2f, 84f, 96f, 6, s(0xFF2196F3), sk(2f, W)),
                o(52f, 22f, 56f, 56f, s(W), sk(2f, 0xFF2196F3)),
                *hands(56f, 52f, 22f, DARK, DARK, center = 0xFFE53935).toTypedArray(),
                t(6f, 102f, 148f, 30f, 20f, D("dd EEEE"), col = 0xFF1DE9B6, font = "kaushanscript"),
                line(44f, 132f, 76f, 1.5f, 0xFFE53935),
            )
        },
        d("am_block", "Hour and minutes with AM", 4, 2, Clock, Date) {
            listOf(
                t(66f, 22f, 110f, 84f, 78f, T("hh")),
                t(172f, 26f, 70f, 42f, 36f, T("mm")),
                t(178f, 64f, 50f, 24f, 16f, T("a"), cs = Upper),
                line(64f, 104f, 186f, 1.5f),
                t(72f, 108f, 64f, 44f, 38f, D("dd")),
                t(140f, 110f, 110f, 40f, 12f, D("EEEE"), NL, D("MMMM"), cs = Upper, sp = 0.2f, lines = 2, al = L),
            )
        },
        d("july_colon", "Colorful colon", 2, 2, Clock, Date) {
            listOf(
                t(30f, 32f, 100f, 26f, 20f, D("MMMM"), col = 0xFF1DE9B6, font = "greatvibes", rot = -8f),
                t(16f, 54f, 58f, 44f, 38f, T("hh"), wt = 300),
                o(77f, 64f, 6f, 6f, s(0xFFFFCA28)), o(77f, 76f, 6f, 6f, s(0xFFE53935)), o(77f, 88f, 6f, 6f, s(0xFF2979FF)),
                t(86f, 54f, 58f, 44f, 38f, T("mm"), wt = 300),
                t(16f, 96f, 128f, 28f, 20f, D("EEEE"), col = 0xFF26C6DA, font = "pacifico"),
            )
        },
        d("words_saturday", "Hour, day and minutes in words", 2, 2, Clock, Date) {
            listOf(
                t(20f, 46f, 116f, 22f, 16f, T("words:h"), P("'O"), wt = 300, al = L),
                t(8f, 66f, 144f, 32f, 24f, D("EEEE"), wt = 700, col = 0xFF26C6DA, font = "comfortaa", cs = Upper),
                t(40f, 96f, 110f, 22f, 16f, T("words:m"), P("'"), wt = 300, al = R),
            )
        },
        d("shower", "Clay sky and weekday", 2, 2, Weather, Date) {
            listOf(
                sky(44f, 4f, 72f, 64f, null, IconStyle.Clay),
                t(10f, 70f, 140f, 22f, 16f, Cond, wt = 700, font = "lora", it = true, cs = Upper),
                t(10f, 92f, 140f, 20f, 14f, Tmp, P("C"), wt = 700, font = "lora", it = true),
                t(10f, 112f, 140f, 20f, 13f, D("EEEE"), font = "lora", it = true, sp = 0.15f),
            )
        },
        d("hex_sat", "Day in a box", 2, 2, Date) {
            listOf(
                r(40f, 42f, 94f, 92f, null, st = sk(1.5f, 0xFF42A5F5)),
                poly(22f, 20f, 48f, 54f, 6, s(0xFFFF5722), sk(1.5f, 0xFFBF360C)),
                t(22f, 20f, 48f, 54f, 16f, D("dd")),
                t(44f, 64f, 90f, 44f, 36f, D("EEE"), P("."), col = 0xFFFF1744, font = "kaushanscript"),
                line(52f, 110f, 72f, 2f, fill = lin(0xFFFF1744, 0xFF42A5F5)).let { it.copy(frame = it.frame.copy(rotation = -6f)) },
            )
        },
        d("big_stack", "Big stacked time", 2, 2, Clock, Date) {
            listOf(
                t(10f, 6f, 140f, 76f, 70f, T("hh"), wt = 800, font = "poppins"),
                t(10f, 80f, 140f, 76f, 70f, T("mm"), wt = 800, font = "poppins"),
                r(12f, 68f, 136f, 24f, s(0xFF2B2D36), 12f, sk(1.5f, W)),
                ic("next", 18f, 73f, 14f, 14f),
                t(34f, 68f, 108f, 24f, 14f, D("EEEE"), font = "kaushanscript"),
            )
        },
    )
}

/** Every Mix design, ready for the gallery. */
object Mix {
    val templates: List<Template> = (MixA.designs + MixB.designs + MixC.designs).map { it.template() }
}
