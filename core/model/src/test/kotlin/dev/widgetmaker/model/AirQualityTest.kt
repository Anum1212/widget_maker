package dev.widgetmaker.model

import org.junit.Test
import org.junit.Assert.assertEquals

class AirQualityTest {
    @Test
    fun aqiBandsFollowUsThresholds() {
        assertEquals(AqiBand.Good, AqiBand.of(0))
        assertEquals(AqiBand.Good, AqiBand.of(50))
        assertEquals(AqiBand.Moderate, AqiBand.of(51))
        assertEquals(AqiBand.Sensitive, AqiBand.of(150))
        assertEquals(AqiBand.Unhealthy, AqiBand.of(185))
        assertEquals(AqiBand.VeryUnhealthy, AqiBand.of(300))
        assertEquals(AqiBand.Hazardous, AqiBand.of(301))
        assertEquals(AqiBand.Hazardous, AqiBand.of(999))
    }

    @Test
    fun aqiPillTurnsTheBandColor() {
        val pill = Elements.aqiPill()
        val shape = pill.children.first() as Layer.Shape
        val data = DataSnapshot { ref -> if (ref == DataRef.Weather(WeatherField.Aqi)) DataValue("185", number = 185.0) else DataValue("") }
        assertEquals(Fill.Solid(Argb.hex(AqiBand.Unhealthy.color)), (RuleEngine.apply(shape, data) as Layer.Shape).fill)
        val missing = DataSnapshot { DataValue.Missing }
        assertEquals(shape.fill, (RuleEngine.apply(shape, missing) as Layer.Shape).fill)
    }
}
