package dev.widgetmaker.app.timer

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import dev.widgetmaker.app.data.ProjectLibraryImpl
import dev.widgetmaker.editor.theme.StudioTheme
import dev.widgetmaker.model.Fill
import dev.widgetmaker.model.Glasses
import dev.widgetmaker.model.TimerRun
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import dev.widgetmaker.model.Timers
import kotlinx.coroutines.launch

/**
 * The time setup a timer widget opens: three wheels (hours, minutes, seconds, up to 23:59:59) and a
 * few common times. Start saves the time to the widget and starts it.
 */
class TimerSetupActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val projectId = intent.getStringExtra(EXTRA_PROJECT) ?: return finish()
        setContent {
            StudioTheme(dark = true) {
                Box(
                    Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f))
                        .clickable(remember { MutableInteractionSource() }, null) { finish() },
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    SetupCard(projectId, onDone = ::finish)
                }
            }
        }
    }

    override fun finish() {
        super.finish()
        @Suppress("DEPRECATION") overridePendingTransition(0, android.R.anim.fade_out)
    }

    companion object {
        private const val EXTRA_PROJECT = "project"

        fun intent(context: Context, projectId: String): Intent = Intent(context, TimerSetupActivity::class.java)
            .putExtra(EXTRA_PROJECT, projectId)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
    }
}

private val presets = listOf(1, 3, 5, 10, 15, 25, 45, 60)

@Composable
private fun SetupCard(projectId: String, onDone: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    var hours by remember { mutableIntStateOf(0) }
    var minutes by remember { mutableIntStateOf(5) }
    var seconds by remember { mutableIntStateOf(0) }
    var loaded by remember { androidx.compose.runtime.mutableStateOf(false) }
    // A preset sets the wheels by building them again at the new numbers.
    var wheels by remember { mutableIntStateOf(0) }
    var timer by remember { androidx.compose.runtime.mutableStateOf<TimerRun?>(null) }
    var hasGlass by remember { androidx.compose.runtime.mutableStateOf(false) }
    var sand by remember { androidx.compose.runtime.mutableStateOf<Fill?>(null) }
    LaunchedEffect(projectId) {
        // Starts from the widget's last time, so "again" is one tap.
        val p = ProjectLibraryImpl.get(context).storeFor(projectId).load()
        timer = p?.timer
        hasGlass = p != null && Glasses.has(p)
        sand = p?.let(Glasses::sandOf)
        val set = p?.timer?.setSec ?: 0
        if (set > 0) { hours = set / 3600; minutes = set / 60 % 60; seconds = set % 60 }
        loaded = true
    }
    val total = hours * 3600 + minutes * 60 + seconds
    val now = System.currentTimeMillis()
    val t = timer
    val ticking = t != null && t.running && !t.done(now)
    val paused = t != null && !t.running && (t.pausedLeftMs ?: 0L) > 0L && (t.pausedLeftMs ?: 0L) < t.setSec * 1000L

    fun start() {
        scope.launch {
            TimerControl.change(context, projectId) { t, now -> t.set(total).start(now) }
            onDone()
        }
    }
    fun apply(edit: (TimerRun, Long) -> TimerRun) {
        scope.launch {
            TimerControl.change(context, projectId, edit)
            onDone()
        }
    }
    // Without notifications the finished timer can't ring; ask once, then start either way.
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { start() }

    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.padding(16.dp).navigationBarsPadding().widthIn(max = 480.dp).fillMaxWidth()
            .clickable(remember { MutableInteractionSource() }, null) {},
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("Set timer", style = MaterialTheme.typography.titleLarge)
            if (loaded) androidx.compose.runtime.key(wheels) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    Wheel(0..23, hours, "h") { hours = it }
                    Text(":", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(horizontal = 6.dp))
                    Wheel(0..59, minutes, "m") { minutes = it }
                    Text(":", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(horizontal = 6.dp))
                    Wheel(0..59, seconds, "s") { seconds = it }
                }
            } else {
                Spacer(Modifier.height(WHEEL_ROW * 3))
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(presets) { m ->
                    FilterChip(
                        selected = total == m * 60,
                        onClick = { hours = m / 60; minutes = m % 60; seconds = 0; wheels++ },
                        label = { Text(if (m < 60) "$m min" else "1 hour") },
                    )
                }
            }
            val glasses = (total + TimerRun.GLASS_SEC - 1) / TimerRun.GLASS_SEC
            Text(
                when {
                    total == 0 -> "Pick a time to start."
                    hasGlass && glasses > 1 -> "${Timers.clock(total.toLong())}. An hourglass holds 5 minutes, so it turns over ${glasses - 1} ${if (glasses == 2) "time" else "times"}."
                    else -> Timers.clock(total.toLong())
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (hasGlass) SandRow(sand) { f ->
                sand = f
                scope.launch { TimerControl.recolor(context, projectId, f) }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End), verticalAlignment = Alignment.CenterVertically) {
                if (ticking || paused) {
                    TextButton(onClick = { apply { t, _ -> t.reset() } }) { Text("Reset") }
                    androidx.compose.material3.FilledTonalButton(onClick = { apply { t, now -> t.toggle(now) } }) { Text(if (ticking) "Pause" else "Resume") }
                } else {
                    TextButton(onClick = onDone) { Text("Cancel") }
                }
                Button(
                    enabled = total > 0,
                    onClick = {
                        val needs = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                        if (needs) ask.launch(Manifest.permission.POST_NOTIFICATIONS) else start()
                    },
                ) { Text(if (ticking || paused) "Start over" else "Start") }
            }
        }
    }
}

