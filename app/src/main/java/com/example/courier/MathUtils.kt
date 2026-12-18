package com.example.courier

import android.opengl.Matrix
import kotlin.math.cos
import kotlin.math.sin

object MathUtils {
    fun identity(): FloatArray = FloatArray(16).also { Matrix.setIdentityM(it, 0) }

    fun multiply(a: FloatArray, b: FloatArray): FloatArray {
        val r = FloatArray(16)
        Matrix.multiplyMM(r, 0, a, 0, b, 0)
        return r
    }

    fun perspective(fovDeg: Float, aspect: Float, near: Float, far: Float): FloatArray {
        val m = FloatArray(16)
        Matrix.perspectiveM(m, 0, fovDeg, aspect, near, far)
        return m
    }

    fun lookAt(eyeX: Float, eyeY: Float, eyeZ: Float,
               cx: Float, cy: Float, cz: Float,
               ux: Float, uy: Float, uz: Float): FloatArray {
        val m = FloatArray(16)
        Matrix.setLookAtM(m, 0, eyeX, eyeY, eyeZ, cx, cy, cz, ux, uy, uz)
        return m
    }

    fun translate(x: Float, y: Float, z: Float): FloatArray {
        val m = FloatArray(16)
        Matrix.setIdentityM(m, 0)
        Matrix.translateM(m, 0, x, y, z)
        return m
    }

    fun scale(x: Float, y: Float, z: Float): FloatArray {
        val m = FloatArray(16)
        Matrix.setIdentityM(m, 0)
        Matrix.scaleM(m, 0, x, y, z)
        return m
    }

    fun rotateY(deg: Float): FloatArray {
        val m = FloatArray(16)
        Matrix.setIdentityM(m, 0)
        Matrix.rotateM(m, 0, deg, 0f, 1f, 0f)
        return m
    }

    fun rotateX(deg: Float): FloatArray {
        val m = FloatArray(16)
        Matrix.setIdentityM(m, 0)
        Matrix.rotateM(m, 0, deg, 1f, 0f, 0f)
        return m
    }

    fun rotationY(rad: Float): FloatArray {
        val m = FloatArray(16)
        Matrix.setIdentityM(m, 0)
        Matrix.rotateM(m, 0, Math.toDegrees(rad.toDouble()).toFloat(), 0f, 1f, 0f)
        return m
    }

    fun clamp(v: Float, min: Float, max: Float): Float =
        if (v < min) min else if (v > max) max else v

    fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t

    fun forwardX(yaw: Float): Float = -sin(yaw)
    fun forwardZ(yaw: Float): Float = -cos(yaw)
    fun rightX(yaw: Float): Float = cos(yaw)
    fun rightZ(yaw: Float): Float = -sin(yaw)
}
