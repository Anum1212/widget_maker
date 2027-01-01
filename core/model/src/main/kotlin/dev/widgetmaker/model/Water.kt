package dev.widgetmaker.model

import dev.widgetmaker.model.geometry.Frame
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.ChronoUnit

/** The two ways to be reminded: spread out so the daily goal is met, or every so many minutes. */
enum class WaterMode { Goal, Interval }

/**
 * How someone wants to be reminded to drink. Times are minutes after midnight; reminders only come
 * between [fromMin] and [toMin].
 */
data class WaterPlan(
    val on: Boolean = false,
    val mode: WaterMode = WaterMode.Goal,
    val goalMl: Int = Water.DEFAULT_GOAL,
    val glassMl: Int = 250,
    val everyMin: Int = 60,
    val fromMin: Int = 8 * 60,
    val toMin: Int = 22 * 60,
)

/**
 * Water goal limits and reminder times.
 *
 * The limits come from WHO's "Domestic water quantity, service level and health": at least 2 litres a
 * day for average adults (2003 edition, section 3.4; Table 2 gives 2.2 for women and 2.9 for men), and
 * 4.5 for manual work in the heat. WHO sets no upper limit but warns that too much water is harmful,
 * so the goal stops at 4.5 and reminders are never closer than [MIN_GAP] minutes.
 */
object Water {
    const val MIN_GOAL = 2000
    const val MAX_GOAL = 4500
    const val DEFAULT_GOAL = 2000
    const val MIN_GAP = 30
    const val MAX_GAP = 240
    val glasses = listOf(150, 200, 250, 330, 500)

    fun goalOk(ml: Int) = ml in MIN_GOAL..MAX_GOAL

    /** What someone typed as litres ("2.5" or "2,5"), in ml. Null when it isn't a number. */
    fun parseLitres(text: String): Int? = text.trim().replace(',', '.').toDoubleOrNull()?.let { Math.round(it * 1000).toInt() }

    /** "2 L", "1.25 L", "0 L". */
    fun litres(ml: Int): String = plainLitres(ml) + " L"

    /** "2", "1.25": litres without the unit. */
    fun plainLitres(ml: Int): String = java.math.BigDecimal(ml).movePointLeft(3).setScale(2, java.math.RoundingMode.HALF_UP).stripTrailingZeros().let { if (it.signum() == 0) "0" else it.toPlainString() }

    /** [drunkMl] of [goalMl] in cups of [glassMl]. The goal rounds up, and the count only reaches it once the goal is met. */
    fun cups(drunkMl: Int, goalMl: Int, glassMl: Int): Pair<Int, Int> {
        val glass = glassMl.coerceAtLeast(1)
        val goal = (goalMl + glass - 1) / glass
        val had = Math.round(drunkMl / glass.toFloat())
        return (if (drunkMl < goalMl) had.coerceAtMost(goal - 1) else had.coerceAtLeast(goal)) to goal
    }

    /** "45 min", "1 h", "1 h 30 min". */
    fun span(min: Int): String = listOfNotNull((min / 60).takeIf { it > 0 }?.let { "$it h" }, (min % 60).takeIf { it > 0 }?.let { "$it min" }).joinToString(" ").ifEmpty { "0 min" }

    /** Minutes between reminders right after [base], with [drunkMl] already had. */
    fun gap(plan: WaterPlan, drunkMl: Int, base: LocalDateTime): Int = when (plan.mode) {
        WaterMode.Interval -> plan.everyMin.coerceIn(MIN_GAP, MAX_GAP)
        WaterMode.Goal -> {
            // What's left of the goal, spread over what's left of the day. Falling behind brings them closer.
            val left = (plan.goalMl - drunkMl).coerceAtLeast(1)
            val count = (left + plan.glassMl - 1) / plan.glassMl
            val minutes = ChronoUnit.MINUTES.between(base, at(base.toLocalDate(), plan.toMin)).toInt()
            (minutes / count).coerceIn(MIN_GAP, MAX_GAP)
        }
    }

