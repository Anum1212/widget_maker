package dev.widgetmaker.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.math.cos
import kotlin.math.sin

/**
 * How an icon layer is drawn. The shapes stay the same; only the rendering changes.
 * For Line art and Duotone the layer's color is the ink; for Neumorphic it is the surface.
 */
@Serializable
enum class IconStyle(val label: String) {
    @SerialName("flat") Flat("Flat"),
    @SerialName("line") Line("Line art"),
    @SerialName("duotone") Duotone("Duotone"),
    @SerialName("clay") Clay("Clay"),
    @SerialName("paper") Paper("Paper cut"),
    @SerialName("neumorphic") Neumorphic("Neumorphic"),
    @SerialName("3d") ThreeD("3D"),
}

/**
 * Geometry for illustrated icons, on a 64×64 grid. Strokes ([Line], [Curve], [Arc]) are
 * lines with a width; the renderer turns them into shapes so every style can draw them.
 */
sealed interface Geo {
    data class Circle(val cx: Float, val cy: Float, val r: Float) : Geo
    data class RRect(val x: Float, val y: Float, val w: Float, val h: Float, val r: Float) : Geo
    /** SVG path data scaled by [s] and moved to ([x], [y]). */
    data class Svg(val d: String, val x: Float = 0f, val y: Float = 0f, val s: Float = 1f) : Geo
    data class Star(val cx: Float, val cy: Float, val r: Float, val points: Int = 5, val inner: Float = 0.48f) : Geo
    data class Union(val parts: List<Geo>) : Geo
    data class Cut(val base: Geo, val minus: Geo) : Geo
    /** Only the part of [base] inside [mask]. */
    data class Clip(val base: Geo, val mask: Geo) : Geo
    data class Line(val x1: Float, val y1: Float, val x2: Float, val y2: Float, val width: Float) : Geo
    data class Curve(val d: String, val width: Float) : Geo
    /** A stroked arc; angles in degrees, 0 = 3 o'clock, clockwise. Flat ends. */
    data class Arc(val cx: Float, val cy: Float, val r: Float, val width: Float, val start: Float, val sweep: Float) : Geo
}

/** One colored piece of an illustration. Pieces are drawn in order, back to front. */
data class ArtPart(val geo: Geo, val color: Argb)

class ArtIcon(val key: String, val label: String, val parts: List<ArtPart>)

/** Illustrated icons: weather, sky and nature, each made of colored pieces. */
object ArtIcons {
    private val SUN = Argb.hex(0xFFFFC93C)
    private val RAY = Argb.hex(0xFFFFA62B)
    private val CLOUD = Argb.hex(0xFFF4F8FC)
    private val CLOUD_BACK = Argb.hex(0xFFCFDCEB)
    private val RAIN_CLOUD = Argb.hex(0xFFC5D3E2)
    private val STORM_CLOUD = Argb.hex(0xFF8FA3B8)
    private val RAIN = Argb.hex(0xFF4EA8F2)
    private val SNOW = Argb.hex(0xFF8CCBFF)
    private val ICE = Argb.hex(0xFFB8E2FF)
    private val MOON = Argb.hex(0xFFFFD45C)
    private val STAR = Argb.hex(0xFFFFE08A)
    private val RED = Argb.hex(0xFFFF6B6B)
    private val YELLOW = Argb.hex(0xFFFFD93D)
    private val BLUE = Argb.hex(0xFF54A0FF)
    private val FOG = Argb.hex(0xFFB4C3D3)
    private val WIND = Argb.hex(0xFF7FCBEF)
    private val GREEN = Argb.hex(0xFF4CC17A)
    private val DARK_GREEN = Argb.hex(0xFF2E8B57)
    private val TRUNK = Argb.hex(0xFF9C6B4E)
    private val PINK = Argb.hex(0xFFFF8FAB)
    private val HANDLE = Argb.hex(0xFF5D6D7E)
    private val WATER = Argb.hex(0xFF5DADE2)

    private const val DROP = "M12,2c-5.33,4.55 -8,8.48 -8,11.8c0,4.98 3.8,8.2 8,8.2s8,-3.22 8,-8.2C20,10.48 17.33,6.55 12,2z"
    private const val BOLT = "M7,2v11h3v9l7,-12h-4l4,-8z"

