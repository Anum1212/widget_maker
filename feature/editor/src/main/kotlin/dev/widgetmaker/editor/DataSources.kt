package dev.widgetmaker.editor

import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.coroutines.flow.StateFlow

/** Data sources that need the user to connect them. Time, date and battery always work. */
enum class DataSource { Media, Weather, Calendar, Steps, ScreenTime, Sun }

data class SourceStatus(val connected: Boolean, val detail: String)

/** Weather fetched online from Open-Meteo, for the phone's rough location or a [city]. [error] is blank when the last try worked. */
data class OnlineWeatherState(val enabled: Boolean, val useLocation: Boolean, val city: String, val error: String)

/** The app module provides this so the editor can show source status and help the user connect them. */
interface DataSources {
    val status: StateFlow<Map<DataSource, SourceStatus>>

    /** Re-checks permissions and restarts the live streams. Call this after the user returns from Settings. */
    fun refresh()

    /** Weather with no weather app connected: the user types the values in. */
    fun setManualWeather(tempC: Double, highC: Double?, lowC: Double?, condition: String, city: String = "")

    val onlineWeather: StateFlow<OnlineWeatherState>

    /** Turns online weather on or off and picks where it is for. Turning it on fetches straight away. */
    fun setOnlineWeather(enabled: Boolean, useLocation: Boolean, city: String)

    /** Fetches the weather now. Returns a message for the user when it fails, else null. */
    suspend fun updateWeatherNow(): String?

    /** Opens the system screen where the user grants notification access (needed for media). */
    fun mediaAccessIntent(): android.content.Intent

    /** Opens the system screen where the user switches on usage access (needed for screen time). */
    fun usageAccessIntent(): android.content.Intent

    /** Where sunrise and sunset are worked out for. */
    fun place(): dev.widgetmaker.model.Place
    val placeIsAuto: Boolean

    /** Picks a city for sunrise and sunset; null goes back to the time zone's city. */
    fun setPlace(place: dev.widgetmaker.model.Place?)
}

val LocalDataSources = staticCompositionLocalOf<DataSources?> { null }
