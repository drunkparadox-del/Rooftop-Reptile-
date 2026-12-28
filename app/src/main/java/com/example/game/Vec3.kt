package com.example.game

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sqrt

data class Vec3(
    var x: Float = 0f,
    var y: Float = 0f,
    var z: Float = 0f
) {
    fun set(nx: Float, ny: Float, nz: Float): Vec3 {
        x = nx
        y = ny
        z = nz
        return this
    }

    fun set(other: Vec3): Vec3 {
        x = other.x
        y = other.y
        z = other.z
        return this
    }

    fun length(): Float = sqrt(x * x + y * y + z * z)

    fun lengthSq(): Float = x * x + y * y + z * z

    fun distTo(other: Vec3): Float {
        val dx = x - other.x
        val dy = y - other.y
        val dz = z - other.z
        return sqrt(dx * dx + dy * dy + dz * dz)
    }

    fun distXZ(other: Vec3): Float {
        val dx = x - other.x
        val dz = z - other.z
        return sqrt(dx * dx + dz * dz)
    }
}

object MathUtil {
    const val DEG_TO_RAD = (PI / 180.0).toFloat()
    const val RAD_TO_DEG = (180.0 / PI).toFloat()

    fun clamp(v: Float, minV: Float, maxV: Float): Float =
        when {
            v < minV -> minV
            v > maxV -> maxV
            else -> v
        }

    fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t

    fun normalizeAngleDeg(angle: Float): Float {
        var a = angle % 360f
        if (a > 180f) a -= 360f
        if (a < -180f) a += 360f
        return a
    }

    fun lerpAngleDeg(from: Float, to: Float, t: Float): Float {
        val diff = normalizeAngleDeg(to - from)
        return from + diff * t
    }

    fun smoothDamp(current: Float, target: Float, rate: Float, dt: Float): Float {
        val factor = 1f - kotlin.math.exp(-rate * dt)
        return current + (target - current) * factor
    }

    fun applyDeadzone(value: Float, deadzone: Float = 0.16f): Float {
        val mag = abs(value)
        if (mag < deadzone) return 0f
        val normalized = (mag - deadzone) / (1f - deadzone)
        return if (value < 0f) -normalized else normalized
    }
}
