package dev.widgetmaker.app.providers

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.os.Looper
import dev.widgetmaker.model.AlarmFormat
import dev.widgetmaker.model.DataValue
import dev.widgetmaker.model.DeviceField
import dev.widgetmaker.model.ScreenUse
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.roundToInt

/**
 * Today's screen time, the three apps used most, unlocks and the past week, counted from the
 * phone's log of apps opening and closing. Android's own daily totals don't start at midnight on
 * every phone, so they aren't used. Reading the log is slow: a reading is kept for a minute and
 * the main thread never waits for one. Android drops the log after about a week, so each finished
 * day's total is saved here.
 */
class AppUsage private constructor(private val context: Context) {
    private class Reading(val at: Long, val minutes: Long?, val fields: Map<DeviceField, DataValue>)

    private val days = context.getSharedPreferences("screen_days", Context.MODE_PRIVATE)
    @Volatile private var cached: Reading? = null
    private val reading = AtomicBoolean(false)

    fun fields(): Map<DeviceField, DataValue> = current()?.fields ?: emptyMap()

    /** Minutes apps were on screen today, home screen excluded. Null without usage access. */
    fun screenMinutes(): Long? = current()?.minutes

    /** Makes the next reading a fresh one, after usage access was switched on. */
    fun forget() { cached = null }

    private fun current(): Reading? {
        val last = cached
        val age = System.currentTimeMillis() - (last?.at ?: 0L)
        if (last != null && age in 0L until 60_000L) return last
        if (Looper.myLooper() == Looper.getMainLooper()) {
            if (reading.compareAndSet(false, true)) Thread { try { read() } catch (_: Exception) {} finally { reading.set(false) } }.start()
            return last
        }
        return runCatching { read() }.getOrDefault(last)
    }

    @Synchronized
    private fun read(): Reading {
        val now = System.currentTimeMillis()
        // Another thread may have finished a reading while this one waited.
        cached?.takeIf { now - it.at in 0L until 60_000L }?.let { return it }
        if (!PhoneExtras(context).hasUsageAccess()) return Reading(now, null, emptyMap()).also { cached = it }

        val pm = context.packageManager
        val home = pm.resolveActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0)?.activityInfo?.packageName
        val zone = ZoneId.systemDefault()
        fun millis(t: LocalDateTime) = t.atZone(zone).toInstant().toEpochMilli()
        val date = LocalDate.now()
        val today = millis(date.atStartOfDay())
        val past = (6 downTo 1).map { date.minusDays(it.toLong()) }
        // Yesterday is always needed, to compare with; older days only until they are saved.
        val first = past.firstOrNull { !days.contains(it.toString()) } ?: date.minusDays(1)
        val (events, unlocks, oldest) = log(millis(first.atStartOfDay()) - LEAD_MS, now)
        val spans = ScreenUse.spans(events, now).filter { it.app != home }

        for (d in past) {
            val from = millis(d.atStartOfDay())
            // A day the log no longer covers, or from before the phone was set up, has no count.
            if (days.contains(d.toString()) || d < first || oldest > from) continue
            val ms = ScreenUse.byApp(spans, from, millis(d.plusDays(1).atStartOfDay())).values.sum()
            days.edit().putLong(d.toString(), ms / 60_000L).apply()
        }
        days.all.keys.filter { it < date.minusDays(14).toString() }.takeIf { it.isNotEmpty() }?.let { old -> days.edit().apply { old.forEach(::remove) }.apply() }

