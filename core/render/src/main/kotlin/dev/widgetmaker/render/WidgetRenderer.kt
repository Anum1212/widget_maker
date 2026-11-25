package dev.widgetmaker.render

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import dev.widgetmaker.model.BlendMode
import dev.widgetmaker.model.DataSnapshot
import dev.widgetmaker.model.Fill
import dev.widgetmaker.model.FillDirection
import dev.widgetmaker.model.ImageFit
import dev.widgetmaker.model.ProgressStyle
import dev.widgetmaker.model.Layer
import dev.widgetmaker.model.RuleEngine
import dev.widgetmaker.model.Shadow
import dev.widgetmaker.model.StrokeAlign
import dev.widgetmaker.model.WidgetProject
import dev.widgetmaker.model.tree.LayoutEngine
import kotlin.math.max
import kotlin.math.min

/**
 * The single renderer for the widget tree. The Compose editor and the home-screen widget
 * bitmap both draw through this class, so they look the same.
 *
 * It is not thread-safe because it reuses Paint objects. Use one instance per thread.
 */
class WidgetRenderer(val assets: RenderAssets = DefaultRenderAssets()) {
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val layerPaint = Paint()
    private val text = TextRenderer(assets)

    /**
     * Draws [project] with its top-left at the canvas origin, [scale] px per design unit.
     * @param clip clip to the widget bounds, as the launcher does.
     */
    fun draw(canvas: Canvas, project: WidgetProject, scale: Float, data: DataSnapshot, clip: Boolean = true) {
        val save = canvas.save()
        canvas.scale(scale, scale)
        if (clip) canvas.clipRect(0f, 0f, project.width, project.height)
        for (layer in project.layers) drawLayer(canvas, layer, data)
        canvas.restoreToCount(save)
    }

    /** Draws [layer] in its parent's space (applies its frame transform). */
    fun drawLayer(canvas: Canvas, layer: Layer, data: DataSnapshot) {
        val l = RuleEngine.apply(layer, data)
        if (!l.visible || l.opacity <= 0f) return
        val f = l.frame
        val save = canvas.save()
        canvas.translate(f.centerX, f.centerY)
        if (f.rotation != 0f) canvas.rotate(f.rotation)
        canvas.translate(-f.width / 2f, -f.height / 2f)
        drawContent(canvas, l, data)
        canvas.restoreToCount(save)
    }

    /**
     * Draws [layer] in its own local space (0..w, 0..h), without its position or rotation.
     * The layer drawer uses this for thumbnails.
     */
    fun drawContent(canvas: Canvas, layer: Layer, data: DataSnapshot) {
        val l = RuleEngine.apply(layer, data)
        if (!l.visible) return
        val isolated = l.opacity < 1f || l.blendMode != BlendMode.Normal
        val save = if (isolated) {
            layerPaint.alpha = (l.opacity.coerceIn(0f, 1f) * 255).toInt()
            layerPaint.xfermode = l.blendMode.toXfermode()
            canvas.saveLayer(null, layerPaint)
        } else canvas.save()
        when (l) {
            is Layer.Shape -> drawShape(canvas, l)
            is Layer.Text -> text.draw(canvas, l, data)
            is Layer.Image -> drawImage(canvas, l)
            is Layer.Progress -> drawProgress(canvas, l, data)
            is Layer.Group -> drawGroup(canvas, l, data)
        }
        canvas.restoreToCount(save)
    }

    private fun drawShape(canvas: Canvas, layer: Layer.Shape) {
        val w = layer.frame.width
        val h = layer.frame.height
        val path = ShapePaths.forLayer(layer)
        val fill = layer.fill

        if (layer.shadows.isNotEmpty()) {
            val save = canvas.save()
            // Like CSS box-shadow: don't darken the inside of translucent surfaces (glass).
            if (fill == null || !TextRenderer.isOpaque(fill)) canvas.clipOutPath(path)
            for (s in layer.shadows) drawShadow(canvas, path, s, w, h)
            canvas.restoreToCount(save)
        }

        if (fill != null) {
            fillPaint.style = Paint.Style.FILL
            FillShaders.applyTo(fillPaint, fill, w, h)
            canvas.drawPath(path, fillPaint)
        }

        layer.stroke?.let { st ->
            if (st.width <= 0f) return@let
            FillShaders.applyTo(strokePaint, st.fill, w, h)
            strokePaint.pathEffect = if (st.dash.size >= 2) DashPathEffect(st.dash.toFloatArray(), 0f) else null
            val save = canvas.save()
            when (st.align) {
                StrokeAlign.Inside -> { canvas.clipPath(path); strokePaint.strokeWidth = st.width * 2f }
                StrokeAlign.Outside -> { canvas.clipOutPath(path); strokePaint.strokeWidth = st.width * 2f }
                StrokeAlign.Center -> strokePaint.strokeWidth = st.width
            }
            canvas.drawPath(path, strokePaint)
            canvas.restoreToCount(save)
        }
    }

