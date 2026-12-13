package dev.widgetmaker.model

import kotlinx.serialization.Serializable
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime

/** What a countdown counts to: a name and a local date and time ("2027-01-01T00:00"). */
@Serializable
data class CountdownEvent(val name: String = "New Year", val at: String = "2027-01-01T00:00") {
    val time: LocalDateTime get() = runCatching { LocalDateTime.parse(at) }.getOrElse { LocalDateTime.of(2027, 1, 1, 0, 0) }

    companion object {
        /** New Year's midnight after [today]: the starting event for countdown designs. */
        fun newYear(today: LocalDate = LocalDate.now()) = CountdownEvent("New Year", LocalDateTime.of(today.year + 1, 1, 1, 0, 0).toString())
    }
}

@Serializable
enum class CountdownField(val label: String) {
    /** Whole days left ("18"). */
    Days("Days left"),
    /** Hours past the whole days, 0 to 23 ("05"). */
    Hours("Hours left"),
    /** Minutes past the whole hours, 0 to 59 ("07"). */
    Minutes("Minutes left"),
    /** Everything left, "18d 5h 7m". */
    Left("Time left"),
    /** Every hour left as one number ("437"). */
    TotalHours("Total hours left"),
    /** Every minute left as one number. */
    TotalMinutes("Total minutes left"),
    /** The event's name. */
    Name("Event name"),
    /** When it is, "Fri, 1 Jan". */
    When("Event date"),
}

object Countdowns {
    /** Minutes left until [e], rounded up, never below 0. */
    fun minutesLeft(now: LocalDateTime, e: CountdownEvent): Long {
        val s = Duration.between(now, e.time).seconds
        return if (s <= 0) 0 else (s + 59) / 60
    }

    /** Days left, at least 1: how far a "days" gauge reaches when it is full. */
    fun daysSpan(now: LocalDateTime, e: CountdownEvent): Float = ((minutesLeft(now, e) + 1439) / 1440).coerceAtLeast(1).toFloat()

    fun value(now: LocalDateTime, ref: DataRef.Countdown): DataValue {
        val total = minutesLeft(now, ref.event)
        val d = total / 1440
        val h = (total % 1440) / 60
        val m = total % 60
        return when (ref.field) {
            CountdownField.Days -> DataValue("$d", number = d.toDouble())
            CountdownField.Hours -> DataValue("%02d".format(h), number = h.toDouble())
            CountdownField.Minutes -> DataValue("%02d".format(m), number = m.toDouble())
            CountdownField.TotalHours -> (total / 60).let { DataValue("%,d".format(it), number = it.toDouble()) }
            CountdownField.TotalMinutes -> DataValue("%,d".format(total), number = total.toDouble())
            CountdownField.Left -> DataValue(
                when {
                    total == 0L -> "Now"
                    d > 0 -> "${d}d ${h}h ${m}m"
                    h > 0 -> "${h}h ${m}m"
                    else -> "${m}m"
                },
                number = total.toDouble(),
            )
            CountdownField.Name -> DataValue(ref.event.name)
            CountdownField.When -> DataValue(DataFormat.dateTime(ref.event.time, "EEE, d MMM"))
        }
    }

    /** Every countdown event used in [project], first one first. */
    fun events(project: WidgetProject): List<CountdownEvent> = DataUsage.refs(project).filterIsInstance<DataRef.Countdown>().map { it.event }.distinct()

    /**
     * Points everything in [project] that counts to [from] at [to]: chips, gauges, rules.
     * A days gauge is stretched so it starts full from [now].
     */
    fun move(project: WidgetProject, from: CountdownEvent, to: CountdownEvent, now: LocalDateTime = LocalDateTime.now()): WidgetProject =
        if (from == to) project else project.copy(layers = project.layers.map { move(it, from, to, now) })

    fun move(l: Layer, from: CountdownEvent, to: CountdownEvent, now: LocalDateTime): Layer {
        fun ref(r: DataRef) = if (r is DataRef.Countdown && r.event == from) r.copy(event = to) else r
        val out = when (l) {
            is Layer.Text -> l.copy(content = l.content.map { s -> if (s is TextSegment.Chip) TextSegment.Chip(ref(s.data)) else s })
            is Layer.Progress -> {
                val src = ref(l.source)
                if (src == l.source) l
                else l.copy(source = src, max = if ((src as DataRef.Countdown).field == CountdownField.Days) daysSpan(now, to) else l.max)
            }
            is Layer.Group -> l.copy(children = l.children.map { move(it, from, to, now) })
            else -> l
        }
        if (l.rules.isEmpty()) return out
        fun cond(c: Condition): Condition = when (c) {
            is Condition.Compare -> c.copy(data = ref(c.data))
            is Condition.AllOf -> c.copy(conditions = c.conditions.map(::cond))
            is Condition.AnyOf -> c.copy(conditions = c.conditions.map(::cond))
            is Condition.Not -> c.copy(condition = cond(c.condition))
        }
        return out.withRules(l.rules.map { it.copy(condition = cond(it.condition)) })
    }

    /** Gauge range for a countdown [field]: days run from the time left now, hours over a day, minutes over an hour. */
    fun range(field: CountdownField, event: CountdownEvent, now: LocalDateTime = LocalDateTime.now()): Pair<Float, Float> = when (field) {
        CountdownField.Days -> 0f to daysSpan(now, event)
        CountdownField.Hours -> 0f to 24f
        CountdownField.Minutes -> 0f to 60f
        else -> 0f to 100f
    }
}

/** The countdown events these segments count to. */
fun List<TextSegment>.countdownEvents(): List<CountdownEvent> =
    filterIsInstance<TextSegment.Chip>().mapNotNull { (it.data as? DataRef.Countdown)?.event }.distinct()
