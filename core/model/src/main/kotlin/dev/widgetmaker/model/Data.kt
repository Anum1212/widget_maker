package dev.widgetmaker.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

/**
 * A live value a data chip or rule can read. These replace formula strings:
 * the user taps "Insert Data → Battery %" and gets [DataRef.Battery].
 */
@Serializable
sealed interface DataRef {
    /**
     * [pattern] uses java.time patterns: "HH:mm" (24-hour), "h:mm a" (12-hour with AM/PM), "a" (AM/PM alone).
     * For rules, the value's number is the hour of day as a decimal (18.5 = 6:30 PM).
     */
    @Serializable @SerialName("time")
    data class Time(val pattern: String = "HH:mm", /** Another time zone for world clocks ("Asia/Tokyo"); null is the phone's. */ val zone: String? = null) : DataRef {
        val is12Hour: Boolean get() = DataFormat.splitShift(pattern).second.let { p -> p.contains('h') || p.contains('a') || p.contains('K') }
    }

    @Serializable @SerialName("date")
    data class Date(val pattern: String = "EEE, MMM d", val zone: String? = null) : DataRef

    @Serializable @SerialName("battery")
    data class Battery(val field: BatteryField = BatteryField.Percent) : DataRef

    @Serializable @SerialName("weather")
    data class Weather(
        val field: WeatherField = WeatherField.Temperature,
        val unit: TempUnit = TempUnit.Celsius,
        /** 0 is today (now); 1 tomorrow and so on, from the forecast. */
        val day: Int = 0,
    ) : DataRef

    @Serializable @SerialName("media")
    data class NowPlaying(val field: MediaField = MediaField.Title) : DataRef

    /** The next event in the device calendar (needs calendar permission). */
    @Serializable @SerialName("calendar")
    data class Calendar(val field: CalendarField = CalendarField.Title) : DataRef

    /** Steps walked today, counted on the device (needs activity recognition permission). */
    @Serializable @SerialName("steps")
    data object Steps : DataRef

    /** Phone settings that quick-settings tiles show (Wi-Fi, Do Not Disturb, ringer…). */
    @Serializable @SerialName("device")
    data class Device(val field: DeviceField = DeviceField.WifiOn, /** For [DeviceField.PhoneTemp]. */ val unit: TempUnit = TempUnit.Celsius) : DataRef {
        /** [raw] (as the phone reads it, temperatures in Celsius) the way this chip shows it. */
        fun shown(raw: DataValue): DataValue = if (field == DeviceField.PhoneTemp) raw.number?.let { DataFormat.temperature(it, unit) } ?: raw else raw
    }

    /** The next alarm set in the clock app. */
    @Serializable @SerialName("alarm")
    data class Alarm(val field: AlarmField = AlarmField.Time) : DataRef

    /** Sunrise and sunset where you are. */
    @Serializable @SerialName("sun")
    data class Sun(val field: SunField = SunField.Sunrise) : DataRef

    /** Time on the phone today ("1h 52m"; number: minutes). Needs usage access. */
    @Serializable @SerialName("screentime")
    data object ScreenTime : DataRef

    /** Time left until an event you set: days, hours and minutes, or all of it as "18d 11h 36m". */
    @Serializable @SerialName("countdown")
    data class Countdown(val event: CountdownEvent = CountdownEvent(), val field: CountdownField = CountdownField.Days) : DataRef

    /** A value the widget owns, flipped by a [TapAction.ToggleState] tap. */
    @Serializable @SerialName("state")
    data class WidgetState(val key: String) : DataRef

    /** A value from the widget's own timer (see [TimerRun]). */
    @Serializable @SerialName("timer")
    data class Timer(val field: TimerField = TimerField.Left) : DataRef
}

@Serializable enum class BatteryField { Percent, Charging }
/**
 * [Condition] is the weather app's own words ("Light rain"). [Sky] sorts them into a fixed set ([Sky]),
 * so rules and the weather icon can rely on it. [City] is the place the weather is for.
 */
