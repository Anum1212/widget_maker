package dev.widgetmaker.app.providers

import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.os.Looper
import dev.widgetmaker.model.AlarmFormat
import dev.widgetmaker.model.DataValue
import dev.widgetmaker.model.DeviceField
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.roundToInt

/**
 * The three apps used most today and their share of screen time. Reading usage stats is slow, so
 * a reading is kept for a minute and the main thread never waits for one.
 */
class AppUsage private constructor(private val context: Context) {
    private data class App(val name: String, val minutes: Long)

    @Volatile private var cached: Pair<Long, Map<DeviceField, DataValue>>? = null
    private val reading = AtomicBoolean(false)

    fun fields(): Map<DeviceField, DataValue> {
        val last = cached
        val fresh = last != null && System.currentTimeMillis() - last.first < 60_000L
        if (fresh) return last!!.second
        if (Looper.myLooper() == Looper.getMainLooper()) {
            if (reading.compareAndSet(false, true)) Thread { try { read() } catch (_: Exception) {} finally { reading.set(false) } }.start()
            return last?.second ?: emptyMap()
        }
        return runCatching { read() }.getOrDefault(last?.second ?: emptyMap())
    }

    private fun read(): Map<DeviceField, DataValue> {
        if (!PhoneExtras(context).hasUsageAccess()) return emptyMap<DeviceField, DataValue>().also { cached = System.currentTimeMillis() to it }
        val usm = context.getSystemService(UsageStatsManager::class.java)
        val pm = context.packageManager
        val start = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val home = pm.resolveActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0)?.activityInfo?.packageName
        // The same apps screen time counts, so the shares add up against it.
        val all = usm.queryAndAggregateUsageStats(start, System.currentTimeMillis()).values
            .filter { it.packageName != home && it.totalTimeInForeground > 0L }
        val total = all.sumOf { it.totalTimeInForeground } / 60_000.0
        // Only apps you open yourself make the list: not the notification shade, keyboards or other system parts.
        val top = all.sortedByDescending { it.totalTimeInForeground }.filter { pm.getLaunchIntentForPackage(it.packageName) != null }.take(3).map { s ->
            val name = runCatching { pm.getApplicationLabel(pm.getApplicationInfo(s.packageName, 0)).toString() }
                .getOrElse { s.packageName.substringAfterLast('.').replaceFirstChar { it.uppercase() } }
            App(name, s.totalTimeInForeground / 60_000L)
        }
        fun share(m: Double) = if (total > 0.0) (m / total * 100.0).coerceIn(0.0, 100.0) else 0.0
        fun pct(v: Double) = DataValue("${v.roundToInt()}%", number = v)
        val shares = top.map { share(it.minutes.toDouble()) }
        val out = buildMap {
            val names = listOf(DeviceField.App1Name, DeviceField.App2Name, DeviceField.App3Name)
            val times = listOf(DeviceField.App1Time, DeviceField.App2Time, DeviceField.App3Time)
            val parts = listOf(DeviceField.App1Share, DeviceField.App2Share, DeviceField.App3Share)
            for (i in 0 until 3) {
                val app = top.getOrNull(i)
                put(names[i], DataValue(app?.name ?: ""))
                put(times[i], app?.let { DataValue(AlarmFormat.hoursMinutes(it.minutes), number = it.minutes.toDouble()) } ?: DataValue("", number = 0.0))
                put(parts[i], pct(shares.getOrElse(i) { 0.0 }))
            }
            put(DeviceField.Apps12Share, pct(shares.take(2).sum().coerceAtMost(100.0)))
            put(DeviceField.Apps123Share, pct(shares.take(3).sum().coerceAtMost(100.0)))
        }
        cached = System.currentTimeMillis() to out
        return out
    }

    companion object {
        @Volatile private var instance: AppUsage? = null
        fun get(context: Context): AppUsage = instance ?: synchronized(this) {
            instance ?: AppUsage(context.applicationContext).also { instance = it }
        }
    }
}
