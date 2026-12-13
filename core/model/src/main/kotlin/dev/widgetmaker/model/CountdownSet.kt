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

    private fun co(key: String, title: String, cols: Int, rows: Int, build: (CountdownEvent) -> List<Layer>) =
        MixKit.Design(key, title, cols, rows, setOf(Topic.Date), pack = PACK) { build(CountdownEvent.newYear()) }

    private fun cd(e: CountdownEvent, f: CountdownField) = TextSegment.Chip(DataRef.Countdown(e, f))

    private fun gauge(name: String, frame: Frame, e: CountdownEvent, f: CountdownField, style: ProgressStyle, fill: Long, track: Long): Layer.Progress {
        val (lo, hi) = Countdowns.range(f, e)
        return Layer.Progress(
            id = newId(), name = name, frame = frame, source = DataRef.Countdown(e, f), min = lo, max = hi,
            style = style, fill = s(fill), track = s(track),
        )
    }

    private val units = listOf(CountdownField.Days to "days", CountdownField.Hours to "hours", CountdownField.Minutes to "minutes")

    val designs = listOf(
        co("blocks", "Days, hours, minutes", 4, 2) { e ->
            val ink = 0xFF141A2AL
            listOf(
                r(0f, 0f, 320f, 160f, s(0xFFF4F6FA), 28f, name = "Card"),
                ic("hourglass", 20f, 17f, 18f, 18f, ink),
                t(44f, 13f, 150f, 26f, 17f, cd(e, CountdownField.Name), wt = 600, col = ink, font = "spacegrotesk", al = L, name = "Event"),
                t(170f, 13f, 130f, 26f, 13f, cd(e, CountdownField.When), wt = 500, col = 0xFF6B7280, font = "spacegrotesk", al = R, name = "Date"),
            ) + units.flatMapIndexed { i, (f, word) ->
                val x = 20f + i * 96f
                listOf(
                    r(x, 50f, 88f, 90f, s(ink), 18f, name = "Tile"),
                    t(x, 56f, 88f, 54f, 42f, cd(e, f), wt = 600, col = WHITE, font = "spacegrotesk", name = word),
                    t(x, 110f, 88f, 20f, 12f, P(word), wt = 500, col = 0x99FFFFFF, font = "spacegrotesk", name = "Label"),
                )
            }
        },
        co("days", "Days to go", 2, 2) { e ->
            listOf(
                r(0f, 0f, 160f, 160f, lin(0xFFFF7A59, 0xFFE8466E, 45f), 30f, name = "Card"),
                t(12f, 14f, 136f, 80f, 72f, cd(e, CountdownField.Days), wt = 700, col = WHITE, font = "outfit", name = "Days"),
                t(12f, 92f, 136f, 18f, 13f, P("days to"), wt = 500, col = 0xD9FFFFFF, font = "outfit"),
                t(12f, 110f, 136f, 24f, 18f, cd(e, CountdownField.Name), wt = 600, col = WHITE, font = "outfit", name = "Event"),
                t(12f, 134f, 136f, 16f, 11f, cd(e, CountdownField.When), wt = 500, col = 0xB3FFFFFF, font = "outfit", name = "Date"),
            )
        },
        co("rings", "Countdown rings", 4, 2) { e ->
            val colors = listOf(0xFF8B7CFFL, 0xFF4FD1C5L, 0xFFFFB547L)
            listOf(
                r(0f, 0f, 320f, 160f, s(0xFF12131A), 28f, name = "Card"),
                t(20f, 10f, 170f, 26f, 16f, cd(e, CountdownField.Name), wt = 600, col = WHITE, font = "outfit", al = L, name = "Event"),
                t(170f, 10f, 130f, 26f, 12f, cd(e, CountdownField.When), wt = 500, col = 0x99FFFFFF, font = "outfit", al = R, name = "Date"),
            ) + units.flatMapIndexed { i, (f, word) ->
                val x = 22f + i * 100f
                listOf(
                    gauge("${word.replaceFirstChar { it.uppercase() }} ring", Frame(x, 42f, 76f, 76f), e, f, ProgressStyle.Ring(thickness = 7f), colors[i], 0x22FFFFFF),
                    t(x + 10f, 63f, 56f, 34f, 26f, cd(e, f), wt = 600, col = WHITE, font = "outfit", name = word),
                    t(x - 12f, 124f, 100f, 18f, 12f, P(word), wt = 500, col = colors[i], font = "outfit", name = "Label"),
                )
            }
        },
        co("line", "Countdown line", 4, 1) { e ->
            listOf(
                r(0f, 0f, 320f, 80f, s(WHITE), 24f, name = "Card"),
                t(22f, 12f, 150f, 24f, 16f, cd(e, CountdownField.Name), wt = 600, col = 0xFF16161D, font = "outfit", al = L, name = "Event"),
                t(150f, 10f, 148f, 28f, 20f, cd(e, CountdownField.Left), wt = 600, col = 0xFF5B5BD6, font = "outfit", al = R, name = "Time left"),
                gauge("Days line", Frame(22f, 46f, 276f, 18f), e, CountdownField.Days, ProgressStyle.Line(thickness = 6f, knob = 14f), 0xFF5B5BD6, 0xFFE9E9F2),
            )
        },
    )
}
