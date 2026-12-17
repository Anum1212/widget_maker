package dev.widgetmaker.model

import dev.widgetmaker.model.geometry.Frame
import kotlin.math.abs

/**
 * Widget sizes in launcher cells, 1×1 up to [MAX]×[MAX]. One cell is [CELL] design units, so a 4×2
 * widget is a 320×160 canvas.
 */
object WidgetSize {
    const val CELL = 80f
    const val MAX = 6

    /** An empty design of [columns]×[rows] cells. */
    fun blank(columns: Int, rows: Int): WidgetProject {
        val c = columns.coerceIn(1, MAX)
        val r = rows.coerceIn(1, MAX)
        return WidgetProject(id = newId(), name = "Blank widget", width = c * CELL, height = r * CELL, gridColumns = c, gridRows = r)
    }

    /** The same design at a new size in cells. See [reshape]. */
    fun resize(project: WidgetProject, columns: Int, rows: Int): WidgetProject {
        val c = columns.coerceIn(1, MAX)
        val r = rows.coerceIn(1, MAX)
        return reshape(project, c * CELL, r * CELL).copy(gridColumns = c, gridRows = r)
    }

    /**
     * The same design spread out (or drawn in) to the shape of an area [ratio] wide per unit of height.
     * The longer side grows, the other stays, so nothing gets smaller.
     */
    fun stretchTo(project: WidgetProject, ratio: Float): WidgetProject {
        val now = project.width / project.height
        // A 3D tile keeps its shape; stretching would flatten the card.
        if (project.depth != null || ratio <= 0f || abs(ratio - now) < 0.02f) return project
        return if (ratio > now) reshape(project, project.height * ratio, project.height)
        else reshape(project, project.width, project.width / ratio)
    }

