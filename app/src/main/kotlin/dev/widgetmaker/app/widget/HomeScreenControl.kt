package dev.widgetmaker.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import dev.widgetmaker.app.data.ProjectLibraryImpl
import dev.widgetmaker.editor.HomeScreenHost
import dev.widgetmaker.editor.HomeScreenStatus
import dev.widgetmaker.model.DataUsage
import dev.widgetmaker.model.RefreshNeed
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Home-screen status for the design open in the editor ([projectId]). */
class HomeScreenControl(private val context: Context, private val projectId: String) : HomeScreenHost {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _status = MutableStateFlow(HomeScreenStatus(0, RefreshScheduler.canTickExactly(context), canPin(), "…"))
    override val status: StateFlow<HomeScreenStatus> = _status.asStateFlow()

    init { refresh() }

    private fun canPin() = AppWidgetManager.getInstance(context).isRequestPinAppWidgetSupported

    override fun refresh() {
        scope.launch {
            val library = ProjectLibraryImpl.get(context)
            val placed = WidgetUpdater.widgetIds(context).count { library.boundProjectId(it) == projectId }
            val exact = RefreshScheduler.canTickExactly(context)
            val need = library.load(projectId)?.let(DataUsage::need) ?: RefreshNeed.Events
            val cadence = when (need) {
                RefreshNeed.Minute -> if (exact) "Every minute while the screen is on. It pauses while the phone sleeps."
                else "About every minute while the screen is on (Android may delay it)."
                RefreshNeed.Hour -> "Every hour, plus whenever your data changes."
                RefreshNeed.Day -> "At midnight, plus whenever your data changes."
                RefreshNeed.Events -> "Whenever your data changes (music, weather, edits) and at least every 15 minutes."
            }
            _status.value = HomeScreenStatus(placed, exact, canPin(), cadence)
        }
    }

    /** Asks the launcher to place a widget. When it does, the new widget is bound to this design. */
    override fun pinWidget(): Boolean {
        val mgr = AppWidgetManager.getInstance(context)
        if (!mgr.isRequestPinAppWidgetSupported) return false
        ProjectLibraryImpl.get(context).expectPin(projectId, WidgetUpdater.widgetIds(context))
        // Must be mutable: the launcher adds EXTRA_APPWIDGET_ID to it. The intent is explicit, so that's safe.
        val callback = PendingIntent.getBroadcast(
            context, projectId.hashCode(),
            Intent(context, StudioWidgetProvider::class.java).setAction(StudioWidgetProvider.ACTION_PINNED)
                .putExtra(StudioWidgetProvider.EXTRA_PROJECT, projectId),
            PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return mgr.requestPinAppWidget(ComponentName(context, StudioWidgetProvider::class.java), null, callback)
    }

    override fun exactAlarmSettings(): Intent? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !RefreshScheduler.canTickExactly(context)) {
            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}"))
        } else null
}
