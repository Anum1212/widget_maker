package dev.widgetmaker.model

import dev.widgetmaker.model.MixKit.Bat
import dev.widgetmaker.model.MixKit.Battery
import dev.widgetmaker.model.MixKit.C
import dev.widgetmaker.model.MixKit.Clock
import dev.widgetmaker.model.MixKit.D
import dev.widgetmaker.model.MixKit.Date
import dev.widgetmaker.model.MixKit.L
import dev.widgetmaker.model.MixKit.NL
import dev.widgetmaker.model.MixKit.P
import dev.widgetmaker.model.MixKit.T
import dev.widgetmaker.model.MixKit.Weather
import dev.widgetmaker.model.MixKit.c
import dev.widgetmaker.model.MixKit.clear
import dev.widgetmaker.model.MixKit.ic
import dev.widgetmaker.model.MixKit.lin
import dev.widgetmaker.model.MixKit.o
import dev.widgetmaker.model.MixKit.project
import dev.widgetmaker.model.MixKit.r
import dev.widgetmaker.model.MixKit.s
import dev.widgetmaker.model.MixKit.sk
import dev.widgetmaker.model.MixKit.sky
import dev.widgetmaker.model.MixKit.t
import dev.widgetmaker.model.TextCase.Upper
import dev.widgetmaker.model.geometry.Frame

/**
 * The Digital set: red, white and near-black clocks in dot-matrix, pixel, stencil and condensed
 * digits; dark note cards; and frosted-glass calendar, music, forecast and battery cards.
 */
internal object Digital {
    private const val RED = 0xFFE31E2B
    private const val WHITE = 0xFFF2F2F5
    private const val TILE = 0xFF1C1C1F
    private const val DIM = 0xFF8E8E96
    private const val CARD = 0xFF24252D

    private fun dg(key: String, title: String, cols: Int, rows: Int, vararg topics: Topic, build: () -> List<Layer>) =
        MixKit.Design(key, title, cols, rows, topics.toSet(), pack = when { key.startsWith("glass_") -> "Glass"; Topic.Notes in topics -> "Notes"; else -> "Digital" }, keyPrefix = "di", build = build)

    /** A fill that changes color at [at] (0–1) along [angle]: 0° left to right, 90° top to bottom. */
    private fun hard(a: Long, b: Long, at: Float, angle: Float) = Fill.Linear(
        listOf(ColorStop(0f, c(a)), ColorStop(at, c(a)), ColorStop(at, c(b)), ColorStop(1f, c(b))), angle,
    )

    private fun tile(x: Float, y: Float, w: Float, h: Float, rd: Float = 28f, col: Long = TILE) = r(x, y, w, h, s(col), rd, name = "Tile")
    private fun pill(x: Float, y: Float, w: Float, h: Float, col: Long = TILE) = Layer.Shape(
        id = newId(), name = "Pill", frame = Frame(x, y, w, h), shape = ShapeSpec.Pill, fill = s(col),
    )

    /** Things drawn inside a rounded card and cut to its edge. */
    private fun clipped(x: Float, y: Float, w: Float, h: Float, rd: Float, vararg kids: Layer, mask: ShapeSpec = ShapeSpec.Rectangle(CornerRadii.all(rd))) =
        Layer.Group(id = newId(), name = "Card", frame = Frame(x, y, w, h), mask = mask, children = kids.toList())

    /** A folded paper corner: a red square turned 45°, cut by the card. */
    private fun corner(cardW: Float, cardH: Float, size: Float, topLeft: Boolean) = if (topLeft) {
        r(-size * 0.7f, -size * 0.7f, size * 1.4f, size * 1.4f, s(RED), rot = 45f, name = "Folded corner")
    } else {
        r(cardW - size * 0.7f, cardH - size * 0.7f, size * 1.4f, size * 1.4f, s(RED), rot = 45f, name = "Folded corner")
    }

    private fun note(x: Float, y: Float, w: Float, h: Float, doc: NoteDoc, size: Float, font: String, ink: Long = WHITE, accent: Long = RED) =
        Layer.Notes(id = newId(), frame = Frame(x, y, w, h), doc = doc, color = c(ink), accent = c(accent), size = size, font = FontRef.BuiltIn(font))

