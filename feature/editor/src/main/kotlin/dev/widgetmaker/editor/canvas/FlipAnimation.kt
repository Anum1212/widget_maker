package dev.widgetmaker.editor.canvas

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import dev.widgetmaker.model.DataFormat
import dev.widgetmaker.model.DataRef
import dev.widgetmaker.model.DataSnapshot
import dev.widgetmaker.model.Flips
import dev.widgetmaker.model.WidgetProject
import dev.widgetmaker.render.FlipFrame
import java.time.LocalDateTime
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** How long one flip takes: the top half falls for half of it, the bottom half settles for the rest. */
const val FLIP_MS = 600

/**
 * Flip cards that are mid-turn right now. A card flips when its data changes (the minute ticks
 * over), and every card flips when [previewRequests] goes up (the "Preview flip" button).
 */
@Composable
fun rememberFlips(project: WidgetProject, data: DataSnapshot, previewRequests: Int): Map<String, FlipFrame> {
    val currentProject by rememberUpdatedState(project)
    var previous by remember { mutableStateOf(data) }
    var turning by remember { mutableStateOf<Pair<DataSnapshot, Set<String>>?>(null) }
    val progress = remember { Animatable(1f) }

    val scope = rememberCoroutineScope()
    var job by remember { mutableStateOf<Job?>(null) }

    // Runs apart from the effects below, so fresh data arriving mid-flip doesn't cut it short.
    fun play(old: DataSnapshot, ids: Set<String>) {
        if (ids.isEmpty()) return
        job?.cancel()
        job = scope.launch {
            try {
                turning = old to ids
                progress.snapTo(0f)
                progress.animateTo(1f, tween(FLIP_MS, easing = FastOutLinearInEasing))
            } finally {
                if (turning?.first === old) turning = null
            }
        }
    }

    LaunchedEffect(data) {
        val old = previous
        previous = data
        if (old != data) play(old, Flips.changed(currentProject, old, data))
    }
    LaunchedEffect(previewRequests) {
        if (previewRequests == 0) return@LaunchedEffect
        // Pretend it was a minute ago, so clocks show the digits they'd flip from.
        val then = LocalDateTime.now().minusMinutes(1)
        val old = DataSnapshot { r -> if (r is DataRef.Time) DataFormat.time(then, r) else data.resolve(r) }
        play(old, Flips.cards(currentProject, data).map { it.group.id }.toSet())
    }

    val t = turning ?: return emptyMap()
    val p = progress.value
    return t.second.associateWith { FlipFrame(t.first, p) }
}
