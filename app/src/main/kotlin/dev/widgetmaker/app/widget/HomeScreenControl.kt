package dev.widgetmaker.app.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import dev.widgetmaker.app.data.ProjectRepository
import dev.widgetmaker.editor.HomeScreenHost
import dev.widgetmaker.editor.HomeScreenStatus
import dev.widgetmaker.model.DataUsage
import dev.widgetmaker.model.RefreshNeed
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class HomeScreenControl private constructor(private val context: Context) : HomeScreenHost {
    private val _status = MutableStateFlow(compute())
    override val status: StateFlow<HomeScreenStatus> = _status.asStateFlow()

    override fun refresh() {
        _status.value = compute()
    }

    private fun compute(): HomeScreenStatus {
        val exact = RefreshScheduler.canTickExactly(context)
        val need = ProjectRepository.loadBlocking(context)?.let(DataUsage::need) ?: RefreshNeed.Minute
        val cadence = when (need) {
            RefreshNeed.Minute -> if (exact) "Every minute while the screen is on. It pauses while the phone sleeps."
            else "About every minute while the screen is on (Android may delay it)."
            RefreshNeed.Hour -> "Every hour, plus whenever your data changes."
            RefreshNeed.Day -> "At midnight, plus whenever your data changes."
            RefreshNeed.Events -> "Whenever your data changes (music, weather, edits) and at least every 15 minutes."
        }
        return HomeScreenStatus(
            placed = WidgetUpdater.widgetIds(context).size,
            exactTicks = exact,
            canPin = AppWidgetManager.getInstance(context).isRequestPinAppWidgetSupported,
            cadence = cadence,
        )
    }

    override fun pinWidget(): Boolean {
        val mgr = AppWidgetManager.getInstance(context)
        if (!mgr.isRequestPinAppWidgetSupported) return false
        return mgr.requestPinAppWidget(ComponentName(context, StudioWidgetProvider::class.java), null, null)
    }

    override fun exactAlarmSettings(): Intent? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !RefreshScheduler.canTickExactly(context)) {
            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}"))
        } else null

    companion object {
        @Volatile private var instance: HomeScreenControl? = null
        fun get(context: Context) = instance ?: synchronized(this) {
            instance ?: HomeScreenControl(context.applicationContext).also { instance = it }
        }
    }
}
