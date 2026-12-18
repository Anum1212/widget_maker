package dev.widgetmaker.app.providers

import android.app.usage.NetworkStatsManager
import android.content.Context
import android.net.ConnectivityManager
import android.net.TrafficStats
import android.os.SystemClock
import dev.widgetmaker.model.DataValue
import dev.widgetmaker.model.DeviceField
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Mobile (SIM) and Wi-Fi data used since each count started. With usage access the phone's own
 * network records are read, so the count is complete and survives restarts. Without it, the
 * phone's since-restart counters are added up between reads, so only data used after the first
 * read is counted.
 *
 * Each kind has a size: for mobile data the plan, for Wi-Fi the amount that fills the gauge.
 * A count can start again on the same day every month, or only when reset by hand.
 */
class DataUsage private constructor(private val context: Context) {
    enum class Kind(val key: String, val defaultLimitGb: Float) { Mobile("m", 10f), Wifi("w", 100f) }

    /** [since] is when the count period began; [from] is when counting really began (later, without usage access). */
    data class Reading(val kind: Kind, val bytes: Long, val since: Long, val limitGb: Float, val monthly: Boolean, val from: Long = since) {
        val gb: Double get() = bytes / GB
        val percent: Double get() = if (limitGb <= 0f) 0.0 else (gb * 100.0 / limitGb).coerceIn(0.0, 100.0)
        val leftGb: Double get() = (limitGb - gb).coerceAtLeast(0.0)
    }

    private val prefs = context.getSharedPreferences("data_usage", Context.MODE_PRIVATE)
    private val extras = PhoneExtras(context)
    @Volatile private var cached: Pair<Long, Map<Kind, Reading>>? = null
    private val reading = java.util.concurrent.atomic.AtomicBoolean(false)

    val hasFullCount: Boolean get() = extras.hasUsageAccess()

    fun limitGb(kind: Kind): Float = prefs.getFloat("${kind.key}_limit", kind.defaultLimitGb)
    fun monthly(kind: Kind): Boolean = prefs.getBoolean("${kind.key}_monthly", true)

    fun setLimit(kind: Kind, gb: Float) = edit { putFloat("${kind.key}_limit", gb.coerceAtLeast(0.01f)) }
    fun setMonthly(kind: Kind, on: Boolean) = edit { putBoolean("${kind.key}_monthly", on) }

    /** Starts the count again from now; a monthly count then restarts on this day each month. */
    fun reset(kind: Kind) = edit { putLong("${kind.key}_start", System.currentTimeMillis()).putLong("${kind.key}_acc", 0L) }

    private fun edit(block: android.content.SharedPreferences.Editor.() -> Unit) {
        synchronized(this) { prefs.edit().apply(block).apply(); cached = cached?.copy(first = 0L) }
    }

    /** Both counts. Cheap to call often: the phone is asked at most every 30 seconds. */
    fun read(): Map<Kind, Reading> = synchronized(this) {
        val now = System.currentTimeMillis()
        cached?.takeIf { now - it.first < 30_000L }?.let { return it.second }
        sample()
        val out = Kind.entries.associateWith { kind ->
            val since = periodStart(kind, now)
            val records = if (hasFullCount) fromRecords(kind, since, now) else null
            val bytes = records ?: prefs.getLong("${kind.key}_acc", 0L)
            val from = if (records != null) since else maxOf(since, prefs.getLong("first", now))
            Reading(kind, bytes, since, limitGb(kind), monthly(kind), from)
        }
        cached = now to out
        out
    }

