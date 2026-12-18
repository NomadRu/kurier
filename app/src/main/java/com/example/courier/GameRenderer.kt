package com.example.courier

import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Random
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

class GameRenderer(
    private val gs: GameState,
    private val player: PlayerController,
    private val orderSystem: OrderSystem,
    private val saveManager: SaveManager
) : GLSurfaceView.Renderer {

    private lateinit var shader: ShaderProgram
    private lateinit var rainShader: ShaderProgram
    private lateinit var worldMesh: Mesh
    private lateinit var neonMesh: Mesh
    private lateinit var cubeMesh: Mesh
    private var rainVao = 0
    private var rainVbo = 0

    private var projMatrix = FloatArray(16)
    private var viewMatrix = FloatArray(16)
    private var viewProjMatrix = FloatArray(16)
    private val identity = MathUtils.identity()
    private val mvpMatrix = FloatArray(16)
    private val tmpModel = FloatArray(16)

    private var vpWidth = 1
    private var vpHeight = 1

    private var uMVP = 0
    private var uModel = 0
    private var uView = 0
    private var uLightDir = 0
    private var uTint = 0
    private var uEmission = 0
    private var uFogColor = 0
    private var uFogDensity = 0

    private var ruVP = 0
    private var ruPlayerPos = 0
    private var ruTime = 0
    private var ruRainHeight = 0
    private var ruRainSpeed = 0
    private var ruColor = 0

    private var time = 0f
    private var lastFrameNs = 0L
    private var saveAccum = 0f

    private var rainTimer = 25f
    private var rainActive = false

    private val rng = Random(12345)
    private val cars = ArrayList<Actor>()
    private val peds = ArrayList<Actor>()

    data class Actor(
        var x: Float, var z: Float,
        var dx: Float, var dz: Float,
        var speed: Float,
        val color: FloatArray,
        var yOffset: Float = 0f
    )

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glDepthFunc(GLES30.GL_LEQUAL)
        GLES30.glEnable(GLES30.GL_CULL_FACE)
        GLES30.glCullFace(GLES30.GL_BACK)
        GLES30.glFrontFace(GLES30.GL_CCW)

        shader = ShaderProgram(Shaders.VERTEX, Shaders.FRAGMENT)
        rainShader = ShaderProgram(Shaders.RAIN_VERTEX, Shaders.RAIN_FRAGMENT)

        uMVP = shader.uniform("uMVP")
        uModel = shader.uniform("uModel")
        uView = shader.uniform("uView")
        uLightDir = shader.uniform("uLightDir")
        uTint = shader.uniform("uTint")
        uEmission = shader.uniform("uEmission")
        uFogColor = shader.uniform("uFogColor")
        uFogDensity = shader.uniform("uFogDensity")

        ruVP = rainShader.uniform("uVP")
        ruPlayerPos = rainShader.uniform("uPlayerPos")
        ruTime = rainShader.uniform("uTime")
        ruRainHeight = rainShader.uniform("uRainHeight")
        ruRainSpeed = rainShader.uniform("uRainSpeed")
        ruColor = rainShader.uniform("uColor")

        val builder = CityBuilder()
        val built = builder.build()
        worldMesh = built.world
        neonMesh = built.neon
        worldMesh.init()
        neonMesh.init()

        player.setFootprints(builder.footprints)
        orderSystem.init(builder.restaurants, builder.customers)

        cubeMesh = MeshBuilder().apply {
            addBox(0f, 0f, 0f, 1f, 1f, 1f, floatArrayOf(1f, 1f, 1f))
        }.build()
        cubeMesh.init()

        createRain()
        initActors()

        lastFrameNs = System.nanoTime()
    }

    private fun createRain() {
        val n = Config.RAIN_COUNT
        val data = FloatArray(n * 3)
        val r = Random(42)
        for (i in 0 until n) {
            data[i * 3] = (r.nextFloat() - 0.5f) * Config.RAIN_AREA
            data[i * 3 + 1] = (r.nextFloat() - 0.5f) * Config.RAIN_AREA
            data[i * 3 + 2] = r.nextFloat()
        }
        val va = IntArray(1); val vb = IntArray(1)
        GLES30.glGenVertexArrays(1, va, 0)
        GLES30.glGenBuffers(1, vb, 0)
        rainVao = va[0]; rainVbo = vb[0]
        GLES30.glBindVertexArray(rainVao)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, rainVbo)
        val buf = ByteBuffer.allocateDirect(data.size * 4)
            .order(ByteOrder.nativeOrder()).asFloatBuffer()
        buf.put(data).position(0)
        GLES30.glBufferData(
            GLES30.GL_ARRAY_BUFFER, data.size * 4, buf, GLES30.GL_STATIC_DRAW
        )
        val stride = 3 * 4
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 2, GLES30.GL_FLOAT, false, stride, 0)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 1, GLES30.GL_FLOAT, false, stride, 8)
        GLES30.glBindVertexArray(0)
    }

    private fun initActors() {
        val carColors = arrayOf(
            floatArrayOf(0.85f, 0.15f, 0.15f),
            floatArrayOf(0.15f, 0.35f, 0.85f),
            floatArrayOf(0.25f, 0.25f, 0.28f),
            floatArrayOf(0.85f, 0.85f, 0.85f),
            floatArrayOf(0.85f, 0.75f, 0.20f),
            floatArrayOf(0.30f, 0.55f, 0.30f)
        )
        val pedColors = arrayOf(
            floatArrayOf(0.35f, 0.25f, 0.45f),
            floatArrayOf(0.45f, 0.35f, 0.25f),
            floatArrayOf(0.25f, 0.35f, 0.45f),
            floatArrayOf(0.55f, 0.45f, 0.35f),
            floatArrayOf(0.30f, 0.30f, 0.30f)
        )

        val roadXs = listOf(-84f, -42f, 0f, 42f, 84f)
        for (x in roadXs) {
            val dir = if (rng.nextBoolean()) 1f else -1f
            cars.add(
                Actor(
                    x = x + (if (dir > 0) Config.ROAD_HALF_WIDTH * 0.5f
                             else -Config.ROAD_HALF_WIDTH * 0.5f),
                    z = -100f + rng.nextFloat() * 200f,
                    dx = 0f, dz = dir,
                    speed = Config.CAR_SPEED * (0.7f + rng.nextFloat() * 0.6f),
                    color = carColors[rng.nextInt(carColors.size)],
                    yOffset = 0.5f
                )
            )
        }
        for (z in roadXs) {
            val dir = if (rng.nextBoolean()) 1f else -1f
            cars.add(
                Actor(
                    x = -100f + rng.nextFloat() * 200f,
                    z = z + (if (dir > 0) Config.ROAD_HALF_WIDTH * 0.5f
                             else -Config.ROAD_HALF_WIDTH * 0.5f),
                    dx = dir, dz = 0f,
                    speed = Config.CAR_SPEED * (0.7f + rng.nextFloat() * 0.6f),
                    color = carColors[rng.nextInt(carColors.size)],
                    yOffset = 0.5f
                )
            )
        }

        val blockCenters = listOf(-63f, -21f, 21f, 63f)
        val half = 15f
        val sw = Config.SIDEWALK_WIDTH * 0.5f
        for (i in 0 until 24) {
            val side = rng.nextInt(4)
            val bc = blockCenters[rng.nextInt(blockCenters.size)]
            val pedSpeed = Config.PED_SPEED * (0.7f + rng.nextFloat() * 0.5f)
            val pcol = pedColors[rng.nextInt(pedColors.size)]
            val ped = when (side) {
                0 -> Actor(bc + rng.nextFloat() * 20f - 10f, bc - half - sw,
                    1f, 0f, pedSpeed, pcol, 0.8f)
                1 -> Actor(bc + rng.nextFloat() * 20f - 10f, bc + half + sw,
                    -1f, 0f, pedSpeed, pcol, 0.8f)
                2 -> Actor(bc - half - sw, bc + rng.nextFloat() * 20f - 10f,
                    0f, 1f, pedSpeed, pcol, 0.8f)
                else -> Actor(bc + half + sw, bc + rng.nextFloat() * 20f - 10f,
                    0f, -1f, pedSpeed, pcol, 0.8f)
            }
            peds.add(ped)
        }
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        vpWidth = width
        vpHeight = height
        GLES30.glViewport(0, 0, width, height)
        val aspect = width.toFloat() / height.toFloat()
        projMatrix = MathUtils.perspective(
            Config.CAMERA_FOV, aspect, Config.CAMERA_NEAR, Config.CAMERA_FAR
        )
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        var dt = (now - lastFrameNs) / 1_000_000_000f
        lastFrameNs = now
        if (dt > 0.1f) dt = 0.1f
        time += dt

        gs.drainActions()

        // Синхронизация слотов заказов для UI-телефона
        for (i in 0 until Config.MAX_ORDERS) {
            gs.orders[i] = orderSystem.getSlot(i)
        }

        if (!gs.paused && !gs.showOrderComplete) {
            gs.advanceTime(dt)
            player.update(dt)
            orderSystem.update(dt, player, gs)

            gs.isOnScooter = player.isOnScooter
            gs.nearScooter = player.distanceToScooter() < Config.INTERACT_DISTANCE &&
                    !player.isOnScooter

            updateActors(dt)
            updateRain(dt)

            saveAccum += dt
            if (saveAccum > 5f) {
                saveAccum = 0f
                saveManager.saveAll(gs.money, gs.rating, gs.ordersDone)
            }
        }

        // Камера
        val eyeX = player.posX
        val eyeY = player.eyeY()
        val eyeZ = player.posZ
        val fx = player.forwardX()
        val fy = player.forwardY()
        val fz = player.forwardZ()
        viewMatrix = MathUtils.lookAt(
            eyeX, eyeY, eyeZ,
            eyeX + fx * 10f, eyeY + fy * 10f, eyeZ + fz * 10f,
            0f, 1f, 0f
        )
        viewProjMatrix = MathUtils.multiply(projMatrix, viewMatrix)

        val sky = skyColor(gs.gameTime)
        GLES30.glClearColor(sky[0], sky[1], sky[2], 1f)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)

        val lightDir = lightDirForTime(gs.gameTime)

        shader.use()
        GLES30.glUniformMatrix4fv(uView, 1, false, viewMatrix, 0)
        GLES30.glUniform3f(uLightDir, lightDir[0], lightDir[1], lightDir[2])
        GLES30.glUniform3f(uFogColor, sky[0], sky[1], sky[2])
        GLES30.glUniform1f(uFogDensity, Config.FOG_DENSITY)

        drawMesh(worldMesh, identity, floatArrayOf(1f, 1f, 1f), 0f)
        drawMesh(neonMesh, identity, floatArrayOf(1f, 1f, 1f), 0.9f)

        for (c in cars) {
            Matrix.setIdentityM(tmpModel, 0)
            Matrix.translateM(tmpModel, 0, c.x, c.yOffset, c.z)
            val angle = if (c.dx != 0f) 90f else 0f
            Matrix.rotateM(tmpModel, 0, angle, 0f, 1f, 0f)
            Matrix.scaleM(tmpModel, 0, 1.7f, 1.0f, 3.5f)
            drawMesh(cubeMesh, tmpModel, c.color, 0f)
        }
        for (p in peds) {
            Matrix.setIdentityM(tmpModel, 0)
            Matrix.translateM(tmpModel, 0, p.x, p.yOffset, p.z)
            Matrix.scaleM(tmpModel, 0, 0.5f, 1.6f, 0.5f)
            drawMesh(cubeMesh, tmpModel, p.color, 0f)
        }

        if (rainActive) {
            drawRain(sky)
        }
    }

    private fun updateActors(dt: Float) {
        for (c in cars) {
            c.x += c.dx * c.speed * dt
            c.z += c.dz * c.speed * dt
            if (c.x > 110f) c.x = -110f
            if (c.x < -110f) c.x = 110f
            if (c.z > 110f) c.z = -110f
            if (c.z < -110f) c.z = 110f
        }
        for (p in peds) {
            p.x += p.dx * p.speed * dt
            p.z += p.dz * p.speed * dt
            if (p.x > 110f) p.x = -110f
            if (p.x < -110f) p.x = 110f
            if (p.z > 110f) p.z = -110f
            if (p.z < -110f) p.z = 110f
        }
    }

    private fun updateRain(dt: Float) {
        rainTimer -= dt
        if (rainTimer <= 0f) {
            rainActive = !rainActive
            rainTimer = if (rainActive) 20f + rng.nextFloat() * 20f
                        else 40f + rng.nextFloat() * 40f
        }
    }

    private fun drawMesh(mesh: Mesh, model: FloatArray, tint: FloatArray, emission: Float) {
        Matrix.multiplyMM(mvpMatrix, 0, viewProjMatrix, 0, model, 0)
        GLES30.glUniformMatrix4fv(uMVP, 1, false, mvpMatrix, 0)
        GLES30.glUniformMatrix4fv(uModel, 1, false, model, 0)
        GLES30.glUniform3f(uTint, tint[0], tint[1], tint[2])
        GLES30.glUniform1f(uEmission, emission)
        mesh.draw()
    }

    private fun drawRain(sky: FloatArray) {
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
        GLES30.glDepthMask(false)

        rainShader.use()
        GLES30.glUniformMatrix4fv(ruVP, 1, false, viewProjMatrix, 0)
        GLES30.glUniform3f(ruPlayerPos, player.posX, 0f, player.posZ)
        GLES30.glUniform1f(ruTime, time)
        GLES30.glUniform1f(ruRainHeight, Config.RAIN_HEIGHT)
        GLES30.glUniform1f(ruRainSpeed, Config.RAIN_SPEED)
        val rc = if (sky[0] < 0.3f) 0.65f else 0.75f
        GLES30.glUniform3f(ruColor, rc, rc, rc + 0.1f)

        GLES30.glBindVertexArray(rainVao)
        GLES30.glDrawArrays(GLES30.GL_POINTS, 0, Config.RAIN_COUNT)
        GLES30.glBindVertexArray(0)

        GLES30.glDepthMask(true)
        GLES30.glDisable(GLES30.GL_BLEND)
    }

    private fun skyColor(h: Float): FloatArray {
        val night = floatArrayOf(0.02f, 0.03f, 0.09f)
        val day = floatArrayOf(0.55f, 0.72f, 0.92f)
        return when {
            h < 5f -> night
            h < 8f -> {
                val t = (h - 5f) / 3f
                lerp3(night, day, t)
            }
            h < 17f -> day
            h < 20f -> {
                val t = (h - 17f) / 3f
                lerp3(day, night, t)
            }
            else -> night
        }
    }

    private fun lightDirForTime(h: Float): FloatArray {
        val progress = MathUtils.clamp((h - 6f) / 12f, 0f, 1f)
        val angle = progress * Math.PI.toFloat()
        val x = kotlin.math.cos(angle.toDouble()).toFloat() * 0.6f
        val y = kotlin.math.sin(angle.toDouble()).toFloat() * 0.85f + 0.15f
        val z = 0.35f
        val len = kotlin.math.sqrt(x * x + y * y + z * z)
        if (len < 0.001f) return floatArrayOf(0.4f, 0.7f, 0.3f)
        return floatArrayOf(x / len, y / len, z / len)
    }

    private fun lerp3(a: FloatArray, b: FloatArray, t: Float): FloatArray =
        floatArrayOf(
            a[0] + (b[0] - a[0]) * t,
            a[1] + (b[1] - a[1]) * t,
            a[2] + (b[2] - a[2]) * t
        )
}
