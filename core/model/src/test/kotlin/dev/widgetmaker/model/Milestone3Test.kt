package dev.widgetmaker.model

import dev.widgetmaker.model.geometry.Frame
import dev.widgetmaker.model.serialization.WidgetJson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import java.time.LocalDateTime
import java.util.Locale

class Milestone3Test {
    companion object {
        @JvmStatic @BeforeClass fun locale() = Locale.setDefault(Locale.US)
    }

    @Test fun twelveHourClockWithAmPm() {
        assertEquals("12:30 PM", SampleData.resolve(DataRef.Time("h:mm a")).text)
        assertEquals("PM", SampleData.resolve(DataRef.Time("a")).text)
        assertEquals("12:30", SampleData.resolve(DataRef.Time("HH:mm")).text)
        val evening = DataFormat.time(LocalDateTime.of(2026, 11, 25, 18, 5), DataRef.Time("h:mm a"))
        assertEquals("6:05 PM", evening.text)
        assertEquals(18.0833, evening.number!!, 1e-3)
        assertTrue(DataRef.Time("h:mm a").is12Hour)
        assertFalse(DataRef.Time("HH:mm").is12Hour)
        assertEquals("Time 12h", DataRef.Time("h:mm a").label)
    }

    @Test fun temperatureUnits() {
        assertEquals("24°", SampleData.resolve(DataRef.Weather(WeatherField.Temperature, TempUnit.Celsius)).text)
        val f = SampleData.resolve(DataRef.Weather(WeatherField.Temperature, TempUnit.Fahrenheit))
        assertEquals("75°", f.text)
        assertEquals(75.0, f.number!!, 0.0)
    }

    @Test fun relativeEventTimes() {
        val now = LocalDateTime.of(2026, 11, 25, 12, 30)
        assertEquals("in 25 min", DataFormat.relative(now, now.plusMinutes(25), false))
        assertEquals("in 3 h", DataFormat.relative(now, now.plusHours(3), false))
        assertEquals("Tomorrow 9:00 AM", DataFormat.relative(now, LocalDateTime.of(2026, 11, 26, 9, 0), false))
        assertEquals("Now", DataFormat.relative(now, now.minusMinutes(5), false))
    }

    @Test fun previewOverridesMakeRulesFire() {
        val rule = VisualRule("r", Condition.Compare(DataRef.Battery(), CompareOp.Less, Operand.Number(20.0)), listOf(Effect.SetOpacity(0.3f)))
        val layer = Layer.Shape(id = "s", frame = Frame(0f, 0f, 10f, 10f), rules = listOf(rule))
        assertEquals(1f, RuleEngine.apply(layer, SampleData).opacity)
        val preview = PreviewSnapshot(SampleData, mapOf<DataRef, DataValue>(DataRef.Battery() to DataValue("15%", 15.0)))
        assertEquals(0.3f, RuleEngine.apply(layer, preview).opacity)
        assertEquals("15%", preview.resolve(DataRef.Battery()).text)
    }

    @Test fun anyOfAndHourRules() {
        val night = Condition.AnyOf(
            listOf(
                Condition.Compare(DataRef.Time(), CompareOp.GreaterOrEqual, Operand.Number(20.0)),
                Condition.Compare(DataRef.Time(), CompareOp.Less, Operand.Number(6.0)),
            ),
        )
        val at = { h: Int -> DataSnapshot { DataFormat.time(LocalDateTime.of(2026, 1, 1, h, 0), DataRef.Time()) } }
        assertTrue(RuleEngine.evaluate(night, at(22)))
        assertTrue(RuleEngine.evaluate(night, at(3)))
        assertFalse(RuleEngine.evaluate(night, at(12)))
    }

    @Test fun newChipsRoundTrip() {
        val p = WidgetProject(
            id = "x",
            layers = listOf(
                Layer.Text(
                    id = "t", frame = Frame(0f, 0f, 10f, 10f),
                    content = listOf(
                        TextSegment.Chip(DataRef.Calendar(CalendarField.When)),
                        TextSegment.Chip(DataRef.Weather(WeatherField.High, TempUnit.Fahrenheit)),
                        TextSegment.Chip(DataRef.Time("h:mm a")),
                    ),
                ),
            ),
        )
        assertEquals(p, WidgetJson.decode(WidgetJson.encode(p)))
    }
}
