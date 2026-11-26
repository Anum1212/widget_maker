package dev.widgetmaker.render

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.SweepGradient
import android.util.LruCache
import dev.widgetmaker.model.ColorStop
import dev.widgetmaker.model.Fill
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

object FillShaders {

    /** Configures [paint] to paint [fill] over a w×h box. */
    fun applyTo(paint: Paint, fill: Fill, w: Float, h: Float) {
        when (fill) {
            is Fill.Solid -> {
                paint.shader = null
                paint.color = fill.color.value
            }
            else -> {
                paint.color = 0xFFFFFFFF.toInt()
                paint.shader = shader(fill, w, h)
            }
        }
    }

    internal fun shader(fill: Fill, w: Float, h: Float): Shader? = when (fill) {
        is Fill.Solid -> null
        is Fill.Linear -> {
            val rad = Math.toRadians(fill.angle.toDouble())
            val dx = cos(rad).toFloat()
            val dy = sin(rad).toFloat()
            // Half the bounds' extent along the gradient direction, so 0..1 spans the whole box.
            val half = (abs(w * dx) + abs(h * dy)) / 2f
            val (colors, pos) = stops(fill.stops)
            LinearGradient(w / 2f - dx * half, h / 2f - dy * half, w / 2f + dx * half, h / 2f + dy * half, colors, pos, Shader.TileMode.CLAMP)
        }
        is Fill.Radial -> {
            val (colors, pos) = stops(fill.stops)
            RadialGradient(fill.centerX * w, fill.centerY * h, max(1f, fill.radius * max(w, h)), colors, pos, Shader.TileMode.CLAMP)
        }
        is Fill.Sweep -> {
            val (colors, pos) = stops(fill.stops)
            SweepGradient(fill.centerX * w, fill.centerY * h, colors, pos).apply {
                setLocalMatrix(Matrix().apply { setRotate(fill.startAngle - 90f, fill.centerX * w, fill.centerY * h) })
            }
        }
        is Fill.Mesh -> meshShader(fill, w, h)
    }

    private fun stops(stops: List<ColorStop>): Pair<IntArray, FloatArray> {
        val s = when {
            stops.isEmpty() -> listOf(ColorStop(0f, dev.widgetmaker.model.Argb.White), ColorStop(1f, dev.widgetmaker.model.Argb.White))
            stops.size == 1 -> listOf(stops[0], stops[0].copy(position = 1f))
            else -> stops.sortedBy { it.position }
        }
        return IntArray(s.size) { s[it].color.value } to FloatArray(s.size) { s[it].position.coerceIn(0f, 1f) }
    }

    private val meshCache = LruCache<Fill.Mesh, Bitmap>(16)
    private const val MESH_RES = 48

    /**
     * Mesh gradient: the control grid is rendered once into a small bitmap with smoothstep
     * interpolation, then stretched by a filtered BitmapShader. It is cheap and has no banding.
     */
    private fun meshShader(fill: Fill.Mesh, w: Float, h: Float): Shader? {
        if (fill.columns < 1 || fill.rows < 1 || fill.colors.size < fill.columns * fill.rows) return null
        val bmp = meshCache.get(fill) ?: renderMesh(fill).also { meshCache.put(fill, it) }
        return BitmapShader(bmp, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
            setLocalMatrix(Matrix().apply { setScale(w / MESH_RES, h / MESH_RES) })
        }
    }

    private fun renderMesh(m: Fill.Mesh): Bitmap {
        val px = IntArray(MESH_RES * MESH_RES)
        fun c(col: Int, row: Int) = m.colors[row.coerceIn(0, m.rows - 1) * m.columns + col.coerceIn(0, m.columns - 1)].value
        fun smooth(t: Float) = t * t * (3 - 2 * t)
        for (y in 0 until MESH_RES) for (x in 0 until MESH_RES) {
            val gx = x / (MESH_RES - 1f) * (m.columns - 1)
            val gy = y / (MESH_RES - 1f) * (m.rows - 1)
            val cx = gx.toInt().coerceAtMost(max(0, m.columns - 2))
            val cy = gy.toInt().coerceAtMost(max(0, m.rows - 2))
            val tx = smooth((gx - cx).coerceIn(0f, 1f))
            val ty = smooth((gy - cy).coerceIn(0f, 1f))
            px[y * MESH_RES + x] = lerpColor(lerpColor(c(cx, cy), c(cx + 1, cy), tx), lerpColor(c(cx, cy + 1), c(cx + 1, cy + 1), tx), ty)
        }
        return Bitmap.createBitmap(px, MESH_RES, MESH_RES, Bitmap.Config.ARGB_8888)
    }

    private fun lerpColor(a: Int, b: Int, t: Float): Int {
        fun ch(shift: Int) = (((a ushr shift) and 0xFF) + ((((b ushr shift) and 0xFF) - ((a ushr shift) and 0xFF)) * t)).toInt() and 0xFF
        return (ch(24) shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
    }
}
