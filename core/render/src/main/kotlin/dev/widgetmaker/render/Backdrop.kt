package dev.widgetmaker.render

import android.graphics.Bitmap
import android.graphics.Matrix
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * What sits behind the widget: the wallpaper [image], and [designToImage], which maps the
 * widget's design units onto the image's pixels. Frosted layers blur the part they cover.
 */
class Backdrop(val image: Bitmap, val designToImage: Matrix) {
    companion object {
        /**
         * The wallpaper as Android shows it: scaled to cover the [screenW]×[screenH] screen.
         * Wide wallpapers scroll sideways on some launchers; [alignX] is which part shows
         * (0 = left edge, 0.5 = middle, 1 = right edge). [designToScreen] maps design units to screen pixels.
         */
        fun onScreen(image: Bitmap, screenW: Float, screenH: Float, designToScreen: Matrix, alignX: Float = 0.5f): Backdrop {
            val s = max(screenW / image.width, screenH / image.height)
            val screenToImage = Matrix().apply {
                setTranslate((image.width * s - screenW) * alignX.coerceIn(0f, 1f), -(screenH - image.height * s) / 2f)
                postScale(1f / s, 1f / s)
            }
            return Backdrop(image, Matrix(designToScreen).apply { postConcat(screenToImage) })
        }
    }
}

/** Fast blur for small bitmaps: three box passes approximate a Gaussian. Works on premultiplied colors. */
internal object BoxBlur {
    fun blur(bmp: Bitmap, radius: Float) {
        val r = (radius / 2f).roundToInt().coerceIn(1, 64)
        val w = bmp.width
        val h = bmp.height
        if (w < 2 || h < 2) return
        val px = IntArray(w * h)
        bmp.getPixels(px, 0, w, 0, 0, w, h)
        val a = IntArray(w * h); val rr = IntArray(w * h); val g = IntArray(w * h); val b = IntArray(w * h)
        for (i in px.indices) {
            val c = px[i]
            val al = c ushr 24
            a[i] = al
            rr[i] = ((c shr 16) and 0xFF) * al / 255
            g[i] = ((c shr 8) and 0xFF) * al / 255
            b[i] = (c and 0xFF) * al / 255
        }
        val tmp = IntArray(w * h)
        for (ch in arrayOf(a, rr, g, b)) repeat(3) {
            pass(ch, tmp, w, h, r, horizontal = true)
            pass(tmp, ch, w, h, r, horizontal = false)
        }
        for (i in px.indices) {
            val al = a[i].coerceIn(0, 255)
            px[i] = if (al == 0) 0 else (al shl 24) or
                ((rr[i] * 255 / al).coerceIn(0, 255) shl 16) or
                ((g[i] * 255 / al).coerceIn(0, 255) shl 8) or
                (b[i] * 255 / al).coerceIn(0, 255)
        }
        bmp.setPixels(px, 0, w, 0, 0, w, h)
    }

    /** One box pass along rows or columns, with edges clamped. */
    private fun pass(src: IntArray, dst: IntArray, w: Int, h: Int, r: Int, horizontal: Boolean) {
        val lines = if (horizontal) h else w
        val len = if (horizontal) w else h
        val step = if (horizontal) 1 else w
        val div = 2 * r + 1
        for (line in 0 until lines) {
            val start = if (horizontal) line * w else line
            var sum = 0
            for (k in -r..r) sum += src[start + k.coerceIn(0, len - 1) * step]
            for (i in 0 until len) {
                dst[start + i * step] = sum / div
                sum += src[start + (i + r + 1).coerceAtMost(len - 1) * step] - src[start + (i - r).coerceAtLeast(0) * step]
            }
        }
    }
}
