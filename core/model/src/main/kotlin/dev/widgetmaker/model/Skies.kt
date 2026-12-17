package dev.widgetmaker.model

import dev.widgetmaker.model.MixKit.C
import dev.widgetmaker.model.MixKit.City
import dev.widgetmaker.model.MixKit.Cond
import dev.widgetmaker.model.MixKit.D
import dev.widgetmaker.model.MixKit.L
import dev.widgetmaker.model.MixKit.P
import dev.widgetmaker.model.MixKit.R
import dev.widgetmaker.model.MixKit.T
import dev.widgetmaker.model.MixKit.Tmp
import dev.widgetmaker.model.MixKit.W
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
import dev.widgetmaker.model.geometry.Frame

/**
 * Weather cards: frosted panes, pills that change color with the sky, forecast grids, and soft
 * 3D clouds whose sun, moon, rain, snow or lightning follow the weather.
 */
object Skies {
    private val skyRef = DataRef.Weather(WeatherField.Sky)
    private fun isSky(vararg k: Sky): Condition = Condition.AnyOf(k.map { Condition.Compare(skyRef, CompareOp.Equals, Operand.Text(it.name)) })
    private val day: Condition = Condition.Compare(DataRef.Sun(SunField.IsDay), CompareOp.Equals, Operand.Bool(true))
    private val night: Condition = Condition.Not(day)
    private fun all(vararg c: Condition): Condition = Condition.AllOf(c.toList())

    /** Hidden unless [cond] holds. */
    private fun Layer.onlyWhen(cond: Condition): Layer {
        val rule = listOf(VisualRule(newId(), cond, listOf(Effect.SetVisible(true))))
        return when (this) {
            is Layer.Shape -> copy(visible = false, rules = rule)
            is Layer.Icon -> copy(visible = false, rules = rule)
            is Layer.Text -> copy(visible = false, rules = rule)
            else -> this
        }
    }

    private val High = TextSegment.Chip(DataRef.Weather(WeatherField.High))
    private val Low = TextSegment.Chip(DataRef.Weather(WeatherField.Low))

    /** Today's temperature for day 0, the forecast high after that. */
    private fun dayTemp(i: Int) = TextSegment.Chip(DataRef.Weather(if (i == 0) WeatherField.Temperature else WeatherField.High, day = i))
    private fun dayName(i: Int, pattern: String = "EEE") = D(if (i == 0) pattern else "next:$i:$pattern")

    /** A raindrop: a square with one sharp corner, turned so the point is at the top. */
    private fun drop(x: Float, y: Float, size: Float, fill: Fill) = Layer.Shape(
        id = newId(), name = "Raindrop", frame = Frame(x, y, size, size, 45f),
        shape = ShapeSpec.Rectangle(CornerRadii(0f, size / 2f, size / 2f, size / 2f)), fill = fill,
    )

