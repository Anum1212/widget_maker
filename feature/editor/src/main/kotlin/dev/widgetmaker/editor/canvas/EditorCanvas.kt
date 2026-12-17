package dev.widgetmaker.editor.canvas

import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateRotation
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.widgetmaker.editor.EditorState
import dev.widgetmaker.editor.EditorViewModel
import dev.widgetmaker.editor.Interaction
import dev.widgetmaker.editor.LocalDataSnapshot
import dev.widgetmaker.editor.LocalRenderer
import dev.widgetmaker.editor.theme.StudioColors
import dev.widgetmaker.model.Layer
import dev.widgetmaker.model.geometry.Corner
import dev.widgetmaker.model.geometry.Guide
import dev.widgetmaker.model.geometry.Rect
import dev.widgetmaker.model.geometry.Vec2
import dev.widgetmaker.model.tree.LayerTree
import dev.widgetmaker.model.tree.Placed
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Maps canvas design units to screen px: screen = origin + p * ppu. */
data class Viewport(val ppu: Float, val origin: Offset) {
    fun toScreen(p: Vec2) = Offset(origin.x + p.x * ppu, origin.y + p.y * ppu)
    fun toCanvas(o: Offset) = Vec2((o.x - origin.x) / ppu, (o.y - origin.y) / ppu)
}

private class Handles(val corners: Map<Corner, Offset>, val rotate: Offset, val topCenter: Offset, val outline: List<Offset>)

private fun handlesFor(sel: Placed, vp: Viewport, rotateDistancePx: Float): Handles {
    val w = sel.layer.frame.width
    val h = sel.layer.frame.height
    fun s(x: Float, y: Float) = vp.toScreen(sel.world.map(Vec2(x, y)))
    val corners = mapOf(
        Corner.TopLeft to s(0f, 0f), Corner.TopRight to s(w, 0f),
        Corner.BottomRight to s(w, h), Corner.BottomLeft to s(0f, h),
    )
    val top = s(w / 2f, 0f)
    val center = s(w / 2f, h / 2f)
    var up = top - center
    up = if (up.getDistance() < 1f) Offset(0f, -1f) else up / up.getDistance()
    return Handles(corners, top + up * rotateDistancePx, top, listOf(corners[Corner.TopLeft]!!, corners[Corner.TopRight]!!, corners[Corner.BottomRight]!!, corners[Corner.BottomLeft]!!))
}

private fun Placed.contains(p: Vec2): Boolean {
    val l = world.inverse().map(p)
    return l.x in 0f..layer.frame.width && l.y in 0f..layer.frame.height
}

private const val MIN_ZOOM = 0.5f
private const val MAX_ZOOM = 8f

/**
 * The live canvas. It renders the project with the shared [dev.widgetmaker.render.WidgetRenderer],
 * then draws the editor overlay (bounds, selection, handles, snap guides, marquee, rulers) on top.
 *
 * Gestures:
 * - Tap a layer to select it; tap empty space to deselect; double-tap empty space to reset the zoom.
 * - Long-press a layer to add it to (or remove it from) the selection.
 * - Drag a selected layer to move the whole selection; drag on empty space to marquee-select.
 * - Two fingers on a selected layer pinch and twist it. Two fingers elsewhere zoom and pan the canvas.
 * Keyboard (hardware or emulator):
 * - Arrows nudge 1 unit (Shift: 10). Delete removes. Esc deselects.
 * - Ctrl+Z / Ctrl+Y undo and redo. Ctrl+D duplicates, Ctrl+A selects all, Ctrl+G groups.
 * - Ctrl + / Ctrl − / Ctrl 0 zoom.
 * TalkBack gets a description of the canvas plus actions (select next/previous, move, delete).
 */
