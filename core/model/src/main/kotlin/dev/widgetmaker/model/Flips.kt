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