    // ---- Frosted glass ------------------------------------------------------------------------

    private const val INK = 0xFF2E2E3A
    private val rim = Fill.Linear(listOf(ColorStop(0f, c(0xFFB07CFF)), ColorStop(0.5f, c(0xFFE9E6FF)), ColorStop(1f, c(0xFF7FA8FF))), 30f)

    /** Milky see-through glass with a violet-to-blue rim, softening the wallpaper behind it. */
    private fun glass(w: Float, h: Float, rd: Float = 26f) = Layer.Shape(
        id = newId(), name = "Glass", frame = Frame(4f, 4f, w - 8f, h - 8f), shape = ShapeSpec.Rectangle(CornerRadii.all(rd)),
        fill = Fill.Linear(listOf(ColorStop(0f, c(0xD9F7F7FB)), ColorStop(1f, c(0xB3E9EAF2))), 120f),
        stroke = Stroke(2.5f, rim, StrokeAlign.Inside), frost = 14f,
        shadows = listOf(Shadow(c(0x337A6CFF), 0f, 4f, 12f)),
    )

    val designs = listOf(
        // ---- Clocks -----------------------------------------------------------------------------
        dg("stacked", "Stacked clock", 2, 2, Clock, Date) {
            listOf(
                tile(10f, 10f, 140f, 140f),
                t(10f, 20f, 140f, 50f, 46f, T("hh"), wt = 700, font = "outfit"),
                t(10f, 62f, 140f, 54f, 50f, T("mm"), wt = 700, font = "outfit"),
                t(10f, 112f, 140f, 26f, 19f, D("EEEE"), wt = 600, font = "outfit", col = RED),
            )
        },
        dg("tower", "Tower clock", 2, 2, Clock, Date) {
            listOf(
                pill(52f, 4f, 56f, 152f),
                t(52f, 24f, 56f, 36f, 30f, T("hh"), wt = 700, font = "outfit"),
                t(52f, 62f, 56f, 36f, 30f, T("mm"), wt = 700, font = "outfit"),
                t(52f, 100f, 56f, 36f, 30f, D("dd"), wt = 700, font = "outfit", col = RED),
            )
        },
        dg("dotted_pill", "Time and day pill", 2, 2, Clock, Date) {
            listOf(
                pill(8f, 56f, 144f, 48f),
                t(8f, 56f, 144f, 48f, 24f, T("hh.mm"), P("."), D("dd"), wt = 700, font = "outfit"),
            )
        },
        dg("compact", "Compact clock", 2, 2, Clock) {
            listOf(
                pill(8f, 54f, 144f, 52f),
                t(8f, 54f, 144f, 52f, 32f, T("hh:mm"), wt = 700, font = "outfit"),
            )
        },
        dg("block_red", "Red and white blocks", 4, 2, Clock) {
            listOf(
                t(20f, 20f, 140f, 120f, 96f, T("HH"), font = "pressstart2p", col = RED, al = MixKit.R),
                t(160f, 20f, 140f, 120f, 96f, T("mm"), font = "pressstart2p", col = WHITE, al = L),
            )
        },
        dg("thin_tall", "Thin tall digits", 2, 2, Clock) {
            listOf(
                tile(10f, 10f, 140f, 140f),
                t(14f, 14f, 66f, 132f, 120f, T("HH"), wt = 300, font = "bigshouldersdisplay", col = RED, al = MixKit.R, sp = -0.04f),
                t(80f, 14f, 66f, 132f, 120f, T("mm"), wt = 300, font = "bigshouldersdisplay", col = WHITE, al = L, sp = -0.04f),
            )
        },
        dg("bold_tall", "Bold tall digits", 2, 2, Clock) {
            listOf(
                tile(10f, 10f, 140f, 140f),
                t(14f, 18f, 66f, 124f, 112f, T("HH"), wt = 900, font = "bigshouldersdisplay", col = RED, al = MixKit.R, sp = -0.02f),
                t(80f, 18f, 66f, 124f, 112f, T("mm"), wt = 900, font = "bigshouldersdisplay", col = WHITE, al = L, sp = -0.02f),
                o(77.5f, 74f, 5f, 5f, s(TILE)),
            )
        },
        dg("maze", "Maze digits", 4, 2, Clock) {
            listOf(
                t(20f, 40f, 140f, 80f, 64f, T("HH"), font = "monoton", col = RED, al = MixKit.R),
                t(160f, 40f, 140f, 80f, 64f, T("mm"), font = "monoton", col = WHITE, al = L),
            )
        },
        dg("maze_tile", "Maze tile", 2, 2, Clock) {
            listOf(
                tile(10f, 10f, 140f, 140f, col = WHITE),
                t(18f, 18f, 124f, 62f, 54f, T("HH"), font = "monoton", col = RED),
                t(18f, 80f, 124f, 62f, 54f, T("mm"), font = "monoton", col = TILE),
            )
        },
        dg("condensed", "Condensed red and white", 4, 2, Clock) {
            listOf(
                t(60f, 14f, 100f, 132f, 128f, T("HH"), font = "anton", col = RED, al = MixKit.R, sp = -0.03f),
                t(160f, 14f, 100f, 132f, 128f, T("mm"), font = "anton", col = WHITE, al = L, sp = -0.03f),
            )
        },
        dg("quote", "Quote clock", 4, 2, Clock, Date) {
            listOf(
                tile(10f, 10f, 300f, 140f),
                t(10f, 22f, 300f, 22f, 15f, D("EEE, d MMMM"), wt = 600, font = "outfit", col = DIM),
                t(10f, 44f, 300f, 50f, 44f, T("HH:mm"), wt = 700, font = "outfit"),
                t(24f, 98f, 272f, 40f, 13f, P("Happiness is not something readymade.\nIt comes from your actions."), font = "outfit", col = RED, cs = Upper, lines = 2, lh = 1.15f),
            )
        },
        dg("tiles_half", "Half-red tiles", 4, 2, Clock) {
            (0 until 4).map { i ->
                val p = if (i < 2) "HH" else "mm"
                t(16f + i * 72f, 36f, 72f, 88f, 80f, T("digit:$p:${i % 2}"), font = "rubikmonoone", fill = hard(WHITE, RED, 0.62f, 0f))
            }
        },
        dg("dots_red_base", "Dots with a red base", 4, 2, Clock) {
            listOf(
                t(10f, 24f, 300f, 112f, 108f, T("HHmm"), wt = 900, font = "doto", fill = hard(WHITE, RED, 0.64f, 90f), sp = 0.02f),
            )
        },
        dg("slashed", "Slashed digits", 4, 2, Clock) {
            // One box per digit, so each slash stays on its digit whatever the time.
            (0 until 4).flatMap { i ->
                val x = 20f + i * 70f
                val digit = t(x, 24f, 70f, 112f, 104f, T("digit:${if (i < 2) "HH" else "mm"}:${i % 2}"), wt = 600, font = "spacegrotesk", col = WHITE)
                if (i % 2 == 0) listOf(digit, r(x + 28f, 44f, 13f, 72f, s(RED), rot = 38f, name = "Slash")) else listOf(digit)
            }
        },
        dg("dots_wave", "Dots on red waves", 2, 2, Clock) {
            listOf(
                clipped(
                    10f, 10f, 140f, 140f, 28f,
                    r(0f, 0f, 140f, 140f, s(TILE)),
                    Layer.Shape(id = newId(), name = "Wave", frame = Frame(-40f, 40f, 220f, 140f), shape = ShapeSpec.Blob(3, 5, 0.18f), fill = lin(0xFF5A1015, 0xFF7A1A20, 90f)),
                    Layer.Shape(id = newId(), name = "Wave", frame = Frame(-30f, 76f, 220f, 120f), shape = ShapeSpec.Blob(5, 5, 0.2f), fill = lin(0xFFB0161F, RED, 90f)),
                ),
                t(10f, 26f, 140f, 54f, 50f, T("HH"), wt = 800, font = "doto"),
                t(10f, 80f, 140f, 54f, 50f, T("mm"), wt = 800, font = "doto"),
            )
        },
        dg("dots_cookie", "Dots on a scalloped badge", 2, 2, Clock) {
            listOf(
                clipped(
                    6f, 6f, 148f, 148f, 0f,
                    Layer.Shape(id = newId(), name = "Badge", frame = Frame(0f, 0f, 148f, 148f), shape = ShapeSpec.Cookie(9, 0.07f), fill = s(TILE)),
                    Layer.Shape(id = newId(), name = "Blob", frame = Frame(18f, 70f, 120f, 70f), shape = ShapeSpec.Blob(2, 6, 0.15f), fill = lin(RED, 0xFF3A0A0E, 0f)),
                    mask = ShapeSpec.Cookie(9, 0.07f),
                ),
                t(10f, 28f, 140f, 52f, 48f, T("HH"), wt = 800, font = "doto"),
                t(10f, 78f, 140f, 52f, 48f, T("mm"), wt = 800, font = "doto"),
            )
        },
        dg("varsity", "Varsity digits", 4, 2, Clock) {
            listOf(t(10f, 20f, 300f, 120f, 110f, T("HHmm"), font = "blackopsone", col = WHITE, sp = -0.02f))
        },
        dg("pixel_stack", "Stacked pixels", 2, 2, Clock) {
            listOf(
                t(10f, 6f, 140f, 76f, 76f, T("HH"), font = "pressstart2p"),
                t(10f, 80f, 140f, 76f, 76f, T("mm"), font = "pressstart2p"),
            )
        },
        dg("dots_square", "Dot-matrix square", 2, 2, Clock) {
            listOf(
                tile(14f, 14f, 132f, 132f),
                t(14f, 30f, 132f, 50f, 46f, T("HH"), wt = 700, font = "doto"),
                t(14f, 80f, 132f, 50f, 46f, T("mm"), wt = 700, font = "doto"),
            )
        },
        dg("dots_today", "Today in dots", 2, 2, Clock) {
            listOf(
                tile(14f, 14f, 132f, 132f),
                t(28f, 26f, 104f, 22f, 17f, P("TODAY"), wt = 700, font = "doto", al = L),
                t(24f, 94f, 116f, 40f, 34f, T("HH:mm"), wt = 700, font = "doto", al = L),
            )
        },
        dg("dots_pill", "Dot-matrix pill", 2, 2, Clock) {
            listOf(
                pill(8f, 52f, 144f, 56f),
                t(8f, 52f, 144f, 56f, 34f, T("HH:mm"), wt = 700, font = "doto"),
            )
        },
        dg("dots_tall_pill", "Dot-matrix tall pill", 2, 2, Clock) {
            listOf(
                pill(44f, 6f, 72f, 148f),
                t(44f, 34f, 72f, 46f, 40f, T("HH"), wt = 700, font = "doto"),
                t(44f, 80f, 72f, 46f, 40f, T("mm"), wt = 700, font = "doto"),
            )
        },
        dg("dots_date", "Dotted time and date", 2, 2, Clock, Date) {
            listOf(
                t(10f, 50f, 140f, 16f, 10f, D("EEE, d MMMM"), wt = 500, font = "outfit"),
                t(6f, 66f, 148f, 44f, 42f, T("HH:mm"), wt = 800, font = "doto"),
            )
        },
        dg("serif_date", "Serif time and date", 4, 2, Clock, Date) {
            listOf(
                t(10f, 18f, 300f, 26f, 20f, D("EEE, d MMMM"), wt = 500, font = "outfit"),
                t(10f, 40f, 300f, 104f, 100f, T("HH:mm"), font = "dmserifdisplay"),
            )
        },
        dg("big_dots", "Big dots", 4, 2, Clock) {
            listOf(t(10f, 16f, 300f, 128f, 124f, T("Hmm"), wt = 900, font = "doto", sp = 0.04f))
        },
        dg("pixel_3d", "Raised pixels", 4, 2, Clock, Date) {
            listOf(
                t(10f, 16f, 300f, 26f, 20f, D("EEE, d MMMM"), wt = 500, font = "outfit"),
                t(16f, 50f, 300f, 92f, 84f, T("HHmm"), font = "pressstart2p", col = WHITE, name = "Raised edge"),
                t(10f, 44f, 300f, 92f, 84f, T("HHmm"), font = "pressstart2p", col = 0xFF2A2B33, stroke = sk(3f, WHITE)),
            )
        },
        dg("date_bar", "Pixel time and date", 4, 2, Clock, Date) {
            listOf(
                t(10f, 16f, 300f, 26f, 20f, D("EEE, d MMMM"), wt = 500, font = "outfit"),
                t(10f, 44f, 300f, 96f, 88f, T("HH:mm"), font = "pressstart2p"),
            )
        },
        dg("pixel_outline", "Outlined pixels", 4, 2, Clock) {
            listOf(
                t(16f, 30f, 300f, 108f, 96f, T("HH:mm"), font = "pressstart2p", col = WHITE, name = "Raised edge"),
                t(10f, 24f, 300f, 108f, 96f, T("HH:mm"), font = "pressstart2p", col = 0xFF2A2B33, stroke = sk(3f, WHITE)),
            )
        },
        dg("pixel_blocks", "Pixel blocks", 4, 2, Clock) {
            listOf(t(10f, 20f, 300f, 120f, 108f, T("HHmm"), font = "pressstart2p", sp = -0.04f))
        },

        // ---- Notes ------------------------------------------------------------------------------
        dg("note_corner", "Folded note", 2, 2, Topic.Notes) {
            listOf(
                clipped(10f, 10f, 140f, 140f, 28f, r(0f, 0f, 140f, 140f, s(TILE)), corner(140f, 140f, 30f, topLeft = true)),
                note(26f, 46f, 112f, 90f, NoteDoc("Tap to write"), 24f, "caveat"),
            )
        },
        dg("todo_compact", "To-do card", 2, 2, Topic.Notes) {
            listOf(
                tile(10f, 10f, 140f, 140f),
                t(24f, 20f, 112f, 30f, 24f, P("TODO"), font = "dmserifdisplay", al = L),
                note(20f, 52f, 124f, 90f, NoteDoc.of(LineKind.Bullet, "Meditate with a panda", "Set 5 alarms", "Blink 100 times today", "Solve a mystery"), 11f, "inter"),
            )
        },
        dg("notes_list", "Note with a plus", 4, 2, Topic.Notes) {
            listOf(
                tile(10f, 10f, 300f, 140f),
                pill(30f, 26f, 40f, 9f, RED),
                ic("plus", 268f, 18f, 26f, 26f, 0xFFB8B8C0).copy(tapAction = TapAction.OpenNote),
                note(28f, 48f, 264f, 92f, NoteDoc.of(LineKind.Check, "Groceries after work", "Call the plumber", "Book the dentist"), 14f, "inter"),
            )
        },
        dg("note_wide", "Wide folded note", 4, 2, Topic.Notes) {
            listOf(
                clipped(10f, 10f, 300f, 140f, 28f, r(0f, 0f, 300f, 140f, s(TILE)), corner(300f, 140f, 30f, topLeft = false)),
                note(34f, 46f, 240f, 90f, NoteDoc("Tap to write note…"), 34f, "caveat"),
            )
        },

        // ---- Frosted glass ----------------------------------------------------------------------
        dg("glass_calendar", "Glass calendar", 2, 2, Topic.Calendar, Date) {
            listOf(
                glass(160f, 160f),
                t(12f, 12f, 18f, 24f, 18f, P("‹"), wt = 600, col = INK),
                t(30f, 14f, 100f, 22f, 15f, D("MMMM"), wt = 700, font = "doto", col = INK, cs = Upper),
                t(130f, 12f, 18f, 24f, 18f, P("›"), wt = 600, col = INK),
                Layer.MonthGrid(
                    id = newId(), frame = Frame(14f, 38f, 132f, 110f), font = FontRef.BuiltIn("doto"), weight = 800,
                    textFill = s(INK), headerFill = s(0xFF6E6E80), todayFill = lin(0xFFB07CFF, 0xFF7FA8FF, 45f), todayTextFill = s(0xFFFFFFFF),
                ),
            )
        },
        dg("glass_music", "Glass music player", 4, 2, Topic.Music) {
            val btn = c(0xFF545470)
            fun media(f: MediaField) = TextSegment.Chip(DataRef.NowPlaying(f))
            listOf(
                glass(320f, 160f),
                Elements.albumArt(88f).copy(frame = Frame(20f, 20f, 88f, 88f), cornerRadii = CornerRadii.all(14f)),
                t(124f, 20f, 176f, 14f, 10f, media(MediaField.App), wt = 600, col = 0xFF8A8AA0, al = L),
                t(124f, 34f, 176f, 20f, 14f, media(MediaField.Title), wt = 700, col = INK, al = L),
                t(124f, 54f, 176f, 16f, 11f, media(MediaField.LyricOrArtist), wt = 500, col = 0xFF6E6E80, al = L),
                Elements.upNext(176f, 14f, 10f, c(0xFF8A8AA0)).copy(frame = Frame(124f, 70f, 176f, 14f)),
                Elements.iconButton("Previous", "previous", TapAction.Media(MediaCommand.Previous), 26f, c(0x00FFFFFF), btn).copy(frame = Frame(124f, 91f, 26f, 26f)),
                Elements.iconButton("Back 10 seconds", "back10", TapAction.Media(MediaCommand.Back10), 26f, c(0x00FFFFFF), btn).copy(frame = Frame(157f, 91f, 26f, 26f)),
                Elements.playPauseButton(36f, c(0xFF8C7BFF), c(0xFFFFFFFF)).copy(frame = Frame(188f, 86f, 36f, 36f)),
                Elements.iconButton("Forward 10 seconds", "forward10", TapAction.Media(MediaCommand.Forward10), 26f, c(0x00FFFFFF), btn).copy(frame = Frame(229f, 91f, 26f, 26f)),
                Elements.iconButton("Next", "next", TapAction.Media(MediaCommand.Next), 26f, c(0x00FFFFFF), btn).copy(frame = Frame(262f, 91f, 26f, 26f)),
                Elements.songTimeline(280f, 18f, c(INK), c(0xFF6E6E80), lin(0xFFB07CFF, 0xFF7FA8FF), s(0x33545470), 10f).copy(frame = Frame(20f, 128f, 280f, 18f)),
            )
        },
        dg("glass_forecast", "Glass forecast", 4, 2, Weather) {
            listOf(glass(320f, 160f)) + (0 until 4).flatMap { i ->
                val x = 16f + i * 72f
                listOf(
                    t(x, 18f, 72f, 22f, 16f, D(if (i == 0) "EEE" else "next:$i:EEE"), wt = 800, font = "doto", col = INK, cs = Upper),
                    sky(x + 16f, 46f, 40f, 40f, tint = null, day = i),
                    t(
                        x, 96f, 72f, 30f, 22f,
                        TextSegment.Chip(DataRef.Weather(if (i == 0) WeatherField.Temperature else WeatherField.High, day = i)),
                        wt = 800, font = "doto", col = INK,
                    ),
                )
            }
        },
        dg("glass_battery", "Glass battery ring", 2, 2, Battery) {
            listOf(
                glass(160f, 160f),
                Layer.Progress(
                    id = newId(), name = "Battery ring", frame = Frame(26f, 26f, 108f, 108f), source = DataRef.Battery(),
                    style = ProgressStyle.Ring(thickness = 9f), fill = Fill.Sweep(listOf(ColorStop(0f, c(0xFF7FA8FF)), ColorStop(1f, c(0xFFB07CFF)))), track = s(0x22545470),
                ),
                ic("bolt", 70f, 50f, 20f, 20f, INK),
                t(30f, 72f, 100f, 34f, 26f, Bat, wt = 800, font = "doto", col = INK),
            )
        },
    )
}
