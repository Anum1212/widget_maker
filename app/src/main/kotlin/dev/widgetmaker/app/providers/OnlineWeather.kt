package dev.widgetmaker.app.providers

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import dev.widgetmaker.app.widget.StudioWidgetProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

/**
 * Weather from Open-Meteo (open-meteo.com): free, no account and no key. Only the place goes out
 * (rough coordinates, or the city name to look up); nothing about the user or the device.
 */
object OpenMeteo {
    class Place(val lat: Double, val lon: Double, val name: String)
    class Forecast(
        val tempC: Double,
        val highC: Double?,
        val lowC: Double?,
        val code: Int,
        val days: List<DayWeather> = emptyList(),
        val humidity: Int? = null,
        val windKmh: Double? = null,
        val precipMm: Double? = null,
    )

    private fun get(url: String): JSONObject {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 10_000
        c.readTimeout = 10_000
        c.setRequestProperty("User-Agent", "WidgetStudio")
        try {
            if (c.responseCode !in 200..299) error("Open-Meteo answered ${c.responseCode}")
            return JSONObject(c.inputStream.bufferedReader().use { it.readText() })
        } finally {
            c.disconnect()
        }
    }

    /** The first place matching [name], or null when there is none. */
    suspend fun find(name: String): Place? = withContext(Dispatchers.IO) {
        val q = URLEncoder.encode(name.trim(), "UTF-8")
        val results = get("https://geocoding-api.open-meteo.com/v1/search?name=$q&count=1&language=en&format=json").optJSONArray("results")
        val r = results?.optJSONObject(0) ?: return@withContext null
        Place(r.getDouble("latitude"), r.getDouble("longitude"), r.optString("name"))
    }

    suspend fun forecast(lat: Double, lon: Double): Forecast = withContext(Dispatchers.IO) {
        val o = get(
            "https://api.open-meteo.com/v1/forecast?latitude=%.3f&longitude=%.3f".format(Locale.US, lat, lon) +
                "&current=temperature_2m,relative_humidity_2m,precipitation,wind_speed_10m,weather_code" +
                "&daily=temperature_2m_max,temperature_2m_min,precipitation_sum,precipitation_probability_max,wind_speed_10m_max,weather_code" +
                "&wind_speed_unit=kmh&precipitation_unit=mm&timezone=auto&forecast_days=7",
        )
        val now = o.getJSONObject("current")
        val daily = o.optJSONObject("daily")
        fun org.json.JSONArray?.num(i: Int) = this?.optDouble(i)?.takeIf { !it.isNaN() }
        Forecast(
            tempC = now.getDouble("temperature_2m"),
            highC = daily?.optJSONArray("temperature_2m_max")?.optDouble(0)?.takeIf { !it.isNaN() },
            lowC = daily?.optJSONArray("temperature_2m_min")?.optDouble(0)?.takeIf { !it.isNaN() },
            code = now.optInt("weather_code", 0),
            humidity = now.optDouble("relative_humidity_2m").takeIf { !it.isNaN() }?.let { Math.round(it).toInt() },
            windKmh = now.optDouble("wind_speed_10m").takeIf { !it.isNaN() },
            precipMm = now.optDouble("precipitation").takeIf { !it.isNaN() },
            days = daily?.let { d ->
                val hi = d.optJSONArray("temperature_2m_max")
                val lo = d.optJSONArray("temperature_2m_min")
                val codes = d.optJSONArray("weather_code")
                val rainSum = d.optJSONArray("precipitation_sum")
                val rainChance = d.optJSONArray("precipitation_probability_max")
                val windMax = d.optJSONArray("wind_speed_10m_max")
                (0 until (hi?.length() ?: 0)).mapNotNull { i ->
                    val h = hi?.optDouble(i)?.takeIf { !it.isNaN() } ?: return@mapNotNull null
                    val l = lo?.optDouble(i)?.takeIf { !it.isNaN() } ?: return@mapNotNull null
                    DayWeather(
                        h, l, condition(codes?.optInt(i, 0) ?: 0),
                        rainChance = rainChance.num(i)?.let { Math.round(it).toInt() },
                        rainMm = rainSum.num(i),
                        windMaxKmh = windMax.num(i),
                    )
                }
            }.orEmpty(),
        )
    }

    /** WMO weather codes in plain words. The widgets sort these into skies (see Sky.from). */
    fun condition(code: Int): String = when (code) {
        0 -> "Clear"
        1 -> "Mostly sunny"
        2 -> "Partly cloudy"
        3 -> "Overcast"
        45, 48 -> "Fog"
        51, 53, 55 -> "Drizzle"
        56, 57 -> "Freezing drizzle"
        61, 63 -> "Rain"
        65 -> "Heavy rain"
        66, 67 -> "Freezing rain"
        71, 73, 75 -> "Snow"
        77 -> "Snow grains"
        80, 81 -> "Rain showers"
        82 -> "Heavy showers"
        85, 86 -> "Snow showers"
        95 -> "Thunderstorm"
        96, 99 -> "Thunderstorm with hail"
        else -> "Clear"
    }
}

/** Where online weather is for, and whether it is on. Kept with the rest of the weather settings. */
class OnlineWeatherSettings(context: Context) {
    private val prefs = context.getSharedPreferences("weather_online", Context.MODE_PRIVATE)

    var enabled: Boolean
        get() = prefs.getBoolean("enabled", false)
        set(v) = prefs.edit().putBoolean("enabled", v).apply()