@Composable
fun EditorCanvas(state: EditorState, vm: EditorViewModel, modifier: Modifier = Modifier) {
    val renderer = LocalRenderer.current
    val data = LocalDataSnapshot.current
    val haptics = LocalHapticFeedback.current
    val measurer = rememberTextMeasurer()
    var size by remember { mutableStateOf(IntSize.Zero) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var pan by remember { mutableStateOf(Offset.Zero) }
    var marquee by remember { mutableStateOf<Rect?>(null) }
    val focus = remember { FocusRequester() }

    val project = state.project
    val flipRequests by vm.flipPreview.collectAsState()
    val flips = rememberFlips(project, data, flipRequests)
    // A 3D design leans and follows the phone's tilt while nothing is selected; it lies flat while
    // you edit, so the handles line up with the layers.
    val editing = state.selectionIds.isNotEmpty()
    val phoneTilt by dev.widgetmaker.editor.rememberPhoneTilt(project.depth != null && !editing)
    val sandSway by dev.widgetmaker.editor.rememberSandSway(remember(project) { dev.widgetmaker.model.Glasses.sways(project) })
    val shownProject = if (editing && project.depth != null) project.copy(depth = null) else project
    val wallpaper = dev.widgetmaker.editor.panels.LocalWallpaperAccess.current
    var canvasInWindow by remember { mutableStateOf(Offset.Zero) }
    val pad = 20f
    val fitPpu = if (size.width == 0) 1f else
        min((size.width - pad * 4) / project.width, (size.height - pad * 4) / project.height).coerceAtLeast(0.1f)
    val ppu = fitPpu * zoom
    val vp = Viewport(ppu, Offset((size.width - project.width * ppu) / 2f, (size.height - project.height * ppu) / 2f) + pan)
    val currentVp by rememberUpdatedState(vp)
    val currentState by rememberUpdatedState(state)

    /** Zooms by [factor], keeping the design point under [anchor] (screen px) where it is. */
    fun zoomAt(anchor: Offset, factor: Float) {
        val p = currentVp.toCanvas(anchor)
        val newZoom = (zoom * factor).coerceIn(MIN_ZOOM, MAX_ZOOM)
        val newPpu = fitPpu * newZoom
        val centered = Offset((size.width - project.width * newPpu) / 2f, (size.height - project.height * newPpu) / 2f)
        zoom = newZoom
        pan = anchor - Offset(p.x * newPpu, p.y * newPpu) - centered
    }

    fun resetZoom() { zoom = 1f; pan = Offset.Zero }
    // A new widget size re-fits the view.
    androidx.compose.runtime.LaunchedEffect(project.width, project.height) { resetZoom() }
    val currentZoomAt by rememberUpdatedState(::zoomAt)

    // A small haptic tick when a snap guide appears.
    val snapping = state.guides.isNotEmpty()
    LaunchedEffect(snapping) { if (snapping) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove) }

    var lastTapId by remember { mutableStateOf<String?>(null) }
    var lastTapAt by remember { mutableStateOf(0L) }
    var lastEmptyTapAt by remember { mutableStateOf(0L) }

    // ---- Accessibility: describe the canvas and offer actions in place of fine gestures. ----
    val flat = remember(project.layers) { LayerTree.flatten(project.layers).filter { it.layer.visible } }
    val selectedNames = state.selectionIds.mapNotNull { id -> LayerTree.find(project.layers, id)?.name }
    val description = buildString {
        append("Widget canvas, ${flat.size} layers. ")
        append(if (selectedNames.isEmpty()) "Nothing selected." else "Selected: ${selectedNames.joinToString()}.")
    }
    fun selectStep(step: Int) {
        if (flat.isEmpty()) return
        val i = flat.indexOfFirst { it.layer.id == currentState.selectedId }
        vm.select(flat[((if (i < 0) 0 else i + step) % flat.size + flat.size) % flat.size].layer.id)
    }
    val actions = buildList {
        add(CustomAccessibilityAction("Select next layer") { selectStep(1); true })
        add(CustomAccessibilityAction("Select previous layer") { selectStep(-1); true })
        if (state.selectedId != null) {
            add(CustomAccessibilityAction("Move left") { vm.nudge(-4f, 0f); true })
            add(CustomAccessibilityAction("Move right") { vm.nudge(4f, 0f); true })
            add(CustomAccessibilityAction("Move up") { vm.nudge(0f, -4f); true })
            add(CustomAccessibilityAction("Move down") { vm.nudge(0f, 4f); true })
            add(CustomAccessibilityAction("Delete selection") { vm.deleteSelected(); true })
            add(CustomAccessibilityAction("Deselect") { vm.select(null); true })
        }
        if (zoom != 1f || pan != Offset.Zero) add(CustomAccessibilityAction("Reset zoom") { resetZoom(); true })
    }

    Box(
        modifier
            .onSizeChanged { size = it }
            .semantics { contentDescription = description; customActions = actions }
            .focusRequester(focus)
            .focusable()
            .onPreviewKeyEvent { e ->
                if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                val step = if (e.isShiftPressed) 10f else 1f
                val ctrl = e.isCtrlPressed
                val center = Offset(size.width / 2f, size.height / 2f)
                when {
                    e.key == Key.DirectionLeft -> { vm.nudge(-step, 0f); true }
                    e.key == Key.DirectionRight -> { vm.nudge(step, 0f); true }
                    e.key == Key.DirectionUp -> { vm.nudge(0f, -step); true }
                    e.key == Key.DirectionDown -> { vm.nudge(0f, step); true }
                    e.key == Key.Delete || e.key == Key.Backspace -> { vm.deleteSelected(); true }
                    e.key == Key.Escape -> { vm.select(null); true }
                    ctrl && e.key == Key.Z && e.isShiftPressed -> { vm.redo(); true }
                    ctrl && e.key == Key.Z -> { vm.undo(); true }
                    ctrl && e.key == Key.Y -> { vm.redo(); true }
                    ctrl && e.key == Key.D -> { vm.duplicateSelected(); true }
                    ctrl && e.key == Key.A -> { vm.selectAll(); true }
                    ctrl && e.key == Key.G -> { vm.groupSelection(); true }
                    ctrl && (e.key == Key.Equals || e.key == Key.Plus || e.key == Key.NumPadAdd) -> { zoomAt(center, 1.25f); true }
                    ctrl && (e.key == Key.Minus || e.key == Key.NumPadSubtract) -> { zoomAt(center, 0.8f); true }
                    ctrl && e.key == Key.Zero -> { resetZoom(); true }
                    else -> false
                }
            }
            .pointerInput(Unit) {
                val handleRadius = 24.dp.toPx()
                val rotateDistance = 30.dp.toPx()
                val longPress = viewConfiguration.longPressTimeoutMillis
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    runCatching { focus.requestFocus() }
                    val v = currentVp
                    val s = currentState
                    val downCanvas = v.toCanvas(down.position)
                    val single = s.selectedId?.takeIf { !s.isMulti }?.let { LayerTree.place(s.project.layers, it) }?.takeIf { !it.layer.locked }

                    // 0) Cut-out handles: drag the hole of a ring or notch directly.
                    val cutIndex = (single?.layer as? Layer.Shape)?.let { shape ->
                        cutoutCenters(single, shape, v).withIndex()
                            .filter { (it.value - down.position).getDistance() < handleRadius * 0.8f }
                            .minByOrNull { (it.value - down.position).getDistance() }?.index
                    }
                    if (cutIndex != null) {
                        down.consume()
                        vm.beginCutoutDrag(cutIndex)
                        while (true) {
                            val ev = awaitPointerEvent()
                            val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                            if (!ch.pressed) break
                            val d = ch.position - down.position
                            vm.dragCutout(Vec2(d.x / currentVp.ppu, d.y / currentVp.ppu))
                            ch.consume()
                        }
                        vm.endGesture()
                        return@awaitEachGesture
                    }

                    // 1) Resize and rotate handles (single selection only).
                    var handleMode = Interaction.None
                    var corner: Corner? = null
                    if (single != null) {
                        val h = handlesFor(single, v, rotateDistance)
                        corner = h.corners.entries.filter { (it.value - down.position).getDistance() < handleRadius }
                            .minByOrNull { (it.value - down.position).getDistance() }?.key
                        handleMode = when {
                            corner != null -> Interaction.Resize
                            (h.rotate - down.position).getDistance() < handleRadius -> Interaction.Rotate
                            else -> Interaction.None
                        }
                    }
                    if (handleMode != Interaction.None) {
                        down.consume()
                        vm.beginGesture(handleMode)
                        while (true) {
                            val ev = awaitPointerEvent()
                            val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                            if (!ch.pressed) break
                            val p = currentVp.toCanvas(ch.position)
                            if (handleMode == Interaction.Resize) {
                                vm.dragResize(corner!!, p, keepAspect = ev.changes.count { it.pressed } > 1)
                            } else vm.dragRotate(p, downCanvas)
                            ch.consume()
                        }
                        vm.endGesture()
                        return@awaitEachGesture
                    }

                    // 2) What's under the finger. A selected layer stays grabbable even under others.
                    val selectedPlaced = s.selectionIds.mapNotNull { LayerTree.place(s.project.layers, it) }
                    val target: Placed? = selectedPlaced.firstOrNull { it.contains(downCanvas) && !it.layer.locked }
                        ?: vm.hitTest(downCanvas, slopUnits = 10.dp.toPx() / v.ppu)
                    val targetSelected = target != null && target.layer.id in s.selectionIds

                    val slop = viewConfiguration.touchSlop
                    var moved = false
                    var pinching = false
                    var canvasZooming = false
                    var longPressed = false
                    var layerZoom = 1f
                    var rotation = 0f
                    var layerPan = Offset.Zero
                    while (true) {
                        // While a finger rests on a layer, wait with a timeout so a long-press can fire.
                        val watchLongPress = target != null && !moved && !pinching && !canvasZooming && !longPressed
                        val ev = if (watchLongPress) {
                            val remaining = longPress - (SystemClock.uptimeMillis() - down.uptimeMillis)
                            withTimeoutOrNull(remaining.coerceAtLeast(1L)) { awaitPointerEvent() }
                        } else awaitPointerEvent()
                        if (ev == null) {
                            // Long-press: add to (or remove from) the selection.
                            longPressed = true
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            vm.toggleInSelection(target!!.layer.id)
                            continue
                        }
                        val pressed = ev.changes.filter { it.pressed }
                        if (pressed.isEmpty()) break
                        if (longPressed) { ev.changes.forEach { it.consume() }; continue }

                        if (pressed.size >= 2 && !moved) {
                            val selectedLayer = currentState.selected
                            val pinchLayer = !canvasZooming && targetSelected && !currentState.isMulti && selectedLayer != null && !selectedLayer.locked
                            if (pinchLayer || pinching) {
                                if (!pinching) { vm.beginGesture(Interaction.Pinch); pinching = true }
                                layerZoom *= ev.calculateZoom()
                                rotation += ev.calculateRotation()
                                layerPan += ev.calculatePan()
                                vm.pinch(layerZoom, rotation, Vec2(layerPan.x / currentVp.ppu, layerPan.y / currentVp.ppu))
                            } else {
                                // Canvas zoom and pan.
                                canvasZooming = true
                                currentZoomAt(ev.calculateCentroid(), ev.calculateZoom())
                                pan += ev.calculatePan()
                            }
                            ev.changes.forEach { it.consume() }
                            continue
                        }
                        if (pinching || canvasZooming) continue
                        val ch = ev.changes.firstOrNull { it.id == down.id } ?: continue
                        val total = ch.position - down.position
                        if (!moved && total.getDistance() > slop) {
                            moved = true
                            if (target != null) {
                                if (!targetSelected) vm.select(target.layer.id)
                                vm.beginGesture(Interaction.Move)
                            }
                        }
                        if (moved) {
                            if (target != null) {
                                vm.dragMove(Vec2(total.x / currentVp.ppu, total.y / currentVp.ppu), snapThreshold = 6.dp.toPx() / currentVp.ppu)
                            } else {
                                val a = downCanvas
                                val b = currentVp.toCanvas(ch.position)
                                marquee = Rect(min(a.x, b.x), min(a.y, b.y), max(a.x, b.x), max(a.y, b.y))
                            }
                            ch.consume()
                        }
                    }

                    when {
                        longPressed || canvasZooming -> Unit
                        pinching -> vm.endGesture()
                        moved && target != null -> vm.endGesture()
                        moved -> { marquee?.let { vm.selectInRect(it) }; marquee = null }
                        target == null -> {
                            val now = System.currentTimeMillis()
                            if (now - lastEmptyTapAt < 350) resetZoom()
                            lastEmptyTapAt = now
                            vm.select(null)
                        }
                        else -> {
                            if (!targetSelected || currentState.isMulti) vm.select(target.layer.id)
                            val now = System.currentTimeMillis()
                            if (target.layer is Layer.Text && lastTapId == target.layer.id && now - lastTapAt < 350) vm.requestTextEdit()
                            lastTapId = target.layer.id
                            lastTapAt = now
                        }
                    }
                }
            },
    ) {
        Canvas(Modifier.fillMaxSize().onGloballyPositioned { canvasInWindow = it.positionInWindow() }) {
            if (state.showGrid) drawGrid(vp)
            // The widget itself, drawn by the shared renderer.
            drawIntoCanvas { c ->
                val n = c.nativeCanvas
                val save = n.save()
                n.translate(vp.origin.x, vp.origin.y)
                // Frosted layers blur the piece of the editor's wallpaper that sits behind them.
                val wp = wallpaper
                val backdrop = wp?.image?.takeIf { wp.boxInWindow.width > 0f }?.let { img ->
                    val designToBox = android.graphics.Matrix().apply {
                        setScale(vp.ppu, vp.ppu)
                        postTranslate(vp.origin.x + canvasInWindow.x - wp.boxInWindow.left, vp.origin.y + canvasInWindow.y - wp.boxInWindow.top)
                    }
                    dev.widgetmaker.render.Backdrop.onScreen(img, wp.boxInWindow.width, wp.boxInWindow.height, designToBox, wp.alignX)
                }
                renderer.sway = sandSway
                renderer.draw(n, shownProject, vp.ppu, data, flips = flips, backdrop = backdrop, tilt = phoneTilt)
                renderer.sway = 0f
                n.restoreToCount(save)
            }
            // Widget bounds.
            drawRoundRect(
                color = Color.White.copy(alpha = 0.45f),
                topLeft = vp.origin,
                size = Size(project.width * vp.ppu, project.height * vp.ppu),
                cornerRadius = CornerRadius(6.dp.toPx()),
                style = Stroke(1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx()))),
            )
            state.guides.forEach { drawGuide(it, vp) }
            val placed = state.selectionIds.mapNotNull { LayerTree.place(project.layers, it) }
            if (placed.size == 1) drawSelection(placed.single(), vp, state.interaction, measurer)
            else if (placed.size > 1) drawMultiSelection(placed, vp, measurer)
            marquee?.let { m ->
                val a = vp.toScreen(Vec2(m.left, m.top))
                val b = vp.toScreen(Vec2(m.right, m.bottom))
                drawRect(StudioColors.Selection.copy(alpha = 0.12f), a, Size(b.x - a.x, b.y - a.y))
                drawRect(StudioColors.Selection, a, Size(b.x - a.x, b.y - a.y), style = Stroke(1.dp.toPx()))
            }
            if (state.showRulers) drawRulers(vp, project.width, project.height, placed, measurer)
        }
        if (zoom != 1f || pan != Offset.Zero) {
            AssistChip(
                onClick = { resetZoom() },
                label = { Text("${(zoom * 100).roundToInt()}% · Reset") },
                shape = CircleShape,
                colors = AssistChipDefaults.assistChipColors(containerColor = Color.Black.copy(alpha = 0.45f), labelColor = Color.White),
                border = null,
                modifier = Modifier.align(Alignment.BottomStart).padding(start = 28.dp, bottom = 8.dp),
            )
        }
    }
}