    /** A puffy cloud about 40 × 26 at scale 1, its top-left at ([x], [y]). */
    private fun cloud(x: Float, y: Float, s: Float): Geo {
        fun c(cx: Float, cy: Float, r: Float) = Geo.Circle(x + cx * s, y + cy * s, r * s)
        return Geo.Union(listOf(c(12f, 18f, 8f), c(24f, 12f, 12f), c(35f, 18f, 8.5f), Geo.RRect(x + 4f * s, y + 15f * s, 40f * s, 11.5f * s, 5.75f * s)))
    }

    /** Sun core and rays around ([cx], [cy]). */
    private fun sun(cx: Float, cy: Float, r: Float, rayFrom: Float, rayTo: Float, rayWidth: Float, angles: List<Int> = (0 until 8).map { it * 45 }): List<ArtPart> {
        val rays = angles.map { a ->
            val t = Math.toRadians(a.toDouble())
            Geo.Line(cx + rayFrom * cos(t).toFloat(), cy + rayFrom * sin(t).toFloat(), cx + rayTo * cos(t).toFloat(), cy + rayTo * sin(t).toFloat(), rayWidth)
        }
        return listOf(ArtPart(Geo.Union(rays), RAY), ArtPart(Geo.Circle(cx, cy, r), SUN))
    }

    private fun drop(cx: Float, top: Float, h: Float) = (h / 20f).let { s -> Geo.Svg(DROP, cx - 12f * s, top - 2f * s, s) }
    /** A six-spoke snowflake of lines (branched when big), so line art draws it as strokes. */
    private fun flake(cx: Float, cy: Float, size: Float): Geo {
        val r = size / 2f
        val w = (size * 0.11f).coerceAtLeast(2.2f)
        fun at(deg: Double, d: Float) = Pair(cx + d * cos(Math.toRadians(deg)).toFloat(), cy + d * sin(Math.toRadians(deg)).toFloat())
        val lines = mutableListOf<Geo>()
        for (k in 0 until 6) {
            val a = k * 60.0 - 90.0
            val (x, y) = at(a, r)
            lines += Geo.Line(cx, cy, x, y, w)
            if (size >= 30f) {
                val (bx, by) = at(a, r * 0.58f)
                for (side in listOf(-1, 1)) {
                    val t = Math.toRadians(a + side * 45.0)
                    lines += Geo.Line(bx, by, bx + r * 0.3f * cos(t).toFloat(), by + r * 0.3f * sin(t).toFloat(), w)
                }
            }
        }
        return Geo.Union(lines)
    }
    private fun p(geo: Geo, color: Argb) = ArtPart(geo, color)

    private fun thermometer(mercuryTop: Float, mercury: Argb) = listOf(
        p(Geo.Union(listOf(Geo.RRect(13f, 6f, 14f, 38f, 7f), Geo.Circle(20f, 46f, 10f))), CLOUD),
        p(Geo.Union(listOf(Geo.RRect(17.5f, mercuryTop, 5f, 46f - mercuryTop, 2.5f), Geo.Circle(20f, 46f, 6.5f))), mercury),
    )

