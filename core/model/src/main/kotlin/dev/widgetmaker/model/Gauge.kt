package dev.widgetmaker.model

/**
 * What a gauge can show. Gauge designs are drawn for the battery; picking one of these when the
 * design is added points the gauge, its number, its label and its icon at that value instead.
 */
enum class GaugeSource(
    val label: String,
    val ref: DataRef,
    val min: Float,
    val max: Float,
    val icon: String,
    /** Battery: more is good. RAM, storage, heat: more is bad, so the level colors flip. */
    val higherIsBetter: Boolean,
    /** What the number reads, when it differs from what fills the gauge (data: GB used, while the gauge fills by share of the plan). */
    val shows: DataRef? = null,
    /** What a tap on the widget does (data gauges open the plan popup). */
    val tap: TapAction? = null,
) {
    Battery("Battery", DataRef.Battery(BatteryField.Percent), 0f, 100f, "battery", true),
    Ram("RAM", DataRef.Device(DeviceField.RamPercent), 0f, 100f, "memory", false),
    Storage("Storage", DataRef.Device(DeviceField.StoragePercent), 0f, 100f, "storage", false),
    Earbuds("Earbuds", DataRef.Device(DeviceField.BtBattery), 0f, 100f, "headphones", true),
    PhoneTemp("Phone heat", DataRef.Device(DeviceField.PhoneTemp), 20f, 50f, "thermometer", false),
    MediaVolume("Media volume", DataRef.Device(DeviceField.MediaVolume), 0f, 100f, "volume_up", true),
    RingVolume("Ring volume", DataRef.Device(DeviceField.RingVolume), 0f, 100f, "bell", true),
    Brightness("Brightness", DataRef.Device(DeviceField.Brightness), 0f, 100f, "brightness", true),
    Daylight("Daylight", DataRef.Sun(SunField.DayProgress), 0f, 100f, "sun", true),
    MobileData("Mobile data", DataRef.Device(DeviceField.MobileDataPercent), 0f, 100f, "data", false, DataRef.Device(DeviceField.MobileDataUsed), TapAction.DataPlan),
    WifiData("Wi-Fi data", DataRef.Device(DeviceField.WifiDataPercent), 0f, 100f, "wifi", false, DataRef.Device(DeviceField.WifiDataUsed), TapAction.DataPlan),
    Water("Water", DataRef.Device(DeviceField.WaterPercent), 0f, 100f, "drop", true, DataRef.Device(DeviceField.WaterDrunk), TapAction.WaterPlan),
    ScreenTime("Screen time", DataRef.Device(DeviceField.ScreenShare), 0f, 100f, "hourglass", false, DataRef.ScreenTime, TapAction.OpenSystem(SystemTarget.ScreenTime));

    val target: GaugeTarget get() = GaugeTarget(label, ref, min, max, icon, higherIsBetter, chip = shows, tap = tap)

    val hint: String
        get() = when (this) {
            Battery -> "Phone battery left"
            Ram -> "Memory in use"
            Storage -> "Space in use"
            Earbuds -> "Battery of connected earbuds or headphones"
            PhoneTemp -> "How warm the phone is, 20 to 50 °C"
            Daylight -> "How much of today's daylight has passed"
            MediaVolume -> "Music and video volume"
            RingVolume -> "Ringtone volume"
            Brightness -> "Screen brightness"
            MobileData -> "SIM data used out of your plan. Tap the widget to set the plan or reset it"
            WifiData -> "Wi-Fi data used. Tap the widget to reset it or set when the gauge is full"
            Water -> "Water you drank today. Tap the widget to log a glass, set your goal or set reminders"
            ScreenTime -> "Time on your phone today. The gauge fills by its share of the day so far"
        }

    companion object {
        fun of(ref: DataRef): GaugeSource? = entries.firstOrNull { it.ref == ref }
    }
}

/** Everything a gauge design needs to show one value: what it reads, its range, its name and icon. */
data class GaugeTarget(
    val label: String,
    val ref: DataRef,
    val min: Float,
    val max: Float,
    val icon: String,
    val higherIsBetter: Boolean,
    /** Put after the number ("d" for days). */
    val suffix: String = "",
    /** Shown in place of the label text, when the name is itself live (a countdown's event). */
    val labelChip: TextSegment? = null,
    /** What the number shows, when not [ref]. */
    val chip: DataRef? = null,
    /** Put on the widget when it has no tap of its own. */
    val tap: TapAction? = null,
)

object Gauge {
    const val PACK = "Gauges"
    private const val MID = "lvl-mid"
    private const val TOP = "lvl-top"

    const val GREEN = 0xFF34C759L
    const val ORANGE = 0xFFFF9F0AL
    const val RED = 0xFFFF3B30L

    fun isGauge(t: Template) = t.pack == PACK

    /**
     * Traffic-light colors as two rules: from 40 % of the range it turns [mid], above 75 % [top].
     * The layer's own fill is the color below 40 %. For a battery that is red / orange / green.
     */
    fun levelRules(src: GaugeSource, mid: Long = ORANGE, top: Long = GREEN): List<VisualRule> = levelRules(src.target, mid, top)

