package dev.widgetmaker.model

import dev.widgetmaker.model.MixKit.L
import dev.widgetmaker.model.MixKit.P
import dev.widgetmaker.model.MixKit.R
import dev.widgetmaker.model.MixKit.ic
import dev.widgetmaker.model.MixKit.lin
import dev.widgetmaker.model.MixKit.r
import dev.widgetmaker.model.MixKit.s
import dev.widgetmaker.model.MixKit.t
import dev.widgetmaker.model.geometry.Frame

/**
 * The Countdown set: days, hours and minutes to an event. They start counting to New Year;
 * when one is added the app asks for the event's name, date and time ([Countdowns.move]).
 */
internal object CountdownSet {
    const val PACK = "Countdown"
    private const val WHITE = 0xFFFFFFFFL

    private class Co(val design: MixKit.Design, val build: (CountdownEvent, CountdownUnit) -> List<Layer>)

    private fun co(key: String, title: String, cols: Int, rows: Int, build: (CountdownEvent, CountdownUnit) -> List<Layer>) =
        Co(MixKit.Design(key, title, cols, rows, setOf(Topic.Date), pack = PACK) { build(CountdownEvent.newYear(), CountdownUnit.Full) }, build)

    private fun cd(e: CountdownEvent, f: CountdownField) = TextSegment.Chip(DataRef.Countdown(e, f))

    private fun gauge(name: String, frame: Frame, e: CountdownEvent, f: CountdownField, style: ProgressStyle, fill: Long, track: Long): Layer.Progress {
        val (lo, hi) = Countdowns.range(f, e)
        return Layer.Progress(
            id = newId(), name = name, frame = frame, source = DataRef.Countdown(e, f), min = lo, max = hi,
            style = style, fill = s(fill), track = s(track),
        )
    }

    /** The numbers a design shows for [unit], each with its word. */
    fun parts(unit: CountdownUnit): List<Pair<CountdownField, String>> = when (unit) {
        CountdownUnit.Full -> listOf(CountdownField.Months to "months", CountdownField.MonthDays to "days", CountdownField.Hours to "hours", CountdownField.Minutes to "minutes")
        CountdownUnit.Days -> listOf(CountdownField.Days to "days")
        CountdownUnit.Hours -> listOf(CountdownField.TotalHours to "hours")
        CountdownUnit.Minutes -> listOf(CountdownField.TotalMinutes to "minutes")
    }

    /** The one field that counts everything left in [unit]: what a bar fills from. */
    private fun whole(unit: CountdownUnit) = when (unit) {
        CountdownUnit.Hours -> CountdownField.TotalHours
        CountdownUnit.Minutes -> CountdownField.TotalMinutes
        else -> CountdownField.Days
    }

