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
import dev.widgetmaker.model.ProgressPattern
import dev.widgetmaker.model.Gauge
import dev.widgetmaker.model.GaugeSource
import dev.widgetmaker.model.CountdownEvent
import dev.widgetmaker.model.CountdownField
import dev.widgetmaker.model.Countdowns
import dev.widgetmaker.model.hasLevels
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

private val ProgressSources = listOf<Pair<DataRef, String>>(
    DataRef.Battery(BatteryField.Percent) to "Battery",
    DataRef.Weather(WeatherField.Temperature) to "Temp",
    DataRef.Weather(WeatherField.High) to "High",
    DataRef.Steps to "Steps",
    DataRef.Sun(dev.widgetmaker.model.SunField.DayProgress) to "Daylight",
    DataRef.Time("HH:mm") to "Time of day",
    DataRef.Device(dev.widgetmaker.model.DeviceField.RamPercent) to "RAM",
    DataRef.Device(dev.widgetmaker.model.DeviceField.StoragePercent) to "Storage",
    DataRef.Device(dev.widgetmaker.model.DeviceField.BtBattery) to "Earbuds",
    DataRef.Device(dev.widgetmaker.model.DeviceField.MediaVolume) to "Media vol",
    DataRef.Device(dev.widgetmaker.model.DeviceField.RingVolume) to "Ring vol",
    DataRef.Device(dev.widgetmaker.model.DeviceField.Brightness) to "Brightness",
    DataRef.Device(dev.widgetmaker.model.DeviceField.WaterPercent) to "Water",
    DataRef.Device(dev.widgetmaker.model.DeviceField.ScreenShare) to "Screen time",
)