@Serializable enum class WeatherField {
    Temperature, Condition, High, Low, Sky, City,
    Humidity, Wind, Precipitation, RainChance, RainSum,
    Aqi, AqiLevel, AqiCategory, Pm25, Pm10,
}

/** US EPA air quality bands. [short] fits a pill; [label] is the official category. */
enum class AqiBand(val upTo: Int, val label: String, val short: String, val color: Long, val ink: Long) {
    Good(50, "Good", "Good", 0xFF00C853, 0xFF0B2E13),
    Moderate(100, "Moderate", "Moderate", 0xFFFFD600, 0xFF3A3000),
    Sensitive(150, "Unhealthy for Sensitive Groups", "Sensitive", 0xFFFF7E00, 0xFF3A1A00),
    Unhealthy(200, "Unhealthy", "Unhealthy", 0xFFE53935, 0xFFFFFFFF),
    VeryUnhealthy(300, "Very Unhealthy", "Very unhealthy", 0xFF8F3F97, 0xFFFFFFFF),
    Hazardous(Int.MAX_VALUE, "Hazardous", "Hazardous", 0xFF7E0023, 0xFFFFFFFF);

    companion object {
        fun of(aqi: Int): AqiBand = entries.first { aqi <= it.upTo }
    }
}

/** Weather sorted into a few kinds. Text values are these names, for example "Rain". */
enum class Sky {
    Clear, PartlyCloudy, Cloudy, Rain, Thunder, Snow, Fog;

    companion object {
        /** Best guess from free text like "Light rain showers" or "Mostly sunny". */
        fun from(condition: String): Sky {
            val c = condition.lowercase()
            return when {
                listOf("thunder", "storm", "lightning").any { it in c } -> Thunder
                listOf("snow", "sleet", "hail", "ice", "flurr").any { it in c } -> Snow
                listOf("rain", "drizzle", "shower").any { it in c } -> Rain
                listOf("fog", "mist", "haze", "smoke").any { it in c } -> Fog
                listOf("partly", "mostly sunny", "few clouds", "scattered").any { it in c } -> PartlyCloudy
                listOf("cloud", "overcast").any { it in c } -> Cloudy
                else -> Clear
            }
        }
    }
}
/**
 * [Position], [Duration] and [Remaining] are numbers in seconds; [Remaining] reads "-2:36". [Progress] is 0–100.
 * [App] is the playing app's name. [UpNext] is the next song in the queue, blank when the app doesn't share one.
 * [Lyric] is the synced lyric line sung now, blank when none is found; [LyricOrArtist] falls back to the artist.
 */
@Serializable enum class MediaField { Title, Artist, Album, IsPlaying, Position, Duration, Progress, Remaining, App, UpNext, Lyric, LyricOrArtist }

/**
 * On/off states for quick-settings tiles. [RingerMode] is text: Sound, Vibrate or Silent.
 * [BluetoothAudio] is the name of the connected Bluetooth headphones or speaker, or blank.
 * RAM and storage sizes are text like "5.2 GB" with the number in GB; percentages carry the number too.
 */
