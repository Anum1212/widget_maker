package dev.widgetmaker.model.geometry

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** A guide line segment in the parent's space, drawn by the editor while dragging. */
data class Guide(val x1: Float, val y1: Float, val x2: Float, val y2: Float, val kind: Kind) {
    enum class Kind { Align, Center, Spacing }
}

data class SnapResult(val dx: Float, val dy: Float, val guides: List<Guide>)

/**
 * Magnetic snapping for moves. It snaps to:
 *  - the container's edges and center,
 *  - sibling edges and centers,
 *  - equal spacing (repeating an existing sibling gap, or centering between two neighbors).
 */
object SnapEngine {

    fun snapMove(moving: Rect, siblings: List<Rect>, container: Rect, threshold: Float): SnapResult {
        val x = snapAxis(moving, siblings, container, threshold, Axis.X)
        val y = snapAxis(moving, siblings, container, threshold, Axis.Y)
        val snapped = moving.offset(x.delta, y.delta)
        val guides = guidesFor(x, snapped, siblings, container) + guidesFor(y, snapped, siblings, container)
        return SnapResult(x.delta, y.delta, guides)
    }

    private class Spacing(val before: Rect?, val after: Rect?, val reference: Pair<Rect, Rect>?)

    private class AxisResult(val axis: Axis, val delta: Float, val spacing: Spacing?)

    private fun guidesFor(r: AxisResult, m: Rect, siblings: List<Rect>, container: Rect): List<Guide> {
        val axis = r.axis
        val out = mutableListOf<Guide>()
        val spacing = r.spacing
        if (spacing != null) {
            spacing.before?.let { out += gapGuide(it, m, axis) }
            spacing.after?.let { out += gapGuide(m, it, axis) }
            spacing.reference?.let { (a, b) -> out += gapGuide(a, b, axis) }
            return out
        }
        if (r.delta == 0f && !touchesAny(m, siblings, container, axis)) return out
        val eps = 0.5f
        val points = listOf(m.lo(axis), m.mid(axis), m.hi(axis))
        val containerLines = listOf(
            container.lo(axis) to Guide.Kind.Align,
            container.mid(axis) to Guide.Kind.Center,
            container.hi(axis) to Guide.Kind.Align,
        )
        for ((t, kind) in containerLines) {
            if (points.any { abs(it - t) < eps }) out += line(axis, t, container.crossLo(axis), container.crossHi(axis), kind)
        }
        for (s in siblings) for (t in listOf(s.lo(axis), s.mid(axis), s.hi(axis))) {
            if (points.any { abs(it - t) < eps }) {
                out += line(axis, t, min(m.crossLo(axis), s.crossLo(axis)), max(m.crossHi(axis), s.crossHi(axis)), Guide.Kind.Align)
            }
        }
        return out.distinct()
    }

    private fun touchesAny(m: Rect, siblings: List<Rect>, container: Rect, axis: Axis): Boolean {
        val pts = listOf(m.lo(axis), m.mid(axis), m.hi(axis))
        val targets = listOf(container.lo(axis), container.mid(axis), container.hi(axis)) +
            siblings.flatMap { listOf(it.lo(axis), it.mid(axis), it.hi(axis)) }
        return pts.any { p -> targets.any { abs(it - p) < 0.5f } }
    }

    private fun line(axis: Axis, at: Float, from: Float, to: Float, kind: Guide.Kind) =
        if (axis == Axis.X) Guide(at, from, at, to, kind) else Guide(from, at, to, at, kind)

    /** A segment across the gap between [a] (before) and [b] (after) on [axis]. */
    private fun gapGuide(a: Rect, b: Rect, axis: Axis): Guide {
        val c0 = max(a.crossLo(axis), b.crossLo(axis))
        val c1 = min(a.crossHi(axis), b.crossHi(axis))
        val cross = if (c1 > c0) (c0 + c1) / 2f else (a.crossMid(axis) + b.crossMid(axis)) / 2f
        return if (axis == Axis.X) Guide(a.right, cross, b.left, cross, Guide.Kind.Spacing)
        else Guide(cross, a.bottom, cross, b.top, Guide.Kind.Spacing)
    }