        val apps = ScreenUse.byApp(spans, today, now)
        val total = apps.values.sum()
        val minutes = total / 60_000L
        val week = past.map { d -> days.getLong(d.toString(), -1L).takeIf { it >= 0 } }
        val out = buildMap {
            putAll(top(apps, total))
            ScreenUse.week.zip(ScreenUse.bars(week + minutes)).forEach { (f, v) -> put(f, pct(v)) }
            val known = week.filterNotNull()
            if (known.isNotEmpty()) known.average().toLong().let { put(DeviceField.ScreenAverage, DataValue(AlarmFormat.hoursMinutes(it), number = it.toDouble())) }
            put(DeviceField.ScreenShare, pct((total * 100.0 / (now - today).coerceAtLeast(1L)).coerceIn(0.0, 100.0)))
            put(DeviceField.ScreenUnlocks, unlocks.count { it >= today }.let { DataValue("$it", number = it.toDouble()) })
            val yesterday = millis(date.minusDays(1).atStartOfDay())
            put(DeviceField.ScreenChange, if (oldest > yesterday) DataValue("") else {
                val sameTime = millis(date.minusDays(1).atTime(LocalTime.now()))
                val before = ScreenUse.byApp(spans, yesterday, sameTime).values.sum() / 60_000L
                DataValue(ScreenUse.change(minutes, before), number = (minutes - before).toDouble())
            })
        }
        return Reading(now, minutes, out).also { cached = it }
    }

    /** Apps coming and going between [from] and [to], when the phone was unlocked, and how far back the log goes. */
    private fun log(from: Long, to: Long): Triple<List<ScreenUse.Event>, List<Long>, Long> {
        val events = mutableListOf<ScreenUse.Event>()
        val unlocks = mutableListOf<Long>()
        val all = context.getSystemService(UsageStatsManager::class.java).queryEvents(from, to) ?: return Triple(events, unlocks, to)
        // From entries of any kind: an evening with the phone lying unused still counts as covered.
        var oldest = to
        val e = UsageEvents.Event()
        while (all.hasNextEvent()) {
            all.getNextEvent(e)
            oldest = minOf(oldest, e.timeStamp)
            val kind = when (e.eventType) {
                UsageEvents.Event.ACTIVITY_RESUMED -> ScreenUse.Kind.Open
                UsageEvents.Event.ACTIVITY_PAUSED -> ScreenUse.Kind.Pause
                UsageEvents.Event.ACTIVITY_STOPPED -> ScreenUse.Kind.Stop
                UsageEvents.Event.SCREEN_NON_INTERACTIVE, UsageEvents.Event.DEVICE_SHUTDOWN, UsageEvents.Event.DEVICE_STARTUP -> ScreenUse.Kind.Off
                UsageEvents.Event.KEYGUARD_HIDDEN -> { unlocks += e.timeStamp; null }
                else -> null
            } ?: continue
            events += ScreenUse.Event(e.timeStamp, kind, e.packageName.orEmpty(), e.className.orEmpty())
        }
        return Triple(events, unlocks, oldest)
    }

    private fun top(apps: Map<String, Long>, total: Long): Map<DeviceField, DataValue> {
        val pm = context.packageManager
        // Only apps you open yourself make the list: not the notification shade, keyboards or other system parts.
        val top = apps.entries.sortedByDescending { it.value }.filter { pm.getLaunchIntentForPackage(it.key) != null }.take(3)
        fun name(app: String) = runCatching { pm.getApplicationLabel(pm.getApplicationInfo(app, 0)).toString() }
            .getOrElse { app.substringAfterLast('.').replaceFirstChar { it.uppercase() } }
        fun share(n: Int) = pct(if (total > 0L) (top.take(n).sumOf { it.value } * 100.0 / total).coerceIn(0.0, 100.0) else 0.0)
        return buildMap {
            val names = listOf(DeviceField.App1Name, DeviceField.App2Name, DeviceField.App3Name)
            val times = listOf(DeviceField.App1Time, DeviceField.App2Time, DeviceField.App3Time)
            val parts = listOf(DeviceField.App1Share, DeviceField.App2Share, DeviceField.App3Share)
            for (i in 0 until 3) {
                val app = top.getOrNull(i)
                val min = (app?.value ?: 0L) / 60_000L
                put(names[i], DataValue(app?.let { name(it.key) } ?: ""))
                put(times[i], DataValue(if (app != null) AlarmFormat.hoursMinutes(min) else "", number = min.toDouble()))
                put(parts[i], pct(if (app != null && total > 0L) app.value * 100.0 / total else 0.0))
            }
            put(DeviceField.Apps12Share, share(2))
            put(DeviceField.Apps123Share, share(3))
        }
    }

    private fun pct(v: Double) = DataValue("${v.roundToInt()}%", number = v)

    companion object {
        /** Read from a little before midnight, to catch an app that was already open then. */
        private const val LEAD_MS = 12 * 60 * 60_000L

        @Volatile private var instance: AppUsage? = null
        fun get(context: Context): AppUsage = instance ?: synchronized(this) {
            instance ?: AppUsage(context.applicationContext).also { instance = it }
        }
    }
}
