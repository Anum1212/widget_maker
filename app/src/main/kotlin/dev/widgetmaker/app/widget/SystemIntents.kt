package dev.widgetmaker.app.widget

import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.AlarmClock
import android.provider.Settings
import dev.widgetmaker.model.SystemTarget
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Where a quick-settings tile goes. Since Android 10, apps can't switch Wi-Fi, Bluetooth or mobile
 * data themselves, so tiles open the system's own panel (a pop-up on 10+) or settings screen.
 */
object SystemIntents {
    /** Weather apps phones ship with, most likely first. */
    private val weatherApps = listOf(
        "com.sec.android.daemonapp", // Samsung Weather
        "com.google.android.apps.weather", "com.miui.weather2", "com.oplus.weather", "net.oneplus.weather",
        "com.huawei.android.totemweather", "com.motorola.weather", "com.accuweather.android", "com.weather.Weather",
    )

    /** Like [forTarget], but finds the phone's own apps where Android has no standard way in. */
    fun forTarget(context: Context, target: SystemTarget): Intent {
        val pm = context.packageManager
        // Every redraw asks for these; looking an app up each time is slow (and the calendar link makes
        // the calendar refuse us a read each time), so the answer is kept for a few minutes.
        fun Intent.opens() = remember(target) { resolveActivity(pm) != null }
        return when (target) {
            SystemTarget.Weather -> weatherApp(pm)?.let(pm::getLaunchIntentForPackage)
                ?: Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://www.google.com/search?q=weather"))
            SystemTarget.Battery -> Intent(Intent.ACTION_POWER_USAGE_SUMMARY).takeIf { it.opens() } ?: Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS)
            SystemTarget.Alarms -> forTarget(target).takeIf { it.opens() } ?: Intent(android.provider.AlarmClock.ACTION_SET_ALARM)
            SystemTarget.CalendarApp -> forTarget(target).takeIf { it.opens() }
                ?: Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALENDAR)
            SystemTarget.ScreenTime -> ScreenTimeActivity.intent(context)
            else -> forTarget(target)
        }
    }

    private const val KEEP_MS = 5 * 60_000L
    private val known = java.util.concurrent.ConcurrentHashMap<SystemTarget, Pair<Long, Boolean>>()
    @Volatile private var weather: Pair<Long, String?>? = null

    private fun remember(target: SystemTarget, check: () -> Boolean): Boolean {
        val now = System.currentTimeMillis()
        known[target]?.takeIf { now - it.first < KEEP_MS }?.let { return it.second }
        return check().also { known[target] = now to it }
    }

    private fun weatherApp(pm: android.content.pm.PackageManager): String? {
        val now = System.currentTimeMillis()
        weather?.takeIf { now - it.first < KEEP_MS }?.let { return it.second }
        return weatherApps.firstOrNull { pm.getLaunchIntentForPackage(it) != null }.also { weather = now to it }
    }

    fun forTarget(target: SystemTarget): Intent = when (target) {
        SystemTarget.Wifi -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) Intent(Settings.Panel.ACTION_WIFI) else Intent(Settings.ACTION_WIFI_SETTINGS)
        SystemTarget.Bluetooth -> Intent(Settings.ACTION_BLUETOOTH_SETTINGS)
        SystemTarget.MobileData -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY) else Intent(Settings.ACTION_DATA_ROAMING_SETTINGS)
        SystemTarget.Volume -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) Intent(Settings.Panel.ACTION_VOLUME) else Intent(Settings.ACTION_SOUND_SETTINGS)
        SystemTarget.DoNotDisturb -> Intent("android.settings.ZEN_MODE_SETTINGS")
        SystemTarget.Airplane -> Intent(Settings.ACTION_AIRPLANE_MODE_SETTINGS)
        SystemTarget.Location -> Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
        SystemTarget.Display -> Intent(Settings.ACTION_DISPLAY_SETTINGS)
        SystemTarget.BatterySaver -> Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS)
        SystemTarget.Alarms -> Intent(AlarmClock.ACTION_SHOW_ALARMS)
        SystemTarget.CalendarApp -> Intent(Intent.ACTION_VIEW, android.net.Uri.parse("content://com.android.calendar/time/" + System.currentTimeMillis()))
        SystemTarget.Weather -> Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://www.google.com/search?q=weather"))
        SystemTarget.Battery -> Intent(Intent.ACTION_POWER_USAGE_SUMMARY)
        SystemTarget.ScreenTime -> Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
    }
}

/** Flashlight toggle. No permission is needed to switch the torch. */
object Torch {
    suspend fun toggle(context: Context) {
        val cm = context.getSystemService(CameraManager::class.java) ?: return
        val id = runCatching {
            cm.cameraIdList.firstOrNull { cm.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true }
        }.getOrNull() ?: return
        // The current state only arrives through a callback, which fires right after registering.
        val state = CompletableDeferred<Boolean>()
        val cb = object : CameraManager.TorchCallback() {
            override fun onTorchModeChanged(cameraId: String, enabled: Boolean) { if (cameraId == id) state.complete(enabled) }
        }
        cm.registerTorchCallback(cb, Handler(Looper.getMainLooper()))
        val on = withTimeoutOrNull(600) { state.await() } ?: false
        cm.unregisterTorchCallback(cb)
        runCatching { cm.setTorchMode(id, !on) }
    }
}
