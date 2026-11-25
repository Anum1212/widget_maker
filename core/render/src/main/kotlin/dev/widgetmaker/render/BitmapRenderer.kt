package dev.widgetmaker.render

import android.graphics.Bitmap
import android.graphics.Canvas
import dev.widgetmaker.model.DataSnapshot
import dev.widgetmaker.model.Placement
import dev.widgetmaker.model.ScaleMode
import dev.widgetmaker.model.WidgetProject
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
        renderer.draw(canvas, project, p.scale, data)
        val full = Placement.compute(mode, project.width, project.height, fullW.toFloat(), fullH.toFloat())
        return RenderedWidget(bmp, full, fullW, fullH)
    }
}
