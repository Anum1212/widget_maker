package dev.widgetmaker.model

import dev.widgetmaker.model.geometry.Frame
import java.time.LocalDate

/** A sea creature with its own picture (see [SeaArt]) and facts. */
enum class SeaCreature(val label: String) {
    Octopus("Octopus"), Whale("Whale"), Turtle("Sea turtle"), Penguin("Penguin"), Crab("Crab"), Jellyfish("Jellyfish");

    val icon: String get() = "art_" + name.lowercase()
}

data class FunFact(val creature: SeaCreature, val text: String)

/** One fact a day, a different creature each day. The widget's arrow moves on to the next one. */
object FunFacts {
    private val byCreature = mapOf(
        SeaCreature.Octopus to listOf(
            "Octopuses have three hearts and blue blood.",
            "Most of an octopus's brain cells are in its arms.",
            "Octopuses taste what they touch with their suckers.",
            "If its beak fits through a gap, so does the octopus.",
            "Octopuses change color in less than a second.",
        ),
        SeaCreature.Whale to listOf(
            "Blue whales are the largest animals alive today.",
            "Sperm whales nap upright, like floating logs.",
            "Bowhead whales can live for over 200 years.",
            "Male humpback whales can sing for hours.",
            "A blue whale's tongue can weigh as much as an elephant.",
        ),
        SeaCreature.Turtle to listOf(
            "Sea turtles steer by Earth's magnetic field.",
            "Warmer sand hatches more female sea turtles.",
            "Sea turtles can't hide inside their shells.",
            "Leatherback turtles can dive over 1,000 meters.",
            "Sea turtles cry to get rid of extra salt.",
        ),
        SeaCreature.Penguin to listOf(
            "Emperor penguin dads keep the egg on their feet.",
            "Gentoo penguins are the fastest penguin swimmers.",
            "Penguins can drink seawater and sneeze out the salt.",
            "Emperor penguins can dive over 500 meters.",
            "Penguin parents know their chick by its call.",
        ),
        SeaCreature.Crab to listOf(
            "Crabs can taste with their feet.",
            "A crab that loses a claw can grow a new one.",
            "Most crabs have ten legs, counting their claws.",
            "Japanese spider crabs can span over 3 meters.",
            "Hermit crabs swap shells as they grow.",
        ),
        SeaCreature.Jellyfish to listOf(
            "Jellyfish have no brain, heart or bones.",
            "Jellyfish are about 95% water.",
            "Jellyfish were here long before the dinosaurs.",
            "One kind of jellyfish can turn young again.",
            "A big group of jellyfish is called a bloom.",
        ),
    )

    /** The first fact of every creature, then the second of each, and so on. */
    val all: List<FunFact> = (0 until 5).flatMap { i -> SeaCreature.entries.map { FunFact(it, byCreature.getValue(it)[i]) } }

    /** The fact for [day], after the arrow was tapped [skipped] times. */
    fun on(day: LocalDate, skipped: Int = 0): FunFact = all[Math.floorMod(day.toEpochDay() + skipped, all.size.toLong()).toInt()]
}

/** The sea creatures and a small fish, drawn on the 64×64 grid. */
internal object SeaArt {
    private fun p(h: Long, vararg g: Geo) = ArtPart(if (g.size == 1) g[0] else Geo.Union(g.toList()), Argb.hex(h))
    private fun svg(d: String) = Geo.Svg(d)
    private fun dot(x: Float, y: Float, r: Float) = Geo.Circle(x, y, r)
    private fun curve(d: String, w: Float) = Geo.Curve(d, w)

    private const val INK = 0xFF2B2440L
    private const val SHINE = 0xFFFFFFFFL

    private fun eyes(x1: Float, x2: Float, y: Float, r: Float) = listOf(
        p(INK, dot(x1, y, r), dot(x2, y, r)),
        p(SHINE, dot(x1 - r * 0.3f, y - r * 0.35f, r * 0.36f), dot(x2 - r * 0.3f, y - r * 0.35f, r * 0.36f)),
    )

