package dev.widgetmaker.editor

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.widgetmaker.model.Alignment9
import dev.widgetmaker.model.Argb
import dev.widgetmaker.model.CornerRadii
import dev.widgetmaker.model.DataSnapshot
import dev.widgetmaker.model.Fill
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

enum class Interaction { None, Move, Resize, Rotate, Pinch }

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
) {
    val selected: Layer? get() = selectedId?.let { LayerTree.find(project.layers, it) }
}

@OptIn(FlowPreview::class)
class EditorViewModel(
    private val store: ProjectStore? = null,
    liveData: kotlinx.coroutines.flow.Flow<DataSnapshot>? = null,
    initialData: DataSnapshot = SampleData,
) : ViewModel() {

    private val _state = MutableStateFlow(EditorState(Templates.starter()))
    val state: StateFlow<EditorState> = _state.asStateFlow()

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

    fun select(id: String?) = _state.update { it.copy(selectedId = id) }
    fun requestTextEdit() = _state.update { it.copy(editTextRequest = it.editTextRequest + 1) }
    fun setLayersOpen(open: Boolean) = _state.update { it.copy(layersOpen = open) }
    fun setWallpaperMode(mode: WallpaperMode) = _state.update { it.copy(wallpaperMode = mode) }

    fun hitTest(p: Vec2, slopUnits: Float): Placed? = LayerTree.hitTest(_state.value.project.layers, p, slopUnits)

    // ---- Direct manipulation --------------------------------------------------------------

    private var gestureBase: WidgetProject? = null
    private var gestureStart: Placed? = null

    fun beginGesture(kind: Interaction) {
        val s = _state.value
        val id = s.selectedId ?: return
        gestureBase = s.project
        gestureStart = LayerTree.place(s.project.layers, id)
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
        val parent = start.parent
        if (parent != null && parent.layout != GroupLayout.Freeform) return // auto layout owns positions
        val inv = start.parentWorld.inverse()
        val local = inv.mapVector(total)
        val proposed = start.layer.frame.translated(local.x, local.y)
        if (!snapEnabled) return setSelectedFrame(proposed)

        val project = _state.value.project
        val siblings = (parent?.children ?: project.layers)
            .filter { it.id != start.layer.id && it.visible }
            .map { it.frame.bounds() }
        val container = parent?.let { Rect(0f, 0f, it.frame.width, it.frame.height) } ?: Rect(0f, 0f, project.width, project.height)
        val snap = SnapEngine.snapMove(proposed.bounds(), siblings, container, snapThreshold)
        val pw = start.parentWorld
        val guides = snap.guides.map { g ->
            val a = pw.map(Vec2(g.x1, g.y1))
            val b = pw.map(Vec2(g.x2, g.y2))
            g.copy(x1 = a.x, y1 = a.y, x2 = b.x, y2 = b.y)
        }
        setSelectedFrame(proposed.translated(snap.dx, snap.dy), guides)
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

    private fun insertCentered(layer: Layer) {
        val p = _state.value.project
        val f = layer.frame
        val centered = layer.withBase(frame = f.copy(x = (p.width - f.width) / 2f, y = (p.height - f.height) / 2f))
        editProject { it.copy(layers = it.layers + centered) }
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
        val id = _state.value.selectedId ?: return
        editProject { it.copy(layers = LayerTree.remove(it.layers, id)) }
        select(null)
    }

    fun duplicateSelected() {
        val s = _state.value
        val layer = s.selected ?: return
        val copy = deepCopy(layer).withBase(frame = layer.frame.translated(12f, 12f), name = "${layer.name} copy")
        val parentId = LayerTree.parentIdOf(s.project.layers, layer.id).getOrNull()
        val siblings = LayerTree.siblingsOf(s.project.layers, layer.id) ?: return
        val index = siblings.indexOfFirst { it.id == layer.id } + 1
        editProject { it.copy(layers = LayerTree.insert(it.layers, parentId, index, copy)) }
        select(copy.id)
    }

    private fun deepCopy(l: Layer): Layer = when (l) {
        is Layer.Shape -> l.copy(id = newId())
        is Layer.Text -> l.copy(id = newId())
        is Layer.Image -> l.copy(id = newId())
        is Layer.Group -> l.copy(id = newId(), children = l.children.map(::deepCopy))
    }

    /** Wraps the selection in a Freeform Group that has the same bounds. */
    fun groupSelected() {
        val s = _state.value
        val layer = s.selected ?: return
        val b = layer.frame.bounds()
        val child = layer.withBase(frame = layer.frame.translated(-b.left, -b.top))
        val group = Layer.Group(id = newId(), name = "Group", frame = Frame(b.left, b.top, b.width, b.height), children = listOf(child))
        editProject { p -> p.copy(layers = LayerTree.update(p.layers, layer.id) { group }) }
        select(group.id)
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
}
