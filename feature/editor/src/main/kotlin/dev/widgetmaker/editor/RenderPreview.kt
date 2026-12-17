package dev.widgetmaker.editor

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import dev.widgetmaker.model.DataSnapshot
import dev.widgetmaker.model.Layer
import dev.widgetmaker.model.SampleData
import dev.widgetmaker.render.WidgetRenderer
import kotlin.math.min

/** One renderer instance for the UI thread. Compose draws through the same class as the widget host. */
val LocalRenderer = staticCompositionLocalOf { WidgetRenderer() }
/**
 * The live data, held in a [State] that is handed down once and never replaced. Only the screens
 * that read [LocalDataSnapshot.current] update when it changes; a plain composition local would
 * recompose everything below it once a second.
 */
val LocalLiveData = staticCompositionLocalOf<State<DataSnapshot>> { mutableStateOf(SampleData) }

object LocalDataSnapshot {
    val current: DataSnapshot
        @Composable @ReadOnlyComposable get() = LocalLiveData.current.value
}

/**
 * Draws [layer] scaled to fit, centered, for thumbnails such as the layer drawer, shape picker and
 * surface presets. It uses the real renderer, so every thumbnail matches what will be drawn.
 */
@Composable
fun LayerThumbnail(layer: Layer, modifier: Modifier = Modifier, padding: Float = 0.12f) {
    val renderer = LocalRenderer.current
    val data = LocalDataSnapshot.current
    val l = remember(layer) { layer }
    Canvas(modifier) {
        val fw = l.frame.width.coerceAtLeast(1f)
        val fh = l.frame.height.coerceAtLeast(1f)
        val avail = 1f - padding * 2f
        val s = min(size.width * avail / fw, size.height * avail / fh)
        drawIntoCanvas { c ->
            val n = c.nativeCanvas
            val save = n.save()
            n.translate((size.width - fw * s) / 2f, (size.height - fh * s) / 2f)
            n.scale(s, s)
            renderer.drawContent(n, l, data)
            n.restoreToCount(save)
        }
    }
}

/**
 * Widgets usually sit on a wallpaper, so layer thumbnails go on a fixed dark tile.
 * White text stays readable in both light and dark studio themes.
 */
val ThumbBackdrop = androidx.compose.ui.graphics.Color(0xFF2A2B33)
