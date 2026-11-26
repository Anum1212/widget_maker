package dev.widgetmaker.render

import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import dev.widgetmaker.model.DataSnapshot
import dev.widgetmaker.model.Fill
import dev.widgetmaker.model.Layer
import dev.widgetmaker.model.StrokeAlign
import dev.widgetmaker.model.TextStyleSpec
import dev.widgetmaker.model.resolveText
import kotlin.math.abs
import kotlin.math.cos

/**
 * Draws text layers. Text is always measured at design size, never at device size, so line
 * breaks and auto-fit come out the same in the editor and on the home screen.
 */
internal class TextRenderer(private val assets: RenderAssets, private val cache: RenderCache = RenderCache()) {
    private val paint = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG)

    fun draw(canvas: Canvas, layer: Layer.Text, data: DataSnapshot) {
        val text = layer.resolveText(data)
        if (text.isEmpty()) return
        val st = layer.style
        val w = layer.frame.width
        val h = layer.frame.height
        configure(st)
        paint.textSize = if (st.autoFit && st.curve == 0f) cache.fitSize(listOf(text, st, w, h)) { fitSize(text, st, w, h) } else st.size
        if (st.curve != 0f) drawCurved(canvas, text, st, w, h) else drawStraight(canvas, text, st, w, h)
    }

    private fun configure(st: TextStyleSpec) {
        paint.reset()
        paint.flags = Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG
        paint.typeface = assets.typeface(st.font, st.weight, st.italic)
        paint.letterSpacing = st.letterSpacing
        paint.textSkewX = st.skewX
    }

    private fun layoutFor(text: String, st: TextStyleSpec, w: Float, maxLines: Int, ellipsize: Boolean): StaticLayout {
        val align = when (st.align.h) {
            -1 -> Layout.Alignment.ALIGN_NORMAL
            1 -> Layout.Alignment.ALIGN_OPPOSITE
            else -> Layout.Alignment.ALIGN_CENTER
        }
        return StaticLayout.Builder.obtain(text, 0, text.length, paint, w.toInt().coerceAtLeast(1))
            .setAlignment(align)
            .setIncludePad(false)
            .setLineSpacing(0f, st.lineHeight.coerceIn(0.5f, 3f))
            .setMaxLines(maxLines)
            .apply { if (ellipsize) setEllipsize(TextUtils.TruncateAt.END) }
            .build()
    }

    /** Largest size ≤ style.size (≥ minSize) at which [text] fits w×h within maxLines. */
    private fun fitSize(text: String, st: TextStyleSpec, w: Float, h: Float): Float {
        fun fits(size: Float): Boolean {
            paint.textSize = size
            if (st.maxLines <= 1) {
                val fm = paint.fontMetrics
                return paint.measureText(text) <= w && (fm.descent - fm.ascent) <= h * 1.05f
            }
            val l = layoutFor(text, st, w, Int.MAX_VALUE, ellipsize = false)
            return l.lineCount <= st.maxLines && l.height <= h
        }
        var lo = st.minSize.coerceAtMost(st.size)
        var hi = st.size
        if (fits(hi)) return hi
        repeat(10) {
            val mid = (lo + hi) / 2f
            if (fits(mid)) lo = mid else hi = mid
        }
        return lo
    }

    private fun drawStraight(canvas: Canvas, text: String, st: TextStyleSpec, w: Float, h: Float) {
        val layout = layoutFor(text, st, w, st.maxLines.coerceAtLeast(1), ellipsize = true)
        val top = when (st.align.v) {
            -1 -> 0f
            1 -> h - layout.height
            else -> (h - layout.height) / 2f
        }
        val save = canvas.save()
        canvas.translate(0f, top)
        passes(canvas, st, w, layout.height.toFloat()) { layout.draw(canvas) }
        canvas.restoreToCount(save)
    }

    private fun drawCurved(canvas: Canvas, text: String, st: TextStyleSpec, w: Float, h: Float) {
        val sweep = st.curve.coerceIn(-360f, 360f)
        val abs = abs(sweep)
        val textWidth = paint.measureText(text)
        // Arc length equals the text width, so the slider changes only the bend, not the size.
        val r = (textWidth / Math.toRadians(abs.toDouble())).toFloat().coerceAtLeast(1f)
        val sag = r * (1f - cos(Math.toRadians(abs / 2.0)).toFloat())
        val cap = -paint.fontMetrics.ascent * 0.72f
        val cx = w / 2f
        val path = Path()
        if (sweep > 0) {
            val apex = h / 2f - (sag - cap) / 2f
            val cy = apex + r
            path.addArc(RectF(cx - r, cy - r, cx + r, cy + r), -90f - abs / 2f, abs)
        } else {
            val apex = h / 2f + (sag + cap) / 2f
            val cy = apex - r
            path.addArc(RectF(cx - r, cy - r, cx + r, cy + r), 90f + abs / 2f, -abs)
        }
        paint.textAlign = Paint.Align.LEFT
        passes(canvas, st, w, h) { canvas.drawTextOnPath(text, path, 0f, 0f, paint) }
    }

    /** Shadows, then outside stroke, then fill, then inside/center stroke. */
    private inline fun passes(canvas: Canvas, st: TextStyleSpec, w: Float, h: Float, drawText: () -> Unit) {
        for (s in st.shadows) {
            paint.shader = null
            paint.color = s.color.value
            paint.maskFilter = if (s.blur > 0f) BlurMaskFilter(s.blur, BlurMaskFilter.Blur.NORMAL) else null
            if (s.spread > 0f) {
                paint.style = Paint.Style.FILL_AND_STROKE
                paint.strokeWidth = s.spread * 2f
            } else paint.style = Paint.Style.FILL
            val save = canvas.save()
            canvas.translate(s.dx, s.dy)
            drawText()
            canvas.restoreToCount(save)
        }
        paint.maskFilter = null
        val stroke = st.stroke
        if (stroke != null && stroke.align == StrokeAlign.Outside) strokePass(st, w, h, stroke.width * 2f, drawText)
        paint.style = Paint.Style.FILL
        cache.fill(paint, st.fill, w, h)
        drawText()
        if (stroke != null && stroke.align != StrokeAlign.Outside) strokePass(st, w, h, stroke.width, drawText)
        paint.style = Paint.Style.FILL
    }

    private inline fun strokePass(st: TextStyleSpec, w: Float, h: Float, width: Float, drawText: () -> Unit) {
        val stroke = st.stroke ?: return
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = width
        paint.strokeJoin = Paint.Join.ROUND
        cache.fill(paint, stroke.fill, w, h)
        drawText()
    }

    companion object {
        fun isOpaque(fill: Fill) = fill is Fill.Solid && fill.color.alpha == 255
    }
}
