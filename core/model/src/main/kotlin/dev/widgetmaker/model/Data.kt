package dev.widgetmaker.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

/**
 * A live value a data chip or rule can read. These replace formula strings:
 * the user taps "Insert Data → Battery %" and gets [DataRef.Battery].
 */
@Serializable
sealed interface DataRef {
    /**
     * [pattern] uses java.time patterns: "HH:mm" (24-hour), "h:mm a" (12-hour with AM/PM), "a" (AM/PM alone).
     * For rules, the value's number is the hour of day as a decimal (18.5 = 6:30 PM).
     */
    @Serializable @SerialName("time")
    data class Time(val pattern: String = "HH:mm") : DataRef {
        val is12Hour: Boolean get() = pattern.contains('h') || pattern.contains('a') || pattern.contains('K')
    }

    @Serializable @SerialName("date")
    data class Date(val pattern: String = "EEE, MMM d") : DataRef

    @Serializable @SerialName("battery")
    data class Battery(val field: BatteryField = BatteryField.Percent) : DataRef

    @Serializable @SerialName("weather")
    data class Weather(val field: WeatherField = WeatherField.Temperature, val unit: TempUnit = TempUnit.Celsius) : DataRef

    @Serializable @SerialName("media")
    data class NowPlaying(val field: MediaField = MediaField.Title) : DataRef

    /** The next event in the device calendar (needs calendar permission). */
    @Serializable @SerialName("calendar")
    data class Calendar(val field: CalendarField = CalendarField.Title) : DataRef

    /** A value the widget owns, flipped by a [TapAction.ToggleState] tap. */
    @Serializable @SerialName("state")
    data class WidgetState(val key: String) : DataRef
}

@Serializable enum class BatteryField { Percent, Charging }
@Serializable enum class WeatherField { Temperature, Condition, High, Low }
@Serializable enum class MediaField { Title, Artist, Album, IsPlaying }
/** [MinutesUntil] is numeric, for rules like "event starts in under 15 minutes". */
@Serializable enum class CalendarField { Title, StartTime, When, MinutesUntil }
@Serializable enum class TempUnit(val symbol: String) { Celsius("°C"), Fahrenheit("°F") }

/** A resolved value. [number]/[bool] are set when the source is numeric/boolean so rules can compare. */
data class DataValue(val text: String, val number: Double? = null, val bool: Boolean? = null) {
    companion object {
        val Missing = DataValue("—")
    }
}

/** Resolves chips at render time. Editor and widget host share the same implementation. */
fun interface DataSnapshot {
    fun resolve(ref: DataRef): DataValue
}

/** Shared formatting, so the device data and the samples look the same. */
object DataFormat {
    private val formatters = java.util.concurrent.ConcurrentHashMap<String, DateTimeFormatter>()

    fun dateTime(t: LocalDateTime, pattern: String): String = runCatching {
        formatters.getOrPut(pattern) { DateTimeFormatter.ofPattern(pattern, Locale.getDefault()) }.format(t)
    }.getOrDefault("?")

    fun time(t: LocalDateTime, ref: DataRef.Time) = DataValue(dateTime(t, ref.pattern), number = t.hour + t.minute / 60.0)

    /** Temperature with no unit letter ("24°"). The number is in the chosen unit, so rules compare what the user sees. */
    fun temperature(celsius: Double, unit: TempUnit): DataValue {
        val v = if (unit == TempUnit.Fahrenheit) celsius * 9.0 / 5.0 + 32.0 else celsius
        return DataValue("${v.roundToInt()}°", number = v.roundToInt().toDouble())
    }

    /** "Now", "in 25 min", "in 3 h", "Tomorrow 9:00 AM", "Fri 9:00 AM". */
    fun relative(now: LocalDateTime, start: LocalDateTime, allDay: Boolean): String {
        val mins = java.time.Duration.between(now, start).toMinutes()
        val clock = dateTime(start, "h:mm a")
        return when {
            mins <= 0 -> "Now"
            allDay && start.toLocalDate() == now.toLocalDate() -> "Today"
            mins < 60 -> "in $mins min"
            start.toLocalDate() == now.toLocalDate() -> "in ${mins / 60} h"
            start.toLocalDate() == now.toLocalDate().plusDays(1) -> if (allDay) "Tomorrow" else "Tomorrow $clock"
            else -> dateTime(start, if (allDay) "EEE" else "EEE h:mm a")
        }
    }
}

