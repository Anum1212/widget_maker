package dev.widgetmaker.app.providers

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDate

/**
 * Steps walked today, from the hardware step counter. Nothing leaves the device.
 *
 * The sensor only reports "steps since the phone booted", so the provider keeps a small baseline
 * in SharedPreferences:
 *  - **New day:** the baseline becomes the last reading seen before midnight. Steps taken while
 *    nothing was reading (say 11:50 PM to 8 AM) count toward the new day; that's a slight
 *    over-count, but it never loses steps.
 *  - **Reboot:** the counter restarts at 0. Steps from before the reboot are carried over and
 *    the baseline resets to 0.
 * Widgets that show steps read the sensor on each redraw (every 15 minutes at least), which keeps
 * the baseline fresh.
 */
class StepsProvider(private val context: Context) {
    private val prefs = context.getSharedPreferences("steps", Context.MODE_PRIVATE)
    private val sensors = context.getSystemService(SensorManager::class.java)
    private val sensor: Sensor? = sensors?.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)

    val available: Boolean get() = sensor != null

    fun hasAccess(): Boolean = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q ||
        context.checkSelfPermission(Manifest.permission.ACTIVITY_RECOGNITION) == PackageManager.PERMISSION_GRANTED

    /** Updates the baseline with a raw sensor reading and returns today's steps. */
    @Synchronized
    fun record(counter: Float): Int {
        val today = LocalDate.now().toString()
        var base = prefs.getFloat("base", counter)
        var carried = prefs.getFloat("carried", 0f)
        val last = prefs.getFloat("last", counter)
        if (prefs.getString("date", null) != today) {
            base = if (counter >= last) last else 0f // see the class comment
            carried = 0f
        } else if (counter < last) { // rebooted: the counter started again from 0
            carried += last - base
            base = 0f
        }
        prefs.edit().putString("date", today).putFloat("base", base).putFloat("carried", carried).putFloat("last", counter).apply()
        return (carried + counter - base).toInt().coerceAtLeast(0)
    }

    /** Today's count from the last reading, without touching the sensor. Null if nothing was read today. */
    fun cached(): Int? {
        if (prefs.getString("date", null) != LocalDate.now().toString()) return null
        return (prefs.getFloat("carried", 0f) + prefs.getFloat("last", 0f) - prefs.getFloat("base", 0f)).toInt().coerceAtLeast(0)
    }

    fun flow(): Flow<Int?> {
        val s = sensor
        if (s == null || !hasAccess()) return flowOf(null)
        return callbackFlow {
            trySend(cached())
            val listener = object : SensorEventListener {
                override fun onSensorChanged(e: SensorEvent) { trySend(record(e.values[0])) }
                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
            }
            sensors.registerListener(listener, s, SensorManager.SENSOR_DELAY_NORMAL)
            awaitClose { sensors.unregisterListener(listener) }
        }.distinctUntilChanged()
    }

    /** A fresh reading for a widget redraw. The step counter reports its current value as soon as it's registered. */
    suspend fun readOnce(timeoutMs: Long = 1500): Int? =
        // The flow simply ends on phones without a step sensor or permission, so there may be no reading at all.
        withTimeoutOrNull(timeoutMs) { flow().firstOrNull { it != null } } ?: cached()
}
