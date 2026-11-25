package dev.widgetmaker.model

import dev.widgetmaker.model.serialization.ArgbSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Packed 0xAARRGGBB color, serialized as "#AARRGGBB" so project JSON stays readable. */
@Serializable(with = ArgbSerializer::class)
@JvmInline
value class Argb(val value: Int) {
    val alpha: Int get() = (value ushr 24) and 0xFF
    val red: Int get() = (value ushr 16) and 0xFF
    val green: Int get() = (value ushr 8) and 0xFF
    val blue: Int get() = value and 0xFF

    fun withAlpha(a: Float): Argb =
        Argb(((a.coerceIn(0f, 1f) * 255).toInt() shl 24) or (value and 0x00FFFFFF))

    companion object {
        fun rgb(r: Int, g: Int, b: Int, a: Int = 255) = Argb((a shl 24) or (r shl 16) or (g shl 8) or b)
        fun hex(hex: Long) = Argb(hex.toInt())
        val White = Argb(0xFFFFFFFF.toInt())
        val Black = Argb(0xFF000000.toInt())
        val Transparent = Argb(0)
    }
}

@Serializable
data class ColorStop(val position: Float, val color: Argb)

/** How an area is painted. Gradient geometry is in fractions (0..1) of the layer bounds. */
@Serializable
sealed interface Fill {
    @Serializable @SerialName("solid")
    data class Solid(val color: Argb) : Fill

    /** [angle] in degrees, 0 = left→right, 90 = top→bottom. */
    @Serializable @SerialName("linear")
    data class Linear(val stops: List<ColorStop>, val angle: Float = 90f) : Fill

    @Serializable @SerialName("radial")
    data class Radial(
        val stops: List<ColorStop>,
        val centerX: Float = 0.5f,
        val centerY: Float = 0.5f,
        /** Fraction of the larger side. */
        val radius: Float = 0.5f,
    ) : Fill

    @Serializable @SerialName("sweep")
    data class Sweep(
        val stops: List<ColorStop>,
        val centerX: Float = 0.5f,
        val centerY: Float = 0.5f,
        val startAngle: Float = 0f,
    ) : Fill

    /**
     * Mesh gradient: a grid of colored control points ([columns] x [rows], row-major).
     * Rendered as bilinear-blended patches (Milestone 2).
     */
    @Serializable @SerialName("mesh")
    data class Mesh(val columns: Int, val rows: Int, val colors: List<Argb>) : Fill
}

@Serializable
enum class StrokeAlign { Inside, Center, Outside }

@Serializable
data class Stroke(
    val width: Float,
    val fill: Fill = Fill.Solid(Argb.White),
    val align: StrokeAlign = StrokeAlign.Inside,
    /** Dash on/off lengths in design units; empty = solid line. */
    val dash: List<Float> = emptyList(),
)

/** Drop shadow. Several can be stacked for soft, realistic depth. */
@Serializable
data class Shadow(
    val color: Argb = Argb.hex(0x40000000),
    val dx: Float = 0f,
    val dy: Float = 4f,
    val blur: Float = 12f,
    /** Grows (or shrinks if negative) the shadow shape before blurring. */
    val spread: Float = 0f,
)

@Serializable
enum class BlendMode { Normal, Multiply, Screen, Overlay, Darken, Lighten, Add }

/** One-tap looks. Applying a preset writes ordinary fill/stroke/shadow values (see [SurfacePresets]). */
@Serializable
enum class SurfacePreset { FrostedGlass, SoftShadowCard, Neumorphic, CrispOutline, LinearGradient, MeshGradient }