    private fun drawShadow(canvas: Canvas, path: Path, s: Shadow, w: Float, h: Float) {
        shadowPaint.color = s.color.value
        shadowPaint.maskFilter = if (s.blur > 0f) BlurMaskFilter(s.blur, BlurMaskFilter.Blur.NORMAL) else null
        val sp = Path(path)
        if (s.spread != 0f && w > 0f && h > 0f) {
            val sx = max(0.01f, (w + 2 * s.spread) / w)
            val sy = max(0.01f, (h + 2 * s.spread) / h)
            sp.transform(Matrix().apply { setScale(sx, sy, w / 2f, h / 2f) })
        }
        sp.offset(s.dx, s.dy)
        canvas.drawPath(sp, shadowPaint)
    }

    private fun drawImage(canvas: Canvas, layer: Layer.Image) {
        val w = layer.frame.width
        val h = layer.frame.height
        val save = canvas.save()
        val mask = layer.mask
        if (mask != null) canvas.clipPath(ShapePaths.build(mask, w, h))
        else if (layer.cornerRadii.max > 0f) canvas.clipPath(ShapePaths.build(dev.widgetmaker.model.ShapeSpec.Rectangle(layer.cornerRadii), w, h))
        val bmp = assets.image(layer.assetId)
        if (bmp == null) drawPlaceholder(canvas, w, h) else canvas.drawBitmap(bmp, null, fitRect(bmp, w, h, layer.fit), fillPaint.apply { shader = null; color = -1 })
        canvas.restoreToCount(save)
    }

    private fun fitRect(bmp: Bitmap, w: Float, h: Float, fit: ImageFit): RectF {
        if (fit == ImageFit.Stretch) return RectF(0f, 0f, w, h)
        val sx = w / bmp.width
        val sy = h / bmp.height
        val s = if (fit == ImageFit.Cover) max(sx, sy) else min(sx, sy)
        val dw = bmp.width * s
        val dh = bmp.height * s
        return RectF((w - dw) / 2f, (h - dh) / 2f, (w + dw) / 2f, (h + dh) / 2f)
    }

    private fun drawPlaceholder(canvas: Canvas, w: Float, h: Float) {
        FillShaders.applyTo(fillPaint, Fill.Solid(dev.widgetmaker.model.Argb.hex(0x33FFFFFF)), w, h)
        canvas.drawRect(0f, 0f, w, h, fillPaint)
    }


    private fun drawProgress(canvas: Canvas, layer: Layer.Progress, data: DataSnapshot) {
        val w = layer.frame.width
        val h = layer.frame.height
        val frac = layer.fraction(data)
        when (val s = layer.style) {
            is ProgressStyle.Bar -> {
                val path = ShapePaths.build(layer.shape, w, h)
                layer.track?.let {
                    fillPaint.style = Paint.Style.FILL
                    FillShaders.applyTo(fillPaint, it, w, h)
                    canvas.drawPath(path, fillPaint)
                }
                if (frac <= 0f) return
                val save = canvas.save()
                canvas.clipPath(path)
                val r = when (s.direction) {
                    FillDirection.LeftToRight -> RectF(0f, 0f, w * frac, h)
                    FillDirection.RightToLeft -> RectF(w * (1f - frac), 0f, w, h)
                    FillDirection.BottomToTop -> RectF(0f, h * (1f - frac), w, h)
                    FillDirection.TopToBottom -> RectF(0f, 0f, w, h * frac)
                }
                fillPaint.style = Paint.Style.FILL
                FillShaders.applyTo(fillPaint, layer.fill, w, h)
                canvas.drawRect(r, fillPaint)
                canvas.restoreToCount(save)
            }
            is ProgressStyle.Ring -> {
                val t = s.thickness.coerceIn(0.5f, min(w, h) / 2f)
                val oval = RectF(t / 2f, t / 2f, w - t / 2f, h - t / 2f)
                strokePaint.pathEffect = null
                strokePaint.strokeWidth = t
                strokePaint.strokeCap = if (s.roundCaps) Paint.Cap.ROUND else Paint.Cap.BUTT
                layer.track?.let {
                    FillShaders.applyTo(strokePaint, it, w, h)
                    canvas.drawArc(oval, s.startAngle, s.sweep, false, strokePaint)
                }
                if (frac > 0f) {
                    FillShaders.applyTo(strokePaint, layer.fill, w, h)
                    canvas.drawArc(oval, s.startAngle, s.sweep * frac, false, strokePaint)
                }
                strokePaint.strokeCap = Paint.Cap.BUTT
            }
        }
    }

    private fun drawGroup(canvas: Canvas, group: Layer.Group, data: DataSnapshot) {
        group.mask?.let { canvas.clipPath(ShapePaths.build(it, group.frame.width, group.frame.height)) }
        for (child in LayoutEngine.arrange(group)) drawLayer(canvas, child, data)
    }

    private fun BlendMode.toXfermode(): PorterDuffXfermode? = when (this) {
        BlendMode.Normal -> null
        BlendMode.Multiply -> PorterDuffXfermode(PorterDuff.Mode.MULTIPLY)
        BlendMode.Screen -> PorterDuffXfermode(PorterDuff.Mode.SCREEN)
        BlendMode.Overlay -> PorterDuffXfermode(PorterDuff.Mode.OVERLAY)
        BlendMode.Darken -> PorterDuffXfermode(PorterDuff.Mode.DARKEN)
        BlendMode.Lighten -> PorterDuffXfermode(PorterDuff.Mode.LIGHTEN)
        BlendMode.Add -> PorterDuffXfermode(PorterDuff.Mode.ADD)
    }
}
