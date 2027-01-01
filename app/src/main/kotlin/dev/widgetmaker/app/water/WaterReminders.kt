package dev.widgetmaker.app.water

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dev.widgetmaker.app.R
import dev.widgetmaker.app.widget.RefreshScheduler
import dev.widgetmaker.app.widget.StudioWidgetProvider
import dev.widgetmaker.app.widget.WidgetUpdater
import dev.widgetmaker.model.Water
import dev.widgetmaker.model.WaterMode
import dev.widgetmaker.model.WaterPlan
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.ZoneId

/** Logs drinks, plans the next reminder, and shows it. */
object WaterReminders {
    private const val CHANNEL = "water"
    private const val NOTE_ID = 7201

    /** One glass, from the widget's button, the reminder or the popup. The caller redraws the widgets. The wait for the next reminder starts over. */
    fun drink(context: Context) {
        val log = WaterLog.get(context)
        log.add(log.plan.glassMl)
        log.last = LocalDateTime.now()
        context.getSystemService(NotificationManager::class.java).cancel(NOTE_ID)
        sync(context)
    }

    /** Takes back a glass logged by mistake. The caller redraws the widgets. */
    fun undo(context: Context) {
        val log = WaterLog.get(context)
        log.add(-log.plan.glassMl)
        sync(context)
    }

    fun save(context: Context, plan: WaterPlan) {
        val log = WaterLog.get(context)
        // The wait starts over when the way of reminding changes, not for a new glass size.
        val old = log.plan
        val restart = plan.on && (!old.on || old.mode != plan.mode || old.everyMin != plan.everyMin)
        log.plan = plan
        if (restart) log.last = LocalDateTime.now()
        if (!plan.on) context.getSystemService(NotificationManager::class.java).cancel(NOTE_ID)
        changed(context)
    }

    private fun changed(context: Context) {
        sync(context)
        StudioWidgetProvider.refreshAll(context.applicationContext)
    }

    /** Sets the alarm for the next reminder, or clears it. */
    fun sync(context: Context) {
        val am = context.getSystemService(AlarmManager::class.java)
        val pi = send(context, WaterReceiver.REMIND, 7201)
        val at = WaterLog.get(context).next()?.atZone(ZoneId.systemDefault())?.toInstant()?.toEpochMilli()
        when {
            at == null -> am.cancel(pi)
            // Without "Alarms & reminders" access Android may deliver it some minutes late.
            RefreshScheduler.canTickExactly(context) -> am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            else -> am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        }
    }

    /** The alarm went off: remind, then plan the next one. */
    fun remind(context: Context) {
        val log = WaterLog.get(context)
        val plan = log.plan
        val now = LocalDateTime.now()
        val minute = now.hour * 60 + now.minute
        val enough = if (plan.mode == WaterMode.Goal) plan.goalMl else Water.MAX_GOAL
        // A late alarm may land a little after the last hour; one held back much longer is dropped.
        if (plan.on && log.drunkMl < enough && minute in plan.fromMin..(plan.toMin + 30)) {
            show(context, log, plan)
            log.last = now
        }
        sync(context)
    }

    private fun show(context: Context, log: WaterLog, plan: WaterPlan) {
        val nm = context.getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL) == null) {
            nm.createNotificationChannel(NotificationChannel(CHANNEL, "Water reminders", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Reminds you to drink, at the times you chose."
            })
        }
        val open = PendingIntent.getActivity(context, 7202, WaterActivity.intent(context), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val note = Notification.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_water)
            .setContentTitle("Time for some water")
            .setContentText("${Water.litres(log.drunkMl)} of ${Water.litres(plan.goalMl)} today")
            .setCategory(Notification.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(open)
            .addAction(Notification.Action.Builder(null, "I drank ${plan.glassMl} ml", send(context, WaterReceiver.DRINK, 7203)).build())
            .build()
        runCatching { nm.notify(NOTE_ID, note) }
    }

    /** What a widget's "+" sends. */
    fun drinkIntent(context: Context, request: Int): PendingIntent = send(context, WaterReceiver.DRINK, request)

    /** What a widget's take-back button sends. */
    fun undoIntent(context: Context, request: Int): PendingIntent = send(context, WaterReceiver.UNDO, request)

    private fun send(context: Context, action: String, request: Int): PendingIntent = PendingIntent.getBroadcast(
        context, request, Intent(context, WaterReceiver::class.java).setAction(action), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
}

/** The reminder alarm, and "I drank" from a widget or the notification. */
class WaterReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            REMIND -> WaterReminders.remind(context)
            DRINK -> WaterReminders.drink(context)
            UNDO -> WaterReminders.undo(context)
            else -> return
        }
        // Stay awake until the widgets show the new amount.
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                WidgetUpdater.update(context, WidgetUpdater.widgetIds(context), force = true)
                RefreshScheduler.schedule(context)
            } finally { pending.finish() }
        }
    }

    companion object {
        const val REMIND = "dev.widgetmaker.studio.WATER_REMIND"
        const val DRINK = "dev.widgetmaker.studio.WATER_DRINK"
        const val UNDO = "dev.widgetmaker.studio.WATER_UNDO"
    }
}
