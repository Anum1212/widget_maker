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
import kotlin.math.roundToInt

/**
 * Phone settings for quick-settings tiles. These on/off states can be read without a runtime
 * permission. Wi-Fi uses the install-time ACCESS_WIFI_STATE; Bluetooth on/off needs no permission on
 * Android 12+ (and the install-time BLUETOOTH before that). The connected headphones' name comes
 * from the audio outputs, which needs no permission either. Reads are cheap,
 * so the editor re-reads every second and widgets read on each redraw.
 *
 * Also RAM, storage and the battery sensor's temperature (no permission), the Wi-Fi network's
 * name (precise location, which Android requires for it) and the connected Bluetooth device and
 * its battery ("Nearby devices" on Android 12+). Without those permissions the values are blank.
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
            putAll(memoryAndStorage())
            putAll(levels())
            putAll(DataUsage.get(context).fields())
            putAll(AppUsage.get(context).fields())
            putAll(dev.widgetmaker.app.water.WaterLog.get(context).fields())
            putAll(FactSource.fields(context))
            phoneTemperature()?.let { put(DeviceField.PhoneTemp, DataValue("${it.toInt()}°", number = it)) }
            put(DeviceField.WifiName, DataValue(wifiName()))
            val (btName, btBattery) = bluetoothDevice()
            put(DeviceField.BtName, DataValue(btName))
            put(DeviceField.BtBattery, btBattery?.let { DataValue("$it%", number = it.toDouble()) } ?: DataValue(""))
        }
    }

    /**
     * Media and ring volume as a share of their own maximum, and screen brightness from its
     * setting. Brightness is stored 0 to 255 on most phones; the slider position is close to that share.
     */
    private fun levels(): Map<DeviceField, DataValue> = buildMap {
        fun pct(v: Int) = DataValue("$v%", number = v.toDouble())
        runCatching {
            val audio = context.getSystemService(AudioManager::class.java)
            fun level(stream: Int) = audio.getStreamMaxVolume(stream).takeIf { it > 0 }?.let { (audio.getStreamVolume(stream) * 100f / it).roundToInt() }
            level(AudioManager.STREAM_MUSIC)?.let { put(DeviceField.MediaVolume, pct(it)) }
            level(AudioManager.STREAM_RING)?.let { put(DeviceField.RingVolume, pct(it)) }
        }
        runCatching { Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS) }.getOrNull()?.let {
            put(DeviceField.Brightness, pct((it * 100f / 255f).roundToInt().coerceIn(0, 100)))
        }
    }

    /** RAM from the system's memory info and storage from the phone's own data partition. Sizes are in GB. */
    private fun memoryAndStorage(): Map<DeviceField, DataValue> = buildMap {
        runCatching {
            val info = android.app.ActivityManager.MemoryInfo().also { context.getSystemService(android.app.ActivityManager::class.java).getMemoryInfo(it) }
            putSizes(info.totalMem, info.totalMem - info.availMem, DeviceField.RamTotal, DeviceField.RamUsed, DeviceField.RamFree, DeviceField.RamPercent, sizes = RamSizes)
        }
        runCatching {
            val fs = android.os.StatFs(android.os.Environment.getDataDirectory().path)
            putSizes(fs.totalBytes, fs.totalBytes - fs.availableBytes, DeviceField.StorageTotal, DeviceField.StorageUsed, DeviceField.StorageFree, DeviceField.StoragePercent, sizes = DiskSizes)
        }
    }

    private fun MutableMap<DeviceField, DataValue>.putSizes(
        total: Long, used: Long, totalF: DeviceField, usedF: DeviceField, freeF: DeviceField, pctF: DeviceField, sizes: List<Double>,
    ) {
        if (total <= 0) return
        // Phones sell as 8 GB or 128 GB; the system reports a bit less, so the total rounds up to the size on the box.
        val boxed = nominal(total, sizes)
        put(totalF, size(boxed))
        put(usedF, size(gb(used)))
        put(freeF, size(gb(total - used)))
        val pct = (used * 100.0 / total).toInt()
        put(pctF, DataValue("$pct%", number = pct.toDouble()))
    }

    private fun gb(bytes: Long) = bytes / 1_000_000_000.0

    /** The nearest size sold at or above [bytes], from [sizes]. */
    private fun nominal(bytes: Long, sizes: List<Double>): Double {
        val g = gb(bytes)
        return sizes.firstOrNull { it >= g * 0.98 } ?: g
    }

    /** "5.2 GB", "128 GB", "1.5 TB"; the number stays in GB. */
    private fun size(g: Double): DataValue {
        val text = when {
            g >= 1000 -> "%.1f TB".format(g / 1000).replace(".0 ", " ")
            g >= 100 -> "${g.roundToInt()} GB"
            else -> "%.1f GB".format(g).replace(".0 ", " ")
        }
        return DataValue(text, number = (g * 10).roundToInt() / 10.0)
    }

    /** The battery sensor's temperature in °C, from the sticky battery broadcast (no permission needed). */
    private fun phoneTemperature(): Double? = runCatching {
        val i = context.registerReceiver(null, android.content.IntentFilter(android.content.Intent.ACTION_BATTERY_CHANGED))
        i?.getIntExtra(android.os.BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)?.takeIf { it != Int.MIN_VALUE }?.div(10.0)
    }.getOrNull()

    /**
     * The Wi-Fi network's name, "Not connected" off Wi-Fi, or "Wi-Fi" when the name is hidden.
     * Android only shares the name with apps allowed precise location, and only while location is on.
     */
    @Suppress("DEPRECATION")
    private fun wifiName(): String = runCatching {
        val cm = context.getSystemService(android.net.ConnectivityManager::class.java)
        val onWifi = cm.getNetworkCapabilities(cm.activeNetwork)?.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI) == true
        if (!onWifi) return "Not connected"
        val ssid = context.getSystemService(WifiManager::class.java).connectionInfo?.ssid.orEmpty().removeSurrounding("\"")
        ssid.takeUnless { it.isBlank() || it == "<unknown ssid>" || it == "0x" } ?: "Wi-Fi"
    }.getOrDefault("")

    /**
     * The connected Bluetooth device's name and battery %, like earbuds or a watch. Needs the
     * "Nearby devices" permission on Android 12+. Battery comes from what the device reports to
     * Android (what the status bar shows); null when it doesn't report one.
     */
    @android.annotation.SuppressLint("MissingPermission")
    private fun bluetoothDevice(): Pair<String, Int?> = runCatching {
        if (android.os.Build.VERSION.SDK_INT >= 31 &&
            context.checkSelfPermission(android.Manifest.permission.BLUETOOTH_CONNECT) != android.content.pm.PackageManager.PERMISSION_GRANTED
        ) return "Not allowed" to null
        val adapter = context.getSystemService(BluetoothManager::class.java)?.adapter ?: return "" to null
        if (!adapter.isEnabled) return "Bluetooth off" to null
        val connected = adapter.bondedDevices.orEmpty().filter { d ->
            runCatching { d.javaClass.getMethod("isConnected").invoke(d) as Boolean }.getOrDefault(false)
        }
        fun battery(d: android.bluetooth.BluetoothDevice) =
            runCatching { d.javaClass.getMethod("getBatteryLevel").invoke(d) as Int }.getOrDefault(-1).takeIf { it in 0..100 }
        // Prefer one that reports its battery (earbuds, a watch) over one that doesn't (a car).
        val pick = connected.firstOrNull { battery(it) != null } ?: connected.firstOrNull() ?: return "Not connected" to null
        (if (android.os.Build.VERSION.SDK_INT >= 30) pick.alias ?: pick.name else pick.name).orEmpty() to battery(pick)
    }.getOrDefault("" to null)

    /** Name of the Bluetooth headphones, speaker or car the phone is playing through, or "". */
    private fun bluetoothAudioName(): String {
        val bt = setOf(AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_BLUETOOTH_SCO, AudioDeviceInfo.TYPE_HEARING_AID, 26 /* BLE headset */, 27 /* BLE speaker */)
        return runCatching {
            context.getSystemService(AudioManager::class.java).getDevices(AudioManager.GET_DEVICES_OUTPUTS)
                .firstOrNull { it.type in bt }?.productName?.toString().orEmpty()
        }.getOrDefault("")
    }

    companion object {
        private val RamSizes = listOf(1.0, 2.0, 3.0, 4.0, 6.0, 8.0, 10.0, 12.0, 16.0, 18.0, 24.0, 32.0)
        private val DiskSizes = listOf(8.0, 16.0, 32.0, 64.0, 128.0, 256.0, 512.0, 1000.0, 2000.0)

        /** System broadcasts that mean a quick-settings state may have changed. */
        val CHANGES = listOf(
            "android.bluetooth.adapter.action.STATE_CHANGED",
            "android.bluetooth.a2dp.profile.action.CONNECTION_STATE_CHANGED",
            "android.net.wifi.WIFI_STATE_CHANGED",
            "android.intent.action.AIRPLANE_MODE",
            "android.os.action.POWER_SAVE_MODE_CHANGED",
            "android.app.action.INTERRUPTION_FILTER_CHANGED",
            "android.media.RINGER_MODE_CHANGED",
            "android.media.VOLUME_CHANGED_ACTION",
            "android.location.MODE_CHANGED",
            // Wi-Fi network joined or left, Bluetooth devices connecting and their battery reports.
            "android.net.wifi.STATE_CHANGE",
            "android.net.conn.CONNECTIVITY_CHANGE",
            "android.bluetooth.device.action.ACL_CONNECTED",
            "android.bluetooth.device.action.ACL_DISCONNECTED",
            "android.bluetooth.device.action.BATTERY_LEVEL_CHANGED",
        )
    }
}
