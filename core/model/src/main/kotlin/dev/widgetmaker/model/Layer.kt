package dev.widgetmaker.model

import dev.widgetmaker.model.geometry.Frame
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * A node in the widget tree. Each [frame] is in its parent's local space, in design units.
 * Rotation is in degrees, clockwise, around the frame's center.
 */
@Serializable
sealed interface Layer {
    val id: String
    val name: String
    val frame: Frame
    val visible: Boolean
    val locked: Boolean
    val opacity: Float
    val blendMode: BlendMode
    val rules: List<VisualRule>
    val tapAction: TapAction?

    @Serializable @SerialName("shape")
    data class Shape(
        override val id: String,
        override val name: String = "Shape",
        override val frame: Frame,
        val shape: ShapeSpec = ShapeSpec.Rectangle(),
        val fill: Fill? = Fill.Solid(Argb.White),
        val stroke: Stroke? = null,
        val shadows: List<Shadow> = emptyList(),
        val booleanOps: List<BooleanOp> = emptyList(),
        /** Remembered so the picker can show which preset is active. */
        val surface: SurfacePreset? = null,
        override val visible: Boolean = true,
        override val locked: Boolean = false,
        override val opacity: Float = 1f,
        override val blendMode: BlendMode = BlendMode.Normal,
        override val rules: List<VisualRule> = emptyList(),
        override val tapAction: TapAction? = null,
    ) : Layer

    @Serializable @SerialName("text")
    data class Text(
        override val id: String,
        override val name: String = "Text",
        override val frame: Frame,
        val content: List<TextSegment> = listOf(TextSegment.Plain("Text")),
        val style: TextStyleSpec = TextStyleSpec(),
        override val visible: Boolean = true,
        override val locked: Boolean = false,
        override val opacity: Float = 1f,
        override val blendMode: BlendMode = BlendMode.Normal,
        override val rules: List<VisualRule> = emptyList(),
        override val tapAction: TapAction? = null,
    ) : Layer

    @Serializable @SerialName("image")
    data class Image(
        override val id: String,
        override val name: String = "Image",
        override val frame: Frame,
        val assetId: String,
        val fit: ImageFit = ImageFit.Cover,
        /** "Fit Inside Shape": clip the image to this shape. */
        val mask: ShapeSpec? = null,
        val cornerRadii: CornerRadii = CornerRadii.Zero,
        override val visible: Boolean = true,
        override val locked: Boolean = false,
        override val opacity: Float = 1f,
        override val blendMode: BlendMode = BlendMode.Normal,
        override val rules: List<VisualRule> = emptyList(),
        override val tapAction: TapAction? = null,
    ) : Layer

    /**
     * A bar or ring that fills according to a live value (battery %, by default).
     * A bar fills the inside of [shape], so it can be clipped to any shape.
     */
    @Serializable @SerialName("progress")
    data class Progress(
        override val id: String,
        override val name: String = "Progress",
        override val frame: Frame,
        val source: DataRef = DataRef.Battery(),
        val min: Float = 0f,
        val max: Float = 100f,
        val style: ProgressStyle = ProgressStyle.Bar(),
        /** Outline the bar fills. Ignored for rings. */
        val shape: ShapeSpec = ShapeSpec.Pill,
        val track: Fill? = Fill.Solid(Argb.hex(0x33FFFFFF)),
        val fill: Fill = Fill.Solid(Argb.hex(0xFF55EFC4)),
        override val visible: Boolean = true,
        override val locked: Boolean = false,
        override val opacity: Float = 1f,
        override val blendMode: BlendMode = BlendMode.Normal,
        override val rules: List<VisualRule> = emptyList(),
        override val tapAction: TapAction? = null,
    ) : Layer {
        /** 0..1 from the live value. Non-numeric values count as empty. */
        fun fraction(data: DataSnapshot): Float {
            val v = data.resolve(source).number?.toFloat() ?: return 0f
            if (max <= min) return 0f
            return ((v - min) / (max - min)).coerceIn(0f, 1f)
        }
    }

    @Serializable @SerialName("group")
    data class Group(
        override val id: String,
        override val name: String = "Group",
        override val frame: Frame,
        val children: List<Layer> = emptyList(),
        val layout: GroupLayout = GroupLayout.Freeform,
        /** "Fit Inside Shape": children are clipped to this shape drawn over the group's frame. */
        val mask: ShapeSpec? = null,
        override val visible: Boolean = true,
        override val locked: Boolean = false,
        override val opacity: Float = 1f,
        override val blendMode: BlendMode = BlendMode.Normal,
        override val rules: List<VisualRule> = emptyList(),
        override val tapAction: TapAction? = null,
    ) : Layer
}

@Serializable
enum class ImageFit { Cover, Contain, Stretch }