    private val all = listOf(
        co("blocks", "Countdown blocks", 4, 2) { e, unit ->
            val ink = 0xFF141A2AL
            val parts = parts(unit)
            val n = parts.size
            val w = (280f - 8f * (n - 1)) / n
            listOf(
                r(0f, 0f, 320f, 160f, s(0xFFF4F6FA), 28f, name = "Card"),
                ic("hourglass", 20f, 17f, 18f, 18f, ink),
                t(44f, 13f, 150f, 26f, 17f, cd(e, CountdownField.Name), wt = 600, col = ink, font = "spacegrotesk", al = L, name = "Event"),
                t(170f, 13f, 130f, 26f, 13f, cd(e, CountdownField.When), wt = 500, col = 0xFF6B7280, font = "spacegrotesk", al = R, name = "Date"),
            ) + parts.flatMapIndexed { i, (f, word) ->
                val x = 20f + i * (w + 8f)
                listOf(
                    r(x, 50f, w, 90f, s(ink), 18f, name = "Tile"),
                    t(x + 4f, 56f, w - 8f, 54f, if (n == 1) 46f else 34f, cd(e, f), wt = 600, col = WHITE, font = "spacegrotesk", name = word),
                    t(x, 110f, w, 20f, 12f, P(if (n == 1) "$word to go" else word), wt = 500, col = 0x99FFFFFF, font = "spacegrotesk", name = "Label"),
                )
            }
        },
        co("days", "Countdown square", 2, 2) { e, unit ->
            val parts = parts(unit)
            listOf(r(0f, 0f, 160f, 160f, lin(0xFFFF7A59, 0xFFE8466E, 45f), 30f, name = "Card")) +
                (if (parts.size == 1) listOf(
                    t(12f, 14f, 136f, 80f, 72f, cd(e, parts[0].first), wt = 700, col = WHITE, font = "outfit", name = parts[0].second),
                    t(12f, 92f, 136f, 18f, 13f, P("${parts[0].second} to"), wt = 500, col = 0xD9FFFFFF, font = "outfit"),
                ) else parts.flatMapIndexed { i, (f, word) ->
                    val x = 12f + (i % 2) * 70f
                    val y = 10f + (i / 2) * 44f
                    listOf(
                        t(x, y, 66f, 30f, 28f, cd(e, f), wt = 700, col = WHITE, font = "outfit", name = word),
                        t(x, y + 29f, 66f, 13f, 10f, P(word), wt = 500, col = 0xD9FFFFFF, font = "outfit", name = "Label"),
                    )
                } + t(12f, 96f, 136f, 14f, 11f, P("to"), wt = 500, col = 0xD9FFFFFF, font = "outfit")) +
                listOf(
                    t(12f, 110f, 136f, 24f, 18f, cd(e, CountdownField.Name), wt = 600, col = WHITE, font = "outfit", name = "Event"),
                    t(12f, 134f, 136f, 16f, 11f, cd(e, CountdownField.When), wt = 500, col = 0xB3FFFFFF, font = "outfit", name = "Date"),
                )
        },
        co("rings", "Countdown rings", 4, 2) { e, unit ->
            val colors = listOf(0xFF8B7CFFL, 0xFF4FD1C5L, 0xFFFFB547L, 0xFFFF6B8BL)
            val parts = parts(unit)
            listOf(
                r(0f, 0f, 320f, 160f, s(0xFF12131A), 28f, name = "Card"),
                t(20f, 10f, 170f, 26f, 16f, cd(e, CountdownField.Name), wt = 600, col = WHITE, font = "outfit", al = L, name = "Event"),
                t(170f, 10f, 130f, 26f, 12f, cd(e, CountdownField.When), wt = 500, col = 0x99FFFFFF, font = "outfit", al = R, name = "Date"),
            ) + if (parts.size == 1) {
                val (f, word) = parts[0]
                listOf(
                    gauge("${word.replaceFirstChar { it.uppercase() }} ring", Frame(24f, 44f, 100f, 100f), e, f, ProgressStyle.Ring(thickness = 9f), colors[0], 0x22FFFFFF),
                    t(42f, 78f, 64f, 32f, 28f, cd(e, f), wt = 600, col = WHITE, font = "outfit", name = word),
                    t(144f, 66f, 156f, 30f, 24f, P(word), wt = 600, col = colors[0], font = "outfit", al = L, name = "Label"),
                    t(144f, 96f, 156f, 22f, 15f, P("to go"), wt = 500, col = 0x99FFFFFF, font = "outfit", al = L),
                )
            } else parts.flatMapIndexed { i, (f, word) ->
                val x = 20f + i * 76f
                listOf(
                    gauge("${word.replaceFirstChar { it.uppercase() }} ring", Frame(x, 44f, 64f, 64f), e, f, ProgressStyle.Ring(thickness = 6f), colors[i], 0x22FFFFFF),
                    t(x + 8f, 62f, 48f, 28f, 22f, cd(e, f), wt = 600, col = WHITE, font = "outfit", name = word),
                    t(x - 6f, 118f, 76f, 18f, 12f, P(word), wt = 500, col = colors[i], font = "outfit", name = "Label"),
                )
            }
        },
        co("line", "Countdown line", 4, 1) { e, unit ->
            val parts = parts(unit)
            val left = if (parts.size == 1) arrayOf(cd(e, parts[0].first), P(" ${parts[0].second}")) else arrayOf(cd(e, CountdownField.Left))
            listOf(
                r(0f, 0f, 320f, 80f, s(WHITE), 24f, name = "Card"),
                t(22f, 12f, 150f, 24f, 16f, cd(e, CountdownField.Name), wt = 600, col = 0xFF16161D, font = "outfit", al = L, name = "Event"),
                t(150f, 10f, 148f, 28f, 20f, *left, wt = 600, col = 0xFF5B5BD6, font = "outfit", al = R, name = "Time left"),
                gauge("Time line", Frame(22f, 46f, 276f, 18f), e, whole(unit), ProgressStyle.Line(thickness = 6f, knob = 14f), 0xFF5B5BD6, 0xFFE9E9F2),
            )
        },
    )

    val designs = all.map { it.design }

    /** The countdown design behind template [key] ("co_rings"), counting to [event] in [unit]; null if it isn't one. */
    fun project(key: String, event: CountdownEvent, unit: CountdownUnit): WidgetProject? =
        all.firstOrNull { it.design.template().key == key }?.let { MixKit.project(it.design.title, it.design.cols, it.design.rows, it.build(event, unit)) }
}
