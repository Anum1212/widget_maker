package dev.widgetmaker.render

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot

/**
 * Which way is down on the screen, for hourglass sand that stays level. [angle] is how far, in
 * degrees, a level line turns on screen (clockwise positive) when the phone is turned like a
 * steering wheel. Lying flat it eases back to 0, since sand has no side to slide to.
 */
object PhoneSway : SensorEventListener {
    @Volatile var angle = 0f
        private set
    private val listeners = CopyOnWriteArrayList<(Float) -> Unit>()
    private var manager: SensorManager? = null
    private var told = 0f

    /** Calls [onChange] while listening, on the sensor thread. Returns the call that stops it. */
    fun listen(context: Context, onChange: (Float) -> Unit): () -> Unit {
        synchronized(this) {
            listeners += onChange
            if (manager == null) {
                val sm = context.applicationContext.getSystemService(Context.SENSOR_SERVICE) as SensorManager
                val sensor = sm.getDefaultSensor(Sensor.TYPE_GRAVITY) ?: sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
                if (sensor != null) {
                    manager = sm
                    // About 20 readings a second.
                    sm.registerListener(this, sensor, 50_000)
                }
            }
        }
        return {
            synchronized(this) {
                listeners -= onChange
                if (listeners.isEmpty()) {
                    manager?.unregisterListener(this)
                    manager = null
                    angle = 0f
                    told = 0f
                }
            }
        }
    }

    override fun onSensorChanged(e: SensorEvent) {
        val ax = e.values[0]
        val ay = e.values[1]
        val flat = hypot(ax, ay)
        // Turned clockwise by θ, the sensor reads (-g·sinθ, g·cosθ): the level line turns back by θ.
        val raw = Math.toDegrees(atan2(ax.toDouble(), ay.toDouble())).toFloat()
        // Lying flat there is no "down" on the screen: ease off between 1.5 and 4.5 m/s².
        val weight = ((flat - 1.5f) / 3f).coerceIn(0f, 1f)
        val target = (raw * weight).coerceIn(-50f, 50f)
        val next = if (abs(target - angle) < 0.5f) target else angle + (target - angle) * 0.5f
        if (!next.isFinite()) return
        angle = next
        if (abs(next - told) >= 1f) {
            told = next
            listeners.forEach { it(next) }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
