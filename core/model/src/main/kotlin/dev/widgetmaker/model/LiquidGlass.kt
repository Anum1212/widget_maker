package dev.widgetmaker.model

import dev.widgetmaker.model.MixKit.C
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
import dev.widgetmaker.model.MixKit.City
import dev.widgetmaker.model.MixKit.s
import dev.widgetmaker.model.MixKit.sky
import dev.widgetmaker.model.geometry.Frame

/**
 * The Glass set: clear, liquid-looking glass over the wallpaper, with a bright rim where light
 * catches two corners and white text, mixing the time, the date and the weather.
 */
internal object LiquidGlass {
    private const val WHITE = 0xFFFFFFFF
    private const val SOFT = 0xC8FFFFFF
    private const val FAINT = 0x99FFFFFF

    private fun lg(key: String, title: String, cols: Int, rows: Int, vararg topics: Topic, build: () -> List<Layer>) =
        MixKit.Design(key, title, cols, rows, topics.toSet(), pack = "Glass", build = build)

    /** Light catches the top-left and bottom-right of the rim and fades along the sides. */
    private val rim = Fill.Linear(
        listOf(ColorStop(0f, c(0xE6FFFFFF)), ColorStop(0.35f, c(0x1AFFFFFF)), ColorStop(0.65f, c(0x1AFFFFFF)), ColorStop(1f, c(0xB3FFFFFF))), 45f,
    )

    /** Clear glass that blurs the wallpaper, with a bright rim and a soft drop shadow. */
    private fun pane(x: Float, y: Float, w: Float, h: Float, shape: ShapeSpec) = Layer.Shape(
        id = newId(), name = "Liquid glass", frame = Frame(x, y, w, h), shape = shape,
        fill = Fill.Linear(listOf(ColorStop(0f, c(0x3DFFFFFF)), ColorStop(1f, c(0x14FFFFFF))), 120f),
        stroke = Stroke(1.5f, rim, StrokeAlign.Inside), frost = 12f,
        shadows = listOf(Shadow(c(0x2E000000), 0f, 6f, 18f)),
    )

    /** A pane, and a glossy sheen across its upper part. */
    private fun glass(x: Float, y: Float, w: Float, h: Float, shape: ShapeSpec): List<Layer> = listOf(
        pane(x, y, w, h, shape),
        Layer.Group(
            id = newId(), name = "Sheen", frame = Frame(x, y, w, h), mask = shape,
            children = listOf(
                Layer.Shape(
                    id = newId(), name = "Sheen", frame = Frame(0f, 0f, w, h * 0.5f),
                    fill = Fill.Linear(listOf(ColorStop(0f, c(0x33FFFFFF)), ColorStop(1f, c(0x00FFFFFF))), 90f),
                ),
            ),
        ),
    )

    private fun card(w: Float, h: Float, rd: Float = 30f) = glass(4f, 4f, w - 8f, h - 8f, ShapeSpec.Rectangle(CornerRadii.all(rd)))

    /** White text with a faint shadow, so it reads on light wallpapers too. */
    private fun t(
        x: Float, y: Float, w: Float, h: Float, size: Float, vararg segs: TextSegment,
        wt: Int = 500, col: Long = WHITE, font: String = "outfit", al: Alignment9 = C, sp: Float = 0f,
    ): Layer.Text {
        val l = MixKit.t(x, y, w, h, size, *segs, wt = wt, col = col, font = font, al = al, sp = sp)
        return l.copy(style = l.style.copy(shadows = listOf(Shadow(c(0x40000000), 0f, 1f, 4f))))
    }

    private fun w(field: WeatherField, day: Int = 0) = TextSegment.Chip(DataRef.Weather(field, day = day))
    private val Hi = w(WeatherField.High)
    private val Lo = w(WeatherField.Low)

