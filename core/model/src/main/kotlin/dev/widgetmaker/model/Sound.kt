package dev.widgetmaker.model

import dev.widgetmaker.model.MixKit.L
import dev.widgetmaker.model.MixKit.P
import dev.widgetmaker.model.MixKit.R
import dev.widgetmaker.model.MixKit.ic
import dev.widgetmaker.model.MixKit.r
import dev.widgetmaker.model.MixKit.s
import dev.widgetmaker.model.MixKit.t
import dev.widgetmaker.model.geometry.Frame

/** A level the phone has: media volume, ring volume or brightness, with its icon and what a tap does. */
enum class SoundLevel(val label: String, val short: String, val field: DeviceField, val icon: String, val down: TapAction?, val up: TapAction?, val open: TapAction) {
    Media("Media volume", "Media", DeviceField.MediaVolume, "volume_up", TapAction.Media(MediaCommand.VolumeDown), TapAction.Media(MediaCommand.VolumeUp), TapAction.OpenSystem(SystemTarget.Volume)),
    Ring("Ring volume", "Ring", DeviceField.RingVolume, "bell", TapAction.Media(MediaCommand.RingDown), TapAction.Media(MediaCommand.RingUp), TapAction.OpenSystem(SystemTarget.Volume)),
    Bright("Brightness", "Bright", DeviceField.Brightness, "brightness", null, null, TapAction.OpenSystem(SystemTarget.Display));

    val ref get() = DataRef.Device(field)
    val chip get() = TextSegment.Chip(ref)
}

/** Pieces shared by the Sound designs and the Sound elements, so a design can be rebuilt by hand. */
object SoundKit {
    val mode = DataRef.Device(DeviceField.RingerMode)
    val modeChip = TextSegment.Chip(mode)
    val modes = listOf("Sound" to "bell", "Vibrate" to "vibrate", "Silent" to "mute")

    /** Hides a layer unless the sound mode is [name]. */
    fun onlyIn(name: String) = VisualRule(newId(), Condition.Not(Condition.Compare(mode, CompareOp.Equals, Operand.Text(name))), listOf(Effect.SetVisible(false)))

    /** A bell, vibrate or mute icon that follows the sound mode. Tapping it moves to the next mode. */
    fun modeIcon(frame: Frame, color: Long, name: String = "Sound mode icon") = Layer.Group(
        id = newId(), name = name, frame = frame, tapAction = TapAction.Media(MediaCommand.SoundMode),
        children = modes.map { (m, key) ->
            Layer.Icon(id = newId(), name = "$m icon", frame = Frame(0f, 0f, frame.width, frame.height), icon = key, fill = s(color), rules = listOf(onlyIn(m)))
        },
    )

    fun level(l: SoundLevel, frame: Frame, style: ProgressStyle, fill: Fill, track: Fill?, shape: ShapeSpec = ShapeSpec.Pill, name: String = "${l.label} level") = Layer.Progress(
        id = newId(), name = name, frame = frame, source = l.ref, style = style, shape = shape, fill = fill, track = track, tapAction = l.open,
    )

    fun button(name: String, icon: String, action: TapAction?, frame: Frame, bg: Long, fg: Long) =
        Elements.iconButton(name, icon, action, frame.width, Argb.hex(bg), Argb.hex(fg)).copy(frame = frame)

    /** The elements for the editor's Sound group: each level as a bar, upright bar, ring and half ring, plus the sound mode. */
    fun elements(): List<Element> = buildList {
        val white = 0xFFFFFFFFL
        val track = s(0x33FFFFFF)
        SoundLevel.entries.forEach { l ->
            val c = SoundSet.accent(l)
            add(Element("${l.name.lowercase()}_pct", "${l.short} %", ElementCategory.Sound) { t(0f, 0f, 80f, 32f, 24f, l.chip, wt = 700, name = "${l.label} %") })
            add(Element("${l.name.lowercase()}_bar", "${l.short} bar", ElementCategory.Sound) { level(l, Frame(0f, 0f, 200f, 12f), ProgressStyle.Bar(), s(c), track) })
            add(Element("${l.name.lowercase()}_vbar", "${l.short} tall", ElementCategory.Sound) {
                level(l, Frame(0f, 0f, 48f, 120f), ProgressStyle.Bar(FillDirection.BottomToTop), s(c), track, ShapeSpec.Rectangle(CornerRadii.all(16f)))
            })
            add(Element("${l.name.lowercase()}_ring", "${l.short} ring", ElementCategory.Sound) {
                Layer.Group(
                    id = newId(), name = "${l.label} ring", frame = Frame(0f, 0f, 72f, 72f), tapAction = l.open,
                    children = listOf(
                        level(l, Frame(0f, 0f, 72f, 72f), ProgressStyle.Ring(thickness = 7f), s(c), track),
                        Layer.Icon(id = newId(), name = "${l.label} icon", frame = Frame(22f, 22f, 28f, 28f), icon = l.icon, fill = s(white)),
                    ),
                )
            })
            add(Element("${l.name.lowercase()}_half", "${l.short} half", ElementCategory.Sound) {
                Layer.Group(
                    id = newId(), name = "${l.label} half ring", frame = Frame(0f, 0f, 96f, 60f), tapAction = l.open,
                    children = listOf(
                        level(l, Frame(0f, 0f, 96f, 96f), ProgressStyle.Ring(thickness = 8f, startAngle = 180f, sweep = 180f), s(c), track),
                        Layer.Icon(id = newId(), name = "${l.label} icon", frame = Frame(36f, 26f, 24f, 24f), icon = l.icon, fill = s(white)),
                    ),
                )
            })
            if (l.down != null && l.up != null) {
                add(Element("${l.name.lowercase()}_down", "${l.short} −", ElementCategory.Sound) { Elements.iconButton("${l.label} down", "minus", l.down, 44f) })
                add(Element("${l.name.lowercase()}_up", "${l.short} +", ElementCategory.Sound) { Elements.iconButton("${l.label} up", "plus", l.up, 44f) })
            }
        }
        add(Element("sound_mode_icon", "Mode icon", ElementCategory.Sound) { modeIcon(Frame(0f, 0f, 48f, 48f), white) })
        add(Element("sound_mode_text", "Mode text", ElementCategory.Sound) { t(0f, 0f, 120f, 28f, 20f, modeChip, wt = 600, name = "Sound mode") })
    }
}