private fun DrawScope.drawGuide(g: Guide, vp: Viewport) {
    val a = vp.toScreen(Vec2(g.x1, g.y1))
    val b = vp.toScreen(Vec2(g.x2, g.y2))
    when (g.kind) {
        Guide.Kind.Spacing -> {
            drawLine(StudioColors.GuideSpacing, a, b, strokeWidth = 1.5.dp.toPx())
            val d = b - a
            val len = d.getDistance().coerceAtLeast(1f)
            val n = Offset(-d.y / len, d.x / len) * 5.dp.toPx()
            drawLine(StudioColors.GuideSpacing, a - n, a + n, strokeWidth = 1.5.dp.toPx())
            drawLine(StudioColors.GuideSpacing, b - n, b + n, strokeWidth = 1.5.dp.toPx())
        }
        Guide.Kind.Center -> drawLine(StudioColors.GuideAlign, a, b, strokeWidth = 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx())))
        Guide.Kind.Align -> drawLine(StudioColors.GuideAlign, a, b, strokeWidth = 1.dp.toPx())
    }
}

private fun outlinePath(sel: Placed, vp: Viewport): Path {
    val f = sel.layer.frame
    val pts = listOf(Vec2(0f, 0f), Vec2(f.width, 0f), Vec2(f.width, f.height), Vec2(0f, f.height)).map { vp.toScreen(sel.world.map(it)) }
    return Path().apply { moveTo(pts[0].x, pts[0].y); pts.drop(1).forEach { lineTo(it.x, it.y) }; close() }
}

