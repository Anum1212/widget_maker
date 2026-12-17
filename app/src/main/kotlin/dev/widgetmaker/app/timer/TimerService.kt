package dev.widgetmaker.app.timer

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import dev.widgetmaker.app.MainActivity
import dev.widgetmaker.app.R
import dev.widgetmaker.app.widget.WidgetUpdater
import dev.widgetmaker.model.Timers
import dev.widgetmaker.model.WidgetProject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Runs while a widget timer counts down. Home-screen widgets can't tick by themselves, so this
 * redraws the timer widgets once a second while the screen is on (a few times faster while an
 * hourglass turns over), rings when one ends, and stops when none is left.
 */
class TimerService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var loop: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val note = TimerRinger.runningNote(this, null)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(TimerRinger.RUNNING_ID, note, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(TimerRinger.RUNNING_ID, note)
        }
        if (loop?.isActive != true) loop = scope.launch { tick() }
        return START_STICKY
    }

    private suspend fun tick() {
        val power = getSystemService(PowerManager::class.java)
        var seen = -1
        var timers = emptyList<WidgetProject>()
        var shownEnd = 0L
        while (true) {
            // Read the timers again after a change, and now and then in case a widget was removed.
            if (seen != TimerControl.version || System.currentTimeMillis() / 1000 % 10 == 0L) {
                seen = TimerControl.version
                timers = TimerControl.running(this)
            }
            val now = System.currentTimeMillis()
            val ended = timers.filter { it.timer!!.done(now) }
            ended.forEach { TimerRinger.ring(this, it) }
            val live = timers.filter { !it.timer!!.done(now) }
            // Sand that stays level follows the phone while the screen is on; this redraw levels it again after.
            followTilt(power.isInteractive && live.any { dev.widgetmaker.model.Glasses.sways(it) })
            if (power.isInteractive || ended.isNotEmpty()) WidgetUpdater.refreshTimers(this)
            if (live.isEmpty()) {
                TimerControl.sync(this)
                stopSelf()
                return
            }
            val first = live.minByOrNull { it.timer!!.endsAt!! }!!
            if (first.timer!!.endsAt != shownEnd) {
                shownEnd = first.timer!!.endsAt!!
                getSystemService(NotificationManager::class.java).notify(TimerRinger.RUNNING_ID, TimerRinger.runningNote(this, first))
            }
            // The next whole second on any timer, when its digits change.
            val toTick = live.minOf { (it.timer!!.leftMs(now) % 1000L).let { ms -> if (ms == 0L) 1000L else ms } } + 15L
            // An hourglass turn-over is animated by the launcher, so one redraw a second is enough.
            delay(toTick.coerceIn(40L, 1015L))
        }
    }

    private var stopTilt: (() -> Unit)? = null
    @Volatile private var tiltPushed = 0L
    private var tiltJob: Job? = null

    /** Redraws swaying hourglasses as the phone tilts, a few times a second at most. */
    private fun followTilt(on: Boolean) {
        if (on == (stopTilt != null)) return
        if (on) {
            stopTilt = dev.widgetmaker.render.PhoneSway.listen(this) {
                val now = android.os.SystemClock.uptimeMillis()
                if (now - tiltPushed >= 150L && tiltJob?.isActive != true) {
                    tiltPushed = now
                    tiltJob = scope.launch { WidgetUpdater.refreshTimers(this@TimerService) }
                }
            }
        } else {
            stopTilt?.invoke()
            stopTilt = null
        }
    }

    override fun onDestroy() {
        stopTilt?.invoke()
        stopTilt = null
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        fun start(context: Context) {
            // Starting can be refused when the app is in the background; the backup alarm still rings.
            runCatching { context.startForegroundService(Intent(context, TimerService::class.java)) }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, TimerService::class.java))
        }
    }
}

/** The notifications and the sound for timers. */
object TimerRinger {
    const val RUNNING_ID = 7101
    private const val DONE_ID = 7102
    private const val RUNNING = "timer_running"
    private const val DONE = "timer_done"

    private fun channels(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(RUNNING) == null) {
            nm.createNotificationChannel(NotificationChannel(RUNNING, "Running timers", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Shown while a widget timer counts down."
                setShowBadge(false)
            })
        }
        if (nm.getNotificationChannel(DONE) == null) {
            nm.createNotificationChannel(NotificationChannel(DONE, "Finished timers", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Rings when a widget timer reaches zero."
                setSound(
                    RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM) ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION),
                    AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build(),
                )
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 400, 200, 400, 200, 400)
            })
        }
    }

    private fun openApp(context: Context) = PendingIntent.getActivity(
        context, 7103, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE,
    )

    /** "Timer running", counting down to the first timer's end. */
    fun runningNote(context: Context, first: WidgetProject?): Notification {
        channels(context)
        val b = Notification.Builder(context, RUNNING)
            .setSmallIcon(R.drawable.ic_timer)
            .setContentTitle(first?.name ?: "Timer running")
            .setContentText("Timer running")
            .setOngoing(true)
            .setContentIntent(openApp(context))
        first?.timer?.endsAt?.let { b.setWhen(it).setShowWhen(true).setUsesChronometer(true).setChronometerCountDown(true) }
        return b.build()
    }

    /** Rings once for each finish of [project]'s timer, however many times it is asked. */
    fun ring(context: Context, project: WidgetProject) {
        val end = project.timer?.endsAt ?: return
        val prefs = context.getSharedPreferences("timer_rung", Context.MODE_PRIVATE)
        if (prefs.getLong(project.id, 0L) == end) return
        prefs.edit().putLong(project.id, end).apply()
        channels(context)
        val note = Notification.Builder(context, DONE)
            .setSmallIcon(R.drawable.ic_timer)
            .setContentTitle("Time's up")
            .setContentText(project.name)
            .setCategory(Notification.CATEGORY_ALARM)
            .setAutoCancel(true)
            .setContentIntent(openApp(context))
            .build()
        runCatching { context.getSystemService(NotificationManager::class.java).notify(DONE_ID + project.id.hashCode() % 1000, note) }
    }
}
