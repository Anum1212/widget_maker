package dev.widgetmaker.app.providers

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import dev.widgetmaker.model.BatteryField
import dev.widgetmaker.model.DataRef
import dev.widgetmaker.model.DataSnapshot
import dev.widgetmaker.model.DataValue
import dev.widgetmaker.model.SampleData
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

data class BatteryInfo(val percent: Int, val charging: Boolean)

/**
 * Values read on the device at one moment. Time, date and battery are live. Weather and
 * Now Playing use sample values until their local providers ship in Milestone 3.
 */
data class DeviceSnapshot(
    val time: ZonedDateTime,
    val battery: BatteryInfo,
    val state: Map<String, Boolean> = emptyMap(),
) : DataSnapshot {
    override fun resolve(ref: DataRef): DataValue = when (ref) {
        is DataRef.Time -> DataValue(format(ref.pattern))
        is DataRef.Date -> DataValue(format(ref.pattern))
        is DataRef.Battery -> when (ref.field) {
            BatteryField.Percent -> DataValue("${battery.percent}%", number = battery.percent.toDouble())
            BatteryField.Charging -> DataValue(if (battery.charging) "Charging" else "On battery", bool = battery.charging)
        }
        is DataRef.WidgetState -> (state[ref.key] ?: false).let { DataValue(if (it) "On" else "Off", bool = it) }
        is DataRef.Weather, is DataRef.NowPlaying -> SampleData.resolve(ref)
    }

    private fun format(pattern: String): String =
        runCatching { formatters.getOrPut(pattern) { DateTimeFormatter.ofPattern(pattern, Locale.getDefault()) }.format(time) }
            .getOrDefault("?")

    companion object {
        private val formatters = ConcurrentHashMap<String, DateTimeFormatter>()
    }
}

class DeviceData(private val context: Context) {

    fun readBattery(intent: Intent? = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))): BatteryInfo {
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val pct = if (level >= 0 && scale > 0) level * 100 / scale else 0
        return BatteryInfo(pct, status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL)
    }

    /** A single reading, used by the widget host. */
    fun snapshot(state: Map<String, Boolean> = emptyMap()) = DeviceSnapshot(ZonedDateTime.now(), readBattery(), state)

    /** Live stream for the editor: the clock ticks every second and battery changes are pushed. */
    fun stream(): Flow<DataSnapshot> {
        val clock = flow {
            while (true) {
                val now = ZonedDateTime.now()
                emit(now.truncatedTo(ChronoUnit.SECONDS))
                delay(1000L - now.nano / 1_000_000L)
            }
        }
        val battery = callbackFlow {
            val receiver = object : BroadcastReceiver() {
                override fun onReceive(c: Context, i: Intent) { trySend(readBattery(i)) }
            }
            val sticky = context.registerReceiver(receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            trySend(readBattery(sticky))
            awaitClose { context.unregisterReceiver(receiver) }
        }.distinctUntilChanged()
        return combine(clock, battery) { t, b -> DeviceSnapshot(t, b) }
    }
}