@Composable
fun ProgressPanel(layer: Layer.Progress, tab: ProgressTab, state: EditorState, vm: EditorViewModel) {
    fun edit(k: String?, f: (Layer.Progress) -> Layer.Progress) = vm.editSelected(k) { f(it as Layer.Progress) }
    when (tab) {
        ProgressTab.Data -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Fills with", style = MaterialTheme.typography.labelLarge)
            ProgressSources.chunked(3).forEach { row ->
                Segmented(row, layer.source) { src ->
                    edit(null) {
                        val from = GaugeSource.of(it.source)
                        val to = GaugeSource.of(src)
                        // A gauge source moves its color-by-level rules along with it.
                        if (from != null && to != null) return@edit Gauge.retargetLayer(it, from, to) as Layer.Progress
                        val (lo, hi) = when (src) {
                            is DataRef.Battery, is DataRef.Sun, is DataRef.Device -> 0f to 100f
                            DataRef.Steps -> 0f to 10000f
                            is DataRef.Time -> 0f to 24f
                            else -> -10f to 40f
                        }
                        it.copy(source = src, min = lo, max = hi)
                    }
                }
            }
            // Or a countdown to an event: days fill from now to the day, hours over a day, minutes over an hour.
            val cd = layer.source as? DataRef.Countdown
            Text("Or count down to an event", style = MaterialTheme.typography.labelLarge)
            Segmented(listOf<Pair<CountdownField?, String>>(CountdownField.Days to "Days", CountdownField.Hours to "Hours", CountdownField.Minutes to "Minutes"), cd?.field) { f ->
                if (f != null) edit(null) {
                    val e = cd?.event ?: Countdowns.events(state.project).firstOrNull() ?: CountdownEvent.newYear()
                    val (lo, hi) = Countdowns.range(f, e)
                    it.copy(source = DataRef.Countdown(e, f), min = lo, max = hi, rules = it.rules.filterNot { r -> r.id.startsWith("lvl-") })
                }
            }
            if (cd != null) {
                dev.widgetmaker.editor.text.CountdownEventEditor(cd.event) { e -> vm.editProject("countdown") { Countdowns.move(it, cd.event, e) } }
            }
            LabeledSlider("Empty at", layer.min, -50f..100f, { v -> edit("min") { it.copy(min = v.coerceAtMost(it.max - 1f)) } })
            LabeledSlider("Full at", layer.max, -40f..(if (layer.source == DataRef.Steps) 30000f else 150f), { v -> edit("max") { it.copy(max = v.coerceAtLeast(it.min + 1f)) } })
        }
        ProgressTab.Style -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Segmented(listOf(0 to "Bar", 1 to "Line", 2 to "Ring", 3 to "Half"), styleKind(layer.style)) { k ->
                edit(null) {
                    val t = min(it.frame.width, it.frame.height)
                    it.copy(
                        style = when (k) {
                            0 -> ProgressStyle.Bar()
                            1 -> ProgressStyle.Line(thickness = (it.frame.height / 2f).coerceIn(2f, 12f))
                            2 -> ProgressStyle.Ring(thickness = (t / 8f).coerceAtLeast(2f))
                            else -> ProgressStyle.Ring(thickness = (t / 8f).coerceAtLeast(2f), startAngle = 180f, sweep = 180f)
                        },
                    )
                }
            }
            when (val s = layer.style) {
                is ProgressStyle.Hourglass -> LabeledSlider("Waist", s.neck, 0.03f..0.2f, { v -> edit("neck") { it.copy(style = s.copy(neck = v)) } }, { "${(it * 100).roundToInt()}%" })
                is ProgressStyle.Bar -> {
                    Segmented(
                        listOf(FillDirection.LeftToRight to "→", FillDirection.RightToLeft to "←", FillDirection.BottomToTop to "↑", FillDirection.TopToBottom to "↓"),
                        s.direction,
                    ) { d -> edit(null) { it.copy(style = s.copy(direction = d)) } }
                    PatternPicker(s.pattern, s.count, 2..40) { p, n -> edit(if (p == s.pattern) "count" else null) { it.copy(style = s.copy(pattern = p, count = n)) } }
                    if (s.pattern != ProgressPattern.Solid) {
                        LabeledSlider("Space between", s.gap, 0f..20f, { v -> edit("gap") { it.copy(style = s.copy(gap = v)) } })
                    } else {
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
                }
                is ProgressStyle.Line -> {
                    LabeledSlider("Thickness", s.thickness, 1f..layer.frame.height.coerceAtLeast(2f), { v -> edit("thick") { it.copy(style = s.copy(thickness = v)) } })
                    PatternPicker(s.pattern, s.count, 2..60) { p, n -> edit(if (p == s.pattern) "count" else null) { it.copy(style = s.copy(pattern = p, count = n)) } }
                    // Curvy: how far it swings, and how many waves fit across.
                    LabeledSlider("Wave height", s.wave, 0f..(layer.frame.height / 2f).coerceAtLeast(1f), { v -> edit("wave") { it.copy(style = s.copy(wave = v)) } })
                    if (s.wave > 0f) LabeledSlider("Waves", s.waves, 1f..16f, { v -> edit("waves") { it.copy(style = s.copy(waves = v)) } }, { "%.1f".format(it) })
                    Toggle("Rounded ends", s.roundCaps) { on -> edit(null) { it.copy(style = s.copy(roundCaps = on)) } }
                    Toggle("Dot at the end", s.knob > 0f) { on -> edit(null) { it.copy(style = s.copy(knob = if (on) (s.thickness * 2.2f).coerceAtLeast(10f) else 0f)) } }
                    if (s.knob > 0f) {
                        LabeledSlider("Dot size", s.knob, 4f..layer.frame.height.coerceAtLeast(8f), { v -> edit("knob") { it.copy(style = s.copy(knob = v)) } })
                        Text("Dot color", style = MaterialTheme.typography.labelLarge)
                        FillEditor(s.knobFill ?: layer.fill) { f, k -> edit("kfill-$k") { it.copy(style = s.copy(knobFill = f)) } }
                    }
                }
                is ProgressStyle.Ring -> {
                    val maxT = min(layer.frame.width, layer.frame.height) / 2f
                    LabeledSlider("Thickness", s.thickness, 1f..maxT.coerceAtLeast(2f), { v -> edit("thick") { it.copy(style = s.copy(thickness = v)) } })
                    PatternPicker(s.pattern, s.count, 4..90) { p, n -> edit(if (p == s.pattern) "count" else null) { it.copy(style = s.copy(pattern = p, count = n)) } }
                    LabeledSlider("Ripple", s.wave, 0f..(maxT / 2f).coerceAtLeast(1f), { v -> edit("wave") { it.copy(style = s.copy(wave = v)) } })
                    if (s.wave > 0f) LabeledSlider("Ripples", s.waves, 3f..40f, { v -> edit("waves") { it.copy(style = s.copy(waves = v.roundToInt().toFloat())) } })
                    LabeledSlider("Arc length", s.sweep, 30f..360f, { v ->
                        // Shorter arcs open at the bottom, like a gauge.
                        edit("sweep") { it.copy(style = if (v >= 359f) s.copy(sweep = 360f, startAngle = -90f) else s.copy(sweep = v, startAngle = 90f + (360f - v) / 2f)) }
                    }, { "${it.roundToInt()}°" })
                    if (s.sweep < 359f) {
                        // Where the arc starts, clockwise from the right: 90° is the bottom, 180° the left, 270° the top.
                        LabeledSlider("Start", ((s.startAngle % 360f) + 360f) % 360f, 0f..359f, { v -> edit("start") { it.copy(style = s.copy(startAngle = v)) } }, { "${it.roundToInt()}°" })
                    }
                    Toggle("Rounded ends", s.roundCaps) { on -> edit(null) { it.copy(style = s.copy(roundCaps = on)) } }
                    // A dot riding the end of the filled part, like the sun on a daylight arc.
                    Toggle("Dot at the end", s.knob > 0f) { on -> edit(null) { it.copy(style = s.copy(knob = if (on) (s.thickness * 2.5f).coerceAtLeast(10f) else 0f)) } }
                    if (s.knob > 0f) {
                        LabeledSlider("Dot size", s.knob, 4f..maxT.coerceAtLeast(8f), { v -> edit("knob") { it.copy(style = s.copy(knob = v)) } })
                        Text("Dot color", style = MaterialTheme.typography.labelLarge)
                        FillEditor(s.knobFill ?: layer.fill) { f, k -> edit("kfill-$k") { it.copy(style = s.copy(knobFill = f)) } }
                    }
                }
            }
            // Neon: a soft halo in the fill color around the lit part.
            LabeledSlider("Glow", layer.glow, 0f..24f, { v -> edit("glow") { it.copy(glow = v) } })
        }
        ProgressTab.Color -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            GaugeSource.of(layer.source)?.let { src ->
                // Traffic-light colors that follow the value. For RAM, storage and heat, high is the bad end.
                Toggle("Color by level", layer.hasLevels) { on ->
                    edit(null) {
                        val kept = it.rules.filterNot { r -> r.id.startsWith("lvl-") }
                        if (!on) it.copy(rules = kept)
                        else it.copy(
                            fill = Fill.Solid(Argb.hex(if (src.higherIsBetter) Gauge.RED else Gauge.GREEN)),
                            rules = kept + Gauge.levelRules(src, top = if (src.higherIsBetter) Gauge.GREEN else Gauge.RED),
                        )
                    }
                }
                if (layer.hasLevels) Text(
                    if (src.higherIsBetter) "Red under 40 %, orange from 40 %, green above 75 %. Change the colors in Rules."
                    else "Green under 40 %, orange from 40 %, red above 75 %. Change the colors in Rules.",
                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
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

private fun styleKind(s: ProgressStyle) = when (s) {
    is ProgressStyle.Bar -> 0
    is ProgressStyle.Line -> 1
    is ProgressStyle.Ring -> if (s.sweep >= 359f) 2 else 3
    is ProgressStyle.Hourglass -> -1
}

@Composable
private fun Toggle(label: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.labelLarge)
        Spacer(Modifier.weight(1f))
        Switch(on, onChange)
    }
}

/** Solid, dashes or dots, and how many pieces when it isn't solid. */
@Composable
private fun PatternPicker(pattern: ProgressPattern, count: Int, range: IntRange, onChange: (ProgressPattern, Int) -> Unit) {
    Segmented(ProgressPattern.entries.map { it to it.label }, pattern) { p -> onChange(p, count) }
    if (pattern != ProgressPattern.Solid) {
        LabeledSlider("Pieces", count.toFloat(), range.first.toFloat()..range.last.toFloat(), { v -> onChange(pattern, v.roundToInt()) })
    }
}