    val all: List<ArtIcon> = listOf(
        ArtIcon("art_sun", "Sunny", sun(32f, 32f, 13.5f, 19f, 27f, 4.5f)),
        ArtIcon(
            "art_moon", "Clear night",
            listOf(
                p(Geo.Cut(Geo.Circle(28f, 34f, 19f), Geo.Circle(40f, 24f, 16f)), MOON),
                p(Geo.Star(46f, 26f, 6f), STAR),
                p(Geo.Star(51f, 41f, 3.6f), STAR),
            ),
        ),
        ArtIcon("art_partly", "Partly cloudy", sun(24f, 24f, 10f, 14f, 20f, 3.5f) + p(cloud(14f, 25f, 1.08f), CLOUD)),
        ArtIcon(
            "art_partly_night", "Cloudy night",
            listOf(p(Geo.Cut(Geo.Circle(24f, 24f, 13f), Geo.Circle(32f, 17f, 11f)), MOON), p(Geo.Star(41f, 12f, 4f), STAR), p(cloud(14f, 25f, 1.08f), CLOUD)),
        ),
        ArtIcon("art_cloudy", "Cloudy", listOf(p(cloud(18f, 8f, 0.95f), CLOUD_BACK), p(cloud(4f, 20f, 1.25f), CLOUD))),
        ArtIcon("art_rain", "Rain", listOf(p(cloud(6f, 4f, 1.2f), RAIN_CLOUD), p(drop(19f, 41f, 13f), RAIN), p(drop(32f, 46f, 13f), RAIN), p(drop(45f, 41f, 13f), RAIN))),
        ArtIcon(
            "art_showers", "Sun showers",
            sun(44f, 18f, 9f, 12.5f, 17.5f, 3.2f) + listOf(
                p(cloud(2f, 14f, 1.1f), CLOUD),
                p(Geo.Union(listOf(Geo.Line(18f, 48f, 15f, 57f, 3.6f), Geo.Line(30f, 48f, 27f, 57f, 3.6f), Geo.Line(42f, 48f, 39f, 57f, 3.6f))), RAIN),
            ),
        ),
        ArtIcon(
            "art_storm", "Thunderstorm",
            listOf(
                p(cloud(6f, 2f, 1.2f), STORM_CLOUD),
                p(Geo.Union(listOf(Geo.Line(16f, 42f, 13f, 52f, 3.4f), Geo.Line(48f, 42f, 45f, 52f, 3.4f))), RAIN),
                p(Geo.Svg(BOLT, 32f - 12f * 1.15f, 30f, 1.15f), SUN),
            ),
        ),
        ArtIcon("art_snow", "Snow", listOf(p(cloud(6f, 4f, 1.2f), CLOUD), p(flake(19f, 47f, 11f), SNOW), p(flake(32f, 54f, 11f), SNOW), p(flake(45f, 47f, 11f), SNOW))),
        ArtIcon("art_sleet", "Sleet", listOf(p(cloud(6f, 4f, 1.2f), RAIN_CLOUD), p(drop(19f, 41f, 13f), RAIN), p(flake(32f, 52f, 11f), SNOW), p(drop(45f, 41f, 13f), RAIN))),
        ArtIcon(
            "art_hail", "Hail",
            listOf(p(cloud(6f, 4f, 1.2f), RAIN_CLOUD), p(Geo.Union(listOf(Geo.Circle(18f, 45f, 3.6f), Geo.Circle(32f, 49f, 3.6f), Geo.Circle(46f, 45f, 3.6f), Geo.Circle(25f, 56f, 3.6f), Geo.Circle(39f, 56f, 3.6f))), ICE)),
        ),
        ArtIcon(
            "art_fog", "Fog",
            listOf(p(cloud(8f, 2f, 1.15f), CLOUD), p(Geo.Union(listOf(Geo.Line(10f, 42f, 54f, 42f, 4f), Geo.Line(6f, 50f, 44f, 50f, 4f), Geo.Line(18f, 58f, 56f, 58f, 4f))), FOG)),
        ),
        ArtIcon(
            "art_wind", "Windy",
            listOf(
                p(cloud(18f, 2f, 1.0f), CLOUD),
                p(Geo.Union(listOf(
                    Geo.Curve("M4,38 H40 C48,38 50,28 43,27 C38,26 36,31 38,33", 4f),
                    Geo.Curve("M4,47 H48 C56,47 58,57 51,59 C46,60 44,55 46,53", 4f),
                    Geo.Curve("M12,56 H30", 4f),
                )), WIND),
            ),
        ),
        ArtIcon(
            "art_rainbow", "Rainbow",
            listOf(
                p(Geo.Arc(32f, 46f, 24f, 6f, 180f, 180f), RED),
                p(Geo.Arc(32f, 46f, 18f, 6f, 180f, 180f), YELLOW),
                p(Geo.Arc(32f, 46f, 12f, 6f, 180f, 180f), BLUE),
                p(cloud(-2f, 36f, 0.6f), CLOUD),
                p(cloud(38f, 36f, 0.6f), CLOUD),
            ),
        ),
        ArtIcon("art_hot", "Hot", thermometer(18f, RED) + sun(45f, 24f, 9f, 13f, 18f, 3.2f)),
        ArtIcon("art_cold", "Cold", thermometer(32f, BLUE) + p(flake(45f, 24f, 22f), SNOW)),
        ArtIcon(
            "art_umbrella", "Umbrella",
            listOf(
                p(Geo.Curve("M32,30 V51 A5,5 0 0 1 22,51", 3.6f), HANDLE),
                p(Geo.Svg("M6,34 A26,26 0 0 1 58,34 A6.5,5 0 0 0 45,34 A6.5,5 0 0 0 32,34 A6.5,5 0 0 0 19,34 A6.5,5 0 0 0 6,34 Z"), RED),
            ),
        ),
        ArtIcon("art_drop", "Rain drop", listOf(p(drop(32f, 5f, 54f), RAIN))),
        ArtIcon("art_snowflake", "Snowflake", listOf(p(flake(32f, 32f, 52f), SNOW))),
        ArtIcon(
            "art_sunrise", "Sunrise",
            sun(32f, 40f, 12f, 16.5f, 23f, 3.6f, listOf(180, 225, 270, 315, 360)).let { (rays, core) ->
                listOf(rays, core.copy(geo = Geo.Cut(core.geo, Geo.RRect(0f, 41f, 64f, 30f, 0f))))
            } + p(Geo.Union(listOf(Geo.Line(8f, 46f, 56f, 46f, 3.6f), Geo.Line(16f, 53f, 48f, 53f, 3.6f), Geo.Line(25f, 60f, 39f, 60f, 3.6f))), WATER),
        ),
        ArtIcon(
            "art_tree", "Pine tree",
            listOf(p(Geo.RRect(28f, 48f, 8f, 13f, 2f), TRUNK), p(Geo.Svg("M32,3 L46,21 H40 L52,36 H44 L56,51 H8 L20,36 H12 L24,21 H18 Z"), GREEN)),
        ),
        ArtIcon(
            "art_leaf", "Leaf",
            listOf(p(Geo.Svg("M12,52 C8,28 24,8 56,8 C56,38 38,54 12,52 Z"), GREEN), p(Geo.Curve("M8,58 C20,44 32,30 46,18", 2.6f), DARK_GREEN)),
        ),
        ArtIcon(
            "art_flower", "Flower",
            listOf(
                p(Geo.Curve("M32,34 V61", 3.6f), GREEN),
                p(Geo.Svg("M32,54 C37,44 46,42 53,44 C49,53 41,56 32,54 Z"), GREEN),
                p(Geo.Union((0 until 6).map { i -> val t = Math.toRadians(i * 60.0 - 90); Geo.Circle(32f + 10f * cos(t).toFloat(), 22f + 10f * sin(t).toFloat(), 8f) }), PINK),
                p(Geo.Circle(32f, 22f, 6f), SUN),
            ),
        ),
    )