    private fun smile(x: Float, y: Float, w: Float = 6f) = p(INK, curve("M${x - w / 2},$y Q$x,${y + w * 0.6f} ${x + w / 2},$y", 1.3f))

    private val octopus = listOf(
        p(0xFFE2564C, curve("M42,42 C51,44 60,39 58,31 C57,26 52,27 52,31", 5.5f), curve("M27,45 C23,53 17,56 12,53", 7f)),
        p(0xFFFF7D68, curve("M25,42 C18,48 11,43 9,36 C8,31 3,31 3,35", 5.5f), curve("M40,44 C46,54 54,57 60,53", 6.5f), curve("M29,45 C29,54 32,58 36,57", 7f)),
        p(0xFFF0685A, curve("M37,46 C38,53 42,58 47,58", 6.5f)),
        p(0xFFFFD3BC, dot(11f, 41f, 1.1f), dot(15f, 45f, 1.2f), dot(20f, 46f, 1.2f), dot(48f, 53f, 1.2f), dot(53f, 55f, 1.1f), dot(58f, 54.5f, 1f), dot(56f, 38f, 1f), dot(52f, 41.5f, 1.1f)),
        p(0xFFFF7D68, svg("M32,3 C21,3 15,11 16,20 C17,28 21,32 21,39 C21,46 26,48 32,48 C38,48 43,46 43,39 C43,32 47,28 48,20 C49,11 43,3 32,3 Z")),
        p(0xFFFFA48F, dot(24f, 12f, 2.6f), dot(30f, 8f, 1.5f), dot(41f, 14f, 2f), dot(22f, 19f, 1.3f)),
        p(0xFFFF5470, dot(23.5f, 36.5f, 2.2f), dot(40.5f, 36.5f, 2.2f)),
    ) + eyes(26f, 38f, 30.5f, 3.5f) + smile(32f, 36.5f)

    private val whale = listOf(
        p(0xFF8FD3F4, curve("M22,16 C22,9 17,6 13,9", 2.6f), curve("M22,16 C22,9 27,6 31,9", 2.6f)),
        p(0xFF4A90D9, svg("M4,36 C4,23 16,17 28,18 C42,19 45,34 53,31 C53,26 51,22 47,19 C53,18 57,21 58,24 C59,20 61,17 64,17 C64,28 62,41 50,49 C42,54 30,55 20,53 C10,51 4,45 4,36 Z")),
        p(0xFFDDF1FB, svg("M5,41 C15,47 31,46 42,52.5 C34,54.8 26,54.3 20,53 C11,51 6.5,46.5 5,41 Z")),
        p(0xFF3676BC, svg("M27,43 C27,52 33,58 40,57 C40,50 37,45 33,42 Z")),
        p(0xFF7DB6EA, dot(30f, 24f, 1.6f), dot(35f, 27f, 1.1f), dot(25f, 22.5f, 1f)),
        p(0xFFFF8FA3, dot(21f, 39.5f, 2f)),
        p(INK, dot(16f, 34f, 3.1f)), p(SHINE, dot(15f, 32.9f, 1.1f)),
        p(INK, curve("M7,39.5 Q11,42.5 15,40.5", 1.3f)),
    )

    private val turtle = listOf(
        p(0xFF7CC47A, svg("M48,40 C51,46 56,50 62,50 C62,44 60,39 56,37 Z")),
        p(0xFF9ADB8D, dot(11.5f, 32f, 9f), Geo.RRect(10f, 32f, 14f, 9f, 4f)),
        p(0xFF2F8F6B, svg("M15,39 C15,22 26,14 37,14 C50,14 60,25 60,39 Z")),
        p(0xFF57B58A, svg("M32,18 L42,18 L46,27 L37,33 L28,27 Z"), svg("M20,31 L26,29 L32,36 L31,38 L19,38 Z"), svg("M48,29 L55,31 L57,38 L43,38 L42,35 Z")),
        p(0xFFF6DFA0, Geo.RRect(13f, 37f, 48f, 5.5f, 2.75f)),
        p(0xFF9ADB8D, svg("M23,40 C20,48 16,56 8,60 C17,62 30,56 35,40 Z")),
        p(0xFF7CC47A, dot(22f, 51f, 1.3f), dot(26f, 47f, 1.5f), dot(19f, 55.5f, 1f)),
        p(0xFFFF9C8F, dot(14.5f, 36f, 1.9f)),
        p(INK, dot(10f, 30.5f, 2.8f)), p(SHINE, dot(9.1f, 29.5f, 1f)),
        p(INK, curve("M5.5,35.5 Q8,38 11,36.8", 1.2f)),
    )

