package dev.widgetmaker.render

import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import dev.widgetmaker.model.DataRef
import dev.widgetmaker.model.DataSnapshot
import dev.widgetmaker.model.Fill
import dev.widgetmaker.model.GlassShape
import dev.widgetmaker.model.Layer
import dev.widgetmaker.model.ProgressStyle
import dev.widgetmaker.model.SandLook
import dev.widgetmaker.model.TimerField
import dev.widgetmaker.model.TimerRun
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Draws [ProgressStyle.Hourglass]: sand in the top bulb drains one grain a second into the bottom
 * one. When a glass runs out and time is left, the hourglass turns over.
 *
 * Sand is either separate grains or a solid heap. A solid heap can stay level as the phone tilts:
 * [draw]'s `sway` is how far, in degrees, the level line turns on screen (clockwise is positive).
 */
internal class HourglassDrawer(private val cache: RenderCache) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val fade = Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN) }

    /** Where the grains sit for one glass size: the bottom bulb from the base up, the top bulb from the waist up. */
    private class Grains(val radius: Float, val bottom: FloatArray, val top: FloatArray)
    private val grainCache = object : LinkedHashMap<Long, Grains>(8, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Long, Grains>?) = size > 8
    }

    /** One glass's size. Points are relative to the waist; y grows downward. */
    private class Geo(val shape: GlassShape, val gw: Float, val nw: Float, val bulb: Float) {
        /** Half-width at [t] (0 at the waist, 1 at the rim). */
        fun half(t: Float): Float = halfWidth(shape, t, gw, nw)
    }

    fun draw(canvas: Canvas, layer: Layer.Progress, s: ProgressStyle.Hourglass, data: DataSnapshot, sway: Float = 0f) {
        val w = layer.frame.width
        val h = layer.frame.height
        val reflH = h * s.reflect.coerceIn(0f, 0.6f)
        val gh = h - reflH
        val tilt = if (s.sway && s.sand != SandLook.Grains) sway.coerceIn(-50f, 50f) else 0f
        drawGlass(canvas, layer, s, data, w, gh, tilt)
        if (reflH < 1f) return
        // The reflection: the glass mirrored under itself, fading out downward.
        val save = canvas.saveLayer(0f, gh, w, h, null)
        canvas.save()
        canvas.translate(0f, 2f * gh)
        canvas.scale(1f, -1f)
        drawGlass(canvas, layer, s, data, w, gh, -tilt)
        canvas.restore()
        fade.shader = LinearGradient(0f, gh, 0f, h, 0x73000000, 0x00000000, Shader.TileMode.CLAMP)
        canvas.drawRect(0f, gh, w, h, fade)
        canvas.restoreToCount(save)
    }

    private fun drawGlass(canvas: Canvas, layer: Layer.Progress, s: ProgressStyle.Hourglass, data: DataSnapshot, w: Float, h: Float, tilt: Float) {
        fun num(f: TimerField) = data.resolve(DataRef.Timer(f)).number
        val sand = (num(TimerField.Sand) ?: TimerRun.GLASS_SEC.toDouble()).toInt()
        val fallen = (num(TimerField.Fallen) ?: 0.0).toInt()
        val flip = (num(TimerField.Flip) ?: 1.0).toFloat()
        val running = data.resolve(DataRef.Timer(TimerField.Running)).bool == true

        val cap = if (s.stand != null) h * 0.065f else 0f
        val rimPlate = if (s.shape == GlassShape.Cone) h * 0.025f else 0f
        val glassTop = cap + rimPlate + h * 0.01f
        val glassBottom = h - cap - rimPlate - h * 0.01f
        val mid = (glassTop + glassBottom) / 2f
        val bulb = (glassBottom - glassTop) / 2f
        val gw = w * (if (s.stand != null) 0.74f else 0.9f)
        val nw = (gw * s.neck).coerceAtLeast(2f)
        val cx = w / 2f
        val geo = Geo(s.shape, gw, nw, bulb)

        canvas.save()
        if (flip < 1f) {
            // Turning over: the glass that just ran out (all its sand below) swings round, ending upside down.
            val e = flip * flip * (3f - 2f * flip)
            canvas.rotate(180f * e, cx, h / 2f)
        }
        val topSand = if (flip < 1f) 0 else sand - fallen
        val bottomSand = if (flip < 1f) TimerRun.GLASS_SEC else fallen
        val pouring = running && flip >= 1f && topSand > 0

        // Stand behind the glass: posts first, caps drawn after.
        s.stand?.let { st ->
            cache.fill(paint, st, w, h)
            val post = (w * 0.035f).coerceAtLeast(1.5f)
            canvas.drawRoundRect(RectF(w * 0.06f, cap * 0.5f, w * 0.06f + post, h - cap * 0.5f), post / 2f, post / 2f, paint)
            canvas.drawRoundRect(RectF(w * 0.94f - post, cap * 0.5f, w * 0.94f, h - cap * 0.5f), post / 2f, post / 2f, paint)
        }

        val glass = glassPath(geo, cx, mid)
        layer.track?.let { cache.fill(paint, it, w, h); canvas.drawPath(glass, paint) }

        if (s.sand == SandLook.Grains) drawGrains(canvas, layer, geo, cx, mid, w, h, topSand, bottomSand, fallen, pouring)
        else drawHeaps(canvas, layer, s, geo, cx, mid, topSand, bottomSand, fallen, pouring, tilt)

        // Glass outline and a highlight down each bulb.
        stroke.shader = null
        stroke.color = s.outline.value
        stroke.strokeWidth = (w * 0.012f).coerceAtLeast(0.8f)
        canvas.drawPath(glass, stroke)
        stroke.color = (s.outline.value and 0x00FFFFFF) or ((((s.outline.value ushr 24) * 0.8f).toInt()) shl 24)
        stroke.strokeWidth = (w * 0.02f).coerceAtLeast(1f)
        stroke.strokeCap = Paint.Cap.ROUND
        canvas.drawPath(highlight(geo, cx, mid, top = true), stroke)
        canvas.drawPath(highlight(geo, cx, mid, top = false), stroke)

        if (rimPlate > 0f) {
            // Cones sit between two thin glass plates.
            cache.fill(paint, layer.track ?: Fill.Solid(s.outline), w, h)
            val pw = gw * 1.06f
            val rr = rimPlate * 0.4f
            for (y in floatArrayOf(glassTop - rimPlate - h * 0.004f, glassBottom + h * 0.004f)) {
                val box = RectF(cx - pw / 2f, y, cx + pw / 2f, y + rimPlate)
                canvas.drawRoundRect(box, rr, rr, paint)
                canvas.drawRoundRect(box, rr, rr, stroke.apply { strokeWidth = (w * 0.01f).coerceAtLeast(0.8f); color = s.outline.value })
            }
        }

        s.stand?.let { st ->
            cache.fill(paint, st, w, h)
            val rr = cap * 0.35f
            canvas.drawRoundRect(RectF(0f, 0f, w, cap), rr, rr, paint)
            canvas.drawRoundRect(RectF(0f, h - cap, w, h), rr, rr, paint)
        }
        canvas.restore()
    }

    private fun drawGrains(canvas: Canvas, layer: Layer.Progress, geo: Geo, cx: Float, mid: Float, w: Float, h: Float, topSand: Int, bottomSand: Int, fallen: Int, pouring: Boolean) {
        val grains = grainsFor(geo)
        cache.fill(paint, layer.fill, w, h)
        val r = grains.radius
        val shade = paint.alpha
        fun dot(x: Float, y: Float, i: Int) {
            // A few grains a little darker, so the sand has texture.
            paint.alpha = if (i % 5 == 0) (shade * 0.72f).toInt() else shade
            canvas.drawCircle(cx + x, y, r, paint)
        }
        for (i in 0 until bottomSand.coerceAtMost(grains.bottom.size / 2)) dot(grains.bottom[i * 2], mid + grains.bottom[i * 2 + 1], i)
        for (i in 0 until topSand.coerceAtMost(grains.top.size / 2)) dot(grains.top[i * 2], mid - grains.top[i * 2 + 1], i)
        // The falling stream, while there is sand to fall.
        if (pouring) {
            val pileTop = if (fallen > 0) mid + grains.bottom[(fallen.coerceAtMost(grains.bottom.size / 2) - 1) * 2 + 1] else mid + geo.bulb * 0.95f
            var y = mid + r
            var i = 0
            while (y < pileTop - r) { dot(0f, y, i++ * 5 + 1); y += r * 3.2f }
        }
        paint.alpha = shade
    }

    /** Solid (or glowing) heaps whose top stays level with the ground, [tilt] degrees on screen. */
    private fun drawHeaps(canvas: Canvas, layer: Layer.Progress, s: ProgressStyle.Hourglass, geo: Geo, cx: Float, mid: Float, topSand: Int, bottomSand: Int, fallen: Int, pouring: Boolean, tilt: Float) {
        val a = Math.toRadians(tilt.toDouble())
        // "Down" on screen, and along the level line.
        val dx = -sin(a).toFloat()
        val dy = cos(a).toFloat()
        val topPoly = bulbPolygon(geo, top = true)
        val bottomPoly = bulbPolygon(geo, top = false)
        // A full glass fills most, not all, of a bulb.
        val capacity = minOf(area(topPoly), area(bottomPoly)) * 0.78f
        val per = capacity / TimerRun.GLASS_SEC

        val glow = s.sand == SandLook.Glow
        val tint = firstColor(layer.fill)
        val bottomLevel = levelFor(bottomPoly, dx, dy, per * bottomSand)
        val topLevel = levelFor(topPoly, dx, dy, per * topSand)

        fun heap(poly: FloatArray, level: Float, top: Boolean, count: Int) {
            if (count <= 0 || level.isNaN()) return
            val clipped = clip(poly, dx, dy, level)
            if (clipped.size < 6) return
            var path = toPath(clipped, cx, mid)
            // The top heap dips where it drains; the bottom one peaks where the stream lands.
            val px = cx + dx * level
            val py = mid + dy * level
            val ex = dy
            val ey = -dx
            if (top && fallen > 0 && count > 40 && abs(tilt) < 8f) {
                val depth = minOf(geo.bulb * 0.1f, abs(level) * 0.22f)
                val half = geo.gw * 0.2f
                val v = Path().apply {
                    moveTo(px + dx * depth, py + dy * depth)
                    lineTo(px + ex * half - dx * 2f, py + ey * half - dy * 2f)
                    lineTo(px - ex * half - dx * 2f, py - ey * half - dy * 2f)
                    close()
                }
                path.op(v, Path.Op.DIFFERENCE)
            }
            if (!top && count > 2) {
                val peak = minOf(geo.bulb * 0.1f, (count.toFloat() / TimerRun.GLASS_SEC) * geo.bulb * 0.3f + geo.bulb * 0.03f)
                val half = geo.gw * 0.28f
                val m = Path().apply {
                    moveTo(px - dx * peak, py - dy * peak)
                    lineTo(px + ex * half + dx * 2f, py + ey * half + dy * 2f)
                    lineTo(px - ex * half + dx * 2f, py - ey * half + dy * 2f)
                    close()
                }
                val inside = toPath(poly, cx, mid)
                m.op(inside, Path.Op.INTERSECT)
                path.op(m, Path.Op.UNION)
            }
            // Each heap shades from its own top to its bottom.
            val b = RectF().also { path.computeBounds(it, true) }
            canvas.save()
            canvas.translate(b.left, b.top)
            path.offset(-b.left, -b.top)
            cache.fill(paint, layer.fill, b.width().coerceAtLeast(1f), b.height().coerceAtLeast(1f))
            if (glow) paint.setShadowLayer(geo.gw * 0.14f, 0f, 0f, (tint and 0x00FFFFFF) or (0xCC shl 24))
            canvas.drawPath(path, paint)
            paint.clearShadowLayer()
            if (glow) sparkle(canvas, path, b.width(), b.height(), geo.gw)
            canvas.restore()
        }
        heap(bottomPoly, bottomLevel, top = false, count = bottomSand)
        heap(topPoly, topLevel, top = true, count = topSand)

        if (!pouring) return
        // The stream falls straight down from the waist to the heap (or the bottom of the glass).
        val end = if (bottomSand > 0 && !bottomLevel.isNaN()) bottomLevel else maxDot(bottomPoly, dx, dy) * 0.97f
        // A steep tilt sends the stream into the side of the glass: it stops there.
        val len = minOf(end, exit(bottomPoly, dx, dy)).coerceAtLeast(0f)
        paint.shader = null; paint.color = tint
        if (glow) paint.setShadowLayer(geo.gw * 0.06f, 0f, 0f, tint)
        if (s.drops) {
            // Separate drops, moving down a step each second.
            val r = (geo.nw * 0.55f).coerceAtLeast(1.2f)
            val gap = r * 5f
            var d = r * 1.6f + (fallen % 2) * gap / 2f
            while (d < len - r) {
                canvas.drawCircle(cx + dx * d, mid + dy * d, r, paint)
                d += gap
            }
        } else {
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = (geo.nw * 0.3f).coerceAtLeast(0.8f)
            paint.strokeCap = Paint.Cap.ROUND
            canvas.drawLine(cx, mid, cx + dx * len, mid + dy * len, paint)
            paint.style = Paint.Style.FILL
        }
        paint.clearShadowLayer()
        if (glow && bottomSand > 0) {
            // A bright spark where the stream lands.
            val x = cx + dx * len
            val y = mid + dy * len
            val r = geo.gw * 0.16f
            paint.shader = RadialGradient(x, y, r, intArrayOf(0xFFFFFFFF.toInt(), (tint and 0x00FFFFFF) or (0x99 shl 24), 0), floatArrayOf(0f, 0.35f, 1f), Shader.TileMode.CLAMP)
            canvas.drawCircle(x, y, r, paint)
            paint.shader = null
        }
    }

    /** Tiny bright specks inside a glowing heap. */
    private fun sparkle(canvas: Canvas, path: Path, w: Float, h: Float, gw: Float) {
        canvas.save()
        canvas.clipPath(path)
        paint.shader = null
        val r = (gw * 0.012f).coerceAtLeast(0.5f)
        val n = ((w * h) / (r * r * 40f)).toInt().coerceIn(0, 400)
        var seed = 12345
        fun next(): Float { seed = seed * 1103515245 + 12345; return ((seed ushr 8) and 0xFFFF) / 65535f }
        for (i in 0 until n) {
            paint.color = 0xFFFFFFFF.toInt()
            paint.alpha = (60 + next() * 195).toInt()
            canvas.drawCircle(next() * w, next() * h, r * (0.6f + next()), paint)
        }
        canvas.restore()
    }

    private fun firstColor(fill: Fill): Int = when (fill) {
        is Fill.Solid -> fill.color.value
        is Fill.Linear -> fill.stops.firstOrNull()?.color?.value ?: 0xFFFFFFFF.toInt()
        is Fill.Radial -> fill.stops.firstOrNull()?.color?.value ?: 0xFFFFFFFF.toInt()
        else -> 0xFFFFFFFF.toInt()
    }

    private fun highlight(geo: Geo, cx: Float, mid: Float, top: Boolean): Path {
        val p = Path()
        // Down the left of the top bulb, the right of the bottom one, following the glass.
        val side = if (top) -1f else 1f
        val n = 10
        for (i in 0..n) {
            val t = 0.45f + 0.33f * i / n
            val x = cx + side * geo.half(t) * 0.78f
            val y = mid + (if (top) -t else t) * geo.bulb
            if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
        }
        return p
    }

    private fun glassPath(geo: Geo, cx: Float, mid: Float): Path {
        val p = Path()
        val n = 48
        // Right side, top rim down to the bottom rim, then back up the left side.
        for (i in 0..n * 2) {
            val t = abs(n - i) / n.toFloat()
            val y = mid + (i - n) / n.toFloat() * geo.bulb
            val x = cx + geo.half(t)
            if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
        }
        for (i in n * 2 downTo 0) {
            val t = abs(n - i) / n.toFloat()
            p.lineTo(cx - geo.half(t), mid + (i - n) / n.toFloat() * geo.bulb)
        }
        p.close()
        return p
    }

    /** One bulb as (x, y) pairs around its edge, relative to the waist. */
    private fun bulbPolygon(geo: Geo, top: Boolean): FloatArray {
        val n = 40
        val out = FloatArray((n + 1) * 4)
        val sign = if (top) -1f else 1f
        for (i in 0..n) {
            val t = i / n.toFloat()
            out[i * 2] = geo.half(t)
            out[i * 2 + 1] = sign * t * geo.bulb
        }
        for (i in 0..n) {
            val t = (n - i) / n.toFloat()
            out[(n + 1) * 2 + i * 2] = -geo.half(t)
            out[(n + 1) * 2 + i * 2 + 1] = sign * t * geo.bulb
        }
        return out
    }

    private fun area(poly: FloatArray): Float {
        var a = 0f
        val n = poly.size / 2
        for (i in 0 until n) {
            val j = (i + 1) % n
            a += poly[i * 2] * poly[j * 2 + 1] - poly[j * 2] * poly[i * 2 + 1]
        }
        return abs(a) / 2f
    }

    /** How far a ray from the waist along ([dx], [dy]) goes before it leaves [poly]. */
    private fun exit(poly: FloatArray, dx: Float, dy: Float): Float {
        var best = Float.MAX_VALUE
        val n = poly.size / 2
        for (i in 0 until n) {
            val j = (i + 1) % n
            val ax = poly[i * 2]; val ay = poly[i * 2 + 1]
            val ex = poly[j * 2] - ax; val ey = poly[j * 2 + 1] - ay
            val den = dx * ey - dy * ex
            if (abs(den) < 1e-6f) continue
            val s = (ax * ey - ay * ex) / den
            val u = (ax * dy - ay * dx) / den
            // Past the waist edge itself, and on this edge.
            if (s > 1f && u in 0f..1f) best = minOf(best, s)
        }
        return best
    }

    private fun maxDot(poly: FloatArray, dx: Float, dy: Float): Float {
        var m = -Float.MAX_VALUE
        for (i in 0 until poly.size / 2) m = maxOf(m, poly[i * 2] * dx + poly[i * 2 + 1] * dy)
        return m
    }

    /** The part of [poly] at or below the level line: where `p·down >= level`. */
    private fun clip(poly: FloatArray, dx: Float, dy: Float, level: Float): FloatArray {
        val out = ArrayList<Float>(poly.size + 8)
        val n = poly.size / 2
        for (i in 0 until n) {
            val j = (i + 1) % n
            val ax = poly[i * 2]; val ay = poly[i * 2 + 1]
            val bx = poly[j * 2]; val by = poly[j * 2 + 1]
            val da = ax * dx + ay * dy - level
            val db = bx * dx + by * dy - level
            if (da >= 0f) { out += ax; out += ay }
            if ((da >= 0f) != (db >= 0f)) {
                val k = da / (da - db)
                out += ax + (bx - ax) * k
                out += ay + (by - ay) * k
            }
        }
        return out.toFloatArray()
    }

    /** The level line that leaves [want] area of [poly] below it; NaN for none. */
    private fun levelFor(poly: FloatArray, dx: Float, dy: Float, want: Float): Float {
        if (want <= 0f) return Float.NaN
        var lo = Float.MAX_VALUE
        var hi = -Float.MAX_VALUE
        for (i in 0 until poly.size / 2) {
            val d = poly[i * 2] * dx + poly[i * 2 + 1] * dy
            lo = minOf(lo, d); hi = maxOf(hi, d)
        }
        // More area lies below a lower (smaller) level.
        repeat(24) {
            val m = (lo + hi) / 2f
            if (area(clip(poly, dx, dy, m)) > want) lo = m else hi = m
        }
        return (lo + hi) / 2f
    }

    private fun toPath(poly: FloatArray, cx: Float, mid: Float): Path {
        val p = Path()
        for (i in 0 until poly.size / 2) {
            val x = cx + poly[i * 2]
            val y = mid + poly[i * 2 + 1]
            if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
        }
        p.close()
        return p
    }

    private fun grainsFor(geo: Geo): Grains {
        val key = (geo.gw.toBits().toLong() shl 32) xor (geo.nw.toBits().toLong() * 31 + geo.bulb.toBits().toLong()) xor (geo.shape.ordinal.toLong() shl 60)
        grainCache[key]?.let { return it }
        val want = TimerRun.GLASS_SEC
        // Start from the bulb's area, then shrink the grains until a glassful fits in 88% of it.
        var area = 0f
        val steps = 60
        for (i in 0 until steps) area += geo.half((i + 0.5f) / steps) * 2f * geo.bulb / steps
        var d = sqrt(area * 0.78f / want)
        var bottom = FloatArray(0)
        var top = FloatArray(0)
        repeat(40) {
            bottom = place(d, geo, fromRim = true, want)
            top = place(d, geo, fromRim = false, want)
            if (bottom.size / 2 >= want && top.size / 2 >= want) return Grains(d * 0.46f, bottom, top).also { grainCache[key] = it }
            d *= 0.96f
        }
        return Grains(d * 0.46f, bottom, top).also { grainCache[key] = it }
    }

    /**
     * Rows of grains, as (x from center, distance from the waist) pairs. The bottom bulb fills from its
     * base up; the top bulb from just above the waist up, so its sand sinks toward the waist as it drains.
     */
    private fun place(d: Float, geo: Geo, fromRim: Boolean, want: Int): FloatArray {
        val bulb = geo.bulb
        val out = ArrayList<Float>(want * 2)
        val rowH = d * 0.87f
        val lo = 0.12f * bulb
        val hi = 0.97f * bulb - d / 2f
        var row = 0
        var dist = if (fromRim) hi else lo + d / 2f
        while (out.size / 2 < want && dist >= lo && dist <= hi + 0.01f) {
            val half = geo.half(dist / bulb) - d * 0.55f
            val count = floor(half * 2f / d).toInt()
            if (count > 0) {
                val shift = if (row % 2 == 1) d / 2f else 0f
                val start = -(count - 1) * d / 2f + (if (count > 1) shift * 0.5f else 0f)
                // Fill each row from the middle out, so a part-filled row heaps in the center.
                val order = (0 until count).sortedBy { abs(it - (count - 1) / 2f) }
                for (k in order) {
                    if (out.size / 2 >= want) break
                    out += start + k * d
                    out += dist
                }
            }
            row++
            dist += if (fromRim) -rowH else rowH
        }
        return out.toFloatArray()
    }

    private companion object {
        /** Half-width of a [shape] glass [gw] wide with an [nw] waist, at [t] (0 at the waist, 1 at the rim). */
        fun halfWidth(shape: GlassShape, t: Float, gw: Float, nw: Float): Float = when (shape) {
            GlassShape.Classic -> {
                val k = sin((t / 0.72f).coerceAtMost(1f) * PI / 2).toFloat()
                // Rounds in a little at the rim.
                val rim = if (t > 0.9f) 1f - (t - 0.9f) * 0.9f else 1f
                (nw + (gw - nw) * k) / 2f * rim
            }
            GlassShape.Round -> {
                // A pinched waist opening into a round bulb, closed at the end.
                val widest = 0.58f
                if (t <= widest) (nw + (gw - nw) * sin(t / widest * PI / 2).toFloat().pow(1.4f)) / 2f
                else gw / 2f * sqrt((1f - ((t - widest) / (1f - widest)).pow(2)).coerceAtLeast(0f))
            }
            GlassShape.Cone -> (nw + (gw - nw) * t) / 2f
            GlassShape.Vase -> {
                // A long thin stem, then a wide bowl with a flat end and rounded corners.
                val stem = nw / 2f * (1f + 0.8f * t)
                val v = (t - 0.74f) / 0.26f
                val bowl = if (abs(v) < 1f) gw / 2f * (1f - abs(v).pow(4)).pow(0.25f) else 0f
                maxOf(stem, bowl)
            }
        }
    }
}
