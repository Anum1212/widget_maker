package dev.widgetmaker.model

import dev.widgetmaker.model.geometry.Affine
import dev.widgetmaker.model.geometry.Rect
import dev.widgetmaker.model.geometry.Vec2
import dev.widgetmaker.model.tree.LayoutEngine
import kotlin.math.max
import kotlin.math.min

/** How a widget design fits a launcher cell area whose shape differs from the design. */
enum class ScaleMode {
    /** Whole design visible and centered. Empty space shows on two sides. */
    Fit,
    /** Fills the whole area, trimming the overflow on two sides. */
    Fill,
    /** Spreads the design out to the area's shape: backgrounds stretch, everything else moves apart. */
    Stretch,
}

/** Where the design lands in a w×h px area: px = offset + designUnit * scale. */
data class Placement(val scale: Float, val offsetX: Float, val offsetY: Float) {
    fun map(r: Rect) = Rect(offsetX + r.left * scale, offsetY + r.top * scale, offsetX + r.right * scale, offsetY + r.bottom * scale)

    companion object {
        fun compute(mode: ScaleMode, designW: Float, designH: Float, w: Float, h: Float): Placement {
            val sx = w / designW
            val sy = h / designH
            val s = if (mode == ScaleMode.Fill) max(sx, sy) else min(sx, sy)
            return Placement(s, (w - designW * s) / 2f, (h - designH * s) / 2f)
        }
    }
}

/** A tappable area on the home screen, in design units. */
data class TapTarget(val layerId: String, val bounds: Rect, val action: TapAction)

object TapTargets {
    /**
     * Visible layers with a tap action, bottom to top, so later targets sit on top.
     * Bounds are the axis-aligned box around each (possibly rotated) layer, clipped to the widget.
     * Rules are applied first, so a layer a rule hides can't be tapped.
     */
    fun collect(project: WidgetProject, data: DataSnapshot): List<TapTarget> {
        val out = mutableListOf<TapTarget>()
        fun walk(layers: List<Layer>, parent: Affine) {
            for (raw in layers) {
                val l = RuleEngine.apply(raw, data)
                if (!l.visible || l.opacity <= 0f) continue
                val world = parent * l.frame.toParent()
                l.tapAction?.let { action ->
                    val pts = listOf(Vec2(0f, 0f), Vec2(l.frame.width, 0f), Vec2(l.frame.width, l.frame.height), Vec2(0f, l.frame.height)).map(world::map)
                    val r = Rect(
                        max(0f, pts.minOf { it.x }), max(0f, pts.minOf { it.y }),
                        min(project.width, pts.maxOf { it.x }), min(project.height, pts.maxOf { it.y }),
                    )
                    if (r.width > 0f && r.height > 0f) out += TapTarget(l.id, r, action)
                }
                if (l is Layer.Group) walk(LayoutEngine.arrange(l), world)
            }
        }
        walk(project.layers, Affine.Identity)
        return out
    }

    /**
     * Taps for layers the designer gave no action, from what they show: a clock opens the alarms,
     * a date the calendar, weather the weather app, a note the notebook. Listed bottom to top,
     * and before [collect]'s targets, so a chosen action always wins where they overlap.
     */
    fun automatic(project: WidgetProject, data: DataSnapshot): List<TapTarget> {
        val out = mutableListOf<TapTarget>()
        fun box(l: Layer, world: Affine): Rect? {
            val pts = listOf(Vec2(0f, 0f), Vec2(l.frame.width, 0f), Vec2(l.frame.width, l.frame.height), Vec2(0f, l.frame.height)).map(world::map)
            val r = Rect(max(0f, pts.minOf { it.x }), max(0f, pts.minOf { it.y }), min(project.width, pts.maxOf { it.x }), min(project.height, pts.maxOf { it.y }))
            return r.takeIf { it.width > 0f && it.height > 0f }
        }
        fun walk(layers: List<Layer>, parent: Affine) {
            for (raw in layers) {
                val l = RuleEngine.apply(raw, data)
                if (!l.visible || l.opacity <= 0f || l.tapAction != null) continue
                val world = parent * l.frame.toParent()
                val action = intent(l)
                when {
                    action != null -> box(l, world)?.let { out += TapTarget(l.id, it, action) }
                    l is Layer.Group -> walk(LayoutEngine.arrange(l), world)
                }
            }
        }
        walk(project.layers, Affine.Identity)
        return out
    }

    /** Where a tap on the widget's empty space goes: what most of it is about, if anything. */
    fun main(project: WidgetProject): TapAction? =
        project.layers.mapNotNull(::intent).groupingBy { it }.eachCount().maxByOrNull { it.value }?.key

