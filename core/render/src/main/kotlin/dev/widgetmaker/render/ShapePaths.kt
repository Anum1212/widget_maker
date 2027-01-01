package dev.widgetmaker.render

import android.graphics.Matrix
import android.graphics.Path
import android.graphics.RectF
import dev.widgetmaker.model.BooleanOp
import dev.widgetmaker.model.Layer
import dev.widgetmaker.model.PathOp
import dev.widgetmaker.model.ShapeSpec
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin
import kotlin.random.Random

/** Turns parametric [ShapeSpec]s into Paths that fill a w×h box in local design units. */
object ShapePaths {

    /** The layer's final outline, with boolean ops applied. */
    fun forLayer(layer: Layer.Shape): Path {
        val base = build(layer.shape, layer.frame.width, layer.frame.height)
        for (op in layer.booleanOps) applyOp(base, op)
        return base
    }

    fun applyOp(target: Path, op: BooleanOp) {
        val other = build(op.shape, op.frame.width, op.frame.height)
        other.transform(op.frame.toParent().toMatrix())
        target.op(
            other,
            when (op.op) {
                PathOp.Merge -> Path.Op.UNION
                PathOp.Cutout -> Path.Op.DIFFERENCE
                PathOp.Intersect -> Path.Op.INTERSECT
                PathOp.Exclude -> Path.Op.XOR
            },
        )
    }

    fun build(spec: ShapeSpec, w: Float, h: Float): Path {
        val p = Path()
        if (w <= 0f || h <= 0f) return p
        when (spec) {
            is ShapeSpec.Rectangle -> {
                val c = spec.corners
                val maxR = min(w, h) / 2f
                val tl = c.topStart.coerceIn(0f, maxR)
                val tr = c.topEnd.coerceIn(0f, maxR)
                val br = c.bottomEnd.coerceIn(0f, maxR)
                val bl = c.bottomStart.coerceIn(0f, maxR)
                p.addRoundRect(RectF(0f, 0f, w, h), floatArrayOf(tl, tl, tr, tr, br, br, bl, bl), Path.Direction.CW)
            }
            ShapeSpec.Ellipse -> p.addOval(RectF(0f, 0f, w, h), Path.Direction.CW)
            ShapeSpec.Pill -> {
                val r = min(w, h) / 2f
                p.addRoundRect(RectF(0f, 0f, w, h), r, r, Path.Direction.CW)
            }
            is ShapeSpec.Squircle -> squircle(p, w, h, spec.exponent.coerceIn(2f, 12f))
            is ShapeSpec.Polygon -> {
                val n = spec.sides.coerceIn(3, 24)
                val pts = (0 until n).map { i ->
                    val a = -PI / 2 + 2 * PI * i / n
                    floatArrayOf(w / 2f + (w / 2f) * cos(a).toFloat(), h / 2f + (h / 2f) * sin(a).toFloat())
                }
                roundedPolygon(p, pts, spec.cornerRadius)
            }
            is ShapeSpec.Star -> {
                val n = spec.points.coerceIn(3, 24)
                val inner = spec.innerRatio.coerceIn(0.1f, 0.95f)
                val pts = (0 until n * 2).map { i ->
                    val a = -PI / 2 + PI * i / n
                    val r = if (i % 2 == 0) 1f else inner
                    floatArrayOf(w / 2f + (w / 2f) * r * cos(a).toFloat(), h / 2f + (h / 2f) * r * sin(a).toFloat())
                }
                roundedPolygon(p, pts, spec.cornerRadius)
            }
            is ShapeSpec.Arch -> arch(p, w, h, spec.bottomRadius)
            is ShapeSpec.Blob -> blob(p, w, h, spec)
            is ShapeSpec.Cookie -> cookie(p, w, h, spec)
            is ShapeSpec.Drawn -> runCatching { androidx.core.graphics.PathParser.createPathFromPathData(spec.path) }.getOrNull()?.let { drawn ->
                drawn.transform(Matrix().apply { setScale(w / spec.w.coerceAtLeast(0.01f), h / spec.h.coerceAtLeast(0.01f)) }, p)
            }
        }
        return p
    }

    private fun squircle(p: Path, w: Float, h: Float, n: Float) {
        val steps = 144
        val e = 2.0 / n
        for (i in 0..steps) {
            val t = 2 * PI * i / steps
            val c = cos(t)
            val s = sin(t)
            val x = w / 2.0 + (w / 2.0) * sign(c) * abs(c).pow(e)
            val y = h / 2.0 + (h / 2.0) * sign(s) * abs(s).pow(e)
            if (i == 0) p.moveTo(x.toFloat(), y.toFloat()) else p.lineTo(x.toFloat(), y.toFloat())
        }
        p.close()
    }

