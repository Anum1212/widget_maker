package dev.widgetmaker.app.providers

import android.app.NotificationManager
import android.bluetooth.BluetoothManager
import android.media.AudioDeviceInfo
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
 * permission. Wi-Fi uses the install-time ACCESS_WIFI_STATE; Bluetooth on/off needs no permission on
 * Android 12+ (and the install-time BLUETOOTH before that). The connected headphones' name comes
 * from the audio outputs, which needs no permission either. Reads are cheap,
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
            runCatching { context.getSystemService(BluetoothManager::class.java)?.adapter?.isEnabled }.getOrNull()?.let { put(DeviceField.BluetoothOn, bool(it)) }
            put(DeviceField.BluetoothAudio, DataValue(bluetoothAudioName()))
        }
    }

    /** Name of the Bluetooth headphones, speaker or car the phone is playing through, or "". */
    private fun bluetoothAudioName(): String {
        val bt = setOf(AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_BLUETOOTH_SCO, AudioDeviceInfo.TYPE_HEARING_AID, 26 /* BLE headset */, 27 /* BLE speaker */)
        return runCatching {
            context.getSystemService(AudioManager::class.java).getDevices(AudioManager.GET_DEVICES_OUTPUTS)
                .firstOrNull { it.type in bt }?.productName?.toString().orEmpty()
        }.getOrDefault("")
    }

    companion object {
        /** System broadcasts that mean a quick-settings state may have changed. */
        val CHANGES = listOf(
            "android.bluetooth.adapter.action.STATE_CHANGED",
            "android.bluetooth.a2dp.profile.action.CONNECTION_STATE_CHANGED",
            "android.net.wifi.WIFI_STATE_CHANGED",
            "android.intent.action.AIRPLANE_MODE",
            "android.os.action.POWER_SAVE_MODE_CHANGED",
            "android.app.action.INTERRUPTION_FILTER_CHANGED",
            "android.media.RINGER_MODE_CHANGED",
            "android.location.MODE_CHANGED",
        )
    }
}