    /** The swoosh edge of an orb band: everything right of an S-curve, moved by ([dx], [dy]). */
    private const val SWOOSH = "M26,-6 C8,10 12,26 30,32 C46,38 50,52 38,72 L80,72 L80,-6 Z"

    /**
     * A sky orb: a circle in [base] with three swoosh bands, each lighter and further right,
     * like stacked paper. Paper cut style gives the bands their soft edges.
     */
    private fun orb(key: String, label: String, base: Long, b1: Long, b2: Long, b3: Long): ArtIcon {
        val disc = Geo.Circle(32f, 32f, 29f)
        fun band(dx: Float, dy: Float, c: Long) = ArtPart(Geo.Clip(Geo.Svg(SWOOSH, dx, dy), disc), Argb.hex(c))
        return ArtIcon(key, label, listOf(ArtPart(disc, Argb.hex(base)), band(0f, -2f, b1), band(11f, 3f, b2), band(21f, 8f, b3)))
    }

    /** A layered crescent moon with three little stars in its hollow. */
    private fun moon(): ArtIcon {
        val hollow = Geo.Circle(42.3f, 24.8f, 20f)
        return ArtIcon(
            "orb_night", "Orb · Night",
            listOf(
                ArtPart(Geo.Cut(Geo.Circle(32f, 32f, 29f), hollow), Argb.hex(0xFFA15FD0)),
                ArtPart(Geo.Cut(Geo.Circle(33.5f, 33.5f, 25f), hollow), Argb.hex(0xFFC99BEC)),
                ArtPart(Geo.Union(listOf(Geo.Circle(41f, 17.5f, 2.3f), Geo.Circle(55.5f, 18.5f, 2.3f), Geo.Circle(50.5f, 6f, 1.5f))), Argb.hex(0xFFEBDDFB)),
            ),
        )
    }

