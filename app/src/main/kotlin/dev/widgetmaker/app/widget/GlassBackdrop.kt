package dev.widgetmaker.app.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.Rect
import android.os.Build
import android.view.WindowManager
import dev.widgetmaker.editor.wallpaper.WallpaperSource
import dev.widgetmaker.model.Layer
import dev.widgetmaker.model.Placement
import dev.widgetmaker.model.WidgetProject
import dev.widgetmaker.render.Backdrop

/**
 * Frosted glass on the home screen. A widget can't see the wallpaper behind it, so the app draws
 * the matching piece of the wallpaper into the widget itself. That needs two things:
 *  - the wallpaper image (a photo the user picked, or the real wallpaper when Android allows it), and
 *  - where the widget sits on the screen. Android doesn't say, but when the widget is tapped the
 *    tap carries the widget's on-screen bounds, which are saved here.
 */
object GlassBackdrop {
    private const val PREFS = "widget_bounds"
    @Volatile private var cached: Pair<String, Bitmap>? = null

    fun saveBounds(context: Context, widgetId: Int, bounds: Rect) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString("w$widgetId", "${bounds.left},${bounds.top},${bounds.right},${bounds.bottom}").apply()
    }

    fun bounds(context: Context, widgetId: Int): Rect? {
        val s = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("w$widgetId", null) ?: return null
        val v = s.split(',').mapNotNull { it.toIntOrNull() }
        return if (v.size == 4 && v[2] > v[0] && v[3] > v[1]) Rect(v[0], v[1], v[2], v[3]) else null
    }

    fun forget(context: Context, widgetId: Int) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove("w$widgetId").apply()
    }

    /** True when any layer in the design is frosted, so the wallpaper is only loaded when needed. */
    fun usesFrost(project: WidgetProject): Boolean {
        fun any(layers: List<Layer>): Boolean = layers.any { it.frost > 0f || (it is Layer.Group && any(it.children)) }
        return any(project.layers)
    }

    /** The wallpaper, reloaded when the user picks another photo or grants access. Null if unavailable. */
    fun wallpaper(context: Context): Bitmap? {
        val source = WallpaperSource(context)
        val version = source.version()
        cached?.let { (v, bmp) -> if (v == version) return bmp }
        val bmp = source.loadBitmap() ?: return null
        cached = version to bmp
        return bmp
    }

    fun invalidate() { cached = null }

    /** A key that changes when the wallpaper or this widget's position does, for the redraw check. */
    fun signature(context: Context, widgetId: Int): String = "${bounds(context, widgetId)}|${WallpaperSource(context).version()}"

    /**
     * The backdrop for one rendered size of the widget: the view is [viewW]×[viewH] px and the
     * design lands in it at [placement]. Null when the position or wallpaper is unknown.
     */
    fun forView(context: Context, widgetId: Int, viewW: Int, viewH: Int, placement: Placement): Backdrop? {
        val b = bounds(context, widgetId) ?: return null
        val image = wallpaper(context) ?: return null
        val (screenW, screenH) = screenSize(context)
        val designToScreen = Matrix().apply {
            setScale(placement.scale, placement.scale)
            postTranslate(placement.offsetX, placement.offsetY)
            // The launcher may show this size slightly larger or smaller than asked.
            postScale(b.width().toFloat() / viewW, b.height().toFloat() / viewH)
            postTranslate(b.left.toFloat(), b.top.toFloat())
        }
        return Backdrop.onScreen(image, screenW, screenH, designToScreen, WallpaperSource(context).alignX)
    }

    private fun screenSize(context: Context): Pair<Float, Float> {
        val wm = context.getSystemService(WindowManager::class.java)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val r = wm.maximumWindowMetrics.bounds
            r.width().toFloat() to r.height().toFloat()
        } else {
            val dm = android.util.DisplayMetrics()
            @Suppress("DEPRECATION") wm.defaultDisplay.getRealMetrics(dm)
            dm.widthPixels.toFloat() to dm.heightPixels.toFloat()
        }
    }
}
