package dev.widgetmaker.editor.panels

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.widgetmaker.editor.EditorState
import dev.widgetmaker.editor.EditorViewModel
import dev.widgetmaker.editor.LayerThumbnail
import dev.widgetmaker.editor.ThumbBackdrop
import dev.widgetmaker.model.ClockHand
import dev.widgetmaker.model.ElementCategory
import dev.widgetmaker.model.Elements
import dev.widgetmaker.model.ArtIcons
import dev.widgetmaker.model.IconSet
import dev.widgetmaker.model.IconStyle
import dev.widgetmaker.model.iconStyle
import dev.widgetmaker.model.withIconStyle
import dev.widgetmaker.model.Layer
import dev.widgetmaker.model.geometry.Frame

private val Hints = mapOf(
    ElementCategory.Time to "Each part of the time is its own element. Tap one on the canvas, then its chip, to switch format (12/24-hour, 2 digits, a single digit…).",
    ElementCategory.Date to "Weekday, day, month and year come in full, short and first-letter forms. Change them from the chip after adding.",
    ElementCategory.Sound to "Media volume, ring volume and brightness as a number, bar, tall bar, ring or half ring. − and + buttons change the volume; the mode icon follows sound, vibrate or silent and changes it when tapped.",
    ElementCategory.Music to "Buttons control whichever app is playing. Play / pause swaps its icon while music plays.",
    ElementCategory.System to "Tiles turn red while the setting is on, and open its settings when tapped.",
    ElementCategory.Clock to "Drop the face, dots, numbers and hands. They're all the same size, so they line up in the middle.",
    ElementCategory.Art to "Illustrations in seven styles. The weather pictures change with the sky (and night). Restyle any icon from its Style tab.",
    ElementCategory.Icons to "Plain icons. Give one a tap action with ☝ to make your own button.",
)

/** One category of ready-made elements, each previewed by the real renderer. */
@Composable
fun ElementRow(category: ElementCategory, vm: EditorViewModel) {
    // Built once per category so the previews don't regenerate ids on every frame.
    val items = remember(category) { Elements.inCategory(category).map { it to it.build() } }
    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        items(items, key = { it.first.key }) { (element, preview) ->
            ThumbnailTile(element.label, false, { vm.addLayer(element.build()) }) {
                Box(Modifier.fillMaxSize().background(ThumbBackdrop)) {
                    LayerThumbnail(preview, Modifier.fillMaxSize(), padding = 0.14f)
                }
            }
        }
    }
    Hints[category]?.let {
        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 10.dp))
    }
}

// ---- Icon layers ------------------------------------------------------------------------------

enum class IconTab(val label: String) { Style("Style"), Icon("Icon"), Color("Color"), Size("Size") }

/** Light surface behind Neumorphic previews, which only read on a matching light background. */
private val SoftSurface = androidx.compose.ui.graphics.Color(0xFFE6EBF1)

/**
 * The seven icon styles, each previewed on [layer] itself (an icon, or a group of icons such as
 * the weather picture). Tapping one restyles every icon in it; shapes and colors stay.
 */
