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
) {
    val bounds: Frame get() = Frame(0f, 0f, width, height)

    companion object {
        const val CURRENT_SCHEMA = 1
    }
}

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
