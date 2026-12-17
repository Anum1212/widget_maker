package dev.widgetmaker.render

import android.graphics.Bitmap
import android.graphics.Canvas
import dev.widgetmaker.model.DataSnapshot
import dev.widgetmaker.model.Placement
import dev.widgetmaker.model.ScaleMode
import dev.widgetmaker.model.WidgetProject
import dev.widgetmaker.model.FlipCard
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** A rendered widget, plus where the design landed in it. The tap-area overlay uses that position. */
class RenderedWidget(val bitmap: Bitmap, val placement: Placement, val widthPx: Int, val heightPx: Int)

/** Renders a project into a bitmap for RemoteViews. It uses the same [WidgetRenderer] as the editor. */
object BitmapRenderer {
    /**
     * Places [project] into widthPx × heightPx using [mode]. If the area exceeds [maxPixels], the
     * bitmap is rendered smaller (the ImageView scales it back up). That keeps it under the
     * RemoteViews bitmap memory limit, and [RenderedWidget.placement] stays in full-size px.
     */
    fun render(
        project: WidgetProject,
        widthPx: Int,
        heightPx: Int,
        data: DataSnapshot,
        renderer: WidgetRenderer = WidgetRenderer(),
        mode: ScaleMode = ScaleMode.Fit,
        maxPixels: Int = 1_200_000,
        /** Flip cards to draw mid-turn (the home screen uses the halfway frame under its flip animation). */
        flips: Map<String, FlipFrame> = emptyMap(),
        /** The wallpaper behind the widget, for frosted layers. */
        backdrop: Backdrop? = null,
    ): RenderedWidget {
        val fullW = widthPx.coerceAtLeast(1)
        val fullH = heightPx.coerceAtLeast(1)
        val k = (fullW.toLong() * fullH).let { if (it > maxPixels) sqrt(maxPixels.toDouble() / it).toFloat() else 1f }
        val w = (fullW * k).roundToInt().coerceAtLeast(1)
        val h = (fullH * k).roundToInt().coerceAtLeast(1)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val p = Placement.compute(mode, project.width, project.height, w.toFloat(), h.toFloat())
        canvas.translate(p.offsetX, p.offsetY)
        renderer.draw(canvas, project, p.scale, data, flips = flips, backdrop = backdrop)
        val full = Placement.compute(mode, project.width, project.height, fullW.toFloat(), fullH.toFloat())
        return RenderedWidget(bmp, full, fullW, fullH)
    }

    /**
     * Just [card]'s top or bottom half (above or below its hinge), on a transparent background,
     * at [scale] px per design unit. The home screen animates these over the widget to flip it.
     */
    /** [place]'s layer alone, in a bitmap of its box, for an animation over the widget. */
    fun layerImage(place: dev.widgetmaker.model.GlassPlace, data: DataSnapshot, scale: Float, renderer: WidgetRenderer): Bitmap {
        val b = place.bounds
        val bmp = Bitmap.createBitmap(ceil(b.width * scale).toInt().coerceAtLeast(1), ceil(b.height * scale).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.scale(scale, scale)
        canvas.translate(-b.left, -b.top)
        canvas.concat(place.parent.toMatrix())
        renderer.drawLayer(canvas, place.layer, data)
        return bmp
    }

    fun flipHalf(card: FlipCard, data: DataSnapshot, scale: Float, top: Boolean, renderer: WidgetRenderer): Bitmap {
        val b = card.bounds
        val y0 = if (top) b.top else card.hingeY
        val y1 = if (top) card.hingeY else b.bottom
        val bmp = Bitmap.createBitmap(ceil(b.width * scale).toInt().coerceAtLeast(1), ceil((y1 - y0) * scale).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.scale(scale, scale)
        canvas.translate(-b.left, -y0)
        canvas.concat(card.world.toMatrix())
        renderer.drawContent(canvas, card.group, data)
        return bmp
    }
}