    /**
     * The values for chips and gauges. On the main thread this never waits for the phone: it gives
     * the last reading (or none yet) and reads again in the background.
     */
    fun fields(): Map<DeviceField, DataValue> = runCatching {
        val r = if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper()) {
            val last = cached
            if ((last == null || System.currentTimeMillis() - last.first >= 30_000L) && reading.compareAndSet(false, true)) {
                Thread { try { read() } catch (_: Exception) {} finally { reading.set(false) } }.start()
            }
            last?.second ?: return@runCatching emptyMap()
        } else read()
        val m = r.getValue(Kind.Mobile)
        val w = r.getValue(Kind.Wifi)
        mapOf(
            DeviceField.MobileDataUsed to DataValue(size(m.gb), number = m.gb),
            DeviceField.MobileDataLeft to DataValue(size(m.leftGb), number = m.leftGb),
            DeviceField.MobileDataPercent to DataValue("${m.percent.roundToInt()}%", number = m.percent),
            DeviceField.WifiDataUsed to DataValue(size(w.gb), number = w.gb),
            DeviceField.WifiDataPercent to DataValue("${w.percent.roundToInt()}%", number = w.percent),
        )
    }.getOrDefault(emptyMap())

    /**
     * When the current count began. A monthly count moves its start forward to the latest
     * same-day-of-month that has passed; the hand-kept total starts again from zero then.
     */
    private fun periodStart(kind: Kind, now: Long): Long {
        val zone = ZoneId.systemDefault()
        val stored = prefs.getLong("${kind.key}_start", 0L).takeIf { it > 0L }
            ?: LocalDateTime.now().withDayOfMonth(1).toLocalDate().atStartOfDay(zone).toInstant().toEpochMilli()
                .also { s -> prefs.edit().putLong("${kind.key}_start", s).apply() }
        if (!monthly(kind)) return stored
        val first = LocalDateTime.ofInstant(Instant.ofEpochMilli(stored), zone)
        // Counted from the first start each time, so a 31st stays the 31st (or the month's last day).
        var months = 0L
        while (first.plusMonths(months + 1).atZone(zone).toInstant().toEpochMilli() <= now) months++
        val at = first.plusMonths(months)
        val start = at.atZone(zone).toInstant().toEpochMilli()
        if (start > prefs.getLong("${kind.key}_period", 0L)) {
            val fresh = prefs.getLong("${kind.key}_period", 0L) != 0L
            prefs.edit().putLong("${kind.key}_period", start).apply { if (fresh) putLong("${kind.key}_acc", 0L) }.apply()
        }
        return start
    }

    /** The phone's own records, rx + tx. Null if they can't be read. */
    @Suppress("DEPRECATION")
    private fun fromRecords(kind: Kind, start: Long, end: Long): Long? = runCatching {
        val nsm = context.getSystemService(NetworkStatsManager::class.java)
        val type = if (kind == Kind.Mobile) ConnectivityManager.TYPE_MOBILE else ConnectivityManager.TYPE_WIFI
        val b = nsm.querySummaryForDevice(type, null, start, end)
        b.rxBytes + b.txBytes
    }.getOrNull()

    /** Adds what the since-restart counters grew by since the last read to each hand-kept total. */
    private fun sample() {
        fun ok(v: Long) = if (v == TrafficStats.UNSUPPORTED.toLong() || v < 0) 0L else v
        val mobile = ok(TrafficStats.getMobileRxBytes()) + ok(TrafficStats.getMobileTxBytes())
        val total = ok(TrafficStats.getTotalRxBytes()) + ok(TrafficStats.getTotalTxBytes())
        val wifi = (total - mobile).coerceAtLeast(0L)
        val boot = System.currentTimeMillis() - SystemClock.elapsedRealtime()
        val sameBoot = abs(boot - prefs.getLong("boot", 0L)) < 60_000L
        val lastM = if (sameBoot) prefs.getLong("raw_m", 0L) else 0L
        val lastW = if (sameBoot) prefs.getLong("raw_w", 0L) else 0L
        if (!prefs.contains("first")) prefs.edit().putLong("first", System.currentTimeMillis()).apply()
        prefs.edit()
            .putLong("m_acc", prefs.getLong("m_acc", 0L) + (mobile - lastM).coerceAtLeast(0L))
            .putLong("w_acc", prefs.getLong("w_acc", 0L) + (wifi - lastW).coerceAtLeast(0L))
            .putLong("raw_m", mobile).putLong("raw_w", wifi).putLong("boot", boot)
            .apply()
    }

    companion object {
        private const val GB = 1024.0 * 1024.0 * 1024.0

        /** "850 MB", "3.2 GB", "18 GB". */
        fun size(gb: Double): String = when {
            gb < 1.0 -> "${(gb * 1024).roundToInt()} MB"
            gb < 10.0 -> "%.1f GB".format(gb)
            else -> "${gb.roundToInt()} GB"
        }

        @Volatile private var instance: DataUsage? = null
        fun get(context: Context): DataUsage = instance ?: synchronized(this) { instance ?: DataUsage(context.applicationContext).also { instance = it } }
    }
}
