package com.example.voidbound.engine.graphics

import android.opengl.GLES20
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.ShortBuffer

/**
 * Interleaved vertex mesh for OpenGL ES 2.0.
 * Layout per vertex (11 floats = 44 bytes):
 *   pos(3) + normal(3) + uv(2) + color(3)
 */
class Mesh(
    vertices: FloatArray,
    indices: ShortArray,
    val drawMode: Int = GLES20.GL_TRIANGLES,
) {
    val indexCount: Int = indices.size
    private val vertexBuffer: FloatBuffer = ByteBuffer.allocateDirect(vertices.size * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
        .apply { put(vertices); position(0) }

    private val indexBuffer: ShortBuffer = ByteBuffer.allocateDirect(indices.size * 2)
        .order(ByteOrder.nativeOrder())
        .asShortBuffer()
        .apply { put(indices); position(0) }

    private var vboId = 0
    private var iboId = 0
    private var gpuReady = false

    private fun uploadIfNeeded() {
        if (gpuReady) return
        val ids = IntArray(2)
        GLES20.glGenBuffers(2, ids, 0)
        vboId = ids[0]
        iboId = ids[1]
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vboId)
        GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, vertexBuffer.capacity() * 4, vertexBuffer, GLES20.GL_STATIC_DRAW)
        GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, iboId)
        GLES20.glBufferData(GLES20.GL_ELEMENT_ARRAY_BUFFER, indexBuffer.capacity() * 2, indexBuffer, GLES20.GL_STATIC_DRAW)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
        GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, 0)
        gpuReady = true
    }

    fun draw(shader: ShaderProgram) {
        if (indexCount == 0) return
        uploadIfNeeded()
        val posLoc = shader.attrib("aPosition")
        val normLoc = shader.attrib("aNormal")
        val uvLoc = shader.attrib("aTexCoord")
        val colLoc = shader.attrib("aColor")

        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vboId)
        GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, iboId)

        if (posLoc >= 0) {
            GLES20.glEnableVertexAttribArray(posLoc)
            GLES20.glVertexAttribPointer(posLoc, 3, GLES20.GL_FLOAT, false, STRIDE_BYTES, 0)
        }
        if (normLoc >= 0) {
            GLES20.glEnableVertexAttribArray(normLoc)
            GLES20.glVertexAttribPointer(normLoc, 3, GLES20.GL_FLOAT, false, STRIDE_BYTES, 12)
        }
        if (uvLoc >= 0) {
            GLES20.glEnableVertexAttribArray(uvLoc)
            GLES20.glVertexAttribPointer(uvLoc, 2, GLES20.GL_FLOAT, false, STRIDE_BYTES, 24)
        }
        if (colLoc >= 0) {
            GLES20.glEnableVertexAttribArray(colLoc)
            GLES20.glVertexAttribPointer(colLoc, 3, GLES20.GL_FLOAT, false, STRIDE_BYTES, 32)
        }

        GLES20.glDrawElements(drawMode, indexCount, GLES20.GL_UNSIGNED_SHORT, 0)

        if (posLoc >= 0) GLES20.glDisableVertexAttribArray(posLoc)
        if (normLoc >= 0) GLES20.glDisableVertexAttribArray(normLoc)
        if (uvLoc >= 0) GLES20.glDisableVertexAttribArray(uvLoc)
        if (colLoc >= 0) GLES20.glDisableVertexAttribArray(colLoc)

        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
        GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, 0)
    }

    fun dispose() {
        if (gpuReady) {
            val ids = intArrayOf(vboId, iboId)
            GLES20.glDeleteBuffers(2, ids, 0)
            gpuReady = false
        }
    }

    companion object {
        const val FLOATS_PER_VERTEX = 11
        const val STRIDE_BYTES = FLOATS_PER_VERTEX * 4
    }
}

/** Mutable mesh builder supporting boxes, tapered columns, spheres, pyramids, and terrain quads. */
class MeshDataBuilder {
    private val verts = ArrayList<Float>(1024)
    private val idxs = ArrayList<Short>(1024)

    fun vertexCount(): Int = verts.size / Mesh.FLOATS_PER_VERTEX

    fun addVertex(
        x: Float, y: Float, z: Float,
        nx: Float, ny: Float, nz: Float,
        u: Float, v: Float,
        r: Float, g: Float, b: Float,
    ): Short {
        val id = vertexCount()
        verts.add(x); verts.add(y); verts.add(z)
        verts.add(nx); verts.add(ny); verts.add(nz)
        verts.add(u); verts.add(v)
        verts.add(r); verts.add(g); verts.add(b)
        return id.toShort()
    }