private fun DrawScope.drawSelection(sel: Placed, vp: Viewport, interaction: Interaction, measurer: TextMeasurer) {
    val h = handlesFor(sel, vp, 30.dp.toPx())
    val locked = sel.layer.locked
    drawPath(
        outlinePath(sel, vp), StudioColors.Selection,
        style = Stroke(1.5.dp.toPx(), pathEffect = if (locked) PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx())) else null),
    )
    if (locked) return
    (sel.layer as? Layer.Shape)?.takeIf { it.booleanOps.isNotEmpty() && interaction != Interaction.Move }?.let { drawCutoutHandles(sel, it, vp) }
    if (interaction != Interaction.Move && interaction != Interaction.Pinch) {
        drawLine(StudioColors.Selection, h.topCenter, h.rotate, strokeWidth = 1.5.dp.toPx())
        drawCircle(Color.White, 8.dp.toPx(), h.rotate)
        drawCircle(StudioColors.Selection, 8.dp.toPx(), h.rotate, style = Stroke(1.5.dp.toPx()))
        drawCircle(StudioColors.Selection, 2.5.dp.toPx(), h.rotate)
        h.corners.values.forEach {
            drawCircle(Color.White, 6.5.dp.toPx(), it)
            drawCircle(StudioColors.Selection, 6.5.dp.toPx(), it, style = Stroke(1.5.dp.toPx()))
        }
    }
    val f = sel.layer.frame
    val label = when (interaction) {
        Interaction.Rotate -> "${f.rotation.roundToInt()}°"
        Interaction.Resize, Interaction.Pinch -> "${f.width.roundToInt()} × ${f.height.roundToInt()}"
        Interaction.Move -> "${f.x.roundToInt()}, ${f.y.roundToInt()}"
        Interaction.MoveCutout -> "Moving cut-out"
        Interaction.None -> null
    } ?: return
    drawBadge(label, h.outline, measurer)
}

