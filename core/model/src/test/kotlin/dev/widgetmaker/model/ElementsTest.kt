package dev.widgetmaker.model

import dev.widgetmaker.model.geometry.Frame
import dev.widgetmaker.model.serialization.WidgetJson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import java.time.LocalDateTime
import java.util.Locale

class ElementsTest {
    companion object {
        @JvmStatic @BeforeClass fun locale() = Locale.setDefault(Locale.US)
    }

    // SampleData is Wed Nov 25 2026, 12:30 PM.
    private fun fmt(part: ClockPart, pattern: String) = SampleData.resolve(ClockParts.ref(part, pattern)).text

    @Test fun everyPartFormatRenders() {
        assertEquals("12", fmt(ClockPart.Hour, "h"))
        assertEquals("1", fmt(ClockPart.Hour, "digit:HH:0"))
        assertEquals("2", fmt(ClockPart.Hour, "digit:HH:1"))
        assertEquals("30", fmt(ClockPart.Minute, "mm"))
        assertEquals("3", fmt(ClockPart.Minute, "digit:mm:0"))
        assertEquals("PM", fmt(ClockPart.AmPm, "a"))
        assertEquals("pm", fmt(ClockPart.AmPm, "lower:a"))
        assertEquals("P", fmt(ClockPart.AmPm, "initial:a"))
        assertEquals("p", fmt(ClockPart.AmPm, "lower:initial:a"))
        assertEquals("Wednesday", fmt(ClockPart.Weekday, "EEEE"))
        assertEquals("Wed", fmt(ClockPart.Weekday, "EEE"))
        assertEquals("We", fmt(ClockPart.Weekday, "two:EEEE"))
        assertEquals("W", fmt(ClockPart.Weekday, "initial:EEEE"))
        assertEquals("WEDNESDAY", fmt(ClockPart.Weekday, "upper:EEEE"))
        assertEquals("25th", fmt(ClockPart.Day, "ord:d"))
        assertEquals("November", fmt(ClockPart.Month, "MMMM"))
        assertEquals("Nov", fmt(ClockPart.Month, "MMM"))
        assertEquals("N", fmt(ClockPart.Month, "initial:MMMM"))
        assertEquals("11", fmt(ClockPart.Month, "MM"))
        assertEquals("2026", fmt(ClockPart.Year, "yyyy"))
        assertEquals("26", fmt(ClockPart.Year, "yy"))
        // Every listed format produces something.
        for ((part, list) in ClockParts.formats) for (f in list) {
            assertTrue("$part ${f.pattern}", fmt(part, f.pattern).let { it.isNotBlank() && it != "?" })
            assertEquals(part, ClockParts.partOf(ClockParts.ref(part, f.pattern)))
        }
    }

    @Test fun ordinalSuffixes() {
        fun ord(d: Int) = DataFormat.dateTime(LocalDateTime.of(2026, 1, d, 0, 0), "ord:d")
        assertEquals(listOf("1st", "2nd", "3rd", "4th", "11th", "12th", "13th", "21st", "22nd", "23rd", "31st"), listOf(1, 2, 3, 4, 11, 12, 13, 21, 22, 23, 31).map(::ord))
    }

    @Test fun clockHandAngles() {
        assertEquals(15f, ClockHand.Hour.angle(SampleData), 0.01f) // 12:30 → half past 12
        assertEquals(180f, ClockHand.Minute.angle(SampleData), 0.01f)
        val at = DataSnapshot { r -> DataFormat.time(LocalDateTime.of(2026, 1, 1, 15, 45, 30), r as DataRef.Time) }
        assertEquals(112.5f, ClockHand.Hour.angle(at), 0.01f) // 3:45 → 3.75 × 30
        assertEquals(273f, ClockHand.Minute.angle(at), 0.01f) // 45.5 min × 6
        assertEquals(180f, ClockHand.Second.angle(at), 0.01f)
    }

    @Test fun everyElementBuildsAndRoundTrips() {
        assertTrue(Elements.all.size > 40)
        assertEquals(Elements.all.size, Elements.all.map { it.key }.toSet().size)
        for (e in Elements.all) {
            val layer = e.build()
            val p = WidgetProject(id = "x", layers = listOf(layer))
            assertEquals(e.key, p, WidgetJson.decode(WidgetJson.encode(p)))
            fun icons(l: Layer): List<String> = when (l) {
                is Layer.Icon -> listOf(l.icon)
                is Layer.Group -> l.children.flatMap(::icons)
                else -> emptyList()
            }
            icons(layer).forEach { assertTrue("${e.key} uses unknown icon $it", isKnownIcon(it)) }
        }
    }

