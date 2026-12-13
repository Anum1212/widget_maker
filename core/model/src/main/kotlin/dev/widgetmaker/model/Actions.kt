package dev.widgetmaker.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** What happens when the user taps this layer on the home screen. */
@Serializable
sealed interface TapAction {
    @Serializable @SerialName("launchApp")
    data class LaunchApp(val packageName: String) : TapAction

    @Serializable @SerialName("toggle")
    data class ToggleState(val key: String) : TapAction

    @Serializable @SerialName("media")
    data class Media(val command: MediaCommand) : TapAction

    /** Opens a system settings screen or panel (Wi-Fi, Bluetooth, volume…). Apps can no longer flip these directly. */
    @Serializable @SerialName("system")
    data class OpenSystem(val target: SystemTarget) : TapAction

    /** Turns the flashlight on or off. */
    @Serializable @SerialName("flashlight")
    data object Flashlight : TapAction

    @Serializable @SerialName("openEditor")
    data object OpenEditor : TapAction

    /** Opens the note a Notes layer shows, or lets the user choose one. */
    @Serializable @SerialName("openNote")
    data object OpenNote : TapAction
}

@Serializable
/** [RingUp]/[RingDown] move the ringtone volume; [SoundMode] steps Sound → Vibrate → Silent → Sound. */
enum class MediaCommand { PlayPause, Next, Previous, VolumeUp, VolumeDown, Mute, RingUp, RingDown, SoundMode }

@Serializable
enum class SystemTarget(val label: String) {
    Wifi("Wi-Fi"), Bluetooth("Bluetooth"), MobileData("Mobile data"), Volume("Sound & volume"), DoNotDisturb("Do Not Disturb"),
    Airplane("Airplane mode"), Location("Location"), Display("Display & rotation"), BatterySaver("Battery saver"), Alarms("Alarms"),
    CalendarApp("Calendar app"), Weather("Weather app"), Battery("Battery usage"),
}