    private val penguin = listOf(
        p(0xFF22384F, curve("M17,28 C12,35 10,41 8,46", 6.5f), curve("M47,28 C52,35 54,41 56,46", 6.5f)),
        p(0xFFFFA23A, svg("M17,60 C17,55 29,55 30,60 C30,62 17,62 17,60 Z"), svg("M34,60 C35,55 47,55 47,60 C47,62 34,62 34,60 Z")),
        p(0xFF2F4B68, svg("M32,3 C20,3 15,13 15,25 C15,35 12,41 14,49 C16,57 24,59 32,59 C40,59 48,57 50,49 C52,41 49,35 49,25 C49,13 44,3 32,3 Z")),
        p(0xFFFFFFFF, dot(25.5f, 20f, 7.8f), dot(38.5f, 20f, 7.8f), svg("M32,20 C22,22 19,32 19,41 C19,51 25,56 32,56 C39,56 45,51 45,41 C45,32 42,22 32,20 Z")),
        p(0xFFFFB347, svg("M27.5,23 C29,21.5 35,21.5 36.5,23 C36,26 33,28 32,28 C31,28 28,26 27.5,23 Z")),
        p(0xFFFFA9B4, dot(21.5f, 25f, 2.1f), dot(42.5f, 25f, 2.1f)),
    ) + eyes(25.5f, 38.5f, 19f, 2.9f)

    private val crab = listOf(
        p(0xFFC93F3B, curve("M17,42 C11,43 8,47 7,52", 3.4f), curve("M20,46 C15,48 13,52 13,57", 3.4f), curve("M47,42 C53,43 56,47 57,52", 3.4f), curve("M44,46 C49,48 51,52 51,57", 3.4f)),
        p(0xFFE2564C, curve("M16,35 C10,33 8,28 9,22", 4f), curve("M48,35 C54,33 56,28 55,22", 4f), curve("M26,26 L25,17", 2.8f), curve("M38,26 L39,17", 2.8f)),
        p(0xFFFF6B57, Geo.Cut(dot(10f, 15f, 8.5f), svg("M10,15 L5,1 L17,2 Z")), Geo.Cut(dot(54f, 15f, 8.5f), svg("M54,15 L47,2 L59,1 Z"))),
        p(0xFFFF6B57, svg("M12,37 C12,27 21,23 32,23 C43,23 52,27 52,37 C52,47 43,51 32,51 C21,51 12,47 12,37 Z")),
        p(0xFFFF9B86, dot(21f, 30f, 1.8f), dot(26f, 27.5f, 1.2f), dot(42f, 30f, 1.8f)),
        p(0xFFFFFFFF, dot(25f, 15f, 5f), dot(39f, 15f, 5f)),
        p(0xFFD93A55, dot(20f, 40f, 2.3f), dot(44f, 40f, 2.3f)),
    ) + eyes(25.5f, 38.5f, 15.5f, 3f) + smile(32f, 38f, 9f)

    private val jellyfish = listOf(
        p(0xFF9A74DB, curve("M19,32 C15,40 22,45 18,54", 3.6f), curve("M45,32 C49,40 42,45 46,54", 3.6f)),
        p(0xFFC9A9F5, curve("M28,32 C24,41 32,47 27,59", 4f), curve("M37,32 C41,41 33,47 38,59", 4f)),
        p(0xFFB48CF0, svg("M9,30 C9,13 20,4 32,4 C44,4 55,13 55,30 C55,35 50,36 47.5,32 C45,36 39.5,36 37,32 C35,36 29,36 27,32 C24.5,36 19,36 16.5,32 C14,36 9,35 9,30 Z")),
        p(0xFFD9C3FA, svg("M16,20 C18,13 23,9.5 28,8.5 C29.5,8.5 29.5,10 28,10.7 C23.5,12.5 20.5,16 19,21 C18.3,22.5 15.7,22 16,20 Z")),
        p(0xFFFF8FB8, dot(21.5f, 27f, 2.1f), dot(42.5f, 27f, 2.1f)),
    ) + eyes(25.5f, 38.5f, 22.5f, 3.1f) + smile(32f, 26f)