    /**
     * A soft 3D weather picture [w] wide at ([x], [y]), about as tall as wide: a glossy cloud with
     * the sun or moon behind it and rain, snow or lightning below, all following the weather.
     */
    private fun puffy(
        x: Float, y: Float, w: Float,
        cloud: List<Long> = listOf(0xFFFFFFFF, 0xFFEEF2F7, 0xFFB8C4D3),
        rain: Pair<Long, Long> = 0xFFA8EEFF to 0xFF1E88E5,
    ): List<Layer> {
        val k = w / 100f
        fun f(a: Float, b: Float, cw: Float, ch: Float, rot: Float = 0f) = Frame(x + a * k, y + b * k, cw * k, ch * k, rot)
        fun local(a: Float, b: Float, cw: Float, ch: Float) = Frame(a * k, b * k, cw * k, ch * k)
        val sunFill = Fill.Radial(listOf(ColorStop(0f, c(0xFFFFE57F)), ColorStop(0.6f, c(0xFFFFB300)), ColorStop(1f, c(0xFFF57C00))), 0.3f, 0.3f, 0.85f)
        val sunGlow = listOf(Shadow(c(0x80FFC107), 0f, 0f, 12f * k))
        val moonFill = lin(0xFFFFF3C4, 0xFFFFC94D, 90f)
        val moonGlow = listOf(Shadow(c(0x66FFE082), 0f, 0f, 10f * k))
        fun moon(fr: Frame, cut: Frame) = Layer.Shape(
            id = newId(), name = "Moon", frame = fr, shape = ShapeSpec.Ellipse, fill = moonFill, shadows = moonGlow,
            booleanOps = listOf(BooleanOp(PathOp.Cutout, ShapeSpec.Ellipse, cut)),
        )
        val behind = listOf(
            Layer.Shape(id = newId(), name = "Sun", frame = f(18f, 4f, 64f, 64f), shape = ShapeSpec.Ellipse, fill = sunFill, shadows = sunGlow)
                .onlyWhen(all(isSky(Sky.Clear), day)),
            Layer.Shape(id = newId(), name = "Sun behind cloud", frame = f(50f, -4f, 46f, 46f), shape = ShapeSpec.Ellipse, fill = sunFill, shadows = sunGlow)
                .onlyWhen(all(isSky(Sky.PartlyCloudy), day)),
            moon(f(22f, 4f, 58f, 58f), local(-18f, -10f, 58f, 58f)).onlyWhen(all(isSky(Sky.Clear), night)),
            moon(f(58f, -2f, 36f, 36f), local(-12f, -6f, 36f, 36f)).onlyWhen(all(isSky(Sky.PartlyCloudy, Sky.Rain), night)),
        )
        val puff = Layer.Shape(
            id = newId(), name = "Cloud", frame = f(3f, 34f, 94f, 34f), shape = ShapeSpec.Pill,
            fill = Fill.Radial(cloud.mapIndexed { i, h -> ColorStop(i / (cloud.size - 1f), c(h)) }, 0.3f, -0.7f, 1.25f),
            shadows = listOf(Shadow(c(0x40203050), 0f, 6f * k, 10f * k)),
            booleanOps = listOf(
                BooleanOp(PathOp.Merge, ShapeSpec.Ellipse, local(10f, -34f, 56f, 60f)),
                BooleanOp(PathOp.Merge, ShapeSpec.Ellipse, local(46f, -18f, 44f, 44f)),
            ),
        ).onlyWhen(isSky(Sky.PartlyCloudy, Sky.Cloudy, Sky.Rain, Sky.Thunder, Sky.Snow, Sky.Fog))
        val wet = lin(rain.first, rain.second, 90f)
        val drops = listOf(Pair(26f, 76f), Pair(46f, 84f), Pair(66f, 76f)).map { (a, b) ->
            drop(x + a * k, y + b * k, 15f * k, wet).onlyWhen(isSky(Sky.Rain, Sky.Thunder))
        }
        val bolt = Layer.Icon(id = newId(), name = "Lightning", frame = f(34f, 54f, 36f, 48f), icon = "bolt", fill = lin(0xFFFFEE58, 0xFFFFA000, 90f))
            .onlyWhen(isSky(Sky.Thunder))
        val snow = listOf(Pair(28f, 76f), Pair(48f, 86f), Pair(68f, 76f)).map { (a, b) ->
            o(x + a * k, y + b * k, 10f * k, 10f * k, lin(0xFFFFFFFF, 0xFFCFE3FF, 90f), name = "Snow").onlyWhen(isSky(Sky.Snow))
        }
        val fog = listOf(Frame(x + 12f * k, y + 74f * k, 72f * k, 6f * k), Frame(x + 24f * k, y + 84f * k, 52f * k, 6f * k)).map {
            Layer.Shape(id = newId(), name = "Mist", frame = it, shape = ShapeSpec.Pill, fill = s(0xB3E3EAF2)).onlyWhen(isSky(Sky.Fog))
        }
        return behind + puff + drops + bolt + snow + fog
    }

