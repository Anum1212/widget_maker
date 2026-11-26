package dev.widgetmaker.editor.panels

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import dev.widgetmaker.editor.EditorState
import dev.widgetmaker.editor.EditorViewModel
import dev.widgetmaker.editor.LayerThumbnail
import dev.widgetmaker.model.Argb
import dev.widgetmaker.model.BatteryField
import dev.widgetmaker.model.CornerRadii
import dev.widgetmaker.model.LiveImage
import dev.widgetmaker.model.DataRef
import dev.widgetmaker.model.Fill
import dev.widgetmaker.model.FillDirection
import dev.widgetmaker.model.ImageFit
import dev.widgetmaker.model.Layer
import dev.widgetmaker.model.ProgressStyle
import dev.widgetmaker.model.ShapeSpec
import dev.widgetmaker.model.WeatherField
import dev.widgetmaker.model.geometry.Frame
import dev.widgetmaker.model.label
import kotlin.math.min
import kotlin.math.roundToInt

internal val MaskChoices: List<Pair<String, ShapeSpec?>> = listOf(
    "None" to null,
    "Rounded" to ShapeSpec.Rectangle(CornerRadii.all(12f)),
    "Circle" to ShapeSpec.Ellipse,
    "Squircle" to ShapeSpec.Squircle(),
    "Pill" to ShapeSpec.Pill,
    "Hexagon" to ShapeSpec.Polygon(6, 4f),
    "Star" to ShapeSpec.Star(5, 0.5f, 2f),
    "Arch" to ShapeSpec.Arch(),
    "Blob" to ShapeSpec.Blob(seed = 3),
    "Cookie" to ShapeSpec.Cookie(),
)

/** Thumbnail row of shapes for "Fit Inside Shape". */
@Composable
fun MaskPicker(selected: ShapeSpec?, includeNone: Boolean = true, onPick: (ShapeSpec?) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Fit Inside Shape", style = MaterialTheme.typography.labelLarge)
        InfoTip("Fit Inside Shape", "Trims this layer to the shape you pick, the way a photo fits a frame.") {
            drawRect(Color(0xFF4F8CFF).copy(alpha = 0.25f), Offset(size.width * 0.2f, 4f), Size(size.width * 0.6f, size.height - 8f))
            drawCircle(Color(0xFF4F8CFF), size.height * 0.38f, Offset(size.width / 2f, size.height / 2f))
        }
    }
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(MaskChoices.filter { includeNone || it.second != null }) { (name, spec) ->
            val isSel = if (spec == null) selected == null else selected != null && selected::class == spec::class
            ThumbnailTile(name, isSel, { onPick(spec) }, size = 56.dp) {
                if (spec == null) Text("—", style = MaterialTheme.typography.titleMedium)
                else LayerThumbnail(Layer.Shape(id = "m", frame = Frame(0f, 0f, 40f, 40f), shape = spec, fill = Fill.Solid(Argb.hex(0xFF4F8CFF))), Modifier.fillMaxSize(), padding = 0.2f)
            }
        }
    }
}

// ---- Image -----------------------------------------------------------------------------------

enum class ImageTab(val label: String) { Image("Image"), Shape("Shape"), Size("Size") }

@Composable
fun ImagePanel(layer: Layer.Image, tab: ImageTab, state: EditorState, vm: EditorViewModel) {
    val replace = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> uri?.let(vm::replaceSelectedImage) }
    when (tab) {
        ImageTab.Image -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Picture", style = MaterialTheme.typography.labelLarge)
            Segmented(listOf<Pair<LiveImage?, String>>(null to "Your photo", LiveImage.AlbumArt to "Album art"), layer.live) { live ->
                vm.editSelected { (it as Layer.Image).copy(live = live) }
            }
            if (layer.live == LiveImage.AlbumArt) Text(
                "Shows the cover of the song that's playing (needs music access). " +
                    if (layer.assetId.isBlank()) "While nothing plays it shows a music note, or a photo you pick." else "While nothing plays it shows your photo.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FilledTonalButton(onClick = { replace.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                Text(if (layer.live != null && layer.assetId.isBlank()) "Pick a photo for when nothing plays" else "Replace photo")
            }
            Text("How it fills its box", style = MaterialTheme.typography.labelLarge)
            Segmented(listOf(ImageFit.Cover to "Fill", ImageFit.Contain to "Fit", ImageFit.Stretch to "Stretch"), layer.fit) { f ->
                vm.editSelected { (it as Layer.Image).copy(fit = f) }
            }
            LabeledSlider("Opacity", layer.opacity * 100f, 0f..100f, { o -> vm.editSelected("opacity") { (it as Layer.Image).copy(opacity = o / 100f) } }, { "${it.roundToInt()}%" })
            MoreOptions("img-adjust-${layer.id}") {
                AdjustControls(layer.adjust) { a, k -> vm.editSelected("adj-$k") { (it as Layer.Image).copy(adjust = a) } }
            }
        }
        ImageTab.Shape -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            MaskPicker(layer.mask) { m -> vm.editSelected { (it as Layer.Image).copy(mask = m) } }
            if (layer.mask == null) {
                val maxR = min(layer.frame.width, layer.frame.height) / 2f
                LabeledSlider("Corner roundness", layer.cornerRadii.max, 0f..maxR, { r -> vm.editSelected("imgr") { (it as Layer.Image).copy(cornerRadii = CornerRadii.all(r)) } })
            }
        }
        ImageTab.Size -> SizeTab(layer, state.project, vm)
    }
}

