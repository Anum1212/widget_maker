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
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import dev.widgetmaker.app.data.AssetRepository
import dev.widgetmaker.app.data.ProjectRepository
import dev.widgetmaker.app.providers.DeviceData
import dev.widgetmaker.editor.theme.StudioTheme
import dev.widgetmaker.model.Placement
import dev.widgetmaker.model.ScaleMode
import dev.widgetmaker.model.Templates
import dev.widgetmaker.render.FileRenderAssets
import dev.widgetmaker.render.WidgetRenderer
import kotlinx.coroutines.launch

/**
 * Shown when the widget is placed, or later from the launcher's "widget settings". The user picks
 * how the design fits the cell area: Fit (whole design) or Fill (edge to edge, trimmed). Android 12+
 * makes this step optional, so placing a widget still works in one tap.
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

        val project = ProjectRepository.loadBlocking(this) ?: Templates.starter()
        val data = DeviceData.get(this).snapshot(project.state)
        val renderer = WidgetRenderer(FileRenderAssets(AssetRepository.assetsDir(this)))
        val opts = AppWidgetManager.getInstance(this).getAppWidgetOptions(id)
        // The cell area's aspect ratio, if the launcher reports it already; otherwise a wide 4×2 shape.
        val w = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0).takeIf { it > 0 } ?: 320
        val h = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0).takeIf { it > 0 } ?: 120
        val cellRatio = (w.toFloat() / h).coerceIn(0.4f, 4f)

        setContent {
            StudioTheme {
                var mode by remember { mutableStateOf(WidgetSettings.scaleMode(this, id)) }
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    Column(Modifier.safeDrawingPadding().padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Text("How should “${project.name}” fit?", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Your widget area on the home screen may be a different shape from your design.",
                            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            listOf(ScaleMode.Fit to "Fit · show everything", ScaleMode.Fill to "Fill · edge to edge").forEach { (m, label) ->
                                Surface(
                                    onClick = { mode = m },
                                    shape = MaterialTheme.shapes.large,
                                    border = BorderStroke(if (mode == m) 2.dp else 1.dp, if (mode == m) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Column(Modifier.padding(10.dp)) {
                                        // Preview the cell area with the real renderer.
                                        Canvas(
                                            Modifier.fillMaxWidth().aspectRatio(cellRatio).clip(MaterialTheme.shapes.medium)
                                                .background(Brush.linearGradient(listOf(Color(0xFF2B1E5C), Color(0xFF0F4C5C)))),
                                        ) {
                                            val p = Placement.compute(m, project.width, project.height, size.width, size.height)
                                            drawIntoCanvas { c ->
                                                val n = c.nativeCanvas
                                                val save = n.save()
                                                n.clipRect(0f, 0f, size.width, size.height)
                                                n.translate(p.offsetX, p.offsetY)
                                                renderer.draw(n, project, p.scale, data)
                                                n.restoreToCount(save)
                                            }
                                        }
                                        Spacer(Modifier.height(8.dp))
                                        Text(label, style = MaterialTheme.typography.labelLarge)
                                    }
                                }
                            }
                        }
                        Button(onClick = {
                            WidgetSettings.setScaleMode(this@WidgetConfigureActivity, id, mode)
                            lifecycleScope.launch {
                                WidgetUpdater.update(this@WidgetConfigureActivity, intArrayOf(id), force = true)
                                RefreshScheduler.schedule(this@WidgetConfigureActivity)
                                setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id))
                                finish()
                            }
                        }, modifier = Modifier.fillMaxWidth()) { Text("Done") }
                    }
                }
            }
        }
    }
}
