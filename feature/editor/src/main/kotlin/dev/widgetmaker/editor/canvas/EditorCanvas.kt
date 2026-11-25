package dev.widgetmaker.editor.canvas

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateRotation
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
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
import dev.widgetmaker.model.geometry.Vec2
import dev.widgetmaker.model.tree.LayerTree
import dev.widgetmaker.model.tree.Placed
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

/**
 * The live canvas. It renders the project with the shared [dev.widgetmaker.render.WidgetRenderer],
 * then draws the editor overlay (bounds, selection, handles, snap guides) on top.
 */
@Composable
fun EditorCanvas(state: EditorState, vm: EditorViewModel, modifier: Modifier = Modifier) {
    val renderer = LocalRenderer.current
    val data = LocalDataSnapshot.current
    val haptics = LocalHapticFeedback.current
    val measurer = rememberTextMeasurer()
    var size by remember { mutableStateOf(IntSize.Zero) }

    val project = state.project
    val pad = 20f
    val vp = remember(size, project.width, project.height) {
        if (size.width == 0) Viewport(1f, Offset.Zero) else {
            val ppu = min((size.width - pad * 4) / project.width, (size.height - pad * 4) / project.height).coerceAtLeast(0.1f)
            Viewport(ppu, Offset((size.width - project.width * ppu) / 2f, (size.height - project.height * ppu) / 2f))
        }
    }
    val currentVp by rememberUpdatedState(vp)
    val currentState by rememberUpdatedState(state)

    // A small haptic tick when a snap guide appears.
    val snapping = state.guides.isNotEmpty()
    LaunchedEffect(snapping) { if (snapping) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove) }

    var lastTapId by remember { mutableStateOf<String?>(null) }
    var lastTapAt by remember { mutableStateOf(0L) }

    Box(
        modifier
            .onSizeChanged { size = it }
            .pointerInput(Unit) {
                val handleRadius = 24.dp.toPx()
                val rotateDistance = 30.dp.toPx()
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val v = currentVp
                    val s = currentState
                    val downCanvas = v.toCanvas(down.position)
                    val sel = s.selectedId?.let { LayerTree.place(s.project.layers, it) }?.takeIf { !it.layer.locked }

                    // 0) Cut-out handles: drag the hole of a ring or notch directly.
                    val cutIndex = (sel?.layer as? Layer.Shape)?.let { shape ->
                        cutoutCenters(sel, shape, v).withIndex()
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

                    // 1) Handles on the current selection.
                    var handleMode = Interaction.None
                    var corner: Corner? = null
                    if (sel != null) {
                        val h = handlesFor(sel, v, rotateDistance)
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

                    // 2) Tap / drag / pinch on layers. A selected layer stays grabbable even when others sit on top of it.
                    val target: Placed? = if (sel != null && sel.contains(downCanvas)) sel
                    else vm.hitTest(downCanvas, slopUnits = 10.dp.toPx() / v.ppu)
                    if (target != null && target.layer.id != s.selectedId) vm.select(target.layer.id)

                    val slop = viewConfiguration.touchSlop
                    var moved = false
                    var pinching = false
                    var zoom = 1f
                    var rotation = 0f
                    var pan = Offset.Zero
                    while (true) {
                        val ev = awaitPointerEvent()
                        val pressed = ev.changes.filter { it.pressed }
                        if (pressed.isEmpty()) break
                        val selectedLayer = currentState.selected
                        if (pressed.size >= 2 && selectedLayer != null && !selectedLayer.locked) {
                            if (!pinching) {
                                if (moved) vm.endGesture()
                                vm.beginGesture(Interaction.Pinch)
                                pinching = true
                            }
                            zoom *= ev.calculateZoom()
                            rotation += ev.calculateRotation()
                            pan += ev.calculatePan()
                            vm.pinch(zoom, rotation, Vec2(pan.x / currentVp.ppu, pan.y / currentVp.ppu))
                            ev.changes.forEach { it.consume() }
                        } else if (!pinching && target != null) {
                            val ch = ev.changes.firstOrNull { it.id == down.id } ?: continue
                            val total = ch.position - down.position
                            if (!moved && total.getDistance() > slop) {
                                moved = true
                                vm.beginGesture(Interaction.Move)
                            }
                            if (moved) {
                                vm.dragMove(Vec2(total.x / currentVp.ppu, total.y / currentVp.ppu), snapThreshold = 6.dp.toPx() / currentVp.ppu)
                                ch.consume()
                            }
                        }
                    }
                    if (moved || pinching) {
                        vm.endGesture()
                    } else if (target == null) {
                        vm.select(null)
                    } else {
                        val now = System.currentTimeMillis()
                        if (target.layer is Layer.Text && lastTapId == target.layer.id && now - lastTapAt < 350) vm.requestTextEdit()
                        lastTapId = target.layer.id
                        lastTapAt = now
                    }
                }
            },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            // The widget itself, drawn by the shared renderer.
            drawIntoCanvas { c ->
                val n = c.nativeCanvas
                val save = n.save()
                n.translate(vp.origin.x, vp.origin.y)
                renderer.draw(n, project, vp.ppu, data)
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
            val sel = state.selectedId?.let { LayerTree.place(project.layers, it) }
            if (sel != null) drawSelection(sel, vp, state.interaction, measurer)
        }
    }
}

private fun DrawScope.drawGuide(g: Guide, vp: Viewport) {
    val a = vp.toScreen(Vec2(g.x1, g.y1))
    val b = vp.toScreen(Vec2(g.x2, g.y2))
    when (g.kind) {
        Guide.Kind.Spacing -> {
            drawLine(StudioColors.GuideSpacing, a, b, strokeWidth = 1.5.dp.toPx())
            // End ticks, perpendicular to the segment.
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

private fun DrawScope.drawSelection(sel: Placed, vp: Viewport, interaction: Interaction, measurer: androidx.compose.ui.text.TextMeasurer) {
    val h = handlesFor(sel, vp, 30.dp.toPx())
    val outline = Path().apply {
        moveTo(h.outline[0].x, h.outline[0].y)
        h.outline.drop(1).forEach { lineTo(it.x, it.y) }
        close()
    }
    val locked = sel.layer.locked
    drawPath(
        outline, StudioColors.Selection,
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
    // Live readout while transforming.
    val f = sel.layer.frame
    val label = when (interaction) {
        Interaction.Rotate -> "${f.rotation.roundToInt()}°"
        Interaction.Resize, Interaction.Pinch -> "${f.width.roundToInt()} × ${f.height.roundToInt()}"
        Interaction.Move -> "${f.x.roundToInt()}, ${f.y.roundToInt()}"
        Interaction.MoveCutout -> "Moving cut-out"
        Interaction.None -> null
    } ?: return
    val layout = measurer.measure(label, TextStyle(color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold))
    val bottom = h.outline.maxBy { it.y }
    val cx = h.outline.sumOf { it.x.toDouble() }.toFloat() / 4f
    val tl = Offset(cx - layout.size.width / 2f - 8.dp.toPx(), bottom.y + 10.dp.toPx())
    drawRoundRect(
        StudioColors.Selection, topLeft = tl,
        size = Size(layout.size.width + 16.dp.toPx(), layout.size.height + 6.dp.toPx()),
        cornerRadius = CornerRadius(20.dp.toPx()),
    )
    drawText(layout, topLeft = tl + Offset(8.dp.toPx(), 3.dp.toPx()))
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