    val designs = listOf(
        lg("time_weather", "Glass time and weather", 2, 2, Clock, Date, Weather) {
            card(160f, 160f) + listOf(
                t(20f, 18f, 124f, 18f, 13f, D("EEE d MMM"), wt = 600, col = SOFT, al = L),
                t(18f, 36f, 128f, 52f, 46f, T("H:mm"), wt = 600, al = L, sp = -0.02f),
                sky(20f, 100f, 34f, 34f, tint = null),
                t(60f, 98f, 84f, 24f, 22f, Tmp, wt = 600, al = L),
                t(60f, 122f, 84f, 16f, 11f, P("H:"), Hi, P("  L:"), Lo, wt = 500, col = FAINT, al = L),
            )
        },
        lg("lock", "Glass lock screen", 4, 2, Clock, Date, Weather) {
            card(320f, 160f, 32f) + listOf(
                t(20f, 14f, 280f, 20f, 15f, D("EEEE, d MMMM"), wt = 600, col = SOFT),
                t(20f, 30f, 280f, 82f, 78f, T("H:mm"), wt = 700, sp = -0.03f),
            ) + glass(100f, 116f, 120f, 30f, ShapeSpec.Pill) + listOf(
                sky(114f, 121f, 20f, 20f, tint = WHITE),
                t(138f, 116f, 72f, 30f, 14f, Tmp, P("  "), Cond, wt = 600, al = L),
            )
        },
        lg("forecast", "Glass forecast", 4, 2, Weather, Date) {
            card(320f, 160f) + listOf(
                t(22f, 18f, 140f, 18f, 13f, City, wt = 600, col = SOFT, al = L),
                t(20f, 36f, 140f, 56f, 52f, Tmp, wt = 300, al = L, sp = -0.03f),
                t(22f, 96f, 140f, 18f, 13f, Cond, wt = 600, al = L),
                t(22f, 116f, 140f, 16f, 12f, P("H:"), Hi, P("  L:"), Lo, wt = 500, col = FAINT, al = L),
                Layer.Shape(id = newId(), name = "Divider", frame = Frame(166f, 26f, 1f, 108f), fill = s(0x40FFFFFF)),
            ) + (1..3).flatMap { i ->
                val x = 172f + (i - 1) * 46f
                listOf(
                    t(x, 22f, 46f, 18f, 12f, D("next:$i:EEE"), wt = 600, col = SOFT),
                    sky(x + 9f, 54f, 28f, 28f, tint = null, day = i),
                    t(x, 100f, 46f, 20f, 15f, w(WeatherField.High, i), wt = 600),
                    t(x, 120f, 46f, 16f, 12f, w(WeatherField.Low, i), wt = 500, col = FAINT),
                )
            }
        },
        lg("droplet", "Glass droplet", 2, 2, Clock, Date, Weather) {
            glass(6f, 6f, 148f, 148f, ShapeSpec.Ellipse) + listOf(
                t(30f, 32f, 100f, 18f, 13f, D("EEE d"), wt = 600, col = SOFT),
                t(22f, 50f, 116f, 46f, 40f, T("H:mm"), wt = 600, sp = -0.02f),
                sky(52f, 102f, 22f, 22f, tint = WHITE),
                t(78f, 100f, 40f, 26f, 15f, Tmp, wt = 600, al = L),
            )
        },
        lg("capsule", "Glass capsule", 4, 1, Clock, Date, Weather) {
            glass(6f, 8f, 308f, 64f, ShapeSpec.Pill) + listOf(
                sky(26f, 24f, 32f, 32f, tint = null),
                t(62f, 20f, 60f, 40f, 22f, Tmp, wt = 600, al = L),
                t(120f, 14f, 100f, 52f, 36f, T("H:mm"), wt = 600, sp = -0.02f),
                t(222f, 20f, 72f, 20f, 13f, D("EEEE"), wt = 600, col = SOFT, al = R),
                t(222f, 40f, 72f, 20f, 13f, D("d MMM"), wt = 500, col = FAINT, al = R),
            )
        },
        lg("day", "Glass day card", 2, 2, Date, Clock, Weather) {
            card(160f, 160f) + listOf(
                t(20f, 16f, 120f, 18f, 13f, D("EEEE"), wt = 700, col = 0xFFFF8A80, al = L),
                t(18f, 30f, 124f, 70f, 66f, D("d"), wt = 300, al = L, sp = -0.03f),
                t(20f, 98f, 120f, 16f, 12f, D("MMMM"), wt = 600, col = SOFT, al = L),
                Layer.Shape(id = newId(), name = "Divider", frame = Frame(20f, 120f, 120f, 1f), fill = s(0x40FFFFFF)),
                t(20f, 124f, 64f, 22f, 14f, T("H:mm"), wt = 600, al = L),
                sky(96f, 126f, 18f, 18f, tint = WHITE),
                t(114f, 124f, 30f, 22f, 14f, Tmp, wt = 600, al = R),
            )
        },
        lg("serif_date", "Glass serif date", 2, 2, Date) {
            card(160f, 160f, 34f) + listOf(
                t(20f, 22f, 120f, 16f, 11f, D("MMMM"), wt = 500, col = SOFT, sp = 0.12f).let { it.copy(style = it.style.copy(case = TextCase.Upper)) },
                t(16f, 36f, 128f, 84f, 80f, D("d"), wt = 400, font = "dmserifdisplay"),
                t(20f, 122f, 120f, 16f, 11f, D("EEEE"), wt = 500, col = SOFT, sp = 0.12f).let { it.copy(style = it.style.copy(case = TextCase.Upper)) },
            )
        },
        lg("serif_time", "Glass serif time", 2, 2, Clock) {
            card(160f, 160f, 34f) + listOf(
                t(16f, 18f, 128f, 64f, 62f, T("hh"), wt = 400, font = "dmserifdisplay"),
                t(16f, 78f, 128f, 64f, 62f, T("mm"), wt = 400, font = "dmserifdisplay"),
            )
        },
    )
}