// ---- Progress --------------------------------------------------------------------------------

enum class ProgressTab(val label: String) { Data("Data"), Style("Style"), Color("Color"), Size("Size") }

private val ProgressSources = listOf<DataRef>(
    DataRef.Battery(BatteryField.Percent),
    DataRef.Weather(WeatherField.Temperature),
    DataRef.Weather(WeatherField.High),
    DataRef.Steps,
)

@Composable
fun ProgressPanel(layer: Layer.Progress, tab: ProgressTab, state: EditorState, vm: EditorViewModel) {
    fun edit(k: String?, f: (Layer.Progress) -> Layer.Progress) = vm.editSelected(k) { f(it as Layer.Progress) }
    when (tab) {
        ProgressTab.Data -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Fills with", style = MaterialTheme.typography.labelLarge)
            Segmented(ProgressSources.map { it to it.label }, layer.source) { src ->
                edit(null) {
                    val (lo, hi) = when (src) { is DataRef.Battery -> 0f to 100f; DataRef.Steps -> 0f to 10000f; else -> -10f to 40f }
                    it.copy(source = src, min = lo, max = hi)
                }
            }
            LabeledSlider("Empty at", layer.min, -50f..100f, { v -> edit("min") { it.copy(min = v.coerceAtMost(it.max - 1f)) } })
            LabeledSlider("Full at", layer.max, -40f..(if (layer.source == DataRef.Steps) 30000f else 150f), { v -> edit("max") { it.copy(max = v.coerceAtLeast(it.min + 1f)) } })
        }
        ProgressTab.Style -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Segmented(listOf(false to "Bar", true to "Ring"), layer.style is ProgressStyle.Ring) { ring ->
                edit(null) { it.copy(style = if (ring) ProgressStyle.Ring() else ProgressStyle.Bar()) }
            }
            when (val s = layer.style) {
                is ProgressStyle.Bar -> {
                    Segmented(
                        listOf(FillDirection.LeftToRight to "→", FillDirection.RightToLeft to "←", FillDirection.BottomToTop to "↑", FillDirection.TopToBottom to "↓"),
                        s.direction,
                    ) { d -> edit(null) { it.copy(style = s.copy(direction = d)) } }
                    Text("The bar fills this shape", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(MaskChoices.mapNotNull { (n, sp) -> sp?.let { n to it } }) { (name, spec) ->
                            ThumbnailTile(name, layer.shape::class == spec::class, { edit(null) { it.copy(shape = spec) } }, size = 56.dp) {
                                LayerThumbnail(
                                    layer.copy(id = "p", frame = Frame(0f, 0f, 48f, 48f), shape = spec, rules = emptyList(), style = s),
                                    Modifier.fillMaxSize(), padding = 0.15f,
                                )
                            }
                        }
                    }
                }
                is ProgressStyle.Ring -> {
                    val maxT = min(layer.frame.width, layer.frame.height) / 2f
                    LabeledSlider("Thickness", s.thickness, 1f..maxT.coerceAtLeast(2f), { v -> edit("thick") { it.copy(style = s.copy(thickness = v)) } })
                    LabeledSlider("Arc length", s.sweep, 30f..360f, { v ->
                        // Shorter arcs open at the bottom, like a gauge.
                        edit("sweep") { it.copy(style = if (v >= 359f) s.copy(sweep = 360f, startAngle = -90f) else s.copy(sweep = v, startAngle = 90f + (360f - v) / 2f)) }
                    }, { "${it.roundToInt()}°" })
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Rounded ends", style = MaterialTheme.typography.labelLarge)
                        Spacer(Modifier.weight(1f))
                        Switch(s.roundCaps, { on -> edit(null) { it.copy(style = s.copy(roundCaps = on)) } })
                    }
                }
            }
        }
        ProgressTab.Color -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Filled part", style = MaterialTheme.typography.labelLarge)
            FillEditor(layer.fill) { f, k -> edit("pfill-$k") { it.copy(fill = f) } }
            MoreOptions("track-${layer.id}") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Empty part", style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = { edit(null) { it.copy(track = if (it.track == null) Fill.Solid(Argb.hex(0x33FFFFFF)) else null) } }) {
                        Text(if (layer.track == null) "Show" else "Hide")
                    }
                }
                if (layer.track != null) FillEditor(layer.track) { f, k -> edit("ptrack-$k") { it.copy(track = f) } }
            }
        }
        ProgressTab.Size -> SizeTab(layer, state.project, vm)
    }
}