    /** Orbs for the time of day: morning, evening (afternoon onwards) and night. */
    val orbs: List<ArtIcon> = listOf(
        orb("orb_morning", "Orb · Morning", 0xFFF2A516, 0xFFF8BE3A, 0xFFFCD466, 0xFFFFE9A6),
        orb("orb_evening", "Orb · Evening", 0xFFDC5028, 0xFFEE7638, 0xFFF59A52, 0xFFFFC793),
        moon(),
    )

    /**
     * The moon in each of its eight phases ([MoonCalc.names]): a dark disc with the lit part on
     * top. The lit part is a half disc on the sunny side plus or minus the half ellipse of the
     * shadow line, which bulges toward the dark side for a crescent and away from it for a gibbous moon.
     */
    val moonPhases: List<ArtIcon> = MoonCalc.names.mapIndexed { i, name ->
        val dark = ArtPart(Geo.Circle(32f, 32f, 26f), Argb.hex(0xFF3B4256))
        val light = Argb.hex(0xFFF4E9C8)
        val f = i / 8.0
        val rx = (26 * kotlin.math.abs(kotlin.math.cos(2 * Math.PI * f))).toFloat()
        val lit: Geo? = when (i) {
            0 -> null
            4 -> Geo.Circle(32f, 32f, 26f)
            else -> {
                val waxing = i < 4
                val gibbous = i == 3 || i == 5
                val side = if (waxing) 1 else 0
                val back = if (waxing == gibbous) 1 else 0
                Geo.Svg("M32,6 A26,26 0 0 $side 32,58 A$rx,26 0 0 $back 32,6 Z")
            }
        }
        ArtIcon("moon_$i", "Moon · $name", listOfNotNull(dark, lit?.let { ArtPart(it, light) }))
    }

    /** Sea creatures, each on its own. */
    val sea: List<ArtIcon> = SeaArt.icons

    private val byKey = (all + orbs + moonPhases + sea).associateBy { it.key }
    operator fun get(key: String): ArtIcon? = byKey[key]

    /** The illustration for each sky (night versions for clear and partly cloudy). */
    fun forSky(sky: Sky, night: Boolean = false): String = when (sky) {
        Sky.Clear -> if (night) "art_moon" else "art_sun"
        Sky.PartlyCloudy -> if (night) "art_partly_night" else "art_partly"
        Sky.Cloudy -> "art_cloudy"
        Sky.Rain -> "art_rain"
        Sky.Thunder -> "art_storm"
        Sky.Snow -> "art_snow"
        Sky.Fog -> "art_fog"
    }
}

/** True for any icon key the renderer knows: a plain glyph or an illustration. */
fun isKnownIcon(key: String): Boolean = IconSet[key] != null || ArtIcons[key] != null

/** Sets [style] on this icon, or on every icon inside this group. */
fun Layer.withIconStyle(style: IconStyle): Layer = when (this) {
    is Layer.Icon -> copy(style = style)
    is Layer.Group -> copy(children = children.map { it.withIconStyle(style) })
    else -> this
}

/** The icon style used in this layer, if it is or holds icons. */
fun Layer.iconStyle(): IconStyle? = when (this) {
    is Layer.Icon -> style
    is Layer.Group -> children.firstNotNullOfOrNull { it.iconStyle() }
    else -> null
}

/**
 * A 64×64 weather picture that follows the sky (and day or night), in [style]. Every sky has
 * its own illustration; rules show only the one that matches.
 */
