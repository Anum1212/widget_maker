package dev.widgetmaker.model

import dev.widgetmaker.model.MixKit.Bat
import dev.widgetmaker.model.MixKit.Battery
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
import dev.widgetmaker.model.MixKit.c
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
import dev.widgetmaker.model.geometry.Frame

/** The Mix set, third part: half-day letters, brush strokes, diamonds, arches and boxed numbers. */
internal object MixC {
    private const val GREY = 0xFF6B6F7A
    private const val INK = 0xFF2B2D36

    /** Fills a shape or text when the time is AM (or PM). */
    private fun whenHalf(pm: Boolean, fill: Long) = listOf(
        VisualRule(newId(), Condition.Compare(DataRef.Time("a"), CompareOp.Equals, Operand.Text(if (pm) "PM" else "AM")), listOf(Effect.SetFill(s(fill)))),
    )

    private fun ring(fr: Frame, source: DataRef, max: Float, thick: Float, fill: Fill, track: Long) = Layer.Progress(
        id = newId(), name = "Ring", frame = fr, source = source, min = 0f, max = max,
        style = ProgressStyle.Ring(thickness = thick), fill = fill, track = s(track),
    )

    private fun star(x: Float, y: Float, size: Float, col: Long) = Layer.Shape(
        id = newId(), name = "Star", frame = Frame(x, y, size, size), shape = ShapeSpec.Star(6, 0.45f), fill = s(col),
    )

    /** A fill split straight across: [top] above the middle, [bottom] below. */
    private fun split(top: Long, bottom: Long) = Fill.Linear(
        listOf(ColorStop(0f, c(top)), ColorStop(0.5f, c(top)), ColorStop(0.5f, c(bottom)), ColorStop(1f, c(bottom))), 90f,
    )

