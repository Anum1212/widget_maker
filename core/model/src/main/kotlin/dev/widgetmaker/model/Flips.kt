package dev.widgetmaker.model

import dev.widgetmaker.model.geometry.Affine
import dev.widgetmaker.model.geometry.Rect
import dev.widgetmaker.model.geometry.Vec2
import dev.widgetmaker.model.tree.LayoutEngine
import kotlin.math.abs

/**
 * A flip card ([Layer.Group.flip]) as placed in the widget.
 * [world] maps the group's local space to design units. [bounds] is its box in design units, and
 * [hingeY] is the fold line (the group's vertical middle).
 */
class FlipCard(val group: Layer.Group, val world: Affine, val bounds: Rect, val hingeY: Float) {
    /** Only cards that aren't turned can fold on the home screen, where folds are straight up and down. */
    val upright: Boolean get() = abs(world.b) < 1e-4f && abs(world.c) < 1e-4f && world.d > 0f
}

/** Finds flip cards and works out which ones change between two moments. */
object Flips {
    /** Visible flip cards, after rules, in drawing order. Flip cards inside flip cards aren't searched. */
    fun cards(project: WidgetProject, data: DataSnapshot): List<FlipCard> {
        val out = mutableListOf<FlipCard>()
        fun walk(layers: List<Layer>, parent: Affine) {
            for (raw in layers) {
                val l = RuleEngine.apply(raw, data)
                if (!l.visible || l.opacity <= 0f || l !is Layer.Group) continue
                val world = parent * l.frame.toParent()
                if (l.flip) {
                    val pts = listOf(Vec2(0f, 0f), Vec2(l.frame.width, 0f), Vec2(l.frame.width, l.frame.height), Vec2(0f, l.frame.height)).map(world::map)
                    val r = Rect(pts.minOf { it.x }, pts.minOf { it.y }, pts.maxOf { it.x }, pts.maxOf { it.y })
                    out += FlipCard(l, world, r, world.map(Vec2(0f, l.frame.height / 2f)).y)
                } else walk(LayoutEngine.arrange(l), world)
            }
        }
        walk(project.layers, Affine.Identity)
        return out
    }

    /** Ids of flip cards whose data shows differently in [new] than in [old]. */
    fun changed(project: WidgetProject, old: DataSnapshot, new: DataSnapshot): Set<String> =
        cards(project, new).filter { card ->
            val refs = DataUsage.refs(listOf(card.group))
            // Compare what shows, not the hidden numbers (a time chip's number moves every minute).
            refs.any { r -> old.resolve(r).let { o -> new.resolve(r).let { n -> o.text != n.text || o.bool != n.bool } } }
        }.map { it.group.id }.toSet()
}

/**
 * An hourglass as placed in the widget. [parent] maps its parent's space to design units, and
 * [bounds] is its box in design units. A 180° turn about the box's middle keeps it in the same box.
 */
class GlassPlace(val layer: Layer.Progress, val parent: Affine, val bounds: Rect)

/** Finds the hourglasses, so the home screen can turn them over as one smooth animation. */
object Glasses {
    /** Visible hourglasses, after rules, in drawing order. */
    fun find(project: WidgetProject, data: DataSnapshot): List<GlassPlace> {
        val out = mutableListOf<GlassPlace>()
        fun walk(layers: List<Layer>, parent: Affine) {
            for (raw in layers) {
                val l = RuleEngine.apply(raw, data)
                if (!l.visible || l.opacity <= 0f) continue
                if (l is Layer.Group) walk(LayoutEngine.arrange(l), parent * l.frame.toParent())
                else if (l is Layer.Progress && l.style is ProgressStyle.Hourglass) {
                    val world = parent * l.frame.toParent()
                    val pts = listOf(Vec2(0f, 0f), Vec2(l.frame.width, 0f), Vec2(l.frame.width, l.frame.height), Vec2(0f, l.frame.height)).map(world::map)
                    out += GlassPlace(l, parent, Rect(pts.minOf { it.x }, pts.minOf { it.y }, pts.maxOf { it.x }, pts.maxOf { it.y }))
                }
            }
        }
        walk(project.layers, Affine.Identity)
        return out
    }

    /** True in the moment a new glass begins, while the old one turns over. */
    fun turning(data: DataSnapshot): Boolean = (data.resolve(DataRef.Timer(TimerField.Flip)).number ?: 1.0) < 1.0

    /** The old glass before it turns ([turned] false) or the new one after, both still while turning. */
    fun still(data: DataSnapshot, turned: Boolean): DataSnapshot {
        val flip = DataRef.Timer(TimerField.Flip)
        val running = DataRef.Timer(TimerField.Running)
        return DataSnapshot { ref ->
            when (ref) {
                flip -> if (turned) DataValue("1", number = 1.0) else DataValue("0", number = 0.0)
                running -> DataValue("", bool = false)
                else -> data.resolve(ref)
            }
        }
    }

    private fun all(layers: List<Layer>): List<Layer.Progress> = layers.flatMap { l ->
        when {
            l is Layer.Group -> all(l.children)
            l is Layer.Progress && l.style is ProgressStyle.Hourglass -> listOf(l)
            else -> emptyList()
        }
    }

    /** True if an hourglass in [project] keeps its sand level as the phone tilts. */
    fun sways(project: WidgetProject): Boolean = all(project.layers).any { (it.style as ProgressStyle.Hourglass).sway }

    /** True if [project] has an hourglass. */
    fun has(project: WidgetProject): Boolean = all(project.layers).isNotEmpty()

    /** The sand of [project]'s first hourglass. */
    fun sandOf(project: WidgetProject): Fill? = all(project.layers).firstOrNull()?.fill

    /** Sand colors to pick from, light to deep so a heap shades from its top down. */
    val sands: List<Pair<String, Fill>> = listOf(
        "Gold" to sandFill(0xFFFFE08A, 0xFFE0A030),
        "Peach" to sandFill(0xFFF5A06E, 0xFFE8506E),
        "Blue" to sandFill(0xFF8FB0F2, 0xFF4F78D8),
        "Violet" to sandFill(0xFFB79CFF, 0xFF6A4BF0),
        "Mint" to sandFill(0xFF9FF0D0, 0xFF2FB98A),
        "Rose" to sandFill(0xFFFFB3C8, 0xFFE0567F),
        "Snow" to sandFill(0xFFFFFFFF, 0xFFC9D2DE),
    )

    private fun sandFill(top: Long, bottom: Long): Fill =
        Fill.Linear(listOf(ColorStop(0f, Argb.hex(top)), ColorStop(1f, Argb.hex(bottom))), 90f)

    /** [project] with every hourglass's sand in [fill]. */
    fun withSand(project: WidgetProject, fill: Fill): WidgetProject {
        fun map(layers: List<Layer>): List<Layer> = layers.map { l ->
            when {
                l is Layer.Group -> l.copy(children = map(l.children))
                l is Layer.Progress && l.style is ProgressStyle.Hourglass -> l.copy(fill = fill)
                else -> l
            }
        }
        return project.copy(layers = map(project.layers))
    }
}