/** Every selected layer outlined, plus one dashed box around them all. */
private fun DrawScope.drawMultiSelection(placed: List<Placed>, vp: Viewport, measurer: TextMeasurer) {
    val corners = mutableListOf<Offset>()
    placed.forEach { p ->
        drawPath(outlinePath(p, vp), StudioColors.Selection, style = Stroke(1.5.dp.toPx()))
        val f = p.layer.frame
        listOf(Vec2(0f, 0f), Vec2(f.width, 0f), Vec2(f.width, f.height), Vec2(0f, f.height)).forEach { corners += vp.toScreen(p.world.map(it)) }
    }
    val l = corners.minOf { it.x }
    val t = corners.minOf { it.y }
    val r = corners.maxOf { it.x }
    val b = corners.maxOf { it.y }
    val gap = 6.dp.toPx()
    drawRect(
        StudioColors.Selection, Offset(l - gap, t - gap), Size(r - l + gap * 2, b - t + gap * 2),
        style = Stroke(1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()))),
    )
    drawBadge("${placed.size} layers", listOf(Offset(l, t), Offset(r, t), Offset(r, b + gap), Offset(l, b + gap)), measurer)
}

private fun DrawScope.drawBadge(label: String, outline: List<Offset>, measurer: TextMeasurer) {
    val layout = measurer.measure(label, TextStyle(color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold))
    val bottom = outline.maxBy { it.y }
    val cx = outline.sumOf { it.x.toDouble() }.toFloat() / outline.size
    val tl = Offset(cx - layout.size.width / 2f - 8.dp.toPx(), bottom.y + 10.dp.toPx())
    drawRoundRect(
        StudioColors.Selection, topLeft = tl,
        size = Size(layout.size.width + 16.dp.toPx(), layout.size.height + 6.dp.toPx()),
        cornerRadius = CornerRadius(20.dp.toPx()),
    )
    drawText(layout, topLeft = tl + Offset(8.dp.toPx(), 3.dp.toPx()))
}

