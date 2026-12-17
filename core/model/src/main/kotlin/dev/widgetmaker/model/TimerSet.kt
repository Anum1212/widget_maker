package dev.widgetmaker.model

import dev.widgetmaker.model.MixKit.C
import dev.widgetmaker.model.MixKit.L
import dev.widgetmaker.model.MixKit.P
import dev.widgetmaker.model.MixKit.R
import dev.widgetmaker.model.MixKit.W
import dev.widgetmaker.model.MixKit.c
import dev.widgetmaker.model.MixKit.ic
import dev.widgetmaker.model.MixKit.lin
import dev.widgetmaker.model.MixKit.o
import dev.widgetmaker.model.MixKit.r
import dev.widgetmaker.model.MixKit.s
import dev.widgetmaker.model.MixKit.sk
import dev.widgetmaker.model.MixKit.t
import dev.widgetmaker.model.geometry.Frame

/**
 * Timer widgets. Each one has its own [TimerRun]: it lands on the home screen at 00:00, tapping the
 * time opens the setup, and the round buttons start, pause and reset it.
 */
object TimerSet {
    const val PACK = "Timer"
    private const val clear = 0x00FFFFFFL

    private fun tm(f: TimerField) = TextSegment.Chip(DataRef.Timer(f))
    private val Left = tm(TimerField.Left)
    private val Short = tm(TimerField.Short)
    private val Min = tm(TimerField.Minutes)
    private val Sec = tm(TimerField.Seconds)
    private val TotalMin = tm(TimerField.TotalMinutes)
    private val SetTo = tm(TimerField.Set)
    private val Status = tm(TimerField.Status)
    private val Turns = tm(TimerField.Turns)

    private val setup = TapAction.Timer(TimerCommand.Setup)
    private val toggle = TapAction.Timer(TimerCommand.Toggle)
    private val reset = TapAction.Timer(TimerCommand.Reset)

    private val running = Condition.Compare(DataRef.Timer(TimerField.Running), CompareOp.Equals, Operand.Bool(true))
    private fun showWhen(cond: Condition, on: Boolean) = listOf(VisualRule(newId(), cond, listOf(Effect.SetVisible(on))))

    /** The time, which opens the setup when tapped. */
    private fun time(x: Float, y: Float, w: Float, h: Float, size: Float, vararg segs: TextSegment, wt: Int = 500, col: Long = W, font: String = "inter", al: Alignment9 = C, sp: Float = 0f) =
        t(x, y, w, h, size, *segs, wt = wt, col = col, font = font, al = al, sp = sp, name = "Time left").copy(tapAction = setup)

    private fun button(name: String, icon: String, action: TapAction, x: Float, y: Float, size: Float, bg: Long, fg: Long, ring: Long? = null): Layer.Group {
        val b = Elements.iconButton(name, icon, action, size, c(bg), c(fg)).copy(frame = Frame(x, y, size, size))
        if (ring == null) return b
        val back = (b.children[0] as Layer.Shape).copy(stroke = sk(1.2f, ring))
        return b.copy(children = listOf(back) + b.children.drop(1))
    }

    /** Play while stopped, pause while running. */
    private fun playPause(x: Float, y: Float, size: Float, bg: Long, fg: Long, ring: Long? = null): Layer.Group {
        val b = button("Start / pause", "play", toggle, x, y, size, bg, fg, ring)
        val play = (b.children[1] as Layer.Icon).copy(rules = showWhen(running, false))
        val pause = play.copy(id = newId(), name = "Pause icon", icon = "pause", visible = false, rules = showWhen(running, true))
        return b.copy(children = listOf(b.children[0], play, pause))
    }

    /** A pill reading "Pause" while running and "Start" otherwise. */
    private fun pill(x: Float, y: Float, w: Float, h: Float, bg: Fill, fg: Long, size: Float, font: String = "inter", wt: Int = 500, ring: Long? = null, cs: TextCase = TextCase.AsTyped, icon: Boolean = false): Layer.Group {
        val back = r(0f, 0f, w, h, bg, h / 2f, st = ring?.let { sk(1.5f, it) }, name = "Button")
        val textW = if (icon) w - h else w
        fun label(word: String, on: Boolean) = t(0f, 0f, textW, h, size, P(word), wt = wt, col = fg, font = font, cs = cs, al = if (icon) R else C, name = word)
            .copy(visible = !on, rules = showWhen(running, on))
        val parts = mutableListOf<Layer>(back, label("Pause", true), label("Start", false))
        if (icon) {
            val d = h * 0.42f
            val iconFor = { key: String, on: Boolean -> ic(key, textW + h * 0.2f, (h - d) / 2f, d, d, fg).copy(visible = !on, rules = showWhen(running, on)) }
            parts += iconFor("pause", true)
            parts += iconFor("play", false)
        }
        return Layer.Group(id = newId(), name = "Start / pause", frame = Frame(x, y, w, h), children = parts, tapAction = toggle)
    }