    fun addTri(a: Short, b: Short, c: Short) {
        idxs.add(a); idxs.add(b); idxs.add(c)
    }

    fun addQuad(a: Short, b: Short, c: Short, d: Short) {
        addTri(a, b, c)
        addTri(a, c, d)
    }

    fun addBox(
        cx: Float, cy: Float, cz: Float,
        sx: Float, sy: Float, sz: Float,
        r: Float, g: Float, b: Float,
        uvScale: Float = 1f,
    ) {
        val hx = sx * 0.5f
        val hy = sy * 0.5f
        val hz = sz * 0.5f
        val x0 = cx - hx; val x1 = cx + hx
        val y0 = cy - hy; val y1 = cy + hy
        val z0 = cz - hz; val z1 = cz + hz

        // Front (+Z)
        var a = addVertex(x0, y0, z1, 0f, 0f, 1f, 0f, 0f, r, g, b)
        var b0 = addVertex(x1, y0, z1, 0f, 0f, 1f, sx * uvScale, 0f, r, g, b)
        var c = addVertex(x1, y1, z1, 0f, 0f, 1f, sx * uvScale, sy * uvScale, r, g, b)
        var d = addVertex(x0, y1, z1, 0f, 0f, 1f, 0f, sy * uvScale, r, g, b)
        addQuad(a, b0, c, d)

        // Back (-Z)
        a = addVertex(x1, y0, z0, 0f, 0f, -1f, 0f, 0f, r, g, b)
        b0 = addVertex(x0, y0, z0, 0f, 0f, -1f, sx * uvScale, 0f, r, g, b)
        c = addVertex(x0, y1, z0, 0f, 0f, -1f, sx * uvScale, sy * uvScale, r, g, b)
        d = addVertex(x1, y1, z0, 0f, 0f, -1f, 0f, sy * uvScale, r, g, b)
        addQuad(a, b0, c, d)

        // Right (+X)
        a = addVertex(x1, y0, z1, 1f, 0f, 0f, 0f, 0f, r * 0.94f, g * 0.94f, b * 0.96f)
        b0 = addVertex(x1, y0, z0, 1f, 0f, 0f, sz * uvScale, 0f, r * 0.94f, g * 0.94f, b * 0.96f)
        c = addVertex(x1, y1, z0, 1f, 0f, 0f, sz * uvScale, sy * uvScale, r * 0.94f, g * 0.94f, b * 0.96f)
        d = addVertex(x1, y1, z1, 1f, 0f, 0f, 0f, sy * uvScale, r * 0.94f, g * 0.94f, b * 0.96f)
        addQuad(a, b0, c, d)

        // Left (-X)
        a = addVertex(x0, y0, z0, -1f, 0f, 0f, 0f, 0f, r * 0.94f, g * 0.94f, b * 0.96f)
        b0 = addVertex(x0, y0, z1, -1f, 0f, 0f, sz * uvScale, 0f, r * 0.94f, g * 0.94f, b * 0.96f)
        c = addVertex(x0, y1, z1, -1f, 0f, 0f, sz * uvScale, sy * uvScale, r * 0.94f, g * 0.94f, b * 0.96f)
        d = addVertex(x0, y1, z0, -1f, 0f, 0f, 0f, sy * uvScale, r * 0.94f, g * 0.94f, b * 0.96f)
        addQuad(a, b0, c, d)

        // Top (+Y)
        a = addVertex(x0, y1, z1, 0f, 1f, 0f, 0f, 0f, r * 1.06f, g * 1.06f, b * 1.06f)
        b0 = addVertex(x1, y1, z1, 0f, 1f, 0f, sx * uvScale, 0f, r * 1.06f, g * 1.06f, b * 1.06f)
        c = addVertex(x1, y1, z0, 0f, 1f, 0f, sx * uvScale, sz * uvScale, r * 1.06f, g * 1.06f, b * 1.06f)
        d = addVertex(x0, y1, z0, 0f, 1f, 0f, 0f, sz * uvScale, r * 1.06f, g * 1.06f, b * 1.06f)
        addQuad(a, b0, c, d)

        // Bottom (-Y)
        a = addVertex(x0, y0, z0, 0f, -1f, 0f, 0f, 0f, r * 0.7f, g * 0.7f, b * 0.7f)
        b0 = addVertex(x1, y0, z0, 0f, -1f, 0f, sx * uvScale, 0f, r * 0.7f, g * 0.7f, b * 0.7f)
        c = addVertex(x1, y0, z1, 0f, -1f, 0f, sx * uvScale, sz * uvScale, r * 0.7f, g * 0.7f, b * 0.7f)
        d = addVertex(x0, y0, z1, 0f, -1f, 0f, 0f, sz * uvScale, r * 0.7f, g * 0.7f, b * 0.7f)
        addQuad(a, b0, c, d)
    }

