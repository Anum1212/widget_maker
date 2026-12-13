package dev.widgetmaker.editor.panels

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke as DrawStroke
import androidx.compose.ui.unit.dp
import dev.widgetmaker.editor.EditorViewModel
import dev.widgetmaker.editor.LayerThumbnail
import dev.widgetmaker.editor.ThumbBackdrop
import dev.widgetmaker.model.AssetKind
import dev.widgetmaker.editor.text.ChipTextField
import dev.widgetmaker.model.Argb
import dev.widgetmaker.model.FontRef
import dev.widgetmaker.model.Layer
import dev.widgetmaker.model.TextCase
import dev.widgetmaker.model.TextStyleSpec
import dev.widgetmaker.model.WidgetProject
import dev.widgetmaker.model.countdownEvents
import dev.widgetmaker.model.geometry.Frame
import dev.widgetmaker.render.BundledFonts
import dev.widgetmaker.render.DefaultRenderAssets
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import kotlin.math.roundToInt

enum class TextTab(val label: String) { Text("Text"), Font("Font"), Color("Color"), Size("Size"), Effects("Effects") }

private val FamilyNames = mapOf(
    "sans" to "Sans", "serif" to "Serif", "mono" to "Mono", "condensed" to "Condensed", "rounded" to "Medium", "cursive" to "Script",
)