@Composable
fun IconStylePicker(layer: Layer, vm: EditorViewModel) {
    val current = layer.iconStyle()
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Icon style", style = MaterialTheme.typography.labelLarge)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(IconStyle.entries) { s ->
                val preview = remember(layer, s) { layer.withIconStyle(s) }
                ThumbnailTile(s.label, s == current, { vm.editSelected("icon-style") { it.withIconStyle(s) } }) {
                    Box(Modifier.fillMaxSize().background(if (s == IconStyle.Neumorphic) SoftSurface else ThumbBackdrop)) {
                        LayerThumbnail(preview, Modifier.fillMaxSize(), padding = 0.16f)
                    }
                }
            }
        }
        Text(
            "The shape stays the same. Line art and Duotone draw in the icon's color; Neumorphic uses it as the surface, so put it on a card of the same color.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun IconPanel(layer: Layer.Icon, tab: IconTab, state: EditorState, vm: EditorViewModel) {
    when (tab) {
        IconTab.Style -> IconStylePicker(layer, vm)
        IconTab.Icon -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Illustrations", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                (ArtIcons.all + ArtIcons.orbs + ArtIcons.sea).forEach { a ->
                    ThumbnailTile(a.label, a.key == layer.icon, { vm.editSelected { (it as Layer.Icon).copy(icon = a.key) } }, size = 52.dp) {
                        Box(Modifier.fillMaxSize().background(if (layer.style == IconStyle.Neumorphic) SoftSurface else ThumbBackdrop)) {
                            LayerThumbnail(Layer.Icon(id = "a-${a.key}", frame = Frame(0f, 0f, 64f, 64f), icon = a.key, style = layer.style, fill = layer.fill), Modifier.fillMaxSize(), padding = 0.14f)
                        }
                    }
                }
            }
            Text("Symbols", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                IconSet.all.forEach { ic ->
                    ThumbnailTile(ic.label, ic.key == layer.icon, { vm.editSelected { (it as Layer.Icon).copy(icon = ic.key) } }, size = 52.dp) {
                        Box(Modifier.fillMaxSize().background(ThumbBackdrop)) {
                            LayerThumbnail(Layer.Icon(id = "i-${ic.key}", frame = Frame(0f, 0f, 24f, 24f), icon = ic.key), Modifier.fillMaxSize(), padding = 0.22f)
                        }
                    }
                }
            }
        }
        IconTab.Color -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (ArtIcons[layer.icon] != null) Text(
                "Illustrations keep their own colors in Flat, Clay, Paper cut and 3D. This color is the ink for Line art and Duotone, and the surface for Neumorphic.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FillEditor(layer.fill) { f, k -> vm.editSelected("icon-$k") { (it as Layer.Icon).copy(fill = f) } }
        }
        IconTab.Size -> SizeTab(layer, state.project, vm)
    }
}

// ---- Clock hands -----------------------------------------------------------------------------

/** For groups: make the whole group turn like an hour, minute or second hand. */
@Composable
fun ClockHandPicker(group: Layer.Group, vm: EditorViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        androidx.compose.foundation.layout.Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Text("Turns like a clock hand", style = MaterialTheme.typography.labelLarge)
            InfoTip("Clock hand", "The group spins around its center with the time. Draw the hand pointing up from the middle of the group.")
        }
        Segmented(
            listOf<Pair<ClockHand?, String>>(null to "No", ClockHand.Hour to "Hour", ClockHand.Minute to "Minute", ClockHand.Second to "Second"),
            group.spin,
        ) { h -> vm.editSelected { (it as Layer.Group).copy(spin = h) } }
    }
}

/** For groups: turn the group into a flip-clock card that flips over when what it shows changes. */
@Composable
fun FlipPicker(group: Layer.Group, vm: EditorViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        androidx.compose.foundation.layout.Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Text("Flips when it changes", style = MaterialTheme.typography.labelLarge)
            InfoTip("Flip card", "When the time or other data in this group changes, the top half folds down at the group's middle and the new value flips into place, like a flip clock. Works on the home screen too.")
        }
        Segmented(listOf(false to "No", true to "Flip card"), group.flip) { on ->
            vm.editSelected { (it as Layer.Group).copy(flip = on) }
            if (on) vm.previewFlip()
        }
        if (group.flip) androidx.compose.material3.FilledTonalButton(onClick = vm::previewFlip) { Text("Preview flip") }
    }
}

// ---- Month calendar --------------------------------------------------------------------------

enum class MonthTab(val label: String) { Style("Style"), Colors("Colors"), Size("Size") }

