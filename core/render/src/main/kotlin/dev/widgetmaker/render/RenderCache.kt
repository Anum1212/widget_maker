package dev.widgetmaker.render

import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.util.LruCache
import dev.widgetmaker.model.Fill
import dev.widgetmaker.model.Layer
import dev.widgetmaker.model.ShapeSpec

/**
 * Per-renderer caches, keyed by the immutable model values that produce each object. An edit
 * changes the key, so a stale entry is never reused, and old entries simply age out of the LRU.
 *
 * - Shape outlines, boolean ops included (`Path.op` is the most expensive step).
 * - Gradient shaders, including the mesh bitmap shader.
 * - Auto-fit font sizes (a binary search of text measurements).
 *
 * The objects belong to one renderer, so a renderer only shares them with itself. The editor
 * (main thread) and the widget host (background) each have their own renderer, so cached
 * Paths and Shaders never cross threads. Callers treat cached Paths as read-only.
 */
internal class RenderCache {
    private val paths = LruCache<Any, Path>(256)
    private val shaders = LruCache<Any, Shader>(128)
    private val fits = LruCache<Any, Float>(256)

    fun layerPath(layer: Layer.Shape): Path {
        val key = listOf(layer.shape, layer.frame.width, layer.frame.height, layer.booleanOps)
        return paths.get(key) ?: ShapePaths.forLayer(layer).also { paths.put(key, it) }
    }

    fun shapePath(spec: ShapeSpec, w: Float, h: Float): Path {
        val key = Triple(spec, w, h)
        return paths.get(key) ?: ShapePaths.build(spec, w, h).also { paths.put(key, it) }
    }

    /** Same result as [FillShaders.applyTo], with the shader reused between frames. */
    fun fill(paint: Paint, fill: Fill, w: Float, h: Float) {
        if (fill is Fill.Solid) {
            paint.shader = null
            paint.color = fill.color.value
            return
        }
        paint.color = 0xFFFFFFFF.toInt()
        val key = Triple(fill, w, h)
        paint.shader = shaders.get(key) ?: FillShaders.shader(fill, w, h)?.also { shaders.put(key, it) }
    }

    fun fitSize(key: Any, compute: () -> Float): Float = fits.get(key) ?: compute().also { fits.put(key, it) }

    private val icons = HashMap<String, Path?>()

    /** The icon parsed once from its SVG path data (24×24 grid). Null for an unknown key. */
    fun iconPath(key: String): Path? = icons.getOrPut(key) {
        dev.widgetmaker.model.IconSet[key]?.let { runCatching { androidx.core.graphics.PathParser.createPathFromPathData(it.pathData) }.getOrNull() }
    }

    private val art = HashMap<String, List<ArtShape>?>()

    /** An illustrated icon's pieces, built once. Null for a key that isn't an illustration. */
    fun artShapes(key: String): List<ArtShape>? = art.getOrPut(key) {
        dev.widgetmaker.model.ArtIcons[key]?.let { runCatching { ArtGeometry.build(it) }.getOrNull() }
    }

    private val glyphs = HashMap<Pair<String, Int>, List<ArtShape>>()

    /** A plain glyph as one styled piece in [color]. */
    fun glyphShapes(key: String, color: Int): List<ArtShape>? {
        val p = iconPath(key) ?: return null
        return glyphs.getOrPut(key to color) { ArtGeometry.glyph(p, color) }
    }
}
