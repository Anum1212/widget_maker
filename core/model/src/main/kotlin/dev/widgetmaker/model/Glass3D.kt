package dev.widgetmaker.model

import dev.widgetmaker.model.MixKit.R
import dev.widgetmaker.model.MixKit.Tmp
import dev.widgetmaker.model.MixKit.c
import dev.widgetmaker.model.MixKit.lin
import dev.widgetmaker.model.MixKit.o
import dev.widgetmaker.model.MixKit.r
import dev.widgetmaker.model.MixKit.s
import dev.widgetmaker.model.MixKit.sk
import dev.widgetmaker.model.MixKit.t
import dev.widgetmaker.model.geometry.Frame
import kotlin.math.atan2
import kotlin.math.hypot

/**
 * 3D glass weather tiles: a glass card leaning back, the temperature on it, and a glossy cloud
 * (with sun, rain, snow or lightning, following the weather) floating in front of it. On the
 * home screen they keep a fixed lean; in the app they also tilt with the phone.
 */
object Glass3D {
    private class Look(
        val cardTop: Long, val cardBottom: Long, val edge: Long, val rim: Long,
        val cloud: List<Long>, val cloudShadow: Long, val drop: List<Long>, val bolt: Long,
    )

    private val blue = Look(
        cardTop = 0xE6A6ECFF, cardBottom = 0xF00A4FD6, edge = 0xFF1F5FD8, rim = 0x99FFFFFF,
        cloud = listOf(0xFFFFFFFF, 0xFFD2E8FF, 0xFF3C7DFF), cloudShadow = 0x55002A80,
        drop = listOf(0xFFC4F6FF, 0xFF4EA8FF), bolt = 0xFFB8F2FF,
    )
    private val sky = Look(
        cardTop = 0xE6E9FCFF, cardBottom = 0xF02E9AF0, edge = 0xFF4FAEF0, rim = 0xB3FFFFFF,
        cloud = listOf(0xFFFFFFFF, 0xFFEAF7FF, 0xFFA6D8F7), cloudShadow = 0x40005A99,
        drop = listOf(0xFFE0FAFF, 0xFF6CC4FF), bolt = 0xFFFFF59D,
    )
    private val teal = Look(
        cardTop = 0xD9A8FFF8, cardBottom = 0xF00A4F47, edge = 0xFF0B463F, rim = 0x80E0FFFF,
        cloud = listOf(0xFFB4E4DE, 0xFF4BA89D, 0xFF1A4F4A), cloudShadow = 0x66001A17,
        drop = listOf(0xFF9CFFF0, 0xFF2FD6B8), bolt = 0xFF5CFFE6,
    )

    private val skyRef = DataRef.Weather(WeatherField.Sky)
    private fun isSky(vararg k: Sky) = Condition.AnyOf(k.map { Condition.Compare(skyRef, CompareOp.Equals, Operand.Text(it.name)) })
    private fun <L : Layer> L.onlyWhen(cond: Condition): Layer = when (val l: Layer = this) {
        is Layer.Shape -> l.copy(visible = false, rules = listOf(VisualRule(newId(), cond, listOf(Effect.SetVisible(true)))))
        else -> l
    }

    /** A rounded stroke from ([x1], [y1]) to ([x2], [y2]), [w] wide. */
    private fun stroke(x1: Float, y1: Float, x2: Float, y2: Float, w: Float, fill: Fill, glow: Long? = null, name: String): Layer.Shape {
        val len = hypot(x2 - x1, y2 - y1) + w
        val angle = Math.toDegrees(atan2((y2 - y1).toDouble(), (x2 - x1).toDouble())).toFloat() - 90f
        return Layer.Shape(
            id = newId(), name = name, frame = Frame((x1 + x2) / 2f - w / 2f, (y1 + y2) / 2f - len / 2f, w, len, angle),
            shape = ShapeSpec.Pill, fill = fill,
            shadows = glow?.let { listOf(Shadow(c(it), 0f, 0f, 6f)) }.orEmpty(),
        )
    }