    /** What [l] is about, as a tap. A group counts only when everything in it agrees. */
    fun intent(l: Layer): TapAction? = when (l) {
        is Layer.Notes -> TapAction.OpenNote
        is Layer.WordClock -> TapAction.OpenSystem(SystemTarget.Alarms)
        is Layer.MonthGrid -> TapAction.OpenSystem(SystemTarget.CalendarApp)
        is Layer.Group -> if (l.spin != null) TapAction.OpenSystem(SystemTarget.Alarms) else {
            val kids = l.children.map(::intent)
            kids.filterNotNull().distinct().singleOrNull()?.takeIf { l.children.isNotEmpty() }
                ?: fromRefs(l.rules.flatMap { it.condition.refs() })
        }
        else -> fromRefs(contentRefs(l)) ?: fromRefs(l.rules.flatMap { it.condition.refs() })
    }

    private fun contentRefs(l: Layer): List<DataRef> = when (l) {
        is Layer.Text -> l.content.filterIsInstance<TextSegment.Chip>().map { it.data }
        is Layer.Progress -> listOf(l.source)
        else -> emptyList()
    }

    private fun Condition.refs(): List<DataRef> = when (this) {
        is Condition.Compare -> listOf(data)
        is Condition.AllOf -> conditions.flatMap { it.refs() }
        is Condition.AnyOf -> conditions.flatMap { it.refs() }
        is Condition.Not -> condition.refs()
    }

    private fun fromRefs(refs: List<DataRef>): TapAction? {
        fun sys(t: SystemTarget) = TapAction.OpenSystem(t)
        return when {
            refs.isEmpty() -> null
            refs.any { it is DataRef.Calendar } -> sys(SystemTarget.CalendarApp)
            refs.any { it is DataRef.Alarm } -> sys(SystemTarget.Alarms)
            refs.any { it is DataRef.Weather } -> sys(SystemTarget.Weather)
            refs.any { it is DataRef.Battery } -> sys(SystemTarget.Battery)
            refs.any { it is DataRef.Time } -> sys(SystemTarget.Alarms)
            refs.any { it is DataRef.Date } -> sys(SystemTarget.CalendarApp)
            refs.any { it is DataRef.Sun } -> sys(SystemTarget.Weather)
            else -> null
        }
    }
}

/** How often the home-screen widget needs redrawing, from the data it shows. */
enum class RefreshNeed { Minute, Hour, Day, Events }

object DataUsage {
    /** Every data source the project reads: chips, rules and progress layers. */
    fun refs(project: WidgetProject): Set<DataRef> = refs(project.layers)

    /** Every data source [layers] read, including their children. */
    fun refs(layers: List<Layer>): Set<DataRef> {
        val out = mutableSetOf<DataRef>()
        fun cond(c: Condition) {
            when (c) {
                is Condition.Compare -> out += c.data
                is Condition.AllOf -> c.conditions.forEach(::cond)
                is Condition.AnyOf -> c.conditions.forEach(::cond)
                is Condition.Not -> cond(c.condition)
            }
        }
        fun walk(layers: List<Layer>) {
            for (l in layers) {
                l.rules.forEach { cond(it.condition) }
                when (l) {
                    is Layer.Text -> l.content.filterIsInstance<TextSegment.Chip>().forEach { out += it.data }
                    is Layer.Progress -> {
                        out += l.source
                        if (l.style is ProgressStyle.Hourglass) listOf(TimerField.Sand, TimerField.Fallen, TimerField.Flip, TimerField.Running).forEach { out += DataRef.Timer(it) }
                    }
                    is Layer.MonthGrid -> out += DataRef.Date("yyyy-MM-dd")
                    is Layer.WordClock -> out += DataRef.Time("HH:mm")
                    // Album art changes with the song, so redraw when the song does.
                    is Layer.Image -> if (l.live == LiveImage.AlbumArt) listOf(MediaField.Title, MediaField.Artist, MediaField.Album).forEach { out += DataRef.NowPlaying(it) }
                    is Layer.Group -> { if (l.spin != null) out += DataRef.Time("HH:mm", l.spinZone); walk(l.children) }
                    else -> Unit
                }
            }
        }
        walk(layers)
        return out
    }

