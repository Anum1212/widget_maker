package dev.widgetmaker.app.water

import android.content.Context
import dev.widgetmaker.model.DataValue
import dev.widgetmaker.model.DeviceField
import dev.widgetmaker.model.Water
import dev.widgetmaker.model.WaterMode
import dev.widgetmaker.model.WaterPlan
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

/** The water plan, and how much was drunk today. The count starts again at midnight. One for the whole phone, shared by every water widget. */
class WaterLog private constructor(private val context: Context) {
    private val prefs = context.getSharedPreferences("water", Context.MODE_PRIVATE)

    /** False until the setup popup has been answered once; until then a tap on a widget opens it. */
    val isSetUp: Boolean get() = prefs.getBoolean("set_up", false)

    var plan: WaterPlan
        get() {
            val d = WaterPlan()
            return WaterPlan(
                on = prefs.getBoolean("on", d.on),
                mode = WaterMode.entries.firstOrNull { it.name == prefs.getString("mode", null) } ?: d.mode,
                goalMl = prefs.getInt("goal", d.goalMl).coerceIn(Water.MIN_GOAL, Water.MAX_GOAL),
                glassMl = prefs.getInt("glass", d.glassMl),
                everyMin = prefs.getInt("every", d.everyMin),
                fromMin = prefs.getInt("from", d.fromMin),
                toMin = prefs.getInt("to", d.toMin),
            )
        }
        set(p) = prefs.edit().putBoolean("set_up", true).putBoolean("on", p.on).putString("mode", p.mode.name)
            .putInt("goal", p.goalMl.coerceIn(Water.MIN_GOAL, Water.MAX_GOAL)).putInt("glass", p.glassMl)
            .putInt("every", p.everyMin).putInt("from", p.fromMin).putInt("to", p.toMin).apply()

    val drunkMl: Int get() = if (prefs.getLong("day", 0L) == LocalDate.now().toEpochDay()) prefs.getInt("drunk", 0) else 0

    /** Adds [ml] to today, or takes it away when negative. */
    @Synchronized fun add(ml: Int) {
        val total = (drunkMl + ml).coerceIn(0, 20_000)
        prefs.edit().putLong("day", LocalDate.now().toEpochDay()).putInt("drunk", total).apply()
    }

    /** The latest drink or reminder, or when reminders were switched on: the wait runs from here. */
    var last: LocalDateTime?
        get() = prefs.getLong("last", 0L).takeIf { it > 0L }?.let { LocalDateTime.ofInstant(Instant.ofEpochMilli(it), ZoneId.systemDefault()) }
        set(t) = prefs.edit().putLong("last", t?.atZone(ZoneId.systemDefault())?.toInstant()?.toEpochMilli() ?: 0L).apply()

    fun next(now: LocalDateTime = LocalDateTime.now()): LocalDateTime? = Water.next(plan, drunkMl, last, now)

    /** "15:30" or "3:30 PM", as the phone shows time. */
    fun clock(t: LocalDateTime): String =
        t.format(DateTimeFormatter.ofPattern(if (android.text.format.DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm a", Locale.getDefault()))

    fun fields(): Map<DeviceField, DataValue> {
        val p = plan
        val had = drunkMl
        val left = (p.goalMl - had).coerceAtLeast(0)
        val pct = (had * 100.0 / p.goalMl).coerceAtMost(100.0)
        val (cups, cupsGoal) = Water.cups(had, p.goalMl, p.glassMl)
        val now = LocalDateTime.now()
        val nextText = when {
            !isSetUp -> "Set up"
            had >= p.goalMl && (!p.on || p.mode == WaterMode.Goal) -> "Goal met"
            !p.on -> "Off"
            else -> next(now)?.let(::clock) ?: "Off"
        }
        fun ml(v: Int) = DataValue(Water.litres(v), number = v / 1000.0)
        return mapOf(
            DeviceField.WaterDrunk to ml(had),
            DeviceField.WaterGoal to ml(p.goalMl),
            DeviceField.WaterLeft to ml(left),
            DeviceField.WaterPercent to DataValue("${pct.roundToInt()}%", number = pct),
            DeviceField.WaterNext to DataValue(nextText),
            DeviceField.WaterCups to DataValue("$cups", number = cups.toDouble()),
            DeviceField.WaterCupsGoal to DataValue("$cupsGoal", number = cupsGoal.toDouble()),
        )
    }

    companion object {
        @Volatile private var instance: WaterLog? = null
        fun get(context: Context): WaterLog = instance ?: synchronized(this) { instance ?: WaterLog(context.applicationContext).also { instance = it } }
    }
}