    private fun aqi(fr: Frame, size: Float) = Elements.aqiPill(fr.width, fr.height, size).copy(frame = fr)

    private fun metrics(fr: Frame, ink: Long, icon: Long, size: Float) = Elements.weatherMetrics(fr.width, fr.height, size, c(ink), c(icon)).copy(frame = fr)

    private fun d(key: String, title: String, cols: Int, rows: Int, build: () -> List<Layer>) =
        MixKit.Design(key, title, cols, rows, setOf(Topic.Weather), pack = "Skies", keyPrefix = "sk", build = build)

    /** Frosted glass in three panes: temperature and city, the sky, and the date. */
    private val frosted = d("frosted", "Frosted panes", 4, 2) {
        val ink = 0xFF55555E
        listOf(
            r(8f, 10f, 304f, 140f, lin(0xF2F6F5F8, 0xE6D6CAD6, 90f), 14f, st = sk(1f, 0x80FFFFFF), sh = true, name = "Glass"),
            r(196f, 80f, 116f, 70f, s(0x40505068), corners = CornerRadii(0f, 0f, 14f, 0f), name = "Date pane"),
            line(196f, 10f, 1f, 140f, 0x66707080),
            line(196f, 80f, 116f, 1f, 0x66707080),
            t(14f, 20f, 176f, 86f, 76f, Tmp, wt = 300, col = ink, name = "Temperature"),
            t(14f, 104f, 176f, 34f, 28f, City, wt = 300, col = 0xFF6B6B74, cs = TextCase.Upper, name = "City"),
            sky(229f, 20f, 50f, 50f, tint = ink),
            t(200f, 84f, 108f, 62f, 17f, D("dd.MM.yyyy"), col = W, name = "Date"),
        ) + listOf(Pair(40f, 30f), Pair(150f, 50f), Pair(260f, 120f), Pair(90f, 130f), Pair(230f, 96f)).map { (a, b) ->
            o(a, b, 3f, 3f, s(0x99FFFFFF), name = "Drop")
        }
    }

    /** A dark strip with a white weather card sticking out of its left end. */
    private val strip = d("strip", "Pop-out strip", 4, 1) {
        val ink = 0xFF3A3A44
        listOf(
            r(14f, 14f, 300f, 56f, lin(0xFFB07FB8, 0xFF23243A, 20f), 4f, sh = true, name = "Strip"),
            r(4f, 8f, 120f, 58f, s(W), 4f, sh = true, name = "Card"),
            t(10f, 11f, 100f, 14f, 10f, Cond, col = 0xFF66666E, al = L, name = "Conditions"),
            sky(14f, 31f, 26f, 26f, tint = ink),
            t(44f, 26f, 74f, 34f, 28f, Tmp, wt = 700, col = ink, al = L, name = "Temperature"),
            ic("location", 222f, 19f, 12f, 12f),
            t(236f, 17f, 72f, 16f, 12f, City, col = W, al = L, name = "City"),
            t(170f, 34f, 30f, 14f, 9f, T("a"), col = W, al = R, name = "AM / PM"),
            t(202f, 30f, 106f, 26f, 24f, T("h:mm"), wt = 700, col = W, al = R, name = "Time"),
            t(150f, 55f, 158f, 13f, 10f, D("EEEE d/M/yyyy"), col = 0xE6FFFFFF, al = R, name = "Date"),
        )
    }