@Serializable
enum class CrossAlign { Start, Center, End }

@Serializable
sealed interface GroupLayout {
    /** Children keep the positions you drag them to. */
    @Serializable @SerialName("freeform")
    data object Freeform : GroupLayout

    /** Children are placed left→right, [spacing] apart. */
    @Serializable @SerialName("row")
    data class AutoRow(val spacing: Float = 8f, val padding: Float = 0f, val align: CrossAlign = CrossAlign.Center) : GroupLayout

    /** Children are stacked top→bottom, [spacing] apart. */
    @Serializable @SerialName("column")
    data class AutoColumn(val spacing: Float = 8f, val padding: Float = 0f, val align: CrossAlign = CrossAlign.Center) : GroupLayout
}

/** Copies the properties every layer shares without a `when` at each call site. */
fun Layer.withBase(
    frame: Frame = this.frame,
    name: String = this.name,
    visible: Boolean = this.visible,
    locked: Boolean = this.locked,
    opacity: Float = this.opacity,
    blendMode: BlendMode = this.blendMode,
): Layer = when (this) {
    is Layer.Shape -> copy(frame = frame, name = name, visible = visible, locked = locked, opacity = opacity, blendMode = blendMode)
    is Layer.Text -> copy(frame = frame, name = name, visible = visible, locked = locked, opacity = opacity, blendMode = blendMode)
    is Layer.Image -> copy(frame = frame, name = name, visible = visible, locked = locked, opacity = opacity, blendMode = blendMode)
    is Layer.Progress -> copy(frame = frame, name = name, visible = visible, locked = locked, opacity = opacity, blendMode = blendMode)
    is Layer.Group -> copy(frame = frame, name = name, visible = visible, locked = locked, opacity = opacity, blendMode = blendMode)
}

/** Plain text of a text layer with chips resolved. */
fun Layer.Text.resolveText(data: DataSnapshot): String {
    val raw = content.joinToString("") {
        when (it) {
            is TextSegment.Plain -> it.text
            is TextSegment.Chip -> data.resolve(it.data).text
        }
    }
    return when (style.case) {
        TextCase.AsTyped -> raw
        TextCase.Upper -> raw.uppercase()
        TextCase.Lower -> raw.lowercase()
        TextCase.Title -> raw.split(' ').joinToString(" ") { w -> w.replaceFirstChar { it.uppercaseChar() } }
    }
}

/**
 * Sets a new frame and scales what lives in local space with it: cut-out frames, and children
 * of a Freeform Group. A resized ring keeps its hole, and a resized group scales as one piece.
 */
fun Layer.resizedTo(to: Frame): Layer {
    val sx = if (frame.width > 0f) to.width / frame.width else 1f
    val sy = if (frame.height > 0f) to.height / frame.height else 1f
    if (sx == 1f && sy == 1f) return withBase(frame = to)
    fun Frame.scaled() = copy(x = x * sx, y = y * sy, width = width * sx, height = height * sy)
    return when (this) {
        is Layer.Shape -> copy(frame = to, booleanOps = booleanOps.map { it.copy(frame = it.frame.scaled()) })
        is Layer.Group ->
            if (layout == GroupLayout.Freeform) copy(frame = to, children = children.map { it.resizedTo(it.frame.scaled()) })
            else copy(frame = to)
        else -> withBase(frame = to)
    }
}

@Serializable
enum class FillDirection { LeftToRight, RightToLeft, BottomToTop, TopToBottom }

@Serializable
sealed interface ProgressStyle {
    /** Fills the layer's shape from one side. */
    @Serializable @SerialName("bar")
    data class Bar(val direction: FillDirection = FillDirection.LeftToRight) : ProgressStyle

    /** An arc track around the frame's center. [sweep] = 360 is a full ring. */
    @Serializable @SerialName("ring")
    data class Ring(
        val thickness: Float = 10f,
        val startAngle: Float = -90f,
        val sweep: Float = 360f,
        val roundCaps: Boolean = true,
    ) : ProgressStyle
}

fun Layer.withRules(rules: List<VisualRule>): Layer = when (this) {
    is Layer.Shape -> copy(rules = rules)
    is Layer.Text -> copy(rules = rules)
    is Layer.Image -> copy(rules = rules)
    is Layer.Progress -> copy(rules = rules)
    is Layer.Group -> copy(rules = rules)
}

fun Layer.withTapAction(action: TapAction?): Layer = when (this) {
    is Layer.Shape -> copy(tapAction = action)
    is Layer.Text -> copy(tapAction = action)
    is Layer.Image -> copy(tapAction = action)
    is Layer.Progress -> copy(tapAction = action)
    is Layer.Group -> copy(tapAction = action)
}
