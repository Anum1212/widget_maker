package dev.widgetmaker.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import android.widget.RemoteViews
import dev.widgetmaker.app.MainActivity
import dev.widgetmaker.app.R
import dev.widgetmaker.app.data.AssetRepository
import dev.widgetmaker.app.data.ProjectLibraryImpl
import dev.widgetmaker.app.providers.DeviceData
import dev.widgetmaker.model.DataSnapshot
import dev.widgetmaker.model.DataUsage
import dev.widgetmaker.model.ScaleMode
import dev.widgetmaker.model.TapAction
import dev.widgetmaker.model.TapTargets
import dev.widgetmaker.model.Templates
import dev.widgetmaker.model.WidgetProject
import dev.widgetmaker.render.BitmapRenderer
import dev.widgetmaker.render.FileRenderAssets
import dev.widgetmaker.render.WidgetRenderer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.math.roundToInt

/**
 * Draws every placed widget through the shared renderer and pushes the result to the launcher.
 *
 * Saving battery:
 * - A redraw is skipped when nothing visible changed. The project, the resolved values of every
 *   chip and rule it reads, the sizes and the scale mode together form a "signature" that is
 *   compared with the last draw.
 * - Callers decide when to draw (see [RefreshScheduler]). This class never schedules work itself.
 */
object WidgetUpdater {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val mutex = Mutex()
    private val lastSignature = mutableMapOf<Int, Any>()
    const val MAX_TAP_SLOTS = 12

    private val slotIds = intArrayOf(
        R.id.tap_slot_0, R.id.tap_slot_1, R.id.tap_slot_2, R.id.tap_slot_3, R.id.tap_slot_4, R.id.tap_slot_5,
        R.id.tap_slot_6, R.id.tap_slot_7, R.id.tap_slot_8, R.id.tap_slot_9, R.id.tap_slot_10, R.id.tap_slot_11,
    )
    private val hitIds = intArrayOf(
        R.id.tap_hit_0, R.id.tap_hit_1, R.id.tap_hit_2, R.id.tap_hit_3, R.id.tap_hit_4, R.id.tap_hit_5,
        R.id.tap_hit_6, R.id.tap_hit_7, R.id.tap_hit_8, R.id.tap_hit_9, R.id.tap_hit_10, R.id.tap_hit_11,
    )

    fun widgetIds(context: Context): IntArray =
        AppWidgetManager.getInstance(context).getAppWidgetIds(ComponentName(context, StudioWidgetProvider::class.java))

    /** Redraws every placed widget. [force] skips the "nothing changed" check (used after edits). */
    fun refreshAll(context: Context, force: Boolean = false) {
        val ids = widgetIds(context)
        if (ids.isNotEmpty()) scope.launch { update(context, ids, force) }
    }

    fun forget(id: Int) = synchronized(lastSignature) { lastSignature.remove(id) }

    suspend fun update(context: Context, ids: IntArray, force: Boolean) = mutex.withLock {
        val app = context.applicationContext
        val mgr = AppWidgetManager.getInstance(app)
        val library = ProjectLibraryImpl.get(app)
        val renderer = WidgetRenderer(FileRenderAssets(AssetRepository.assetsDir(app)) { dev.widgetmaker.app.providers.phoneImage(it) }) // reuses Paints; one per pass
        // Each placed widget shows its own design. Designs shared by several widgets are read once.
        val loaded = mutableMapOf<String, Pair<WidgetProject, DataSnapshot>>()
        for (id in ids) {
            val bound = library.projectForWidget(id) ?: Templates.blank()
            val (project, data) = loaded.getOrPut(bound.id) {
                val device = DeviceData.get(app)
                // Steps only update while something reads the sensor, so take a fresh reading for designs that show them.
                if (dev.widgetmaker.model.DataRef.Steps in DataUsage.refs(bound)) device.steps.readOnce()
                bound to device.snapshot(bound.state)
            }
            val values = DataUsage.signature(project, data)
            val opts = mgr.getAppWidgetOptions(id)
            val sizes = sizesDp(opts, project)
            val mode = WidgetSettings.scaleMode(app, id)
            val signature = listOf(values, sizes, mode, (data as? dev.widgetmaker.app.providers.DeviceSnapshot)?.media?.artKey)
            if (!force && synchronized(lastSignature) { lastSignature[id] } == signature) continue
            val views = build(app, id, project, data, renderer, mode, sizes)
            mgr.updateAppWidget(id, views)
            synchronized(lastSignature) { lastSignature[id] = signature }
        }
    }