    private fun build(name: String, look: Look): WidgetProject {
        val lifts = HashMap<String, Float>()
        fun Layer.lift(z: Float): Layer = also { lifts[id] = z }

        // The card: a darker slab behind gives it thickness, a glass face on top.
        val slab = r(26f, 24f, 114f, 116f, s(look.edge), 30f, name = "Card edge").lift(-9f)
        val face = r(22f, 20f, 114f, 116f, lin(look.cardTop, look.cardBottom, 50f), 30f, st = sk(1.2f, look.rim), name = "Card").let {
            it.copy(shadows = listOf(Shadow(c(0x33000000), 0f, 8f, 16f)))
        }.lift(0f)
        val sheen = r(22f, 20f, 114f, 116f, Fill.Radial(listOf(ColorStop(0f, c(0x66FFFFFF)), ColorStop(1f, c(0x00FFFFFF))), 0.1f, 0.05f, 0.75f), 30f, name = "Sheen").lift(0.5f)
        val temp = t(66f, 26f, 62f, 48f, 44f, Tmp, wt = 500, font = "dosis", al = R, name = "Temperature").let {
            it.copy(style = it.style.copy(shadows = listOf(Shadow(c(0x40002255), 0f, 2f, 4f))))
        }.lift(6f)
        val unit = t(118f, 58f, 14f, 16f, 12f, TextSegment.Plain("c"), wt = 500, font = "dosis", name = "Unit").lift(6f)

        // Weather art, each piece shown for its kind of sky.
        val sunFill = Fill.Radial(listOf(ColorStop(0f, c(0xFFFFF176)), ColorStop(0.55f, c(0xFFFFC107)), ColorStop(1f, c(0xFFFF9800))), 0.35f, 0.3f, 0.8f)
        val sunGlow = listOf(Shadow(c(0x99FFD54F), 0f, 0f, 14f))
        val bigSun = o(36f, 46f, 64f, 64f, sunFill, name = "Sun").let { it.copy(shadows = sunGlow) }.onlyWhen(isSky(Sky.Clear)).lift(16f)
        val smallSun = o(18f, 58f, 44f, 44f, sunFill, name = "Sun behind cloud").let { it.copy(shadows = sunGlow) }.onlyWhen(isSky(Sky.PartlyCloudy)).lift(12f)

        val dropFill = lin(look.drop[0], look.drop[1], 90f)
        val drops = listOf(
            stroke(50f, 110f, 44f, 124f, 7f, dropFill, name = "Rain"),
            stroke(70f, 110f, 64f, 124f, 7f, dropFill, name = "Rain"),
            stroke(60f, 128f, 55f, 140f, 7f, dropFill, name = "Rain"),
            stroke(90f, 116f, 80f, 138f, 7f, dropFill, name = "Rain"),
        ).map { it.onlyWhen(isSky(Sky.Rain)).lift(14f) }
        val flakes = listOf(Pair(46f, 116f), Pair(68f, 114f), Pair(58f, 132f), Pair(84f, 126f)).map { (x, y) ->
            o(x, y, 9f, 9f, s(0xFFFFFFFF), name = "Snow").let { it.copy(shadows = listOf(Shadow(c(0x66FFFFFF), 0f, 0f, 4f))) }.onlyWhen(isSky(Sky.Snow)).lift(14f)
        }
        val boltFill = s(look.bolt)
        val bolt = listOf(
            stroke(76f, 104f, 64f, 126f, 7f, boltFill, look.bolt and 0xFFFFFF or 0xCC000000, "Lightning"),
            stroke(64f, 126f, 78f, 124f, 7f, boltFill, look.bolt and 0xFFFFFF or 0xCC000000, "Lightning"),
            stroke(78f, 124f, 64f, 148f, 7f, boltFill, look.bolt and 0xFFFFFF or 0xCC000000, "Lightning"),
        ).map { it.onlyWhen(isSky(Sky.Thunder)).lift(14f) }

        // A cloud from one rounded base and two puffs, merged so one gradient runs over it.
        val cloud = Layer.Shape(
            id = newId(), name = "Cloud", frame = Frame(14f, 86f, 94f, 34f), shape = ShapeSpec.Pill,
            fill = Fill.Radial(look.cloud.mapIndexed { i, h -> ColorStop(i / (look.cloud.size - 1f), c(h)) }, 0.25f, -0.9f, 1.25f),
            stroke = Stroke(1f, s(0x66FFFFFF), StrokeAlign.Inside),
            shadows = listOf(Shadow(c(look.cloudShadow), 0f, 8f, 12f)),
            booleanOps = listOf(
                BooleanOp(PathOp.Merge, ShapeSpec.Ellipse, Frame(10f, -34f, 56f, 60f)),
                BooleanOp(PathOp.Merge, ShapeSpec.Ellipse, Frame(46f, -18f, 44f, 44f)),
            ),
        ).onlyWhen(isSky(Sky.PartlyCloudy, Sky.Cloudy, Sky.Rain, Sky.Thunder, Sky.Snow, Sky.Fog)).lift(24f)

        val layers = listOf(slab, face, sheen, temp, unit, bigSun, smallSun) + drops + flakes + bolt + cloud
        return WidgetProject(
            id = newId(), name = name, width = 160f, height = 160f, gridColumns = 2, gridRows = 2, layers = layers,
            depth = Depth(tiltX = 6f, tiltY = 16f, layers = lifts),
        )
    }

    private val topics = setOf(Topic.Weather)
    val templates = listOf(
        Template("g3_blue", "3D glass weather, blue", "A glass card with a floating cloud that follows the weather", 2, 2, { build("3D glass weather, blue", blue) }, pack = "3D", topics = topics),
        Template("g3_sky", "3D glass weather, sky", "A light glass card with a floating cloud and sun", 2, 2, { build("3D glass weather, sky", sky) }, pack = "3D", topics = topics),
        Template("g3_teal", "3D glass weather, teal", "A dark teal glass card with a floating storm cloud", 2, 2, { build("3D glass weather, teal", teal) }, pack = "3D", topics = topics),
    )
}
