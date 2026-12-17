package dev.widgetmaker.model

import dev.widgetmaker.model.geometry.Frame
import kotlinx.serialization.Serializable

/**
 * The root document. It is saved as JSON and exported as a .zip together with its assets.
 *
 * [width]/[height] give the design canvas in design units. The home-screen widget scales
 * it to the launcher cell size and keeps the aspect ratio.
 */
@Serializable
data class WidgetProject(
    val schemaVersion: Int = CURRENT_SCHEMA,
    val id: String,
    val name: String = "Untitled widget",
    val width: Float = 320f,
    val height: Float = 160f,
    /** Suggested launcher grid size, e.g. 4x2. */
    val gridColumns: Int = 4,
    val gridRows: Int = 2,
    val layers: List<Layer> = emptyList(),
    val assets: List<Asset> = emptyList(),
    /** Values toggled by tap actions, keyed by [DataRef.WidgetState.key]. */
    val state: Map<String, Boolean> = emptyMap(),
    /** Colors the user saved in this project, shown first in every color picker. */
    val swatches: List<Argb> = emptyList(),
    /** A 3D look: the widget leans back and some layers float above it. Null = flat. */
    val depth: Depth? = null,
    /** This widget's own timer. Null for widgets that aren't timers. */
    val timer: TimerRun? = null,
) {
    val bounds: Frame get() = Frame(0f, 0f, width, height)

    companion object {
        const val CURRENT_SCHEMA = 1
    }
}

/**
 * The widget drawn as a tilted 3D card. It leans back [tiltX] degrees (top away from you) and turns
 * [tiltY] degrees (right side away). [layers] lifts layers, by id, that many design units off the
 * card toward you, so they shift against it as it tilts. In the app the phone's tilt adds to this.
 */
@Serializable
data class Depth(val tiltX: Float = 0f, val tiltY: Float = 0f, val layers: Map<String, Float> = emptyMap())

@Serializable
data class Asset(
    val id: String,
    val kind: AssetKind,
    /** Path inside the bundle, e.g. "fonts/Inter.ttf". */
    val path: String,
    val displayName: String = path.substringAfterLast('/'),
)

@Serializable
enum class AssetKind { Font, Image }
