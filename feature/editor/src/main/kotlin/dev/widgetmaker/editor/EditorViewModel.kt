package dev.widgetmaker.editor

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.widgetmaker.model.Alignment9
import dev.widgetmaker.model.Argb
import dev.widgetmaker.model.CornerRadii
import dev.widgetmaker.model.DataRef
import dev.widgetmaker.model.DataSnapshot
import dev.widgetmaker.model.DataValue
import dev.widgetmaker.model.VisualRule
import dev.widgetmaker.model.withRules
import dev.widgetmaker.model.withTapAction
import dev.widgetmaker.model.Fill
import dev.widgetmaker.model.FontRef
import dev.widgetmaker.model.PathOp
import dev.widgetmaker.model.ProgressStyle
import dev.widgetmaker.model.ShapeOps
import dev.widgetmaker.model.GroupLayout
import dev.widgetmaker.model.Layer
import dev.widgetmaker.model.SampleData
import dev.widgetmaker.model.ShapeSpec
import dev.widgetmaker.model.Templates
import dev.widgetmaker.model.TextSegment
import dev.widgetmaker.model.TextStyleSpec
import dev.widgetmaker.model.WidgetProject
import dev.widgetmaker.model.geometry.Corner
import dev.widgetmaker.model.geometry.Frame
import dev.widgetmaker.model.geometry.Guide
import dev.widgetmaker.model.geometry.Rect
import dev.widgetmaker.model.geometry.SnapEngine
import dev.widgetmaker.model.geometry.Transforms
import dev.widgetmaker.model.geometry.Vec2
import dev.widgetmaker.model.newId
import dev.widgetmaker.model.tree.LayerTree
import dev.widgetmaker.model.tree.Placed
import dev.widgetmaker.model.resizedTo
import dev.widgetmaker.model.withBase
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.atan2

/** Where projects are loaded from and saved to. The app module provides it. */
interface ProjectStore {
    suspend fun load(): WidgetProject?
    suspend fun save(project: WidgetProject)
}

enum class WallpaperMode { Clear, Dim, Blur }

enum class Interaction { None, Move, Resize, Rotate, Pinch, MoveCutout }

data class EditorState(
    val project: WidgetProject,
    val selectedId: String? = null,
    /** Guides in canvas space (design units), shown while dragging. */
    val guides: List<Guide> = emptyList(),
    val interaction: Interaction = Interaction.None,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val layersOpen: Boolean = false,
    val wallpaperMode: WallpaperMode = WallpaperMode.Dim,
    /** Bumped to ask the panel to open the text editor (double-tap on text). */
    val editTextRequest: Int = 0,
    /** While true, the next tap on the canvas picks a color instead of selecting a layer. */
    val eyedropper: Boolean = false,
    /** Open bottom-panel tab per layer kind. It lives here so it survives the panel hiding during drags. */
    val panelTabs: Map<String, Int> = emptyMap(),
    /** "Try it out" values from the rule builder, layered over the live data. */
    val previewOverrides: Map<DataRef, DataValue> = emptyMap(),
    /** A short message for a snackbar (import failures and similar). */
    val message: String? = null,
    /** Multi-select: siblings of [selectedId] that are also selected (long-press, marquee or the layer drawer). */
    val extraSelectedIds: Set<String> = emptySet(),
    /** Rulers along the top and left of the canvas. */
    val showRulers: Boolean = true,
    /** Lines every launcher cell, and fainter ones between, behind the widget. */
    val showGrid: Boolean = false,
) {
    val selected: Layer? get() = selectedId?.let { LayerTree.find(project.layers, it) }
    /** The primary selection first, then the extra layers (all siblings). */
    val selectionIds: List<String> get() = listOfNotNull(selectedId) + extraSelectedIds
    val isMulti: Boolean get() = selectedId != null && extraSelectedIds.isNotEmpty()
}

