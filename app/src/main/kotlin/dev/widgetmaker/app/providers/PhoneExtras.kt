package dev.widgetmaker.app.providers

import android.app.AlarmManager
import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Process
import android.provider.Settings
import dev.widgetmaker.model.Place
import dev.widgetmaker.model.Places
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * The smaller data sources: the next alarm (no permission), where you are for sunrise and sunset
 * (your time zone's city unless you pick one, so no location permission), and today's screen time
 * (needs "Usage access", which the user switches on in Settings).
 */
class PhoneExtras(private val context: Context) {
    private val prefs = context.getSharedPreferences("extras", Context.MODE_PRIVATE)

    /** When the next alarm in the clock app rings, or null if none is set. */
    fun nextAlarm(): LocalDateTime? = runCatching {
        context.getSystemService(AlarmManager::class.java).nextAlarmClock?.triggerTime
            ?.let { LocalDateTime.ofInstant(Instant.ofEpochMilli(it), ZoneId.systemDefault()) }
    }.getOrNull()

    /** The place for sunrise and sunset: the one the user picked, or the time zone's city. */
    fun place(): Place {
        val s = prefs.getString("place", null) ?: return Places.forZone()
        val p = s.split('|')
        return if (p.size == 4) Place(p[0], p[1], p[2].toDoubleOrNull() ?: 0.0, p[3].toDoubleOrNull() ?: 0.0) else Places.forZone()
    }

    val placeIsAuto: Boolean get() = !prefs.contains("place")

    fun setPlace(place: Place?) {
        prefs.edit().apply { if (place == null) remove("place") else putString("place", "${place.name}|${place.zone}|${place.lat}|${place.lon}") }.apply()
    }

    fun hasUsageAccess(): Boolean = runCatching {
        val ops = context.getSystemService(AppOpsManager::class.java)
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        } else {
            @Suppress("DEPRECATION") ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        }
        mode == AppOpsManager.MODE_ALLOWED
    }.getOrDefault(false)

    fun usageAccessIntent(): Intent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)

    /** Minutes apps were on screen today, home screen excluded. Null without usage access. */
    fun screenMinutes(): Long? {
        if (!hasUsageAccess()) return null
        return runCatching {
            val usm = context.getSystemService(UsageStatsManager::class.java)
            val start = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
            val home = context.packageManager.resolveActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0)?.activityInfo?.packageName
            usm.queryAndAggregateUsageStats(start, System.currentTimeMillis()).values
                .filter { it.packageName != home }
                .sumOf { it.totalTimeInForeground } / 60_000L
        }.getOrNull()
    }
}