    /** Grey mist, a big thin temperature and five days ahead. Raindrops run down it while it rains. */
    private val misty = d("misty", "Misty forecast", 3, 3) {
        val rainy = isSky(Sky.Rain, Sky.Thunder)
        val drops = listOf(Triple(30f, 40f, 9f), Triple(196f, 60f, 11f), Triple(206f, 118f, 8f), Triple(44f, 120f, 7f), Triple(120f, 24f, 6f)).map { (a, b, size) ->
            drop(a, b, size, lin(0x80FFFFFF, 0x26FFFFFF, 90f)).onlyWhen(rainy)
        }
        listOf(
            r(8f, 8f, 224f, 224f, lin(0xF0A7ADB3, 0xF04E5459, 90f), 18f, st = sk(1f, 0x40FFFFFF), sh = true, name = "Mist"),
        ) + drops + listOf(
            t(20f, 20f, 200f, 14f, 10f, D("d MMMM yyyy"), col = 0xCCFFFFFF, name = "Date"),
            t(30f, 34f, 180f, 78f, 70f, Tmp, wt = 200, name = "Temperature"),
            t(20f, 112f, 200f, 16f, 11f, Cond, wt = 700, cs = TextCase.Upper, sp = 1f, name = "Conditions"),
            metrics(Frame(24f, 129f, 192f, 13f), W, 0xB3FFFFFF, 9f),
        ) + (0 until 5).flatMap { i ->
            val x = 15f + i * 42f
            listOf(
                sky(x + 8f, 146f, 26f, 26f, tint = W, day = i),
                t(x, 176f, 42f, 12f, 9f, dayName(i), cs = TextCase.Upper, col = 0xB3FFFFFF, name = "Day"),
                t(x, 190f, 42f, 18f, 13f, dayTemp(i), wt = 600, name = "Temperature"),
                t(x, 208f, 42f, 12f, 8f, TextSegment.Chip(DataRef.Weather(WeatherField.RainChance, day = i)), col = 0x99FFFFFF, name = "Chance of rain"),
            )
        }
    }

    /** A pill whose color follows the sky: warm for sun, deep purple at night, rose for clouds, blue for rain. */
    private val mood = d("mood", "Mood pill", 4, 1) {
        val wet = isSky(Sky.Rain, Sky.Thunder, Sky.Snow)
        fun pill(fill: Fill, cond: Condition, name: String) = r(6f, 8f, 308f, 64f, fill, 32f, sh = true, name = name).onlyWhen(cond)
        val shade = listOf(Shadow(c(0x40000000), 0f, 1f, 3f))
        fun text(l: Layer.Text) = l.copy(style = l.style.copy(shadows = shade))
        listOf(
            pill(lin(0xFFF2C94C, 0xFFF0802A, 0f), all(day, isSky(Sky.Clear, Sky.PartlyCloudy)), "Sunny"),
            pill(lin(0xFF4A2A8C, 0xFF1C0C4A, 0f), all(night, isSky(Sky.Clear, Sky.PartlyCloudy, Sky.Cloudy, Sky.Fog)), "Night"),
            pill(lin(0xFF8FA6F0, 0xFFF08CA0, 0f), all(day, isSky(Sky.Cloudy, Sky.Fog)), "Clouds"),
            pill(lin(0xFF2C6FB7, 0xFF1C9BE6, 0f), wet, "Rain"),
            sky(16f, 8f, 64f, 64f, tint = W),
            text(t(110f, 10f, 192f, 30f, 28f, Tmp, wt = 300, al = R, name = "Temperature")),
            text(t(110f, 38f, 192f, 18f, 15f, Cond, al = R, name = "Conditions")),
            text(t(110f, 56f, 192f, 12f, 9f, D("d MMMM, yyyy"), P("  "), T("h:mma"), wt = 700, al = R, name = "Date and time")),
        )
    }