@Composable
fun TextPanel(layer: Layer.Text, tab: TextTab, project: WidgetProject, vm: EditorViewModel, focusRequest: Int) {
    fun style(k: String?, f: (TextStyleSpec) -> TextStyleSpec) = vm.editSelected(k) { (it as Layer.Text).copy(style = f(it.style)) }
    val st = layer.style
    when (tab) {
        TextTab.Text -> key(layer.id) {
            ChipTextField(
                layer.content, { segs ->
                    val before = layer.content.countdownEvents()
                    val after = segs.countdownEvents()
                    vm.editSelected("content") { (it as Layer.Text).copy(content = segs) }
                    // A countdown's event changed in this text: every other chip and gauge in the widget follows.
                    val gone = before - after.toSet()
                    val came = after - before.toSet()
                    if (gone.size == 1 && came.size == 1) vm.editProject("countdown") { dev.widgetmaker.model.Countdowns.move(it, gone[0], came[0]) }
                }, focusRequest,
                extraData = dev.widgetmaker.model.DataUsage.toggleKeys(project).map { dev.widgetmaker.model.DataRef.WidgetState(it) },
            )
        }
        TextTab.Font -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val importFont = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let(vm::importFont) }
            Text("Font", style = MaterialTheme.typography.labelLarge)
            // Live font browser: each tile renders your actual widget text in that font. Pick a group first.
            val imported = project.assets.filter { it.kind == AssetKind.Font }.map { it.displayName to FontRef.Asset(it.id) }
            val groups = listOf("Yours", "Basic") + BundledFonts.categories
            val currentGroup = when (val f = st.font) {
                is FontRef.Asset -> "Yours"
                is FontRef.BuiltIn -> BundledFonts[f.family]?.category ?: "Basic"
            }
            var group by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(currentGroup) }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(groups) { g ->
                    androidx.compose.material3.FilterChip(selected = g == group, onClick = { group = g }, label = { Text(g) })
                }
            }
            val choices: List<Pair<String, FontRef>> = when (group) {
                "Yours" -> imported
                "Basic" -> DefaultRenderAssets.BUILT_IN_FAMILIES.map { (FamilyNames[it] ?: it) to FontRef.BuiltIn(it) }
                else -> BundledFonts.all.filter { it.category == group }.map { it.name to FontRef.BuiltIn(it.key) }
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    ThumbnailTile("Import", false, { importFont.launch(arrayOf("font/ttf", "font/otf", "font/sfnt", "application/x-font-ttf", "application/x-font-otf", "application/octet-stream")) }, size = 76.dp) {
                        Icon(Icons.Rounded.Add, "Import a .ttf or .otf font", tint = MaterialTheme.colorScheme.primary)
                    }
                }
                items(choices) { (name, ref) ->
                    ThumbnailTile(name, st.font == ref, { style(null) { it.copy(font = ref) } }, size = 76.dp) {
                        Box(Modifier.fillMaxSize().background(ThumbBackdrop)) {
                            LayerThumbnail(
                                layer.copy(
                                    // A square, centered sample big enough to compare fonts: "Ag" for short text.
                                    id = "f-$name", frame = Frame(0f, 0f, 64f, 64f), rules = emptyList(),
                                    content = if (layer.content.sumOf { (it as? dev.widgetmaker.model.TextSegment.Plain)?.text?.length ?: 4 } < 3) listOf(dev.widgetmaker.model.TextSegment.Plain("Ag")) else layer.content,
                                    style = st.copy(font = ref, size = 40f, autoFit = true, maxLines = 1, curve = 0f, align = dev.widgetmaker.model.Alignment9.Center, letterSpacing = 0f, fill = dev.widgetmaker.model.Fill.Solid(Argb.hex(0xFFF1F1F5)), shadows = emptyList(), stroke = null),
                                ),
                                Modifier.fillMaxSize(), padding = 0.08f,
                            )
                        }
                    }
                }
            }
            LabeledSlider("Weight", st.weight.toFloat(), 100f..900f, { w -> style("weight") { it.copy(weight = (w / 100f).roundToInt() * 100) } })
            Segmented(listOf(false to "Upright", true to "Italic"), st.italic) { i -> style(null) { it.copy(italic = i) } }
        }
        TextTab.Color -> FillEditor(st.fill) { f, k -> style(k) { it.copy(fill = f) } }
        TextTab.Size -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            LabeledSlider("Font size", st.size, 6f..160f, { s -> style("size") { it.copy(size = s) } })
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Auto-Fit Text", style = MaterialTheme.typography.labelLarge)
                InfoTip("Auto-Fit Text", "Shrinks the text when it gets longer, so changing data like a song title never spills out of its box.") {
                    drawRect(Color(0xFF7C6CFF), Offset(size.width * 0.15f, size.height * 0.25f), Size(size.width * 0.7f, size.height * 0.5f), style = DrawStroke(3f))
                    drawRect(Color(0xFFB4A8FF), Offset(size.width * 0.2f, size.height * 0.4f), Size(size.width * 0.6f, size.height * 0.2f))
                }
                Spacer(Modifier.weight(1f))
                Switch(st.autoFit, { on -> style(null) { it.copy(autoFit = on) } })
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                NineDotGrid(st.align, { a -> style(null) { it.copy(align = a) } })
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text("Text alignment", style = MaterialTheme.typography.labelLarge)
                    Text("Where the text sits inside its box.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            MoreOptions("textsize-${layer.id}") {
                LabeledSlider("Lines", st.maxLines.toFloat(), 1f..6f, { n -> style("lines") { it.copy(maxLines = n.roundToInt()) } })
                if (st.autoFit) LabeledSlider("Smallest size", st.minSize, 4f..st.size.coerceAtLeast(5f), { s -> style("min") { it.copy(minSize = s) } })
                SizeTab(layer, project, vm)
            }
        }
        TextTab.Effects -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Look", style = MaterialTheme.typography.labelLarge)
            // One-tap looks, each previewed on your own text. They set the outline and shadows below.
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(dev.widgetmaker.model.TextLook.entries) { look ->
                    val styled = dev.widgetmaker.model.TextLooks.apply(st, look)
                    ThumbnailTile(look.label, false, { style(null) { s -> dev.widgetmaker.model.TextLooks.apply(s, look) } }, size = 76.dp) {
                        Box(Modifier.fillMaxSize().background(ThumbBackdrop)) {
                            LayerThumbnail(
                                layer.copy(id = "look-${look.name}", frame = Frame(0f, 0f, 80f, 64f), rules = emptyList(), style = styled.copy(size = 36f, autoFit = true, maxLines = 1, curve = 0f, align = dev.widgetmaker.model.Alignment9.Center, letterSpacing = 0f)),
                                Modifier.fillMaxSize(), padding = 0.12f,
                            )
                        }
                    }
                }
            }
            LabeledSlider("Curve", st.curve, -360f..360f, { c -> style("curve") { it.copy(curve = if (kotlin.math.abs(c) < 6f) 0f else c) } }, {
                when { it == 0f -> "Straight"; kotlin.math.abs(it) >= 359f -> "Circle"; else -> "${it.roundToInt()}°" }
            }) {
                InfoTip("Curved text", "Bends the text along an arc. Slide right to arch it up, left to curve it down, or all the way for a full circle.") {
                    drawArc(Color(0xFF7C6CFF), 200f, 140f, false, Offset(size.width * 0.2f, size.height * 0.2f), Size(size.width * 0.6f, size.height * 1.4f), style = DrawStroke(4f))
                }
            }
            OutlineEditor(st.stroke) { s, k -> style(k) { it.copy(stroke = s) } }
            Text("Shadow", style = MaterialTheme.typography.labelLarge)
            ShadowTab("text-${layer.id}", st.shadows) { s, k -> style("tshadow-$k") { it.copy(shadows = s) } }
            MoreOptions("texteffects-${layer.id}") {
                LabeledSlider("Letter spacing", st.letterSpacing * 100f, -10f..50f, { v -> style("ls") { it.copy(letterSpacing = v / 100f) } })
                LabeledSlider("Line height", st.lineHeight, 0.7f..2.5f, { v -> style("lh") { it.copy(lineHeight = v) } }, { "%.2f".format(it) })
                LabeledSlider("Slant", -st.skewX * 100f, -40f..40f, { v -> style("skew") { it.copy(skewX = -v / 100f) } })
                Text("Letter case", style = MaterialTheme.typography.labelLarge)
                Segmented(listOf(TextCase.AsTyped to "As typed", TextCase.Upper to "AA", TextCase.Lower to "aa", TextCase.Title to "Aa"), st.case) { c -> style(null) { it.copy(case = c) } }
            }
        }
    }
}
