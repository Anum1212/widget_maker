package dev.widgetmaker.app.providers

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import dev.widgetmaker.editor.DataSource
import dev.widgetmaker.editor.DataSources
import dev.widgetmaker.editor.SourceStatus
import dev.widgetmaker.model.BatteryField
import dev.widgetmaker.model.CalendarField
import dev.widgetmaker.model.DataFormat
import dev.widgetmaker.model.DataRef
import dev.widgetmaker.model.DataSnapshot
import dev.widgetmaker.model.DataValue
import dev.widgetmaker.model.MediaField
import dev.widgetmaker.model.WeatherField
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

data class BatteryInfo(val percent: Int, val charging: Boolean)

/** Every value at one moment. Immutable, so Compose can skip redraws when nothing changed. */
data class DeviceSnapshot(
    val time: LocalDateTime,
    val battery: BatteryInfo,
    val media: MediaInfo? = null,
    val weather: WeatherInfo? = null,
    val event: EventInfo? = null,
    val state: Map<String, Boolean> = emptyMap(),
) : DataSnapshot {
    override fun resolve(ref: DataRef): DataValue = when (ref) {
        is DataRef.Time -> DataFormat.time(time, ref)
        is DataRef.Date -> DataValue(DataFormat.dateTime(time, ref.pattern))
        is DataRef.Battery -> when (ref.field) {
            BatteryField.Percent -> DataValue("${battery.percent}%", number = battery.percent.toDouble())
            BatteryField.Charging -> DataValue(if (battery.charging) "Charging" else "On battery", bool = battery.charging)
        }
        is DataRef.NowPlaying -> when (ref.field) {
            MediaField.Title -> DataValue(media?.title ?: "Nothing playing")
            MediaField.Artist -> DataValue(media?.artist ?: "")
            MediaField.Album -> DataValue(media?.album ?: "")
            MediaField.IsPlaying -> (media?.playing == true).let { DataValue(if (it) "Playing" else "Paused", bool = it) }
        }
        is DataRef.Weather -> {
            val w = weather
            when {
                w == null -> if (ref.field == WeatherField.Condition) DataValue("No weather yet") else DataValue.Missing
                ref.field == WeatherField.Temperature -> DataFormat.temperature(w.tempC, ref.unit)
                ref.field == WeatherField.High -> w.highC?.let { DataFormat.temperature(it, ref.unit) } ?: DataValue.Missing
                ref.field == WeatherField.Low -> w.lowC?.let { DataFormat.temperature(it, ref.unit) } ?: DataValue.Missing
                else -> DataValue(w.condition.ifBlank { "—" })
            }
        }
        is DataRef.Calendar -> {
            val e = event
            if (e == null) {
                if (ref.field == CalendarField.Title) DataValue("No upcoming events") else DataValue("")
            } else when (ref.field) {
                CalendarField.Title -> DataValue(e.title)
                CalendarField.StartTime -> DataValue(if (e.allDay) "All day" else DataFormat.dateTime(e.start, "h:mm a"))
                CalendarField.When -> DataValue(DataFormat.relative(time, e.start, e.allDay))
                CalendarField.MinutesUntil -> java.time.Duration.between(time, e.start).toMinutes().coerceAtLeast(0)
                    .let { DataValue(it.toString(), number = it.toDouble()) }
            }
        }
        is DataRef.WidgetState -> (state[ref.key] ?: false).let { DataValue(if (it) "On" else "Off", bool = it) }
    }
}

/**
 * The single place where device data is read. One instance per process, shared by the editor
 * and the widget host. Everything stays on the device.
 */
class DeviceData private constructor(private val context: Context) : DataSources {
    val media = MediaProvider(context)
    val weather = WeatherProvider(context)
    val calendar = CalendarProvider(context)

    private val refreshTick = MutableStateFlow(0)
    private val _status = MutableStateFlow(computeStatus())
    override val status: StateFlow<Map<DataSource, SourceStatus>> = _status.asStateFlow()

    override fun refresh() {
        _status.value = computeStatus()
        refreshTick.value++
    }

    override fun setManualWeather(tempC: Double, highC: Double?, lowC: Double?, condition: String) {
        weather.save(WeatherInfo(tempC, highC, lowC, condition, System.currentTimeMillis(), "manual"))
        _status.value = computeStatus()
        dev.widgetmaker.app.widget.StudioWidgetProvider.refreshAll(context)
    }

    override fun mediaAccessIntent(): Intent {
        val component = android.content.ComponentName(context, StudioNotificationListener::class.java)
        return if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            Intent(android.provider.Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
                .putExtra(android.provider.Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, component.flattenToString())
        } else Intent(android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
    }

    private fun computeStatus(): Map<DataSource, SourceStatus> {
        val w = weather.current()
        val weatherDetail = when {
            w == null -> "No weather yet. Connect a weather app or type it in."
            w.source == "manual" -> "Typed in ${ago(w.updatedAt)}"
            else -> "From ${w.source}, ${ago(w.updatedAt)}"
        }
        return mapOf(
            DataSource.Media to if (media.hasAccess()) SourceStatus(true, "Connected") else SourceStatus(false, "Needs notification access to see what's playing"),
            DataSource.Weather to SourceStatus(w != null, weatherDetail),
            DataSource.Calendar to if (calendar.hasAccess()) SourceStatus(true, "Connected") else SourceStatus(false, "Needs calendar permission"),
        )
    }

    private fun ago(ms: Long): String {
        val mins = (System.currentTimeMillis() - ms) / 60_000
        return when {
            mins < 1 -> "just now"
            mins < 60 -> "$mins min ago"
            mins < 48 * 60 -> "${mins / 60} h ago"
            else -> "${mins / 1440} days ago"
        }
    }

    fun readBattery(intent: Intent? = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))): BatteryInfo {
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val pct = if (level >= 0 && scale > 0) level * 100 / scale else 0
        return BatteryInfo(pct, status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL)
    }

    /** A single reading, used by the widget host. */
    fun snapshot(state: Map<String, Boolean> = emptyMap()): DeviceSnapshot {
        val now = LocalDateTime.now()
        return DeviceSnapshot(now, readBattery(), media.current(), weather.current(), calendar.next(now), state)
    }

    /** Live stream for the editor. It restarts on [refresh], so a newly granted permission takes effect. */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun stream(): Flow<DataSnapshot> = refreshTick.flatMapLatest {
        val clock = flow {
            while (true) {
                val now = LocalDateTime.now()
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
        // Re-query the calendar when it changes, and once a minute so "in 5 min" counts down.
        val minutes = clock.map { it.truncatedTo(ChronoUnit.MINUTES) }.distinctUntilChanged()
        val event = combine(calendar.changes(), minutes) { _, m -> calendar.next(m) }.distinctUntilChanged().flowOn(Dispatchers.IO)
        combine(clock, battery, media.flow(), weather.flow(), event) { t, b, m, w, e ->
            DeviceSnapshot(t, b, m, w, e) as DataSnapshot
        }
    }

    companion object {
        @Volatile private var instance: DeviceData? = null
        fun get(context: Context): DeviceData =
            instance ?: synchronized(this) { instance ?: DeviceData(context.applicationContext).also { instance = it } }
    }
}
