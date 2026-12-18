package com.example.courier

import android.opengl.GLES30
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Меш с фиксированным форматом вершин:
 * position(3f) + normal(3f) + color(3f) = 9 float = 36 байт.
 * Индексы — int (GL_UNSIGNED_INT, поддерживается в GLES 3.0).
 */
class Mesh(
    private val vertices: FloatArray,
    private val indices: IntArray
) {
    private var vao = 0
    private var vbo = 0
    private var ibo = 0
    var indexCount: Int = indices.size
        private set

    val isInitialized: Boolean get() = vao != 0

    /** Вызывать только из GL-потока. Идемпотентно. */
    fun init() {
        if (vao != 0) return

        val va = IntArray(1); val vb = IntArray(1); val ib = IntArray(1)
        GLES30.glGenVertexArrays(1, va, 0)
        GLES30.glGenBuffers(1, vb, 0)
        GLES30.glGenBuffers(1, ib, 0)
        vao = va[0]; vbo = vb[0]; ibo = ib[0]

        GLES30.glBindVertexArray(vao)

        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbo)
        val vbBuf = ByteBuffer.allocateDirect(vertices.size * 4)
            .order(ByteOrder.nativeOrder()).asFloatBuffer()
        vbBuf.put(vertices).position(0)
        GLES30.glBufferData(
            GLES30.GL_ARRAY_BUFFER,
            vertices.size * 4,
            vbBuf,
            GLES30.GL_STATIC_DRAW
        )

        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, ibo)
        val ibBuf = ByteBuffer.allocateDirect(indices.size * 4)
            .order(ByteOrder.nativeOrder()).asIntBuffer()
        ibBuf.put(indices).position(0)
        GLES30.glBufferData(
            GLES30.GL_ELEMENT_ARRAY_BUFFER,
            indices.size * 4,
            ibBuf,
            GLES30.GL_STATIC_DRAW
        )

        val stride = 9 * 4
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, stride, 0)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 3, GLES30.GL_FLOAT, false, stride, 12)
        GLES30.glEnableVertexAttribArray(2)
        GLES30.glVertexAttribPointer(2, 3, GLES30.GL_FLOAT, false, stride, 24)

        GLES30.glBindVertexArray(0)
    }

    fun draw() {
        if (vao == 0) return
        GLES30.glBindVertexArray(vao)
        GLES30.glDrawElements(
            GLES30.GL_TRIANGLES,
            indexCount,
            GLES30.GL_UNSIGNED_INT,
            0
        )
        GLES30.glBindVertexArray(0)
    }
}

/**
 * Строитель меша: добавление боксов, квадов и произвольных треугольников.
 * Цвет задаётся per-face (запекается в вершины).
 */
class MeshBuilder {
    private val data = ArrayList<Float>(4096)
    private val indices = ArrayList<Int>(1024)

    fun isEmpty(): Boolean = indices.isEmpty()

    fun addBox(
        cx: Float, cy: Float, cz: Float,
        sx: Float, sy: Float, sz: Float,
        color: FloatArray,
        topColor: FloatArray? = null
    ) {
        val hx = sx * 0.5f; val hy = sy * 0.5f; val hz = sz * 0.5f
        val minX = cx - hx; val maxX = cx + hx
        val minY = cy - hy; val maxY = cy + hy
        val minZ = cz - hz; val maxZ = cz + hz

        val top = topColor ?: color

        // +Z
        addQuad(
            minX, minY, maxZ,
            maxX, minY, maxZ,
            maxX, maxY, maxZ,
            minX, maxY, maxZ,
            0f, 0f, 1f, color
        )
        // -Z
        addQuad(
            maxX, minY, minZ,
            minX, minY, minZ,
            minX, maxY, minZ,
            maxX, maxY, minZ,
            0f, 0f, -1f, color
        )
        // +X
        addQuad(
            maxX, minY, maxZ,
            maxX, minY, minZ,
            maxX, maxY, minZ,
            maxX, maxY, maxZ,
            1f, 0f, 0f, color
        )
        // -X
        addQuad(
            minX, minY, minZ,
            minX, minY, maxZ,
            minX, maxY, maxZ,
            minX, maxY, minZ,
            -1f, 0f, 0f, color
        )
        // +Y (top)
        addQuad(
            minX, maxY, maxZ,
            maxX, maxY, maxZ,
            maxX, maxY, minZ,
            minX, maxY, minZ,
            0f, 1f, 0f, top
        )
        // -Y (bottom)
        addQuad(
            minX, minY, minZ,
            maxX, minY, minZ,
            maxX, minY, maxZ,
            minX, minY, maxZ,
            0f, -1f, 0f, color
        )
    }

    fun addFlatPlane(
        cx: Float, cz: Float,
        sx: Float, sz: Float,
        y: Float,
        color: FloatArray
    ) {
        val hx = sx * 0.5f; val hz = sz * 0.5f
        addQuad(
            cx - hx, y, cz + hz,
            cx + hx, y, cz + hz,
            cx + hx, y, cz - hz,
            cx - hx, y, cz - hz,
            0f, 1f, 0f, color
        )
    }

    private fun addQuad(
        x1: Float, y1: Float, z1: Float,
        x2: Float, y2: Float, z2: Float,
        x3: Float, y3: Float, z3: Float,
        x4: Float, y4: Float, z4: Float,
        nx: Float, ny: Float, nz: Float,
        color: FloatArray
    ) {
        val base = data.size / 9

        // v1
        data.add(x1); data.add(y1); data.add(z1)
        data.add(nx); data.add(ny); data.add(nz)
        data.add(color[0]); data.add(color[1]); data.add(color[2])
        // v2
        data.add(x2); data.add(y2); data.add(z2)
        data.add(nx); data.add(ny); data.add(nz)
        data.add(color[0]); data.add(color[1]); data.add(color[2])
        // v3
        data.add(x3); data.add(y3); data.add(z3)
        data.add(nx); data.add(ny); data.add(nz)
        data.add(color[0]); data.add(color[1]); data.add(color[2])
        // v4
        data.add(x4); data.add(y4); data.add(z4)
        data.add(nx); data.add(ny); data.add(nz)
        data.add(color[0]); data.add(color[1]); data.add(color[2])

        indices.add(base); indices.add(base + 1); indices.add(base + 2)
        indices.add(base); indices.add(base + 2); indices.add(base + 3)
    }

    fun build(): Mesh {
        val vArr = FloatArray(data.size)
        for (i in data.indices) vArr[i] = data[i]
        val iArr = IntArray(indices.size)
        for (i in indices.indices) iArr[i] = indices[i]
        return Mesh(vArr, iArr)
    }

    fun clear() {
        data.clear()
        indices.clear()
    }
}