    private fun fish(body: Long, fin: Long) = listOf(
        p(fin, svg("M43,32 L60,19 C57,28 57,36 60,45 Z"), svg("M24,20 C30,10 40,12 43,20 Z")),
        p(body, svg("M4,32 C12,18 34,15 48,32 C34,49 12,46 4,32 Z")),
        p(INK, dot(16f, 30f, 3f)),
    )

    private val art = mapOf(
        SeaCreature.Octopus to octopus, SeaCreature.Whale to whale, SeaCreature.Turtle to turtle,
        SeaCreature.Penguin to penguin, SeaCreature.Crab to crab, SeaCreature.Jellyfish to jellyfish,
    )
    val icons: List<ArtIcon> = SeaCreature.entries.map { ArtIcon(it.icon, it.label, art.getValue(it)) } + ArtIcon("art_fish", "Fish", fish(0xFFFFC24A, 0xFFF0902E)) + ArtIcon("art_fish_blue", "Blue fish", fish(0xFF62B6F0, 0xFF3A86CF))
}

/** A page of a tear-off calendar: the date, a fun fact and its creature. The turned corner shows the next fact. */
internal object FunFactCalendar {
    private const val TEAL = 0xFF0E6F86L
    private const val PAGE = 0xFFE6F6F2L
    private const val CARD = 26f

    private fun drawn(x: Float, y: Float, w: Float, h: Float, path: String, pw: Float, ph: Float, fill: Fill, name: String, shadow: Shadow? = null) =
        Layer.Shape(id = newId(), name = name, frame = Frame(x, y, w, h), shape = ShapeSpec.Drawn(path, pw, ph), fill = fill, shadows = listOfNotNull(shadow))

    private fun group(name: String, x: Float, y: Float, w: Float, h: Float, tap: TapAction? = null, children: List<Layer>) =
        Layer.Group(id = newId(), name = name, frame = Frame(x, y, w, h), children = children, tapAction = tap)