    private fun snapAxis(m: Rect, siblings: List<Rect>, container: Rect, threshold: Float, axis: Axis): AxisResult {
        // 1) Alignment: any of the moving lo/mid/hi lines onto any target line.
        val targets = buildList {
            add(container.lo(axis)); add(container.mid(axis)); add(container.hi(axis))
            siblings.forEach { add(it.lo(axis)); add(it.mid(axis)); add(it.hi(axis)) }
        }
        var bestAlign: Float? = null
        for (p in listOf(m.lo(axis), m.mid(axis), m.hi(axis))) for (t in targets) {
            val d = t - p
            if (abs(d) <= threshold && (bestAlign == null || abs(d) < abs(bestAlign))) bestAlign = d
        }

        // 2) Equal spacing among siblings that share the moving rect's row (or column).
        val row = siblings.filter { it.crossOverlaps(m, axis) }
        val before = row.filter { it.hi(axis) <= m.lo(axis) + threshold }.maxByOrNull { it.hi(axis) }
        val after = row.filter { it.lo(axis) >= m.hi(axis) - threshold }.minByOrNull { it.lo(axis) }
        val sorted = siblings.sortedBy { it.lo(axis) }
        val gaps = mutableListOf<Pair<Float, Pair<Rect, Rect>>>()
        for (i in sorted.indices) for (j in i + 1 until sorted.size) {
            val a = sorted[i]
            val b = sorted[j]
            if (!a.crossOverlaps(b, axis)) continue
            val g = b.lo(axis) - a.hi(axis)
            if (g > 0f) gaps += g to (a to b)
        }
        var bestDelta = Float.MAX_VALUE
        var bestSpacing: Spacing? = null
        fun consider(d: Float, s: Spacing) {
            if (abs(d) <= threshold && abs(d) < abs(bestDelta)) {
                bestDelta = d; bestSpacing = s
            }
        }
        if (before != null && after != null) {
            val g = (after.lo(axis) - before.hi(axis) - m.size(axis)) / 2f
            if (g > 0f) consider(before.hi(axis) + g - m.lo(axis), Spacing(before, after, null))
        }
        for ((g, ref) in gaps) {
            // The gap between the two neighbors themselves is not a useful reference.
            if (ref.first == before && ref.second == after) continue
            before?.let { consider(it.hi(axis) + g - m.lo(axis), Spacing(it, null, ref)) }
            after?.let { consider(it.lo(axis) - g - m.hi(axis), Spacing(null, it, ref)) }
        }

        val align = bestAlign
        val spacing = bestSpacing
        return when {
            align != null && (spacing == null || abs(align) <= abs(bestDelta)) -> AxisResult(axis, align, null)
            spacing != null -> AxisResult(axis, bestDelta, spacing)
            else -> AxisResult(axis, 0f, null)
        }
    }
}

internal enum class Axis { X, Y }

private fun Rect.lo(a: Axis) = if (a == Axis.X) left else top
private fun Rect.hi(a: Axis) = if (a == Axis.X) right else bottom
private fun Rect.mid(a: Axis) = if (a == Axis.X) centerX else centerY
private fun Rect.size(a: Axis) = if (a == Axis.X) width else height
private fun Rect.crossLo(a: Axis) = if (a == Axis.X) top else left
private fun Rect.crossHi(a: Axis) = if (a == Axis.X) bottom else right
private fun Rect.crossMid(a: Axis) = if (a == Axis.X) centerY else centerX
private fun Rect.crossOverlaps(o: Rect, a: Axis) =
    Transforms.overlap(crossLo(a), crossHi(a), o.crossLo(a), o.crossHi(a)) > 0f
