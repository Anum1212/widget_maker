package dev.widgetmaker.render

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Typeface
import android.util.LruCache
import dev.widgetmaker.model.LiveImage
import java.io.File

/**
 * Loads imported fonts and images from [dir]. Each asset is stored as `<assetId>.<ext>`.
 * The editor and the widget host both use this class, so imported assets render the same in both.
 */
class FileRenderAssets(
    private val dir: File,
    /** Supplies album art and other pictures from the phone. */
    private val live: (LiveImage) -> Bitmap? = { null },
) : DefaultRenderAssets() {
    override fun liveImage(kind: LiveImage): Bitmap? = live(kind)

    private val images = object : LruCache<String, Bitmap>(32 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.allocationByteCount
    }

    fun fileFor(assetId: String): File? = dir.listFiles()?.firstOrNull { it.nameWithoutExtension == assetId }

    override fun loadAsset(assetId: String): Typeface? =
        fileFor(assetId)?.let { f -> runCatching { Typeface.Builder(f).build() }.getOrNull() }

    // Default (non-hardware) config, so the bitmap can also be drawn into the widget's software canvas.
    override fun image(assetId: String): Bitmap? =
        images.get(assetId) ?: fileFor(assetId)?.let { BitmapFactory.decodeFile(it.path) }?.also { images.put(assetId, it) }
}