@Composable
fun MonthPanel(layer: Layer.MonthGrid, tab: MonthTab, state: EditorState, vm: EditorViewModel) {
    fun edit(k: String?, f: (Layer.MonthGrid) -> Layer.MonthGrid) = vm.editSelected(k) { f(it as Layer.MonthGrid) }
    when (tab) {
        MonthTab.Style -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Week starts on", style = MaterialTheme.typography.labelLarge)
            Segmented(listOf(dev.widgetmaker.model.WeekStart.Sunday to "Sunday", dev.widgetmaker.model.WeekStart.Monday to "Monday"), layer.weekStart) { w -> edit(null) { it.copy(weekStart = w) } }
            Segmented(listOf(true to "Show S M T W", false to "Days only"), layer.showHeader) { h -> edit(null) { it.copy(showHeader = h) } }
            LabeledSlider("Text size", layer.textScale * 100f, 25f..85f, { v -> edit("tscale") { it.copy(textScale = v / 100f) } }, { "${it.toInt()}%" })
            LabeledSlider("Weight", layer.weight.toFloat(), 100f..900f, { w -> edit("mweight") { it.copy(weight = (w / 100f).toInt() * 100) } })
        }
        MonthTab.Colors -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Days", style = MaterialTheme.typography.labelLarge)
            SwatchRow(layer.textFill.primaryColor(), { c -> edit("mtext") { it.copy(textFill = dev.widgetmaker.model.Fill.Solid(c.toArgb32())) } })
            Text("Weekday letters", style = MaterialTheme.typography.labelLarge)
            SwatchRow(layer.headerFill.primaryColor(), { c -> edit("mhead") { it.copy(headerFill = dev.widgetmaker.model.Fill.Solid(c.toArgb32())) } })
            Text("Today's circle", style = MaterialTheme.typography.labelLarge)
            SwatchRow(layer.todayFill.primaryColor(), { c -> edit("mtoday") { it.copy(todayFill = dev.widgetmaker.model.Fill.Solid(c.toArgb32())) } })
            Text("Today's number", style = MaterialTheme.typography.labelLarge)
            SwatchRow(layer.todayTextFill.primaryColor(), { c -> edit("mtodaytext") { it.copy(todayTextFill = dev.widgetmaker.model.Fill.Solid(c.toArgb32())) } })
        }
        MonthTab.Size -> SizeTab(layer, state.project, vm)
    }
}

// ---- Word clock ------------------------------------------------------------------------------

enum class WordTab(val label: String) { Style("Style"), Colors("Colors"), Size("Size") }

@Composable
fun WordClockPanel(layer: Layer.WordClock, tab: WordTab, state: EditorState, vm: EditorViewModel) {
    fun edit(k: String?, f: (Layer.WordClock) -> Layer.WordClock) = vm.editSelected(k) { f(it as Layer.WordClock) }
    when (tab) {
        WordTab.Style -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Lit words glow", style = MaterialTheme.typography.labelLarge)
            Segmented(listOf(false to "Flat", true to "Glow"), layer.glow) { g -> edit(null) { it.copy(glow = g) } }
            LabeledSlider("Letter size", layer.textScale * 100f, 30f..100f, { v -> edit("wscale") { it.copy(textScale = v / 100f) } }, { "${it.toInt()}%" })
            LabeledSlider("Weight", layer.weight.toFloat(), 100f..900f, { w -> edit("wweight") { it.copy(weight = (w / 100f).toInt() * 100) } })
            Text("Font", style = MaterialTheme.typography.labelLarge)
            androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val fonts = listOf("Sans" to dev.widgetmaker.model.FontRef.BuiltIn()) +
                    dev.widgetmaker.render.BundledFonts.all.filter { it.category in setOf("Sans", "Rounded", "Digital", "Neon") }.map { it.name to dev.widgetmaker.model.FontRef.BuiltIn(it.key) }
                items(fonts.size) { i ->
                    val (name, ref) = fonts[i]
                    androidx.compose.material3.FilterChip(selected = layer.font == ref, onClick = { edit(null) { it.copy(font = ref) } }, label = { Text(name) })
                }
            }
        }
        WordTab.Colors -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Lit words", style = MaterialTheme.typography.labelLarge)
            SwatchRow(layer.litFill.primaryColor(), { c -> edit("wlit") { it.copy(litFill = dev.widgetmaker.model.Fill.Solid(c.toArgb32())) } })
            Text("Other letters", style = MaterialTheme.typography.labelLarge)
            SwatchRow(layer.dimFill.primaryColor(), { c -> edit("wdim") { it.copy(dimFill = dev.widgetmaker.model.Fill.Solid(c.toArgb32())) } })
            LabeledSlider("Other letters see-through", (1f - (layer.dimFill as? dev.widgetmaker.model.Fill.Solid)?.color?.alpha?.div(255f).let { it ?: 0.15f }) * 100f, 0f..100f, { t ->
                edit("wdima") { l -> l.copy(dimFill = dev.widgetmaker.model.Fill.Solid(dev.widgetmaker.model.TextLooks.mainColor(l.dimFill).withAlpha(1f - t / 100f))) }
            }, { "${it.toInt()}%" })
        }
        WordTab.Size -> SizeTab(layer, state.project, vm)
    }
}
