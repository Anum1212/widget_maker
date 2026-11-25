package dev.widgetmaker.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.RemoteViews
import dev.widgetmaker.app.MainActivity
import dev.widgetmaker.app.R
import dev.widgetmaker.app.data.ProjectRepository
import dev.widgetmaker.app.providers.DeviceData
import dev.widgetmaker.model.Templates
import dev.widgetmaker.app.data.AssetRepository
import dev.widgetmaker.render.BitmapRenderer
import dev.widgetmaker.render.FileRenderAssets
import dev.widgetmaker.render.WidgetRenderer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Home-screen host. It renders the project into a bitmap with the same [WidgetRenderer] the
 * editor uses, so the widget matches the editor exactly.
 *
 * In Milestone 1 it refreshes on save, on resize and on the system update period. Milestone 4 adds
 * minute ticks, battery and media receivers, WorkManager, and per-layer tap targets.
 */
class StudioWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = refreshAsync(context, ids)

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, newOptions: Bundle) =
        refreshAsync(context, intArrayOf(id))

    private fun refreshAsync(context: Context, ids: IntArray) {
        val pending = goAsync()
        scope.launch {
            try { render(context, ids) } finally { pending.finish() }
        }
    }

    companion object {
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

        fun refreshAll(context: Context) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, StudioWidgetProvider::class.java))
            if (ids.isNotEmpty()) scope.launch { render(context, ids) }
        }

        private fun render(context: Context, ids: IntArray) {
            val mgr = AppWidgetManager.getInstance(context)
            val project = ProjectRepository.loadBlocking(context) ?: Templates.starter()
            val data = DeviceData.get(context).snapshot(project.state)
            val renderer = WidgetRenderer(FileRenderAssets(AssetRepository.assetsDir(context))) // one per thread; it reuses Paint objects
            val density = context.resources.displayMetrics.density
            val open = PendingIntent.getActivity(
                context, 0, Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            for (id in ids) {
                val (wDp, hDp) = sizeDp(mgr.getAppWidgetOptions(id), project.width, project.height)
                val bmp = BitmapRenderer.render(project, (wDp * density).toInt(), (hDp * density).toInt(), data, renderer)
                val views = RemoteViews(context.packageName, R.layout.widget_root).apply {
                    setImageViewBitmap(R.id.widget_image, bmp)
                    setOnClickPendingIntent(R.id.widget_root, open)
                }
                mgr.updateAppWidget(id, views)
            }
        }

        /** Portrait size: launchers report min width and max height for portrait orientation. */
        private fun sizeDp(o: Bundle, fallbackW: Float, fallbackH: Float): Pair<Float, Float> {
            val w = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0)
            val h = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0)
            return (if (w > 0) w.toFloat() else fallbackW) to (if (h > 0) h.toFloat() else fallbackH)
        }
    }
}