private val WHEEL_ROW = 44.dp

/** A number wheel: drag or fling it, and it settles on a number. */
@Composable
private fun Wheel(range: IntRange, value: Int, unit: String, onChange: (Int) -> Unit) {
    val list = range.toList()
    val state = rememberLazyListState(initialFirstVisibleItemIndex = (value - range.first).coerceIn(0, list.size - 1))
    val centered by remember { derivedStateOf { state.firstVisibleItemIndex + if (state.firstVisibleItemScrollOffset > 0 && state.layoutInfo.visibleItemsInfo.firstOrNull()?.size?.let { state.firstVisibleItemScrollOffset > it / 2 } == true) 1 else 0 } }
    LaunchedEffect(state) {
        snapshotFlow { centered }.collect { onChange(list[it.coerceIn(0, list.size - 1)]) }
    }
    Box(Modifier.width(76.dp).height(WHEEL_ROW * 3), contentAlignment = Alignment.Center) {
        Box(Modifier.fillMaxWidth().height(WHEEL_ROW).background(MaterialTheme.colorScheme.surfaceContainerHighest, RoundedCornerShape(12.dp)))
        LazyColumn(
            state = state,
            flingBehavior = rememberSnapFlingBehavior(state),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = WHEEL_ROW),
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            items(list.size) { i ->
                val near = kotlin.math.abs(i - centered)
                Box(Modifier.height(WHEEL_ROW).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text(
                        list[i].toString().padStart(2, '0') + if (near == 0) " $unit" else "",
                        fontSize = if (near == 0) 26.sp else 20.sp,
                        fontWeight = if (near == 0) FontWeight.SemiBold else FontWeight.Normal,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.alpha(if (near == 0) 1f else 0.4f),
                    )
                }
            }
        }
    }
}

/** Swatches for the hourglass sand; the one in use has a ring. */
@Composable
private fun SandRow(current: Fill?, onPick: (Fill) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Sand color", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Glasses.sands.forEach { (name, fill) ->
                val colors = when (fill) {
                    is Fill.Linear -> fill.stops.map { Color(it.color.value) }
                    is Fill.Solid -> listOf(Color(fill.color.value), Color(fill.color.value))
                    else -> listOf(Color.Gray, Color.Gray)
                }
                val on = fill == current
                Box(
                    Modifier.size(34.dp)
                        .border(if (on) 2.dp else 0.dp, if (on) MaterialTheme.colorScheme.primary else Color.Transparent, CircleShape)
                        .padding(4.dp)
                        .background(Brush.verticalGradient(colors), CircleShape)
                        .semantics { contentDescription = name }
                        .clickable { onPick(fill) },
                )
            }
        }
    }
}
