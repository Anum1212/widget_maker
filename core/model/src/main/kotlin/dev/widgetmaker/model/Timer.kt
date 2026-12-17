package dev.widgetmaker.model

import kotlinx.serialization.Serializable

/**
 * A widget's own timer. It stores when it ends rather than counting, so it keeps the right time
 * however often the widget is redrawn, and pressing Start again changes nothing.
 */
@Serializable
data class TimerRun(
    /** The time it was set to, in seconds. 0 = not set yet. */
    val setSec: Int = 0,
    /** When it ends, in epoch milliseconds, while it runs. */
    val endsAt: Long? = null,
    /** Time left, in milliseconds, while it is paused. */
    val pausedLeftMs: Long? = null,
) {
    val running: Boolean get() = endsAt != null

    fun leftMs(now: Long): Long = when {
        endsAt != null -> (endsAt - now).coerceAtLeast(0L)
        pausedLeftMs != null -> pausedLeftMs
        else -> setSec * 1000L
    }

    /** Ran all the way down. */
    fun done(now: Long): Boolean = running && leftMs(now) == 0L

    fun start(now: Long): TimerRun = when {
        setSec <= 0 -> this
        done(now) -> reset().start(now)
        running -> this
        else -> TimerRun(setSec, endsAt = now + (pausedLeftMs?.takeIf { it > 0 } ?: setSec * 1000L))
    }

    fun pause(now: Long): TimerRun = if (!running || done(now)) this else TimerRun(setSec, pausedLeftMs = leftMs(now))

    /** The one play/pause button: starts, pauses, resumes, and starts over once it has finished. */
    fun toggle(now: Long): TimerRun = if (running && !done(now)) pause(now) else start(now)

    fun reset(): TimerRun = TimerRun(setSec)

    /** A new time, stopped. Anything past 23:59:59 is cut to it. */
    fun set(sec: Int): TimerRun = TimerRun(sec.coerceIn(0, MAX_SEC))

    companion object {
        const val MAX_SEC = 23 * 3600 + 59 * 60 + 59
        /** The hourglass holds this much sand; a longer timer turns it over. */
        const val GLASS_SEC = 300
        /** How long the hourglass takes to turn over, in milliseconds. */
        const val FLIP_MS = 900L
    }
}

@Serializable
enum class TimerField(val label: String) {
    /** "15:00", or "1:05:00" from an hour up. */
    Left("Time left"),
    /** Whole hours left ("1"). */
    Hours("Hours left"),
    /** Minutes past the hours, two digits ("05"). */
    Minutes("Minutes left"),
    /** Seconds past the minutes, two digits ("09"). */
    Seconds("Seconds left"),
    /** Every minute left as one number ("65"). */
    TotalMinutes("Total minutes left"),
    /** "15m 24s", "1h 5m". */
    Short("Time left, short"),
    /** What it was set to ("25:00"). */
    Set("Set time"),
    /** Ready, Running, Paused or Done. */
    Status("Timer status"),
    /** On while it runs; for rules. */
    Running("Timer running"),
    /** How much has passed, 0 to 100. */
    Progress("Time passed %"),
    /** How much is left, 100 to 0. */
    LeftPercent("Time left %"),
    /** Turns of the hourglass still to come ("2 more turns"), blank on the last. */
    Turns("Hourglass turns left"),
    /** Sand in the glass now, in grains (one per second). */
    Sand("Hourglass sand"),
    /** Grains of [Sand] that have fallen. */
    Fallen("Hourglass sand fallen"),
    /** How far the hourglass has turned over, 0 to 1; 1 when it is not turning. */
    Flip("Hourglass turning"),
}

object Timers {
    private fun two(n: Long) = n.toString().padStart(2, '0')

    fun clock(sec: Long): String = if (sec >= 3600) "${sec / 3600}:${two(sec / 60 % 60)}:${two(sec % 60)}" else "${two(sec / 60)}:${two(sec % 60)}"