@Serializable enum class DeviceField(val label: String, val sample: DataValue) {
    WifiOn("Wi-Fi on", DataValue("On", bool = true)),
    AirplaneOn("Airplane mode", DataValue("Off", bool = false)),
    DoNotDisturb("Do Not Disturb", DataValue("Off", bool = false)),
    RingerMode("Ringer", DataValue("Sound")),
    DarkMode("Dark theme", DataValue("On", bool = true)),
    AutoRotate("Auto-rotate", DataValue("Off", bool = false)),
    LocationOn("Location on", DataValue("On", bool = true)),
    BatterySaver("Battery saver", DataValue("Off", bool = false)),
    BluetoothOn("Bluetooth on", DataValue("On", bool = true)),
    BluetoothAudio("Bluetooth device", DataValue("Galaxy Buds")),
    RamUsed("RAM used", DataValue("5.2 GB", number = 5.2)),
    RamFree("RAM free", DataValue("2.8 GB", number = 2.8)),
    RamTotal("RAM total", DataValue("8 GB", number = 8.0)),
    RamPercent("RAM used %", DataValue("65%", number = 65.0)),
    StorageUsed("Storage used", DataValue("94 GB", number = 94.0)),
    StorageFree("Storage free", DataValue("34 GB", number = 34.0)),
    StorageTotal("Storage total", DataValue("128 GB", number = 128.0)),
    StoragePercent("Storage used %", DataValue("73%", number = 73.0)),
    /** The battery sensor, the one temperature Android shares with apps. Celsius here; the chip can show Fahrenheit. */
    PhoneTemp("Phone temperature", DataValue("34°", number = 34.0)),
    WifiName("Wi-Fi network", DataValue("Home Wi-Fi")),
    BtName("Bluetooth connected", DataValue("Galaxy Buds3 Pro")),
    BtBattery("Bluetooth battery", DataValue("80%", number = 80.0)),
    MediaVolume("Media volume", DataValue("60%", number = 60.0)),
    RingVolume("Ring volume", DataValue("80%", number = 80.0)),
    /** Screen brightness from the slider, 0 to 100. */
    Brightness("Brightness", DataValue("45%", number = 45.0)),
    /** Mobile data used since the plan started (number: GB). Needs usage access for a full count. */
    MobileDataUsed("Mobile data used", DataValue("3.2 GB", number = 3.2)),
    MobileDataLeft("Mobile data left", DataValue("6.8 GB", number = 6.8)),
    /** Share of the mobile plan used, 0 to 100. */
    MobileDataPercent("Mobile data used %", DataValue("32%", number = 32.0)),
    WifiDataUsed("Wi-Fi data used", DataValue("18 GB", number = 18.0)),
    /** Share of the Wi-Fi amount that fills the gauge, 0 to 100. */
    WifiDataPercent("Wi-Fi data used %", DataValue("18%", number = 18.0)),
    /** The apps used most today, by time on screen. Needs usage access. Share is of today's screen time. */
    App1Name("Most used app", DataValue("YouTube")),
    App1Time("Most used app time", DataValue("2h 41m", number = 161.0)),
    App1Share("Most used app share", DataValue("50%", number = 50.0)),
    App2Name("Second app", DataValue("Instagram")),
    App2Time("Second app time", DataValue("1h 18m", number = 78.0)),
    App2Share("Second app share", DataValue("24%", number = 24.0)),
    App3Name("Third app", DataValue("WhatsApp")),
    App3Time("Third app time", DataValue("26m", number = 26.0)),
    App3Share("Third app share", DataValue("8%", number = 8.0)),
    /** Shares added up, so rings stacked from 12 o'clock draw one donut: the top two, then the top three. */
    Apps12Share("Top 2 apps share", DataValue("74%", number = 74.0)),
    Apps123Share("Top 3 apps share", DataValue("82%", number = 82.0)),
    /** Today against yesterday up to the same time of day (number: minutes, below zero when less). */
    ScreenChange("Screen time vs yesterday", DataValue("32m less than yesterday", number = -32.0)),
    /** Per day, over the 6 days before today that have a count. */
    ScreenAverage("Average screen time", DataValue("2h 24m", number = 144.0)),
    /** Screen time as a share of the day so far. */
    ScreenShare("Share of day on screen", DataValue("21%", number = 21.0)),
    ScreenUnlocks("Unlocks today", DataValue("47", number = 47.0)),
    /** The last 7 days as bar heights, oldest first; the longest day is 100. For bars, not text: see [ScreenUse.week]. */
    ScreenBar1("Screen time bar, 6 days ago", DataValue("72%", number = 72.0)),
    ScreenBar2("Screen time bar, 5 days ago", DataValue("55%", number = 55.0)),
    ScreenBar3("Screen time bar, 4 days ago", DataValue("84%", number = 84.0)),
    ScreenBar4("Screen time bar, 3 days ago", DataValue("48%", number = 48.0)),
    ScreenBar5("Screen time bar, 2 days ago", DataValue("100%", number = 100.0)),
    ScreenBar6("Screen time bar, yesterday", DataValue("90%", number = 90.0)),
    ScreenBar7("Screen time bar, today", DataValue("66%", number = 66.0)),
    /** Water logged today, against the daily goal (numbers: litres). */
    WaterDrunk("Water today", DataValue("1.25 L", number = 1.25)),
    WaterGoal("Water goal", DataValue("2 L", number = 2.0)),
    WaterLeft("Water left", DataValue("0.75 L", number = 0.75)),
    WaterPercent("Water goal %", DataValue("63%", number = 63.0)),
    /** The next reminder's time, or "Goal met", "Off", or "Set up". */
    WaterNext("Next water reminder", DataValue("15:30")),
    /** Water as cups of your glass size (see [Water.cups]). */
    WaterCups("Cups today", DataValue("5", number = 5.0)),
    WaterCupsGoal("Cups goal", DataValue("8", number = 8.0)),
    /** The fun fact of the day, and the creature it is about (a [SeaCreature] label). */
    FactText("Fun fact", DataValue("Octopuses have three hearts and blue blood.")),
    FactCreature("Fun fact animal", DataValue("Octopus")),
}
/** [MinutesUntil] is numeric, for rules like "event starts in under 15 minutes". */
/** [StartTime] is "3:00 PM", [StartTime24] is "15:00". */
@Serializable enum class CalendarField { Title, StartTime, When, MinutesUntil, StartTime24 }
@Serializable enum class TempUnit(val symbol: String) { Celsius("°C"), Fahrenheit("°F") }