    @Test fun mediaButtonsAndTilesAreTappable() {
        val buttons = listOf("play", "pause", "previous", "next", "vol_up", "qs_wifi", "qs_torch")
            .map { k -> Elements.all.first { it.key == k }.build() }
        val p = WidgetProject(id = "x", layers = buttons.mapIndexed { i, l -> l.withBase(frame = l.frame.copy(x = i * 40f)) })
        assertEquals(7, TapTargets.collect(p, SampleData).size)
        assertEquals(TapAction.Flashlight, buttons.last().tapAction)
    }

    @Test fun playPauseSwapsIconWithPlayback() {
        val b = Elements.all.first { it.key == "playpause" }.build() as Layer.Group
        val paused = DataSnapshot { if (it == DataRef.NowPlaying(MediaField.IsPlaying)) DataValue("Paused", bool = false) else SampleData.resolve(it) }
        fun visibleIcons(d: DataSnapshot) = b.children.map { RuleEngine.apply(it, d) }.filterIsInstance<Layer.Icon>().filter { it.visible }.map { it.icon }
        assertEquals(listOf("pause"), visibleIcons(SampleData)) // sample is playing
        assertEquals(listOf("play"), visibleIcons(paused))
    }

    @Test fun handsNeedMinuteRefresh() {
        val p = WidgetProject(id = "x", layers = listOf(Elements.hand(ClockHand.Minute)))
        assertEquals(RefreshNeed.Minute, DataUsage.need(p))
        assertEquals(Frame(0f, 0f, 140f, 140f), p.layers.single().frame)
    }
}

class WeatherCalendarTest {
    @Test fun skyFromFreeText() {
        assertEquals(Sky.Rain, Sky.from("Light rain showers"))
        assertEquals(Sky.Thunder, Sky.from("Thunderstorm"))
        assertEquals(Sky.PartlyCloudy, Sky.from("Partly cloudy"))
        assertEquals(Sky.Cloudy, Sky.from("Overcast"))
        assertEquals(Sky.Snow, Sky.from("Snow"))
        assertEquals(Sky.Clear, Sky.from("Sunny"))
    }

    @Test fun weatherIconShowsOnlyTheMatchingSky() {
        val icon = weatherIcon()
        fun shown(sky: Sky): List<String> {
            val d = DataSnapshot { if (it == DataRef.Weather(WeatherField.Sky)) DataValue(sky.name) else SampleData.resolve(it) }
            return icon.children.map { RuleEngine.apply(it, d) }.filter { it.visible }.map { it.name }
        }
        assertEquals(listOf("Sun"), shown(Sky.Clear))
        assertEquals(listOf("Rain cloud", "Drop 1", "Drop 2", "Drop 3"), shown(Sky.Rain))
        assertEquals(listOf("Rain cloud", "Lightning"), shown(Sky.Thunder))
        assertEquals(listOf("Snow"), shown(Sky.Snow))
    }

    @Test fun monthGridLayout() {
        // May 2026 starts on a Friday (as in the reference): 5 blanks with Sunday first, 4 with Monday first.
        val sun = MonthCalendar.cells(2026, 5, WeekStart.Sunday)
        assertEquals(5, sun.indexOfFirst { it == 1 })
        assertEquals(42, sun.size) // 31 days need 6 rows here
        assertEquals(4, MonthCalendar.cells(2026, 5, WeekStart.Monday).indexOfFirst { it == 1 })
        assertEquals(28, MonthCalendar.cells(2026, 2, WeekStart.Sunday).size) // Feb 2026 is exactly 4 weeks
        assertEquals(RefreshNeed.Day, DataUsage.need(WidgetProject(id = "x", layers = listOf(Layer.MonthGrid(id = "m", frame = Frame(0f, 0f, 10f, 10f))))))
    }
}

