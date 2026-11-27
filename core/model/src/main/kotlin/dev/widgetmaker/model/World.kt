package dev.widgetmaker.model

import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tan

/** The next alarm set in the phone's clock app. */
enum class AlarmField(val label: String) {
    Time("Alarm"), Time24("Alarm 24h"), Day("Alarm Day"), When("Alarm In"), IsSet("Alarm Set"),
}

/**
 * Sunrise and sunset where you are, worked out on the device (no internet).
 * [DayProgress] is 0 at sunrise and 100 at sunset; [DaylightLeft] is "3h left" (number: minutes).
 */
enum class SunField(val label: String) {
    Sunrise("Sunrise"), Sunset("Sunset"), Sunrise24("Sunrise 24h"), Sunset24("Sunset 24h"),
    DaylightLeft("Daylight Left"), DayProgress("Day Progress"), IsDay("Is Daytime"),
    /** "Waxing crescent" and so on: one of the eight [MoonCalc.names]. */
    MoonPhase("Moon Phase"),
    /** How much of the moon is lit: "64%" (number: 64). */
    MoonLight("Moon Lit"),
}

/** A place for sunrise and sunset, and the cities world clocks offer. */
data class Place(val name: String, val zone: String, val lat: Double, val lon: Double)

object Places {
    val cities: List<Place> = listOf(
        Place("London", "Europe/London", 51.51, -0.13),
        Place("Paris", "Europe/Paris", 48.86, 2.35),
        Place("Berlin", "Europe/Berlin", 52.52, 13.40),
        Place("Madrid", "Europe/Madrid", 40.42, -3.70),
        Place("Rome", "Europe/Rome", 41.90, 12.50),
        Place("Istanbul", "Europe/Istanbul", 41.01, 28.98),
        Place("Moscow", "Europe/Moscow", 55.76, 37.62),
        Place("Cairo", "Africa/Cairo", 30.04, 31.24),
        Place("Lagos", "Africa/Lagos", 6.52, 3.38),
        Place("Nairobi", "Africa/Nairobi", -1.29, 36.82),
        Place("Johannesburg", "Africa/Johannesburg", -26.20, 28.05),
        Place("Dubai", "Asia/Dubai", 25.20, 55.27),
        Place("Riyadh", "Asia/Riyadh", 24.71, 46.68),
        Place("Karachi", "Asia/Karachi", 24.86, 67.01),
        Place("Lahore", "Asia/Karachi", 31.55, 74.34),
        Place("Delhi", "Asia/Kolkata", 28.61, 77.21),
        Place("Mumbai", "Asia/Kolkata", 19.08, 72.88),
        Place("Dhaka", "Asia/Dhaka", 23.81, 90.41),
        Place("Bangkok", "Asia/Bangkok", 13.76, 100.50),
        Place("Jakarta", "Asia/Jakarta", -6.21, 106.85),
        Place("Singapore", "Asia/Singapore", 1.35, 103.82),
        Place("Hong Kong", "Asia/Hong_Kong", 22.32, 114.17),
        Place("Shanghai", "Asia/Shanghai", 31.23, 121.47),
        Place("Seoul", "Asia/Seoul", 37.57, 126.98),
        Place("Tokyo", "Asia/Tokyo", 35.68, 139.69),
        Place("Sydney", "Australia/Sydney", -33.87, 151.21),
        Place("Auckland", "Pacific/Auckland", -36.85, 174.76),
        Place("Honolulu", "Pacific/Honolulu", 21.31, -157.86),
        Place("Los Angeles", "America/Los_Angeles", 34.05, -118.24),
        Place("Denver", "America/Denver", 39.74, -104.99),
        Place("Chicago", "America/Chicago", 41.88, -87.63),
        Place("Toronto", "America/Toronto", 43.65, -79.38),
        Place("New York", "America/New_York", 40.71, -74.01),
        Place("Mexico City", "America/Mexico_City", 19.43, -99.13),
        Place("Bogotá", "America/Bogota", 4.71, -74.07),
        Place("São Paulo", "America/Sao_Paulo", -23.55, -46.63),
        Place("Buenos Aires", "America/Argentina/Buenos_Aires", -34.60, -58.38),
    )