    /**
     * The same design on a [w1]×[h1] canvas. A layer that spans the whole width or height, like a
     * background card, stretches and keeps its margins. Everything else keeps its size and moves in
     * pieces: a layer inside another moves with it, and touching layers move together while they stay a small piece (a clock's face, ticks and hands stay one clock).
     * A piece near an edge stays that far from it; others keep their place proportionally.
     */
    fun reshape(project: WidgetProject, w1: Float, h1: Float): WidgetProject {
        val w0 = project.width
        val h0 = project.height
        if (abs(w0 - w1) < 0.01f && abs(h0 - h1) < 0.01f) return project
        val layers = project.layers
        val spansX = layers.map { spans(it.frame.x, it.frame.width, w0) }
        val spansY = layers.map { spans(it.frame.y, it.frame.height, h0) }
        // Overlapping layers that don't span the canvas form one piece.
        val piece = IntArray(layers.size) { it }
        fun root(i: Int): Int { var r = i; while (piece[r] != r) r = piece[r]; return r }
        val free = layers.indices.filter { !spansX[it] && !spansY[it] }
        val box = HashMap<Int, FloatArray>()
        for (i in free) layers[i].frame.bounds().let { box[i] = floatArrayOf(it.left, it.top, it.right, it.bottom) }
        // Layers repeated at the same size (a week of day circles) are a list meant to spread out.
        fun sizeKey(f: Frame) = Math.round(f.width * 2) to Math.round(f.height * 2)
        val repeated = free.groupBy { sizeKey(layers[it].frame) }.filterValues { it.size > 1 }.values.flatten().toSet()
        val pairs = free.flatMap { a -> free.filter { it > a }.map { b -> a to b } }.mapNotNull { (a, b) ->
            val fa = layers[a].frame; val fb = layers[b].frame
            val areaA = fa.width * fa.height; val areaB = fb.width * fb.height
            // Tilted layers that cross each other (a word between two slanted lines) are one picture.
            val tilted = fa.rotation % 360f != 0f && fb.rotation % 360f != 0f && fa.bounds().let { p -> fb.bounds().let { q -> p.left < q.right && q.left < p.right && p.top < q.bottom && q.top < p.bottom } }
            val nested = tilted || overlap(fa, fb) >= 0.8f
            val joined = !nested && a !in repeated && b !in repeated && neighbours(fa, fb)
            if (nested || joined) Triple(a, b, if (nested) 0f else maxOf(areaA, areaB) / minOf(areaA, areaB).coerceAtLeast(0.01f)) else null
        }.sortedBy { it.third } // nested first, then the most alike neighbours
        for ((a, b, likeness) in pairs) {
            val ra = root(a); val rb = root(b)
            if (ra == rb) continue
            val p = box.getValue(ra); val q = box.getValue(rb)
            val u = floatArrayOf(minOf(p[0], q[0]), minOf(p[1], q[1]), maxOf(p[2], q[2]), maxOf(p[3], q[3]))
            // Nested layers always move together; neighbours do while the piece stays small.
            if (likeness == 0f || (u[2] - u[0] <= 0.7f * w0 && u[3] - u[1] <= 0.7f * h0)) { piece[ra] = rb; box[rb] = u }
        }
        // New start and length of every layer, one axis at a time.
        val nx = FloatArray(layers.size); val nw = FloatArray(layers.size)
        val ny = FloatArray(layers.size); val nh = FloatArray(layers.size)
        val pieces = free.groupBy(::root)
        fun axis(horizontal: Boolean, outS: FloatArray, outL: FloatArray) {
            val from = if (horizontal) w0 else h0
            val to = if (horizontal) w1 else h1
            fun s(i: Int) = layers[i].frame.let { if (horizontal) it.x else it.y }
            fun len(i: Int) = layers[i].frame.let { if (horizontal) it.width else it.height }
            // Panels grow over the room between the content's outer edges.
            val lead = (free.minOfOrNull { s(it) } ?: 0f).coerceAtLeast(0f)
            val trail = (free.minOfOrNull { from - s(it) - len(it) } ?: 0f).coerceAtLeast(0f)
            val k = if (from - lead - trail > 1f) (to - lead - trail) / (from - lead - trail) else to / from
            fun map(u: Float) = lead + (u - lead) * k
            for (i in layers.indices) if (i !in free) {
                outS[i] = s(i)
                outL[i] = if ((if (horizontal) spansX else spansY)[i]) (to - s(i) - (from - s(i) - len(i))).coerceAtLeast(4f) else len(i)
                if (!(if (horizontal) spansX else spansY)[i]) outS[i] = move(s(i), len(i), from, to)
            }
            for ((_, members) in pieces) {
                // A rectangle wide enough to hold other layers of this piece is a panel: it grows, they ride along.
                val panel = members.filter { p ->
                    val l = layers[p]
                    l is Layer.Shape && l.shape.let { it is ShapeSpec.Rectangle || it is ShapeSpec.Pill || it is ShapeSpec.Squircle } &&
                        len(p) >= 0.25f * from && members.any { it != p && overlap(layers[it].frame, l.frame) >= 0.8f }
                }.maxByOrNull { len(it) }
                if (panel == null) {
                    val st = members.minOf { s(it) }; val end = members.maxOf { s(it) + len(it) }
                    val d = move(st, end - st, from, to) - st
                    for (m in members) { outS[m] = s(m) + d; outL[m] = len(m) }
                    continue
                }
                val ps = s(panel); val pe = ps + len(panel)
                val qs = map(ps); val qe = map(pe)
                val riders = ArrayList<Int>()
                for (m in members) {
                    val l = layers[m]
                    if (m == panel || (l is Layer.Shape && l.shape !is ShapeSpec.Ellipse && l.frame.rotation % 360f == 0f && len(m) >= 0.8f * len(panel))) {
                        outS[m] = map(s(m)); outL[m] = map(s(m) + len(m)) - outS[m]
                    } else riders += m
                }
                // Layers on the panel that touch each other (a word between two lines) move as one.
                val bx = riders.associateWith { layers[it].frame.bounds() }
                val top = HashMap<Int, Int>(); riders.forEach { top[it] = it }
                fun up(i: Int): Int { var r = i; while (top[r] != r) r = top.getValue(r); return r }
                for (a in riders) for (b in riders) if (a < b) {
                    val p = bx.getValue(a); val q = bx.getValue(b)
                    if (p.left < q.right && q.left < p.right && p.top < q.bottom && q.top < p.bottom) top[up(a)] = up(b)
                }
                for ((_, group) in riders.groupBy(::up)) {
                    val lo = group.minOf { bx.getValue(it).let { r -> if (horizontal) r.left else r.top } }
                    val hi = group.maxOf { bx.getValue(it).let { r -> if (horizontal) r.right else r.bottom } }
                    val frac = ((lo + hi) / 2f - ps) / (pe - ps)
                    val d = when { frac < 1f / 3f -> qs - ps; frac > 2f / 3f -> qe - pe; else -> (qs + qe) / 2f - (ps + pe) / 2f }
                    for (m in group) { outS[m] = s(m) + d; outL[m] = len(m) }
                }
            }
        }
        axis(true, nx, nw)
        axis(false, ny, nh)
        val out = layers.mapIndexed { i, l ->
            val f = l.frame
            val x = nx[i]; val w = nw[i]; val y = ny[i]; val h = nh[i]
            val nf = f.copy(x = x, y = y, width = w, height = h)
            if (l is Layer.Shape && l.booleanOps.isNotEmpty()) {
                // Cutouts keep their shape and stay with the nearer edge of the stretched shape.
                val dw = w - f.width
                val dh = h - f.height
                l.copy(frame = nf, booleanOps = l.booleanOps.map { op ->
                    val o = op.frame
                    op.copy(frame = o.copy(
                        x = o.x + if (o.x + o.width / 2f > f.width / 2f) dw else 0f,
                        y = o.y + if (o.y + o.height / 2f > f.height / 2f) dh else 0f,
                    ))
                })
            } else l.resizedTo(nf)
        }
        return project.copy(width = w1, height = h1, layers = out)
    }

