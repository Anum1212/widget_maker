package dev.widgetmaker.render

import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import androidx.core.graphics.PathParser
import dev.widgetmaker.model.ArtIcon
import dev.widgetmaker.model.Geo
import dev.widgetmaker.model.IconStyle
import kotlin.math.max

/**
 * One piece ready to draw, on the 64×64 grid. [shape] is its filled outline; for pieces drawn as
 * lines (rain streaks, wind, rainbow bands) [line] is the center line and [width] its thickness,
 * so Line art can draw them as single strokes.
 */
internal class ArtShape(val shape: Path, val color: Int, val line: Path? = null, val width: Float = 0f, val roundCaps: Boolean = true) {
    val bounds = RectF().also { shape.computeBounds(it, true) }
}

internal object ArtGeometry {
    private val stroker = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeJoin = Paint.Join.ROUND }

    fun build(icon: ArtIcon): List<ArtShape> = icon.parts.map { part ->
        val (line, width, round) = centerLine(part.geo)
        ArtShape(path(part.geo), part.color.value, line, width, round)
    }

    /** A plain glyph from the 24-grid icon set as one piece on the 64 grid. */
    fun glyph(path24: Path, color: Int): List<ArtShape> {
        val p = Path(path24).apply { transform(Matrix().apply { setScale(64f / 24f, 64f / 24f) }) }
        return listOf(ArtShape(p, color))
    }

    /** The center line of a stroke-only piece (or a union of them). */
    private fun centerLine(g: Geo): Triple<Path?, Float, Boolean> = when (g) {
        is Geo.Line -> Triple(Path().apply { moveTo(g.x1, g.y1); lineTo(g.x2, g.y2) }, g.width, true)
        is Geo.Curve -> Triple(svg(g.d), g.width, true)
        is Geo.Arc -> Triple(Path().apply { addArc(RectF(g.cx - g.r, g.cy - g.r, g.cx + g.r, g.cy + g.r), g.start, g.sweep) }, g.width, false)
        is Geo.Union -> {
            val lines = g.parts.map(::centerLine)
            if (lines.all { it.first != null } && lines.map { it.second }.distinct().size == 1) {
                Triple(Path().apply { lines.forEach { addPath(it.first!!) } }, lines.first().second, lines.first().third)
            } else Triple(null, 0f, true)
        }
        else -> Triple(null, 0f, true)
    }

    private fun svg(d: String): Path = runCatching { PathParser.createPathFromPathData(d) }.getOrElse { Path() }

    private fun stroked(src: Path, width: Float, round: Boolean): Path {
        stroker.strokeWidth = width
        stroker.strokeCap = if (round) Paint.Cap.ROUND else Paint.Cap.BUTT
        return Path().also { @Suppress("DEPRECATION") stroker.getFillPath(src, it) }
    }

    fun path(g: Geo): Path = when (g) {
        is Geo.Circle -> Path().apply { addCircle(g.cx, g.cy, g.r, Path.Direction.CW) }
        is Geo.RRect -> Path().apply { addRoundRect(RectF(g.x, g.y, g.x + g.w, g.y + g.h), g.r, g.r, Path.Direction.CW) }
        is Geo.Svg -> svg(g.d).apply { transform(Matrix().apply { setScale(g.s, g.s); postTranslate(g.x, g.y) }) }
        is Geo.Star -> Path().apply {
            val n = g.points * 2
            for (i in 0 until n) {
                val r = if (i % 2 == 0) g.r else g.r * g.inner
                val t = Math.toRadians(i * 360.0 / n - 90.0)
                val x = g.cx + (r * kotlin.math.cos(t)).toFloat()
                val y = g.cy + (r * kotlin.math.sin(t)).toFloat()
                if (i == 0) moveTo(x, y) else lineTo(x, y)
            }
            close()
        }
        is Geo.Union -> g.parts.map(::path).reduce { a, b -> Path().apply { op(a, b, Path.Op.UNION) } }
        is Geo.Cut -> Path().apply { op(path(g.base), path(g.minus), Path.Op.DIFFERENCE) }
        is Geo.Clip -> Path().apply { op(path(g.base), path(g.mask), Path.Op.INTERSECT) }
        is Geo.Line -> stroked(Path().apply { moveTo(g.x1, g.y1); lineTo(g.x2, g.y2) }, g.width, true)
        is Geo.Curve -> stroked(svg(g.d), g.width, true)
        is Geo.Arc -> stroked(Path().apply { addArc(RectF(g.cx - g.r, g.cy - g.r, g.cx + g.r, g.cy + g.r), g.start, g.sweep) }, g.width, false)
    }
}

