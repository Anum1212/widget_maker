package dev.widgetmaker.app.widget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import dev.widgetmaker.model.withTimer
import dev.widgetmaker.app.data.AssetRepository
import dev.widgetmaker.app.data.ProjectLibraryImpl
import dev.widgetmaker.app.providers.DeviceData
import dev.widgetmaker.editor.theme.StudioTheme
import dev.widgetmaker.model.Placement
import dev.widgetmaker.model.ScaleMode
import dev.widgetmaker.model.WidgetProject
import dev.widgetmaker.render.FileRenderAssets
import dev.widgetmaker.render.WidgetRenderer
import kotlinx.coroutines.launch

/**
 * Shown when the widget is placed, or later from the launcher's widget settings. The user picks
 * **which design** this widget shows and **how it fits** the cell area. Android 12+ makes this
 * step optional; a widget placed without it shows the default design.
 */
class WidgetConfigureActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val id = intent?.extras?.getInt(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            ?: AppWidgetManager.INVALID_APPWIDGET_ID
        // Backing out cancels placement, as Android expects.
        setResult(RESULT_CANCELED, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id))
        if (id == AppWidgetManager.INVALID_APPWIDGET_ID) { finish(); return }

        val library = ProjectLibraryImpl.get(this)
        val renderer = WidgetRenderer(FileRenderAssets(AssetRepository.assetsDir(this)) { dev.widgetmaker.app.providers.phoneImage(it) })
        val opts = AppWidgetManager.getInstance(this).getAppWidgetOptions(id)
        val w = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0).takeIf { it > 0 } ?: 320
        val h = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0).takeIf { it > 0 } ?: 120
        val cellRatio = (w.toFloat() / h).coerceIn(0.4f, 4f)

        setContent {
            StudioTheme {
                var designs by remember { mutableStateOf<List<WidgetProject>>(emptyList()) }
                var selected by remember { mutableStateOf<String?>(null) }
                var mode by remember { mutableStateOf(WidgetSettings.scaleMode(this, id)) }
                LaunchedEffect(Unit) {
                    val all = library.summaries().mapNotNull { library.load(it.id) }
                    // The design this widget was added with, when it came from the app, else the default.
                    selected = library.boundProjectId(id) ?: all.firstOrNull()?.id
                    designs = all.sortedByDescending { it.id == selected }
                }
                val project = designs.firstOrNull { it.id == selected }
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    Column(
                        Modifier.safeDrawingPadding().padding(20.dp).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Text("Which design?", style = MaterialTheme.typography.titleMedium)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(designs, key = { it.id }) { p ->
                                Surface(
                                    onClick = { selected = p.id },
                                    shape = MaterialTheme.shapes.medium,
                                    border = BorderStroke(if (p.id == selected) 2.dp else 1.dp, if (p.id == selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.width(132.dp),
                                ) {
                                    Column(Modifier.padding(8.dp)) {
                                        Preview(p, ScaleMode.Fit, p.width / p.height, renderer)
                                        Spacer(Modifier.height(6.dp))
                                        Text(p.name, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                        if (project != null) {
                            Text("How should it fit?", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Your widget area on the home screen may be a different shape from your design.",
                                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(
                                    Triple(ScaleMode.Fit, "Fit", "Show everything"),
                                    Triple(ScaleMode.Fill, "Fill", "Edge to edge, trims the sides"),
                                    Triple(ScaleMode.Stretch, "Stretch", "Spread out to the whole area"),
                                ).forEach { (m, label, hint) ->
                                    Surface(
                                        onClick = { mode = m },
                                        shape = MaterialTheme.shapes.large,
                                        border = BorderStroke(if (mode == m) 2.dp else 1.dp, if (mode == m) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Column(Modifier.padding(8.dp)) {
                                            Preview(project, m, cellRatio, renderer)
                                            Spacer(Modifier.height(8.dp))
                                            Text(label, style = MaterialTheme.typography.labelLarge)
                                            Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                        }
                        Button(
                            enabled = selected != null,
                            onClick = {
                                val projectId = selected ?: return@Button
                                WidgetSettings.setScaleMode(this@WidgetConfigureActivity, id, mode)
                                lifecycleScope.launch {
                                    library.bind(id, projectId)
                                    WidgetUpdater.update(this@WidgetConfigureActivity, intArrayOf(id), force = true)
                                    RefreshScheduler.schedule(this@WidgetConfigureActivity)
                                    setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id))
                                    finish()
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("Done") }
                    }
                }
            }
        }
    }

    /** [project] drawn by the real renderer into an area of [ratio], placed with [mode]. */
    @Composable
    private fun Preview(project: WidgetProject, mode: ScaleMode, ratio: Float, renderer: WidgetRenderer) {
        val data = remember(project) { DeviceData.get(this).snapshot(project.state).withTimer(project.timer) }
        val shown = remember(project, mode, ratio) { dev.widgetmaker.model.WidgetSize.trimmed(project).let { if (mode == ScaleMode.Stretch) dev.widgetmaker.model.WidgetSize.stretchTo(it, ratio) else it } }
        Canvas(
            Modifier.fillMaxWidth().aspectRatio(ratio).clip(MaterialTheme.shapes.medium)
                .background(Brush.linearGradient(listOf(Color(0xFF2B1E5C), Color(0xFF0F4C5C)))),
        ) {
            val p = Placement.compute(mode, shown.width, shown.height, size.width, size.height)
            drawIntoCanvas { c ->
                val n = c.nativeCanvas
                val save = n.save()
                n.clipRect(0f, 0f, size.width, size.height)
                n.translate(p.offsetX, p.offsetY)
                renderer.draw(n, shown, p.scale, data)
                n.restoreToCount(save)
            }
        }
    }
}