    /** Polygon with each corner replaced by a quadratic curve of roughly [radius]. */
    private fun roundedPolygon(p: Path, pts: List<FloatArray>, radius: Float) {
        if (radius <= 0f) {
            pts.forEachIndexed { i, v -> if (i == 0) p.moveTo(v[0], v[1]) else p.lineTo(v[0], v[1]) }
            p.close()
            return
        }
        val n = pts.size
        fun along(from: FloatArray, to: FloatArray, d: Float): FloatArray {
            val len = hypot(to[0] - from[0], to[1] - from[1])
            val t = if (len == 0f) 0f else min(0.5f, d / len)
            return floatArrayOf(from[0] + (to[0] - from[0]) * t, from[1] + (to[1] - from[1]) * t)
        }
        for (i in 0 until n) {
            val prev = pts[(i - 1 + n) % n]
            val cur = pts[i]
            val next = pts[(i + 1) % n]
            val a = along(cur, prev, radius)
            val b = along(cur, next, radius)
            if (i == 0) p.moveTo(a[0], a[1]) else p.lineTo(a[0], a[1])
            p.quadTo(cur[0], cur[1], b[0], b[1])
        }
        p.close()
    }

    private fun arch(p: Path, w: Float, h: Float, bottomRadius: Float) {
        val r = w / 2f
        val br = bottomRadius.coerceIn(0f, min(w / 2f, h / 2f))
        if (h <= r) { // too short for a full half circle: use a half ellipse
            p.moveTo(0f, h)
            p.arcTo(RectF(0f, 0f, w, h * 2f), 180f, 180f, false)
            p.close()
            return
        }
        p.moveTo(0f, r)
        p.arcTo(RectF(0f, 0f, w, w), 180f, 180f, false)
        p.lineTo(w, h - br)
        if (br > 0f) p.quadTo(w, h, w - br, h) else p.lineTo(w, h)
        p.lineTo(br, h)
        if (br > 0f) p.quadTo(0f, h, 0f, h - br) else p.lineTo(0f, h)
        p.close()
    }

    /** Circle whose radius rises and falls [bumps] times: a smooth scalloped "cookie". */
    private fun cookie(p: Path, w: Float, h: Float, spec: ShapeSpec.Cookie) {
        val n = spec.bumps.coerceIn(3, 24)
        val depth = spec.depth.coerceIn(0f, 0.3f)
        val steps = 240
        for (i in 0..steps) {
            val t = 2 * PI * i / steps
            // 1 at the bump tips, 1 - depth in the valleys; starts with a bump at the top.
            val r = 1f - depth * (1f - cos(n * (t + PI / 2)).toFloat()) / 2f
            val x = w / 2f + (w / 2f) * r * cos(t).toFloat()
            val y = h / 2f + (h / 2f) * r * sin(t).toFloat()
            if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
        }
        p.close()
    }

    /** Smooth closed curve through jittered points on an ellipse (Catmull-Rom → cubic Bézier). */
    private fun blob(p: Path, w: Float, h: Float, spec: ShapeSpec.Blob) {
        val n = spec.lobes.coerceIn(3, 16)
        val rnd = Random(spec.seed)
        val wob = spec.wobble.coerceIn(0f, 0.6f)
        val pts = (0 until n).map { i ->
            val a = 2 * PI * i / n + (rnd.nextFloat() - 0.5f) * (PI / n) * wob
            val r = 1f - wob + rnd.nextFloat() * wob
            floatArrayOf(w / 2f + (w / 2f) * r * cos(a).toFloat(), h / 2f + (h / 2f) * r * sin(a).toFloat())
        }
        p.moveTo(pts[0][0], pts[0][1])
        for (i in 0 until n) {
            val p0 = pts[(i - 1 + n) % n]
            val p1 = pts[i]
            val p2 = pts[(i + 1) % n]
            val p3 = pts[(i + 2) % n]
            p.cubicTo(
                p1[0] + (p2[0] - p0[0]) / 6f, p1[1] + (p2[1] - p0[1]) / 6f,
                p2[0] - (p3[0] - p1[0]) / 6f, p2[1] - (p3[1] - p1[1]) / 6f,
                p2[0], p2[1],
            )
        }
        p.close()
    }
}

fun dev.widgetmaker.model.geometry.Affine.toMatrix(): Matrix = Matrix().also { it.setValues(toMatrixValues()) }