    val designs = listOf(
        d("stack_july", "Hour, day and month", 2, 2, Clock, Date) {
            listOf(
                t(4f, 40f, 60f, 46f, 40f, T("hh"), wt = 800, font = "poppins", col = 0xFF9E9E9E),
                t(66f, 30f, 28f, 54f, 10f, D("stack:EEE"), wt = 700, col = 0xFF26C6DA, cs = Upper, lines = 3, lh = 1.0f),
                t(96f, 40f, 60f, 46f, 40f, T("mm"), wt = 800, font = "poppins", col = 0xFF9E9E9E),
                t(36f, 78f, 100f, 44f, 28f, D("MMMM"), font = "pacifico", col = 0xFFFF4081),
                line(60f, 120f, 80f, 1.5f),
            )
        },
        d("pm_card", "Teal half-day card", 4, 2, Clock, Date) {
            listOf(
                r(40f, 46f, 240f, 68f, s(0xFF1DE9E1)),
                t(44f, 46f, 70f, 68f, 34f, T("a"), font = "archivoblack", col = DARK, cs = Upper),
                r(122f, 52f, 152f, 56f, s(INK), corners = CornerRadii(28f, 4f, 4f, 28f)),
                o(112f, 56f, 48f, 48f, s(INK), sk(3f, 0xFF1DE9E1)),
                *hands(48f, 112f, 56f, W, W).toTypedArray(),
                t(166f, 56f, 104f, 22f, 10f, D("EEEE"), cs = Upper, sp = 0.2f),
                line(170f, 80f, 96f, 1f, 0xFF1DE9E1),
                t(166f, 82f, 104f, 22f, 10f, D("d MMM yyyy"), cs = Upper, sp = 0.1f),
            )
        },
        d("overlap_digits", "Overlapping hour and minutes", 4, 2, Clock) {
            listOf(
                t(66f, 14f, 116f, 72f, 66f, T("hh"), font = "archivoblack", col = 0xFFE53935),
                t(66f, 62f, 116f, 72f, 66f, T("mm"), font = "archivoblack", col = 0xFF29B6F6),
                r(190f, 56f, 92f, 46f, null, st = sk(1.5f, W)),
                t(190f, 58f, 92f, 20f, 11f, P("HOURS"), col = 0xFFE53935, sp = 0.3f),
                t(190f, 80f, 92f, 20f, 10f, P("MINUTES"), wt = 800, col = 0xFF29B6F6, sp = 0.2f),
            )
        },
        d("framed_script", "Framed weekday and weather", 2, 2, Date, Weather) {
            listOf(
                r(52f, 10f, 56f, 140f, null, st = sk(1.5f, 0xFF29B6F6)),
                sky(65f, 20f, 30f, 26f, 0xFF29B6F6),
                t(4f, 48f, 152f, 44f, 28f, D("EEEE"), font = "kaushanscript", col = 0xFF2962FF, rot = -20f),
                t(52f, 98f, 56f, 18f, 11f, Tmp, P("C"), col = 0xFF29B6F6),
                t(52f, 116f, 56f, 16f, 9f, Cond, col = 0xFF29B6F6, cs = Upper),
            )
        },
        d("pm_words", "Half-day and day in words", 4, 2, Clock, Date) {
            listOf(
                t(60f, 6f, 200f, 84f, 76f, T("a"), font = "archivoblack", cs = Upper, fill = lin(0xFFE040FB, 0xFF7C4DFF, 90f)),
                line(54f, 90f, 212f, 2f, 0xFF15161B),
                t(60f, 96f, 200f, 22f, 15f, P("-"), T("hh:mm"), P("-"), wt = 700, sp = 0.25f),
                t(40f, 120f, 240f, 20f, 13f, D("words:d"), P("-"), D("MMMM"), cs = Upper, sp = 0.2f),
            )
        },
        d("tall_card", "Tall card", 2, 2, Clock, Date, Weather) {
            listOf(
                r(46f, 4f, 68f, 152f, null, 6f, sk(1.5f, W)),
                t(46f, 12f, 68f, 26f, 20f, T("hh:mm"), wt = 800),
                r(54f, 42f, 52f, 16f, s(0xFFFF5252), 2f),
                t(54f, 42f, 52f, 16f, 9f, D("dd EEE"), cs = Upper, sp = 0.1f),
                sky(60f, 66f, 40f, 40f),
                r(58f, 122f, 44f, 16f, s(0xFFFF5252), 2f),
                t(58f, 122f, 44f, 16f, 9f, Tmp, P("C")),
            )
        },
        d("ring_bubble", "Ring with battery bubble", 2, 2, Clock, Weather, Battery) {
            listOf(
                o(20f, 24f, 112f, 112f, s(INK)),
                ring(Frame(20f, 24f, 112f, 112f), DataRef.Battery(), 100f, 4f, lin(0xFFE040FB, 0xFF29B6F6), 0x33FFFFFF),
                sky(54f, 32f, 44f, 36f, null, IconStyle.Clay),
                t(20f, 66f, 112f, 28f, 22f, T("hh:mm")),
                t(20f, 94f, 112f, 14f, 9f, D("dd MMM")),
                t(20f, 108f, 112f, 14f, 9f, Tmp, P("C")),
                o(112f, 8f, 36f, 36f, s(W)),
                t(112f, 8f, 36f, 36f, 9f, Bat, col = DARK),
            )
        },
        d("red_card", "Red day card", 4, 2, Clock, Date) {
            listOf(
                r(40f, 44f, 240f, 72f, s(0xFFFF5252)),
                r(152f, 52f, 122f, 56f, s(INK)),
                t(46f, 48f, 70f, 28f, 18f, T("hh:mm"), col = DARK, al = L),
                line(46f, 78f, 70f, 1f, DARK),
                t(46f, 80f, 70f, 24f, 14f, D("MMM"), col = DARK, cs = Upper, sp = 0.3f, al = L),
                o(124f, 58f, 44f, 44f, s(0xFFFF5252), sk(2f, INK)),
                t(124f, 58f, 44f, 44f, 18f, D("dd"), col = DARK),
                t(172f, 52f, 100f, 56f, 34f, D("EEE"), font = "archivoblack", cs = Upper),
            )
        },
        d("pm_box", "Half-day and weekday", 2, 2, Clock, Date) {
            listOf(
                t(14f, 14f, 132f, 70f, 66f, T("a"), font = "archivoblack", cs = Upper, fill = lin(0xFF1DE9B6, 0xFF2979FF, 90f)),
                r(18f, 84f, 124f, 24f, s(W)),
                t(18f, 84f, 124f, 24f, 12f, D("EEEE"), col = DARK, cs = Upper, sp = 0.25f),
                r(18f, 110f, 56f, 22f, s(0xFF1DE9B6)),
                t(18f, 110f, 56f, 22f, 11f, T("hh:mm"), col = DARK),
            )
        },
        d("good_daypart", "Good morning", 4, 2, Clock, Date) {
            listOf(
                t(44f, 28f, 90f, 20f, 14f, T("hh:mm"), wt = 700, font = "poppins", col = 0xFF2979FF, al = L),
                t(36f, 44f, 250f, 58f, 50f, P("GOOD!"), wt = 800, font = "baloo2", col = 0xFF1DE9B6),
                o(150f, 38f, 12f, 12f, null, sk(3f, 0xFF1DE9B6)),
                o(204f, 38f, 12f, 12f, null, sk(3f, 0xFF1DE9B6)),
                t(80f, 100f, 170f, 24f, 16f, P("~"), T("daypart"), P("~"), wt = 800, font = "poppins", col = 0xFFFF5722, it = true),
                t(170f, 124f, 120f, 22f, 14f, D("EEEE"), wt = 800, col = 0xFFFFC107, sp = 0.1f),
            )
        },
        d("am_weather", "Time and weather", 4, 2, Clock, Date, Weather) {
            listOf(
                t(24f, 48f, 50f, 52f, 46f, T("hh"), wt = 300, al = L),
                t(74f, 46f, 34f, 24f, 18f, T("mm"), wt = 300, al = L),
                t(106f, 46f, 26f, 14f, 8f, T("a"), cs = Upper, al = L),
                t(24f, 100f, 120f, 14f, 7f, D("EEE,MMM,dd"), cs = Upper, al = L),
                sky(160f, 54f, 40f, 34f, null, IconStyle.Clay),
                t(210f, 48f, 90f, 24f, 18f, Tmp, P("C"), al = L),
                t(210f, 72f, 90f, 14f, 9f, Cond, cs = Lower, al = L),
                t(210f, 86f, 90f, 14f, 9f, City, al = L),
            )
        },
        d("brush_day", "Weekday on a brush stroke", 4, 2, Clock, Date) {
            listOf(
                r(58f, 50f, 204f, 40f, lin(0xFF1DE9E1, 0xFF29B6F6), rot = -4f),
                r(80f, 84f, 170f, 18f, lin(0xFF29B6F6, 0xFF1DE9E1), rot = -3f),
                r(104f, 38f, 150f, 16f, s(0xFF1DE9E1), rot = -6f),
                t(110f, 36f, 150f, 18f, 11f, T("words:h"), P("-"), T("words:m"), wt = 800, cs = Upper, it = true, rot = -5f),
                t(60f, 46f, 200f, 56f, 46f, D("EEE"), P("."), font = "archivoblack", cs = Upper, col = 0xFFEEEEEE, rot = -3f),
                t(104f, 92f, 120f, 16f, 9f, D("dd MMM yyyy"), rot = -3f),
            )
        },
        d("grey_split", "Grey time and script", 4, 2, Clock, Date) {
            listOf(
                t(40f, 28f, 112f, 84f, 76f, T("hh"), wt = 700, font = "oswald", col = GREY, al = R),
                line(156f, 34f, 4f, 76f, GREY),
                t(164f, 28f, 112f, 84f, 76f, T("mm"), wt = 700, font = "oswald", col = GREY, al = L),
                t(70f, 84f, 180f, 42f, 28f, D("EEEE"), P("*"), font = "kaushanscript", col = 0xFF1DE9B6, rot = -6f),
            )
        },
        d("xxx", "Crossed time", 4, 2, Clock) {
            listOf(
                line(26f, 79f, 268f, 3f, GREY),
                t(64f, 30f, 192f, 96f, 84f, P("xXx"), font = "archivoblack", col = GREY),
                r(120f, 66f, 80f, 28f, s(INK), 4f, sk(2f, W)),
                t(120f, 66f, 80f, 28f, 14f, T("hh:mm"), wt = 800, col = 0xFFFF7043, sp = 0.2f),
            )
        },
        d("tue_jul", "Big weekday and month", 2, 2, Date, Clock) {
            listOf(
                t(10f, 12f, 140f, 64f, 56f, D("EEE"), font = "archivoblack", cs = Upper, col = GREY),
                t(10f, 74f, 140f, 64f, 56f, D("MMM"), font = "archivoblack", cs = Upper, col = GREY),
                r(10f, 20f, 140f, 64f, null, st = sk(1.5f, 0xFFFF7043)),
                t(14f, 66f, 50f, 16f, 9f, T("hh:mm"), col = 0xFFFF7043, al = L),
            )
        },
        d("clock_word", "Clock word", 4, 2, Clock) {
            listOf(
                t(28f, 50f, 56f, 60f, 52f, P("C"), font = "archivoblack"),
                r(88f, 50f, 9f, 46f, s(0xFFFF7043)),
                poly(90f, 82f, 22f, 22f, 3, s(0xFFFF7043), rot = 90f),
                o(118f, 52f, 54f, 54f, null, sk(5f, W)),
                *hands(54f, 118f, 52f, W, W).toTypedArray(),
                t(174f, 50f, 118f, 60f, 52f, P("CK"), font = "archivoblack", al = L),
                star(268f, 38f, 18f, 0xFFFF7043),
            )
        },
        d("diamond_weather", "Diamond weather", 4, 2, Weather, Date, Clock) {
            listOf(
                line(24f, 62f, 104f, 1.5f), line(192f, 62f, 104f, 1.5f),
                r(130f, 30f, 60f, 60f, null, 4f, sk(1.5f, W), rot = 45f),
                sky(140f, 40f, 40f, 40f, 0xFFFFC107),
                t(24f, 42f, 80f, 18f, 11f, D("dd MMM"), cs = Upper, sp = 0.1f),
                t(216f, 42f, 80f, 18f, 11f, Tmp, P("C"), sp = 0.1f),
                t(60f, 104f, 200f, 18f, 11f, P("-"), D("EEEE"), P("-"), cs = Upper, sp = 0.3f),
                t(60f, 124f, 200f, 16f, 9f, T("hh:mm"), sp = 0.4f),
            )
        },
        d("dark_circle_weather", "Weather in a dark circle", 2, 2, Weather, Date, Clock) {
            listOf(
                t(10f, 6f, 140f, 16f, 9f, Cond, cs = Upper, sp = 0.4f),
                o(46f, 26f, 68f, 68f, s(0xFF15161B), sk(3f, INK)),
                sky(60f, 40f, 40f, 40f, 0xFFFFC107),
                t(10f, 104f, 140f, 16f, 9f, D("EEEE"), cs = Upper, sp = 0.3f),
                t(10f, 122f, 140f, 16f, 9f, P("-"), T("hh:mm"), P("-"), sp = 0.3f),
            )
        },
        d("tilted_squares", "Tilted date squares", 2, 2, Date, Clock) {
            listOf(
                r(42f, 6f, 76f, 76f, s(0xFFBDBDBD), 8f, rot = 20f),
                r(44f, 8f, 72f, 72f, s(0xFFE0E0E0), 8f, rot = -8f),
                t(44f, 14f, 72f, 28f, 20f, D("MMM"), wt = 800, col = DARK, cs = Upper),
                line(56f, 44f, 48f, 1f, DARK),
                t(44f, 46f, 72f, 28f, 20f, D("dd"), wt = 800, col = DARK),
                t(10f, 94f, 140f, 26f, 18f, P("-"), T("hh:mm"), P("-"), wt = 800, sp = 0.15f),
                t(10f, 122f, 140f, 20f, 13f, D("EEEE"), wt = 800, cs = Upper, sp = 0.2f),
            )
        },
        d("circle_pill_line", "Circle, day and pill", 4, 1, Date, Clock) {
            listOf(
                o(40f, 22f, 36f, 36f, null, sk(2f, W)),
                t(40f, 22f, 36f, 36f, 13f, D("dd"), wt = 800),
                line(58f, 57f, 222f, 1f),
                t(104f, 28f, 90f, 24f, 8f, D("EEEE"), cs = Upper, sp = 0.3f),
                r(206f, 26f, 72f, 28f, s(0xFFE0E0E0), 14f, sk(2f, W)),
                t(206f, 26f, 72f, 28f, 11f, T("hh:mm"), wt = 800, col = DARK, sp = 0.2f),
            )
        },
        d("battery_line", "Day line with battery", 2, 2, Date, Clock, Weather, Battery) {
            listOf(
                line(22f, 10f, 2f, 108f),
                o(6f, 114f, 34f, 34f, s(W)),
                t(6f, 114f, 34f, 34f, 8f, Bat, wt = 800, col = DARK),
                t(34f, 10f, 122f, 26f, 18f, D("EEEE"), wt = 700, cs = Upper, al = L),
                t(32f, 38f, 122f, 28f, 22f, T("hh:mm"), wt = 800, sp = 0.2f, al = L),
                t(34f, 66f, 122f, 20f, 13f, D("dd MMM"), wt = 700, cs = Upper, al = L),
                sky(36f, 90f, 24f, 24f),
            )
        },
        d("half_disc", "Half white, half dark", 2, 2, Clock, Date, Weather) {
            listOf(
                o(28f, 14f, 104f, 104f, s(0xFF111111), sk(3f, W)),
                r(28f, 14f, 104f, 52f, s(W), corners = CornerRadii(52f, 52f, 0f, 0f)),
                t(28f, 24f, 104f, 30f, 22f, T("hh:mm"), wt = 300, col = DARK, sp = 0.1f),
                line(44f, 56f, 72f, 1f, DARK),
                o(72f, 58f, 16f, 16f, s(W), sk(2.5f, 0xFFE53935)),
                t(28f, 76f, 104f, 16f, 9f, D("EEE dd MMM"), col = 0xFFE53935, cs = Upper, sp = 0.15f),
                sky(68f, 92f, 24f, 20f),
            )
        },
        d("tag_stack", "Month, day and big minutes", 2, 2, Date, Clock) {
            listOf(
                t(30f, 4f, 100f, 16f, 11f, D("MMM"), cs = Upper),
                t(30f, 18f, 100f, 42f, 36f, D("dd"), wt = 300),
                r(50f, 60f, 60f, 14f, s(0xFFFF5252)),
                t(50f, 60f, 60f, 14f, 7f, D("EEEE"), cs = Upper),
                t(6f, 84f, 40f, 40f, 18f, T("HH"), al = R),
                t(44f, 72f, 72f, 58f, 50f, T("mm"), wt = 300),
                t(116f, 84f, 42f, 40f, 12f, D("yyyy"), al = L),
            )
        },
        d("thu_day", "Day and time with a dot", 4, 2, Date, Clock) {
            listOf(
                t(40f, 34f, 126f, 44f, 34f, D("EEE"), font = "blackopsone", cs = Upper),
                line(40f, 80f, 130f, 1f),
                t(40f, 82f, 126f, 44f, 34f, P("DAY"), font = "blackopsone"),
                line(171f, 30f, 1.5f, 100f),
                o(164f, 73f, 15f, 15f, s(W)),
                t(182f, 34f, 100f, 44f, 34f, T("hh"), wt = 800, font = "poppins", al = L),
                line(180f, 80f, 80f, 1f),
                t(182f, 82f, 100f, 44f, 34f, T("mm"), wt = 800, font = "poppins", al = L),
            )
        },
        d("split_color_day", "Two-color weekday", 4, 2, Date, Clock, Weather) {
            listOf(
                sky(140f, 18f, 40f, 36f),
                t(30f, 56f, 260f, 50f, 42f, D("EEEE"), font = "bungee", cs = Upper, fill = split(0xFFFFC107, 0xFF29B6F6)),
                t(30f, 108f, 260f, 22f, 13f, T("words:h"), P("-"), T("words:m"), font = "oswald", cs = Upper, sp = 0.1f),
            )
        },
        d("ribbon_card", "Ribbon card", 4, 2, Clock, Date) {
            listOf(
                r(40f, 62f, 40f, 24f, s(0xFFFF5252)), r(240f, 62f, 40f, 24f, s(0xFFFF5252)),
                r(60f, 30f, 200f, 100f, s(W), 2f, sh = true),
                t(60f, 34f, 200f, 26f, 20f, T("hh:mm"), col = DARK, sp = 0.2f),
                r(84f, 60f, 152f, 22f, null, st = sk(1.5f, DARK)),
                t(84f, 60f, 152f, 22f, 11f, D("EEEE"), wt = 800, col = DARK, cs = Upper, sp = 0.2f),
                t(60f, 84f, 200f, 20f, 11f, D("dd MMM yyyy"), col = DARK, cs = Upper, sp = 0.2f),
                t(60f, 104f, 200f, 22f, 12f, T("daypart"), wt = 800, col = DARK, cs = Upper, sp = 0.2f),
            )
        },
        d("month_letters", "Month in letter tiles", 4, 1, Clock, Date) {
            listOf(
                r(70f, 22f, 204f, 36f, s(W), 18f),
                o(50f, 10f, 60f, 60f, s(0xFF29B6F6), sk(3f, W)),
                *hands(60f, 50f, 10f, W, W, center = 0xFFE53935).toTypedArray(),
            ) + (0 until 3).flatMap { i ->
                val x = 122f + i * 30f
                listOf(r(x, 28f, 24f, 24f, s(0xFF333333)), t(x, 28f, 24f, 24f, 15f, D("digit:MMM:$i"), font = "lora", cs = Upper))
            } + listOf(
                o(224f, 24f, 32f, 32f, s(0xFF29B6F6)),
                t(224f, 24f, 32f, 32f, 14f, D("dd"), wt = 800),
            )
        },
        d("frame_month_clock", "Framed date and clock", 2, 2, Date, Clock) {
            listOf(
                r(28f, 10f, 84f, 140f, null, st = sk(1.5f, W)),
                t(28f, 14f, 84f, 16f, 9f, P("-"), D("MMM"), P("-"), cs = Upper, sp = 0.2f),
                r(36f, 46f, 56f, 56f, null, st = sk(1.5f, W)),
                t(36f, 46f, 56f, 56f, 28f, D("dd"), wt = 800),
                t(28f, 128f, 84f, 16f, 8f, P("-"), D("EEEE"), P("-"), cs = Upper, sp = 0.2f),
                o(96f, 52f, 48f, 48f, s(W), sk(2f, DARK)),
                *hands(48f, 96f, 52f, DARK, DARK).toTypedArray(),
            )
        },
        d("monday_and", "Weekday, ampersand and time", 4, 2, Date, Clock) {
            listOf(
                t(40f, 34f, 150f, 34f, 26f, D("EEEE"), wt = 700, font = "oswald", cs = Upper, col = 0xFFDDDDDD, al = L),
                t(44f, 64f, 62f, 62f, 52f, P("&"), font = "archivoblack"),
                line(40f, 124f, 120f, 1f),
                t(108f, 78f, 80f, 24f, 14f, D("dd MMM"), al = L),
                t(188f, 70f, 112f, 40f, 30f, T("hh:mm"), wt = 800, al = L),
            )
        },
        d("ampm_boxes", "AM and PM boxes", 2, 2, Clock, Date, Weather) {
            listOf(
                t(8f, 8f, 64f, 48f, 42f, T("hh")),
                t(8f, 56f, 64f, 48f, 42f, T("mm")),
                o(76f, 12f, 26f, 26f, s(0xFFFFD600)),
                r(74f, 44f, 36f, 18f, null, 2f, sk(1.5f, W)).copy(rules = whenHalf(false, W)),
                t(74f, 44f, 36f, 18f, 10f, P("AM"), wt = 800).copy(rules = whenHalf(false, DARK)),
                r(74f, 68f, 36f, 18f, null, 2f, sk(1.5f, W)).copy(rules = whenHalf(true, W)),
                t(74f, 68f, 36f, 18f, 10f, P("PM"), wt = 800).copy(rules = whenHalf(true, DARK)),
                t(114f, 44f, 44f, 18f, 7f, Cond, cs = Upper, al = L),
                t(114f, 68f, 44f, 18f, 9f, Tmp, P("C"), al = L),
                t(10f, 108f, 140f, 16f, 9f, D("dd EEEE"), cs = Upper, al = L),
            )
        },
        d("pill_ampm", "Time pill", 4, 1, Clock, Date) {
            listOf(
                r(40f, 14f, 240f, 32f, null, 16f, sk(2f, W)),
                r(44f, 18f, 112f, 24f, s(W), 12f),
                t(44f, 18f, 112f, 24f, 13f, T("hh:mm a"), wt = 800, col = DARK, cs = Upper),
                t(160f, 14f, 116f, 32f, 10f, D("EEEE"), cs = Upper, sp = 0.3f),
                t(40f, 50f, 240f, 18f, 10f, D("dd MMM yyyy"), cs = Upper, sp = 0.3f),
            )
        },
        d("time_bar_list", "Time and three lines", 4, 2, Clock, Date, Battery) {
            listOf(
                t(30f, 50f, 140f, 54f, 46f, T("hh:mm"), wt = 300, al = R),
                line(176f, 50f, 1f, 56f),
                t(184f, 52f, 110f, 52f, 10f, D("EEEE"), NL, D("dd MMM yyyy"), NL, Bat, al = L, lines = 3),
            )
        },
        d("weather_place", "Temperature, place and sky", 4, 2, Weather) {
            listOf(
                t(50f, 46f, 100f, 62f, 52f, Tmp, wt = 200, al = R),
                t(156f, 52f, 84f, 50f, 10f, Cond, NL, City, cs = Upper, al = L, lines = 2),
                sky(240f, 54f, 40f, 40f),
            )
        },
        d("word_pills", "Weekday with pills", 4, 2, Date, Clock) {
            listOf(
                t(40f, 40f, 240f, 38f, 28f, D("EEEE"), wt = 700, font = "comfortaa", col = 0xFFFF6E6E, cs = Upper, sp = 0.1f),
                r(86f, 84f, 64f, 24f, s(W), 12f),
                t(86f, 84f, 64f, 24f, 12f, T("hh:mm"), col = DARK),
                r(156f, 84f, 80f, 24f, s(W), 12f),
                t(156f, 84f, 80f, 24f, 11f, D("dd MMM"), col = DARK, cs = Upper),
            )
        },
        d("big_small_date", "Big hour, small minutes", 4, 2, Clock, Date) {
            listOf(
                t(34f, 24f, 116f, 90f, 82f, T("hh"), wt = 600, al = R),
                t(150f, 50f, 62f, 50f, 40f, T("mm"), col = 0xFF9E9E9E, al = L),
                t(216f, 28f, 80f, 84f, 18f, D("dd"), NL, D("MMM"), NL, D("yyyy"), cs = Upper, al = L, lines = 3, lh = 1.1f),
                t(50f, 108f, 120f, 26f, 18f, D("EEEE"), font = "lora"),
            )
        },
        d("three_arches", "Clock, battery, weather", 4, 2, Clock, Battery, Weather) {
            val items = listOf(T("hh:mm") to "Clock", Bat to "Battery", Tmp to "Weather")
            items.flatMapIndexed { i, (value, label) ->
                val x = 54f + i * 72f
                listOf(
                    r(x, 40f, 64f, 44f, null, corners = CornerRadii(32f, 32f, 0f, 0f), st = sk(2f, W)),
                    t(x, 54f, 64f, 26f, 15f, value),
                    t(x, 88f, 64f, 16f, 10f, P(label)),
                )
            } + listOf(line(44f, 84f, 232f, 1.5f))
        },
        d("colored_lines", "Month and three colored lines", 4, 2, Date, Clock, Weather, Battery) {
            listOf(
                t(40f, 38f, 140f, 58f, 50f, D("MMM"), wt = 300, cs = Upper),
                t(40f, 94f, 140f, 18f, 11f, D("EEEE"), cs = Upper, sp = 0.2f),
                line(188f, 44f, 2f, 72f, fill = Fill.Linear(listOf(ColorStop(0f, c(0xFF42A5F5)), ColorStop(0.5f, c(0xFFFFCA28)), ColorStop(1f, c(0xFFFF5252))), 90f)),
                t(196f, 44f, 90f, 22f, 12f, T("hh:mm"), col = 0xFF42A5F5, al = L),
                t(196f, 68f, 90f, 22f, 12f, Tmp, P("C"), col = 0xFFFFCA28, al = L),
                t(196f, 92f, 90f, 22f, 12f, Bat, col = 0xFFFF5252, al = L),
            )
        },
        d("banner", "Banner", 4, 2, Date, Clock) {
            listOf(
                r(62f, 18f, 196f, 40f, null, 4f, sk(2f, W)),
                t(62f, 14f, 196f, 46f, 26f, D("EEEE"), font = "archivoblack", cs = Upper, curve = 30f),
                t(60f, 56f, 200f, 66f, 58f, T("hh:mm"), wt = 700, font = "oswald"),
                line(50f, 124f, 220f, 1.5f),
                o(136f, 128f, 48f, 16f, null, sk(1.5f, W)),
                o(152f, 132f, 16f, 8f, s(W)),
            )
        },
        d("three_underlined", "Three underlined values", 4, 2, Clock, Weather, Date) {
            val items = listOf(Triple(T("hh:mm"), D("EEEE"), 0xFF42A5F5), Triple(Tmp, Cond, 0xFFFFCA28), Triple(D("dd"), D("MMM"), 0xFFFF5252))
            items.flatMapIndexed { i, (value, label, col) ->
                val x = 20f + i * 96f
                listOf(
                    t(x, 46f, 88f, 44f, 34f, value, wt = 300, col = col),
                    line(x + 4f, 92f, 80f, 1.5f, col),
                    t(x, 96f, 88f, 14f, 8f, label, col = col, cs = Upper, sp = 0.3f),
                )
            }
        },
        d("hello_clock", "Hello, this is", 4, 2, Clock, Date) {
            listOf(
                t(30f, 34f, 152f, 58f, 50f, P("Hell"), wt = 300, al = R),
                o(184f, 44f, 40f, 40f, null, sk(2f, W)),
                t(184f, 44f, 40f, 40f, 10f, T("hh"), NL, T("mm"), lines = 2, lh = 1.0f),
                t(40f, 94f, 240f, 32f, 22f, P("This is, "), D("EEEE"), wt = 300),
            )
        },
        d("white_boxes", "Weather and time boxes", 4, 1, Weather, Clock) {
            listOf(
                r(64f, 22f, 40f, 36f, s(W)), sky(72f, 28f, 24f, 24f, DARK),
                r(108f, 22f, 44f, 36f, s(W)), t(108f, 22f, 44f, 36f, 18f, T("hh"), wt = 700, col = DARK),
                r(156f, 22f, 44f, 36f, s(W)), t(156f, 22f, 44f, 36f, 18f, T("mm"), wt = 700, col = DARK),
                r(204f, 22f, 44f, 36f, s(W)), t(204f, 22f, 44f, 36f, 16f, Tmp, wt = 700, col = DARK),
            )
        },
        d("arc_words", "Month, clock and weekday", 4, 1, Date, Clock) {
            listOf(
                t(30f, 22f, 100f, 36f, 22f, D("MMM"), font = "audiowide", cs = Upper, al = R),
                o(134f, 12f, 56f, 56f, null, sk(3f, W)),
                *hands(56f, 134f, 12f, W, W).toTypedArray(),
                t(194f, 22f, 100f, 36f, 22f, D("EEE"), font = "audiowide", cs = Upper, al = L),
                line(40f, 58f, 94f, 2f), line(190f, 22f, 94f, 2f),
            )
        },
        d("tilted_box_time", "Tilted weekday box", 2, 2, Clock, Date) {
            listOf(
                t(20f, 10f, 100f, 62f, 54f, T("hh"), wt = 700, font = "poppins"),
                t(20f, 72f, 100f, 62f, 54f, T("mm"), wt = 700, font = "poppins"),
                r(14f, 58f, 128f, 24f, s(INK), st = sk(1.5f, W), rot = -20f),
                t(14f, 58f, 128f, 24f, 11f, D("EEEE"), font = "lora", cs = Upper, sp = 0.2f, rot = -20f),
                t(96f, 120f, 62f, 16f, 7f, D("dd MMM yyyy"), al = L),
            )
        },
        d("card_circles", "Card with time circles", 2, 2, Clock, Date, Weather) {
            listOf(
                r(44f, 4f, 72f, 152f, s(W), 4f),
                r(48f, 8f, 64f, 18f, s(INK), 2f),
                t(48f, 8f, 64f, 18f, 7f, D("EEEE"), cs = Upper, sp = 0.2f),
                o(54f, 30f, 52f, 52f, s(INK)), t(54f, 30f, 52f, 52f, 22f, T("hh")),
                o(58f, 86f, 44f, 44f, s(INK)), t(58f, 86f, 44f, 44f, 18f, T("mm")),
                o(68f, 132f, 24f, 24f, s(INK)), sky(72f, 136f, 16f, 16f),
            )
        },
        d("half_sun", "Rising sun line", 4, 2, Weather, Clock, Date) {
            listOf(
                r(130f, 26f, 60f, 32f, null, corners = CornerRadii(30f, 30f, 0f, 0f), st = sk(1.5f, W)),
                ic("sun", 146f, 36f, 28f, 22f),
                line(110f, 58f, 100f, 1f),
                t(60f, 60f, 200f, 24f, 13f, T("hh:mm"), P("   "), Tmp, P("C   "), Cond),
                line(50f, 86f, 220f, 1.2f),
                t(60f, 90f, 200f, 22f, 12f, P("- "), D("EEEE"), P(" -"), cs = Upper, sp = 0.4f),
            )
        },
        d("brush_sun", "Short day on a swoosh", 4, 2, Date, Clock) {
            listOf(
                r(72f, 62f, 190f, 24f, lin(0xFFE040FB, 0xFFFF5252), 12f, rot = -12f),
                t(80f, 30f, 170f, 64f, 54f, D("EEE"), font = "archivoblack", col = 0xFFEEEEEE),
                t(90f, 96f, 180f, 18f, 9f, P("-"), T("words:h"), P(" "), T("words:m"), P("-"), cs = Upper, sp = 0.2f),
            )
        },
        d("m_onday", "First letter in a circle", 2, 2, Date) {
            listOf(
                o(42f, 4f, 76f, 76f, null, skf(1.5f, lin(0xFFE040FB, 0xFFFF5722))),
                o(48f, 10f, 64f, 64f, lin(0xFFE040FB, 0xFFFF5722)),
                t(48f, 10f, 64f, 64f, 36f, D("initial:EEEE"), font = "archivoblack", cs = Upper, col = DARK),
                t(10f, 88f, 140f, 28f, 20f, D("rest:EEEE"), cs = Upper, sp = 0.1f, col = 0xFFBDBDBD),
                t(10f, 116f, 140f, 26f, 18f, D("dd MMM"), cs = Upper, sp = 0.2f, col = 0xFFBDBDBD),
            )
        },
        d("brush_weekday", "Weekday on a pink brush", 4, 2, Date, Clock) {
            listOf(
                r(88f, 46f, 154f, 32f, s(0xFFE040FB), rot = -10f),
                r(100f, 70f, 120f, 24f, s(0xFFD500F9), rot = -12f),
                t(74f, 36f, 176f, 38f, 26f, D("EEEE"), font = "kaushanscript", cs = Upper, rot = -6f),
                t(108f, 70f, 80f, 16f, 10f, T("hh:mm"), rot = -6f),
                t(108f, 84f, 80f, 16f, 10f, D("dd MMM"), rot = -6f),
            )
        },
        d("time_circles", "Time letters in circles", 4, 2, Clock) {
            listOf(t(110f, 20f, 70f, 36f, 30f, T("hh"), wt = 800, font = "poppins", al = L)) +
                listOf("T", "I", "M", "E").flatMapIndexed { i, letter ->
                    val x = 96f + i * 34f
                    listOf(o(x, 58f, 30f, 30f, s(W)), t(x, 58f, 30f, 30f, 14f, P(letter), wt = 800, col = DARK))
                } + listOf(t(160f, 90f, 80f, 42f, 34f, T("mm"), wt = 800, font = "poppins", al = R))
        },
        d("time_date_box", "Time and date box", 4, 2, Clock, Date) {
            listOf(
                r(80f, 40f, 160f, 72f, s(W), 4f),
                t(80f, 44f, 80f, 24f, 12f, P("TIME"), col = DARK, sp = 0.3f),
                line(160f, 44f, 1.5f, 26f, DARK),
                t(160f, 44f, 80f, 24f, 12f, P("DATE"), col = DARK, sp = 0.3f),
                r(86f, 72f, 148f, 34f, s(INK), 2f),
                line(160f, 74f, 1f, 30f),
                t(86f, 72f, 74f, 34f, 13f, T("hh:mm")),
                t(160f, 72f, 74f, 34f, 12f, D("dd,MMM")),
            )
        },
        d("framed_boxes", "Framed time boxes", 2, 2, Clock, Date) {
            listOf(
                r(12f, 14f, 136f, 128f, null, st = sk(2f, W)),
                r(24f, 24f, 52f, 48f, null, st = sk(1.5f, W)), t(24f, 24f, 52f, 48f, 28f, T("hh"), wt = 300),
                r(84f, 24f, 52f, 48f, null, st = sk(1.5f, W)), t(84f, 24f, 52f, 48f, 28f, T("mm"), wt = 300),
                r(24f, 80f, 112f, 22f, null, st = sk(1.5f, W)), t(24f, 80f, 112f, 22f, 11f, D("EEEE"), cs = Upper, sp = 0.3f),
                t(12f, 108f, 136f, 26f, 14f, D("d MMM yyyy"), cs = Upper, sp = 0.1f),
            )
        },
        d("day_time_am", "Weekday tag, time and half-day", 4, 1, Date, Clock) {
            listOf(
                r(20f, 26f, 140f, 28f, s(W), 3f, sk(2f, DARK)),
                r(24f, 29f, 132f, 22f, null, 2f, sk(1.5f, DARK)),
                t(24f, 29f, 132f, 22f, 12f, D("EEEE"), col = DARK, font = "bungee", cs = Upper, sp = 0.2f),
                r(166f, 26f, 60f, 28f, s(W), 3f),
                t(166f, 26f, 60f, 28f, 13f, T("hh:mm"), col = DARK),
                r(232f, 26f, 48f, 28f, s(0xFFFF5252), 3f),
                t(232f, 26f, 48f, 28f, 15f, T("a"), wt = 700, font = "kaushanscript", cs = Upper),
            )
        },
        d("two_frames", "Two frames", 2, 2, Date, Clock) {
            listOf(
                r(28f, 8f, 78f, 128f, null, st = sk(1.5f, 0xFFFFA726)),
                t(28f, 12f, 78f, 18f, 12f, D("2k:yy"), wt = 800, font = "oswald"),
                t(32f, 34f, 42f, 28f, 22f, D("MMM"), wt = 700, font = "oswald", cs = Upper),
                line(34f, 62f, 38f, 1f),
                t(32f, 64f, 42f, 28f, 22f, D("dd"), wt = 700, font = "oswald"),
                r(76f, 44f, 54f, 68f, s(INK), st = sk(1.5f, 0xFF2979FF)),
                t(76f, 48f, 54f, 28f, 22f, T("hh"), wt = 700, font = "oswald"),
                line(84f, 78f, 38f, 1f),
                t(76f, 80f, 54f, 28f, 22f, T("mm"), wt = 700, font = "oswald"),
                t(28f, 116f, 78f, 16f, 11f, D("EEEE"), wt = 700, font = "oswald", cs = Upper, sp = 0.2f),
            )
        },
        d("time_arcs", "Time between arcs", 4, 2, Clock, Date) {
            listOf(
                r(76f, 34f, 168f, 68f, null, 34f, sk(1.5f, W)),
                r(82f, 40f, 156f, 56f, null, 28f, sk(1f, W)),
                t(82f, 40f, 156f, 56f, 40f, T("hh:mm"), wt = 300, sp = 0.15f),
                t(110f, 100f, 100f, 14f, 9f, D("EEEE"), col = 0xFF9E9E9E, cs = Upper, sp = 0.3f),
                t(110f, 114f, 100f, 14f, 9f, D("dd MMM"), col = 0xFF9E9E9E, cs = Upper, sp = 0.3f),
            )
        },
        d("three_diamonds", "Three diamonds", 4, 2, Clock, Weather) {
            listOf(
                r(90f, 40f, 40f, 40f, null, 2f, sk(2f, W), rot = 45f),
                t(86f, 36f, 48f, 48f, 16f, T("hh")),
                r(140f, 40f, 40f, 40f, s(W), 2f, sk(2f, W), rot = 45f),
                sky(146f, 46f, 28f, 28f, DARK),
                r(190f, 40f, 40f, 40f, null, 2f, sk(2f, W), rot = 45f),
                t(186f, 36f, 48f, 48f, 16f, T("mm")),
                line(80f, 98f, 160f, 1f),
                t(60f, 100f, 200f, 20f, 10f, Tmp, P("C "), Cond, wt = 700),
            )
        },
        d("framed_weather", "Framed weather", 2, 2, Weather) {
            listOf(
                r(34f, 12f, 66f, 128f, null, st = skf(1.5f, lin(0xFFFFA726, 0xFF2979FF, 90f))),
                sky(58f, 36f, 36f, 34f, 0xFF64B5F6),
                t(10f, 76f, 140f, 28f, 22f, Tmp, P("C"), wt = 800, font = "oswald"),
                t(10f, 104f, 140f, 18f, 9f, Cond, cs = Upper, sp = 0.2f),
            )
        },
        d("h_m_year", "Hours, year and minutes", 4, 2, Clock, Date) {
            listOf(
                t(56f, 38f, 74f, 64f, 54f, T("hh"), al = R),
                t(130f, 72f, 16f, 20f, 14f, P("h"), al = L),
                t(146f, 34f, 16f, 70f, 10f, D("stack:yyyy"), lines = 4, lh = 1.0f),
                t(162f, 38f, 74f, 64f, 54f, T("mm"), al = L),
                t(236f, 72f, 16f, 20f, 14f, P("m"), al = L),
                t(60f, 104f, 200f, 16f, 10f, D("EEEE"), cs = Upper, sp = 0.4f),
            )
        },
        d("three_bubbles", "Battery, time and weather bubbles", 4, 2, Battery, Clock, Weather) {
            listOf(
                o(44f, 48f, 62f, 62f, s(0xFFFFB300), sk(2f, W)),
                ic("battery", 66f, 56f, 18f, 18f, 0xFF2E7D32),
                t(44f, 76f, 62f, 18f, 11f, Bat, col = DARK),
                o(108f, 28f, 104f, 104f, s(0xFF1E88E5), sk(3f, W)),
                t(108f, 48f, 104f, 32f, 24f, T("hh:mm")),
                line(122f, 82f, 76f, 1f),
                t(108f, 84f, 104f, 14f, 9f, D("EEEE"), cs = Upper, sp = 0.1f),
                t(108f, 98f, 104f, 14f, 9f, D("dd MMM"), cs = Upper, sp = 0.1f),
                o(214f, 48f, 62f, 62f, s(0xFFFF5252), sk(2f, W)),
                ic("sun", 236f, 56f, 18f, 18f),
                t(214f, 76f, 62f, 18f, 11f, Tmp, P("C")),
            )
        },
    )
}