    /**
     * When to remind next, or null when reminders are off. [last] is the latest drink or reminder (or
     * when the plan was switched on). Done for today means tomorrow's first: at the goal when reminding
     * by goal, and at [MAX_GOAL] either way.
     */
    fun next(plan: WaterPlan, drunkMl: Int, last: LocalDateTime?, now: LocalDateTime): LocalDateTime? {
        if (!plan.on) return null
        val today = now.toLocalDate()
        val start = at(today, plan.fromMin)
        val end = at(today, plan.toMin)
        val tomorrow = at(today.plusDays(1), plan.fromMin)
        val enough = if (plan.mode == WaterMode.Goal) plan.goalMl else MAX_GOAL
        if (drunkMl >= enough || !now.isBefore(end)) return tomorrow
        if (now.isBefore(start)) return start
        // Nothing since today's hours began: the first reminder was missed, so give it shortly.
        val base = last?.takeIf { !it.isBefore(start) && !it.isAfter(now) } ?: return now.plusMinutes(1)
        val due = base.plusMinutes(gap(plan, drunkMl, base).toLong())
        return when {
            due.isAfter(end) -> tomorrow
            // Missed while the phone was off: remind shortly.
            !due.isAfter(now) -> now.plusMinutes(1)
            else -> due
        }
    }

    private fun at(day: LocalDate, min: Int): LocalDateTime = day.atTime(LocalTime.of(min / 60 % 24, min % 60))
}

/**
 * The Water set: how much you drank today against your goal, when the next reminder comes, and a button
 * that logs a glass. Tapping anywhere else opens the goal and reminder setup.
 */
internal object WaterSet {
    const val PACK = "Water"
    private const val CARD = 0xF00E1A2BL
    private const val DIM = 0xB3FFFFFFL
    private const val TRACK = 0x22FFFFFFL
    private const val AQUA = 0xFF4CC2FFL
    private const val DEEP = 0xFF1668C7L
    private const val INK = 0xFF0E1A2BL

    private fun wa(key: String, title: String, cols: Int, rows: Int, build: () -> List<Layer>) =
        MixKit.Design(key, title, cols, rows, emptySet(), pack = PACK) { build().map { if (it.tapAction == null) it.withTapAction(TapAction.WaterPlan) else it } }

    private fun dv(f: DeviceField) = TextSegment.Chip(DataRef.Device(f))
    private val drunk = dv(DeviceField.WaterDrunk)
    private val goal = dv(DeviceField.WaterGoal)
    private val next = dv(DeviceField.WaterNext)
    private val percent = DataRef.Device(DeviceField.WaterPercent)

    private fun add(x: Float, y: Float, size: Float, bg: Long = MixKit.W, fg: Long = INK) =
        Elements.iconButton("Drink a glass", "plus", TapAction.WaterDrink, size, MixKit.c(bg), MixKit.c(fg)).copy(frame = Frame(x, y, size, size))

    private fun label(x: Float, y: Float, w: Float, size: Float, vararg s: TextSegment, al: Alignment9 = MixKit.L) =
        MixKit.t(x, y, w, 20f, size, *s, wt = 500, col = DIM, font = "outfit", al = al)

    private fun wave(y: Float, h: Float, path: String, col: Long) = Layer.Shape(
        id = newId(), name = "Wave", frame = Frame(0f, y, 160f, h), shape = ShapeSpec.Drawn(path, 160f, 60f), fill = MixKit.s(col),
    )

