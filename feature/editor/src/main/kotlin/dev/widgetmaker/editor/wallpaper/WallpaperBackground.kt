package dev.widgetmaker.editor.wallpaper

import android.Manifest
import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.graphics.drawable.BitmapDrawable
import android.net.Uri
import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import dev.widgetmaker.editor.WallpaperMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * What the editor shows behind the widget. Sources, best first:
 *  1. An image the user picked in the system photo picker (no permission needed), saved in app files.
 *  2. The real wallpaper. This needs READ_EXTERNAL_STORAGE on Android 8.1–12L and is blocked
 *     for ordinary apps on Android 13+.
 *  3. A gradient built from WallpaperColors, which needs no permission and matches the user's colors.
 */
class WallpaperSource(private val context: Context) {
    private val picked = File(context.filesDir, "preview_wallpaper.png")

    suspend fun load(): WallpaperImage = withContext(Dispatchers.IO) {
        if (picked.exists()) {
            android.graphics.BitmapFactory.decodeFile(picked.path)?.let { return@withContext WallpaperImage.Bitmap(it.asImageBitmap()) }
        }
        val wm = WallpaperManager.getInstance(context)
        try {
            @Suppress("MissingPermission")
            val d = wm.drawable
            if (d != null) {
                val bmp = (d as? BitmapDrawable)?.bitmap ?: d.toBitmap(d.intrinsicWidth.coerceIn(1, 1440), d.intrinsicHeight.coerceIn(1, 3200))
                return@withContext WallpaperImage.Bitmap(downscale(bmp).asImageBitmap())
            }
        } catch (_: SecurityException) {
            // Fall through to colors.
        } catch (_: RuntimeException) {
        }
        val colors = wm.getWallpaperColors(WallpaperManager.FLAG_SYSTEM)
        val list = listOfNotNull(colors?.primaryColor, colors?.secondaryColor, colors?.tertiaryColor).map { Color(it.toArgb()) }
        WallpaperImage.Gradient(list.ifEmpty { listOf(Color(0xFF2B1E5C), Color(0xFF0F4C5C), Color(0xFF1B1B2F)) }, needsPermission = needsPermission())
    }

    suspend fun savePicked(uri: Uri) = withContext(Dispatchers.IO) {
        val src = ImageDecoder.createSource(context.contentResolver, uri)
        val bmp = ImageDecoder.decodeBitmap(src) { dec, info, _ ->
            dec.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val s = 1440f / maxOf(info.size.width, info.size.height).coerceAtLeast(1)
            if (s < 1f) dec.setTargetSize((info.size.width * s).toInt(), (info.size.height * s).toInt())
        }
        picked.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    fun clearPicked() { picked.delete() }

    private fun needsPermission(): Boolean = Build.VERSION.SDK_INT <= Build.VERSION_CODES.S_V2

    private fun downscale(b: Bitmap): Bitmap {
        val max = 1440
        if (b.width <= max && b.height <= max) return b
        val s = max.toFloat() / maxOf(b.width, b.height)
        return Bitmap.createScaledBitmap(b, (b.width * s).toInt(), (b.height * s).toInt(), true)
    }

    companion object {
        val READ_PERMISSION = Manifest.permission.READ_EXTERNAL_STORAGE
    }
}

sealed interface WallpaperImage {
    data class Bitmap(val image: ImageBitmap) : WallpaperImage
    data class Gradient(val colors: List<Color>, val needsPermission: Boolean) : WallpaperImage
}

/** Call [reload] after the user picks an image or grants permission. */
class WallpaperController {
    var version by mutableIntStateOf(0)
        private set
    fun reload() { version++ }
}

@Composable
fun WallpaperBackground(mode: WallpaperMode, controller: WallpaperController, modifier: Modifier = Modifier, onLoaded: (WallpaperImage) -> Unit = {}) {
    val ctx = LocalContext.current
    val source = remember { WallpaperSource(ctx) }
    var image by remember { mutableStateOf<WallpaperImage?>(null) }
    LaunchedEffect(controller.version) { source.load().also { image = it; onLoaded(it) } }

    val blurRadius by animateDpAsState(if (mode == WallpaperMode.Blur) 24.dp else 0.dp, label = "blur")
    // Blur needs Android 12+. On older versions the dim is made stronger instead.
    val canBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val dim by animateColorAsState(
        when (mode) {
            WallpaperMode.Clear -> Color.Transparent
            WallpaperMode.Dim -> Color.Black.copy(alpha = 0.45f)
            WallpaperMode.Blur -> Color.Black.copy(alpha = if (canBlur) 0.2f else 0.55f)
        },
        label = "dim",
    )
    Box(modifier.fillMaxSize().background(Color.Black)) {
        val m = Modifier.fillMaxSize().let { if (canBlur && blurRadius > 0.dp) it.blur(blurRadius) else it }
        when (val img = image) {
            is WallpaperImage.Bitmap -> Image(img.image, contentDescription = null, contentScale = ContentScale.Crop, modifier = m)
            is WallpaperImage.Gradient -> Box(m.background(Brush.linearGradient(img.colors.let { if (it.size == 1) it + it else it })))
            null -> Unit
        }
        Box(Modifier.fillMaxSize().background(dim))
    }
}