/**
 * Rulers along the top and left edges, in design units. The widget's extent is shaded, the
 * selection's extent is highlighted, and the tick spacing adapts to the zoom.
 */
private fun DrawScope.drawRulers(vp: Viewport, w: Float, h: Float, selection: List<Placed>, measurer: TextMeasurer) {
    val t = 18.dp.toPx()
    val bg = Color.Black.copy(alpha = 0.45f)
    val tick = Color.White.copy(alpha = 0.6f)
    drawRect(bg, Offset.Zero, Size(size.width, t))
    drawRect(bg, Offset(0f, t), Size(t, size.height - t))
    drawRect(Color.White.copy(alpha = 0.10f), Offset(vp.origin.x, 0f), Size(w * vp.ppu, t))
    drawRect(Color.White.copy(alpha = 0.10f), Offset(0f, vp.origin.y), Size(t, h * vp.ppu))
    if (selection.isNotEmpty()) {
        val pts = selection.flatMap { p ->
            val f = p.layer.frame
            listOf(Vec2(0f, 0f), Vec2(f.width, 0f), Vec2(f.width, f.height), Vec2(0f, f.height)).map { p.world.map(it) }
        }
        val a = vp.toScreen(Vec2(pts.minOf { it.x }, pts.minOf { it.y }))
        val b = vp.toScreen(Vec2(pts.maxOf { it.x }, pts.maxOf { it.y }))
        drawRect(StudioColors.Selection.copy(alpha = 0.7f), Offset(a.x, t - 4.dp.toPx()), Size(b.x - a.x, 4.dp.toPx()))
        drawRect(StudioColors.Selection.copy(alpha = 0.7f), Offset(t - 4.dp.toPx(), a.y), Size(4.dp.toPx(), b.y - a.y))
    }
    // Ticks at least 6dp apart, labelled every 5th tick.
    val minPx = 6.dp.toPx()
    val step = listOf(1f, 2f, 5f, 10f, 20f, 50f, 100f, 200f).firstOrNull { it * vp.ppu >= minPx } ?: 500f
    val style = TextStyle(color = Color.White.copy(alpha = 0.8f), fontSize = 8.sp)
    fun ticks(horizontal: Boolean) {
        val origin = if (horizontal) vp.origin.x else vp.origin.y
        val extent = if (horizontal) size.width else size.height
        val first = (-origin / vp.ppu / step).toInt() - 1
        val last = ((extent - origin) / vp.ppu / step).toInt() + 1
        for (i in first..last) {
            val units = i * step
            val pos = origin + units * vp.ppu
            if (pos < t) continue
            val major = i % 5 == 0
            val len = if (major) t * 0.55f else t * 0.25f
            if (horizontal) drawLine(tick, Offset(pos, t - len), Offset(pos, t), 1f)
            else drawLine(tick, Offset(t - len, pos), Offset(t, pos), 1f)
            if (major) {
                val layout = measurer.measure(units.roundToInt().toString(), style)
                if (horizontal) drawText(layout, topLeft = Offset(pos + 2f, 1f))
                else drawText(layout, topLeft = Offset(1f, pos + 1f))
            }
        }
    }
    ticks(horizontal = true)
    ticks(horizontal = false)
    drawRect(Color.Black.copy(alpha = 0.6f), Offset.Zero, Size(t, t))
}

