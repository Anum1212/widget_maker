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

    @Serializable @SerialName("openEditor")
    data object OpenEditor : TapAction
}

@Serializable
enum class MediaCommand { PlayPause, Next, Previous }