/** Deterministic values for previews, thumbnails and tests: Wed Nov 25 2026, 12:30 PM. */
object SampleData : DataSnapshot {
    private val now = LocalDateTime.of(2026, 11, 25, 12, 30)

    override fun resolve(ref: DataRef): DataValue = when (ref) {
        is DataRef.Time -> DataFormat.time(now, ref)
        is DataRef.Date -> DataValue(DataFormat.dateTime(now, ref.pattern))
        is DataRef.Battery -> when (ref.field) {
            BatteryField.Percent -> DataValue("76%", number = 76.0)
            BatteryField.Charging -> DataValue("Charging", bool = true)
        }
        is DataRef.Weather -> when (ref.field) {
            WeatherField.Temperature -> DataFormat.temperature(24.0, ref.unit)
            WeatherField.Condition -> DataValue("Sunny")
            WeatherField.High -> DataFormat.temperature(27.0, ref.unit)
            WeatherField.Low -> DataFormat.temperature(16.0, ref.unit)
        }
        is DataRef.NowPlaying -> when (ref.field) {
            MediaField.Title -> DataValue("Midnight City")
            MediaField.Artist -> DataValue("M83")
            MediaField.Album -> DataValue("Hurry Up, We're Dreaming")
            MediaField.IsPlaying -> DataValue("Playing", bool = true)
        }
        is DataRef.Calendar -> when (ref.field) {
            CalendarField.Title -> DataValue("Design review")
            CalendarField.StartTime -> DataValue("3:00 PM")
            CalendarField.When -> DataValue("in 2 h")
            CalendarField.MinutesUntil -> DataValue("150", number = 150.0)
        }
        is DataRef.WidgetState -> DataValue("Off", bool = false)
    }
}

/**
 * Overrides chosen values, used by the rule builder's "Preview at…" controls so the user can
 * see a rule fire without waiting for the battery to run low.
 */
class PreviewSnapshot(private val base: DataSnapshot, private val overrides: Map<DataRef, DataValue>) : DataSnapshot {
    override fun resolve(ref: DataRef): DataValue = overrides[ref] ?: base.resolve(ref)
    override fun equals(other: Any?) = other is PreviewSnapshot && other.base == base && other.overrides == overrides
    override fun hashCode() = base.hashCode() * 31 + overrides.hashCode()
}

/** Short, plain-English label for a chip ("Battery %"). */
val DataRef.label: String
    get() = when (this) {
        is DataRef.Time -> if (is12Hour) "Time 12h" else "Time"
        is DataRef.Date -> "Day & Date"
        is DataRef.Battery -> if (field == BatteryField.Percent) "Battery %" else "Charging"
        is DataRef.Weather -> when (field) {
            WeatherField.Temperature -> "Weather"
            WeatherField.Condition -> "Conditions"
            WeatherField.High -> "High"
            WeatherField.Low -> "Low"
        }
        is DataRef.NowPlaying -> when (field) {
            MediaField.Title -> "Current Song"
            MediaField.Artist -> "Artist"
            MediaField.Album -> "Album"
            MediaField.IsPlaying -> "Is Playing"
        }
        is DataRef.Calendar -> when (field) {
            CalendarField.Title -> "Next Event"
            CalendarField.StartTime -> "Event Time"
            CalendarField.When -> "Starts In"
            CalendarField.MinutesUntil -> "Minutes to Event"
        }
        is DataRef.WidgetState -> "Toggle: $key"
    }

/** How a rule condition names this value ("Battery %", "Hour of day"). */
val DataRef.ruleLabel: String
    get() = when (this) {
        is DataRef.Time -> "Hour of day"
        else -> label
    }

/** Live data plus [project]'s saved on/off switches, as the home-screen widget sees it. */
fun DataSnapshot.withSwitches(project: WidgetProject): DataSnapshot {
    if (project.state.isEmpty()) return this
    val switches = project.state.map { (k, on) -> DataRef.WidgetState(k) as DataRef to DataValue(if (on) "On" else "Off", bool = on) }.toMap()
    return PreviewSnapshot(this, switches)
}