    fun resolve(t: TimerRun, field: TimerField, now: Long): DataValue {
        val leftMs = t.leftMs(now)
        // Rounded up, so a fresh 15-minute timer reads 15:00 and it reaches 00:00 only at the end.
        val left = (leftMs + 999) / 1000
        val total = t.setSec.toLong()
        val passed = (total - left).coerceAtLeast(0L)
        val pct = if (total > 0) passed * 100.0 / total else 0.0
        return when (field) {
            TimerField.Left -> DataValue(clock(left), number = left.toDouble())
            TimerField.Hours -> DataValue("${left / 3600}", number = (left / 3600).toDouble())
            TimerField.Minutes -> DataValue(two(left / 60 % 60), number = (left / 60 % 60).toDouble())
            TimerField.Seconds -> DataValue(two(left % 60), number = (left % 60).toDouble())
            TimerField.TotalMinutes -> DataValue("${left / 60}", number = (left / 60).toDouble())
            TimerField.Short -> DataValue(
                when {
                    left >= 3600 -> "${left / 3600}h ${left / 60 % 60}m"
                    left >= 60 -> "${left / 60}m ${two(left % 60)}s"
                    else -> "${left}s"
                },
                number = left.toDouble(),
            )
            TimerField.Set -> DataValue(clock(total), number = total.toDouble())
            TimerField.Status -> DataValue(
                when {
                    t.done(now) -> "Done"
                    t.running -> "Running"
                    t.pausedLeftMs != null -> "Paused"
                    else -> "Ready"
                },
            )
            TimerField.Running -> (t.running && !t.done(now)).let { DataValue(if (it) "On" else "Off", bool = it) }
            TimerField.Progress -> DataValue("${pct.toInt()}%", number = pct)
            TimerField.LeftPercent -> DataValue("${(100 - pct).toInt()}%", number = 100 - pct)
            TimerField.Turns -> glass(t, now).let { g ->
                val more = g.glasses - 1 - g.index
                DataValue(if (more <= 0) "" else if (more == 1) "1 more turn" else "$more more turns", number = more.toDouble())
            }
            TimerField.Sand -> glass(t, now).let { DataValue("${it.sand}", number = it.sand.toDouble()) }
            TimerField.Fallen -> glass(t, now).let { DataValue("${it.fallen}", number = it.fallen.toDouble()) }
            TimerField.Flip -> glass(t, now).let { DataValue("${it.flip}", number = it.flip.toDouble()) }
        }
    }

    /** Which glass of sand is running, how much sand it holds, how much has fallen, and how far it has turned over. */
    data class Glass(val index: Int, val glasses: Int, val sand: Int, val fallen: Int, val flip: Float)

    fun glass(t: TimerRun, now: Long): Glass {
        val g = TimerRun.GLASS_SEC
        val total = t.setSec
        // Not set yet: a full glass waiting to start.
        if (total <= 0) return Glass(0, 1, g, 0, 1f)
        val glasses = (total + g - 1) / g
        val passedMs = (total * 1000L - t.leftMs(now)).coerceIn(0L, total * 1000L)
        val index = (passedMs / (g * 1000L)).toInt().coerceAtMost(glasses - 1)
        val sand = minOf(g, total - index * g)
        val intoGlass = passedMs - index * g * 1000L
        val fallen = (intoGlass / 1000L).toInt().coerceIn(0, sand)
        // A new glass begins by turning the hourglass over.
        val flip = if (index > 0 && intoGlass < TimerRun.FLIP_MS) intoGlass.toFloat() / TimerRun.FLIP_MS else 1f
        return Glass(index, glasses, sand, fallen, flip)
    }
}

/** Live data plus a widget's timer. Times come from the clock when asked, so a running timer is always current. */
class TimerSnapshot(private val base: DataSnapshot, private val timer: TimerRun, private val clock: () -> Long = System::currentTimeMillis) : DataSnapshot {
    override fun resolve(ref: DataRef): DataValue = if (ref is DataRef.Timer) Timers.resolve(timer, ref.field, clock()) else base.resolve(ref)
    override fun equals(other: Any?) = other is TimerSnapshot && other.base == base && other.timer == timer
    override fun hashCode() = base.hashCode() * 31 + timer.hashCode()
}

fun DataSnapshot.withTimer(timer: TimerRun?): DataSnapshot = if (timer == null) this else TimerSnapshot(this, timer)

/** What the play, reset and setup buttons on a timer widget do. */
@Serializable
enum class TimerCommand { Toggle, Reset, Setup }

