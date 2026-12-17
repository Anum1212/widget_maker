package dev.widgetmaker.editor

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import kotlin.math.abs

/**
 * How far the phone is tilted from the way it was being held, in degrees: first = forward/back
 * (top away is positive), second = left/right (right side away is positive). It slowly re-centres,
 * so holding the phone at any angle settles back to flat. Only listens while [enabled].
 */
@Composable
fun rememberPhoneTilt(enabled: Boolean): State<Pair<Float, Float>> {
    val context = LocalContext.current
    DisposableEffect(enabled) {
        if (!enabled) return@DisposableEffect onDispose { }
        PhoneTilt.start(context)
        onDispose { PhoneTilt.stop() }
    }
    return if (enabled) PhoneTilt.tilt else remember { mutableStateOf(0f to 0f) }
}

/** One sensor listener shared by every 3D preview, however many are on screen. */
private object PhoneTilt : SensorEventListener {
    private const val RANGE = 14f
    val tilt = mutableStateOf(0f to 0f)
    private var users = 0
    private var manager: SensorManager? = null
    private val rot = FloatArray(9)
    private val angles = FloatArray(3)
    private var base: FloatArray? = null
    private var shown = 0f to 0f

    fun start(context: Context) {
        if (users++ > 0) return
        val sm = context.applicationContext.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val sensor = sm.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR) ?: sm.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR) ?: return
        manager = sm
        // About 30 readings a second: smooth enough for a gentle tilt, light on the battery.
        sm.registerListener(this, sensor, 33_000)
    }

    fun stop() {
        if (--users > 0) return
        users = 0
        manager?.unregisterListener(this)
        manager = null
        base = null
        shown = 0f to 0f
        tilt.value = 0f to 0f
    }

    override fun onSensorChanged(e: SensorEvent) {
        SensorManager.getRotationMatrixFromVector(rot, e.values)
        SensorManager.getOrientation(rot, angles)
        val pitch = Math.toDegrees(angles[1].toDouble()).toFloat()
        val roll = Math.toDegrees(angles[2].toDouble()).toFloat()
        if (!pitch.isFinite() || !roll.isFinite()) return
        val b = base ?: floatArrayOf(pitch, roll).also { base = it }
        // The resting angle follows slowly, so the effect is about movement, not posture.
        // Roll jumps by 360° when it wraps around; take the short way.
        fun wrap(d: Float) = ((d + 540f) % 360f) - 180f
        b[0] += wrap(pitch - b[0]) * 0.015f
        b[1] += wrap(roll - b[1]) * 0.015f
        val x = (wrap(pitch - b[0]) * 1.2f).coerceIn(-RANGE, RANGE)
        val y = (wrap(roll - b[1]) * 1.2f).coerceIn(-RANGE, RANGE)
        // Smooth out the sensor's jitter.
        shown = (shown.first + (x - shown.first) * 0.35f) to (shown.second + (y - shown.second) * 0.35f)
        // Redraw only for a visible change; a phone lying still would otherwise redraw every 3D preview constantly.
        val last = tilt.value
        if (abs(shown.first - last.first) >= 0.15f || abs(shown.second - last.second) >= 0.15f) tilt.value = shown
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}

/**
 * How far hourglass sand turns on screen to stay level as the phone tilts, in degrees (see
 * [dev.widgetmaker.render.PhoneSway]). Only listens while [enabled].
 */
@Composable
fun rememberSandSway(enabled: Boolean): State<Float> {
    val context = LocalContext.current
    val state = remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    DisposableEffect(enabled) {
        if (!enabled) {
            state.floatValue = 0f
            return@DisposableEffect onDispose { }
        }
        val stop = dev.widgetmaker.render.PhoneSway.listen(context) { state.floatValue = it }
        onDispose {
            stop()
            state.floatValue = 0f
        }
    }
    return state
}