    /** A ring that empties as the time runs out. */
    private fun ring(x: Float, y: Float, size: Float, thick: Float, fill: Fill, track: Long, knob: Float = 0f, knobFill: Long = W, pattern: ProgressPattern = ProgressPattern.Solid, count: Int = 24) = Layer.Progress(
        id = newId(), name = "Time ring", frame = Frame(x, y, size, size), source = DataRef.Timer(TimerField.LeftPercent),
        style = ProgressStyle.Ring(thickness = thick, knob = knob, knobFill = s(knobFill), pattern = pattern, count = count), fill = fill, track = s(track),
        tapAction = setup,
    )

    private fun hourglass(x: Float, y: Float, w: Float, h: Float, sand: Fill, glass: Long, outline: Long, stand: Fill? = null) = Layer.Progress(
        id = newId(), name = "Hourglass", frame = Frame(x, y, w, h), source = DataRef.Timer(TimerField.Progress),
        style = ProgressStyle.Hourglass(stand = stand, outline = c(outline)), fill = sand, track = s(glass), tapAction = toggle,
    )

    /** [depth] lifts layers, by name, off the card so they shift against it as the phone tilts (in the app). */
    private class Design(val key: String, val title: String, val cols: Int, val rows: Int, val depth: Map<String, Float>? = null, val build: () -> List<Layer>) {
        // The gallery shows a timer part-way through, half a glass gone; "Add to home screen" and "Edit" start it at 00:00 (see [fresh]).
        fun template() = Template(
            "tm_$key", title, PACK, cols, rows,
            {
                val p = MixKit.project(title, cols, rows, build()).copy(timer = TimerRun(1500, pausedLeftMs = 1_044_000L))
                if (depth == null) p else p.copy(depth = Depth(layers = p.layers.mapNotNull { l -> depth[l.name]?.let { l.id to it } }.toMap()))
            },
            pack = PACK, topics = setOf(Topic.Clock),
        )
    }

    /** White card, four red arcs that go out one by one, a dashed inner circle and a red setup button. */
    private val breathe = Design("breathe", "Breathe ring", 3, 3) {
        listOf(
            r(6f, 6f, 228f, 228f, s(0xFFF7F7F9), 26f, sh = true, name = "Card"),
            t(22f, 18f, 150f, 20f, 14f, P("Focus Timer"), wt = 600, col = 0xFF1E1E24, al = L, name = "Title"),
            o(56f, 48f, 128f, 128f, null, st = sk(9f, 0xFFECECEF), name = "Track"),
            ring(52f, 44f, 136f, 8f, s(0xFFF0443A), clear, pattern = ProgressPattern.Dashes, count = 4),
            Layer.Progress(
                id = newId(), name = "Dashed circle", frame = Frame(74f, 66f, 92f, 92f), source = DataRef.Timer(TimerField.LeftPercent),
                style = ProgressStyle.Ring(thickness = 1.2f, pattern = ProgressPattern.Dashes, count = 36), fill = s(0xFFCFCFD6), track = s(0xFFCFCFD6),
            ),
            time(70f, 92f, 100f, 34f, 30f, Left, wt = 500, col = 0xFF1E1E24),
            t(70f, 126f, 100f, 14f, 9.5f, P("BREATHE"), wt = 600, col = 0xFFA3A3AE, sp = 0.18f, name = "Mood"),
            playPause(20f, 186f, 34f, W, 0xFF1E1E24),
            button("Start over", "replay", reset, 62f, 186f, 34f, W, 0xFF1E1E24),
            button("Set the time", "stopwatch", setup, 180f, 176f, 46f, 0xFFF0443A, W),
        )
    }

