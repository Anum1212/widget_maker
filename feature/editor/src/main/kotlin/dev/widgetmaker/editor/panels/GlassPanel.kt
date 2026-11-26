package dev.widgetmaker.editor.panels

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import dev.widgetmaker.editor.EditorViewModel
import dev.widgetmaker.model.Layer
import dev.widgetmaker.model.withBase
import kotlin.math.roundToInt

/**
 * The wallpaper the editor shows behind the widget, and ways to get the real one.
 * [image] is null while the editor only has a color gradient. [boxInWindow] is where the
 * wallpaper is drawn, so frosted layers can blur the matching piece.
 */
class WallpaperAccess(
    val image: android.graphics.Bitmap?,
    val boxInWindow: androidx.compose.ui.geometry.Rect,
    val needsPermission: Boolean,
    /** Which part of a wide wallpaper shows: 0 left, 0.5 middle, 1 right. */
    val alignX: Float,
    val setAlignX: (Float) -> Unit,
    val useMine: () -> Unit,
    val pickPhoto: () -> Unit,
)

val LocalWallpaperAccess = compositionLocalOf<WallpaperAccess?> { null }

/** Opacity, blur and frosted glass. Every kind of layer has this tab. */
@Composable
fun GlassTab(layer: Layer, vm: EditorViewModel) {
    val wp = LocalWallpaperAccess.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        LabeledSlider("Opacity", layer.opacity * 100f, 0f..100f, { o -> vm.editSelected("g-opacity") { it.withBase(opacity = o / 100f) } }, { "${it.roundToInt()}%" })
        LabeledSlider("Blur", layer.blur, 0f..40f, { b -> vm.editSelected("g-blur") { it.withBase(blur = b) } }, { if (it < 0.5f) "Sharp" else "${it.roundToInt()}" })
        LabeledSlider("Frost", layer.frost, 0f..40f, { f -> vm.editSelected("g-frost") { it.withBase(frost = f) } }, { if (it < 0.5f) "Off" else "${it.roundToInt()}" })
        Text(
            "Frost blurs whatever is behind this layer, the wallpaper and the layers underneath, like frosted glass. " +
                "A see-through fill on top tints it.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (layer is Layer.Shape) {
            FilledTonalButton(onClick = { vm.editSelected { liquidGlass(it as Layer.Shape) } }) { Text("Make it liquid glass") }
        }
        if (layer.frost > 0f && wp != null) {
            if (wp.image == null) {
                Text(
                    "To frost your real wallpaper, let the app see it, or pick a photo of it.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    FilledTonalButton(onClick = wp.useMine) { Text("Use my wallpaper") }
                    OutlinedButton(onClick = wp.pickPhoto) { Text("Pick a photo") }
                }
            } else {
                Text(
                    "On the home screen, tap the widget once after placing or moving it, so the glass lines up with your wallpaper.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text("Your home screen shows the wallpaper's", style = MaterialTheme.typography.labelLarge)
                Segmented(listOf(0f to "Left side", 0.5f to "Middle", 1f to "Right side"), wp.alignX, wp.setAlignX)
                Text(
                    "Wide wallpapers slide sideways on some home screens. Pick the part you see on the page with this widget.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** A frosted, see-through look: light milky fill, bright rim, soft inner glow and a gentle shadow. */
fun liquidGlass(s: Layer.Shape): Layer.Shape = dev.widgetmaker.model.Glass.frostedLook(s)
