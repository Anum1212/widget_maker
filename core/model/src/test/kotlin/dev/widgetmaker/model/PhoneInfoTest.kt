package dev.widgetmaker.model

import dev.widgetmaker.model.geometry.Frame
import org.junit.Test
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue

class PhoneInfoTest {
    @Test fun phoneTemperatureConvertsToFahrenheit() {
        val raw = DataValue("34°", number = 34.0)
        assertEquals("34°", DataRef.Device(DeviceField.PhoneTemp).shown(raw).text)
        assertEquals("93°", DataRef.Device(DeviceField.PhoneTemp, TempUnit.Fahrenheit).shown(raw).text)
        // Other fields pass through untouched whatever the unit.
        assertEquals(raw, DataRef.Device(DeviceField.RamUsed, TempUnit.Fahrenheit).shown(raw))
    }

    @Test fun ramAndStorageAreNumbersForBarsAndRules() {
        listOf(DeviceField.RamPercent, DeviceField.StoragePercent, DeviceField.BtBattery, DeviceField.RamUsed, DeviceField.StorageTotal)
            .forEach { assertTrue("${it.name} has a number", it.sample.number != null) }
    }

    @Test fun ramAndTemperatureRedrawEveryMinute() {
        val p = WidgetProject(id = "t", layers = listOf(Layer.Text(id = "a", frame = Frame(0f, 0f, 10f, 10f), content = listOf(TextSegment.Chip(DataRef.Device(DeviceField.RamPercent))))))
        assertEquals(RefreshNeed.Minute, DataUsage.need(p))
        val s = p.copy(layers = listOf(Layer.Text(id = "a", frame = Frame(0f, 0f, 10f, 10f), content = listOf(TextSegment.Chip(DataRef.Device(DeviceField.StorageFree))))))
        assertEquals(RefreshNeed.Hour, DataUsage.need(s))
    }

    @Test fun phoneDesignsAreInTheGallery() {
        val keys = Templates.gallery.map { it.key }
        listOf("ph_ram", "ph_storage", "ph_memory", "ph_temp", "ph_buds", "ph_links", "ph_status").forEach { assertTrue(it, it in keys) }
    }
}