    /** Frosted glass over the wallpaper, a teal ring with a dot on its end, "15m 24s". */
    private val mist = Design("mist", "Mountain glass", 3, 3) {
        listOf(
            r(8f, 8f, 224f, 224f, s(0x45403A30), 26f, st = sk(1f, 0x40FFFFFF), name = "Glass").copy(frost = 16f),
            ring(46f, 22f, 148f, 9f, s(0xFF2ED3C6), 0x40FFFFFF, knob = 11f),
            t(70f, 66f, 100f, 14f, 9.5f, P("FOCUS"), wt = 500, col = 0xD9FFFFFF, sp = 0.14f, name = "Label"),
            time(56f, 82f, 128f, 32f, 26f, Short, wt = 600),
            Layer.Progress(
                id = newId(), name = "Dots", frame = Frame(100f, 122f, 40f, 6f), source = DataRef.Timer(TimerField.LeftPercent),
                style = ProgressStyle.Bar(pattern = ProgressPattern.Dashes, count = 4, gap = 3f), fill = s(W), track = s(0x55FFFFFF),
            ),
            button("Start over", "replay", reset, 30f, 186f, 32f, clear, 0xE6FFFFFF),
            playPause(100f, 180f, 40f, clear, W),
            button("Set the time", "settings", setup, 178f, 186f, 32f, clear, 0xE6FFFFFF),
        )
    }

    /** Black, a red-to-amber ring with a glowing end, an eye, and a grey pause pill. */
    private val ember = Design("ember", "Ember", 3, 3) {
        listOf(
            r(6f, 6f, 228f, 228f, s(0xFF050506), 36f, sh = true, name = "Card"),
            o(26f, 16f, 188f, 188f, null, st = sk(1f, 0xFF1C1C1E), name = "Halo"),
            ring(36f, 26f, 168f, 12f, lin(0xFFFF3B1F, 0xFFFFB347, 90f), 0xFF2A2A2C, knob = 12f, knobFill = 0xFFFFD98A).copy(glow = 6f),
            ic("eye", 108f, 60f, 24f, 24f, W),
            time(52f, 86f, 136f, 48f, 44f, Left, wt = 700),
            Layer.Progress(
                id = newId(), name = "Quarters", frame = Frame(98f, 140f, 44f, 6f), source = DataRef.Timer(TimerField.LeftPercent),
                style = ProgressStyle.Bar(pattern = ProgressPattern.Dashes, count = 4, gap = 5f), fill = s(0xFFFF3B1F), track = s(0xFF3A3A3C),
            ),
            t(80f, 152f, 80f, 14f, 9.5f, P("FOCUS"), wt = 500, col = 0xFF9A9AA0, sp = 0.14f, name = "Label"),
            pill(80f, 192f, 80f, 30f, s(0xFF3A3A3C), W, 11f, cs = TextCase.Upper),
            button("Start over", "replay", reset, 16f, 194f, 30f, clear, W, ring = 0xFF3A3A3C),
            button("Set the time", "settings", setup, 194f, 194f, 30f, clear, W, ring = 0xFF3A3A3C),
        )
    }

    /** Dark slate, a hairline circle, condensed digits with MIN and SEC, an outlined teal pill. */
    private val slate = Design("slate", "Slate digits", 3, 3) {
        listOf(
            r(6f, 6f, 228f, 228f, lin(0xFF2C2D31, 0xFF1E1F22, 160f), 24f, st = sk(1f, 0xFF3A3B40), sh = true, name = "Card"),
            button("Set the time", "stopwatch", setup, 18f, 16f, 26f, clear, W, ring = 0xFF4A4B50),
            t(50f, 16f, 100f, 26f, 15f, P("TIMER"), wt = 500, col = W, font = "oswald", al = L, sp = 0.04f, name = "Title"),
            o(50f, 46f, 140f, 140f, null, st = sk(1f, 0x40FFFFFF), name = "Circle"),
            t(52f, 106f, 28f, 14f, 9f, P("MIN"), col = 0x99FFFFFF, font = "oswald", name = "Min label"),
            time(78f, 90f, 84f, 48f, 40f, Min, P(":"), Sec, wt = 400, font = "oswald"),
            t(160f, 106f, 28f, 14f, 9f, P("SEC"), col = 0x99FFFFFF, font = "oswald", name = "Sec label"),
            pill(80f, 194f, 80f, 30f, s(clear), 0xFF4FE3D8, 13f, font = "oswald", ring = 0xFF4FE3D8, cs = TextCase.Upper),
        )
    }

