package dev.widgetmaker.model

import dev.widgetmaker.model.MixKit.Bat
import dev.widgetmaker.model.MixKit.Battery
import dev.widgetmaker.model.MixKit.City
import dev.widgetmaker.model.MixKit.Clock
import dev.widgetmaker.model.MixKit.D
import dev.widgetmaker.model.MixKit.Date
import dev.widgetmaker.model.MixKit.L
import dev.widgetmaker.model.MixKit.T
import dev.widgetmaker.model.MixKit.Tmp
import dev.widgetmaker.model.MixKit.Weather
import dev.widgetmaker.model.MixKit.c
import dev.widgetmaker.model.MixKit.hands
import dev.widgetmaker.model.MixKit.ic
import dev.widgetmaker.model.MixKit.lin
import dev.widgetmaker.model.MixKit.o
import dev.widgetmaker.model.MixKit.r
import dev.widgetmaker.model.MixKit.s
import dev.widgetmaker.model.MixKit.sk
import dev.widgetmaker.model.MixKit.sky
import dev.widgetmaker.model.MixKit.t
import dev.widgetmaker.model.TextCase.Upper
import dev.widgetmaker.model.geometry.Frame

/**
 * The Neon set: glowing mint and green clocks, lime tiles on near-black olive, and an electric
 * blue set of reminders, a wavy clock, battery rings and a weather pill.
 */
internal object Neon {
    private const val MINT = 0xFF74E8B8
    private const val LIME = 0xFFD7F70F
    private const val OLIVE = 0xFF16180A
    private const val BLUE = 0xFF3D8BFF
    private const val NAVY = 0xFF07102A
    private const val WHITE = 0xFFF5F7FF

    private fun ne(key: String, title: String, cols: Int, rows: Int, vararg topics: Topic, build: () -> List<Layer>) =
        MixKit.Design(key, title, cols, rows, topics.toSet(), pack = "Neon", build = build)

    private fun glow(col: Long, blur: Float = 12f) = listOf(Shadow(c((col and 0x00FFFFFF) or 0x99000000), 0f, 0f, blur))

    private fun lit(l: Layer.Text, col: Long, blur: Float = 12f) = l.copy(style = l.style.copy(shadows = glow(col, blur)))

    private fun shape(x: Float, y: Float, w: Float, h: Float, spec: ShapeSpec, fill: Fill, st: Stroke? = null, sh: List<Shadow> = emptyList(), name: String = "Tile") =
        Layer.Shape(id = newId(), name = name, frame = Frame(x, y, w, h), shape = spec, fill = fill, stroke = st, shadows = sh)

    private fun pill(x: Float, y: Float, w: Float, h: Float, fill: Fill, st: Stroke? = null) = shape(x, y, w, h, ShapeSpec.Pill, fill, st, name = "Pill")
    private fun tile(x: Float, y: Float, w: Float, h: Float, rd: Float, fill: Fill, st: Stroke? = null) =
        shape(x, y, w, h, ShapeSpec.Rectangle(CornerRadii.all(rd)), fill, st)

    /** Small tiles for the date and day beside a tall, thin clock. */
    private fun tiles(accent: Long, base: Long, ink: Long): List<Layer> {
        val edge = sk(1.5f, (accent and 0x00FFFFFF) or 0x33000000)
        return listOf(
            tile(6f, 6f, 58f, 66f, 20f, s(base), edge),
            t(6f, 6f, 58f, 66f, 30f, D("d"), wt = 500, font = "bigshouldersdisplay", col = accent),
            shape(6f, 80f, 58f, 74f, ShapeSpec.Squircle(), lin(accent, (accent and 0x00FFFFFF) or 0x99000000, 90f), sk(2f, accent), glow(accent, 14f), name = "Day"),
            t(6f, 80f, 58f, 74f, 20f, D("EEE"), wt = 800, font = "outfit", col = ink, cs = Upper),
            tile(72f, 6f, 82f, 148f, 24f, s(base), edge),
            t(72f, 10f, 82f, 70f, 76f, T("HH"), wt = 100, font = "bigshouldersdisplay", col = accent, sp = -0.04f),
            t(72f, 80f, 82f, 70f, 76f, T("mm"), wt = 100, font = "bigshouldersdisplay", col = accent, sp = -0.04f),
        )
    }