    /**
     * Sizes the launcher can show this widget at. Android 12+ lists them exactly. Older versions
     * give a portrait size (min width × max height) and a landscape size (max width × min height).
     */
    private fun sizesDp(o: Bundle, project: WidgetProject): List<SizeF> {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val list = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                o.getParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES, SizeF::class.java)
            } else {
                @Suppress("DEPRECATION") o.getParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES)
            }
            if (!list.isNullOrEmpty()) return list.distinct().take(8)
        }
        val minW = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0).toFloat()
        val maxW = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 0).toFloat()
        val minH = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0).toFloat()
        val maxH = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0).toFloat()
        if (minW <= 0f || maxH <= 0f) return listOf(SizeF(project.width, project.height))
        return listOf(SizeF(minW, maxH), SizeF(maxW.coerceAtLeast(minW), minH.coerceAtLeast(1f))) // portrait, landscape
    }

    private fun build(
        context: Context, id: Int, project: WidgetProject, data: DataSnapshot,
        renderer: WidgetRenderer, mode: ScaleMode, sizes: List<SizeF>,
    ): RemoteViews {
        val density = context.resources.displayMetrics.density
        // RemoteViews limit: about 1.5× the screen in bitmap memory, across all variants together.
        val dm = context.resources.displayMetrics
        val budget = ((dm.widthPixels.toLong() * dm.heightPixels * 1.2) / sizes.size).toInt().coerceIn(200_000, 1_200_000)
        val targets = TapTargets.collect(project, data).take(MAX_TAP_SLOTS)

        fun variant(size: SizeF): RemoteViews {
            val w = (size.width * density).roundToInt().coerceAtLeast(1)
            val h = (size.height * density).roundToInt().coerceAtLeast(1)
            val r = BitmapRenderer.render(project, w, h, data, renderer, mode, maxPixels = budget)
            return RemoteViews(context.packageName, R.layout.widget_root).apply {
                setImageViewBitmap(R.id.widget_image, r.bitmap)
                setOnClickPendingIntent(R.id.widget_root, openEditor(context, id, project.id))
                for (i in 0 until MAX_TAP_SLOTS) {
                    val t = targets.getOrNull(i)
                    val pi = t?.let { pendingFor(context, id, i, it.action, project.id) }
                    if (t == null || pi == null) {
                        setViewVisibility(slotIds[i], android.view.View.GONE)
                        continue
                    }
                    val px = r.placement.map(t.bounds)
                    setViewVisibility(slotIds[i], android.view.View.VISIBLE)
                    setViewPadding(
                        slotIds[i],
                        px.left.roundToInt().coerceIn(0, w), px.top.roundToInt().coerceIn(0, h),
                        (w - px.right).roundToInt().coerceIn(0, w), (h - px.bottom).roundToInt().coerceIn(0, h),
                    )
                    setOnClickPendingIntent(hitIds[i], pi)
                }
            }
        }

        return when {
            sizes.size == 1 -> variant(sizes.single())
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> RemoteViews(sizes.associateWith { variant(it) })
            else -> RemoteViews(variant(sizes[1]), variant(sizes[0])) // (landscape, portrait)
        }
    }

    private fun openEditor(context: Context, widgetId: Int, projectId: String): PendingIntent = PendingIntent.getActivity(
        context, widgetId * 100, Intent(context, MainActivity::class.java).putExtra(MainActivity.EXTRA_PROJECT, projectId).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),

        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun pendingFor(context: Context, widgetId: Int, slot: Int, action: TapAction, projectId: String): PendingIntent? {
        val request = widgetId * 100 + slot + 1
        val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        return when (action) {
            is TapAction.LaunchApp -> context.packageManager.getLaunchIntentForPackage(action.packageName)
                ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                ?.let { PendingIntent.getActivity(context, request, it, flags) }
            TapAction.OpenEditor -> openEditor(context, widgetId, projectId)
            is TapAction.ToggleState -> PendingIntent.getBroadcast(
                context, request,
                Intent(context, StudioWidgetProvider::class.java).setAction(StudioWidgetProvider.ACTION_TOGGLE).putExtra(StudioWidgetProvider.EXTRA_KEY, action.key).putExtra(StudioWidgetProvider.EXTRA_PROJECT, projectId),
                flags,
            )
            is TapAction.OpenSystem -> PendingIntent.getActivity(context, request, SystemIntents.forTarget(action.target).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), flags)
            TapAction.Flashlight -> PendingIntent.getBroadcast(
                context, request, Intent(context, StudioWidgetProvider::class.java).setAction(StudioWidgetProvider.ACTION_TORCH), flags,
            )
            is TapAction.Media -> PendingIntent.getBroadcast(
                context, request,
                Intent(context, StudioWidgetProvider::class.java).setAction(StudioWidgetProvider.ACTION_MEDIA).putExtra(StudioWidgetProvider.EXTRA_KEY, action.command.name),
                flags,
            )
        }
    }
}