@OptIn(FlowPreview::class)
class EditorViewModel(
    private val store: ProjectStore? = null,
    private val assets: AssetImporter? = null,
    liveData: kotlinx.coroutines.flow.Flow<DataSnapshot>? = null,
    initialData: DataSnapshot = SampleData,
) : ViewModel() {

    private val _state = MutableStateFlow(EditorState(Templates.starter()))
    val state: StateFlow<EditorState> = _state.asStateFlow()

    private val _flipPreview = MutableStateFlow(0)
    /** Goes up by one each time the user asks to see the flip cards turn. */
    val flipPreview: StateFlow<Int> = _flipPreview.asStateFlow()
    fun previewFlip() { _flipPreview.value++ }

    val data: StateFlow<DataSnapshot> = (liveData ?: flowOf<DataSnapshot>(initialData))
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initialData)

    private val undo = ArrayDeque<WidgetProject>()
    private val redo = ArrayDeque<WidgetProject>()
    private var lastEditKey: String? = null
    private var lastEditAt = 0L

    init {
        viewModelScope.launch {
            val loaded = store?.load()
            if (loaded != null) _state.update { it.copy(project = loaded) }
            else store?.save(_state.value.project) // first run: persist the starter so the widget has something to show
            // Debounced autosave. It also refreshes the home-screen widget (see app/ProjectRepository).
            _state.map { it.project }.distinctUntilChanged().drop(1).debounce(400).collect { store?.save(it) }
        }
    }

    // ---- History --------------------------------------------------------------------------

    private fun pushUndo(before: WidgetProject) {
        undo.addLast(before)
        if (undo.size > 100) undo.removeFirst()
        redo.clear()
    }

    private fun syncHistoryFlags() = _state.update { it.copy(canUndo = undo.isNotEmpty(), canRedo = redo.isNotEmpty()) }

    /**
     * Applies an edit. Edits that share a [coalesceKey] (such as one slider being dragged) merge into
     * a single undo step if they happen within a second of each other.
     */
    fun editProject(coalesceKey: String? = null, f: (WidgetProject) -> WidgetProject) {
        val before = _state.value.project
        val after = f(before)
        if (after == before) return
        val now = System.currentTimeMillis()
        val merge = coalesceKey != null && coalesceKey == lastEditKey && now - lastEditAt < 1000
        if (!merge) pushUndo(before)
        lastEditKey = coalesceKey
        lastEditAt = now
        _state.update { it.copy(project = after) }
        syncHistoryFlags()
    }

    fun editSelected(coalesceKey: String? = null, f: (Layer) -> Layer) {
        val id = _state.value.selectedId ?: return
        editProject(coalesceKey?.let { "$id:$it" }) { p -> p.copy(layers = LayerTree.update(p.layers, id, f)) }
    }

    fun editLayer(id: String, f: (Layer) -> Layer) =
        editProject { p -> p.copy(layers = LayerTree.update(p.layers, id, f)) }

    fun undo() {
        val prev = undo.removeLastOrNull() ?: return
        redo.addLast(_state.value.project)
        lastEditKey = null
        _state.update { s -> s.copy(project = prev, selectedId = s.selectedId?.takeIf { LayerTree.find(prev.layers, it) != null }) }
        syncHistoryFlags()
    }

    fun redo() {
        val next = redo.removeLastOrNull() ?: return
        undo.addLast(_state.value.project)
        lastEditKey = null
        _state.update { s -> s.copy(project = next, selectedId = s.selectedId?.takeIf { LayerTree.find(next.layers, it) != null }) }
        syncHistoryFlags()
    }

    // ---- Selection & chrome ---------------------------------------------------------------

    fun select(id: String?) = _state.update { it.copy(selectedId = id, extraSelectedIds = emptySet()) }
    fun requestTextEdit() = _state.update { it.copy(editTextRequest = it.editTextRequest + 1, panelTabs = it.panelTabs + ("Text" to 0)) }
    fun setPanelTab(kind: String, index: Int) = _state.update { it.copy(panelTabs = it.panelTabs + (kind to index)) }
    fun setLayersOpen(open: Boolean) = _state.update { it.copy(layersOpen = open) }
    fun toggleRulers() = _state.update { it.copy(showRulers = !it.showRulers) }
    fun toggleGrid() = _state.update { it.copy(showGrid = !it.showGrid) }
    fun setWallpaperMode(mode: WallpaperMode) = _state.update { it.copy(wallpaperMode = mode) }

    fun hitTest(p: Vec2, slopUnits: Float): Placed? = LayerTree.hitTest(_state.value.project.layers, p, slopUnits)

    // ---- Direct manipulation --------------------------------------------------------------

    private var gestureBase: WidgetProject? = null
    private var gestureStart: Placed? = null
    /** Every layer moving together in this gesture (one, or the whole multi-selection). */
    private var gestureGroup: List<Placed> = emptyList()

    fun beginGesture(kind: Interaction) {
        val s = _state.value
        val id = s.selectedId ?: return
        gestureBase = s.project
        gestureStart = LayerTree.place(s.project.layers, id)
        gestureGroup = s.selectionIds.mapNotNull { LayerTree.place(s.project.layers, it) }.filter { !it.layer.locked }
        _state.update { it.copy(interaction = kind) }
    }

    fun endGesture() {
        val base = gestureBase
        if (base != null && base != _state.value.project) {
            pushUndo(base)
            lastEditKey = null
        }
        gestureBase = null
        gestureStart = null
        gestureGroup = emptyList()
        _state.update { it.copy(interaction = Interaction.None, guides = emptyList()) }
        syncHistoryFlags()
    }

    private fun setSelectedFrame(frame: Frame, guides: List<Guide> = emptyList()) {
        val start = gestureStart ?: return
        _state.update { s ->
            s.copy(
                project = s.project.copy(layers = LayerTree.update(s.project.layers, start.layer.id) { start.layer.resizedTo(frame) }),
                guides = guides,
            )
        }
    }

    /** [total] is the drag offset in canvas units since the gesture began. */
    fun dragMove(total: Vec2, snapThreshold: Float, snapEnabled: Boolean = true) {
        val start = gestureStart ?: return
        val movers = gestureGroup.ifEmpty { listOf(start) }
        val parent = start.parent
        if (parent != null && parent.layout != GroupLayout.Freeform) return // auto layout owns positions
        val local = start.parentWorld.inverse().mapVector(total)
        val ids = movers.map { it.layer.id }.toSet()

        // The selection snaps as one box: its union bounds against everything else.
        var dx = local.x
        var dy = local.y
        var guides = emptyList<Guide>()
        if (snapEnabled) {
            val project = _state.value.project
            val siblings = (parent?.children ?: project.layers).filter { it.id !in ids && it.visible }.map { it.frame.bounds() }
            val container = parent?.let { Rect(0f, 0f, it.frame.width, it.frame.height) } ?: Rect(0f, 0f, project.width, project.height)
            val union = dev.widgetmaker.model.geometry.Arrange.union(movers.map { it.layer.frame.translated(local.x, local.y).bounds() })
            val snap = SnapEngine.snapMove(union, siblings, container, snapThreshold)
            dx += snap.dx
            dy += snap.dy
            val pw = start.parentWorld
            guides = snap.guides.map { g ->
                val a = pw.map(Vec2(g.x1, g.y1))
                val b = pw.map(Vec2(g.x2, g.y2))
                g.copy(x1 = a.x, y1 = a.y, x2 = b.x, y2 = b.y)
            }
        }
        val moved = movers.associate { it.layer.id to it.layer.withBase(frame = it.layer.frame.translated(dx, dy)) }
        _state.update { s ->
            s.copy(project = s.project.copy(layers = moved.entries.fold(s.project.layers) { acc, (id, l) -> LayerTree.update(acc, id) { l } }), guides = guides)
        }
    }

    fun dragResize(corner: Corner, pointer: Vec2, keepAspect: Boolean) {
        val start = gestureStart ?: return
        val local = start.parentWorld.inverse().map(pointer)
        val aspect = keepAspect || start.layer is Layer.Image
        setSelectedFrame(Transforms.resizeFromCorner(start.layer.frame, corner, local, minSize = 6f, keepAspect = aspect))
    }

    /** Rotation handle: [pointer] and [startPointer] in canvas units. */
    fun dragRotate(pointer: Vec2, startPointer: Vec2) {
        val start = gestureStart ?: return
        val c = start.world.map(Vec2(start.layer.frame.width / 2f, start.layer.frame.height / 2f))
        fun ang(p: Vec2) = Math.toDegrees(atan2((p.y - c.y).toDouble(), (p.x - c.x).toDouble())).toFloat()
        val raw = start.layer.frame.rotation + (ang(pointer) - ang(startPointer))
        val (snapped, _) = Transforms.snapAngle(raw)
        setSelectedFrame(start.layer.frame.copy(rotation = Transforms.normalizeAngle(snapped)))
    }

    /** Two-finger pinch/twist/pan, as totals since the gesture began. */
    fun pinch(zoom: Float, rotation: Float, pan: Vec2) {
        val start = gestureStart ?: return
        val local = start.parentWorld.inverse().mapVector(pan)
        val scaled = Transforms.scaleAroundCenter(start.layer.frame, zoom, minSize = 6f).translated(local.x, local.y)
        val (snapped, _) = Transforms.snapAngle(start.layer.frame.rotation + rotation, threshold = 3f)
        setSelectedFrame(scaled.copy(rotation = Transforms.normalizeAngle(snapped)))
        if (start.layer is Layer.Text) {
            // Pinching text scales the type too, as in design tools.
            val st = (start.layer as Layer.Text).style
            _state.update { s ->
                s.copy(project = s.project.copy(layers = LayerTree.update(s.project.layers, start.layer.id) { l ->
                    (l as Layer.Text).copy(style = l.style.copy(size = (st.size * zoom).coerceIn(4f, 400f)))
                }))
            }
        }
    }

    /** 9-dot grid: put the selected layer at a spot inside its parent. */
    fun alignSelected(a: Alignment9) {
        val s = _state.value
        val id = s.selectedId ?: return
        val placed = LayerTree.place(s.project.layers, id) ?: return
        val pw = placed.parent?.frame?.width ?: s.project.width
        val ph = placed.parent?.frame?.height ?: s.project.height
        val b = placed.layer.frame.bounds()
        val tx = when (a.h) { -1 -> 0f; 1 -> pw - b.width; else -> (pw - b.width) / 2f }
        val ty = when (a.v) { -1 -> 0f; 1 -> ph - b.height; else -> (ph - b.height) / 2f }
        editSelected { it.withBase(frame = it.frame.translated(tx - b.left, ty - b.top)) }
    }

    // ---- Layer operations -----------------------------------------------------------------

    /** Drops a ready-made element (from the element library) in the middle of the canvas. */
    fun addLayer(layer: Layer) = insertCentered(layer)

    private fun insertCentered(layer: Layer, alsoChange: (WidgetProject) -> WidgetProject = { it }) {
        val p = _state.value.project
        val f = layer.frame
        val centered = layer.withBase(frame = f.copy(x = (p.width - f.width) / 2f, y = (p.height - f.height) / 2f))
        editProject { alsoChange(it).copy(layers = it.layers + centered) }
        select(centered.id)
    }

    fun addShape(spec: ShapeSpec, name: String) {
        val size = if (spec is ShapeSpec.Rectangle || spec is ShapeSpec.Pill) Frame(0f, 0f, 120f, 72f) else Frame(0f, 0f, 80f, 80f)
        insertCentered(Layer.Shape(id = newId(), name = name, frame = size, shape = spec, fill = Fill.Solid(Argb.hex(0xFF6C5CE7))))
    }

    fun addRing() {
        insertCentered(
            Layer.Shape(
                id = newId(), name = "Ring", frame = Frame(0f, 0f, 80f, 80f), shape = ShapeSpec.Ellipse,
                fill = Fill.Solid(Argb.hex(0xFF00CEC9)),
                booleanOps = listOf(dev.widgetmaker.model.BooleanOp(dev.widgetmaker.model.PathOp.Cutout, ShapeSpec.Ellipse, Frame(14f, 14f, 52f, 52f))),
            ),
        )
    }

    fun addText(segments: List<TextSegment> = listOf(TextSegment.Plain("Hello")), name: String = "Text") {
        insertCentered(Layer.Text(id = newId(), name = name, frame = Frame(0f, 0f, 160f, 40f), content = segments, style = TextStyleSpec(size = 28f, weight = 600)))
    }

    fun addAutoRow() {
        val chips = List(3) { i ->
            Layer.Shape(id = newId(), name = "Dot ${i + 1}", frame = Frame(0f, 0f, 24f, 24f), shape = ShapeSpec.Ellipse, fill = Fill.Solid(Argb.White.withAlpha(0.9f - i * 0.25f)))
        }
        insertCentered(Layer.Group(id = newId(), name = "Auto-Row", frame = Frame(0f, 0f, 104f, 32f), children = chips, layout = GroupLayout.AutoRow(spacing = 12f, padding = 4f)))
    }

    fun deleteSelected() {
        val ids = _state.value.selectionIds.ifEmpty { return }
        editProject { p -> p.copy(layers = ids.fold(p.layers) { acc, id -> LayerTree.remove(acc, id) }) }
        select(null)
    }

    /** Duplicates the selection (one or many) just above the originals, nudged down-right. */
    fun duplicateSelected() {
        val s = _state.value
        val ids = s.selectionIds.ifEmpty { return }
        val parentId = LayerTree.parentIdOf(s.project.layers, ids.first()).getOrNull()
        val siblings = LayerTree.siblingsOf(s.project.layers, ids.first()) ?: return
        val originals = siblings.filter { it.id in ids }
        val copies = originals.map { deepCopy(it).withBase(frame = it.frame.translated(12f, 12f), name = "${it.name} copy") }
        val index = siblings.indexOfLast { it.id in ids } + 1
        editProject { p -> p.copy(layers = copies.foldIndexed(p.layers) { i, acc, c -> LayerTree.insert(acc, parentId, index + i, c) }) }
        _state.update { it.copy(selectedId = copies.first().id, extraSelectedIds = copies.drop(1).map { c -> c.id }.toSet()) }
    }

    private fun deepCopy(l: Layer): Layer = when (l) {
        is Layer.Shape -> l.copy(id = newId())
        is Layer.Text -> l.copy(id = newId())
        is Layer.Image -> l.copy(id = newId())
        is Layer.Progress -> l.copy(id = newId())
        is Layer.Icon -> l.copy(id = newId())
        is Layer.MonthGrid -> l.copy(id = newId())
        is Layer.WordClock -> l.copy(id = newId())
        is Layer.Notes -> l.copy(id = newId())
        is Layer.Group -> l.copy(id = newId(), children = l.children.map(::deepCopy))
    }


    fun toggleVisible(id: String) = editLayer(id) { it.withBase(visible = !it.visible) }
    fun toggleLocked(id: String) = editLayer(id) { it.withBase(locked = !it.locked) }
    fun rename(id: String, name: String) = editLayer(id) { it.withBase(name = name) }

    /** Moves [id] by [steps] in paint order among its siblings (+ = toward the front). */
    fun reorderBy(id: String, steps: Int) {
        if (steps == 0) return
        val siblings = LayerTree.siblingsOf(_state.value.project.layers, id) ?: return
        val from = siblings.indexOfFirst { it.id == id }
        editProject { it.copy(layers = LayerTree.reorder(it.layers, id, (from + steps).coerceIn(0, siblings.lastIndex))) }
    }

    fun setUniformCorners(r: Float) = editSelected("corners") { l ->
        if (l is Layer.Shape && l.shape is ShapeSpec.Rectangle) l.copy(shape = ShapeSpec.Rectangle(CornerRadii.all(r))) else l
    }

    /** Wraps the selection in a Freeform Group that has the same bounds, optionally clipped to [mask]. */
    fun groupSelected() = wrapSelected(mask = null, name = "Group")

    private fun wrapSelected(mask: ShapeSpec?, name: String) {
        val s = _state.value
        val layer = s.selected ?: return
        val b = layer.frame.bounds()
        val child = layer.withBase(frame = layer.frame.translated(-b.left, -b.top))
        val group = Layer.Group(id = newId(), name = name, frame = Frame(b.left, b.top, b.width, b.height), children = listOf(child), mask = mask)
        editProject { p -> p.copy(layers = LayerTree.update(p.layers, layer.id) { group }) }
        select(group.id)
    }

    /**
     * "Fit Inside Shape" for any layer. Images get the mask directly. Other layers are wrapped in a
     * masked group so a gradient, text or progress bar can be trimmed to any shape.
     */
    fun fitInsideShape(mask: ShapeSpec) {
        val layer = _state.value.selected ?: return
        when (layer) {
            is Layer.Image -> editSelected { (it as Layer.Image).copy(mask = mask) }
            is Layer.Group -> editSelected { (it as Layer.Group).copy(mask = mask) }
            else -> wrapSelected(mask, "${layer.name} (fitted)")
        }
    }

    // ---- Images & fonts -----------------------------------------------------------------

    private fun toast(msg: String) = _state.update { it.copy(message = msg) }
    fun consumeMessage() = _state.update { it.copy(message = null) }

    fun importImage(uri: Uri) {
        viewModelScope.launch {
            val img = assets?.importImage(uri) ?: return@launch toast("Couldn't open that image")
            val aspect = img.height.toFloat() / img.width.coerceAtLeast(1)
            var w = 140f
            var h = w * aspect
            if (h > 130f) { h = 130f; w = h / aspect }
            val layer = Layer.Image(
                id = newId(), name = img.asset.displayName.substringBeforeLast('.').take(24).takeUnless { n -> n.isBlank() || n.all { it.isDigit() || it == '_' || it == '-' } } ?: "Photo",
                frame = Frame(0f, 0f, w, h), assetId = img.asset.id, cornerRadii = CornerRadii.all(16f),
            )
            insertCentered(layer) { it.copy(assets = it.assets + img.asset) }
        }
    }

    fun replaceSelectedImage(uri: Uri) {
        val id = _state.value.selectedId ?: return
        viewModelScope.launch {
            val img = assets?.importImage(uri) ?: return@launch toast("Couldn't open that image")
            editProject { p ->
                p.copy(assets = p.assets + img.asset, layers = LayerTree.update(p.layers, id) { (it as? Layer.Image)?.copy(assetId = img.asset.id) ?: it })
            }
        }
    }

    /** Imports a .ttf/.otf and applies it to the selected text layer, if there is one. */
    fun importFont(uri: Uri) {
        val id = _state.value.selectedId
        viewModelScope.launch {
            val asset = assets?.importFont(uri) ?: return@launch toast("That file isn't a font Widget Studio can read (.ttf or .otf)")
            editProject { p ->
                val layers = if (id == null) p.layers else LayerTree.update(p.layers, id) { l ->
                    (l as? Layer.Text)?.copy(style = l.style.copy(font = FontRef.Asset(asset.id))) ?: l
                }
                p.copy(assets = p.assets + asset, layers = layers)
            }
        }
    }

    // ---- Progress -------------------------------------------------------------------------

    fun addProgress(ring: Boolean) {
        insertCentered(
            if (ring) Layer.Progress(id = newId(), name = "Battery ring", frame = Frame(0f, 0f, 80f, 80f), style = ProgressStyle.Ring())
            else Layer.Progress(id = newId(), name = "Battery bar", frame = Frame(0f, 0f, 160f, 20f)),
        )
    }

    // ---- Combine shapes (boolean ops) -------------------------------------------------------

    /** Sibling shapes that can be combined into the selected shape. */
    fun combinableWithSelected(): List<Layer.Shape> {
        val s = _state.value
        val sel = s.selected as? Layer.Shape ?: return emptyList()
        return (LayerTree.siblingsOf(s.project.layers, sel.id) ?: emptyList()).filterIsInstance<Layer.Shape>().filter { it.id != sel.id }
    }

    fun combineSelectedWith(otherId: String, op: PathOp) {
        val s = _state.value
        val target = s.selected as? Layer.Shape ?: return
        val other = combinableWithSelected().firstOrNull { it.id == otherId } ?: return
        editProject { p ->
            val merged = ShapeOps.combine(target, other, op)
            p.copy(layers = LayerTree.update(LayerTree.remove(p.layers, otherId), target.id) { merged })
        }
    }

    fun removeBooleanOp(index: Int) = editSelected { l ->
        if (l is Layer.Shape) l.copy(booleanOps = l.booleanOps.filterIndexed { i, _ -> i != index }) else l
    }

    private var cutoutIndex = -1

    fun beginCutoutDrag(index: Int) {
        cutoutIndex = index
        beginGesture(Interaction.MoveCutout)
    }

    /** Moves boolean op [cutoutIndex] by [total] canvas units since the drag began. */
    fun dragCutout(total: Vec2) {
        val start = gestureStart ?: return
        val shape = start.layer as? Layer.Shape ?: return
        val op = shape.booleanOps.getOrNull(cutoutIndex) ?: return
        val local = start.world.inverse().mapVector(total)
        val moved = shape.copy(booleanOps = shape.booleanOps.toMutableList().also { it[cutoutIndex] = op.copy(frame = op.frame.translated(local.x, local.y)) })
        _state.update { s -> s.copy(project = s.project.copy(layers = LayerTree.update(s.project.layers, shape.id) { moved })) }
    }

    // ---- Colors -------------------------------------------------------------------------

    fun saveSwatch(c: Argb) = editProject { p -> if (c in p.swatches) p else p.copy(swatches = (listOf(c) + p.swatches).take(18)) }
    fun removeSwatch(c: Argb) = editProject { p -> p.copy(swatches = p.swatches - c) }

    private var eyedropperCallback: ((Argb) -> Unit)? = null

    /** The next tap on the canvas samples the on-screen color (wallpaper or widget) and passes it to [onPick]. */
    fun startEyedropper(onPick: (Argb) -> Unit) {
        eyedropperCallback = onPick
        _state.update { it.copy(eyedropper = true, selectedId = it.selectedId) }
    }

    fun finishEyedropper(color: Argb?) {
        if (color != null) eyedropperCallback?.invoke(color)
        eyedropperCallback = null
        _state.update { it.copy(eyedropper = false) }
    }

    // ---- Rules ------------------------------------------------------------------------------

    fun setRules(rules: List<VisualRule>, coalesceKey: String? = null) =
        editSelected(coalesceKey?.let { "rules-$it" }) { it.withRules(rules) }

    fun setPreview(ref: DataRef, value: DataValue?) = _state.update {
        it.copy(previewOverrides = if (value == null) it.previewOverrides - ref else it.previewOverrides + (ref to value))
    }

    fun clearPreview() = _state.update { it.copy(previewOverrides = emptyMap()) }

    // ---- Home screen ------------------------------------------------------------------------

    fun setTapAction(action: dev.widgetmaker.model.TapAction?) = editSelected { it.withTapAction(action) }

    /**
     * Toggle taps on the home screen change [WidgetProject.state] on disk. When the editor comes
     * back, adopt that state without touching the design or the undo history.
     */
    fun syncStateFromStore() {
        viewModelScope.launch {
            val stored = store?.load() ?: return@launch
            _state.update { s -> if (s.project.state == stored.state) s else s.copy(project = s.project.copy(state = stored.state)) }
        }
    }

    // ---- Multi-select ------------------------------------------------------------------------

    /**
     * Long-press or layer-drawer toggle. Adds or removes [id] from the selection. Only siblings can
     * be selected together, so a layer from another group starts a new selection.
     */
    fun toggleInSelection(id: String) {
        val s = _state.value
        val primary = s.selectedId ?: return select(id)
        when {
            id == primary -> _state.update {
                val rest = it.extraSelectedIds
                it.copy(selectedId = rest.firstOrNull(), extraSelectedIds = rest.drop(1).toSet())
            }
            id in s.extraSelectedIds -> _state.update { it.copy(extraSelectedIds = it.extraSelectedIds - id) }
            LayerTree.parentIdOf(s.project.layers, id).getOrNull() == LayerTree.parentIdOf(s.project.layers, primary).getOrNull() ->
                _state.update { it.copy(extraSelectedIds = it.extraSelectedIds + id) }
            else -> select(id)
        }
    }

    fun selectMany(ids: List<String>) = _state.update {
        it.copy(selectedId = ids.firstOrNull(), extraSelectedIds = ids.drop(1).toSet())
    }

    /** Every visible, unlocked top-level layer. */
    fun selectAll() = selectMany(_state.value.project.layers.filter { it.visible && !it.locked }.map { it.id }.asReversed())

    /** Top-level layers touched by a marquee [rect] in canvas units. */
    fun selectInRect(rect: Rect) {
        val layers = _state.value.project.layers.filter { it.visible && !it.locked }
        val hit = dev.widgetmaker.model.geometry.Arrange.touching(rect, layers.map { it.frame.bounds() })
        selectMany(hit.map { layers[it].id }.asReversed()) // top-most becomes the primary
    }

    private data class Siblings(val parent: Layer.Group?, val container: Rect, val selected: List<Layer>)

    private fun siblingsOfSelection(): Siblings? {
        val s = _state.value
        val ids = s.selectionIds.ifEmpty { return null }
        val placed = LayerTree.place(s.project.layers, ids.first()) ?: return null
        val parent = placed.parent
        val container = parent?.let { Rect(0f, 0f, it.frame.width, it.frame.height) } ?: Rect(0f, 0f, s.project.width, s.project.height)
        val list = (parent?.children ?: s.project.layers).filter { it.id in ids && !it.locked }
        return Siblings(parent, container, list)
    }

    private fun moveEach(layers: List<Layer>, moves: List<Vec2>, key: String?) {
        val moved = layers.zip(moves).associate { (l, d) -> l.id to l.withBase(frame = l.frame.translated(d.x, d.y)) }
        editProject(key) { p -> p.copy(layers = moved.entries.fold(p.layers) { acc, (id, l) -> LayerTree.update(acc, id) { l } }) }
    }

    /** Lines the selection up on [edge]. A single layer aligns to its group or the widget. */
    fun alignSelection(edge: dev.widgetmaker.model.geometry.AlignEdge) {
        val sib = siblingsOfSelection() ?: return
        moveEach(sib.selected, dev.widgetmaker.model.geometry.Arrange.align(sib.selected.map { it.frame.bounds() }, edge, sib.container), null)
    }

    fun distributeSelection(horizontal: Boolean) {
        val sib = siblingsOfSelection() ?: return
        moveEach(sib.selected, dev.widgetmaker.model.geometry.Arrange.distribute(sib.selected.map { it.frame.bounds() }, horizontal), null)
    }

    /** Arrow keys and the canvas accessibility actions: move the whole selection by [dx], [dy] design units. */
    fun nudge(dx: Float, dy: Float) {
        val sib = siblingsOfSelection() ?: return
        moveEach(sib.selected, sib.selected.map { Vec2(dx, dy) }, "nudge")
    }

    /** Wraps every selected layer in one Freeform Group, keeping their stacking order and positions. */
    fun groupSelection() {
        val s = _state.value
        if (!s.isMulti) return groupSelected()
        val sib = siblingsOfSelection() ?: return
        val siblings = sib.parent?.children ?: s.project.layers
        val chosen = siblings.filter { l -> sib.selected.any { it.id == l.id } }
        val u = dev.widgetmaker.model.geometry.Arrange.union(chosen.map { it.frame.bounds() })
        val group = Layer.Group(
            id = newId(), name = "Group", frame = Frame(u.left, u.top, u.width, u.height),
            children = chosen.map { it.withBase(frame = it.frame.translated(-u.left, -u.top)) },
        )
        val index = siblings.indexOfLast { l -> chosen.any { it.id == l.id } } - (chosen.size - 1)
        val parentId = sib.parent?.id
        editProject { p ->
            val removed = chosen.fold(p.layers) { acc, l -> LayerTree.remove(acc, l.id) }
            LayerTree.insert(removed, parentId, index.coerceAtLeast(0), group).let { p.copy(layers = it) }
        }
        select(group.id)
    }

    /** True when every selected layer is a shape, so they can be combined into one outline. */
    fun canCombineSelection(): Boolean = _state.value.let { s -> s.isMulti && siblingsOfSelection()?.selected?.all { it is Layer.Shape } == true }

    /** Merges every other selected shape into the bottom-most one, with [op]. */
    fun combineSelection(op: PathOp) {
        val sib = siblingsOfSelection() ?: return
        val siblings = sib.parent?.children ?: _state.value.project.layers
        val shapes = siblings.filter { l -> sib.selected.any { it.id == l.id } }.filterIsInstance<Layer.Shape>()
        if (shapes.size < 2) return
        val target = shapes.first()
        val merged = shapes.drop(1).fold(target) { acc, other -> ShapeOps.combine(acc, other, op) }
        editProject { p ->
            val removed = shapes.drop(1).fold(p.layers) { acc, l -> LayerTree.remove(acc, l.id) }
            p.copy(layers = LayerTree.update(removed, target.id) { merged })
        }
        select(target.id)
    }
}