/** A resolved value. [number]/[bool] are set when the source is numeric/boolean so rules can compare. */
data class DataValue(val text: String, val number: Double? = null, val bool: Boolean? = null) {
    companion object {
        val Missing = DataValue("—")
    }
}

/** Resolves chips at render time. Editor and widget host share the same implementation. */
fun interface DataSnapshot {
    fun resolve(ref: DataRef): DataValue
}

/** Shared formatting, so the device data and the samples look the same. */
object DataFormat {
    private val formatters = java.util.concurrent.ConcurrentHashMap<String, DateTimeFormatter>()

    /**
     * java.time patterns, plus a few prefixes for clock and calendar elements. Prefixes can be combined
     * ("lower:initial:a" gives "a" or "p"):
     *  - `ord:d` is the day with an ordinal suffix ("26th"), `ord:s` the suffix alone ("th"),
     *  - `shift:<n><unit>:<pattern>` moves the time first: "shift:-1d:EEE" is yesterday, "shift:+2h:HH" the hour
     *    two hours from now. Units: d days, w weeks, M months, y years, h hours, m minutes.
     *  - `daypct` is how much of the day has gone, 0–100,
     *  - `initial:` keeps the first letter ("W" for Wednesday),
     *  - `two:` keeps the first two letters ("We"),
     *  - `upper:` and `lower:` change case,
     *  - `digit:<pattern>:<n>` is one digit of a value ("digit:HH:0" is the first hour digit).
     *  - `words:h`, `words:m` and `words:hm` spell the time out ("twelve", "forty seven", "twelve forty seven"),
     *  - `2k:<pattern>` puts "2K" before a year ("2k:yy" is "2K26"),
     *  - `stack:<pattern>` puts each letter on its own line.
     *  - `words:d` spells the day of the month, `daypart` is Morning, Afternoon, Evening or Night,
     *    and `rest:<pattern>` drops the first letter ("onday").
     */
    fun dateTime(t: LocalDateTime, pattern: String): String = when {
        pattern == "ord:d" -> t.dayOfMonth.let { "$it${ordinal(it)}" }
        pattern == "ord:s" -> ordinal(t.dayOfMonth)
        // "shift:+3d:EEE" → the weekday 3 days from now; units d, w, M (months), y, h, m (minutes).
        pattern.startsWith("shift:") -> pattern.removePrefix("shift:").let { rest -> dateTime(shifted(t, rest.substringBefore(':')), rest.substringAfter(':', "")) }
        // How much of the day (midnight to midnight) has gone, 0–100.
        pattern == "daypct" -> ((t.hour * 60 + t.minute) * 100 / 1440).toString()
        pattern.startsWith("initial:") -> dateTime(t, pattern.removePrefix("initial:")).take(1)
        pattern.startsWith("two:") -> dateTime(t, pattern.removePrefix("two:")).take(2)
        pattern.startsWith("upper:") -> dateTime(t, pattern.removePrefix("upper:")).uppercase()
        pattern.startsWith("lower:") -> dateTime(t, pattern.removePrefix("lower:")).lowercase()
        pattern == "words:h" -> TimeWords.hour(t.hour)
        pattern == "words:m" -> TimeWords.minute(t.minute)
        pattern == "words:hm" -> TimeWords.time(t.hour, t.minute)
        pattern == "words:d" -> TimeWords.number(t.dayOfMonth)
        // Morning until noon, afternoon until 5, evening until 9, then night.
        pattern == "daypart" -> when (t.hour) {
            in 5..11 -> "Morning"
            in 12..16 -> "Afternoon"
            in 17..20 -> "Evening"
            else -> "Night"
        }
        // "rest:EEEE" → "onday": everything after the first letter.
        pattern.startsWith("rest:") -> dateTime(t, pattern.removePrefix("rest:")).drop(1)
        // "2k:yy" → "2K26".
        pattern.startsWith("2k:") -> "2K" + dateTime(t, pattern.removePrefix("2k:"))
        // One letter per line, for text that runs down the side.
        pattern.startsWith("stack:") -> dateTime(t, pattern.removePrefix("stack:")).toList().joinToString("\n")
        // "next:2:EEE" → the weekday two days from now, for forecast labels.
        pattern.startsWith("next:") -> {
            val rest = pattern.removePrefix("next:")
            val n = rest.substringBefore(':').toLongOrNull() ?: 0L
            dateTime(t.plusDays(n), rest.substringAfter(':'))
        }
        pattern.startsWith("digit:") -> {
            val base = pattern.removePrefix("digit:").substringBeforeLast(':')
            val index = pattern.substringAfterLast(':').toIntOrNull() ?: 0
            dateTime(t, base).getOrNull(index)?.toString() ?: ""
        }
        else -> runCatching {
            formatters.getOrPut(pattern) { DateTimeFormatter.ofPattern(pattern, Locale.getDefault()) }.format(t)
        }.getOrDefault("?")
    }

