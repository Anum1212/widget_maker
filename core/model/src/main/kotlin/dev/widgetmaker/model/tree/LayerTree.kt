package dev.widgetmaker.model.tree

import dev.widgetmaker.model.CrossAlign
import dev.widgetmaker.model.GroupLayout
import dev.widgetmaker.model.Layer
import dev.widgetmaker.model.geometry.Affine
import dev.widgetmaker.model.geometry.Vec2
import dev.widgetmaker.model.withBase

/** Resolves Auto-Row / Auto-Column positions. Freeform children are returned unchanged. */
object LayoutEngine {
    fun arrange(group: Layer.Group): List<Layer> = when (val l = group.layout) {
        GroupLayout.Freeform -> group.children
        is GroupLayout.AutoRow -> stack(group, l.spacing, l.padding, l.align, horizontal = true)
        is GroupLayout.AutoColumn -> stack(group, l.spacing, l.padding, l.align, horizontal = false)
    }

    private fun stack(g: Layer.Group, spacing: Float, padding: Float, align: CrossAlign, horizontal: Boolean): List<Layer> {
        var cursor = padding
        return g.children.map { child ->
            if (!child.visible) return@map child
            val f = child.frame
            val main = cursor
            cursor += (if (horizontal) f.width else f.height) + spacing
            val crossSize = if (horizontal) g.frame.height else g.frame.width
            val childCross = if (horizontal) f.height else f.width
            val cross = when (align) {
                CrossAlign.Start -> padding
                CrossAlign.Center -> (crossSize - childCross) / 2f
                CrossAlign.End -> crossSize - padding - childCross
            }
            child.withBase(frame = if (horizontal) f.copy(x = main, y = cross) else f.copy(x = cross, y = main))
        }
    }
}

/** A layer plus where it sits in the tree: its world transform and its ancestor groups (root first). */
data class Placed(val layer: Layer, val world: Affine, val ancestors: List<Layer.Group>) {
    val parent: Layer.Group? get() = ancestors.lastOrNull()
    /** Transform from the parent's local space to the canvas. */
    val parentWorld: Affine get() = world * layer.frame.toParent().inverse()
}

data class FlatLayer(val layer: Layer, val depth: Int, val parentId: String?)

/** Immutable tree operations. Every edit returns a new list and shares the untouched branches. */
object LayerTree {

    fun find(layers: List<Layer>, id: String): Layer? {
        for (l in layers) {
            if (l.id == id) return l
            if (l is Layer.Group) find(l.children, id)?.let { return it }
        }
        return null
    }

    /** Finds a layer with its world transform, using laid-out positions inside auto groups. */
    fun place(layers: List<Layer>, id: String, parentWorld: Affine = Affine.Identity, ancestors: List<Layer.Group> = emptyList()): Placed? {
        for (l in layers) {
            val world = parentWorld * l.frame.toParent()
            if (l.id == id) return Placed(l, world, ancestors)
            if (l is Layer.Group) place(LayoutEngine.arrange(l), id, world, ancestors + l)?.let { return it }
        }
        return null
    }

    fun update(layers: List<Layer>, id: String, f: (Layer) -> Layer): List<Layer> = layers.map { l ->
        when {
            l.id == id -> f(l)
            l is Layer.Group -> {
                val c = update(l.children, id, f)
                if (c === l.children || c == l.children) l else l.copy(children = c)
            }
            else -> l
        }
    }

    fun remove(layers: List<Layer>, id: String): List<Layer> = layers.mapNotNull { l ->
        when {
            l.id == id -> null
            l is Layer.Group -> l.copy(children = remove(l.children, id))
            else -> l
        }
    }

    /** Inserts [layer] into [parentId] (null = root) at [index] (clamped; -1 = on top). */
    fun insert(layers: List<Layer>, parentId: String?, index: Int, layer: Layer): List<Layer> {
        if (parentId == null) return layers.toMutableList().apply { add(clampIndex(index, size), layer) }
        return update(layers, parentId) { p ->
            if (p is Layer.Group) p.copy(children = p.children.toMutableList().apply { add(clampIndex(index, size), layer) }) else p
        }
    }

    private fun clampIndex(i: Int, size: Int) = if (i < 0) size else i.coerceAtMost(size)

    fun siblingsOf(layers: List<Layer>, id: String): List<Layer>? {
        if (layers.any { it.id == id }) return layers
        for (l in layers) if (l is Layer.Group) siblingsOf(l.children, id)?.let { return it }
        return null
    }

    fun parentIdOf(layers: List<Layer>, id: String, parent: String? = null): Result<String?> {
        for (l in layers) {
            if (l.id == id) return Result.success(parent)
            if (l is Layer.Group) parentIdOf(l.children, id, l.id).let { if (it.isSuccess) return it }
        }
        return Result.failure(NoSuchElementException(id))
    }

    /** Moves [id] to [toIndex] among its siblings (index in paint order: 0 = bottom). */
    fun reorder(layers: List<Layer>, id: String, toIndex: Int): List<Layer> {
        fun move(list: List<Layer>): List<Layer> {
            val from = list.indexOfFirst { it.id == id }
            if (from < 0) return list
            val m = list.toMutableList()
            val item = m.removeAt(from)
            m.add(toIndex.coerceIn(0, m.size), item)
            return m
        }
        if (layers.any { it.id == id }) return move(layers)
        return layers.map { l -> if (l is Layer.Group) l.copy(children = reorder(l.children, id, toIndex)) else l }
    }

    /** Top-most first, the order the layer drawer shows. */
    fun flatten(layers: List<Layer>, depth: Int = 0, parentId: String? = null): List<FlatLayer> =
        layers.asReversed().flatMap { l ->
            listOf(FlatLayer(l, depth, parentId)) +
                if (l is Layer.Group) flatten(l.children, depth + 1, l.id) else emptyList()
        }

    /**
     * Topmost visible, unlocked leaf under [p] (canvas space). [slop] grows small targets so thin
     * lines and small text are still easy to tap.
     */
    fun hitTest(
        layers: List<Layer>,
        p: Vec2,
        slop: Float = 0f,
        parentWorld: Affine = Affine.Identity,
        ancestors: List<Layer.Group> = emptyList(),
    ): Placed? {
        for (l in layers.asReversed()) {
            if (!l.visible || l.locked) continue
            val world = parentWorld * l.frame.toParent()
            if (l is Layer.Group) {
                hitTest(LayoutEngine.arrange(l), p, slop, world, ancestors + l)?.let { return it }
                continue
            }
            val local = world.inverse().map(p)
            val padX = maxOf(0f, slop - l.frame.width / 2f)
            val padY = maxOf(0f, slop - l.frame.height / 2f)
            if (local.x in -padX..(l.frame.width + padX) && local.y in -padY..(l.frame.height + padY)) {
                return Placed(l, world, ancestors)
            }
        }
        return null
    }
}
