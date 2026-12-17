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
    val steps: Int? = null,
    val device: Map<dev.widgetmaker.model.DeviceField, DataValue> = emptyMap(),
    val state: Map<String, Boolean> = emptyMap(),
    val place: dev.widgetmaker.model.Place = dev.widgetmaker.model.Places.forZone(),
    val alarm: LocalDateTime? = null,
    val screenMinutes: Long? = null,
) : DataSnapshot {
    override fun resolve(ref: DataRef): DataValue = when (ref) {
        is DataRef.Time -> DataFormat.time(time, ref)
        is DataRef.Date -> DataFormat.date(time, ref)
        is DataRef.Battery -> when (ref.field) {
            BatteryField.Percent -> DataValue("${battery.percent}%", number = battery.percent.toDouble())
            BatteryField.Charging -> DataValue(if (battery.charging) "Charging" else "On battery", bool = battery.charging)
        }
        is DataRef.NowPlaying -> when (ref.field) {
            MediaField.Title -> DataValue(media?.title ?: "Nothing playing")
            MediaField.Artist -> DataValue(media?.artist ?: "")
            MediaField.Album -> DataValue(media?.album ?: "")
            MediaField.IsPlaying -> (media?.playing == true).let { DataValue(if (it) "Playing" else "Paused", bool = it) }
            // Blank while nothing plays, so an idle player shows just "Nothing playing".
            MediaField.Position -> media?.positionSec?.let { DataValue(DataFormat.duration(it), number = it.toDouble()) } ?: DataValue("", number = 0.0)
            MediaField.Duration -> (media?.durationSec ?: 0L).let { DataValue(DataFormat.duration(it), number = it.toDouble()) }
            MediaField.Progress -> media?.takeIf { it.durationSec > 0 }?.let { m ->
                val pct = (m.positionSec * 100.0 / m.durationSec).coerceIn(0.0, 100.0)
                DataValue("${pct.toInt()}%", number = pct)
            } ?: DataValue("0%", number = 0.0)
            MediaField.Remaining -> media?.takeIf { it.durationMs > 0 }?.let { m ->
                val left = ((m.durationMs - m.positionMs) / 1000L).coerceAtLeast(0L)
                DataValue("-" + DataFormat.duration(left), number = left.toDouble())
            } ?: DataValue("")
            MediaField.App -> DataValue(media?.app ?: "")
            MediaField.UpNext -> DataValue(media?.upNext ?: "")
            MediaField.Lyric -> DataValue(media?.let(Lyrics::lineAt) ?: "")
            MediaField.LyricOrArtist -> DataValue(media?.let { Lyrics.lineAt(it) ?: it.artist } ?: "")
        }
        is DataRef.Weather -> {
            val w = weather
            val day = if (ref.day > 0) w?.days?.getOrNull(ref.day) else null
            when {
                // A forecast day: its high is "the" temperature; unknown until online weather has run.
                ref.day > 0 -> when {
                    day == null -> if (ref.field == WeatherField.Sky) DataValue(dev.widgetmaker.model.Sky.Clear.name) else DataValue.Missing
                    ref.field == WeatherField.Temperature || ref.field == WeatherField.High -> DataFormat.temperature(day.highC, ref.unit)
                    ref.field == WeatherField.Low -> DataFormat.temperature(day.lowC, ref.unit)
                    ref.field == WeatherField.Sky -> DataValue(dev.widgetmaker.model.Sky.from(day.condition).name)
                    ref.field == WeatherField.City -> DataValue(w?.city?.ifBlank { "—" } ?: "—")
                    ref.field == WeatherField.RainChance -> WeatherText.percent(day.rainChance)
                    ref.field == WeatherField.RainSum || ref.field == WeatherField.Precipitation -> WeatherText.mm(day.rainMm)
                    ref.field == WeatherField.Wind -> WeatherText.kmh(day.windMaxKmh)
                    ref.field == WeatherField.Condition -> DataValue(day.condition)
                    else -> DataValue.Missing
                }
                w == null -> when (ref.field) {
                    WeatherField.Condition -> DataValue("No weather yet")
                    WeatherField.Sky -> DataValue(dev.widgetmaker.model.Sky.Clear.name)
                    WeatherField.AqiLevel, WeatherField.AqiCategory -> DataValue("")
                    else -> DataValue.Missing
                }
                ref.field == WeatherField.Temperature -> DataFormat.temperature(w.tempC, ref.unit)
                ref.field == WeatherField.High -> w.highC?.let { DataFormat.temperature(it, ref.unit) } ?: DataValue.Missing
                ref.field == WeatherField.Low -> w.lowC?.let { DataFormat.temperature(it, ref.unit) } ?: DataValue.Missing
                ref.field == WeatherField.Sky -> DataValue(dev.widgetmaker.model.Sky.from(w.condition).name)
                ref.field == WeatherField.City -> DataValue(w.city.ifBlank { "—" })
                ref.field == WeatherField.Condition -> DataValue(w.condition.ifBlank { "—" })
                else -> WeatherText.extra(w, ref.field)
            }
        }
        is DataRef.Calendar -> {
            val e = event
            if (e == null) {
                if (ref.field == CalendarField.Title) DataValue("No upcoming events") else DataValue("")
            } else when (ref.field) {
                CalendarField.Title -> DataValue(e.title)
                CalendarField.StartTime -> DataValue(if (e.allDay) "All day" else DataFormat.dateTime(e.start, "h:mm a"))
                CalendarField.StartTime24 -> DataValue(if (e.allDay) "All day" else DataFormat.dateTime(e.start, "HH:mm"))
                CalendarField.When -> DataValue(DataFormat.relative(time, e.start, e.allDay))
                CalendarField.MinutesUntil -> java.time.Duration.between(time, e.start).toMinutes().coerceAtLeast(0)
                    .let { DataValue(it.toString(), number = it.toDouble()) }
            }
        }
        is DataRef.WidgetState -> (state[ref.key] ?: false).let { DataValue(if (it) "On" else "Off", bool = it) }
        is DataRef.Countdown -> dev.widgetmaker.model.Countdowns.value(time, ref)
        // Only a widget's own timer has a time; elsewhere it reads as one not set yet.
        is DataRef.Timer -> dev.widgetmaker.model.Timers.resolve(dev.widgetmaker.model.TimerRun(), ref.field, 0L)
        DataRef.Steps -> steps?.let { DataValue("%,d".format(it), number = it.toDouble()) } ?: DataValue("—")
        is DataRef.Device -> device[ref.field]?.let(ref::shown) ?: DataValue("—")
        is DataRef.Alarm -> dev.widgetmaker.model.AlarmFormat.value(time, alarm, ref.field)
        is DataRef.Sun -> dev.widgetmaker.model.SunCalc.value(time, place, ref.field)
        DataRef.ScreenTime -> screenMinutes?.let { DataValue(dev.widgetmaker.model.AlarmFormat.hoursMinutes(it), number = it.toDouble()) } ?: DataValue("—")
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
    val steps = StepsProvider(context)
    val deviceState = DeviceStateProvider(context)
    val extras = PhoneExtras(context)

    private val refreshTick = MutableStateFlow(0)
    private val _status = MutableStateFlow(computeStatus())
    override val status: StateFlow<Map<DataSource, SourceStatus>> = _status.asStateFlow()

    override fun refresh() {
        _status.value = computeStatus()
        _online.value = onlineState()
        refreshTick.value++
    }

    private val onlineSettings = OnlineWeatherSettings(context)
    private fun onlineState() = dev.widgetmaker.editor.OnlineWeatherState(onlineSettings.enabled, onlineSettings.useLocation, onlineSettings.city, onlineSettings.lastError)
    private val _online = MutableStateFlow(onlineState())
    override val onlineWeather: StateFlow<dev.widgetmaker.editor.OnlineWeatherState> = _online.asStateFlow()

    override fun setOnlineWeather(enabled: Boolean, useLocation: Boolean, city: String) {
        onlineSettings.enabled = enabled
        onlineSettings.useLocation = useLocation
        onlineSettings.city = city.trim()
        if (!enabled) onlineSettings.lastError = ""
        _online.value = onlineState()
        WeatherSync.schedule(context)
    }

    override suspend fun updateWeatherNow(): String? = WeatherSync.update(context).also { _online.value = onlineState() }

    override fun setManualWeather(tempC: Double, highC: Double?, lowC: Double?, condition: String, city: String) {
        weather.save(WeatherInfo(tempC, highC, lowC, condition, System.currentTimeMillis(), "manual", city.trim()))
        _status.value = computeStatus()
        dev.widgetmaker.app.widget.StudioWidgetProvider.refreshAll(context)
    }

    override fun usageAccessIntent(): Intent = extras.usageAccessIntent()

    override fun place(): dev.widgetmaker.model.Place = extras.place()
    override val placeIsAuto: Boolean get() = extras.placeIsAuto

    override fun setPlace(place: dev.widgetmaker.model.Place?) {
        extras.setPlace(place)
        refresh()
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
            w == null -> "No weather yet. Turn on online weather, or type it in."
            w.source == "manual" -> "Typed in ${ago(w.updatedAt)}"
            else -> "From ${w.source}, ${ago(w.updatedAt)}"
        }
        return mapOf(
            DataSource.Media to if (media.hasAccess()) SourceStatus(true, "Connected") else SourceStatus(false, "Needs notification access to see what's playing"),
            DataSource.Weather to SourceStatus(w != null, weatherDetail),
            DataSource.Calendar to if (calendar.hasAccess()) SourceStatus(true, "Connected") else SourceStatus(false, "Needs calendar permission"),
            DataSource.ScreenTime to if (extras.hasUsageAccess()) SourceStatus(true, "Counting today's screen time") else SourceStatus(false, "Needs usage access, switched on in Settings"),
            DataSource.Sun to SourceStatus(true, extras.place().name + if (extras.placeIsAuto) " (from your time zone)" else ""),
            DataSource.Steps to when {
                !steps.available -> SourceStatus(false, "This phone has no step counter")
                steps.hasAccess() -> SourceStatus(true, "Counting on this phone")
                else -> SourceStatus(false, "Needs physical activity permission")
            },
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
        return DeviceSnapshot(
            now, readBattery(), media.current(), weather.current(), calendar.next(now), steps = steps.cached(), state = state, device = deviceState.read(),
            place = extras.place(), alarm = extras.nextAlarm(), screenMinutes = extras.screenMinutes(),
        )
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
        val base = combine(clock, battery, media.flow(), weather.flow(), event) { t, b, m, w, e -> DeviceSnapshot(t, b, m, w, e, device = emptyMap()) }
        // Wi-Fi, Bluetooth, memory and the like are slow system calls: read them every 2 seconds, off the main thread.
        val device = flow { while (true) { emit(deviceState.read()); delay(2000L) } }.distinctUntilChanged().flowOn(Dispatchers.IO)
        // Alarm, place and screen time change slowly: read them once a minute, off the main thread.
        val slow = minutes.map { Triple(extras.place(), extras.nextAlarm(), extras.screenMinutes()) }.distinctUntilChanged().flowOn(Dispatchers.IO)
        combine(base, device, steps.flow(), slow) { s, d, n, x -> s.copy(device = d, steps = n, place = x.first, alarm = x.second, screenMinutes = x.third) as DataSnapshot }
    }

    companion object {
        @Volatile private var instance: DeviceData? = null
        fun get(context: Context): DeviceData =
            instance ?: synchronized(this) { instance ?: DeviceData(context.applicationContext).also { instance = it } }
    }
}