    val designs = listOf(
        wa("tracker", "Water tracker", 2, 2) {
            val navy = 0xFF143878L
            listOf(
                // One masked group: the waves keep the card's round corners at any size.
                Layer.Group(
                    id = newId(), name = "Card", frame = Frame(0f, 0f, 160f, 160f), mask = ShapeSpec.Rectangle(CornerRadii.all(28f)),
                    children = listOf(
                        MixKit.r(0f, 0f, 160f, 160f, MixKit.s(navy), name = "Background"),
                        wave(100f, 60f, "M0,6 C18,-1 34,-1 54,6 C72,13 86,13 104,6 C124,-1 142,-1 160,6 V60 H0 Z", 0xFF1B4E9B),
                        wave(113f, 47f, "M0,12 C14,13 26,9 38,4 C54,-1 70,0 88,6 C108,15 138,12 160,1 V60 H0 Z", 0xFF2161C0),
                    ),
                ),
                Layer.Group(
                    id = newId(), name = "Cups label", frame = Frame(18f, 16f, 110f, 20f),
                    children = listOf(MixKit.ic("drop", 0f, 2f, 16f, 16f), MixKit.t(23f, 0f, 87f, 20f, 13.5f, MixKit.P("Cups today"), col = 0xE6FFFFFFL, font = "sans", al = MixKit.L, name = "Label")),
                ),
                MixKit.t(18f, 38f, 126f, 40f, 32f, dv(DeviceField.WaterCups), MixKit.P(" of "), dv(DeviceField.WaterCupsGoal), wt = 700, font = "sans", al = MixKit.L, name = "Cups"),
                Layer.Group(
                    id = newId(), name = "Take back a cup", frame = Frame(14f, 110f, 36f, 36f), tapAction = TapAction.WaterUndo,
                    children = listOf(MixKit.o(0.5f, 0.5f, 35f, 35f, null, st = MixKit.sk(1f, 0xCCFFFFFFL), name = "Ring"), MixKit.ic("undo", 10f, 10f, 16f, 16f)),
                ),
                Layer.Group(
                    id = newId(), name = "Add a cup", frame = Frame(61f, 110f, 85f, 36f), tapAction = TapAction.WaterDrink,
                    children = listOf(MixKit.r(0f, 0f, 85f, 36f, MixKit.s(MixKit.W), 18f, name = "Button"), MixKit.ic("plus", 16f, 9f, 18f, 18f, navy), MixKit.t(39f, 6f, 34f, 24f, 14f, MixKit.P("Cup"), wt = 600, col = navy, font = "sans", al = MixKit.L, name = "Cup")),
                ),
            )
        },
        wa("glass", "Water glass", 2, 2) {
            listOf(
                Layer.Progress(
                    id = newId(), name = "Water level", frame = Frame(0f, 0f, 160f, 160f), source = percent,
                    style = ProgressStyle.Bar(FillDirection.BottomToTop), shape = ShapeSpec.Rectangle(CornerRadii.all(28f)),
                    track = MixKit.s(CARD), fill = MixKit.s(DEEP),
                ),
                MixKit.t(16f, 16f, 128f, 44f, 38f, drunk, wt = 600, font = "outfit", al = MixKit.L, name = "Drunk today"),
                label(16f, 58f, 128f, 14f, MixKit.P("of "), goal),
                // Grouped, so the bell stays beside the time when the widget stretches.
                Layer.Group(
                    id = newId(), name = "Next reminder", frame = Frame(16f, 122f, 84f, 20f),
                    children = listOf(MixKit.ic("bell", 0f, 3f, 14f, 14f, DIM), label(18f, 0f, 66f, 13f, next)),
                ),
                add(106f, 106f, 40f),
            )
        },
        wa("ring", "Water ring", 2, 2) {
            listOf(
                MixKit.r(0f, 0f, 160f, 160f, MixKit.s(CARD), 28f, name = "Card"),
                // Set in far enough that it stays a circle, not a stretched background.
                Layer.Progress(
                    id = newId(), name = "Water ring", frame = Frame(20f, 20f, 120f, 120f), source = percent,
                    style = ProgressStyle.Ring(thickness = 11f), track = MixKit.s(TRACK), fill = MixKit.s(AQUA),
                ),
                MixKit.t(38f, 48f, 84f, 34f, 26f, drunk, wt = 600, font = "outfit", name = "Drunk today"),
                add(64f, 88f, 32f, AQUA),
            )
        },
        wa("bar", "Water bar", 4, 1) {
            listOf(
                MixKit.r(0f, 0f, 320f, 80f, MixKit.s(CARD), 26f, name = "Card"),
                MixKit.t(20f, 12f, 110f, 32f, 26f, drunk, wt = 600, font = "outfit", al = MixKit.L, name = "Drunk today"),
                label(132f, 19f, 108f, 13f, MixKit.P("of "), goal, al = MixKit.R),
                Layer.Progress(
                    id = newId(), name = "Water bar", frame = Frame(20f, 52f, 220f, 10f), source = percent,
                    track = MixKit.s(TRACK), fill = MixKit.s(AQUA),
                ),
                add(258f, 18f, 44f, AQUA),
            )
        },
        wa("next", "Next glass", 2, 2) {
            listOf(
                MixKit.r(0f, 0f, 160f, 160f, MixKit.s(CARD), 28f, name = "Card"),
                MixKit.ic("drop", 16f, 18f, 24f, 24f, AQUA),
                MixKit.t(16f, 52f, 128f, 42f, 34f, next, wt = 600, font = "outfit", al = MixKit.L, name = "Next reminder"),
                label(16f, 122f, 84f, 13f, drunk, MixKit.P(" of "), goal),
                add(106f, 106f, 40f, AQUA),
            )
        },
    )
}
