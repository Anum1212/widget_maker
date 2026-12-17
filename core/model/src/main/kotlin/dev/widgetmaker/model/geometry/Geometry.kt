package dev.widgetmaker.model.geometry

import kotlinx.serialization.Serializable
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Position and size in the parent's local space (design units). [x]/[y] give the top-left
 * corner before rotation. [rotation] is in clockwise degrees around the center.
 */
@Serializable
data class Frame(
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float,
    val rotation: Float = 0f,
    /** Drawn upside down, as in a mirror below it (a reflection). */
    val flipY: Boolean = false,
) {
    val centerX: Float get() = x + width / 2f
    val centerY: Float get() = y + height / 2f
    val center: Vec2 get() = Vec2(centerX, centerY)

    fun translated(dx: Float, dy: Float) = copy(x = x + dx, y = y + dy)

    /** Maps this layer's local coords (0..w, 0..h) to the parent's space. */
    fun toParent(): Affine =
        Affine.translate(centerX, centerY) * Affine.rotate(rotation) * Affine.translate(-width / 2f, -height / 2f)

    /** Axis-aligned bounds of the rotated frame, in parent space. */
    fun bounds(): Rect {
        if (rotation % 360f == 0f) return Rect(x, y, x + width, y + height)
        val m = toParent()
        val pts = listOf(Vec2(0f, 0f), Vec2(width, 0f), Vec2(width, height), Vec2(0f, height)).map(m::map)
        return Rect(pts.minOf { it.x }, pts.minOf { it.y }, pts.maxOf { it.x }, pts.maxOf { it.y })
    }
}

data class Vec2(val x: Float, val y: Float) {
    operator fun plus(o: Vec2) = Vec2(x + o.x, y + o.y)
    operator fun minus(o: Vec2) = Vec2(x - o.x, y - o.y)
    operator fun times(s: Float) = Vec2(x * s, y * s)
    val length: Float get() = hypot(x, y)
    fun rotated(deg: Float): Vec2 {
        val r = Math.toRadians(deg.toDouble())
        val c = cos(r).toFloat()
        val s = sin(r).toFloat()
        return Vec2(x * c - y * s, x * s + y * c)
    }
    fun angleDeg(): Float = Math.toDegrees(atan2(y.toDouble(), x.toDouble())).toFloat()
}

data class Rect(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top
    val centerX: Float get() = (left + right) / 2f
    val centerY: Float get() = (top + bottom) / 2f
    fun offset(dx: Float, dy: Float) = Rect(left + dx, top + dy, right + dx, bottom + dy)
    fun contains(p: Vec2) = p.x in left..right && p.y in top..bottom
}

/** 2D affine transform [a c tx; b d ty; 0 0 1]. */
data class Affine(
    val a: Float = 1f, val b: Float = 0f,
    val c: Float = 0f, val d: Float = 1f,
    val tx: Float = 0f, val ty: Float = 0f,
) {
    /** `this * o` applies [o] first, then this transform. */
    operator fun times(o: Affine) = Affine(
        a = a * o.a + c * o.b,
        b = b * o.a + d * o.b,
        c = a * o.c + c * o.d,
        d = b * o.c + d * o.d,
        tx = a * o.tx + c * o.ty + tx,
        ty = b * o.tx + d * o.ty + ty,
    )

    fun map(p: Vec2) = Vec2(a * p.x + c * p.y + tx, b * p.x + d * p.y + ty)

    /** Maps a direction, ignoring translation. */
    fun mapVector(v: Vec2) = Vec2(a * v.x + c * v.y, b * v.x + d * v.y)

    fun inverse(): Affine {
        val det = a * d - b * c
        require(abs(det) > 1e-9f) { "Singular transform" }
        val ia = d / det
        val ib = -b / det
        val ic = -c / det
        val id = a / det
        return Affine(ia, ib, ic, id, -(ia * tx + ic * ty), -(ib * tx + id * ty))
    }

    /** Rotation part in degrees (valid for rotation + uniform scale + translation). */
    val rotationDeg: Float get() = Math.toDegrees(atan2(b.toDouble(), a.toDouble())).toFloat()

    /** Values in android.graphics.Matrix order: scaleX, skewX, transX, skewY, scaleY, transY, 0, 0, 1. */
    fun toMatrixValues(): FloatArray = floatArrayOf(a, c, tx, b, d, ty, 0f, 0f, 1f)

    companion object {
        val Identity = Affine()
        fun translate(x: Float, y: Float) = Affine(tx = x, ty = y)
        fun scale(s: Float) = Affine(a = s, d = s)
        fun rotate(deg: Float): Affine {
            val r = Math.toRadians(deg.toDouble())
            val c = cos(r).toFloat()
            val s = sin(r).toFloat()
            return Affine(a = c, b = s, c = -s, d = c)
        }
    }
}

/** One of the four resize handles. [sx]/[sy] are -1 for left/top and +1 for right/bottom. */
enum class Corner(val sx: Int, val sy: Int) { TopLeft(-1, -1), TopRight(1, -1), BottomRight(1, 1), BottomLeft(-1, 1) }

object Transforms {
    /**
     * Resizes [frame] by dragging [corner] to [pointer] (parent space). The opposite corner stays
     * fixed, even when the frame is rotated.
     */
    fun resizeFromCorner(frame: Frame, corner: Corner, pointer: Vec2, minSize: Float = 8f, keepAspect: Boolean = false): Frame {
        val half = Vec2(frame.width / 2f, frame.height / 2f)
        val anchor = frame.center + Vec2(-corner.sx * half.x, -corner.sy * half.y).rotated(frame.rotation)
        val local = (pointer - anchor).rotated(-frame.rotation)
        var w = max(minSize, corner.sx * local.x)
        var h = max(minSize, corner.sy * local.y)
        if (keepAspect && frame.width > 0f && frame.height > 0f) {
            val s = max(w / frame.width, h / frame.height)
            w = max(minSize, frame.width * s)
            h = max(minSize, frame.height * s)
        }
        val newCenter = anchor + Vec2(corner.sx * w / 2f, corner.sy * h / 2f).rotated(frame.rotation)
        return frame.copy(x = newCenter.x - w / 2f, y = newCenter.y - h / 2f, width = w, height = h)
    }

    /** Scales [frame] around its center (pinch). */
    fun scaleAroundCenter(frame: Frame, factor: Float, minSize: Float = 8f): Frame {
        val w = max(minSize, frame.width * factor)
        val h = max(minSize, frame.height * factor)
        return frame.copy(x = frame.centerX - w / 2f, y = frame.centerY - h / 2f, width = w, height = h)
    }

    /** Snaps to the nearest 45° when within [threshold] degrees. Returns (angle, snapped). */
    fun snapAngle(deg: Float, threshold: Float = 4f): Pair<Float, Boolean> {
        val norm = ((deg % 360f) + 360f) % 360f
        val nearest = Math.round(norm / 45f) * 45f
        return if (abs(norm - nearest) <= threshold) (nearest % 360f) to true else norm to false
    }

    fun normalizeAngle(deg: Float): Float {
        var d = deg % 360f
        if (d > 180f) d -= 360f
        if (d <= -180f) d += 360f
        return d
    }

    internal fun overlap(a0: Float, a1: Float, b0: Float, b1: Float) = min(a1, b1) - max(a0, b0)
}