    /**
     * The design cropped to what it actually draws, plus a little room, so a design with empty
     * space around a small card grows with its widget instead of keeping the empty space.
     */
    fun trimmed(project: WidgetProject, room: Float = 6f): WidgetProject {
        // A tilted 3D design needs its margins: the card leans and lifted layers shift into them.
        if (project.depth != null) return project
        val shown = project.layers.filter { it.visible && it.opacity > 0f }
        if (shown.isEmpty()) return project
        var l = Float.MAX_VALUE; var t = Float.MAX_VALUE; var r = -Float.MAX_VALUE; var b = -Float.MAX_VALUE
        for (layer in shown) {
            val box = layer.frame.bounds()
            val shadow = (layer as? Layer.Shape)?.shadows.orEmpty().filter { !it.inside }
            val pad = maxOf(layer.blur * 2f, shadow.maxOfOrNull { it.blur + it.spread + maxOf(abs(it.dx), abs(it.dy)) } ?: 0f)
            l = minOf(l, box.left - pad); t = minOf(t, box.top - pad); r = maxOf(r, box.right + pad); b = maxOf(b, box.bottom + pad)
        }
        l = (l - room).coerceAtLeast(0f); t = (t - room).coerceAtLeast(0f)
        r = (r + room).coerceAtMost(project.width); b = (b + room).coerceAtMost(project.height)
        if (r - l < 8f || b - t < 8f) return project
        if (r - l >= project.width * 0.96f && b - t >= project.height * 0.96f) return project
        return project.copy(width = r - l, height = b - t, layers = project.layers.map { it.withBase(frame = it.frame.translated(-l, -t)) })
    }

    private fun spans(start: Float, length: Float, from: Float): Boolean {
        val margin = 0.12f * from
        return start <= margin && start + length >= from - margin && length >= from * 0.6f
    }

    /** Side by side in one row, or stacked in one column, with at most a small gap. */
    private fun neighbours(a: Frame, b: Frame): Boolean {
        val ox = minOf(a.x + a.width, b.x + b.width) - maxOf(a.x, b.x) // < 0: gap
        val oy = minOf(a.y + a.height, b.y + b.height) - maxOf(a.y, b.y)
        val row = oy >= 0.5f * minOf(a.height, b.height) && ox >= -6f
        val column = ox >= 0.5f * minOf(a.width, b.width) && oy in -6f..2f
        return row || column
    }

    /** How much of the smaller layer the two share: 1 when one sits inside the other, 0 when apart. */
    private fun overlap(a: Frame, b: Frame): Float {
        val w = minOf(a.x + a.width, b.x + b.width) - maxOf(a.x, b.x)
        val h = minOf(a.y + a.height, b.y + b.height) - maxOf(a.y, b.y)
        if (w <= 0f || h <= 0f) return 0f
        return w * h / minOf(a.width * a.height, b.width * b.height).coerceAtLeast(0.01f)
    }

    /** New start of a piece along one axis when the canvas goes from [from] to [to]. */
    private fun move(start: Float, length: Float, from: Float, to: Float): Float {
        val end = start + length
        val margin = 0.15f * from
        val s = when {
            start <= margin && end >= from - margin -> start + (to - from) / 2f // wide piece: keep centered
            start <= margin -> start // near the start edge: keep the gap
            end >= from - margin -> to - (from - start) // near the end edge: keep the gap
            // In between: spread evenly over the room between the edge margins.
            else -> margin + (start + length / 2f - margin) * (to - 2 * margin) / (from - 2 * margin) - length / 2f
        }
        val fit = if (length <= to) s.coerceIn(0f, to - length) else s
        return if (abs(fit - start) < 0.01f) start else fit
    }
}