/** Screen positions of the centers of a shape's boolean-op frames. */
private fun cutoutCenters(sel: Placed, shape: Layer.Shape, vp: Viewport): List<Offset> =
    shape.booleanOps.map { op -> vp.toScreen(sel.world.map(op.frame.center)) }

private fun DrawScope.drawCutoutHandles(sel: Placed, shape: Layer.Shape, vp: Viewport) {
    val dash = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))
    shape.booleanOps.forEach { op ->
        val m = sel.world * op.frame.toParent()
        val pts = listOf(Vec2(0f, 0f), Vec2(op.frame.width, 0f), Vec2(op.frame.width, op.frame.height), Vec2(0f, op.frame.height)).map { vp.toScreen(m.map(it)) }
        val outline = Path().apply { moveTo(pts[0].x, pts[0].y); pts.drop(1).forEach { lineTo(it.x, it.y) }; close() }
        drawPath(outline, StudioColors.GuideSpacing, style = Stroke(1.dp.toPx(), pathEffect = dash))
        val c = vp.toScreen(sel.world.map(op.frame.center))
        val r = 7.dp.toPx()
        // A diamond handle sets it apart from the round corner handles.
        val diamond = Path().apply { moveTo(c.x, c.y - r); lineTo(c.x + r, c.y); lineTo(c.x, c.y + r); lineTo(c.x - r, c.y); close() }
        drawPath(diamond, Color.White)
        drawPath(diamond, StudioColors.GuideSpacing, style = Stroke(1.5.dp.toPx()))
    }
}

/** Lines every 10 design units, and stronger ones on each launcher cell, lined up with the widget. */
private fun DrawScope.drawGrid(vp: Viewport) {
    val step = 10f * vp.ppu
    if (step < 3f) return
    val cell = dev.widgetmaker.model.WidgetSize.CELL * vp.ppu
    val fine = Color.White.copy(alpha = 0.08f)
    val strong = Color.White.copy(alpha = 0.22f)
    val w = 1.dp.toPx()
    fun lines(from: Float, extent: Float, vertical: Boolean) {
        var i = kotlin.math.floor(-from / step).toInt()
        while (true) {
            val p = from + i * step
            if (p > extent) break
            val onCell = kotlin.math.abs((i * step / cell) - kotlin.math.round(i * step / cell)) < 0.01f
            val col = if (onCell) strong else fine
            if (vertical) drawLine(col, Offset(p, 0f), Offset(p, size.height), w) else drawLine(col, Offset(0f, p), Offset(size.width, p), w)
            i++
        }
    }
    lines(vp.origin.x, size.width, vertical = true)
    lines(vp.origin.y, size.height, vertical = false)
}
