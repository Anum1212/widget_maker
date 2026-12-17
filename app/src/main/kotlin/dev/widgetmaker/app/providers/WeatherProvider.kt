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
import dev.widgetmaker.model.AqiBand
import dev.widgetmaker.model.DataValue
import dev.widgetmaker.model.WeatherField
import org.json.JSONObject
import java.util.Locale
import kotlin.math.roundToInt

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
    val humidity: Int? = null,
    val windKmh: Double? = null,
    val precipMm: Double? = null,
    /** Null until an air-quality source has answered. */
    val air: AirReading? = null,
)

/** One day of a forecast. */
data class DayWeather(
    val highC: Double,
    val lowC: Double,
    val condition: String,
    val rainChance: Int? = null,
    val rainMm: Double? = null,
    val windMaxKmh: Double? = null,
)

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
                if (p.size < 3) null else DayWeather(
                    p[0].toDoubleOrNull() ?: return@mapNotNull null, p[1].toDoubleOrNull() ?: return@mapNotNull null, p[2],
                    rainChance = p.getOrNull(3)?.toIntOrNull(), rainMm = p.getOrNull(4)?.toDoubleOrNull(), windMaxKmh = p.getOrNull(5)?.toDoubleOrNull(),
                )
            },
            humidity = if (prefs.contains("humidity")) prefs.getInt("humidity", 0) else null,
            windKmh = if (prefs.contains("windKmh")) prefs.getFloat("windKmh", 0f).toDouble() else null,
            precipMm = if (prefs.contains("precipMm")) prefs.getFloat("precipMm", 0f).toDouble() else null,
            air = AirReading.decode(prefs.getString("air", null)),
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
            putString("days", w.days.joinToString(";") { "${it.highC}|${it.lowC}|${it.condition.replace(";", ",").replace("|", "/")}|${it.rainChance ?: ""}|${it.rainMm ?: ""}|${it.windMaxKmh ?: ""}" })
            if (w.humidity != null) putInt("humidity", w.humidity) else remove("humidity")
            if (w.windKmh != null) putFloat("windKmh", w.windKmh.toFloat()) else remove("windKmh")
            if (w.precipMm != null) putFloat("precipMm", w.precipMm.toFloat()) else remove("precipMm")
            if (w.air != null) putString("air", w.air.encode()) else remove("air")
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

/** How the extra weather values read on a widget. Unknown values are "—"; the air level is blank. */
object WeatherText {
    fun percent(v: Int?) = v?.let { DataValue("$it%", number = it.toDouble()) } ?: DataValue.Missing
    fun kmh(v: Double?) = v?.let { DataValue("${it.roundToInt()} km/h", number = it) } ?: DataValue.Missing
    fun mm(v: Double?) = v?.let { DataValue(String.format(Locale.US, "%.1f mm", it), number = it) } ?: DataValue.Missing
    private fun whole(v: Double?) = v?.let { DataValue("${it.roundToInt()}", number = it) } ?: DataValue.Missing

    fun extra(w: WeatherInfo, field: WeatherField): DataValue {
        val air = w.air
        val today = w.days.firstOrNull()
        return when (field) {
            WeatherField.Humidity -> percent(w.humidity)
            WeatherField.Wind -> kmh(w.windKmh)
            WeatherField.Precipitation -> mm(w.precipMm)
            WeatherField.RainChance -> percent(today?.rainChance)
            WeatherField.RainSum -> mm(today?.rainMm)
            WeatherField.Aqi -> air?.let { DataValue("${it.aqi}", number = it.aqi.toDouble()) } ?: DataValue.Missing
            WeatherField.AqiLevel -> DataValue(air?.let { AqiBand.of(it.aqi).short } ?: "")
            WeatherField.AqiCategory -> DataValue(air?.let { AqiBand.of(it.aqi).label } ?: "")
            WeatherField.Pm25 -> whole(air?.pm25)
            WeatherField.Pm10 -> whole(air?.pm10)
            else -> DataValue.Missing
        }
    }
}