    /** Device values that drift by themselves and are worth a redraw each minute, or each hour. */
    private val LiveDevice = setOf(DeviceField.RamUsed, DeviceField.RamFree, DeviceField.RamPercent, DeviceField.PhoneTemp, DeviceField.BtBattery, DeviceField.MediaVolume, DeviceField.RingVolume, DeviceField.Brightness,
        DeviceField.MobileDataUsed, DeviceField.MobileDataLeft, DeviceField.MobileDataPercent, DeviceField.WifiDataUsed, DeviceField.WifiDataPercent)
    private val SlowDevice = setOf(DeviceField.StorageUsed, DeviceField.StorageFree, DeviceField.StoragePercent,
        DeviceField.App1Name, DeviceField.App1Time, DeviceField.App1Share, DeviceField.App2Name, DeviceField.App2Time, DeviceField.App2Share,
        DeviceField.App3Name, DeviceField.App3Time, DeviceField.App3Share, DeviceField.Apps12Share, DeviceField.Apps123Share,
        DeviceField.ScreenChange, DeviceField.ScreenAverage, DeviceField.ScreenShare, DeviceField.ScreenUnlocks,
        DeviceField.ScreenBar1, DeviceField.ScreenBar2, DeviceField.ScreenBar3, DeviceField.ScreenBar4, DeviceField.ScreenBar5, DeviceField.ScreenBar6, DeviceField.ScreenBar7,
        // Drinks and reminders redraw by themselves; the hourly one is for the fresh start at midnight.
        DeviceField.WaterDrunk, DeviceField.WaterLeft, DeviceField.WaterPercent, DeviceField.WaterNext, DeviceField.WaterCups)

    /** Fields that move every second while a song plays: the widget ticks for these while the screen is on. */
    val LiveMedia = setOf(MediaField.Position, MediaField.Progress, MediaField.Remaining, MediaField.Lyric, MediaField.LyricOrArtist)

    /** True when [project] shows the song's time, progress or lyrics. */
    fun ticksWithMedia(project: WidgetProject): Boolean = refs(project).any { it is DataRef.NowPlaying && it.field in LiveMedia }

    /** True when [project] shows lyrics, so they're worth looking up. */
    fun showsLyrics(project: WidgetProject): Boolean = refs(project).any { it is DataRef.NowPlaying && (it.field == MediaField.Lyric || it.field == MediaField.LyricOrArtist) }

    /**
     * The fastest clock-driven redraw the widget needs. Battery, media and weather are pushed by
     * events instead. Seconds aren't possible on the home screen, so they count as minutes.
     */
    fun need(project: WidgetProject): RefreshNeed {
        val refs = refs(project)
        return when {
            refs.any { it is DataRef.Time && (it.pattern.contains('m') || it.pattern.contains('s')) } -> RefreshNeed.Minute
            refs.any { it is DataRef.Calendar && (it.field == CalendarField.When || it.field == CalendarField.MinutesUntil) } -> RefreshNeed.Minute
            refs.any { (it is DataRef.Sun && it.field in setOf(SunField.DaylightLeft, SunField.DayProgress, SunField.IsDay)) || (it is DataRef.Alarm && it.field == AlarmField.When) } -> RefreshNeed.Minute
            refs.any { it is DataRef.Device && it.field in LiveDevice } -> RefreshNeed.Minute
            refs.any { it is DataRef.Countdown } -> RefreshNeed.Minute
            refs.any { it is DataRef.Sun || it is DataRef.Alarm || it == DataRef.ScreenTime || (it is DataRef.Device && it.field in SlowDevice) } -> RefreshNeed.Hour
            refs.any { it is DataRef.Time } -> RefreshNeed.Hour
            refs.any { it is DataRef.Date || it is DataRef.Calendar } -> RefreshNeed.Day
            refs.any { it is DataRef.Device && (it.field == DeviceField.FactText || it.field == DeviceField.FactCreature) } -> RefreshNeed.Day
            else -> RefreshNeed.Events
        }
    }

    /**
     * What the widget would show right now. If this hasn't changed since the last draw, the
     * redraw can be skipped. (Data classes make `equals` meaningful.)
     */
    fun signature(project: WidgetProject, data: DataSnapshot): List<Any> =
        listOf(project) + refs(project).sortedBy { it.toString() }.map { data.resolve(it) }

    /** Every on/off switch in the project: from "Switch on/off" tap actions and saved state. */
    fun toggleKeys(project: WidgetProject): List<String> {
        val keys = linkedSetOf<String>()
        fun walk(layers: List<Layer>) {
            for (l in layers) {
                (l.tapAction as? TapAction.ToggleState)?.let { keys += it.key }
                if (l is Layer.Group) walk(l.children)
            }
        }
        walk(project.layers)
        keys += project.state.keys
        return keys.toList()
    }
}
