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
    /** Blurs the whole layer by this many design units (0 = sharp). */
    val blur: Float
    /**
     * Frosted glass: what is behind the layer (the wallpaper and layers underneath) shows through,
     * blurred by this many design units, inside its outline. 0 = off.
     */
    val frost: Float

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
        /** Softness: blurs the edges by this many design units. A soft colored circle makes a glow. */
        override val blur: Float = 0f,
        val adjust: ColorAdjust? = null,
        /** Remembered so the picker can show which preset is active. */
        val surface: SurfacePreset? = null,
        override val frost: Float = 0f,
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
        override val blur: Float = 0f,
        override val frost: Float = 0f,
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
        /** Imported image. Blank for a [live] image that has nothing to fall back to. */
        val assetId: String = "",
        /** Draw a picture from the phone instead (album art). [assetId] is shown when there is none. */
        val live: LiveImage? = null,
        val fit: ImageFit = ImageFit.Cover,
        /** "Fit Inside Shape": clip the image to this shape. */
        val mask: ShapeSpec? = null,
        val cornerRadii: CornerRadii = CornerRadii.Zero,
        val adjust: ColorAdjust? = null,
        override val blur: Float = 0f,
        override val frost: Float = 0f,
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
        /** A neon halo around the filled part, this wide. 0 = none. */
        val glow: Float = 0f,
        override val blur: Float = 0f,
        override val frost: Float = 0f,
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

    /**
     * A month calendar: weekday header plus the days of the current month, with today marked.
     * It follows the live date, so it rolls over by itself at the start of each month.
     */
    @Serializable @SerialName("monthgrid")
    data class MonthGrid(
        override val id: String,
        override val name: String = "Month",
        override val frame: Frame,
        val font: FontRef = FontRef.BuiltIn(),
        val weight: Int = 500,
        val textFill: Fill = Fill.Solid(Argb.White),
        val headerFill: Fill = Fill.Solid(Argb.hex(0xB3FFFFFF)),
        val todayFill: Fill = Fill.Solid(Argb.hex(0xFFE53935)),
        val todayTextFill: Fill = Fill.Solid(Argb.White),
        val weekStart: WeekStart = WeekStart.Sunday,
        val showHeader: Boolean = true,
        /** Day text size as a share of the cell height. */
        val textScale: Float = 0.5f,
        override val blur: Float = 0f,
        override val frost: Float = 0f,
        override val visible: Boolean = true,
        override val locked: Boolean = false,
        override val opacity: Float = 1f,
        override val blendMode: BlendMode = BlendMode.Normal,
        override val rules: List<VisualRule> = emptyList(),
        override val tapAction: TapAction? = null,
    ) : Layer

    /**
     * A word clock: a grid of letters where the words for the time light up ("IT IS TEN TO FOUR").
     * [glow] adds a soft halo in the lit color, for neon looks.
     */
    @Serializable @SerialName("wordclock")
    data class WordClock(
        override val id: String,
        override val name: String = "Word clock",
        override val frame: Frame,
        val font: FontRef = FontRef.BuiltIn(),
        val weight: Int = 600,
        val litFill: Fill = Fill.Solid(Argb.White),
        val dimFill: Fill = Fill.Solid(Argb.hex(0x26FFFFFF)),
        val glow: Boolean = false,
        /** Letter size as a share of the cell height. */
        val textScale: Float = 0.62f,
        override val blur: Float = 0f,
        override val frost: Float = 0f,
        override val visible: Boolean = true,
        override val locked: Boolean = false,
        override val opacity: Float = 1f,
        override val blendMode: BlendMode = BlendMode.Normal,
        override val rules: List<VisualRule> = emptyList(),
        override val tapAction: TapAction? = null,
    ) : Layer

    /**
     * A note: rich text with headings, bullets, numbered items and checklists. On the home screen
     * it scrolls when it is longer than its frame, and checklist items tick off with a tap.
     * [color], [size] and [font] are the defaults; any stretch of text can override them.
     */
    @Serializable @SerialName("notes")
    data class Notes(
        override val id: String,
        override val name: String = "Notes",
        override val frame: Frame,
        val doc: NoteDoc = NoteDoc(),
        /** The notebook [Note] shown here. When set, [doc] is only a stand-in until it loads. */
        val noteId: String? = null,
        val font: FontRef = FontRef.BuiltIn(),
        val size: Float = 15f,
        val color: Argb = Argb.White,
        /** Bullets, numbers and checkboxes. */
        val accent: Argb = Argb.hex(0xFF9B6BFF),
        val lineSpacing: Float = 1.3f,
        /** Ticked items are crossed out and faded. */
        val strikeChecked: Boolean = true,
        override val blur: Float = 0f,
        override val frost: Float = 0f,
        override val visible: Boolean = true,
        override val locked: Boolean = false,
        override val opacity: Float = 1f,
        override val blendMode: BlendMode = BlendMode.Normal,
        override val rules: List<VisualRule> = emptyList(),
        override val tapAction: TapAction? = null,
    ) : Layer

    /** A built-in vector icon from [IconSet], fitted into the frame and painted with [fill]. */
    @Serializable @SerialName("icon")
    data class Icon(
        override val id: String,
        override val name: String = "Icon",
        override val frame: Frame,
        val icon: String = "play",
        /** How it is drawn (flat, line art, clay, 3D…); the shape stays the same. */
        val style: IconStyle = IconStyle.Flat,
        val fill: Fill = Fill.Solid(Argb.White),
        override val blur: Float = 0f,
        override val frost: Float = 0f,
        override val visible: Boolean = true,
        override val locked: Boolean = false,
        override val opacity: Float = 1f,
        override val blendMode: BlendMode = BlendMode.Normal,
        override val rules: List<VisualRule> = emptyList(),
        override val tapAction: TapAction? = null,
    ) : Layer

    @Serializable @SerialName("group")
    data class Group(
        override val id: String,
        override val name: String = "Group",
        override val frame: Frame,
        val children: List<Layer> = emptyList(),
        val layout: GroupLayout = GroupLayout.Freeform,
        /** "Fit Inside Shape": children are clipped to this shape drawn over the group's frame. */
        val mask: ShapeSpec? = null,
        /** Turns the whole group like a clock hand. Put the hand in a group the size of the dial, pointing up. */
        val spin: ClockHand? = null,
        /** Time zone for [spin] (world clocks); null is the phone's. */
        val spinZone: String? = null,
        /** Brightness, contrast and saturation for everything in the group. */
        val adjust: ColorAdjust? = null,
        /** A flip card: when what it shows changes, the top half folds down like a flip clock. */
        val flip: Boolean = false,
        override val blur: Float = 0f,
        override val frost: Float = 0f,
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

/** Pictures that come from the phone at draw time. */
@Serializable enum class LiveImage(val label: String) { AlbumArt("Album art") }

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
    blur: Float = this.blur,
    frost: Float = this.frost,
): Layer = when (this) {
    is Layer.Shape -> copy(frame = frame, name = name, visible = visible, locked = locked, opacity = opacity, blendMode = blendMode, blur = blur, frost = frost)
    is Layer.Text -> copy(frame = frame, name = name, visible = visible, locked = locked, opacity = opacity, blendMode = blendMode, blur = blur, frost = frost)
    is Layer.Image -> copy(frame = frame, name = name, visible = visible, locked = locked, opacity = opacity, blendMode = blendMode, blur = blur, frost = frost)
    is Layer.Progress -> copy(frame = frame, name = name, visible = visible, locked = locked, opacity = opacity, blendMode = blendMode, blur = blur, frost = frost)
    is Layer.Group -> copy(frame = frame, name = name, visible = visible, locked = locked, opacity = opacity, blendMode = blendMode, blur = blur, frost = frost)
    is Layer.Icon -> copy(frame = frame, name = name, visible = visible, locked = locked, opacity = opacity, blendMode = blendMode, blur = blur, frost = frost)
    is Layer.MonthGrid -> copy(frame = frame, name = name, visible = visible, locked = locked, opacity = opacity, blendMode = blendMode, blur = blur, frost = frost)
    is Layer.WordClock -> copy(frame = frame, name = name, visible = visible, locked = locked, opacity = opacity, blendMode = blendMode, blur = blur, frost = frost)
    is Layer.Notes -> copy(frame = frame, name = name, visible = visible, locked = locked, opacity = opacity, blendMode = blendMode, blur = blur, frost = frost)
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

/** The outline of an hourglass. */
@Serializable
enum class GlassShape(val label: String) { Classic("Classic"), Round("Round bulbs"), Cone("Cones"), Vase("Long stem") }

/** How an hourglass draws its sand: separate grains, a solid heap, or a glowing heap. */
@Serializable
enum class SandLook(val label: String) { Grains("Grains"), Solid("Solid"), Glow("Glowing") }

/** How a gauge's track is drawn: one piece, short dashes, or round dots. */
@Serializable
enum class ProgressPattern(val label: String) { Solid("Solid"), Dashes("Dashes"), Dots("Dots") }

@Serializable
sealed interface ProgressStyle {
    /** Fills the layer's shape from one side. With a pattern, it is a row of [count] cells instead. */
    @Serializable @SerialName("bar")
    data class Bar(
        val direction: FillDirection = FillDirection.LeftToRight,
        val pattern: ProgressPattern = ProgressPattern.Solid,
        val count: Int = 10,
        val gap: Float = 4f,
    ) : ProgressStyle

    /** An arc track around the frame's center. [sweep] = 360 is a full ring, 180 a half circle. */
    @Serializable @SerialName("ring")
    data class Ring(
        val thickness: Float = 10f,
        val startAngle: Float = -90f,
        val sweep: Float = 360f,
        val roundCaps: Boolean = true,
        /** A dot riding the end of the arc (a sun on a daylight arc), this big across. 0 = none. */
        val knob: Float = 0f,
        val knobFill: Fill? = null,
        val pattern: ProgressPattern = ProgressPattern.Solid,
        /** Pieces around the arc when [pattern] is Dashes or Dots. */
        val count: Int = 24,
        /** How far the ring ripples in and out. 0 = smooth. */
        val wave: Float = 0f,
        /** Ripples around a full circle. */
        val waves: Float = 12f,
    ) : ProgressStyle

    /** A stroked line across the middle of the frame: straight, or wavy when [wave] > 0. */
    @Serializable @SerialName("line")
    data class Line(
        val thickness: Float = 8f,
        /** How far the wave swings up and down. 0 = straight. */
        val wave: Float = 0f,
        /** Whole waves across the line. */
        val waves: Float = 4f,
        val roundCaps: Boolean = true,
        val knob: Float = 0f,
        val knobFill: Fill? = null,
        val pattern: ProgressPattern = ProgressPattern.Solid,
        val count: Int = 16,
    ) : ProgressStyle

    /**
     * An hourglass for a timer: one grain of sand per second, [TimerRun.GLASS_SEC] to a glass. The
     * layer's fill colors the sand and its track the glass. Longer timers turn it over.
     */
    @Serializable @SerialName("hourglass")
    data class Hourglass(
        /** The caps and posts around the glass. Null = glass only. */
        val stand: Fill? = null,
        val outline: Argb = Argb(0x66FFFFFF),
        /** How wide the waist is, as a share of the glass. */
        val neck: Float = 0.07f,
        val shape: GlassShape = GlassShape.Classic,
        val sand: SandLook = SandLook.Grains,
        /** The falling sand drawn as separate drops instead of a thin stream. */
        val drops: Boolean = false,
        /** Share of the height under the glass given to its reflection. 0 = none. */
        val reflect: Float = 0f,
        /** The sand stays level, and the stream falls straight down, as the phone tilts. */
        val sway: Boolean = false,
    ) : ProgressStyle
}

fun Layer.withRules(rules: List<VisualRule>): Layer = when (this) {
    is Layer.Shape -> copy(rules = rules)
    is Layer.Text -> copy(rules = rules)
    is Layer.Image -> copy(rules = rules)
    is Layer.Progress -> copy(rules = rules)
    is Layer.Group -> copy(rules = rules)
    is Layer.Icon -> copy(rules = rules)
    is Layer.MonthGrid -> copy(rules = rules)
    is Layer.WordClock -> copy(rules = rules)
    is Layer.Notes -> copy(rules = rules)
}

fun Layer.withTapAction(action: TapAction?): Layer = when (this) {
    is Layer.Shape -> copy(tapAction = action)
    is Layer.Text -> copy(tapAction = action)
    is Layer.Image -> copy(tapAction = action)
    is Layer.Progress -> copy(tapAction = action)
    is Layer.Group -> copy(tapAction = action)
    is Layer.Icon -> copy(tapAction = action)
    is Layer.MonthGrid -> copy(tapAction = action)
    is Layer.WordClock -> copy(tapAction = action)
    is Layer.Notes -> copy(tapAction = action)
}

/** Which clock hand a spinning group is. 0° points up (12 o'clock). */
@Serializable
enum class ClockHand(val label: String) {
    Hour("Hour hand"), Minute("Minute hand"), Second("Second hand");

    /** The hand's angle right now, from the live time. */
    fun angle(data: DataSnapshot, zone: String? = null): Float {
        val hours = data.resolve(DataRef.Time("HH:mm", zone)).number ?: 0.0 // 13.5 = 1:30 PM
        val minutes = (hours - kotlin.math.floor(hours)) * 60.0
        val seconds = data.resolve(DataRef.Time("s")).text.toDoubleOrNull() ?: 0.0
        return when (this) {
            Hour -> ((hours % 12.0) * 30.0).toFloat()
            Minute -> ((minutes + seconds / 60.0) * 6.0).toFloat()
            Second -> (seconds * 6.0).toFloat()
        }
    }
}

@Serializable enum class WeekStart { Sunday, Monday }

/** Month grid layout, kept pure so it can be tested without Android. */
object MonthCalendar {
    /** Day numbers in reading order, with null for the blank cells before the 1st. Always whole weeks. */
    fun cells(year: Int, month: Int, weekStart: WeekStart): List<Int?> {
        val first = java.time.LocalDate.of(year, month, 1)
        val days = first.lengthOfMonth()
        val dow = first.dayOfWeek.value % 7 // Sunday = 0
        val lead = if (weekStart == WeekStart.Sunday) dow else (dow + 6) % 7
        val total = ((lead + days + 6) / 7) * 7
        return List(total) { i -> (i - lead + 1).takeIf { it in 1..days } }
    }

    /** Weekday initials in column order. */
    fun header(weekStart: WeekStart): List<String> =
        if (weekStart == WeekStart.Sunday) listOf("S", "M", "T", "W", "T", "F", "S") else listOf("M", "T", "W", "T", "F", "S", "S")
}

/** The classic 11 × 10 English word clock: which letters light up for a time (to five minutes). */
object WordClockGrid {
    val rows = listOf(
        "ITLISASAMPM", "ACQUARTERDC", "TWENTYFIVEX", "HALFSTENFTO", "PASTERUNINE",
        "ONESIXTHREE", "FOURFIVETWO", "EIGHTELEVEN", "SEVENTWELVE", "TENSEOCLOCK",
    )

    /** (row, first column, length) of each word. */
    private val itIs = listOf(Triple(0, 0, 2), Triple(0, 3, 2))
    private val minuteWords = mapOf(
        "a" to Triple(1, 0, 1), "quarter" to Triple(1, 2, 7), "twenty" to Triple(2, 0, 6), "five" to Triple(2, 6, 4),
        "half" to Triple(3, 0, 4), "ten" to Triple(3, 5, 3), "to" to Triple(3, 9, 2), "past" to Triple(4, 0, 4),
        "oclock" to Triple(9, 5, 6),
    )
    private val hours = listOf(
        Triple(8, 5, 6), Triple(5, 0, 3), Triple(6, 8, 3), Triple(5, 6, 5), Triple(6, 0, 4), Triple(6, 4, 4),
        Triple(5, 3, 3), Triple(8, 0, 5), Triple(7, 0, 5), Triple(4, 7, 4), Triple(9, 0, 3), Triple(7, 5, 6),
    ) // index 0 = twelve, 1 = one … 11 = eleven

    /** The lit cells as row * 11 + column. */
    fun lit(hour24: Int, minute: Int): Set<Int> = words(hour24, minute).flatMap { (r, c, n) -> (c until c + n).map { r * 11 + it } }.toSet()

    /** The lit words in reading order, as (row, first column, length). */
    fun words(hour24: Int, minute: Int): List<Triple<Int, Int, Int>> {
        val m = (minute / 5) * 5
        val words = mutableListOf<Triple<Int, Int, Int>>()
        words += itIs
        val names = when (m) {
            0 -> emptyList()
            5 -> listOf("five", "past"); 10 -> listOf("ten", "past"); 15 -> listOf("a", "quarter", "past")
            20 -> listOf("twenty", "past"); 25 -> listOf("twenty", "five", "past"); 30 -> listOf("half", "past")
            35 -> listOf("twenty", "five", "to"); 40 -> listOf("twenty", "to"); 45 -> listOf("a", "quarter", "to")
            50 -> listOf("ten", "to"); else -> listOf("five", "to")
        }
        words += names.map { minuteWords.getValue(it) }
        words += hours[((if (m >= 35) hour24 + 1 else hour24) % 12)]
        if (m == 0) words += minuteWords.getValue("oclock")
        return words
    }

    /** The lit words as plain text, for checking ("IT IS TEN TO FOUR"). */
    fun phrase(hour24: Int, minute: Int): String = words(hour24, minute).joinToString(" ") { (r, c, n) -> rows[r].substring(c, c + n) }
}