class PhoneDataTest {
    @Test fun albumArtRedrawsWithTheSongAndNeedsNoAsset() {
        val art = Elements.all.first { it.key == "album_art" }.build() as Layer.Image
        assertEquals(LiveImage.AlbumArt, art.live)
        val p = WidgetProject(id = "x", layers = listOf(art))
        assertTrue(DataRef.NowPlaying(MediaField.Title) in DataUsage.refs(p))
        assertEquals(RefreshNeed.Events, DataUsage.need(p))
        assertTrue(Bundle.referencedAssets(p).isEmpty())
        // The music bar template now shows the real cover.
        assertTrue(Templates.musicBar().layers.any { it is Layer.Image && it.live == LiveImage.AlbumArt })
    }

    @Test fun bluetoothTileFollowsBluetoothState() {
        val tile = Elements.all.first { it.key == "qs_bt" }.build() as Layer.Group
        val bg = tile.children.first() as Layer.Shape
        fun fillWhen(on: Boolean) = (RuleEngine.apply(bg, DataSnapshot {
            if (it == DataRef.Device(DeviceField.BluetoothOn)) DataValue(if (on) "On" else "Off", bool = on) else SampleData.resolve(it)
        }) as Layer.Shape).fill
        assertTrue(fillWhen(true) != fillWhen(false))
    }
}

class FlipTest {
    private fun at(h: Int, m: Int) = DataSnapshot { r ->
        when (r) {
            is DataRef.Time -> DataFormat.time(LocalDateTime.of(2026, 11, 26, h, m), r)
            is DataRef.Date -> DataValue(DataFormat.dateTime(LocalDateTime.of(2026, 11, 26, h, m), r.pattern))
            else -> SampleData.resolve(r)
        }
    }

    @Test fun onlyTheCardThatChangesFlips() {
        val p = Templates.flipClock()
        val (hours, minutes) = Flips.cards(p, at(14, 7)).map { it.group.id }
        assertEquals(setOf(minutes), Flips.changed(p, at(14, 7), at(14, 8)))
        assertEquals(setOf(hours, minutes), Flips.changed(p, at(14, 59), at(15, 0)))
        assertTrue(Flips.changed(p, at(14, 8), at(14, 8)).isEmpty())
    }

    @Test fun cardsKnowWhereTheyFold() {
        val card = Flips.cards(Templates.flipClock(), SampleData).first()
        assertTrue(card.upright)
        assertEquals(card.bounds.centerY, card.hingeY, 0.01f)
        val turned = WidgetProject(id = "x", layers = listOf(card.group.withBase(frame = card.group.frame.copy(rotation = 20f))))
        assertTrue(!Flips.cards(turned, SampleData).single().upright)
        assertEquals(RefreshNeed.Minute, DataUsage.need(Templates.flipClock()))
    }
}

class GlassTest {
    @Test fun colorAdjustIdentityLeavesColorsAlone() {
        val m = ColorAdjust().matrix()
        assertTrue(ColorAdjust().isIdentity)
        // Red channel row is (1, 0, 0, 0, 0) at defaults.
        assertEquals(1f, m[0], 1e-4f); assertEquals(0f, m[1], 1e-4f); assertEquals(0f, m[4], 1e-4f)
        // Zero saturation gives every channel the same luminance weights.
        val grey = ColorAdjust(saturation = 0f).matrix()
        assertEquals(grey[0], grey[5], 1e-4f); assertEquals(grey[1], grey[11], 1e-4f)
        // Brightness shifts every color channel by the same amount.
        assertEquals(127.5f, ColorAdjust(brightness = 0.5f).matrix()[9], 1e-3f)
    }

    @Test fun glassCardIsEditablePieces() {
        val card = Glass.card()
        val glows = card.children.first() as Layer.Group
        assertNotNull(glows.mask)
        assertTrue(glows.children.filterIsInstance<Layer.Shape>().count { it.blur > 0f } == 2)
        val rim = card.children.last() as Layer.Shape
        assertTrue(rim.shadows.any { it.inside } && rim.shadows.any { !it.inside })
        // Everything survives a save and load, including the new fields.
        for (t in listOf(Glass.clock(), Glass.battery(), Glass.weather(), Glass.bigClock())) {
            assertEquals(t.name, t, WidgetJson.decode(WidgetJson.encode(t)))
        }
    }
}

