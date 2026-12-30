package com.example.voidbound.engine.math

import kotlin.math.sqrt

data class Vec3(val x: Float = 0f, val y: Float = 0f, val z: Float = 0f) {
    operator fun plus(o: Vec3) = Vec3(x + o.x, y + o.y, z + o.z)
    operator fun minus(o: Vec3) = Vec3(x - o.x, y - o.y, z - o.z)
    operator fun times(s: Float) = Vec3(x * s, y * s, z * s)
    fun dot(o: Vec3) = x * o.x + y * o.y + z * o.z
    fun cross(o: Vec3) = Vec3(
        y * o.z - z * o.y,
        z * o.x - x * o.z,
        x * o.y - y * o.x,
    )
    fun lengthSq() = x * x + y * y + z * z
    fun length() = sqrt(lengthSq())
    fun normalized(): Vec3 {
        val len = length()
        return if (len > 1e-6f) Vec3(x / len, y / len, z / len) else Vec3(0f, 1f, 0f)
    }
    fun distXZ(o: Vec3): Float {
        val dx = x - o.x
        val dz = z - o.z
        return sqrt(dx * dx + dz * dz)
    }
}

object Mat4Utils {
    fun identity(out: FloatArray) {
        android.opengl.Matrix.setIdentityM(out, 0)
    }

    fun perspective(out: FloatArray, fovYDeg: Float, aspect: Float, near: Float, far: Float) {
        android.opengl.Matrix.perspectiveM(out, 0, fovYDeg, aspect, near, far)
    }

    fun lookAt(
        out: FloatArray,
        eyeX: Float, eyeY: Float, eyeZ: Float,
        centerX: Float, centerY: Float, centerZ: Float,
        upX: Float = 0f, upY: Float = 1f, upZ: Float = 0f,
    ) {
        android.opengl.Matrix.setLookAtM(out, 0, eyeX, eyeY, eyeZ, centerX, centerY, centerZ, upX, upY, upZ)
    }

    fun multiply(out: FloatArray, lhs: FloatArray, rhs: FloatArray) {
        android.opengl.Matrix.multiplyMM(out, 0, lhs, 0, rhs, 0)
    }

    fun translate(m: FloatArray, x: Float, y: Float, z: Float) {
        android.opengl.Matrix.translateM(m, 0, x, y, z)
    }

    fun rotateY(m: FloatArray, deg: Float) {
        android.opengl.Matrix.rotateM(m, 0, deg, 0f, 1f, 0f)
    }

    fun rotateX(m: FloatArray, deg: Float) {
        android.opengl.Matrix.rotateM(m, 0, deg, 1f, 0f, 0f)
    }

    fun rotateZ(m: FloatArray, deg: Float) {
        android.opengl.Matrix.rotateM(m, 0, deg, 0f, 0f, 1f)
    }

    fun scale(m: FloatArray, sx: Float, sy: Float, sz: Float) {
        android.opengl.Matrix.scaleM(m, 0, sx, sy, sz)
    }
}

/** Smooth angular interpolation handling -PI..PI wraparound. */
fun lerpAngleRad(current: Float, target: Float, factor: Float): Float {
    var diff = (target - current) % (Math.PI * 2.0).toFloat()
    if (diff > Math.PI) diff -= (Math.PI * 2.0).toFloat()
    if (diff < -Math.PI) diff += (Math.PI * 2.0).toFloat()
    return current + diff * factor.coerceIn(0f, 1f)
}

fun clamp(v: Float, min: Float, max: Float): Float = if (v < min) min else if (v > max) max else v