/** Draws illustration pieces (on the 64×64 grid, canvas already scaled) in one of the icon styles. */
internal class ArtPainter {
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeJoin = Paint.Join.ROUND; strokeCap = Paint.Cap.ROUND }
    private val shadow = Paint(Paint.ANTI_ALIAS_FLAG)
    private val clear = Paint(Paint.ANTI_ALIAS_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR) }
    private val moved = Path()
    private val m = Matrix()

    fun draw(c: Canvas, shapes: List<ArtShape>, style: IconStyle, ink: Int) {
        when (style) {
            IconStyle.Flat -> shapes.forEach { s -> solid(c, s.shape, s.color) }
            IconStyle.Line -> knockout(c) {
                shapes.forEach { s ->
                    c.drawPath(s.shape, clear)
                    if (s.line != null) line(c, s.line, ink, s.width.coerceAtMost(3.4f), s.roundCaps) else line(c, s.shape, ink, 2.6f, true)
                }
            }
            IconStyle.Duotone -> knockout(c) {
                shapes.forEach { s ->
                    c.drawPath(s.shape, clear)
                    if (s.line != null) solid(c, s.shape, ink)
                    else {
                        solid(c, s.shape, withAlpha(ink, 0.38f))
                        line(c, s.shape, ink, 2.4f, true)
                    }
                }
            }
            IconStyle.Clay -> shapes.forEach { s -> clay(c, s) }
            IconStyle.Paper -> shapes.forEachIndexed { i, s -> paper(c, s, i) }
            IconStyle.Neumorphic -> {
                val surface = if (luma(ink) > 0.93f || Color.alpha(ink) < 40) 0xFFE6EBF1.toInt() else ink or 0xFF000000.toInt()
                shapes.forEach { s -> neumorphic(c, s, surface) }
            }
            IconStyle.ThreeD -> shapes.forEach { s -> threeD(c, s) }
        }
    }

    private inline fun knockout(c: Canvas, body: () -> Unit) {
        val save = c.saveLayer(-8f, -8f, 72f, 72f, null)
        body()
        c.restoreToCount(save)
    }

    private fun solid(c: Canvas, p: Path, color: Int) {
        fill.shader = null; fill.maskFilter = null; fill.color = color
        c.drawPath(p, fill)
    }

    private fun line(c: Canvas, p: Path, color: Int, width: Float, round: Boolean) {
        stroke.shader = null; stroke.maskFilter = null; stroke.color = color; stroke.strokeWidth = width
        stroke.strokeCap = if (round) Paint.Cap.ROUND else Paint.Cap.BUTT
        c.drawPath(p, stroke)
    }

    private fun drop(c: Canvas, p: Path, dx: Float, dy: Float, blur: Float, color: Int) {
        m.setTranslate(dx, dy); p.transform(m, moved)
        shadow.color = color
        shadow.maskFilter = if (blur > 0f) BlurMaskFilter(blur, BlurMaskFilter.Blur.NORMAL) else null
        c.drawPath(moved, shadow)
    }

    /** Puffy and soft: a deep soft shadow, a gentle gradient, a light rim up-left and a shade down-right inside. */
    private fun clay(c: Canvas, s: ArtShape) {
        val b = s.bounds
        drop(c, s.shape, 0f, 2.6f, 3.2f, withAlpha(mix(s.color, Color.BLACK, 0.45f), 0.38f))
        fill.maskFilter = null; fill.color = Color.BLACK // opaque, so the gradient isn't faded by an earlier color
        fill.shader = LinearGradient(b.left, b.top, b.right * 0.3f + b.left * 0.7f, b.bottom, intArrayOf(mix(s.color, Color.WHITE, 0.4f), s.color, mix(s.color, Color.BLACK, 0.1f)), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
        c.drawPath(s.shape, fill)
        fill.shader = null
        val save = c.save()
        c.clipPath(s.shape)
        innerEdge(c, s.shape, 1.3f, 1.9f, Color.argb(150, 255, 255, 255), 1.6f)
        innerEdge(c, s.shape, -1.3f, -1.9f, withAlpha(mix(s.color, Color.BLACK, 0.35f), 0.4f), 2.2f)
        c.restoreToCount(save)
    }

    private fun innerEdge(c: Canvas, p: Path, dx: Float, dy: Float, color: Int, blur: Float) {
        m.setTranslate(dx, dy); p.transform(m, moved)
        stroke.shader = null; stroke.color = color; stroke.strokeWidth = 3.2f
        stroke.maskFilter = BlurMaskFilter(blur, BlurMaskFilter.Blur.NORMAL)
        c.drawPath(moved, stroke)
        stroke.maskFilter = null
    }

    /** Paper cards stacked up: each piece casts a soft ambient shadow and a sharper key shadow, higher pieces further. */
    private fun paper(c: Canvas, s: ArtShape, z: Int) {
        val lift = 1f + 0.35f * z.coerceAtMost(4)
        drop(c, s.shape, 0f, 0.6f * lift, 3f * lift, Color.argb(36, 0, 0, 0))
        drop(c, s.shape, 0.5f * lift, 1.6f * lift, 1.1f, Color.argb(70, 0, 0, 0))
        solid(c, s.shape, s.color)
        // A hairline of light on the cut edge.
        val save = c.save()
        c.clipPath(s.shape)
        innerEdge(c, s.shape, 0.6f, 0.9f, Color.argb(90, 255, 255, 255), 0.6f)
        c.restoreToCount(save)
    }

    /** Soft UI: the piece is raised out of the surface, lit from the top left, with only a hint of its color. */
    private fun neumorphic(c: Canvas, s: ArtShape, surface: Int) {
        val b = s.bounds
        drop(c, s.shape, -1.8f, -1.8f, 2.6f, Color.argb(235, 255, 255, 255))
        drop(c, s.shape, 1.8f, 1.8f, 2.6f, withAlpha(mix(surface, Color.BLACK, 0.28f), 0.7f))
        val base = mix(surface, s.color, 0.3f)
        fill.maskFilter = null; fill.color = Color.BLACK
        fill.shader = LinearGradient(b.left, b.top, b.right, b.bottom, mix(base, Color.WHITE, 0.25f), mix(base, Color.BLACK, 0.06f), Shader.TileMode.CLAMP)
        c.drawPath(s.shape, fill)
        fill.shader = null
    }

    /** Solid objects: a ground shadow, an extruded side and a rounded, lit face with a glint. */
    private fun threeD(c: Canvas, s: ArtShape) {
        val b = s.bounds
        drop(c, s.shape, 1.6f, 4f, 2.6f, Color.argb(60, 0, 0, 0))
        val side = mix(s.color, Color.BLACK, 0.3f)
        for (i in 6 downTo 1) {
            m.setTranslate(0.3f * i, 0.45f * i); s.shape.transform(m, moved)
            solid(c, moved, side)
        }
        val r = max(b.width(), b.height()) * 0.95f
        fill.maskFilter = null; fill.color = Color.BLACK
        fill.shader = RadialGradient(b.left + b.width() * 0.32f, b.top + b.height() * 0.28f, max(r, 1f), intArrayOf(mix(s.color, Color.WHITE, 0.55f), s.color, mix(s.color, Color.BLACK, 0.14f)), floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP)
        c.drawPath(s.shape, fill)
        fill.shader = null
        if (b.width() > 6f && b.height() > 6f) {
            val save = c.save()
            c.clipPath(s.shape)
            shadow.color = Color.argb(140, 255, 255, 255)
            shadow.maskFilter = BlurMaskFilter(1.6f, BlurMaskFilter.Blur.NORMAL)
            c.drawOval(RectF(b.left + b.width() * 0.16f, b.top + b.height() * 0.1f, b.left + b.width() * 0.46f, b.top + b.height() * 0.3f), shadow)
            c.restoreToCount(save)
        }
    }

    private fun withAlpha(c: Int, a: Float) = (c and 0x00FFFFFF) or ((Color.alpha(c) * a).toInt().coerceIn(0, 255) shl 24)
    private fun luma(c: Int) = (0.299f * Color.red(c) + 0.587f * Color.green(c) + 0.114f * Color.blue(c)) / 255f

    private fun mix(a: Int, b: Int, t: Float): Int = Color.argb(
        Color.alpha(a),
        (Color.red(a) + (Color.red(b) - Color.red(a)) * t).toInt(),
        (Color.green(a) + (Color.green(b) - Color.green(a)) * t).toInt(),
        (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t).toInt(),
    )
}
