package dev.widgetmaker.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GaugeTest {
    private fun all(l: List<Layer>): List<Layer> = l.flatMap { if (it is Layer.Group) listOf(it) + all(it.children) else listOf(it) }
    private fun gauge(key: String) = Templates.gallery.first { it.key == key }

    @Test fun thirtyGauges() {
        val g = Templates.gallery.filter(Gauge::isGauge)
        assertEquals(30, g.size)
        assertEquals(10, g.count { it.key.startsWith("ga_line_") })
        assertEquals(10, g.count { it.key.startsWith("ga_circle_") })
        assertEquals(10, g.count { it.key.startsWith("ga_half_") })
    }

    @Test fun pointsEverythingAtRam() {
        val p = Gauge.retarget(gauge("ga_circle_plain").build(), GaugeSource.Battery, GaugeSource.Ram)
        val layers = all(p.layers)
        val bar = layers.filterIsInstance<Layer.Progress>().single()
        assertEquals(DataRef.Device(DeviceField.RamPercent), bar.source)
        assertTrue(layers.filterIsInstance<Layer.Text>().any { t -> t.content.any { it == TextSegment.Chip(DataRef.Device(DeviceField.RamPercent)) } })
        assertTrue(layers.filterIsInstance<Layer.Text>().any { t -> t.content.any { it == TextSegment.Plain("RAM") } })
        assertEquals("memory", layers.filterIsInstance<Layer.Icon>().single().icon)
    }

    @Test fun mobileDataFillsByPlanAndShowsGb() {
        val p = Gauge.retarget(gauge("ga_circle_plain").build(), GaugeSource.Battery, GaugeSource.MobileData)
        val layers = all(p.layers)
        assertEquals(DataRef.Device(DeviceField.MobileDataPercent), layers.filterIsInstance<Layer.Progress>().single().source)
        val chips = layers.filterIsInstance<Layer.Text>().flatMap { it.content }.filterIsInstance<TextSegment.Chip>().map { it.data }
        assertTrue(DataRef.Device(DeviceField.MobileDataUsed) in chips)
        assertTrue(DataRef.Device(DeviceField.MobileDataPercent) !in chips)
        assertTrue(p.layers.all { it.tapAction == TapAction.DataPlan })
        // And on to Wi-Fi, then back to the battery: the number follows and the plan tap goes away.
        val back = Gauge.retarget(Gauge.retarget(p, GaugeSource.MobileData, GaugeSource.WifiData), GaugeSource.WifiData, GaugeSource.Battery)
        val backChips = all(back.layers).filterIsInstance<Layer.Text>().flatMap { it.content }.filterIsInstance<TextSegment.Chip>().map { it.data }
        assertTrue(DataRef.Battery(BatteryField.Percent) in backChips)
        assertTrue(back.layers.none { it.tapAction == TapAction.DataPlan })
    }

    @Test fun levelColorsFlipForRam() {
        val p = Gauge.retarget(gauge("ga_line_dashed").build(), GaugeSource.Battery, GaugeSource.Ram)
        val bar = all(p.layers).filterIsInstance<Layer.Progress>().single()
        // Low RAM use is good: green below 40 %, red above 75 %.
        assertEquals(Fill.Solid(Argb.hex(Gauge.GREEN)), bar.fill)
        val top = bar.rules.first { it.id == "lvl-top" }
        assertEquals(listOf(Effect.SetFill(Fill.Solid(Argb.hex(Gauge.RED)))), top.effects)
        assertEquals(DataRef.Device(DeviceField.RamPercent), (top.condition as Condition.Compare).data)
    }

    @Test fun levelsByBattery() {
        val bar = all(gauge("ga_line_blocks").build().layers).filterIsInstance<Layer.Progress>().single()
        fun color(pct: Double) = (RuleEngine.apply(bar, snap(pct)) as Layer.Progress).fill
        assertEquals(Fill.Solid(Argb.hex(Gauge.RED)), color(20.0))
        assertEquals(Fill.Solid(Argb.hex(Gauge.ORANGE)), color(50.0))
        assertEquals(Fill.Solid(Argb.hex(Gauge.GREEN)), color(90.0))
    }

    @Test fun phoneHeatScalesThresholds() {
        val p = Gauge.retarget(gauge("ga_half_dashed").build(), GaugeSource.Battery, GaugeSource.PhoneTemp)
        val bar = all(p.layers).filterIsInstance<Layer.Progress>().single()
        assertEquals(20f, bar.min); assertEquals(50f, bar.max)
        val mid = bar.rules.first { it.id == "lvl-mid" }.condition as Condition.Compare
        assertEquals(32.0, (mid.value as Operand.Number).value, 0.01)
    }

    private fun snap(pct: Double) = object : DataSnapshot {
        override fun resolve(ref: DataRef) = if (ref is DataRef.Battery) DataValue("${pct.toInt()}%", number = pct) else DataValue("")
    }
}