    /** [t] moved by a shift like "+3d", "-2h", "15m", "1M" (month) or "-1y". Anything unreadable leaves it as is. */
    fun shifted(t: LocalDateTime, spec: String): LocalDateTime {
        val n = spec.dropLast(1).removePrefix("+").toLongOrNull() ?: return t
        return when (spec.lastOrNull()) {
            'd' -> t.plusDays(n)
            'w' -> t.plusWeeks(n)
            'M' -> t.plusMonths(n)
            'y' -> t.plusYears(n)
            'h' -> t.plusHours(n)
            'm' -> t.plusMinutes(n)
            else -> t
        }
    }

    /** " · tomorrow", " · +3 days", " · -2 h"… for a moved chip's name; empty when it shows now. */
    fun shiftLabel(pattern: String): String {
        val spec = splitShift(pattern).first.ifEmpty { return "" }
        val n = spec.dropLast(1).removePrefix("+").toLongOrNull() ?: return ""
        val unit = spec.last()
        return " · " + when {
            unit == 'd' && n == 1L -> "tomorrow"
            unit == 'd' && n == -1L -> "yesterday"
            else -> "${if (n > 0) "+" else ""}$n " + when (unit) { 'd' -> "days"; 'w' -> "weeks"; 'M' -> "months"; 'y' -> "years"; 'h' -> "h"; else -> "min" }
        }
    }

    /** A shift and the pattern it applies to: "shift:+2h:HH" → ("+2h", "HH"). No shift → ("", pattern). */
    fun splitShift(pattern: String): Pair<String, String> =
        if (pattern.startsWith("shift:")) pattern.removePrefix("shift:").let { it.substringBefore(':') to it.substringAfter(':', "") } else "" to pattern

    /** [pattern] moved by [n] [unit]s (see [shifted]); 0 removes the shift. */
    fun withShift(pattern: String, n: Long, unit: Char): String {
        val core = splitShift(pattern).second
        return if (n == 0L) core else "shift:${if (n > 0) "+" else ""}$n$unit:$core"
    }