/**
 * The Sound set: media volume, ring volume and brightness as a bar, an upright bar, a ring and a
 * half ring, plus sound / vibrate / silent widgets. Volume bars have − and + buttons; the mode
 * widgets step through the modes when tapped. Every piece is in the editor's Sound group.
 */
internal object SoundSet {
    private const val CARD = 0xFF17181DL
    private const val WHITE = 0xFFFFFFFFL
    private const val DIM = 0x99FFFFFFL
    private const val TRACK = 0x24FFFFFFL
    private const val FONT = "plusjakartasans"

    fun accent(l: SoundLevel) = when (l) {
        SoundLevel.Media -> 0xFF8B7CFFL
        SoundLevel.Ring -> 0xFFFF8A3DL
        SoundLevel.Bright -> 0xFFFFD43BL
    }

    private fun so(key: String, title: String, cols: Int, rows: Int, build: () -> List<Layer>) =
        MixKit.Design(key, title, cols, rows, setOf(Topic.Battery), pack = "Sound", build = build)

    private fun card(w: Float, h: Float) = r(0f, 0f, w, h, s(CARD), 28f, name = "Card")

    private fun bar(l: SoundLevel) = so("${l.name.lowercase()}_bar", "${l.label} bar", 4, 1) {
        val c = accent(l)
        val buttons = l.down != null
        listOf(
            card(320f, 80f),
            ic(l.icon, 20f, 14f, 20f, 20f, c),
            t(48f, 11f, 160f, 26f, 15f, P(l.label), wt = 600, font = FONT, al = L, name = "Label"),
            t(200f, 10f, 100f, 28f, 18f, l.chip, wt = 700, font = FONT, al = R, name = "Percent"),
        ) + if (buttons) listOf(
            SoundKit.button("${l.label} down", "minus", l.down, Frame(16f, 42f, 28f, 28f), 0xFF2A2C34, WHITE),
            SoundKit.level(l, Frame(54f, 50f, 212f, 12f), ProgressStyle.Bar(), s(c), s(TRACK)),
            SoundKit.button("${l.label} up", "plus", l.up, Frame(276f, 42f, 28f, 28f), 0xFF2A2C34, WHITE),
        ) else listOf(SoundKit.level(l, Frame(20f, 50f, 280f, 12f), ProgressStyle.Bar(), s(c), s(TRACK)))
    }

    private fun upright(l: SoundLevel) = so("${l.name.lowercase()}_upright", "${l.label} upright bar", 2, 2) {
        val c = accent(l)
        listOf(
            card(160f, 160f),
            SoundKit.level(l, Frame(18f, 16f, 56f, 128f), ProgressStyle.Bar(FillDirection.BottomToTop), s(c), s(TRACK), ShapeSpec.Rectangle(CornerRadii.all(20f))),
            ic(l.icon, 34f, 110f, 24f, 24f, 0xFF17181D),
            t(84f, 50f, 66f, 40f, 30f, l.chip, wt = 700, font = FONT, al = L, name = "Percent"),
            t(84f, 90f, 66f, 18f, 12f, P(l.label), wt = 500, col = DIM, font = FONT, al = L, name = "Label"),
        )
    }