    /** Today on a lavender panel, six days ahead in a grid on white. */
    private val split = d("split", "Split forecast", 4, 2) {
        val grey = 0xFFA0A0A6
        listOf(
            r(6f, 6f, 308f, 148f, s(W), 6f, sh = true, name = "Card"),
            r(6f, 6f, 110f, 148f, s(0xFF9A9CFF), corners = CornerRadii(6f, 0f, 0f, 6f), name = "Today panel"),
            t(10f, 18f, 102f, 12f, 8.5f, D("EEE, d MMM"), wt = 700, cs = TextCase.Upper, sp = 0.5f, name = "Date"),
            t(10f, 31f, 102f, 12f, 9f, City, col = 0xE6FFFFFF, name = "City"),
            sky(37f, 50f, 40f, 40f, tint = W),
            t(10f, 96f, 102f, 12f, 8f, Cond, wt = 700, cs = TextCase.Upper, sp = 0.5f, name = "Conditions"),
            t(10f, 110f, 102f, 32f, 26f, Tmp, wt = 700, name = "Temperature"),
            line(124f, 80f, 184f, 1f, 0xFFEDEDF0),
        ) + (1..6).flatMap { i ->
            val x = 118f + ((i - 1) % 3) * 64f
            val y = 10f + ((i - 1) / 3) * 72f
            listOf(
                sky(x + 22f, y + 6f, 20f, 20f, tint = grey, day = i),
                t(x, y + 28f, 64f, 20f, 16f, dayTemp(i), wt = 700, col = grey, name = "Temperature"),
                t(x, y + 50f, 64f, 12f, 7.5f, dayName(i, "EEE d"), wt = 600, col = grey, name = "Day"),
            )
        }
    }

    /** White card with a soft blue-grey wave on the right holding a 3D sun and cloud. */
    private val wave = d("wave", "Soft wave", 4, 2) {
        val ink = 0xFF5C6B7A
        listOf(
            r(6f, 6f, 308f, 148f, s(W), 10f, sh = true, name = "Card"),
            Layer.Shape(
                id = newId(), name = "Wave", frame = Frame(6f, 6f, 308f, 148f), shape = ShapeSpec.Rectangle(CornerRadii.all(10f)),
                fill = lin(0xFFE6EDF2, 0xFFC4D2DC, 90f),
                booleanOps = listOf(BooleanOp(PathOp.Intersect, ShapeSpec.Ellipse, Frame(176f, -70f, 300f, 330f, 24f))),
            ),
            t(20f, 18f, 180f, 12f, 8.5f, D("EEEE, d MMMM"), P("  |  "), City, col = 0xFF9AA3AD, al = L, name = "Date and city"),
            t(18f, 34f, 120f, 74f, 66f, Tmp, wt = 200, col = ink, al = L, name = "Temperature"),
            t(20f, 104f, 160f, 18f, 15f, Cond, wt = 300, col = 0xFF8A96A3, al = L, name = "Conditions"),
            line(20f, 126f, 150f, 1f, 0xFFEDEFF2),
            metrics(Frame(20f, 130f, 150f, 14f), 0xFF8A96A3, 0xFFA8B4C0, 9f),
            aqi(Frame(220f, 12f, 86f, 18f), 8.5f),
        ) + puffy(196f, 36f, 104f, cloud = listOf(0xFFF7FAFC, 0xFFDCE5EC, 0xFFAFC0CD))
    }

    /** A bright gradient card: city, temperature and six days in frosted pills. */
    private fun bright(key: String, title: String, from: Long, to: Long) = d(key, title, 4, 2) {
        listOf(
            r(6f, 6f, 308f, 148f, lin(from, to, 45f), 16f, sh = true, name = "Card"),
            t(18f, 14f, 160f, 16f, 13f, City, wt = 700, al = L, name = "City"),
            t(18f, 30f, 160f, 40f, 34f, Tmp, wt = 500, al = L, name = "Temperature"),
            t(18f, 70f, 160f, 12f, 10f, P("H "), High, P("   L "), Low, wt = 600, col = 0xE6FFFFFF, al = L, name = "High and low"),
            sky(238f, 12f, 46f, 46f, tint = W),
            aqi(Frame(214f, 62f, 88f, 18f), 8.5f),
        ) + (0 until 6).flatMap { i ->
            val x = 18f + i * 48f
            listOf(
                r(x, 88f, 40f, 58f, s(0x29FFFFFF), 20f, name = "Day pill"),
                sky(x + 10f, 93f, 20f, 20f, tint = W, day = i),
                t(x, 114f, 40f, 14f, 11f, dayTemp(i), wt = 700, name = "Temperature"),
                t(x, 129f, 40f, 12f, 8f, dayName(i), name = "Day"),
            )
        }
    }