    /** Wide glass: the seconds and minutes huge on the left, the set time and the keys on the right. */
    private val split = Design("split", "Split digits", 4, 2) {
        listOf(
            r(4f, 4f, 312f, 152f, lin(0x99402A40, 0x99283060, 20f), 26f, st = sk(1f, 0x26FFFFFF), name = "Glass").copy(frost = 14f),
            time(18f, 8f, 90f, 70f, 64f, Sec, wt = 300, al = R),
            t(110f, 42f, 60f, 30f, 22f, P("sec"), wt = 400, col = 0x80FFFFFF, al = L, name = "sec"),
            time(18f, 76f, 90f, 70f, 64f, TotalMin, wt = 300, al = R),
            t(110f, 110f, 60f, 30f, 22f, P("min"), wt = 400, col = 0x80FFFFFF, al = L, name = "min"),
            r(184f, 14f, 120f, 64f, s(0x1FFFFFFF), 16f, name = "Set box").copy(tapAction = setup),
            t(196f, 20f, 100f, 18f, 12f, P("Set to"), col = 0xD9FFFFFF, al = L, name = "Set label"),
            t(196f, 42f, 100f, 28f, 20f, SetTo, wt = 500, al = L, name = "Set time").copy(tapAction = setup),
            r(184f, 86f, 120f, 58f, s(0x1FFFFFFF), 16f, name = "Keys box"),
            button("Start over", "replay", reset, 194f, 99f, 32f, clear, W),
            playPause(228f, 95f, 40f, clear, W),
            button("Set the time", "settings", setup, 268f, 99f, 32f, clear, W),
        )
    }

    /** Black square with a blue ring fading to cyan, a book, and two blue keys. */
    private val study = Design("study", "Study", 3, 3) {
        listOf(
            r(6f, 6f, 228f, 228f, s(0xFF000000), 34f, sh = true, name = "Card"),
            button("Set the time", "bell", setup, 18f, 16f, 30f, clear, W, ring = 0xFF333336),
            button("Settings", "settings", setup, 192f, 16f, 30f, clear, W, ring = 0xFF333336),
            ring(46f, 30f, 148f, 10f, lin(0xFF1F6BFF, 0xFF5EE7F0, 90f), 0xFF3A3A3D),
            ic("book", 110f, 62f, 20f, 20f, W),
            time(60f, 86f, 120f, 40f, 34f, Left, wt = 400, font = "poppins"),
            t(80f, 128f, 80f, 18f, 12f, P("Study"), col = W, font = "poppins", name = "Label"),
            button("Start over", "replay", reset, 82f, 190f, 34f, 0xFF1F6BFF, W),
            playPause(124f, 190f, 34f, 0xFF1F6BFF, W),
        )
    }

    /** Rose glass: "Remaining time", the digits, a thin bar and a wide Start/Pause pill. */
    private val rose = Design("rose", "Rose remaining", 2, 2) {
        listOf(
            r(4f, 4f, 152f, 152f, lin(0xFF3A1A2E, 0xFFC94B86, 35f), 26f, sh = true, name = "Card"),
            t(18f, 16f, 124f, 16f, 11f, P("Remaining time"), wt = 500, col = 0xE6FFFFFF, al = L, name = "Label"),
            time(16f, 34f, 128f, 44f, 38f, Left, wt = 400, al = L, sp = 0.02f),
            Layer.Progress(
                id = newId(), name = "Time bar", frame = Frame(18f, 88f, 124f, 6f), source = DataRef.Timer(TimerField.Progress),
                style = ProgressStyle.Line(thickness = 6f), fill = s(W), track = s(0x55FFFFFF), tapAction = setup,
            ),
            pill(18f, 108f, 124f, 34f, s(0x40FFFFFF), W, 13f, icon = true),
        )
    }

    /** An hourglass of gold sand in dark glass; the time and turns left below it. */
    private val sand = Design("sand", "Hourglass", 2, 3) {
        listOf(
            r(6f, 6f, 148f, 228f, lin(0xFF1D1C24, 0xFF121218, 180f), 28f, sh = true, name = "Card"),
            hourglass(36f, 16f, 88f, 164f, lin(0xFFF5CF7A, 0xFFD89A3E, 90f), 0x14FFFFFF, 0x80FFFFFF),
            time(10f, 184f, 140f, 26f, 22f, Left, wt = 600),
            t(10f, 210f, 140f, 14f, 9.5f, Status, P("  "), Turns, col = 0x99FFFFFF, name = "Status"),
        )
    }

