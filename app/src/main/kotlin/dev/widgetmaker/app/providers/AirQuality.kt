package dev.widgetmaker.app.providers

import android.content.Context
import dev.widgetmaker.app.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlin.math.abs

/** One air-quality reading on the US AQI scale. PM values are concentrations in µg/m³. */
data class AirReading(
    val aqi: Int,
    val pm25: Double?,
    val pm10: Double?,
    /** The monitoring station's name, or blank. */
    val station: String,
    /** "WAQI" or "Open-Meteo". */
    val source: String,
    val fetchedAt: Long,
) {
    fun encode(): String = JSONObject().apply {
        put("aqi", aqi)
        pm25?.let { put("pm25", it) }
        pm10?.let { put("pm10", it) }
        put("station", station)
        put("source", source)
        put("at", fetchedAt)
    }.toString()

    companion object {
        fun decode(s: String?): AirReading? = s?.let {
            runCatching {
                val o = JSONObject(it)
                AirReading(
                    o.getInt("aqi"),
                    o.optDouble("pm25").takeIf { v -> !v.isNaN() },
                    o.optDouble("pm10").takeIf { v -> !v.isNaN() },
                    o.optString("station"), o.optString("source"), o.optLong("at"),
                )
            }.getOrNull()
        }
    }
}

/**
 * Air quality for a place: the nearest ground station from WAQI (aqicn.org) when a token is set,
 * otherwise Open-Meteo's model. Readings are kept for 30 minutes per place.
 */
class AirQualityRepository(context: Context, private val token: String = BuildConfig.WAQI_TOKEN) {
    private val prefs = context.getSharedPreferences("air_quality", Context.MODE_PRIVATE)

    /** The reading for ([lat], [lon]), or null when every source failed. Never throws. */
    suspend fun current(lat: Double, lon: Double): AirReading? {
        cached(lat, lon)?.let { return it }
        val fresh = (if (token.isNotBlank()) attempt { waqi(lat, lon) } else null) ?: attempt { openMeteo(lat, lon) }
        if (fresh != null) {
            prefs.edit().putString("reading", fresh.encode()).putFloat("lat", lat.toFloat()).putFloat("lon", lon.toFloat()).apply()
        }
        return fresh
    }

    private fun cached(lat: Double, lon: Double): AirReading? {
        val r = AirReading.decode(prefs.getString("reading", null)) ?: return null
        val samePlace = abs(prefs.getFloat("lat", 999f) - lat) < 0.05 && abs(prefs.getFloat("lon", 999f) - lon) < 0.05
        return r.takeIf { samePlace && System.currentTimeMillis() - it.fetchedAt < TTL_MS }
    }

    private suspend fun attempt(block: suspend () -> AirReading?): AirReading? = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        null
    }

    private suspend fun waqi(lat: Double, lon: Double): AirReading? = withContext(Dispatchers.IO) {
        val o = get("https://api.waqi.info/feed/geo:%.3f;%.3f/?token=%s".format(Locale.US, lat, lon, token))
        if (o.optString("status") != "ok") return@withContext null
        val d = o.getJSONObject("data")
        val aqi = d.opt("aqi").toString().toIntOrNull() ?: return@withContext null
        val iaqi = d.optJSONObject("iaqi")
        fun sub(key: String) = iaqi?.optJSONObject(key)?.optDouble("v")?.takeIf { !it.isNaN() }
        AirReading(
            aqi = aqi,
            pm25 = sub("pm25")?.let { concentration(it, PM25) },
            pm10 = sub("pm10")?.let { concentration(it, PM10) },
            station = d.optJSONObject("city")?.optString("name").orEmpty(),
            source = "WAQI",
            fetchedAt = System.currentTimeMillis(),
        )
    }

    private suspend fun openMeteo(lat: Double, lon: Double): AirReading? = withContext(Dispatchers.IO) {
        val now = get(
            "https://air-quality-api.open-meteo.com/v1/air-quality?latitude=%.3f&longitude=%.3f&current=us_aqi,pm2_5,pm10".format(Locale.US, lat, lon),
        ).getJSONObject("current")
        val aqi = now.optDouble("us_aqi").takeIf { !it.isNaN() } ?: return@withContext null
        AirReading(
            aqi = Math.round(aqi).toInt(),
            pm25 = now.optDouble("pm2_5").takeIf { !it.isNaN() },
            pm10 = now.optDouble("pm10").takeIf { !it.isNaN() },
            station = "",
            source = "Open-Meteo",
            fetchedAt = System.currentTimeMillis(),
        )
    }

    private fun get(url: String): JSONObject {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 10_000
        c.readTimeout = 10_000
        c.setRequestProperty("User-Agent", "WidgetStudio")
        try {
            if (c.responseCode !in 200..299) error("Air quality answered ${c.responseCode}")
            return JSONObject(c.inputStream.bufferedReader().use { it.readText() })
        } finally {
            c.disconnect()
        }
    }

    private companion object {
        const val TTL_MS = 30 * 60 * 1000L

        /** US EPA breakpoints: concentration low/high against AQI low/high. */
        val PM25 = listOf(
            doubleArrayOf(0.0, 12.0, 0.0, 50.0), doubleArrayOf(12.1, 35.4, 51.0, 100.0), doubleArrayOf(35.5, 55.4, 101.0, 150.0),
            doubleArrayOf(55.5, 150.4, 151.0, 200.0), doubleArrayOf(150.5, 250.4, 201.0, 300.0), doubleArrayOf(250.5, 500.4, 301.0, 500.0),
        )
        val PM10 = listOf(
            doubleArrayOf(0.0, 54.0, 0.0, 50.0), doubleArrayOf(55.0, 154.0, 51.0, 100.0), doubleArrayOf(155.0, 254.0, 101.0, 150.0),
            doubleArrayOf(255.0, 354.0, 151.0, 200.0), doubleArrayOf(355.0, 424.0, 201.0, 300.0), doubleArrayOf(425.0, 604.0, 301.0, 500.0),
        )

        /** WAQI reports each pollutant as its own AQI value; this turns it back into µg/m³. */
        fun concentration(index: Double, table: List<DoubleArray>): Double {
            val (cLo, cHi, iLo, iHi) = table.firstOrNull { index <= it[3] } ?: table.last()
            return cLo + (index.coerceAtMost(iHi) - iLo) * (cHi - cLo) / (iHi - iLo)
        }
    }
}
