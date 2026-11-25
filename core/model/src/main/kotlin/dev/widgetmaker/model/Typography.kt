package dev.widgetmaker.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
sealed interface FontRef {
    /** Platform families: "sans", "serif", "mono", "condensed", "rounded" (falls back to sans). */
    @Serializable @SerialName("builtin")
    data class BuiltIn(val family: String = "sans") : FontRef

    /** A .ttf/.otf the user imported, stored in the project's asset bundle. */
    @Serializable @SerialName("asset")
    data class Asset(val assetId: String) : FontRef
}

/** The 9-dot alignment grid. */
@Serializable
enum class Alignment9(val h: Int, val v: Int) {
    TopStart(-1, -1), TopCenter(0, -1), TopEnd(1, -1),
    CenterStart(-1, 0), Center(0, 0), CenterEnd(1, 0),
    BottomStart(-1, 1), BottomCenter(0, 1), BottomEnd(1, 1);

    companion object {
        fun of(h: Int, v: Int) = entries.first { it.h == h && it.v == v }
    }
}

@Serializable
enum class TextCase { AsTyped, Upper, Lower, Title }

@Serializable
data class TextStyleSpec(
    val font: FontRef = FontRef.BuiltIn(),
    val size: Float = 24f,
    /** 100–900. */
    val weight: Int = 500,
    val italic: Boolean = false,
    val fill: Fill = Fill.Solid(Argb.White),
    val stroke: Stroke? = null,
    val shadows: List<Shadow> = emptyList(),
    /** Extra letter spacing in em (0.05 = 5% of font size). */
    val letterSpacing: Float = 0f,
    val lineHeight: Float = 1.2f,
    val align: Alignment9 = Alignment9.Center,
    val case: TextCase = TextCase.AsTyped,
    /**
     * Curved text. 0 = straight. Positive values bend into a smile/arc above,
     * up to ±360 for a full circle. A single slider drives this value.
     */
    val curve: Float = 0f,
    /** Shrink the font (never below [minSize]) so the text always fits its box. */
    val autoFit: Boolean = false,
    val minSize: Float = 8f,
    val maxLines: Int = 1,
    val skewX: Float = 0f,
)

/** Text is plain runs mixed with live data chips, e.g. "Battery " + [Battery %]. */
@Serializable
sealed interface TextSegment {
    @Serializable @SerialName("text")
    data class Plain(val text: String) : TextSegment

    @Serializable @SerialName("chip")
    data class Chip(val data: DataRef) : TextSegment
}
