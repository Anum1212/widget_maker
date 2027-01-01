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

/** Adds up screen time from the phone's log of apps coming to the front and leaving it. Times are in milliseconds. */
object ScreenUse {
    /** [Open]: an app's screen came to the front. [Pause] and [Stop]: it left. [Off]: the display went off or the phone shut down. */
    enum class Kind { Open, Pause, Stop, Off }

    class Event(val at: Long, val kind: Kind, val app: String = "", val screen: String = "")

    /** One stretch of [app] being in front. */
    data class Span(val app: String, val from: Long, val to: Long)

    /** The stretches in [events] (oldest first). An app still in front at the end counts up to [until]. */
    fun spans(events: List<Event>, until: Long): List<Span> {
        val out = mutableListOf<Span>()
        val since = HashMap<String, Long>()
        val front = HashMap<String, MutableSet<String>>()
        // Each pause is normally followed by a stop. That late stop must not close the same kind of
        // screen opened in between; a stop with no pause before it (the app crashed) does close it.
        val stopsDue = HashMap<String, Int>()
        fun close(app: String, at: Long) {
            val from = since.remove(app) ?: return
            front.remove(app)
            if (at > from) out += Span(app, from, at)
        }
        for (e in events) {
            val key = "${e.app}/${e.screen}"
            fun leave() { front[e.app]?.let { it.remove(e.screen); if (it.isEmpty()) close(e.app, e.at) } }
            when (e.kind) {
                Kind.Open -> { since.putIfAbsent(e.app, e.at); front.getOrPut(e.app) { mutableSetOf() } += e.screen }
                Kind.Pause -> { leave(); stopsDue[key] = (stopsDue[key] ?: 0) + 1 }
                Kind.Stop -> { val due = stopsDue[key] ?: 0; if (due > 0) stopsDue[key] = due - 1 else leave() }
                Kind.Off -> { since.keys.toList().forEach { close(it, e.at) }; stopsDue.clear() }
            }
        }
        since.keys.toList().forEach { close(it, until) }
        return out
    }

    /** How long each app was in front between [from] and [to]. */
    fun byApp(spans: List<Span>, from: Long, to: Long): Map<String, Long> {
        val out = HashMap<String, Long>()
        for (p in spans) {
            val ms = minOf(p.to, to) - maxOf(p.from, from)
            if (ms > 0) out[p.app] = (out[p.app] ?: 0L) + ms
        }
        return out
    }

    /** "32m less than yesterday". Both are minutes up to the same time of day. */
    fun change(today: Long, yesterday: Long): String = when {
        today == yesterday -> "Same as yesterday"
        today < yesterday -> "${AlarmFormat.hoursMinutes(yesterday - today)} less than yesterday"
        else -> "${AlarmFormat.hoursMinutes(today - yesterday)} more than yesterday"
    }

    /** Bar heights, 0 to 100, with the longest day full. A day without a count is null and stays empty. */
    fun bars(days: List<Long?>): List<Double> {
        val top = days.maxOfOrNull { it ?: 0L } ?: 0L
        return days.map { if (top <= 0L) 0.0 else (it ?: 0L) * 100.0 / top }
    }

    /** The week's bars, oldest first; the last one is today. */
    val week = listOf(
        DeviceField.ScreenBar1, DeviceField.ScreenBar2, DeviceField.ScreenBar3, DeviceField.ScreenBar4,
        DeviceField.ScreenBar5, DeviceField.ScreenBar6, DeviceField.ScreenBar7,
    )
}

/** The Screen time set: today's total, the week, the apps behind it and unlocks. One thing in front on each. */
internal object ScreenTimeSet {
    const val PACK = "Screen time"
    private const val INK = 0xFF101213L
    private const val SOFT = 0xFF4E565AL
    private const val CARD = 0xF014161BL
    private const val DIM = 0x99FFFFFFL
    private const val TRACK = 0x22FFFFFFL
    private const val BLUE = 0xFF3F7BFFL
    private const val CYAN = 0xFF3EC3E6L
    private const val GREEN = 0xFF4FDB8EL
    private const val REST = 0xFFA9B3BEL
    private const val NONE = 0x00000000L

    /** Tapping opens the phone's own screen time page, or usage access while that is off. */
    private val open = TapAction.OpenSystem(SystemTarget.ScreenTime)

