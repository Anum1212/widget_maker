package dev.widgetmaker.model.geometry

import kotlin.math.max
import kotlin.math.min

enum class AlignEdge { Left, CenterX, Right, Top, CenterY, Bottom }

/**
 * Align and distribute for multi-selection. Works on each layer's visible bounds (rotation
 * included) in the shared parent's space, and returns how far to move each one.
 */
object Arrange {
    /** The union of [rects]. */
    fun union(rects: List<Rect>): Rect = Rect(rects.minOf { it.left }, rects.minOf { it.top }, rects.maxOf { it.right }, rects.maxOf { it.bottom })

    /**
     * Lines every rect up on [edge] of the selection's union. With a single rect, [container]
     * (the parent or widget bounds) is used instead, so "align left" puts it at the left edge.
     */
    fun align(rects: List<Rect>, edge: AlignEdge, container: Rect): List<Vec2> {
        if (rects.isEmpty()) return emptyList()
        val ref = if (rects.size == 1) container else union(rects)
        return rects.map { r ->
            when (edge) {
                AlignEdge.Left -> Vec2(ref.left - r.left, 0f)
                AlignEdge.CenterX -> Vec2(ref.centerX - r.centerX, 0f)
                AlignEdge.Right -> Vec2(ref.right - r.right, 0f)
                AlignEdge.Top -> Vec2(0f, ref.top - r.top)
                AlignEdge.CenterY -> Vec2(0f, ref.centerY - r.centerY)
                AlignEdge.Bottom -> Vec2(0f, ref.bottom - r.bottom)
            }
        }
    }

    /**
     * Equal gaps between neighbors along one axis. The outermost two stay put, and the rest move.
     * Needs at least 3; fewer gives zero moves.
     */
    fun distribute(rects: List<Rect>, horizontal: Boolean): List<Vec2> {
        if (rects.size < 3) return rects.map { Vec2(0f, 0f) }
        val lo: (Rect) -> Float = { if (horizontal) it.left else it.top }
        val size: (Rect) -> Float = { if (horizontal) it.width else it.height }
        val order = rects.indices.sortedBy { lo(rects[it]) }
        val first = rects[order.first()]
        val last = rects[order.last()]
        val span = (lo(last) + size(last)) - lo(first)
        val gap = (span - rects.sumOf { size(it).toDouble() }.toFloat()) / (rects.size - 1)
        val out = MutableList(rects.size) { Vec2(0f, 0f) }
        var cursor = lo(first)
        for (i in order) {
            val d = cursor - lo(rects[i])
            out[i] = if (horizontal) Vec2(d, 0f) else Vec2(0f, d)
            cursor += size(rects[i]) + gap
        }
        return out
    }

    /** Rects that overlap the marquee [m] at all. */
    fun touching(m: Rect, rects: List<Rect>): List<Int> = rects.indices.filter { i ->
        val r = rects[i]
        min(m.right, r.right) > max(m.left, r.left) && min(m.bottom, r.bottom) > max(m.top, r.top)
    }
}