fun weatherArt(style: IconStyle = IconStyle.Flat, forecastDay: Int = 0): Layer.Group {
    val skyRef = DataRef.Weather(WeatherField.Sky, day = forecastDay)
    val dayRef = DataRef.Sun(SunField.IsDay)
    fun sky(s: Sky) = Condition.Compare(skyRef, CompareOp.Equals, Operand.Text(s.name))
    // Forecast days show the daytime picture.
    val day = if (forecastDay > 0) Condition.AllOf(emptyList()) else Condition.Compare(dayRef, CompareOp.Equals, Operand.Bool(true))
    val night = Condition.Not(day)
    fun art(name: String, key: String, cond: Condition) = Layer.Icon(
        id = newId(), name = name, frame = dev.widgetmaker.model.geometry.Frame(0f, 0f, 64f, 64f), icon = key, style = style,
        visible = false, rules = listOf(VisualRule(newId(), cond, listOf(Effect.SetVisible(true)))),
    )
    val parts = listOf(
        art("Sunny", "art_sun", Condition.AllOf(listOf(sky(Sky.Clear), day))),
        art("Clear night", "art_moon", Condition.AllOf(listOf(sky(Sky.Clear), night))),
        art("Partly cloudy", "art_partly", Condition.AllOf(listOf(sky(Sky.PartlyCloudy), day))),
        art("Cloudy night", "art_partly_night", Condition.AllOf(listOf(sky(Sky.PartlyCloudy), night))),
        art("Cloudy", "art_cloudy", sky(Sky.Cloudy)),
        art("Rain", "art_rain", sky(Sky.Rain)),
        art("Thunderstorm", "art_storm", sky(Sky.Thunder)),
        art("Snow", "art_snow", sky(Sky.Snow)),
        art("Fog", "art_fog", sky(Sky.Fog)),
    )
    return Layer.Group(id = newId(), name = "Weather art", frame = dev.widgetmaker.model.geometry.Frame(0f, 0f, 64f, 64f), children = parts)
}

/**
 * A 64×64 orb that follows the time of day: a golden swirl in the morning (sunrise to noon),
 * an orange one from noon to sunset, and a crescent moon at night.
 */
fun dayPartOrb(style: IconStyle = IconStyle.Flat): Layer.Group {
    val day = Condition.Compare(DataRef.Sun(SunField.IsDay), CompareOp.Equals, Operand.Bool(true))
    val beforeNoon = Condition.Compare(DataRef.Time("HH:mm"), CompareOp.Less, Operand.Number(12.0))
    fun orb(name: String, key: String, cond: Condition) = Layer.Icon(
        id = newId(), name = name, frame = dev.widgetmaker.model.geometry.Frame(0f, 0f, 64f, 64f), icon = key, style = style,
        visible = false, rules = listOf(VisualRule(newId(), cond, listOf(Effect.SetVisible(true)))),
    )
    val parts = listOf(
        orb("Morning", "orb_morning", Condition.AllOf(listOf(day, beforeNoon))),
        orb("Evening", "orb_evening", Condition.AllOf(listOf(day, Condition.Not(beforeNoon)))),
        orb("Night", "orb_night", Condition.Not(day)),
    )
    return Layer.Group(id = newId(), name = "Time of day orb", frame = dev.widgetmaker.model.geometry.Frame(0f, 0f, 64f, 64f), children = parts)
}

/** A 64×64 moon that shows tonight's phase, in [style]. */
fun moonArt(style: IconStyle = IconStyle.Flat): Layer.Group {
    val phase = DataRef.Sun(SunField.MoonPhase)
    val parts = ArtIcons.moonPhases.mapIndexed { i, icon ->
        Layer.Icon(
            id = newId(), name = MoonCalc.names[i], frame = dev.widgetmaker.model.geometry.Frame(0f, 0f, 64f, 64f), icon = icon.key, style = style,
            visible = false, rules = listOf(VisualRule(newId(), Condition.Compare(phase, CompareOp.Equals, Operand.Text(MoonCalc.names[i])), listOf(Effect.SetVisible(true)))),
        )
    }
    return Layer.Group(id = newId(), name = "Moon phase", frame = dev.widgetmaker.model.geometry.Frame(0f, 0f, 64f, 64f), children = parts)
}