class FrostTest {
    @Test fun everyLayerCarriesBlurAndFrost() {
        val layers = listOf(Glass.frosted(), Elements.albumArt(), weatherIcon(), Layer.MonthGrid(id = "m", frame = Frame(0f, 0f, 10f, 10f)))
        for (l in layers) {
            val f = l.withBase(blur = 3f, frost = 12f)
            assertEquals(3f, f.blur, 0f); assertEquals(12f, f.frost, 0f)
            val p = WidgetProject(id = "x", layers = listOf(f))
            assertEquals(p, WidgetJson.decode(WidgetJson.encode(p)))
        }
    }

    @Test fun frostedTemplatesRoundTripAndBarsFollowBattery() {
        for (t in listOf(Glass.frostedClock(), Glass.frostedWeather(), Glass.frostedDatePill(), Glass.tintedBattery())) {
            assertEquals(t.name, t, WidgetJson.decode(WidgetJson.encode(t)))
            assertTrue(t.layers.first().frost > 0f)
        }
        val bars = Glass.tintedBattery().layers.filter { it.name.startsWith("Bar ") }
        fun lit(pct: Int) = bars.map { RuleEngine.apply(it, DataSnapshot { r -> if (r == DataRef.Battery(BatteryField.Percent)) DataValue("$pct%", number = pct.toDouble()) else SampleData.resolve(r) }) }.count { it.opacity == 1f }
        assertEquals(5, lit(50)); assertEquals(10, lit(100)); assertEquals(0, lit(3))
    }
}

class StylePackTest {
    @Test fun wordClockSaysTheTime() {
        assertEquals("IT IS TEN TO FOUR", WordClockGrid.phrase(15, 50))
        assertEquals("IT IS A QUARTER PAST NINE", WordClockGrid.phrase(9, 17))
        assertEquals("IT IS TWELVE OCLOCK", WordClockGrid.phrase(0, 2))
        assertEquals("IT IS TWENTY FIVE TO TWELVE", WordClockGrid.phrase(11, 35))
        assertEquals("IT IS HALF PAST SIX", WordClockGrid.phrase(18, 30))
    }

    @Test fun sunriseAndSunsetAreRealistic() {
        // Karachi, 25 November: about 6:57 AM and 5:43 PM.
        val karachi = Places.cities.first { it.name == "Karachi" }
        val (rise, set) = SunCalc.times(java.time.LocalDate.of(2026, 11, 25), karachi, java.time.ZoneId.of("Asia/Karachi"))
        assertTrue("$rise", rise!!.hour == 6 && rise.minute in 45..59)
        assertTrue("$set", set!!.hour == 17 && set.minute in 30..50)
        val noon = LocalDateTime.of(2026, 11, 25, 12, 20)
        val p = SunCalc.value(noon, karachi, SunField.DayProgress, java.time.ZoneId.of("Asia/Karachi")).number!!
        assertTrue("$p", p in 40.0..60.0)
    }

    @Test fun worldTimeAndAlarm() {
        val utcNoon = java.time.ZonedDateTime.of(2026, 11, 25, 12, 0, 0, 0, java.time.ZoneOffset.UTC).withZoneSameInstant(java.time.ZoneId.systemDefault()).toLocalDateTime()
        assertEquals("21:00", DataFormat.time(utcNoon, DataRef.Time("HH:mm", "Asia/Tokyo")).text)
        val now = LocalDateTime.of(2026, 11, 25, 22, 0)
        assertEquals("Tomorrow", AlarmFormat.value(now, now.plusHours(9), AlarmField.Day).text)
        assertEquals("No alarm", AlarmFormat.value(now, null, AlarmField.Time).text)
        assertEquals("1h 52m", AlarmFormat.hoursMinutes(112))
    }

    @Test fun textLooksAndPacks() {
        val neon = TextLooks.apply(TextStyleSpec(fill = Fill.Solid(Argb.hex(0xFFFF3DF0))), TextLook.Neon)
        assertEquals(3, neon.shadows.size)
        assertNotNull(neon.stroke)
        assertTrue(TextLooks.apply(neon, TextLook.Plain).shadows.isEmpty())
        for (t in StylePacks.templates) {
            val p = t.build()
            assertEquals(t.key, p, WidgetJson.decode(WidgetJson.encode(p)))
        }
        assertEquals(RefreshNeed.Minute, DataUsage.need(StylePacks.clayWordClock()))
        assertEquals(RefreshNeed.Minute, DataUsage.need(StylePacks.clayDaylight()))
    }
}
