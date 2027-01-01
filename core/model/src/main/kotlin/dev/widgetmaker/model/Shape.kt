package dev.widgetmaker.model

import dev.widgetmaker.model.geometry.Frame
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Per-corner radii in design units. Start/End follow layout direction (LTR: start = left). */
@Serializable
data class CornerRadii(
    val topStart: Float = 0f,
    val topEnd: Float = 0f,
    val bottomEnd: Float = 0f,
    val bottomStart: Float = 0f,
) {
    val isUniform: Boolean get() = topStart == topEnd && topEnd == bottomEnd && bottomEnd == bottomStart
    val max: Float get() = maxOf(topStart, topEnd, bottomEnd, bottomStart)

    companion object {
        fun all(r: Float) = CornerRadii(r, r, r, r)
        val Zero = CornerRadii()
    }
}

/** Parametric shapes. Each is resolved to a Path that fills the layer's frame. */
@Serializable
sealed interface ShapeSpec {
    @Serializable @SerialName("rect")
    data class Rectangle(val corners: CornerRadii = CornerRadii.Zero) : ShapeSpec

    @Serializable @SerialName("ellipse")
    data object Ellipse : ShapeSpec

    /** Superellipse |x|^n + |y|^n = 1. n = 2 is an ellipse; ~4–5 is the "iOS icon" look. */
    @Serializable @SerialName("squircle")
    data class Squircle(val exponent: Float = 4.5f) : ShapeSpec

    @Serializable @SerialName("pill")
    data object Pill : ShapeSpec

    @Serializable @SerialName("polygon")
    data class Polygon(val sides: Int = 6, val cornerRadius: Float = 0f) : ShapeSpec

    @Serializable @SerialName("star")
    data class Star(val points: Int = 5, val innerRatio: Float = 0.5f, val cornerRadius: Float = 0f) : ShapeSpec

    /** Rectangle with a fully rounded top, like a doorway. */
    @Serializable @SerialName("arch")
    data class Arch(val bottomRadius: Float = 0f) : ShapeSpec

    /** Organic blob. The same [seed] always gives the same outline. */
    @Serializable @SerialName("blob")
    data class Blob(val seed: Int = 1, val lobes: Int = 6, val wobble: Float = 0.25f) : ShapeSpec

    /** A scalloped "cookie" circle, as in Material 3 Expressive. [bumps] scallops, [depth] as a fraction of the radius. */
    @Serializable @SerialName("cookie")
    data class Cookie(val bumps: Int = 9, val depth: Float = 0.08f) : ShapeSpec

    /** A drawing: SVG path data on a [w]×[h] canvas, stretched to the frame. Waves, torn paper, a turned corner. */
    @Serializable @SerialName("drawn")
    data class Drawn(val path: String, val w: Float, val h: Float) : ShapeSpec
}

@Serializable
enum class PathOp {
    /** Merge both shapes. */
    Merge,
    /** Punch the second shape out of the first (notches, rings). */
    Cutout,
    /** Keep only the overlap. */
    Intersect,
    /** Keep everything except the overlap. */
    Exclude,
}

/** A boolean operation applied to the host shape. [frame] is in the host layer's local space. */
@Serializable
data class BooleanOp(val op: PathOp, val shape: ShapeSpec, val frame: Frame)