    fun addCylinder(
        cx: Float, y0: Float, cz: Float,
        rBottom: Float, rTop: Float, height: Float,
        segments: Int,
        r: Float, g: Float, b: Float,
        capTop: Boolean = true,
        capBottom: Boolean = false,
        twistRad: Float = 0f,
    ) {
        val y1 = y0 + height
        for (i in 0 until segments) {
            val a0 = (i.toFloat() / segments) * (Math.PI * 2.0).toFloat()
            val a1 = ((i + 1).toFloat() / segments) * (Math.PI * 2.0).toFloat()
            val c0 = kotlin.math.cos(a0); val s0 = kotlin.math.sin(a0)
            val c1 = kotlin.math.cos(a1); val s1 = kotlin.math.sin(a1)
            val tc0 = kotlin.math.cos(a0 + twistRad); val ts0 = kotlin.math.sin(a0 + twistRad)
            val tc1 = kotlin.math.cos(a1 + twistRad); val ts1 = kotlin.math.sin(a1 + twistRad)

            val nx = kotlin.math.cos((a0 + a1) * 0.5f)
            val nz = kotlin.math.sin((a0 + a1) * 0.5f)
            val slope = (rBottom - rTop) / kotlin.math.max(height, 0.01f)
            val nLen = kotlin.math.sqrt(nx * nx + nz * nz + slope * slope)

            val v0 = addVertex(cx + c0 * rBottom, y0, cz + s0 * rBottom, nx / nLen, slope / nLen, nz / nLen, i.toFloat() / segments, 0f, r, g, b)
            val v1 = addVertex(cx + c1 * rBottom, y0, cz + s1 * rBottom, nx / nLen, slope / nLen, nz / nLen, (i + 1).toFloat() / segments, 0f, r, g, b)
            val v2 = addVertex(cx + tc1 * rTop, y1, cz + ts1 * rTop, nx / nLen, slope / nLen, nz / nLen, (i + 1).toFloat() / segments, 1f, r * 1.05f, g * 1.05f, b * 1.05f)
            val v3 = addVertex(cx + tc0 * rTop, y1, cz + ts0 * rTop, nx / nLen, slope / nLen, nz / nLen, i.toFloat() / segments, 1f, r * 1.05f, g * 1.05f, b * 1.05f)
            addQuad(v0, v1, v2, v3)
        }
        if (capTop && rTop > 0.001f) {
            val center = addVertex(cx, y1, cz, 0f, 1f, 0f, 0.5f, 0.5f, r * 1.08f, g * 1.08f, b * 1.08f)
            for (i in 0 until segments) {
                val a0 = (i.toFloat() / segments) * (Math.PI * 2.0).toFloat() + twistRad
                val a1 = ((i + 1).toFloat() / segments) * (Math.PI * 2.0).toFloat() + twistRad
                val v0 = addVertex(cx + kotlin.math.cos(a0) * rTop, y1, cz + kotlin.math.sin(a0) * rTop, 0f, 1f, 0f, 0f, 0f, r * 1.05f, g * 1.05f, b * 1.05f)
                val v1 = addVertex(cx + kotlin.math.cos(a1) * rTop, y1, cz + kotlin.math.sin(a1) * rTop, 0f, 1f, 0f, 1f, 0f, r * 1.05f, g * 1.05f, b * 1.05f)
                addTri(center, v1, v0)
            }
        }
        if (capBottom && rBottom > 0.001f) {
            val center = addVertex(cx, y0, cz, 0f, -1f, 0f, 0.5f, 0.5f, r * 0.7f, g * 0.7f, b * 0.7f)
            for (i in 0 until segments) {
                val a0 = (i.toFloat() / segments) * (Math.PI * 2.0).toFloat()
                val a1 = ((i + 1).toFloat() / segments) * (Math.PI * 2.0).toFloat()
                val v0 = addVertex(cx + kotlin.math.cos(a0) * rBottom, y0, cz + kotlin.math.sin(a0) * rBottom, 0f, -1f, 0f, 0f, 0f, r * 0.7f, g * 0.7f, b * 0.7f)
                val v1 = addVertex(cx + kotlin.math.cos(a1) * rBottom, y0, cz + kotlin.math.sin(a1) * rBottom, 0f, -1f, 0f, 1f, 0f, r * 0.7f, g * 0.7f, b * 0.7f)
                addTri(center, v0, v1)
            }
        }
    }

