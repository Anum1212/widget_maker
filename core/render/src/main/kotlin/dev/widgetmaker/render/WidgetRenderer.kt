package dev.widgetmaker.render

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.ColorMatrixColorFilter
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
import dev.widgetmaker.model.LiveImage
import dev.widgetmaker.model.FillDirection
import dev.widgetmaker.model.ImageFit
import dev.widgetmaker.model.ProgressStyle
import dev.widgetmaker.model.ProgressPattern
import dev.widgetmaker.model.Layer
import dev.widgetmaker.model.RuleEngine
import dev.widgetmaker.model.Shadow
import dev.widgetmaker.model.StrokeAlign
import dev.widgetmaker.model.WidgetProject
import dev.widgetmaker.model.tree.LayoutEngine
import kotlin.math.abs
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
    private val cache = RenderCache()
    private val hourglass = HourglassDrawer(cache)
    private val text = TextRenderer(assets, cache)
    /** Draws notes layers; also used for the home screen's scrolling note rows. */
    val notes = NotesPainter(assets)
    /**
     * Notes layers the home screen shows as a scrolling list instead. Only their text is left out:
     * the list sits on top of the picture.
     */
    var listedNotes: Set<String> = emptySet()
    /** Layers left out of the picture because an animation on top shows them (an hourglass turning over). */
    var hidden: Set<String> = emptySet()
    /** How far, in degrees, a swaying hourglass's sand turns on screen to stay level as the phone tilts. */
    var sway: Float = 0f
    /** Flip cards mid-turn during the current [draw] call, by group id. */
    private var flips: Map<String, FlipFrame> = emptyMap()
    private val shadePaint = Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP) }
    private val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    // State for the current [draw] call, used by frost and blur.
    private var project: WidgetProject? = null
    private var backdrop: Backdrop? = null
    private var pxPerUnit = 1f
    /** Maps the current layer's local space to design units, mirroring the canvas. */
    private var localToDesign = Matrix()
    /** While drawing what is behind a frosted layer: stop at that layer. */
    private var stopAt: String? = null
    private var stopped = false
    private var frostDepth = 0
    private val effectCache = object : android.util.LruCache<Any, Bitmap>(16 * 1024 * 1024) {
        override fun sizeOf(key: Any, value: Bitmap) = value.allocationByteCount
    }

    /**
     * Draws [project] with its top-left at the canvas origin, [scale] px per design unit.
     * @param clip clip to the widget bounds, as the launcher does.
     */
    fun draw(
        canvas: Canvas, project: WidgetProject, scale: Float, data: DataSnapshot, clip: Boolean = true,
        flips: Map<String, FlipFrame> = emptyMap(),
        /** The wallpaper behind the widget, for frosted layers. Without it they frost only the layers underneath. */
        backdrop: Backdrop? = null,
        /** Extra lean in degrees (x: top away, y: right away) on top of the design's own, from the phone's tilt. */
        tilt: Pair<Float, Float>? = null,
    ) {
        this.flips = flips
        this.project = project
        this.backdrop = backdrop
        this.pxPerUnit = scale
        localToDesign = Matrix()
        val save = canvas.save()
        canvas.scale(scale, scale)
        if (clip) canvas.clipRect(0f, 0f, project.width, project.height)
        try {
            val depth = project.depth
            if (depth == null) for (layer in project.layers) drawLayer(canvas, layer, data)
            else {
                val rx = depth.tiltX + (tilt?.first?.takeIf { it.isFinite() } ?: 0f)
                val ry = depth.tiltY + (tilt?.second?.takeIf { it.isFinite() } ?: 0f)
                for (layer in project.layers) {
                    val m = lean(project.width / 2f, project.height / 2f, rx, ry, depth.layers[layer.id] ?: 0f)
                    val s = canvas.save()
                    canvas.concat(m)
                    val outer = localToDesign
                    localToDesign = Matrix(outer).apply { preConcat(m) }
                    try { drawLayer(canvas, layer, data) } finally { localToDesign = outer }
                    canvas.restoreToCount(s)
                }
            }
        } finally {
            this.flips = emptyMap()
            this.project = null
            this.backdrop = null
        }
        canvas.restoreToCount(save)
    }

    private val camera = android.graphics.Camera()

    /**
     * A card leaning back [rx]° and turned [ry]° around its center ([cx], [cy]), seen in perspective,
     * with a layer lifted [lift] units off it toward the viewer.
     */
    private fun lean(cx: Float, cy: Float, rx: Float, ry: Float, lift: Float): Matrix {
        val m = Matrix()
        camera.save()
        camera.rotateX(rx)
        camera.rotateY(-ry)
        camera.translate(0f, 0f, -lift)
        camera.getMatrix(m)
        camera.restore()
        m.preTranslate(-cx, -cy)
        m.postTranslate(cx, cy)
        return m
    }

    /** Draws [layer] in its parent's space (applies its frame transform). */
    fun drawLayer(canvas: Canvas, layer: Layer, data: DataSnapshot) {
        if (stopped) return
        if (stopAt != null && layer.id == stopAt) { stopped = true; return }
        if (layer.id in hidden) return
        val l = RuleEngine.apply(layer, data)
        if (!l.visible || l.opacity <= 0f) return
        // Clock-hand groups turn with the live time, on top of their own rotation.
        val f = (l as? Layer.Group)?.spin?.let { hand -> l.frame.copy(rotation = l.frame.rotation + hand.angle(data, l.spinZone)) } ?: l.frame
        val save = canvas.save()
        canvas.translate(f.centerX, f.centerY)
        if (f.rotation != 0f) canvas.rotate(f.rotation)
        if (f.flipY) canvas.scale(1f, -1f)
        canvas.translate(-f.width / 2f, -f.height / 2f)
        val outer = localToDesign
        localToDesign = Matrix(outer).apply {
            preTranslate(f.centerX, f.centerY)
            if (f.rotation != 0f) preRotate(f.rotation)
            if (f.flipY) preScale(1f, -1f)
            preTranslate(-f.width / 2f, -f.height / 2f)
        }
        try {
            drawContent(canvas, l, data)
        } finally {
            localToDesign = outer
        }
        canvas.restoreToCount(save)
    }

    /**
     * Draws [layer] in its own local space (0..w, 0..h), without its position or rotation.
     * The layer drawer uses this for thumbnails.
     */
    fun drawContent(canvas: Canvas, layer: Layer, data: DataSnapshot) {
        val l = RuleEngine.apply(layer, data)
        if (!l.visible) return
        val adjust = when (l) {
            is Layer.Shape -> l.adjust
            is Layer.Image -> l.adjust
            is Layer.Group -> l.adjust
            else -> null
        }?.takeUnless { it.isIdentity }
        val isolated = l.opacity < 1f || l.blendMode != BlendMode.Normal || adjust != null
        val save = if (isolated) {
            layerPaint.alpha = (l.opacity.coerceIn(0f, 1f) * 255).toInt()
            layerPaint.xfermode = l.blendMode.toXfermode()
            layerPaint.colorFilter = adjust?.let { ColorMatrixColorFilter(it.matrix()) }
            canvas.saveLayer(null, layerPaint)
        } else canvas.save()
        if (l.frost > 0f) drawFrost(canvas, l, data)
        // Shapes blur with a mask filter (sharp-edged and cheap); everything else blurs as a picture.
        if (l.blur > 0f && l !is Layer.Shape) drawBlurred(canvas, l, data) else drawKind(canvas, l, data)
        canvas.restoreToCount(save)
    }

    private fun drawKind(canvas: Canvas, l: Layer, data: DataSnapshot) = when (l) {
        is Layer.Shape -> drawShape(canvas, l)
        is Layer.Text -> text.draw(canvas, l, data)
        is Layer.Image -> drawImage(canvas, l)
        is Layer.Progress -> drawProgress(canvas, l, data)
        is Layer.Icon -> drawIcon(canvas, l)
        is Layer.MonthGrid -> drawMonthGrid(canvas, l, data)
        is Layer.WordClock -> drawWordClock(canvas, l, data)
        is Layer.Notes -> if (l.id !in listedNotes) notes.draw(canvas, l) else Unit
        is Layer.Group -> drawGroup(canvas, l, data)
    }

    /** The layer's outline in its own space, for clipping frost. */
    private fun outline(l: Layer): Path {
        val w = l.frame.width
        val h = l.frame.height
        return when (l) {
            is Layer.Shape -> cache.layerPath(l)
            is Layer.Image -> cache.shapePath(l.mask ?: dev.widgetmaker.model.ShapeSpec.Rectangle(l.cornerRadii), w, h)
            is Layer.Group -> l.mask?.let { cache.shapePath(it, w, h) } ?: Path().apply { addRect(0f, 0f, w, h, Path.Direction.CW) }
            else -> Path().apply { addRect(0f, 0f, w, h, Path.Direction.CW) }
        }
    }

    /**
     * Frosted glass: draws what is behind [l] (the wallpaper, then the layers underneath it),
     * blurred, inside its outline. The picture is made small and blurred, then scaled up, which
     * keeps it cheap. Only two frosted layers deep, so stacked glass can't snowball.
     */
    private fun drawFrost(canvas: Canvas, l: Layer, data: DataSnapshot) {
        val proj = project ?: return
        if (frostDepth >= 2) return
        val w = l.frame.width
        val h = l.frame.height
        if (w <= 0f || h <= 0f) return
        // About 6 px of blur in the small picture, whatever the frost amount.
        val q = min(pxPerUnit, 6f / l.frost).coerceAtLeast(0.02f)
        val bw = (w * q).toInt().coerceIn(2, 512)
        val bh = (h * q).toInt().coerceIn(2, 512)
        val m = FloatArray(9).also { localToDesign.getValues(it) }.toList()
        val key = listOf("frost", proj, System.identityHashCode(data), l.id, l.frost, m, bw, bh, backdrop?.let { System.identityHashCode(it.image) to FloatArray(9).also { v -> it.designToImage.getValues(v) }.toList() })
        val pic = effectCache.get(key) ?: run {
            val bmp = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888)
            val c = Canvas(bmp)
            c.scale(bw / w, bh / h)
            val toLocal = Matrix().also { localToDesign.invert(it) }
            c.concat(toLocal) // now in design units
            backdrop?.let { b ->
                val save = c.save()
                c.concat(Matrix().also { b.designToImage.invert(it) })
                c.drawBitmap(b.image, 0f, 0f, bitmapPaint)
                c.restoreToCount(save)
            }
            // The widget's own layers underneath this one.
            val saved = arrayOf(stopAt, stopped, localToDesign, flips)
            stopAt = l.id; stopped = false; frostDepth++; localToDesign = Matrix()
            try {
                c.clipRect(0f, 0f, proj.width, proj.height)
                for (layer in proj.layers) drawLayer(c, layer, data)
            } finally {
                stopAt = saved[0] as String?; stopped = saved[1] as Boolean; localToDesign = saved[2] as Matrix
                @Suppress("UNCHECKED_CAST") flips = saved[3] as Map<String, FlipFrame>
                frostDepth--
            }
            BoxBlur.blur(bmp, l.frost * q)
            effectCache.put(key, bmp)
            bmp
        }
        val save = canvas.save()
        canvas.clipPath(outline(l))
        canvas.drawBitmap(pic, null, RectF(0f, 0f, w, h), bitmapPaint)
        canvas.restoreToCount(save)
    }

    /** Draws [l] into a picture, blurs it, and draws that, with room around it for the blur to spread. */
    private fun drawBlurred(canvas: Canvas, l: Layer, data: DataSnapshot) {
        val w = l.frame.width
        val h = l.frame.height
        val pad = l.blur * 2.5f
        val q = min(pxPerUnit, 8f / l.blur).coerceAtLeast(0.02f)
        val bw = ((w + 2 * pad) * q).toInt().coerceIn(2, 1024)
        val bh = ((h + 2 * pad) * q).toInt().coerceIn(2, 1024)
        val key = listOf("blur", l, System.identityHashCode(data), bw, bh, flips[l.id]?.progress)
        val pic = effectCache.get(key) ?: run {
            val bmp = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888)
            val c = Canvas(bmp)
            c.scale(bw / (w + 2 * pad), bh / (h + 2 * pad))
            c.translate(pad, pad)
            drawKind(c, l, data)
            BoxBlur.blur(bmp, l.blur * q)
            effectCache.put(key, bmp)
            bmp
        }
        canvas.drawBitmap(pic, null, RectF(-pad, -pad, w + pad, h + pad), bitmapPaint)
    }

    private fun drawShape(canvas: Canvas, layer: Layer.Shape) {
        val w = layer.frame.width
        val h = layer.frame.height
        val path = cache.layerPath(layer)
        val fill = layer.fill

        if (layer.shadows.any { !it.inside }) {
            val save = canvas.save()
            // Like CSS box-shadow: don't darken the inside of translucent surfaces (glass).
            if (fill == null || !TextRenderer.isOpaque(fill)) canvas.clipOutPath(path)
            for (s in layer.shadows) if (!s.inside) drawShadow(canvas, path, s, w, h)
            canvas.restoreToCount(save)
        }

        // Softness: blur the fill and the outline.
        val soft = if (layer.blur > 0f) BlurMaskFilter(layer.blur, BlurMaskFilter.Blur.NORMAL) else null
        if (fill != null) {
            fillPaint.style = Paint.Style.FILL
            cache.fill(fillPaint, fill, w, h)
            fillPaint.maskFilter = soft
            canvas.drawPath(path, fillPaint)
            fillPaint.maskFilter = null
        }

        // Inner shadows and glows sit on the fill, inside the outline.
        if (layer.shadows.any { it.inside }) {
            val save = canvas.save()
            canvas.clipPath(path)
            for (s in layer.shadows) if (s.inside) drawInnerShadow(canvas, path, s, w, h)
            canvas.restoreToCount(save)
        }

        layer.stroke?.let { st ->
            if (st.width <= 0f) return@let
            cache.fill(strokePaint, st.fill, w, h)
            strokePaint.pathEffect = if (st.dash.size >= 2) DashPathEffect(st.dash.toFloatArray(), 0f) else null
            val save = canvas.save()
            when (st.align) {
                StrokeAlign.Inside -> { canvas.clipPath(path); strokePaint.strokeWidth = st.width * 2f }
                StrokeAlign.Outside -> { canvas.clipOutPath(path); strokePaint.strokeWidth = st.width * 2f }
                StrokeAlign.Center -> strokePaint.strokeWidth = st.width
            }
            strokePaint.maskFilter = soft
            canvas.drawPath(path, strokePaint)
            strokePaint.maskFilter = null
            canvas.restoreToCount(save)
        }
    }

    /**
     * A shadow cast inward from the edge: a frame around the (shrunk, shifted) shape, blurred and
     * clipped to the shape by the caller. Light colors make an inner glow, like a lit glass rim.
     */
    private fun drawInnerShadow(canvas: Canvas, path: Path, s: Shadow, w: Float, h: Float) {
        shadowPaint.color = s.color.value
        shadowPaint.maskFilter = if (s.blur > 0f) BlurMaskFilter(s.blur, BlurMaskFilter.Blur.NORMAL) else null
        val hole = Path(path)
        if (s.spread != 0f && w > 0f && h > 0f) {
            val sx = max(0.01f, (w - 2 * s.spread) / w)
            val sy = max(0.01f, (h - 2 * s.spread) / h)
            hole.transform(Matrix().apply { setScale(sx, sy, w / 2f, h / 2f) })
        }
        hole.offset(s.dx, s.dy)
        val pad = s.blur * 2f + abs(s.dx) + abs(s.dy) + abs(s.spread) + 4f
        val ring = Path().apply { addRect(-pad, -pad, w + pad, h + pad, Path.Direction.CW) }
        ring.op(hole, Path.Op.DIFFERENCE)
        canvas.drawPath(ring, shadowPaint)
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
        if (mask != null) canvas.clipPath(cache.shapePath(mask, w, h))
        else if (layer.cornerRadii.max > 0f) canvas.clipPath(cache.shapePath(dev.widgetmaker.model.ShapeSpec.Rectangle(layer.cornerRadii), w, h))
        val live = layer.live?.let(assets::liveImage)
        val bmp = live ?: layer.assetId.takeIf { it.isNotBlank() }?.let(assets::image)
        when {
            bmp != null -> canvas.drawBitmap(bmp, null, fitRect(bmp, w, h, layer.fit), fillPaint.apply { shader = null; color = -1 })
            layer.live == LiveImage.AlbumArt -> drawArtPlaceholder(canvas, w, h)
            else -> drawPlaceholder(canvas, w, h)
        }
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
        cache.fill(fillPaint, Fill.Solid(dev.widgetmaker.model.Argb.hex(0x33FFFFFF)), w, h)
        canvas.drawRect(0f, 0f, w, h, fillPaint)
    }

    /** Album art while nothing is playing: a dark tile with a music note. */
    private fun drawArtPlaceholder(canvas: Canvas, w: Float, h: Float) {
        cache.fill(fillPaint, Fill.Solid(dev.widgetmaker.model.Argb.hex(0xFF2A2B33)), w, h)
        canvas.drawRect(0f, 0f, w, h, fillPaint)
        val note = cache.iconPath("music") ?: return
        val s = min(w, h) * 0.5f / 24f
        val save = canvas.save()
        canvas.translate((w - 24f * s) / 2f, (h - 24f * s) / 2f)
        canvas.scale(s, s)
        cache.fill(fillPaint, Fill.Solid(dev.widgetmaker.model.Argb.hex(0x99FFFFFF)), 24f, 24f)
        canvas.drawPath(note, fillPaint)
        canvas.restoreToCount(save)
    }


    private fun drawProgress(canvas: Canvas, layer: Layer.Progress, data: DataSnapshot) {
        val w = layer.frame.width
        val h = layer.frame.height
        val frac = layer.fraction(data)
        val glow = if (layer.glow > 0f) dev.widgetmaker.model.TextLooks.mainColor(layer.fill).value else 0
        when (val s = layer.style) {
            is ProgressStyle.Hourglass -> hourglass.draw(canvas, layer, s, data, sway)
            is ProgressStyle.Bar -> if (s.pattern != ProgressPattern.Solid) drawCells(canvas, layer, s, frac, glow) else {
                val path = cache.shapePath(layer.shape, w, h)
                layer.track?.let {
                    fillPaint.style = Paint.Style.FILL
                    cache.fill(fillPaint, it, w, h)
                    canvas.drawPath(path, fillPaint)
                }
                if (frac <= 0f) return
                val r = when (s.direction) {
                    FillDirection.LeftToRight -> RectF(0f, 0f, w * frac, h)
                    FillDirection.RightToLeft -> RectF(w * (1f - frac), 0f, w, h)
                    FillDirection.BottomToTop -> RectF(0f, h * (1f - frac), w, h)
                    FillDirection.TopToBottom -> RectF(0f, 0f, w, h * frac)
                }
                fillPaint.style = Paint.Style.FILL
                cache.fill(fillPaint, layer.fill, w, h)
                if (glow != 0) {
                    // The halo follows the filled part's outline, so draw that part as its own path.
                    val part = Path().apply { addRect(r, Path.Direction.CW) }
                    part.op(path, Path.Op.INTERSECT)
                    fillPaint.setShadowLayer(layer.glow, 0f, 0f, glow)
                    canvas.drawPath(part, fillPaint)
                    fillPaint.clearShadowLayer()
                } else {
                    val save = canvas.save()
                    canvas.clipPath(path)
                    canvas.drawRect(r, fillPaint)
                    canvas.restoreToCount(save)
                }
            }
            is ProgressStyle.Ring -> {
                val t = s.thickness.coerceIn(0.5f, min(w, h) / 2f)
                val a = s.wave.coerceIn(0f, min(w, h) / 4f)
                val oval = RectF(t / 2f + a, t / 2f + a, w - t / 2f - a, h - t / 2f - a)
                val path = Path()
                if (a <= 0f) path.addArc(oval, s.startAngle, s.sweep.coerceAtMost(359.99f)) else {
                    // A ripple: the radius swings in and out [waves] times around a full turn.
                    val sweep = s.sweep.coerceAtMost(360f)
                    val steps = (sweep * 2f).toInt().coerceAtLeast(60)
                    for (i in 0..steps) {
                        val deg = s.startAngle + sweep * i / steps
                        val rad = Math.toRadians(deg.toDouble())
                        val k = a * kotlin.math.sin(Math.toRadians(((deg - s.startAngle) * s.waves).toDouble())).toFloat()
                        val x = w / 2f + (oval.width() / 2f + k) * kotlin.math.cos(rad).toFloat()
                        val y = h / 2f + (oval.height() / 2f + k) * kotlin.math.sin(rad).toFloat()
                        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                }
                val end = drawStroked(canvas, layer, path, t, s.roundCaps, s.pattern, s.count, frac, glow)
                if (s.knob > 0f) drawKnob(canvas, layer, end, s.knob, s.knobFill)
            }
            is ProgressStyle.Line -> {
                val t = s.thickness.coerceIn(0.5f, h.coerceAtLeast(1f))
                val inset = max(if (s.roundCaps || s.pattern == ProgressPattern.Dots) t / 2f else 0f, s.knob / 2f)
                val amp = s.wave.coerceAtMost((h - t) / 2f).coerceAtLeast(0f)
                val path = Path()
                val len = (w - 2f * inset).coerceAtLeast(1f)
                if (amp <= 0f) {
                    path.moveTo(inset, h / 2f); path.lineTo(w - inset, h / 2f)
                } else {
                    val steps = (s.waves * 24f).toInt().coerceIn(24, 400)
                    for (i in 0..steps) {
                        val x = i / steps.toFloat()
                        val y = h / 2f - amp * kotlin.math.sin(x * s.waves * 2.0 * Math.PI).toFloat()
                        if (i == 0) path.moveTo(inset, y) else path.lineTo(inset + x * len, y)
                    }
                }
                val end = drawStroked(canvas, layer, path, t, s.roundCaps, s.pattern, s.count, frac, glow)
                if (s.knob > 0f) drawKnob(canvas, layer, end, s.knob, s.knobFill)
            }
        }
    }

    /**
     * Draws [path] as a gauge: the track along all of it, the fill along the first [frac].
     * Dashes and dots split it into [count] pieces that light up one by one. Returns where the fill ends.
     */
    private fun drawStroked(
        canvas: Canvas, layer: Layer.Progress, path: Path, t: Float, round: Boolean,
        pattern: ProgressPattern, count: Int, frac: Float, glow: Int,
    ): FloatArray {
        val w = layer.frame.width
        val h = layer.frame.height
        val pm = android.graphics.PathMeasure(path, false)
        val len = pm.length
        val pos = FloatArray(2)
        strokePaint.pathEffect = null
        strokePaint.strokeWidth = t
        strokePaint.strokeCap = if (round) Paint.Cap.ROUND else Paint.Cap.BUTT
        fun lit(paint: Paint, on: Boolean) {
            if (on && glow != 0) paint.setShadowLayer(layer.glow, 0f, 0f, glow) else paint.clearShadowLayer()
        }
        if (pattern == ProgressPattern.Solid) {
            layer.track?.let {
                cache.fill(strokePaint, it, w, h)
                canvas.drawPath(path, strokePaint)
            }
            if (frac > 0f) {
                val part = Path()
                pm.getSegment(0f, len * frac, part, true)
                cache.fill(strokePaint, layer.fill, w, h)
                lit(strokePaint, true)
                canvas.drawPath(part, strokePaint)
                lit(strokePaint, false)
            }
            pm.getPosTan(len * frac, pos, null)
        } else {
            val n = count.coerceIn(2, 200)
            // Each piece sits in the middle of its share, so a full ring has no doubled piece where it meets itself.
            val pitch = len / n
            val on = kotlin.math.round(frac * n).toInt()
            val piece = if (pattern == ProgressPattern.Dashes) (pitch * 0.62f - if (round) t else 0f).coerceAtLeast(0.01f) else 0f
            fillPaint.style = Paint.Style.FILL
            for (i in 0 until n) {
                val c = i * pitch + pitch / 2f
                val isOn = i < on
                val f = if (isOn) layer.fill else layer.track ?: continue
                if (pattern == ProgressPattern.Dots) {
                    pm.getPosTan(c, pos, null)
                    cache.fill(fillPaint, f, w, h)
                    lit(fillPaint, isOn)
                    canvas.drawCircle(pos[0], pos[1], t / 2f, fillPaint)
                } else {
                    val seg = Path()
                    pm.getSegment((c - piece / 2f).coerceAtLeast(0f), (c + piece / 2f).coerceAtMost(len), seg, true)
                    cache.fill(strokePaint, f, w, h)
                    lit(strokePaint, isOn)
                    canvas.drawPath(seg, strokePaint)
                }
            }
            fillPaint.clearShadowLayer(); strokePaint.clearShadowLayer()
            pm.getPosTan((on - 0.5f).coerceAtLeast(0f) * pitch, pos, null)
        }
        strokePaint.strokeCap = Paint.Cap.BUTT
        return pos
    }

    private fun drawKnob(canvas: Canvas, layer: Layer.Progress, at: FloatArray, size: Float, knobFill: Fill?) {
        fillPaint.style = Paint.Style.FILL
        cache.fill(fillPaint, knobFill ?: layer.fill, layer.frame.width, layer.frame.height)
        canvas.drawCircle(at[0], at[1], size / 2f, fillPaint)
    }

    /** A bar split into cells (dashes) or round dots, lit from the start side. */
    private fun drawCells(canvas: Canvas, layer: Layer.Progress, s: ProgressStyle.Bar, frac: Float, glow: Int) {
        val w = layer.frame.width
        val h = layer.frame.height
        val n = s.count.coerceIn(2, 100)
        val across = s.direction == FillDirection.LeftToRight || s.direction == FillDirection.RightToLeft
        val long = if (across) w else h
        val cell = ((long - s.gap * (n - 1)) / n).coerceAtLeast(0.5f)
        val thick = if (across) h else w
        val on = kotlin.math.round(frac * n).toInt()
        fillPaint.style = Paint.Style.FILL
        for (i in 0 until n) {
            val isOn = i < on
            val f = if (isOn) layer.fill else layer.track ?: continue
            val start = i * (cell + s.gap)
            val a = when (s.direction) {
                FillDirection.LeftToRight, FillDirection.TopToBottom -> start
                FillDirection.RightToLeft, FillDirection.BottomToTop -> long - start - cell
            }
            val r = if (across) RectF(a, 0f, a + cell, h) else RectF(0f, a, w, a + cell)
            cache.fill(fillPaint, f, w, h)
            if (isOn && glow != 0) fillPaint.setShadowLayer(layer.glow, 0f, 0f, glow) else fillPaint.clearShadowLayer()
            if (s.pattern == ProgressPattern.Dots) {
                canvas.drawCircle(r.centerX(), r.centerY(), min(cell, thick) / 2f, fillPaint)
            } else {
                val rd = min(cell, thick) * 0.3f
                canvas.drawRoundRect(r, rd, rd, fillPaint)
            }
        }
        fillPaint.clearShadowLayer()
    }

    private val gridText = android.text.TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply { textAlign = Paint.Align.CENTER }

    /**
     * Month calendar: a header row of weekday initials, then the month's days in a 7-column grid,
     * with today drawn inside a circle. The month comes from the live date, so previews work too.
     */
    /** Every letter of the grid; the words for the time in the lit color (with a halo if it glows). */
    private fun drawWordClock(canvas: Canvas, layer: Layer.WordClock, data: DataSnapshot) {
        val hm = data.resolve(dev.widgetmaker.model.DataRef.Time("HH:mm")).text.split(':')
        val lit = dev.widgetmaker.model.WordClockGrid.lit(hm.getOrNull(0)?.toIntOrNull() ?: 0, hm.getOrNull(1)?.toIntOrNull() ?: 0)
        val rows = dev.widgetmaker.model.WordClockGrid.rows
        val w = layer.frame.width
        val h = layer.frame.height
        val cw = w / 11f
        val ch = h / rows.size
        gridText.typeface = assets.typeface(layer.font, layer.weight, false)
        gridText.textSize = min(cw, ch) * layer.textScale.coerceIn(0.2f, 1f)
        val fm = gridText.fontMetrics
        val baseline = ch / 2f - (fm.ascent + fm.descent) / 2f
        val glowColor = dev.widgetmaker.model.TextLooks.mainColor(layer.litFill).value
        for (pass in 0..1) {
            val litPass = pass == 1
            cache.fill(gridText, if (litPass) layer.litFill else layer.dimFill, w, h)
            if (litPass && layer.glow) gridText.setShadowLayer(ch * 0.35f, 0f, 0f, glowColor) else gridText.clearShadowLayer()
            rows.forEachIndexed { r, row ->
                row.forEachIndexed { c, letter ->
                    if ((r * 11 + c in lit) == litPass) canvas.drawText(letter.toString(), cw * (c + 0.5f), ch * r + baseline, gridText)
                }
            }
        }
        gridText.clearShadowLayer()
    }

    private fun drawMonthGrid(canvas: Canvas, layer: Layer.MonthGrid, data: DataSnapshot) {
        val today = runCatching { java.time.LocalDate.parse(data.resolve(dev.widgetmaker.model.DataRef.Date("yyyy-MM-dd")).text) }
            .getOrElse { java.time.LocalDate.now() }
        val cells = dev.widgetmaker.model.MonthCalendar.cells(today.year, today.monthValue, layer.weekStart)
        val rows = cells.size / 7 + if (layer.showHeader) 1 else 0
        val w = layer.frame.width
        val h = layer.frame.height
        val cw = w / 7f
        val ch = h / rows
        gridText.typeface = assets.typeface(layer.font, layer.weight, false)
        gridText.textSize = ch * layer.textScale.coerceIn(0.2f, 0.9f)
        val fm = gridText.fontMetrics
        val baseline = ch / 2f - (fm.ascent + fm.descent) / 2f
        var row = 0
        if (layer.showHeader) {
            cache.fill(gridText, layer.headerFill, w, h)
            gridText.typeface = assets.typeface(layer.font, (layer.weight + 200).coerceAtMost(900), false)
            dev.widgetmaker.model.MonthCalendar.header(layer.weekStart).forEachIndexed { i, s -> canvas.drawText(s, cw * (i + 0.5f), baseline, gridText) }
            gridText.typeface = assets.typeface(layer.font, layer.weight, false)
            row = 1
        }
        cells.forEachIndexed { i, day ->
            if (day == null) return@forEachIndexed
            val cx = cw * (i % 7 + 0.5f)
            val top = ch * (row + i / 7)
            if (day == today.dayOfMonth) {
                cache.fill(fillPaint, layer.todayFill, w, h)
                fillPaint.style = Paint.Style.FILL
                canvas.drawCircle(cx, top + ch / 2f, min(cw, ch) * 0.46f, fillPaint)
                cache.fill(gridText, layer.todayTextFill, w, h)
            } else cache.fill(gridText, layer.textFill, w, h)
            canvas.drawText(day.toString(), cx, top + baseline, gridText)
        }
    }

    /** An [IconSet] icon, scaled from its 24×24 grid to fit the frame (centered, aspect kept). */
    private val artPainter = ArtPainter()

    private fun drawIcon(canvas: Canvas, layer: Layer.Icon) {
        val ink = dev.widgetmaker.model.TextLooks.mainColor(layer.fill).value
        val art = cache.artShapes(layer.icon)
        // Illustrations, and plain glyphs in any style but Flat, go through the style painter.
        if (art != null || layer.style != dev.widgetmaker.model.IconStyle.Flat) {
            val shapes = art ?: cache.glyphShapes(layer.icon, ink) ?: return
            val s = min(layer.frame.width, layer.frame.height) / 64f
            val save = canvas.save()
            canvas.translate((layer.frame.width - 64f * s) / 2f, (layer.frame.height - 64f * s) / 2f)
            canvas.scale(s, s)
            artPainter.draw(canvas, shapes, layer.style, ink)
            canvas.restoreToCount(save)
            return
        }
        val path = cache.iconPath(layer.icon) ?: return
        val w = layer.frame.width
        val h = layer.frame.height
        val s = min(w, h) / 24f
        val save = canvas.save()
        canvas.translate((w - 24f * s) / 2f, (h - 24f * s) / 2f)
        canvas.scale(s, s)
        fillPaint.style = Paint.Style.FILL
        cache.fill(fillPaint, layer.fill, 24f, 24f)
        canvas.drawPath(path, fillPaint)
        canvas.restoreToCount(save)
    }

    private fun drawGroup(canvas: Canvas, group: Layer.Group, data: DataSnapshot) {
        group.mask?.let { canvas.clipPath(cache.shapePath(it, group.frame.width, group.frame.height)) }
        val flip = if (group.flip) flips[group.id] else null
        if (flip == null || flip.progress >= 1f) {
            drawChildren(canvas, group, data)
            return
        }
        drawFlip(canvas, group, data, flip.old, flip.progress.coerceIn(0f, 1f))
    }

    private fun drawChildren(canvas: Canvas, group: Layer.Group, data: DataSnapshot) {
        for (child in LayoutEngine.arrange(group)) drawLayer(canvas, child, data)
    }

    /**
     * A flip clock card turning over. Underneath: the new top half and the old bottom half.
     * First the old top half folds down to the hinge (squashed toward the middle), then the new
     * bottom half unfolds from the hinge. A shadow deepens on whichever half is folding.
     */
    private fun drawFlip(canvas: Canvas, group: Layer.Group, data: DataSnapshot, old: DataSnapshot, p: Float) {
        val w = group.frame.width
        val h = group.frame.height
        val hinge = h / 2f
        fun half(top: Boolean, d: DataSnapshot, squash: Float = 1f, shade: Float = 0f) {
            val save = if (shade > 0f) canvas.saveLayer(0f, if (top) 0f else hinge, w, if (top) hinge else h, null) else canvas.save()
            if (top) canvas.clipRect(0f, 0f, w, hinge) else canvas.clipRect(0f, hinge, w, h)
            if (squash < 1f) canvas.scale(1f, squash.coerceAtLeast(0.001f), 0f, hinge)
            drawChildren(canvas, group, d)
            if (shade > 0f) {
                shadePaint.color = android.graphics.Color.argb((shade.coerceIn(0f, 1f) * 255).toInt(), 0, 0, 0)
                canvas.drawRect(0f, if (top) 0f else hinge, w, if (top) hinge else h, shadePaint)
            }
            canvas.restoreToCount(save)
        }
        half(top = true, d = data, shade = if (p < 0.5f) 0.25f * (1f - p * 2f) else 0f)
        half(top = false, d = old, shade = if (p >= 0.5f) 0.2f * (p - 0.5f) * 2f else 0f)
        if (p < 0.5f) {
            val k = 1f - p * 2f
            if (k > 0f) half(top = true, d = old, squash = k, shade = 0.35f * (1f - k))
        } else {
            val k = (p - 0.5f) * 2f
            if (k > 0f) half(top = false, d = data, squash = k, shade = 0.3f * (1f - k))
        }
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
