package dev.widgetmaker.app.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dev.widgetmaker.app.data.ProjectLibraryImpl
import dev.widgetmaker.model.DataUsage
import dev.widgetmaker.model.RefreshNeed
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.concurrent.TimeUnit

/**
 * Plans when the home-screen widget redraws, as cheaply as possible:
 *
 * - **Clock ticks** use a single RTC alarm (not RTC_WAKEUP), set for the next minute, hour or
 *   midnight, depending on what the design shows ([DataUsage.need]). Non-waking alarms never wake
 *   a sleeping phone. A tick due while the screen is off fires when the user next wakes it.
 *   With "Alarms & reminders" access the tick is exact. Without it Android may delay it (see
 *   [canTickExactly]).
 * - **Events** push redraws instead of polling: media changes (StudioNotificationListener),
 *   weather broadcasts, edits and toggle taps.
 * - **A 15-minute WorkManager job** is the safety net for battery % and anything missed. It also
 *   survives reboots.
 * - Every redraw is skipped when nothing visible changed (see [WidgetUpdater]).
 */
object RefreshScheduler {
    private const val WORK_NAME = "widget-refresh"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun canTickExactly(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S || context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()

    fun schedule(context: Context) {
        val app = context.applicationContext
        scope.launch {
            if (WidgetUpdater.widgetIds(app).isEmpty()) { cancel(app); return@launch }
            WorkManager.getInstance(app).enqueueUniquePeriodicWork(
                WORK_NAME, ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<RefreshWorker>(15, TimeUnit.MINUTES).build(),
            )
            // The fastest need among the designs on the home screen (enum order: Minute is fastest).
            val need = ProjectLibraryImpl.get(app).placedProjects().map(DataUsage::need).minOrNull() ?: return@launch
            val now = LocalDateTime.now()
            val next = when (need) {
                RefreshNeed.Minute -> now.truncatedTo(ChronoUnit.MINUTES).plusMinutes(1)
                RefreshNeed.Hour -> now.truncatedTo(ChronoUnit.HOURS).plusHours(1)
                RefreshNeed.Day -> now.toLocalDate().plusDays(1).atStartOfDay()
                RefreshNeed.Events -> null
            }
            val am = app.getSystemService(AlarmManager::class.java)
            val pi = tickIntent(app)
            if (next == null) { am.cancel(pi); return@launch }
            val at = next.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli() + 250 // land just after the boundary
            if (canTickExactly(app)) am.setExact(AlarmManager.RTC, at, pi)
            else am.setWindow(AlarmManager.RTC, at, 60_000L, pi)
        }
    }

    fun cancel(context: Context) {
        val app = context.applicationContext
        app.getSystemService(AlarmManager::class.java).cancel(tickIntent(app))
        WorkManager.getInstance(app).cancelUniqueWork(WORK_NAME)
    }

    private fun tickIntent(context: Context): PendingIntent = PendingIntent.getBroadcast(
        context, 1, Intent(context, TickReceiver::class.java),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
}

/** Clock tick: redraw if anything changed, then plan the next tick. */
class TickReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                WidgetUpdater.update(context, WidgetUpdater.widgetIds(context), force = false)
                RefreshScheduler.schedule(context)
            } finally { pending.finish() }
        }
    }
}

/** Safety net every 15 minutes, for battery % and anything else that changed without an event. */
class RefreshWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        WidgetUpdater.update(applicationContext, WidgetUpdater.widgetIds(applicationContext), force = false)
        RefreshScheduler.schedule(applicationContext) // in case a tick alarm was lost
        return Result.success()
    }
}

/**
 * Boot, clock or time-zone changes, app updates, and exact-alarm access being granted.
 * These are the broadcasts Android still delivers to manifest receivers.
 */
class SystemEventsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        WidgetUpdater.refreshAll(context, force = true)
        RefreshScheduler.schedule(context)
        dev.widgetmaker.app.water.WaterReminders.sync(context)
        // Timers that were running pick up again (or ring, if they ended meanwhile).
        val pending = goAsync()
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Default).launch {
            try { dev.widgetmaker.app.timer.TimerControl.sync(context) } finally { pending.finish() }
        }
    }
}