    fun layers(): List<Layer> {
        /** Only on the pages about [c]. */
        fun only(c: SeaCreature) = listOf(VisualRule(newId(), Condition.Compare(DataRef.Device(DeviceField.FactCreature), CompareOp.Equals, Operand.Text(c.label)), listOf(Effect.SetVisible(true))))
        fun creature(c: SeaCreature) = Layer.Icon(id = newId(), name = c.label, frame = Frame(2f, 0f, 62f, 62f), icon = c.icon, visible = false, rules = only(c))
        fun fish(x: Float, y: Float, size: Float, key: String) = Layer.Icon(id = newId(), name = "Fish", frame = Frame(x, y, size, size), icon = key)
        fun ring(x: Float) = group("Ring", x, 0f, 14f, 15f, children = listOf(
            MixKit.o(0f, 5f, 14f, 9f, MixKit.s(0xFF173A56), name = "Hole"),
            MixKit.r(3.5f, 0f, 7f, 11.5f, MixKit.lin(0xFFFFFFFF, 0xFFC3C6DA), corners = CornerRadii(0f, 0f, 3.5f, 3.5f), name = "Ring"),
        ))
        fun day(x: Float, w: Float, pattern: String, al: Alignment9) =
            MixKit.t(x, 15f, w, 15f, 11.5f, MixKit.D(pattern), wt = 700, font = "condensed", al = al, name = if (pattern == "EEEE") "Day name" else "Month")
        val torn = Shadow(MixKit.c(0x40203040), 0f, 1f, 2f)
        return listOf(
            MixKit.r(0f, 0f, 160f, 160f, MixKit.s(PAGE), CARD, name = "Page"),
            // One piece, so the torn strip stays on the header when the widget stretches.
            group("Header", 0f, 0f, 160f, 60f, children = listOf(
                // Taller than it looks, so its corners can be as round as the card's.
                MixKit.r(0f, 0f, 160f, 57f, MixKit.lin(0xFF2A93A3, 0xFF05627A, 90f), corners = CornerRadii(CARD, CARD, 0f, 0f), name = "Header band"),
                MixKit.r(0f, 31f, 160f, 29f, MixKit.s(PAGE), name = "Page"),
                drawn(0f, 31f, 160f, 11f, "M0,0 H160 V9 L150,10.5 L141,9.4 L128,11 L117,9.8 L101,11.6 L88,10 L76,11 L61,9.2 L47,10.8 L33,9 L21,10.6 L9,9.3 L0,10.5 Z", 160f, 12f, MixKit.s(0xFFF7F8FA), "Torn paper", torn),
                drawn(0f, 31f, 160f, 8f, "M0,0 H160 V4.5 L149,6 L137,4.8 L121,7 L109,5.5 L93,6.4 L80,4.6 L66,6.8 L52,5.2 L37,7.4 L24,5.6 L11,7 L0,5.4 Z", 160f, 9f, MixKit.s(0xFFFFFFFF), "Torn paper", torn),
            )),
            ring(40f), ring(107f),
            day(16f, 70f, "EEEE", MixKit.L), day(88f, 56f, "MMMM", MixKit.R),
            group("Picture", 90f, 42f, 70f, 62f, children = listOf(
                drawn(14f, 4f, 56f, 56f, "M4,3 L56,0 V54 L30,55 L5,56 L2,52 L4,49 L0,45 L3,41 L1,36 L4,33 L0,28 L3,23 L1,18 L4,14 L1,9 Z", 56f, 56f, MixKit.s(0xFFBFEAE4), "Water"),
                MixKit.o(13f, 13f, 3.5f, 3.5f, null, st = MixKit.sk(0.8f, 0xFF5FB9BC), name = "Bubble"),
                MixKit.o(17f, 8f, 2.2f, 2.2f, null, st = MixKit.sk(0.7f, 0xFF5FB9BC), name = "Bubble"),
                MixKit.o(63f, 20f, 3.5f, 3.5f, null, st = MixKit.sk(0.8f, 0xFF5FB9BC), name = "Bubble"),
                fish(53f, 0f, 15f, "art_fish"), fish(9f, 19f, 13f, "art_fish_blue").copy(visible = false, rules = only(SeaCreature.Octopus)),
            ) + SeaCreature.entries.map(::creature)),
            MixKit.t(14f, 42f, 82f, 58f, 64f, MixKit.D("d"), wt = 900, col = TEAL, font = "condensed", al = MixKit.L, lh = 0.9f, name = "Day"),
            MixKit.t(16f, 103f, 102f, 50f, 13.5f, TextSegment.Chip(DataRef.Device(DeviceField.FactText)), wt = 700, col = 0xFF14505F, font = "condensed", al = Alignment9.TopStart, lines = 4, lh = 1.15f, name = "Fun fact"),
            group("Next fact", 118f, 122f, 42f, 38f, tap = TapAction.NextFact, children = listOf(
                // Under the turned corner: the next page, following the card's round corner.
                drawn(0f, 0f, 42f, 38f, "M1,38 C22,34 38,16 42,1 V12 A26,26 0 0 1 16,38 Z", 42f, 38f, MixKit.lin(0xFFC98F2C, 0xFFFFCB52, 45f), "Next page"),
                drawn(0f, 0f, 42f, 38f, "M1,38 C0,26 1,14 5,7 C8,3 26,1 42,1 C38,16 22,34 1,38 Z", 42f, 38f, Fill.Linear(listOf(ColorStop(0f, Argb.White), ColorStop(0.5f, Argb.White), ColorStop(0.75f, MixKit.c(0xFFC4EBE5))), 45f), "Turned corner", Shadow(MixKit.c(0x38103040), -1f, -1f, 3f)),
                MixKit.ic("arrow_right", 6f, 7f, 17f, 17f, TEAL),
            )),
        )
    }
}