    fun levelRules(src: GaugeTarget, mid: Long = ORANGE, top: Long = GREEN): List<VisualRule> {
        fun at(p: Float) = (src.min + (src.max - src.min) * p).toDouble()
        return listOf(
            VisualRule(MID, Condition.Compare(src.ref, CompareOp.GreaterOrEqual, Operand.Number(at(0.40f))), listOf(Effect.SetFill(Fill.Solid(Argb.hex(mid))))),
            VisualRule(TOP, Condition.Compare(src.ref, CompareOp.Greater, Operand.Number(at(0.75f))), listOf(Effect.SetFill(Fill.Solid(Argb.hex(top))))),
        )
    }

    fun retarget(project: WidgetProject, from: GaugeSource, to: GaugeSource): WidgetProject = retarget(project, from.target, to.target)
    fun retargetLayer(l: Layer, from: GaugeSource, to: GaugeSource): Layer = retargetLayer(l, from.target, to.target)

    /** A gauge counting down to [event] in days, hours or minutes. */
    fun countdown(event: CountdownEvent, field: CountdownField, now: java.time.LocalDateTime = java.time.LocalDateTime.now()): GaugeTarget {
        val (lo, hi) = Countdowns.range(field, event, now)
        val suffix = when (field) { CountdownField.Days -> "d"; CountdownField.Hours -> "h"; CountdownField.Minutes -> "m"; else -> "" }
        return GaugeTarget(event.name, DataRef.Countdown(event, field), lo, hi, "hourglass", true, suffix, TextSegment.Chip(DataRef.Countdown(event, CountdownField.Name)))
    }

    /** Points every part of [project] that shows [from] at [to]: gauges, numbers, labels, icons, color rules. */
    fun retarget(project: WidgetProject, from: GaugeTarget, to: GaugeTarget): WidgetProject {
        if (from == to) return project
        val flip = from.higherIsBetter != to.higherIsBetter
        val layers = project.layers.map { retarget(it, from, to, flip) }
            .map { l -> if (to.tap != null && (l.tapAction == null || l.tapAction == from.tap)) l.withTapAction(to.tap) else if (from.tap != null && l.tapAction == from.tap) l.withTapAction(null) else l }
        return project.copy(name = project.name.replace(from.label, to.label), layers = layers)
    }

    /** One layer (and its children): what [retarget] does to a whole design. */
    fun retargetLayer(l: Layer, from: GaugeTarget, to: GaugeTarget): Layer = retarget(l, from, to, from.higherIsBetter != to.higherIsBetter)

    private fun retarget(l: Layer, from: GaugeTarget, to: GaugeTarget, flip: Boolean): Layer {
        // Level rules swap their low and high colors when "more" turns from good to bad.
        val top = l.rules.firstOrNull { it.id == TOP }
        val topFill = (top?.effects?.firstOrNull() as? Effect.SetFill)?.fill
        fun lowSwap(f: Fill): Fill = if (flip && topFill != null) topFill else f
        val rules = l.rules.map { r ->
            val moved = r.copy(condition = move(r.condition, from, to))
            if (flip && r.id == TOP) moved.copy(effects = listOf(Effect.SetFill(baseFill(l) ?: return@map moved))) else moved
        }
        val out: Layer = when (l) {
            is Layer.Progress -> if (l.source == from.ref) l.copy(source = to.ref, min = to.min, max = to.max, fill = lowSwap(l.fill)) else l
            is Layer.Text -> l.copy(
                content = l.content.map { seg ->
                    when (seg) {
                        is TextSegment.Chip -> if (seg.data == from.ref || seg.data == from.chip) listOf(TextSegment.Chip(to.chip ?: to.ref)) + to.suffix.takeIf { it.isNotEmpty() }?.let { listOf(TextSegment.Plain(it)) }.orEmpty() else listOf(seg)
                        is TextSegment.Plain -> if (!seg.text.equals(from.label, ignoreCase = true)) listOf(seg) else listOf(to.labelChip ?: TextSegment.Plain(to.label))
                    }
                }.flatten(),
                style = l.style.copy(fill = if (top != null) lowSwap(l.style.fill) else l.style.fill),
            )
            is Layer.Icon -> if (l.icon == from.icon) l.copy(icon = to.icon, fill = if (top != null) lowSwap(l.fill) else l.fill) else l
            is Layer.Shape -> if (top != null) l.copy(fill = l.fill?.let { lowSwap(it) }) else l
            is Layer.Group -> l.copy(children = l.children.map { retarget(it, from, to, flip) })
            else -> l
        }
        return if (l.rules.isEmpty()) out else out.withRules(rules)
    }

    private fun baseFill(l: Layer): Fill? = when (l) {
        is Layer.Progress -> l.fill
        is Layer.Text -> l.style.fill
        is Layer.Icon -> l.fill
        is Layer.Shape -> l.fill
        else -> null
    }

    private fun move(c: Condition, from: GaugeTarget, to: GaugeTarget): Condition = when (c) {
        is Condition.Compare -> if (c.data != from.ref) c else {
            val v = (c.value as? Operand.Number)?.value
            val scaled = v?.let { to.min + (it - from.min) / (from.max - from.min) * (to.max - to.min) }
            c.copy(data = to.ref, value = scaled?.let { Operand.Number(it) } ?: c.value)
        }
        is Condition.AllOf -> c.copy(conditions = c.conditions.map { move(it, from, to) })
        is Condition.AnyOf -> c.copy(conditions = c.conditions.map { move(it, from, to) })
        is Condition.Not -> c.copy(condition = move(c.condition, from, to))
    }
}

/** Whether [this] layer carries the traffic-light level rules. */
val Layer.hasLevels: Boolean get() = rules.any { it.id == "lvl-mid" || it.id == "lvl-top" }