    fun addOctahedron(
        cx: Float, cy: Float, cz: Float,
        rx: Float, ry: Float, rz: Float,
        r: Float, g: Float, b: Float,
    ) {
        val top = floatArrayOf(cx, cy + ry, cz)
        val bot = floatArrayOf(cx, cy - ry, cz)
        val ring = arrayOf(
            floatArrayOf(cx + rx, cy, cz),
            floatArrayOf(cx, cy, cz + rz),
            floatArrayOf(cx - rx, cy, cz),
            floatArrayOf(cx, cy, cz - rz),
        )
        for (i in 0 until 4) {
            val p1 = ring[i]
            val p2 = ring[(i + 1) % 4]
            addFlatTri(top, p2, p1, r * 1.12f, g * 1.12f, b * 1.12f)
            addFlatTri(bot, p1, p2, r * 0.85f, g * 0.85f, b * 0.85f)
        }
    }

    fun addSphere(
        cx: Float, cy: Float, cz: Float,
        radius: Float,
        stacks: Int, slices: Int,
        r: Float, g: Float, b: Float,
    ) {
        for (i in 0 until stacks) {
            val phi0 = (i.toFloat() / stacks) * Math.PI.toFloat()
            val phi1 = ((i + 1).toFloat() / stacks) * Math.PI.toFloat()
            for (j in 0 until slices) {
                val th0 = (j.toFloat() / slices) * (Math.PI * 2.0).toFloat()
                val th1 = ((j + 1).toFloat() / slices) * (Math.PI * 2.0).toFloat()
                val p00 = spherePt(phi0, th0)
                val p10 = spherePt(phi1, th0)
                val p11 = spherePt(phi1, th1)
                val p01 = spherePt(phi0, th1)
                val v0 = addVertex(cx + p00[0] * radius, cy + p00[1] * radius, cz + p00[2] * radius, p00[0], p00[1], p00[2], j.toFloat() / slices, i.toFloat() / stacks, r, g, b)
                val v1 = addVertex(cx + p10[0] * radius, cy + p10[1] * radius, cz + p10[2] * radius, p10[0], p10[1], p10[2], j.toFloat() / slices, (i + 1).toFloat() / stacks, r, g, b)
                val v2 = addVertex(cx + p11[0] * radius, cy + p11[1] * radius, cz + p11[2] * radius, p11[0], p11[1], p11[2], (j + 1).toFloat() / slices, (i + 1).toFloat() / stacks, r, g, b)
                val v3 = addVertex(cx + p01[0] * radius, cy + p01[1] * radius, cz + p01[2] * radius, p01[0], p01[1], p01[2], (j + 1).toFloat() / slices, i.toFloat() / stacks, r, g, b)
                addQuad(v0, v1, v2, v3)
            }
        }
    }

    private fun spherePt(phi: Float, theta: Float): FloatArray {
        val sp = kotlin.math.sin(phi)
        return floatArrayOf(sp * kotlin.math.cos(theta), kotlin.math.cos(phi), sp * kotlin.math.sin(theta))
    }

    private fun addFlatTri(p0: FloatArray, p1: FloatArray, p2: FloatArray, r: Float, g: Float, b: Float) {
        val ux = p1[0] - p0[0]; val uy = p1[1] - p0[1]; val uz = p1[2] - p0[2]
        val vx = p2[0] - p0[0]; val vy = p2[1] - p0[1]; val vz = p2[2] - p0[2]
        var nx = uy * vz - uz * vy
        var ny = uz * vx - ux * vz
        var nz = ux * vy - uy * vx
        val len = kotlin.math.sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-5f)
        nx /= len; ny /= len; nz /= len
        val a = addVertex(p0[0], p0[1], p0[2], nx, ny, nz, 0.5f, 1f, r, g, b)
        val b0 = addVertex(p1[0], p1[1], p1[2], nx, ny, nz, 0f, 0f, r, g, b)
        val c = addVertex(p2[0], p2[1], p2[2], nx, ny, nz, 1f, 0f, r, g, b)
        addTri(a, b0, c)
    }

    fun build(): Mesh = Mesh(verts.toFloatArray(), idxs.toShortArray())
}