    private fun circle(l: SoundLevel) = so("${l.name.lowercase()}_circle", "${l.label} circle", 2, 2) {
        val c = accent(l)
        listOf(
            card(160f, 160f),
            SoundKit.level(l, Frame(24f, 14f, 112f, 112f), ProgressStyle.Ring(thickness = 10f), s(c), s(TRACK)),
            ic(l.icon, 70f, 40f, 20f, 20f, c),
            t(40f, 60f, 80f, 30f, 24f, l.chip, wt = 700, font = FONT, name = "Percent"),
            t(20f, 130f, 120f, 18f, 12f, P(l.label), wt = 500, col = DIM, font = FONT, name = "Label"),
        )
    }

    private fun half(l: SoundLevel) = so("${l.name.lowercase()}_half", "${l.label} half circle", 2, 2) {
        val c = accent(l)
        listOf(
            card(160f, 160f),
            SoundKit.level(l, Frame(16f, 22f, 128f, 128f), ProgressStyle.Ring(thickness = 12f, startAngle = 180f, sweep = 180f), s(c), s(TRACK)),
            t(36f, 56f, 88f, 30f, 26f, l.chip, wt = 700, font = FONT, name = "Percent"),
            ic(l.icon, 71f, 100f, 18f, 18f, c),
            t(20f, 122f, 120f, 18f, 12f, P(l.label), wt = 500, col = DIM, font = FONT, name = "Label"),
        )
    }

    private val modeDesigns = listOf(
        so("mode_pill", "Sound mode pill", 2, 1) {
            listOf(
                r(0f, 0f, 160f, 80f, s(CARD), 40f, name = "Card").copy(tapAction = TapAction.Media(MediaCommand.SoundMode)),
                SoundKit.modeIcon(Frame(20f, 24f, 32f, 32f), WHITE),
                t(60f, 24f, 88f, 32f, 18f, SoundKit.modeChip, wt = 700, font = FONT, al = L, name = "Sound mode"),
            )
        },
        so("mode_big", "Sound mode", 2, 2) {
            listOf(
                card(160f, 160f).copy(tapAction = TapAction.Media(MediaCommand.SoundMode)),
                SoundKit.modeIcon(Frame(50f, 30f, 60f, 60f), WHITE),
                t(20f, 100f, 120f, 26f, 18f, SoundKit.modeChip, wt = 700, font = FONT, name = "Sound mode"),
                t(20f, 126f, 120f, 16f, 11f, P("Tap to change"), wt = 500, col = DIM, font = FONT),
            )
        },
        so("mode_row", "Sound, vibrate, silent", 4, 1) {
            // Three spots; the one that matches the phone lights up. Tapping moves to the next mode.
            listOf(r(0f, 0f, 320f, 80f, s(CARD), 40f, name = "Card").copy(tapAction = TapAction.Media(MediaCommand.SoundMode))) +
                SoundKit.modes.flatMapIndexed { i, (m, key) ->
                    val x = 8f + i * 102f
                    listOf(
                        r(x, 8f, 100f, 64f, s(0xFFFFFFFF), 32f, name = "$m highlight").copy(rules = listOf(SoundKit.onlyIn(m))),
                        ic(key, x + 16f, 28f, 22f, 22f, WHITE).copy(name = "$m icon", rules = listOf(VisualRule(newId(), Condition.Compare(SoundKit.mode, CompareOp.Equals, Operand.Text(m)), listOf(Effect.SetFill(s(CARD)))))),
                        t(x + 42f, 26f, 54f, 26f, 13f, P(m), wt = 600, col = WHITE, font = FONT, al = L, name = "$m label").copy(rules = listOf(VisualRule(newId(), Condition.Compare(SoundKit.mode, CompareOp.Equals, Operand.Text(m)), listOf(Effect.SetFill(s(CARD)))))),
                    )
                }
        },
        so("mixer", "Volume and brightness", 4, 2) {
            listOf(card(320f, 160f), t(20f, 12f, 160f, 24f, 15f, P("Sound & screen"), wt = 700, font = FONT, al = L)) +
                SoundLevel.entries.flatMapIndexed { i, l ->
                    val x = 20f + i * 62f
                    listOf(
                        SoundKit.level(l, Frame(x, 44f, 48f, 100f), ProgressStyle.Bar(FillDirection.BottomToTop), s(accent(l)), s(TRACK), ShapeSpec.Rectangle(CornerRadii.all(16f))),
                        ic(l.icon, x + 13f, 114f, 22f, 22f, CARD),
                    )
                } + listOf(
                    r(214f, 44f, 86f, 100f, s(0xFF22242B), 20f, name = "Mode tile").copy(tapAction = TapAction.Media(MediaCommand.SoundMode)),
                    SoundKit.modeIcon(Frame(239f, 62f, 36f, 36f), WHITE),
                    t(214f, 106f, 86f, 22f, 13f, SoundKit.modeChip, wt = 600, font = FONT, name = "Sound mode"),
                )
        },
    )

    val designs = SoundLevel.entries.map(::bar) + SoundLevel.entries.map(::upright) + SoundLevel.entries.map(::circle) +
        SoundLevel.entries.map(::half) + modeDesigns
}
