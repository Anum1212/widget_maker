package dev.widgetmaker.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * A live value a data chip or rule can read. These replace formula strings:
 * the user taps "Insert Data → Battery %" and gets [DataRef.Battery].
 */
@Serializable
sealed interface DataRef {
    /** [pattern] uses java.time / ICU patterns ("HH:mm", "h:mm a"). */
    @Serializable @SerialName("time")
    data class Time(val pattern: String = "HH:mm") : DataRef

    @Serializable @SerialName("date")
    data class Date(val pattern: String = "EEE, MMM d") : DataRef

    @Serializable @SerialName("battery")
    data class Battery(val field: BatteryField = BatteryField.Percent) : DataRef

    @Serializable @SerialName("weather")
    data class Weather(val field: WeatherField = WeatherField.Temperature) : DataRef

    @Serializable @SerialName("media")
    data class NowPlaying(val field: MediaField = MediaField.Title) : DataRef

    /** A value the widget owns, flipped by a [TapAction.ToggleState] tap. */
    @Serializable @SerialName("state")
    data class WidgetState(val key: String) : DataRef
}

@Serializable enum class BatteryField { Percent, Charging }
@Serializable enum class WeatherField { Temperature, Condition, High, Low }
@Serializable enum class MediaField { Title, Artist, Album, IsPlaying }

/** A resolved value. [number]/[bool] are set when the source is numeric/boolean so rules can compare. */
data class DataValue(val text: String, val number: Double? = null, val bool: Boolean? = null)

/** Resolves chips at render time. Editor and widget host share the same implementation. */
fun interface DataSnapshot {
    fun resolve(ref: DataRef): DataValue
}

/** Deterministic values for previews, thumbnails and tests. */
object SampleData : DataSnapshot {
    override fun resolve(ref: DataRef): DataValue = when (ref) {
        is DataRef.Time -> DataValue("12:30")
        is DataRef.Date -> DataValue("Wed, Nov 25")
        is DataRef.Battery -> when (ref.field) {
            BatteryField.Percent -> DataValue("76%", number = 76.0)
            BatteryField.Charging -> DataValue("Charging", bool = true)
        }
        is DataRef.Weather -> when (ref.field) {
            WeatherField.Temperature -> DataValue("24°", number = 24.0)
            WeatherField.Condition -> DataValue("Sunny")
            WeatherField.High -> DataValue("27°", number = 27.0)
            WeatherField.Low -> DataValue("16°", number = 16.0)
        }
        is DataRef.NowPlaying -> when (ref.field) {
            MediaField.Title -> DataValue("Midnight City")
            MediaField.Artist -> DataValue("M83")
            MediaField.Album -> DataValue("Hurry Up, We're Dreaming")
            MediaField.IsPlaying -> DataValue("Playing", bool = true)
        }
        is DataRef.WidgetState -> DataValue("Off", bool = false)
    }
}

/** Short, plain-English label for a chip ("Battery %"). */
val DataRef.label: String
    get() = when (this) {
        is DataRef.Time -> "Time"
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
        is DataRef.WidgetState -> "Toggle: $key"
    }