    /** A wooden hourglass on cream paper, with a small reset key. */
    private val wood = Design("wood", "Wooden hourglass", 2, 3) {
        listOf(
            r(6f, 6f, 148f, 228f, s(0xFFF4ECDF), 28f, sh = true, name = "Card"),
            hourglass(34f, 14f, 92f, 170f, s(0xFFD9A45A), 0x2E9CC3D0, 0x997A8B99, stand = lin(0xFF9A6534, 0xFF5E3A1A, 90f)),
            time(10f, 188f, 104f, 26f, 21f, Left, wt = 500, col = 0xFF4A3426, al = R),
            button("Start over", "replay", reset, 120f, 190f, 24f, 0xFFE6D9C4, 0xFF4A3426),
            t(10f, 214f, 104f, 12f, 8.5f, Turns, col = 0xFF8C7563, al = R, name = "Turns"),
        )
    }

    /** Wide: the hourglass at the left, the time big beside it, three keys underneath. */
    private val dune = Design("dune", "Dune timer", 4, 2) {
        listOf(
            r(4f, 4f, 312f, 152f, lin(0xFF263043, 0xFF141A26, 120f), 26f, sh = true, name = "Card"),
            hourglass(22f, 12f, 70f, 136f, lin(0xFFF7D9A0, 0xFFE0A85C, 90f), 0x1AFFFFFF, 0x66FFFFFF),
            time(108f, 22f, 196f, 52f, 46f, Left, wt = 300, al = L),
            t(110f, 76f, 196f, 16f, 11f, Status, P("  "), Turns, col = 0x99FFFFFF, al = L, name = "Status"),
            button("Start over", "replay", reset, 110f, 106f, 34f, 0x1FFFFFFF, W),
            playPause(152f, 102f, 42f, 0xFFF0B866, 0xFF1A1F2B),
            button("Set the time", "stopwatch", setup, 202f, 106f, 34f, 0x1FFFFFFF, W),
        )
    }

    private fun glass(
        x: Float, y: Float, w: Float, h: Float, sand: Fill, glass: Long, outline: Long,
        shape: GlassShape, look: SandLook, neck: Float, drops: Boolean = false, reflect: Float = 0f, sway: Boolean = false,
    ) = Layer.Progress(
        id = newId(), name = "Hourglass", frame = Frame(x, y, w, h), source = DataRef.Timer(TimerField.Progress),
        style = ProgressStyle.Hourglass(outline = c(outline), neck = neck, shape = shape, sand = look, drops = drops, reflect = reflect, sway = sway),
        fill = sand, track = s(glass), tapAction = setup,
    )

    /** A soft round light, brightest in its middle. */
    private fun bokeh(x: Float, y: Float, d: Float, col: Long) = o(x, y, d, d, Fill.Radial(
        listOf(ColorStop(0f, c(col)), ColorStop(0.35f, c((col and 0x00FFFFFF) or 0x66000000)), ColorStop(1f, c(col and 0x00FFFFFF))), 0.5f, 0.5f, 0.5f,
    ), name = "Light")

    private fun star(x: Float, y: Float, d: Float, a: Long = 0xCC) = o(x, y, d, d, s((a shl 24) or 0xFFFFFF), name = "Star")

    /** Two round bulbs of pale glass, peach sand, drops falling between them. */
    private val peach = Design("peach", "Peach drops", 2, 3) {
        listOf(
            r(6f, 6f, 148f, 228f, s(W), 28f, sh = true, name = "Card").copy(tapAction = setup),
            glass(30f, 16f, 100f, 180f, Glasses.sands[1].second, 0xFFE4ECEE, clear, GlassShape.Round, SandLook.Solid, 0.05f, drops = true),
            time(10f, 200f, 140f, 24f, 19f, Left, wt = 500, col = 0xFF7A8690),
        )
    }

