package dev.widgetmaker.app.providers

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import dev.widgetmaker.app.widget.StudioWidgetProvider
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import org.json.JSONObject

data class WeatherInfo(
    val tempC: Double,
    val highC: Double?,
    val lowC: Double?,
    val condition: String,
    val updatedAt: Long,
    /** "manual", or the name of the weather app that sent it. */
    val source: String,
    /** The place the weather is for ("Alicante"), or blank. */
    val city: String = "",
    /** Coming days, starting with today: [0] today, [1] tomorrow… Empty when the source has no forecast. */
    val days: List<DayWeather> = emptyList(),
)

/** One day of a forecast. */
data class DayWeather(val highC: Double, val lowC: Double, val condition: String)

/**
 * Widget Studio never goes online, so weather has to come from somewhere on the device:
 *  - a weather app that broadcasts in the open Gadgetbridge format (see [WeatherBroadcastReceiver]), or
 *  - values the user types in.
 * The latest reading is cached in SharedPreferences.
 */
class WeatherProvider(context: Context) {
    private val prefs = context.getSharedPreferences("weather", Context.MODE_PRIVATE)

    fun current(): WeatherInfo? {
        if (!prefs.contains("tempC")) return null
        return WeatherInfo(
            tempC = prefs.getFloat("tempC", 0f).toDouble(),
            highC = if (prefs.contains("highC")) prefs.getFloat("highC", 0f).toDouble() else null,
            lowC = if (prefs.contains("lowC")) prefs.getFloat("lowC", 0f).toDouble() else null,
            condition = prefs.getString("condition", "") ?: "",
            updatedAt = prefs.getLong("updatedAt", 0L),
            source = prefs.getString("source", "manual") ?: "manual",
            city = prefs.getString("city", "") ?: "",
            days = (prefs.getString("days", "") ?: "").split(';').mapNotNull { d ->
                val p = d.split('|')
                if (p.size < 3) null else DayWeather(p[0].toDoubleOrNull() ?: return@mapNotNull null, p[1].toDoubleOrNull() ?: return@mapNotNull null, p[2])
            },
        )
    }

    fun save(w: WeatherInfo) {
        prefs.edit().apply {
            putFloat("tempC", w.tempC.toFloat())
            if (w.highC != null) putFloat("highC", w.highC.toFloat()) else remove("highC")
            if (w.lowC != null) putFloat("lowC", w.lowC.toFloat()) else remove("lowC")
            putString("condition", w.condition)
            putLong("updatedAt", w.updatedAt)
            putString("source", w.source)
            putString("city", w.city)
            putString("days", w.days.joinToString(";") { "${it.highC}|${it.lowC}|${it.condition.replace(";", ",").replace("|", "/")}" })
        }.apply()
    }

    fun flow(): Flow<WeatherInfo?> = callbackFlow {
        // SharedPreferences holds listeners weakly, so keep a strong reference for the flow's lifetime.
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> trySend(current()) }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        trySend(current())
        awaitClose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }.distinctUntilChanged()
}

/**
 * Receives weather from weather apps that share it with Gadgetbridge
 * (action `nodomain.freeyourgadget.gadgetbridge.ACTION_GENERIC_WEATHER`, JSON in the `WeatherJson` extra,
 * temperatures in Kelvin).
 *
 * This format comes from public documentation and hasn't been tested against a real weather app.
 * Any app can send this broadcast, so the values are only ever shown as text. They never trigger actions.
 */
class WeatherBroadcastReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val json = intent.getStringExtra("WeatherJson") ?: return
        val info = runCatching {
            val o = JSONObject(json)
            fun k2c(key: String): Double? = if (o.has(key)) o.getDouble(key) - 273.15 else null
            WeatherInfo(
                tempC = k2c("currentTemp") ?: return,
                highC = k2c("todayMaxTemp"),
                lowC = k2c("todayMinTemp"),
                condition = o.optString("currentCondition", "").replaceFirstChar { it.uppercase() },
                updatedAt = System.currentTimeMillis(),
                source = o.optString("location", "").ifBlank { "weather app" },
                city = o.optString("location", ""),
            )
        }.getOrNull() ?: return
        WeatherProvider(context).save(info)
        StudioWidgetProvider.refreshAll(context)
    }
}
