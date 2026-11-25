package dev.widgetmaker.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.graphics.Typeface
import android.net.Uri
import android.provider.OpenableColumns
import dev.widgetmaker.editor.AssetImporter
import dev.widgetmaker.editor.ImportedImage
import dev.widgetmaker.model.Asset
import dev.widgetmaker.model.AssetKind
import dev.widgetmaker.model.newId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Stores imported images and fonts as `<assetId>.<ext>` in app-private storage. The editor and
 * the widget read them through FileRenderAssets. Milestone 5 bundles them into .zip exports.
 */
class AssetRepository(private val context: Context) : AssetImporter {
    private val dir = assetsDir(context)

    override suspend fun importImage(uri: Uri): ImportedImage? = withContext(Dispatchers.IO) {
        runCatching {
            val bmp = ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { dec, info, _ ->
                dec.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val s = MAX_IMAGE_SIDE.toFloat() / maxOf(info.size.width, info.size.height)
                if (s < 1f) dec.setTargetSize((info.size.width * s).toInt(), (info.size.height * s).toInt())
            }
            val id = newId()
            val (ext, format, quality) = if (bmp.hasAlpha()) Triple("png", Bitmap.CompressFormat.PNG, 100) else Triple("jpg", Bitmap.CompressFormat.JPEG, 92)
            val file = File(dir, "$id.$ext")
            file.outputStream().use { bmp.compress(format, quality, it) }
            ImportedImage(Asset(id, AssetKind.Image, "images/${file.name}", displayName(uri) ?: file.name), bmp.width, bmp.height)
        }.getOrNull()
    }

    override suspend fun importFont(uri: Uri): Asset? = withContext(Dispatchers.IO) {
        val name = displayName(uri) ?: "font.ttf"
        val ext = name.substringAfterLast('.', "ttf").lowercase().takeIf { it == "ttf" || it == "otf" } ?: "ttf"
        val id = newId()
        val file = File(dir, "$id.$ext")
        val copied = runCatching {
            context.contentResolver.openInputStream(uri)?.use { input -> file.outputStream().use { input.copyTo(it) } } != null
        }.getOrDefault(false)
        // Typeface.Builder.build() returns null when the file isn't a usable font.
        if (!copied || runCatching { Typeface.Builder(file).build() }.getOrNull() == null) {
            file.delete()
            return@withContext null
        }
        Asset(id, AssetKind.Font, "fonts/${file.name}", name.substringBeforeLast('.'))
    }

    private fun displayName(uri: Uri): String? =
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }

    companion object {
        private const val MAX_IMAGE_SIDE = 2048
        fun assetsDir(context: Context) = File(context.filesDir, "projects/assets").apply { mkdirs() }
    }
}
