package com.example.courier

import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

class PlayerController {

    var posX = 0f
    var posZ = 0f
    var yaw = 0f
    var pitch = 0f

    var isOnScooter = false
    var scooterX = 5f
    var scooterZ = 5f

    private var moveX = 0f
    private var moveZ = 0f

    private var footprints: List<CityBuilder.Footprint> = emptyList()

    fun setFootprints(list: List<CityBuilder.Footprint>) {
        footprints = list
    }

    fun setMovement(x: Float, z: Float) {
        moveX = x
        moveZ = z
    }

    fun addLook(dx: Float, dy: Float) {
        val sens = 0.004f
        yaw -= dx * sens
        pitch -= dy * sens
        if (pitch > 1.0f) pitch = 1.0f
        if (pitch < -1.0f) pitch = -1.0f
    }

    fun update(dt: Float) {
        if (isOnScooter) updateScooter(dt) else updateWalk(dt)
    }

    private fun updateWalk(dt: Float) {
        val speed = Config.PLAYER_WALK_SPEED
        val fx = -sin(yaw)
        val fz = -cos(yaw)
        val rx = cos(yaw)
        val rz = -sin(yaw)
        val vx = (moveX * rx + moveZ * fx) * speed
        val vz = (moveX * rz + moveZ * fz) * speed
        tryMove(posX + vx * dt, posZ + vz * dt)
    }

    private fun updateScooter(dt: Float) {
        yaw -= moveX * Config.SCOOTER_TURN_SPEED * dt
        val speed = moveZ * Config.SCOOTER_SPEED
        val fx = -sin(yaw)
        val fz = -cos(yaw)
        tryMove(posX + fx * speed * dt, posZ + fz * speed * dt)
        scooterX = posX
        scooterZ = posZ
    }

    private fun tryMove(nx: Float, nz: Float) {
        if (!collides(nx, nz)) {
            posX = nx
            posZ = nz
        } else {
            if (!collides(nx, posZ)) posX = nx
            else if (!collides(posX, nz)) posZ = nz
        }
    }

    private fun collides(x: Float, z: Float): Boolean {
        val r = Config.PLAYER_RADIUS
        for (f in footprints) {
            if (x + r > f.minX && x - r < f.maxX && z + r > f.minZ && z - r < f.maxZ) {
                return true
            }
        }
        return false
    }

    fun distanceToScooter(): Float {
        val dx = scooterX - posX
        val dz = scooterZ - posZ
        return sqrt(dx * dx + dz * dz)
    }

    fun mountScooter() {
        isOnScooter = true
        posX = scooterX
        posZ = scooterZ
    }

    fun dismountScooter() {
        isOnScooter = false
        scooterX = posX
        scooterZ = posZ
    }

    fun eyeY(): Float = if (isOnScooter) 1.4f else Config.PLAYER_EYE_HEIGHT
    fun forwardX(): Float = -sin(yaw) * cos(pitch)
    fun forwardY(): Float = sin(pitch)
    fun forwardZ(): Float = -cos(yaw) * cos(pitch)
}