    /** A purple card with a clay 3D cloud, city, temperature and conditions. */
    private val clay = d("clay", "Clay cloud", 2, 2) {
        listOf(r(8f, 6f, 144f, 148f, lin(0xFF6D5CE6, 0xFF4A39B5, 90f), 24f, sh = true, name = "Card")) +
            puffy(40f, 10f, 80f, rain = 0xFF9BE9FF to 0xFF0A8FD8) + listOf(
                t(10f, 90f, 140f, 12f, 10f, City, name = "City"),
                t(10f, 102f, 140f, 34f, 30f, Tmp, wt = 400, name = "Temperature"),
                t(10f, 136f, 140f, 12f, 10f, Cond, col = 0xE6FFFFFF, name = "Conditions"),
            )
    }

    /** A pale card with a step cut into its top right, where a 3D cloud sits. */
    private val notch = d("notch", "Cloud notch", 4, 2) {
        val navy = 0xFF1F4E79
        listOf(
            Layer.Shape(
                id = newId(), name = "Card", frame = Frame(6f, 6f, 196f, 148f), shape = ShapeSpec.Rectangle(CornerRadii.all(22f)),
                fill = lin(0xFFF6FAFD, 0xFFDDEAF3, 90f), stroke = Stroke(1f, s(W), StrokeAlign.Inside),
                shadows = listOf(Shadow(c(0x26305070), 0f, 6f, 14f)),
                booleanOps = listOf(BooleanOp(PathOp.Merge, ShapeSpec.Rectangle(CornerRadii.all(22f)), Frame(0f, 50f, 308f, 98f))),
            ),
            t(22f, 18f, 160f, 52f, 48f, Tmp, wt = 800, col = navy, al = L, name = "Temperature"),
            t(22f, 70f, 160f, 14f, 11f, Cond, P(" ›"), col = navy, al = L, name = "Conditions"),
            t(22f, 118f, 170f, 22f, 16f, City, wt = 500, col = navy, al = L, name = "City"),
            t(190f, 122f, 110f, 16f, 12f, Low, P(" ~ "), High, col = 0xFF6D8BA6, al = R, name = "Low to high"),
            aqi(Frame(212f, 98f, 88f, 18f), 8.5f),
        ) + puffy(206f, 0f, 96f)
    }

    /** A black card with a glossy storm cloud breaking out over its top edge. */
    private val storm = d("storm", "Storm card", 4, 2) {
        listOf(
            r(8f, 24f, 304f, 128f, s(0xFF111114), 26f, sh = true, name = "Card"),
            t(26f, 36f, 168f, 18f, 15f, D("EEEE, d MMMM"), wt = 700, al = L, name = "Date"),
            t(26f, 54f, 180f, 12f, 10f, City, col = 0xCCFFFFFF, al = L, name = "City"),
            t(26f, 68f, 130f, 56f, 50f, Tmp, wt = 600, fill = lin(0xFFFFFFFF, 0xFF6E6E72, 90f), al = L, name = "Temperature"),
            t(26f, 124f, 180f, 16f, 13f, Cond, wt = 700, al = L, name = "Conditions"),
            aqi(Frame(212f, 122f, 88f, 20f), 9f),
        ) + puffy(206f, 0f, 102f, cloud = listOf(0xFFFFFFFF, 0xFFE4E7EE, 0xFF9EA6B4))
    }

    internal val designs = listOf(
        frosted, strip, misty, mood, split, wave,
        bright("bright_teal", "Bright forecast, teal", 0xFF1DD3B0, 0xFF0E9BD6),
        bright("bright_violet", "Bright forecast, violet", 0xFF8E6CF2, 0xFFB45AE8),
        bright("bright_orange", "Bright forecast, orange", 0xFFF6A23B, 0xFFF7B733),
        clay, notch, storm,
    )
}
