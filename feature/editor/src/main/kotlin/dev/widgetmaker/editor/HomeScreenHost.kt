package dev.widgetmaker.editor

import android.content.Intent
import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.coroutines.flow.StateFlow

data class HomeScreenStatus(
    /** How many copies of the widget are on the home screen. */
    val placed: Int,
    /** True when clock ticks can be exact ("Alarms & reminders" granted, or Android before 12). */
    val exactTicks: Boolean,
    /** The launcher supports adding a widget straight from the app. */
    val canPin: Boolean,
    /** Plain-English summary of how often the widget redraws, for example "Every minute while the screen is on". */
    val cadence: String,
)

/** The app module provides this so the editor can show and fix home-screen behaviour. */
interface HomeScreenHost {
    val status: StateFlow<HomeScreenStatus>
    fun refresh()
    /** Asks the launcher to place the widget. Returns false if the launcher can't do that. */
    fun pinWidget(): Boolean
    /** The settings screen for exact alarms, or null when not needed. */
    fun exactAlarmSettings(): Intent?
}

val LocalHomeScreenHost = staticCompositionLocalOf<HomeScreenHost?> { null }