    private fun ordinal(d: Int) = when {
        d in 11..13 -> "th"
        d % 10 == 1 -> "st"
        d % 10 == 2 -> "nd"
        d % 10 == 3 -> "rd"
        else -> "th"
    }

    /** "3:54" from seconds. */
    fun duration(seconds: Long): String = "%d:%02d".format(seconds / 60, seconds % 60)

    /** [t] in another time zone, for world clocks. */
    fun inZone(t: LocalDateTime, zone: String?): LocalDateTime = if (zone == null) t else runCatching {
        t.atZone(java.time.ZoneId.systemDefault()).withZoneSameInstant(java.time.ZoneId.of(zone)).toLocalDateTime()
    }.getOrDefault(t)

    fun time(t: LocalDateTime, ref: DataRef.Time) = inZone(t, ref.zone).let { z ->
        val moved = shifted(z, splitShift(ref.pattern).first)
        DataValue(dateTime(z, ref.pattern), number = moved.hour + moved.minute / 60.0)
    }

    /** Dates that are just a number ("d", "D", "M") carry it as a number too, so bars and rules can use them. */
    fun date(t: LocalDateTime, ref: DataRef.Date) = dateTime(inZone(t, ref.zone), ref.pattern).let { DataValue(it, number = it.toDoubleOrNull()) }

    /** Temperature with no unit letter ("24°"). The number is in the chosen unit, so rules compare what the user sees. */
    fun temperature(celsius: Double, unit: TempUnit): DataValue {
        val v = if (unit == TempUnit.Fahrenheit) celsius * 9.0 / 5.0 + 32.0 else celsius
        return DataValue("${v.roundToInt()}°", number = v.roundToInt().toDouble())
    }

    /** "Now", "in 25 min", "in 3 h", "Tomorrow 9:00 AM", "Fri 9:00 AM". */
    fun relative(now: LocalDateTime, start: LocalDateTime, allDay: Boolean): String {
        val mins = java.time.Duration.between(now, start).toMinutes()
        val clock = dateTime(start, "h:mm a")
        return when {
            mins <= 0 -> "Now"
            allDay && start.toLocalDate() == now.toLocalDate() -> "Today"
            mins < 60 -> "in $mins min"
            start.toLocalDate() == now.toLocalDate() -> "in ${mins / 60} h"
            start.toLocalDate() == now.toLocalDate().plusDays(1) -> if (allDay) "Tomorrow" else "Tomorrow $clock"
            else -> dateTime(start, if (allDay) "EEE" else "EEE h:mm a")
        }
    }
}

/** Deterministic values for previews, thumbnails and tests: Wed Nov 25 2026, 12:30 PM. */
object SampleData : DataSnapshot {
    private val now = LocalDateTime.of(2026, 11, 25, 12, 30)

