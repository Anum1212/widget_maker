package dev.widgetmaker.app.providers

import android.app.NotificationManager
import android.content.Context
import android.content.res.Configuration
import android.location.LocationManager
import android.media.AudioManager
import android.net.wifi.WifiManager
import android.os.PowerManager
import android.provider.Settings
import dev.widgetmaker.model.DataValue
import dev.widgetmaker.model.DeviceField

/**
 * Phone settings for quick-settings tiles. Every value here can be read without a runtime
 * permission (Wi-Fi state uses the install-time ACCESS_WIFI_STATE). Bluetooth isn't included,
 * because reading it needs the "Nearby devices" permission on Android 12+. Reads are cheap,
 * so the editor re-reads every second and widgets read on each redraw.
 */
class DeviceStateProvider(private val context: Context) {
    fun read(): Map<DeviceField, DataValue> {
        val cr = context.contentResolver
        fun bool(on: Boolean) = DataValue(if (on) "On" else "Off", bool = on)
        return buildMap {
            runCatching { context.getSystemService(WifiManager::class.java).isWifiEnabled }.getOrNull()?.let { put(DeviceField.WifiOn, bool(it)) }
            put(DeviceField.AirplaneOn, bool(Settings.Global.getInt(cr, Settings.Global.AIRPLANE_MODE_ON, 0) == 1))
            runCatching { context.getSystemService(NotificationManager::class.java).currentInterruptionFilter }.getOrNull()?.let {
                put(DeviceField.DoNotDisturb, bool(it != NotificationManager.INTERRUPTION_FILTER_ALL && it != NotificationManager.INTERRUPTION_FILTER_UNKNOWN))
            }
            when (context.getSystemService(AudioManager::class.java).ringerMode) {
                AudioManager.RINGER_MODE_SILENT -> put(DeviceField.RingerMode, DataValue("Silent"))
                AudioManager.RINGER_MODE_VIBRATE -> put(DeviceField.RingerMode, DataValue("Vibrate"))
                else -> put(DeviceField.RingerMode, DataValue("Sound"))
            }
            put(DeviceField.DarkMode, bool((context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES))
            put(DeviceField.AutoRotate, bool(Settings.System.getInt(cr, Settings.System.ACCELEROMETER_ROTATION, 0) == 1))
            runCatching { context.getSystemService(LocationManager::class.java).isLocationEnabled }.getOrNull()?.let { put(DeviceField.LocationOn, bool(it)) }
            put(DeviceField.BatterySaver, bool(context.getSystemService(PowerManager::class.java).isPowerSaveMode))
        }
    }
}