    private fun st(key: String, title: String, cols: Int, rows: Int, prefix: String = "st", build: () -> List<Layer>) =
        MixKit.Design(key, title, cols, rows, emptySet(), pack = PACK, keyPrefix = prefix) { build().map { it.withTapAction(open) } }

    private fun dv(f: DeviceField) = TextSegment.Chip(DataRef.Device(f))
    private val total = TextSegment.Chip(DataRef.ScreenTime)

    private fun light(w: Float, h: Float, round: Float = 28f) = r(0f, 0f, w, h, lin(0xE6EEF3F1, 0xE6C7E08F, 90f), round, name = "Card")
    private fun dark(w: Float, h: Float, round: Float = 28f) = r(0f, 0f, w, h, s(CARD), round, name = "Card")

    private fun ring(f: DeviceField, col: Long, track: Long, style: ProgressStyle.Ring) = Layer.Progress(
        id = newId(), name = "${f.label} ring", frame = Frame(20f, 20f, 120f, 120f), source = DataRef.Device(f),
        fill = s(col), track = s(track), style = style,
    )

    val designs = listOf(
        // Keeps the key it had in the Phone set.
        st("screen_apps", "Screen time and top apps", 3, 3, prefix = "ph") {
            // Stacked rings, all from 12 o'clock: the top three, then the top two, then the first, make one donut.
            fun arc(f: DeviceField, col: Long, track: Long) = Layer.Progress(
                id = newId(), name = "${f.label} arc", frame = Frame(134f, 118f, 94f, 94f), source = DataRef.Device(f),
                fill = s(col), track = s(track), style = ProgressStyle.Ring(thickness = 20f, roundCaps = false),
            )
            fun legend(y: Float, col: Long, name: DeviceField) = listOf(
                r(22f, y + 4f, 6f, 20f, s(col), 2f, name = "Key"),
                t(36f, y, 92f, 28f, 15f, dv(name), wt = 600, col = INK, font = "outfit", al = L, name = name.label),
            )
            listOf(
                light(240f, 240f, 36f),
                t(22f, 22f, 196f, 24f, 18f, P("Screen time"), wt = 700, col = 0xFF5D6466L, font = "outfit", al = L),
                t(20f, 46f, 204f, 52f, 42f, total, wt = 700, col = INK, font = "outfit", al = L, name = "Screen time"),
                arc(DeviceField.Apps123Share, GREEN, REST),
                arc(DeviceField.Apps12Share, CYAN, NONE),
                arc(DeviceField.App1Share, BLUE, NONE),
            ) + legend(122f, BLUE, DeviceField.App1Name) + legend(156f, CYAN, DeviceField.App2Name) + legend(190f, GREEN, DeviceField.App3Name)
        },
        st("today", "Screen time today", 2, 2) {
            listOf(
                light(160f, 160f),
                t(16f, 16f, 128f, 20f, 14f, P("Screen time"), wt = 600, col = SOFT, font = "outfit", al = L),
                t(16f, 54f, 128f, 46f, 38f, total, wt = 700, col = INK, font = "outfit", al = L, name = "Screen time"),
                t(16f, 122f, 128f, 20f, 12f, dv(DeviceField.ScreenChange), wt = 500, col = SOFT, font = "outfit", al = L, name = "Compared with yesterday"),
            )
        },
        st("week", "Screen time this week", 4, 2) {
            // One group, so the bars and their letters stay together when the widget stretches.
            val bars = ScreenUse.week.flatMapIndexed { i, f ->
                val today = i == 6
                val x = i * 22f
                listOf(
                    Layer.Progress(
                        id = newId(), name = f.label, frame = Frame(x, 0f, 14f, 98f), source = DataRef.Device(f),
                        style = ProgressStyle.Bar(FillDirection.BottomToTop), shape = ShapeSpec.Rectangle(CornerRadii.all(5f)),
                        track = s(0x14FFFFFFL), fill = s(if (today) BLUE else 0x73FFFFFFL),
                    ),
                    t(x - 4f, 104f, 22f, 16f, 11f, MixKit.D(if (today) "EEEEE" else "shift:-${6 - i}d:EEEEE"), wt = if (today) 700 else 500, col = if (today) MixKit.W else DIM, font = "outfit", name = "Day"),
                )
            }
            listOf(
                dark(320f, 160f),
                t(20f, 18f, 110f, 18f, 13f, P("Today"), wt = 500, col = DIM, font = "outfit", al = L),
                t(20f, 38f, 118f, 42f, 34f, total, wt = 600, font = "outfit", al = L, name = "Screen time"),
                t(20f, 104f, 110f, 18f, 13f, P("Daily average"), wt = 500, col = DIM, font = "outfit", al = L),
                t(20f, 122f, 110f, 22f, 16f, dv(DeviceField.ScreenAverage), wt = 600, font = "outfit", al = L, name = "Daily average"),
                Layer.Group(id = newId(), name = "Week", frame = Frame(154f, 20f, 146f, 120f), children = bars),
            )
        },
        st("apps", "Top three apps", 4, 2) {
            fun row(y: Float, col: Long, name: DeviceField, time: DeviceField, share: DeviceField) = listOf(
                t(20f, y, 180f, 22f, 15f, dv(name), wt = 600, font = "outfit", al = L, name = name.label),
                t(210f, y, 90f, 22f, 14f, dv(time), wt = 500, col = DIM, font = "outfit", al = R, name = time.label),
                Layer.Progress(id = newId(), name = share.label, frame = Frame(20f, y + 25f, 280f, 6f), source = DataRef.Device(share), fill = s(col), track = s(TRACK)),
            )
            listOf(dark(320f, 160f)) +
                row(16f, BLUE, DeviceField.App1Name, DeviceField.App1Time, DeviceField.App1Share) +
                row(63f, CYAN, DeviceField.App2Name, DeviceField.App2Time, DeviceField.App2Share) +
                row(110f, GREEN, DeviceField.App3Name, DeviceField.App3Time, DeviceField.App3Share)
        },
        st("bar", "Screen time bar", 4, 1) {
            // Three bars on top of each other, longest first, read as one bar split by app.
            fun part(f: DeviceField, col: Long, track: Long) = Layer.Progress(
                id = newId(), name = "${f.label} part", frame = Frame(20f, 50f, 280f, 14f), source = DataRef.Device(f),
                shape = ShapeSpec.Rectangle(CornerRadii.all(5f)), fill = s(col), track = s(track),
            )
            listOf(
                light(320f, 80f, 26f),
                t(20f, 10f, 130f, 34f, 27f, total, wt = 700, col = INK, font = "outfit", al = L, name = "Screen time"),
                t(160f, 17f, 140f, 22f, 13f, P("Mostly "), dv(DeviceField.App1Name), wt = 500, col = SOFT, font = "outfit", al = R, name = "Most used app"),
                part(DeviceField.Apps123Share, GREEN, REST),
                part(DeviceField.Apps12Share, CYAN, NONE),
                part(DeviceField.App1Share, BLUE, NONE),
            )
        },
        st("top_app", "Most used app", 2, 2) {
            listOf(
                dark(160f, 160f),
                ring(DeviceField.App1Share, BLUE, TRACK, ProgressStyle.Ring(thickness = 11f)),
                t(40f, 56f, 80f, 26f, 18f, dv(DeviceField.App1Name), wt = 600, font = "outfit", name = "Most used app"),
                t(40f, 82f, 80f, 20f, 13f, dv(DeviceField.App1Time), wt = 500, col = DIM, font = "outfit", name = "Time"),
            )
        },
        st("share", "Share of the day", 2, 2) {
            listOf(
                light(160f, 160f),
                ring(DeviceField.ScreenShare, INK, 0x24101213L, ProgressStyle.Ring(thickness = 12f, pattern = ProgressPattern.Dashes, count = 36, roundCaps = false)),
                t(42f, 52f, 76f, 34f, 28f, dv(DeviceField.ScreenShare), wt = 700, col = INK, font = "outfit", name = "Share of today"),
                t(42f, 86f, 76f, 18f, 12f, P("on screen"), wt = 500, col = SOFT, font = "outfit"),
            )
        },
        st("unlocks", "Phone unlocks", 2, 2) {
            listOf(
                r(0f, 0f, 160f, 160f, s(BLUE), 28f, name = "Card"),
                ic("unlock", 16f, 18f, 24f, 24f),
                t(16f, 50f, 128f, 66f, 58f, dv(DeviceField.ScreenUnlocks), wt = 600, font = "outfit", al = L, name = "Unlocks"),
                t(16f, 122f, 128f, 20f, 13f, P("unlocks today"), wt = 500, col = 0xD9FFFFFFL, font = "outfit", al = L),
            )
        },
    )
}