    val designs = listOf(
        // ---- Green ------------------------------------------------------------------------------
        ne("mint_dots", "Mint dot clock", 2, 2, Clock, Date) {
            listOf(
                t(10f, 8f, 140f, 20f, 14f, D("EEE, d MMM"), wt = 700, font = "outfit", col = WHITE),
                lit(t(6f, 28f, 148f, 64f, 66f, T("HH"), wt = 900, font = "doto", col = MINT), MINT),
                lit(t(6f, 88f, 148f, 64f, 66f, T("mm"), wt = 900, font = "doto", col = MINT), MINT),
            )
        },
        ne("green_glow", "Green glow clock", 2, 2, Clock, Date) {
            listOf(
                t(10f, 34f, 140f, 20f, 14f, D("EEE d MMM"), wt = 600, font = "outfit", col = 0xFF9BFFD0),
                lit(t(6f, 54f, 148f, 70f, 60f, T("HHmm"), wt = 800, font = "outfit", fill = lin(0xFFB4FFDC, 0xFF1FCB86, 90f), sp = -0.02f), 0xFF2BFFA0, 16f),
            )
        },

        // ---- Lime -------------------------------------------------------------------------------
        ne("lime_bento", "Lime bento", 4, 2, Clock, Date, Battery) {
            val base = lin(0xFF20230D, OLIVE, 90f)
            val edge = sk(1.5f, 0xFF30340F)
            listOf(
                pill(6f, 6f, 152f, 70f, base, edge),
            ) + listOf(0f to 0f, 1f to 0f, 2f to 0f, 3f to -1f, 3f to 1f, 4f to 0f).map { (i, j) ->
                o(36f + i * 18f, 33f + j * 16f, 16f, 16f, s(LIME), name = "Dot")
            } + listOf(
                shape(166f, 6f, 66f, 70f, ShapeSpec.Squircle(), lin(LIME, 0xFF4A560A, 90f), sk(2.5f, LIME), glow(LIME, 16f), name = "Date"),
                t(166f, 6f, 66f, 70f, 28f, D("dd"), wt = 600, font = "outfit", col = OLIVE),
                pill(240f, 6f, 74f, 70f, base, edge),
                t(240f, 6f, 74f, 70f, 22f, D("EEE"), wt = 800, font = "outfit", col = LIME, cs = Upper),
                pill(6f, 84f, 196f, 70f, base, edge),
                t(6f, 84f, 196f, 70f, 38f, T("HH:mm"), wt = 700, font = "outfit", col = LIME),
                tile(210f, 84f, 104f, 70f, 26f, base, edge),
                t(210f, 84f, 104f, 70f, 24f, Bat, wt = 700, font = "outfit", col = WHITE),
            )
        },
        ne("lime_stripes", "Lime striped digits", 4, 2, Clock, Date) {
            listOf(
                pill(10f, 8f, 78f, 28f, s(LIME)),
                t(10f, 8f, 78f, 28f, 14f, D("EEE d"), wt = 800, font = "outfit", col = OLIVE, cs = Upper),
                lit(t(6f, 38f, 308f, 118f, 96f, T("HHmm"), font = "monoton", col = LIME), LIME, 8f),
            )
        },
        ne("lime_tiles", "Lime tall clock tiles", 2, 2, Clock, Date) { tiles(LIME, 0xFF14160A, OLIVE) },

        // ---- Blue -------------------------------------------------------------------------------
        ne("blue_tiles", "Blue tall clock tiles", 2, 2, Clock, Date) { tiles(BLUE, 0xFF0A1636, NAVY) },
        ne("reminders", "Blue reminders", 4, 2, Topic.Notes) {
            listOf(
                tile(6f, 6f, 308f, 148f, 28f, lin(0xFF0C1736, NAVY, 90f), sk(1f, 0x223D8BFF)),
                lit(t(24f, 16f, 200f, 28f, 22f, MixKit.P("Reminders."), wt = 700, font = "outfit", col = BLUE, al = L), BLUE, 10f),
                Layer.Notes(
                    id = newId(), frame = Frame(24f, 48f, 272f, 98f),
                    doc = NoteDoc.of(LineKind.Check, "Water the plants", "Call mum back", "Return the library book", "Plan the weekend"),
                    color = c(WHITE), accent = c(BLUE), size = 13f, font = FontRef.BuiltIn("outfit"),
                ),
            )
        },
        ne("wavy_clock", "Wavy blue clock", 2, 2, Clock) {
            listOf(
                shape(14f, 14f, 132f, 132f, ShapeSpec.Cookie(bumps = 9, depth = 0.06f), lin(0xFF0C1A44, 0xFF2F7BEF, 90f), sk(4f, BLUE), glow(BLUE, 14f), name = "Face"),
            ) + hands(132f, 14f, 14f, hour = WHITE, minute = 0xFF9CC4FF, center = WHITE)
        },
        ne("blue_ring", "Blue battery ring", 2, 2, Battery) {
            listOf(
                o(14f, 14f, 132f, 132f, s(NAVY), name = "Base"),
                Layer.Progress(
                    id = newId(), frame = Frame(20f, 20f, 120f, 120f), style = ProgressStyle.Ring(thickness = 11f),
                    track = s(0xFF162650), fill = s(BLUE),
                ),
                t(30f, 50f, 100f, 60f, 34f, Bat, wt = 300, font = "outfit", col = WHITE),
            )
        },
        ne("bolt_gauge", "Blue battery gauge", 2, 2, Battery) {
            listOf(
                tile(6f, 6f, 148f, 148f, 34f, lin(0xFF1E5BD8, 0xFF0D2E86, 120f)),
                o(24f, 24f, 112f, 112f, s(0xFF0A1532), sk(5f, 0xFF143A9E), name = "Gauge"),
                Layer.Progress(
                    id = newId(), frame = Frame(38f, 38f, 84f, 84f),
                    style = ProgressStyle.Ring(thickness = 10f, startAngle = 120f, sweep = 120f),
                    track = s(0x33FFFFFF), fill = s(BLUE),
                ),
                ic("bolt", 64f, 50f, 32f, 32f, WHITE),
                t(50f, 84f, 60f, 26f, 20f, Bat, wt = 700, font = "outfit", col = WHITE),
            )
        },
        ne("weather_pill", "Blue weather pill", 4, 1, Weather) {
            listOf(
                pill(6f, 6f, 308f, 68f, lin(0xFF0C1A44, NAVY, 90f), sk(1.5f, 0x553D8BFF)),
                o(22f, 13f, 54f, 54f, s(0xFF10245C), name = "Sun disc"),
                sky(30f, 21f, 38f, 38f, tint = BLUE),
                t(92f, 12f, 120f, 36f, 32f, Tmp, wt = 700, font = "outfit", col = BLUE, al = L),
                ic("location", 92f, 48f, 14f, 14f, WHITE),
                t(108f, 46f, 190f, 18f, 13f, City, wt = 600, font = "outfit", col = BLUE, al = L),
            )
        },
    )
}
