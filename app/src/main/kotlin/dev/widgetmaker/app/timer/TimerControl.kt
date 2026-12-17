package dev.widgetmaker.app.timer

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import dev.widgetmaker.app.data.ProjectLibraryImpl
import dev.widgetmaker.app.widget.WidgetUpdater
import dev.widgetmaker.model.TimerRun
import dev.widgetmaker.model.WidgetProject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Changes widget timers, and keeps the ticking service and the finish alarm in step with them. */
object TimerControl {
    private val lock = Mutex()

    /** Bumped on every change, so the service knows to read the timers again. */
    @Volatile var version = 0
        private set

    /** Applies [edit] to [projectId]'s timer, saves it and redraws the widgets that show it. */
    suspend fun change(context: Context, projectId: String, edit: (TimerRun, Long) -> TimerRun) {
        val app = context.applicationContext
        lock.withLock {
            val library = ProjectLibraryImpl.get(app)
            val p = library.load(projectId) ?: return
            val t = edit(p.timer ?: TimerRun(), System.currentTimeMillis())
            if (t != p.timer) library.saveTimer(p.copy(timer = t))
            version++
        }
        WidgetUpdater.refreshProject(app, projectId)
        sync(app)
    }

    /** Timers that are running on a placed widget, finished or not. */
    /** Colors the sand of [projectId]'s hourglasses and redraws its widgets. */
    suspend fun recolor(context: Context, projectId: String, fill: dev.widgetmaker.model.Fill) {
        val app = context.applicationContext
        lock.withLock {
            val library = ProjectLibraryImpl.get(app)
            val p = library.load(projectId) ?: return
            library.saveTimer(dev.widgetmaker.model.Glasses.withSand(p, fill))
        }
        WidgetUpdater.refreshProject(app, projectId)
    }

    suspend fun running(context: Context): List<WidgetProject> {
        val library = ProjectLibraryImpl.get(context.applicationContext)
        val ids = WidgetUpdater.widgetIds(context).toList().mapNotNull { library.projectIdForWidget(it) }.distinct()
        return ids.mapNotNull { library.load(it) }.filter { it.timer?.running == true }
    }

    /** Runs the ticking service while a timer counts down, and plans an alarm for the first one to end. */
    suspend fun sync(context: Context) {
        val app = context.applicationContext
        val now = System.currentTimeMillis()
        val running = running(app)
        // Rings any that ended while nothing was watching (the app was closed, the phone restarted).
        running.filter { it.timer!!.done(now) }.forEach { TimerRinger.ring(app, it) }
        val live = running.filter { !it.timer!!.done(now) }
        if (live.isEmpty()) {
            TimerService.stop(app)
            cancelAlarm(app)
        } else {
            TimerService.start(app)
            scheduleAlarm(app, live.minOf { it.timer!!.endsAt!! })
        }
    }

    private fun alarmIntent(context: Context) =
        PendingIntent.getBroadcast(context, 7001, Intent(context, TimerAlarmReceiver::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    /** A backup in case the app is closed before the time is up: it rings and redraws then. */
    private fun scheduleAlarm(context: Context, at: Long) {
        val am = context.getSystemService(AlarmManager::class.java)
        val pi = alarmIntent(context)
        val exact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()
        if (exact) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi) else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
    }

    private fun cancelAlarm(context: Context) = context.getSystemService(AlarmManager::class.java).cancel(alarmIntent(context))
}

/** The backup alarm: rings the timers that have ended and redraws them. */
class TimerAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        scope.launch {
            try {
                TimerControl.sync(context)
                WidgetUpdater.refreshTimers(context)
            } finally {
                pending.finish()
            }
        }
    }

    private companion object {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    }
}