    /** A tall glass on a long stem glowing gold at night, mirrored on the dark floor below. */
    private val golden = Design("glow", "Golden glow", 2, 4) {
        listOf(
            r(6f, 6f, 148f, 308f, s(0xFF09080C), 28f, sh = true, name = "Floor").copy(tapAction = setup),
            r(6f, 6f, 148f, 198f, lin(0xFF263750, 0xFF151D2C, 90f), corners = CornerRadii(28f, 28f, 0f, 0f), name = "Sky"),
            bokeh(54f, 14f, 52f, 0xFFFFC8E4),
            bokeh(96f, 70f, 30f, 0x66FF9FC8),
            glass(36f, 36f, 88f, 232f, Glasses.sands[0].second, 0x12FFFFFF, 0x59FFFFFF, GlassShape.Vase, SandLook.Glow, 0.06f, reflect = 0.3f),
            bokeh(62f, 266f, 36f, 0x99FF9FC8),
            time(10f, 282f, 140f, 24f, 19f, Left, wt = 300, col = 0xFFF3D9A0),
        )
    }

    /** Two glass cones under the stars, violet sand glowing, its reflection on the water. */
    private val cosmos = Design("cosmos", "Cosmos", 2, 4) {
        listOf(
            r(6f, 6f, 148f, 308f, lin(0xFF111840, 0xFF05061A, 90f), 28f, sh = true, name = "Card").copy(tapAction = setup),
            star(24f, 30f, 2f), star(130f, 22f, 1.5f), star(112f, 58f, 2f, 0x99), star(20f, 96f, 1.5f, 0x99),
            star(140f, 120f, 2f), star(70f, 18f, 1.5f, 0x88), star(36f, 150f, 1.5f), star(124f, 170f, 1.5f, 0x88),
            bokeh(14f, 44f, 34f, 0xCCFFB48A),
            bokeh(118f, 206f, 30f, 0xAAFFB48A),
            glass(38f, 30f, 84f, 250f, Glasses.sands[3].second, 0x1AFFFFFF, 0x73FFFFFF, GlassShape.Cone, SandLook.Glow, 0.03f, reflect = 0.22f),
            time(10f, 282f, 140f, 24f, 19f, Left, wt = 300, col = 0xFFDCD2FF),
        )
    }

    /** Walnut caps, brass rods, blue sand. The sand stays level as the phone tilts. */
    private val walnut = Design("walnut", "Walnut and brass", 2, 4, depth = mapOf("Rod" to 8f, "Knob" to 9f, "Cap" to 4f)) {
        val wood = lin(0xFF7A4A2A, 0xFF3A2212, 90f)
        val brass = lin(0xFFF5DC8C, 0xFFB08530, 0f)
        val knob = Fill.Radial(listOf(ColorStop(0f, c(0xFFFFF1B8)), ColorStop(0.5f, c(0xFFE0B550)), ColorStop(1f, c(0xFF9A7020))), 0.35f, 0.3f, 0.7f)
        listOf(
            r(6f, 6f, 148f, 308f, s(0xFF141416), 28f, st = sk(1f, 0xFF2A2A2E), sh = true, name = "Card").copy(tapAction = setup),
            time(12f, 14f, 106f, 40f, 32f, Left, wt = 200, al = R),
            // "left" only while there is time left.
            t(120f, 32f, 32f, 14f, 10f, P("left"), col = 0x99FFFFFF, al = L, name = "left")
                .copy(visible = false, rules = showWhen(Condition.Compare(DataRef.Timer(TimerField.Left), CompareOp.NotEquals, Operand.Text("00:00")), true)),
            glass(36f, 80f, 88f, 212f, Glasses.sands[2].second, 0x14FFFFFF, 0x8CFFFFFF, GlassShape.Classic, SandLook.Solid, 0.035f, sway = true),
            r(26f, 64f, 5f, 236f, brass, 2.5f, name = "Rod"),
            r(129f, 64f, 5f, 236f, brass, 2.5f, name = "Rod"),
            r(14f, 68f, 132f, 13f, wood, 6.5f, sh = true, name = "Cap"),
            r(14f, 290f, 132f, 13f, wood, 6.5f, sh = true, name = "Cap"),
            o(23.5f, 59f, 10f, 10f, knob, name = "Knob"), o(126.5f, 59f, 10f, 10f, knob, name = "Knob"),
            o(23.5f, 300f, 10f, 10f, knob, name = "Knob"), o(126.5f, 300f, 10f, 10f, knob, name = "Knob"),
        )
    }

    private val designs = listOf(breathe, mist, ember, slate, split, study, rose, sand, wood, dune, peach, golden, cosmos, walnut)
    val templates: List<Template> = designs.map { it.template() }

    /** The template's design ready to place or edit: its timer at 00:00, not the gallery's sample. */
    fun fresh(project: WidgetProject): WidgetProject = if (project.timer != null) project.copy(timer = TimerRun()) else project
}
