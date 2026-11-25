package dev.widgetmaker.render

import android.graphics.Bitmap
import android.graphics.Canvas
import dev.widgetmaker.model.DataSnapshot
import dev.widgetmaker.model.WidgetProject
import kotlin.math.min
import kotlin.math.roundToInt

/** Renders a project into a bitmap for RemoteViews. It uses the same [WidgetRenderer] as the editor. */
object BitmapRenderer {
    /**
     * Fits [project] (contain, centered) into widthPx × heightPx, capped at [maxPixels] to stay under
     * the RemoteViews bitmap memory limit.
     */
    fun render(
        project: WidgetProject,
        widthPx: Int,
        heightPx: Int,
        data: DataSnapshot,
        renderer: WidgetRenderer = WidgetRenderer(),
        maxPixels: Int = 1_200_000,
    ): Bitmap {
        var w = widthPx.coerceAtLeast(1)
        var h = heightPx.coerceAtLeast(1)
        val pixels = w.toLong() * h
        if (pixels > maxPixels) {
            val k = kotlin.math.sqrt(maxPixels.toDouble() / pixels)
            w = (w * k).roundToInt().coerceAtLeast(1)
            h = (h * k).roundToInt().coerceAtLeast(1)
        }
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val scale = min(w / project.width, h / project.height)
        canvas.translate((w - project.width * scale) / 2f, (h - project.height * scale) / 2f)
        renderer.draw(canvas, project, scale, data)
        return bmp
    }
}