    /** The phone's own time zone's city, as a no-permission stand-in for your location. */
    fun forZone(zone: ZoneId = ZoneId.systemDefault()): Place {
        cities.firstOrNull { it.zone == zone.id }?.let { return it }
        val now = java.time.Instant.now()
        val offset = zone.rules.getOffset(now)
        return cities.firstOrNull { ZoneId.of(it.zone).rules.getOffset(now) == offset }
            ?: Place(zone.id.substringAfterLast('/').replace('_', ' '), zone.id, 0.0, offset.totalSeconds / 240.0)
    }

    fun byZone(zone: String?): Place? = zone?.let { z -> cities.firstOrNull { it.zone == z } }
}

/** Sunrise and sunset for a day and place (the classic almanac method, good to a minute or two). */
object SunCalc {
    private fun rad(d: Double) = Math.toRadians(d)
    private fun deg(r: Double) = Math.toDegrees(r)
    private fun norm(v: Double, m: Double) = ((v % m) + m) % m

    /** Hours after midnight UTC, or null when the sun doesn't rise or set that day. */
    private fun utcHour(date: LocalDate, lat: Double, lon: Double, rise: Boolean): Double? {
        val zenith = 90.833
        val n = date.dayOfYear
        val lngHour = lon / 15.0
        val t = n + ((if (rise) 6.0 else 18.0) - lngHour) / 24.0
        val m = 0.9856 * t - 3.289
        val l = norm(m + 1.916 * sin(rad(m)) + 0.020 * sin(rad(2 * m)) + 282.634, 360.0)
        var ra = norm(deg(atan(0.91764 * tan(rad(l)))), 360.0)
        ra += floor(l / 90.0) * 90.0 - floor(ra / 90.0) * 90.0
        ra /= 15.0
        val sinDec = 0.39782 * sin(rad(l))
        val cosDec = cos(asin(sinDec))
        val cosH = (cos(rad(zenith)) - sinDec * sin(rad(lat))) / (cosDec * cos(rad(lat)))
        if (cosH > 1 || cosH < -1) return null
        val h = (if (rise) 360.0 - deg(acos(cosH)) else deg(acos(cosH))) / 15.0
        val tt = h + ra - 0.06571 * t - 6.622
        return norm(tt - lngHour, 24.0)
    }

    /** Sunrise and sunset on [date] at [place], in the phone's time zone. */
    fun times(date: LocalDate, place: Place, zone: ZoneId = ZoneId.systemDefault()): Pair<LocalDateTime?, LocalDateTime?> {
        fun at(h: Double?): LocalDateTime? = h?.let {
            ZonedDateTime.of(date, LocalTime.MIDNIGHT, ZoneOffset.UTC).plusSeconds((it * 3600).roundToInt().toLong())
                .withZoneSameInstant(zone).toLocalDateTime().let { t ->
                    // The almanac works in UTC days; keep the result on the asked-for local day.
                    when {
                        t.toLocalDate().isBefore(date) -> t.plusDays(1)
                        t.toLocalDate().isAfter(date) -> t.minusDays(1)
                        else -> t
                    }
                }
        }
        return at(utcHour(date, place.lat, place.lon, true)) to at(utcHour(date, place.lat, place.lon, false))
    }

    fun value(now: LocalDateTime, place: Place, field: SunField, zone: ZoneId = ZoneId.systemDefault()): DataValue {
        if (field == SunField.MoonPhase || field == SunField.MoonLight) return MoonCalc.value(now, zone, field)
        val (rise, set) = times(now.toLocalDate(), place, zone)
        if (rise == null || set == null) return DataValue("—")
        val day = !now.isBefore(rise) && now.isBefore(set)
        return when (field) {
            SunField.Sunrise -> DataValue(DataFormat.dateTime(rise, "h:mm a"), number = rise.hour + rise.minute / 60.0)
            SunField.Sunset -> DataValue(DataFormat.dateTime(set, "h:mm a"), number = set.hour + set.minute / 60.0)
            SunField.Sunrise24 -> DataValue(DataFormat.dateTime(rise, "HH:mm"), number = rise.hour + rise.minute / 60.0)
            SunField.Sunset24 -> DataValue(DataFormat.dateTime(set, "HH:mm"), number = set.hour + set.minute / 60.0)
            SunField.DayProgress -> {
                val p = (Duration.between(rise, now).toMinutes().toDouble() / Duration.between(rise, set).toMinutes()).coerceIn(0.0, 1.0) * 100
                DataValue("${p.roundToInt()}%", number = p)
            }
            SunField.DaylightLeft -> {
                val left = if (day) Duration.between(now, set).toMinutes() else 0L
                DataValue(if (!day) "After dark" else if (left >= 60) "${left / 60}h left" else "${left}m left", number = left.toDouble())
            }
            SunField.IsDay -> DataValue(if (day) "Day" else "Night", bool = day)
            SunField.MoonPhase, SunField.MoonLight -> MoonCalc.value(now, zone, field)
        }
    }
}