    override fun resolve(ref: DataRef): DataValue = when (ref) {
        is DataRef.Time -> DataFormat.time(now, ref)
        is DataRef.Date -> DataFormat.date(now, ref)
        is DataRef.Alarm -> AlarmFormat.value(now, now.plusHours(18).withMinute(0), ref.field)
        is DataRef.Sun -> SunCalc.value(now, Places.cities.first { it.name == "Karachi" }, ref.field, java.time.ZoneId.of("Asia/Karachi"))
        DataRef.ScreenTime -> DataValue("1h 52m", number = 112.0)
        is DataRef.Battery -> when (ref.field) {
            BatteryField.Percent -> DataValue("76%", number = 76.0)
            BatteryField.Charging -> DataValue("Charging", bool = true)
        }
        is DataRef.Weather -> when (ref.field) {
            WeatherField.Temperature -> DataFormat.temperature(24.0 - ref.day * 2, ref.unit)
            WeatherField.Condition -> DataValue(listOf("Sunny", "Partly cloudy", "Cloudy", "Rain", "Sunny")[ref.day.coerceIn(0, 4)])
            WeatherField.Sky -> DataValue(listOf(Sky.Clear, Sky.PartlyCloudy, Sky.Cloudy, Sky.Rain, Sky.Clear)[ref.day.coerceIn(0, 4)].name)
            WeatherField.City -> DataValue("Alicante")
            WeatherField.High -> DataFormat.temperature(27.0, ref.unit)
            WeatherField.Low -> DataFormat.temperature(16.0, ref.unit)
            WeatherField.Humidity -> DataValue("62%", number = 62.0)
            WeatherField.Wind -> DataValue("11 km/h", number = 11.0)
            WeatherField.Precipitation -> DataValue("0.0 mm", number = 0.0)
            WeatherField.RainChance -> DataValue("${listOf(10, 20, 40, 80, 10)[ref.day.coerceIn(0, 4)]}%", number = 20.0)
            WeatherField.RainSum -> DataValue("0.4 mm", number = 0.4)
            WeatherField.Aqi -> DataValue("152", number = 152.0)
            WeatherField.AqiLevel -> DataValue(AqiBand.of(152).short)
            WeatherField.AqiCategory -> DataValue(AqiBand.of(152).label)
            WeatherField.Pm25 -> DataValue("58", number = 58.0)
            WeatherField.Pm10 -> DataValue("96", number = 96.0)
        }
        is DataRef.NowPlaying -> when (ref.field) {
            MediaField.Title -> DataValue("Midnight City")
            MediaField.Artist -> DataValue("M83")
            MediaField.Album -> DataValue("Hurry Up, We're Dreaming")
            MediaField.IsPlaying -> DataValue("Playing", bool = true)
            MediaField.Position -> DataValue("0:16", number = 16.0)
            MediaField.Duration -> DataValue("3:54", number = 234.0)
            MediaField.Progress -> DataValue("7%", number = 6.8)
            MediaField.Remaining -> DataValue("-3:38", number = 218.0)
            MediaField.App -> DataValue("YouTube Music")
            MediaField.UpNext -> DataValue("Outro")
            MediaField.Lyric, MediaField.LyricOrArtist -> DataValue("Waiting in a car, waiting for a ride in the dark")
        }
        DataRef.Steps -> DataValue("6,240", number = 6240.0)
        is DataRef.Device -> ref.shown(ref.field.sample)
        is DataRef.Calendar -> when (ref.field) {
            CalendarField.Title -> DataValue("Design review")
            CalendarField.StartTime -> DataValue("3:00 PM")
            CalendarField.StartTime24 -> DataValue("15:00")
            CalendarField.When -> DataValue("in 2 h")
            CalendarField.MinutesUntil -> DataValue("150", number = 150.0)
        }
        is DataRef.WidgetState -> DataValue("Off", bool = false)
        is DataRef.Countdown -> Countdowns.value(now, ref)
        // A 25-minute timer paused at 15:24.
        is DataRef.Timer -> Timers.resolve(TimerRun(1500, pausedLeftMs = 924_000L), ref.field, 0L)
    }
}

/**
 * Overrides chosen values, used by the rule builder's "Preview at…" controls so the user can
 * see a rule fire without waiting for the battery to run low.
 */
class PreviewSnapshot(private val base: DataSnapshot, private val overrides: Map<DataRef, DataValue>) : DataSnapshot {
    override fun resolve(ref: DataRef): DataValue = overrides[ref] ?: base.resolve(ref)
    override fun equals(other: Any?) = other is PreviewSnapshot && other.base == base && other.overrides == overrides
    override fun hashCode() = base.hashCode() * 31 + overrides.hashCode()
}