    /** True: the phone's rough location. False: [city]. */
    var useLocation: Boolean
        get() = prefs.getBoolean("useLocation", true)
        set(v) = prefs.edit().putBoolean("useLocation", v).apply()

    var city: String
        get() = prefs.getString("city", "") ?: ""
        set(v) = prefs.edit().putString("city", v).apply()

    /** The last error, shown under the switch, or blank. */
    var lastError: String
        get() = prefs.getString("error", "") ?: ""
        set(v) = prefs.edit().putString("error", v).apply()
}

/** Fetches weather now and saves it like any other source; every widget redraws. */
object WeatherSync {
    private const val PERIODIC = "online-weather"
    private const val NOW = "online-weather-now"

    /** Turns the hourly refresh on or off to match the settings, and fetches once when on. */
    fun schedule(context: Context) {
        val wm = WorkManager.getInstance(context)
        if (!OnlineWeatherSettings(context).enabled) {
            wm.cancelUniqueWork(PERIODIC)
            return
        }
        val online = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
        wm.enqueueUniquePeriodicWork(
            PERIODIC, ExistingPeriodicWorkPolicy.UPDATE,
            PeriodicWorkRequestBuilder<WeatherWorker>(1, TimeUnit.HOURS).setConstraints(online).build(),
        )
        wm.enqueueUniqueWork(NOW, ExistingWorkPolicy.REPLACE, OneTimeWorkRequestBuilder<WeatherWorker>().setConstraints(online).setInputData(workDataOf(WeatherWorker.FORCE to true)).build())
    }

    /** One fetch. Returns an error the user can act on, or null when it worked. */
    suspend fun update(context: Context): String? {
        val settings = OnlineWeatherSettings(context)
        val error = runCatching {
            val place = if (settings.useLocation) {
                val loc = location(context) ?: return@runCatching "Couldn't get your location. Turn location on, or pick a city."
                OpenMeteo.Place(loc.latitude, loc.longitude, cityName(context, loc))
            } else {
                if (settings.city.isBlank()) return@runCatching "Type a city first."
                OpenMeteo.find(settings.city) ?: return@runCatching "Couldn't find “${settings.city}”. Check the spelling."
            }
            val (f, air) = coroutineScope {
                val forecast = async { OpenMeteo.forecast(place.lat, place.lon) }
                val air = async { AirQualityRepository(context).current(place.lat, place.lon) }
                forecast.await() to air.await()
            }
            val weather = WeatherProvider(context)
            weather.save(
                WeatherInfo(
                    f.tempC, f.highC, f.lowC, OpenMeteo.condition(f.code), System.currentTimeMillis(), "Open-Meteo", place.name, f.days,
                    humidity = f.humidity, windKmh = f.windKmh, precipMm = f.precipMm,
                    air = air ?: weather.current()?.air?.takeIf { System.currentTimeMillis() - it.fetchedAt < 3 * 60 * 60 * 1000L },
                ),
            )
            null
        }.getOrElse { "No connection to Open-Meteo. It will try again later." }
        settings.lastError = error ?: ""
        if (error == null) StudioWidgetProvider.refreshAll(context)
        DeviceData.get(context).refresh()
        return error
    }

    fun hasLocationPermission(context: Context) =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    /** The freshest rough location the phone already has, or a new one (Android 11+). */
    @SuppressLint("MissingPermission")
    private suspend fun location(context: Context): Location? {
        if (!hasLocationPermission(context)) return null
        val lm = context.getSystemService(LocationManager::class.java) ?: return null
        val providers = listOf(LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER, LocationManager.GPS_PROVIDER)
        val known = providers.mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }.maxByOrNull { it.time }
        val fresh = known != null && System.currentTimeMillis() - known.time < 3 * 60 * 60 * 1000L
        if (fresh || Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return known
        val provider = providers.firstOrNull { runCatching { lm.isProviderEnabled(it) }.getOrDefault(false) && it != LocationManager.PASSIVE_PROVIDER } ?: return known
        return withTimeoutOrNull(15_000) {
            suspendCancellableCoroutine<Location?> { cont ->
                val cancel = android.os.CancellationSignal()
                cont.invokeOnCancellation { cancel.cancel() }
                lm.getCurrentLocation(provider, cancel, ContextCompat.getMainExecutor(context)) { cont.resume(it) }
            }
        } ?: known
    }

    /** The town for [loc], from the phone's own geocoder. Blank when it can't tell. */
    private suspend fun cityName(context: Context, loc: Location): String = withContext(Dispatchers.IO) {
        if (!Geocoder.isPresent()) return@withContext ""
        runCatching {
            @Suppress("DEPRECATION")
            Geocoder(context, Locale.getDefault()).getFromLocation(loc.latitude, loc.longitude, 1)?.firstOrNull()
                ?.let { it.locality ?: it.subAdminArea ?: it.adminArea }
        }.getOrNull() ?: ""
    }
}

class WeatherWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        if (!OnlineWeatherSettings(applicationContext).enabled) return Result.success()
        val last = WeatherProvider(applicationContext).current()
        val fresh = last?.source == "Open-Meteo" && System.currentTimeMillis() - last.updatedAt < FRESH_MS
        if (fresh && !inputData.getBoolean(FORCE, false)) return Result.success()
        val error = WeatherSync.update(applicationContext)
        // Missing location or a bad city won't fix itself; a dropped connection might.
        return if (error != null && error.startsWith("No connection")) Result.retry() else Result.success()
    }

    companion object {
        const val FORCE = "force"
        private const val FRESH_MS = 30 * 60 * 1000L
    }
}