object AlarmFormat {
    fun value(now: LocalDateTime, at: LocalDateTime?, field: AlarmField): DataValue {
        if (at == null) return when (field) {
            AlarmField.IsSet -> DataValue("No alarm", bool = false)
            AlarmField.Time, AlarmField.Time24 -> DataValue("No alarm")
            else -> DataValue("") // the day and "in …" lines stay empty, so "No alarm" shows once
        }
        return when (field) {
            AlarmField.Time -> DataValue(DataFormat.dateTime(at, "h:mm a"), number = at.hour + at.minute / 60.0)
            AlarmField.Time24 -> DataValue(DataFormat.dateTime(at, "HH:mm"), number = at.hour + at.minute / 60.0)
            AlarmField.Day -> DataValue(
                when (at.toLocalDate()) {
                    now.toLocalDate() -> "Today"
                    now.toLocalDate().plusDays(1) -> "Tomorrow"
                    else -> DataFormat.dateTime(at, "EEE")
                },
            )
            AlarmField.When -> {
                val mins = Duration.between(now, at).toMinutes().coerceAtLeast(0)
                DataValue(if (mins >= 60) "in ${mins / 60} h ${mins % 60} min" else "in $mins min", number = mins.toDouble())
            }
            AlarmField.IsSet -> DataValue("Alarm on", bool = true)
        }
    }

    /** "1h 52m" from minutes, for screen time. */
    fun hoursMinutes(minutes: Long): String = if (minutes >= 60) "${minutes / 60}h ${minutes % 60}m" else "${minutes}m"
}

/** The moon's phase from the date alone: the same everywhere on Earth, no internet needed. */
object MoonCalc {

    val names = listOf("New moon", "Waxing crescent", "First quarter", "Waxing gibbous", "Full moon", "Waning gibbous", "Last quarter", "Waning crescent")

    /** 0 at new moon, 0.5 at full moon, just under 1 at the next new moon. */
    fun fraction(now: LocalDateTime, zone: ZoneId = ZoneId.systemDefault()): Double {
        // Meeus, Astronomical Algorithms ch. 48: the phase angle from the mean elongation and
        // anomalies plus the largest correction terms. Good to a few hours.
        val jd = now.atZone(zone).toInstant().toEpochMilli() / 86_400_000.0 + 2440587.5
        val t = (jd - 2451545.0) / 36525.0
        fun r(deg: Double) = Math.toRadians(deg)
        val d = 297.8501921 + 445267.1114034 * t
        val m = 357.5291092 + 35999.0502909 * t
        val mm = 134.9633964 + 477198.8675055 * t
        val i = 180 - d - 6.289 * kotlin.math.sin(r(mm)) + 2.100 * kotlin.math.sin(r(m)) - 1.274 * kotlin.math.sin(r(2 * d - mm)) -
            0.658 * kotlin.math.sin(r(2 * d)) - 0.214 * kotlin.math.sin(r(2 * mm)) - 0.110 * kotlin.math.sin(r(d))
        val elongation = ((180 - i) % 360 + 360) % 360
        return elongation / 360.0
    }

    /** Which of the eight phases (0 = new moon … 4 = full moon). */
    fun index(now: LocalDateTime, zone: ZoneId = ZoneId.systemDefault()): Int = ((fraction(now, zone) * 8 + 0.5).toInt()) % 8

    fun value(now: LocalDateTime, zone: ZoneId, field: SunField): DataValue {
        val f = fraction(now, zone)
        return when (field) {
            SunField.MoonPhase -> DataValue(names[index(now, zone)], number = index(now, zone).toDouble())
            else -> {
                val lit = (1 - kotlin.math.cos(2 * Math.PI * f)) / 2 * 100
                DataValue("${lit.roundToInt()}%", number = lit)
            }
        }
    }
}