/** Short, plain-English label for a chip ("Battery %"). */
val DataRef.label: String
    get() = when (this) {
        is DataRef.Time -> (zone?.let { z -> Places.byZone(z)?.name ?: z.substringAfterLast('/').replace('_', ' ') }?.let { "$it " } ?: "") + (ClockParts.partOf(this)?.label ?: if (is12Hour) "Time 12h" else "Time") + DataFormat.shiftLabel(pattern)
        is DataRef.Date -> (ClockParts.partOf(this)?.let { p -> ClockParts.formats.getValue(p).firstOrNull { it.pattern == DataFormat.splitShift(pattern).second }?.let { f -> if (p == ClockPart.Weekday) "Day name (${f.label.lowercase()})" else p.label } ?: p.label } ?: "Day & Date") + DataFormat.shiftLabel(pattern)
        is DataRef.Battery -> if (field == BatteryField.Percent) "Battery %" else "Charging"
        is DataRef.Weather -> when (field) {
            WeatherField.Temperature -> "Weather"
            WeatherField.Condition -> "Conditions"
            WeatherField.Sky -> "Sky"
            WeatherField.City -> "City"
            WeatherField.High -> "High"
            WeatherField.Low -> "Low"
            WeatherField.Humidity -> "Humidity"
            WeatherField.Wind -> "Wind"
            WeatherField.Precipitation -> "Rain now"
            WeatherField.RainChance -> "Chance of rain"
            WeatherField.RainSum -> "Rain today"
            WeatherField.Aqi -> "Air quality"
            WeatherField.AqiLevel -> "Air quality level"
            WeatherField.AqiCategory -> "Air quality category"
            WeatherField.Pm25 -> "PM2.5"
            WeatherField.Pm10 -> "PM10"
        }
        is DataRef.NowPlaying -> when (field) {
            MediaField.Title -> "Current Song"
            MediaField.Artist -> "Artist"
            MediaField.Album -> "Album"
            MediaField.IsPlaying -> "Is Playing"
            MediaField.Position -> "Song Time"
            MediaField.Duration -> "Song Length"
            MediaField.Progress -> "Song Progress"
            MediaField.Remaining -> "Time Left"
            MediaField.App -> "Music App"
            MediaField.UpNext -> "Up Next"
            MediaField.Lyric -> "Lyric Line"
            MediaField.LyricOrArtist -> "Lyric or Artist"
        }
        DataRef.Steps -> "Steps today"
        is DataRef.Device -> field.label
        is DataRef.Calendar -> when (field) {
            CalendarField.Title -> "Next Event"
            CalendarField.StartTime -> "Event Time"
            CalendarField.StartTime24 -> "Event Time 24h"
            CalendarField.When -> "Starts In"
            CalendarField.MinutesUntil -> "Minutes to Event"
        }
        is DataRef.WidgetState -> "Toggle: $key"
        is DataRef.Alarm -> field.label
        is DataRef.Sun -> field.label
        DataRef.ScreenTime -> "Screen time"
        is DataRef.Countdown -> field.label
        is DataRef.Timer -> field.label
    }

/** How a rule condition names this value ("Battery %", "Hour of day"). */
val DataRef.ruleLabel: String
    get() = when (this) {
        is DataRef.Time -> "Hour of day"
        else -> label
    }

/** Live data plus [project]'s saved on/off switches, as the home-screen widget sees it. */
fun DataSnapshot.withSwitches(project: WidgetProject): DataSnapshot {
    val timed = withTimer(project.timer)
    if (project.state.isEmpty()) return timed
    val switches = project.state.map { (k, on) -> DataRef.WidgetState(k) as DataRef to DataValue(if (on) "On" else "Off", bool = on) }.toMap()
    return PreviewSnapshot(timed, switches)
}

/** The time spelled out, the way people say it: "twelve forty seven", "two o'clock", "six oh five". */
object TimeWords {
    private val ones = listOf("", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten", "eleven", "twelve",
        "thirteen", "fourteen", "fifteen", "sixteen", "seventeen", "eighteen", "nineteen")
    private val tens = listOf("", "", "twenty", "thirty", "forty", "fifty")

    /** 12-hour: 0 and 12 are "twelve". */
    fun hour(h24: Int): String = ones[((h24 + 11) % 12) + 1]

    fun number(n: Int): String = when {
        n < 20 -> ones[n]
        n % 10 == 0 -> tens[n / 10]
        else -> "${tens[n / 10]} ${ones[n % 10]}"
    }

    fun minute(m: Int): String = when {
        m == 0 -> "o'clock"
        m < 10 -> "oh ${ones[m]}"
        else -> number(m)
    }

    fun time(h24: Int, m: Int): String = "${hour(h24)} ${minute(m)}"
}
