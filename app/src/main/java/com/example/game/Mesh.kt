package com.example.game

import android.opengl.GLES20
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.ShortBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Interleaved vertex mesh: position (3), normal (3), uv (2) => 8 floats per vertex.
 */
class Mesh(vertices: FloatArray, indices: ShortArray) {
    private val vertexBuffer: FloatBuffer =
        ByteBuffer.allocateDirect(vertices.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .apply {
                put(vertices)
                position(0)
            }

    private val indexBuffer: ShortBuffer =
        ByteBuffer.allocateDirect(indices.size * 2)
            .order(ByteOrder.nativeOrder())
            .asShortBuffer()
            .apply {
                put(indices)
                position(0)
            }

    val indexCount: Int = indices.size

    fun draw(posHandle: Int, normalHandle: Int = -1, uvHandle: Int = -1) {
        val stride = 8 * 4
        vertexBuffer.position(0)
        GLES20.glEnableVertexAttribArray(posHandle)
        GLES20.glVertexAttribPointer(posHandle, 3, GLES20.GL_FLOAT, false, stride, vertexBuffer)

        if (normalHandle >= 0) {
            vertexBuffer.position(3)
            GLES20.glEnableVertexAttribArray(normalHandle)
            GLES20.glVertexAttribPointer(normalHandle, 3, GLES20.GL_FLOAT, false, stride, vertexBuffer)
        }

        if (uvHandle >= 0) {
            vertexBuffer.position(6)
            GLES20.glEnableVertexAttribArray(uvHandle)
            GLES20.glVertexAttribPointer(uvHandle, 2, GLES20.GL_FLOAT, false, stride, vertexBuffer)
        }

        indexBuffer.position(0)
        GLES20.glDrawElements(GLES20.GL_TRIANGLES, indexCount, GLES20.GL_UNSIGNED_SHORT, indexBuffer)
    }
}

object MeshFactory {

    /**
     * Unit box centered at origin with size 1x1x1 (half-extent 0.5).
     * Each face has distinct normals and 0..1 UVs (roof normal is +Y).
     */
    fun createBox(): Mesh {
        val p = 0.5f
        val verts = floatArrayOf(
            // Front (+Z)
            -p, -p,  p,  0f,  0f,  1f,  0f, 0f,
             p, -p,  p,  0f,  0f,  1f,  1f, 0f,
             p,  p,  p,  0f,  0f,  1f,  1f, 1f,
            -p,  p,  p,  0f,  0f,  1f,  0f, 1f,
            // Back (-Z)
             p, -p, -p,  0f,  0f, -1f,  0f, 0f,
            -p, -p, -p,  0f,  0f, -1f,  1f, 0f,
            -p,  p, -p,  0f,  0f, -1f,  1f, 1f,
             p,  p, -p,  0f,  0f, -1f,  0f, 1f,
            // Right (+X)
             p, -p,  p,  1f,  0f,  0f,  0f, 0f,
             p, -p, -p,  1f,  0f,  0f,  1f, 0f,
             p,  p, -p,  1f,  0f,  0f,  1f, 1f,
             p,  p,  p,  1f,  0f,  0f,  0f, 1f,
            // Left (-X)
            -p, -p, -p, -1f,  0f,  0f,  0f, 0f,
            -p, -p,  p, -1f,  0f,  0f,  1f, 0f,
            -p,  p,  p, -1f,  0f,  0f,  1f, 1f,
            -p,  p, -p, -1f,  0f,  0f,  0f, 1f,
            // Top (+Y)
            -p,  p,  p,  0f,  1f,  0f,  0f, 0f,
             p,  p,  p,  0f,  1f,  0f,  1f, 0f,
             p,  p, -p,  0f,  1f,  0f,  1f, 1f,
            -p,  p, -p,  0f,  1f,  0f,  0f, 1f,
            // Bottom (-Y)
            -p, -p, -p,  0f, -1f,  0f,  0f, 0f,
             p, -p, -p,  0f, -1f,  0f,  1f, 0f,
             p, -p,  p,  0f, -1f,  0f,  1f, 1f,
            -p, -p,  p,  0f, -1f,  0f,  0f, 1f
        )
        val indices = ShortArray(36)
        for (f in 0 until 6) {
            val v = (f * 4).toShort()
            val i = f * 6
            indices[i] = v
            indices[i + 1] = (v + 1).toShort()
            indices[i + 2] = (v + 2).toShort()
            indices[i + 3] = v
            indices[i + 4] = (v + 2).toShort()
            indices[i + 5] = (v + 3).toShort()
        }
        return Mesh(verts, indices)
    }

    /**
     * Smooth UV sphere of radius 1 centered at origin.
     */
    fun createSphere(stacks: Int = 12, slices: Int = 18): Mesh {
        val vertsList = ArrayList<Float>((stacks + 1) * (slices + 1) * 8)
        val idxList = ArrayList<Short>(stacks * slices * 6)

        for (i in 0..stacks) {
            val v = i.toFloat() / stacks
            val phi = v * PI.toFloat()
            val sinPhi = sin(phi)
            val cosPhi = cos(phi)
            for (j in 0..slices) {
                val u = j.toFloat() / slices
                val theta = u * (2.0 * PI).toFloat()
                val sinTheta = sin(theta)
                val cosTheta = cos(theta)
                val x = cosTheta * sinPhi
                val y = cosPhi
                val z = sinTheta * sinPhi
                vertsList.add(x)
                vertsList.add(y)
                vertsList.add(z)
                vertsList.add(x)
                vertsList.add(y)
                vertsList.add(z)
                vertsList.add(u)
                vertsList.add(v)
            }
        }

        val stride = slices + 1
        for (i in 0 until stacks) {
            for (j in 0 until slices) {
                val a = (i * stride + j).toShort()
                val b = ((i + 1) * stride + j).toShort()
                val c = ((i + 1) * stride + j + 1).toShort()
                val d = (i * stride + j + 1).toShort()
                idxList.add(a); idxList.add(d); idxList.add(b)
                idxList.add(b); idxList.add(d); idxList.add(c)
            }
        }
        return Mesh(vertsList.toFloatArray(), idxList.toShortArray())
    }

    /**
     * Vertical cylinder along Y axis from -0.5 to +0.5, radius 1.
     */
    fun createCylinder(segments: Int = 14, topRadius: Float = 1f, bottomRadius: Float = 1f): Mesh {
        val vertsList = ArrayList<Float>()
        val idxList = ArrayList<Short>()
        var vertOffset = 0

        // Side wall
        for (i in 0..segments) {
            val u = i.toFloat() / segments
            val theta = u * (2.0 * PI).toFloat()
            val cx = cos(theta)
            val cz = sin(theta)

            // Bottom ring
            vertsList.add(cx * bottomRadius); vertsList.add(-0.5f); vertsList.add(cz * bottomRadius)
            vertsList.add(cx); vertsList.add(0f); vertsList.add(cz)
            vertsList.add(u); vertsList.add(0f)

            // Top ring
            vertsList.add(cx * topRadius); vertsList.add(0.5f); vertsList.add(cz * topRadius)
            vertsList.add(cx); vertsList.add(0f); vertsList.add(cz)
            vertsList.add(u); vertsList.add(1f)
        }
        for (i in 0 until segments) {
            val a = (i * 2).toShort()
            val b = (i * 2 + 1).toShort()
            val c = (i * 2 + 3).toShort()
            val d = (i * 2 + 2).toShort()
            idxList.add(a); idxList.add(b); idxList.add(c)
            idxList.add(a); idxList.add(c); idxList.add(d)
        }
        vertOffset = (segments + 1) * 2

        // Top cap
        val topCenter = vertOffset.toShort()
        vertsList.add(0f); vertsList.add(0.5f); vertsList.add(0f)
        vertsList.add(0f); vertsList.add(1f); vertsList.add(0f)
        vertsList.add(0.5f); vertsList.add(0.5f)
        vertOffset++
        for (i in 0..segments) {
            val theta = i.toFloat() / segments * (2.0 * PI).toFloat()
            vertsList.add(cos(theta) * topRadius); vertsList.add(0.5f); vertsList.add(sin(theta) * topRadius)
            vertsList.add(0f); vertsList.add(1f); vertsList.add(0f)
            vertsList.add(0.5f); vertsList.add(0.5f)
        }
        for (i in 0 until segments) {
            idxList.add(topCenter)
            idxList.add((topCenter + 1 + i + 1).toShort())
            idxList.add((topCenter + 1 + i).toShort())
        }
        vertOffset += segments + 1

        // Bottom cap
        val botCenter = vertOffset.toShort()
        vertsList.add(0f); vertsList.add(-0.5f); vertsList.add(0f)
        vertsList.add(0f); vertsList.add(-1f); vertsList.add(0f)
        vertsList.add(0.5f); vertsList.add(0.5f)
        vertOffset++
        for (i in 0..segments) {
            val theta = i.toFloat() / segments * (2.0 * PI).toFloat()
            vertsList.add(cos(theta) * bottomRadius); vertsList.add(-0.5f); vertsList.add(sin(theta) * bottomRadius)
            vertsList.add(0f); vertsList.add(-1f); vertsList.add(0f)
            vertsList.add(0.5f); vertsList.add(0.5f)
        }
        for (i in 0 until segments) {
            idxList.add(botCenter)
            idxList.add((botCenter + 1 + i).toShort())
            idxList.add((botCenter + 1 + i + 1).toShort())
        }

        return Mesh(vertsList.toFloatArray(), idxList.toShortArray())
    }

    /**
     * Horizontal flat torus/ring in XZ plane, radius 1, tube radius [tube].
     */
    fun createRing(majorSegs: Int = 20, minorSegs: Int = 8, tube: Float = 0.14f): Mesh {
        val vertsList = ArrayList<Float>()
        val idxList = ArrayList<Short>()
        for (i in 0..majorSegs) {
            val u = i.toFloat() / majorSegs
            val theta = u * (2.0 * PI).toFloat()
            val cosT = cos(theta)
            val sinT = sin(theta)
            for (j in 0..minorSegs) {
                val v = j.toFloat() / minorSegs
                val phi = v * (2.0 * PI).toFloat()
                val cosP = cos(phi)
                val sinP = sin(phi)
                val r = 1f + tube * cosP
                val x = cosT * r
                val y = tube * sinP
                val z = sinT * r
                val nx = cosT * cosP
                val ny = sinP
                val nz = sinT * cosP
                vertsList.add(x); vertsList.add(y); vertsList.add(z)
                vertsList.add(nx); vertsList.add(ny); vertsList.add(nz)
                vertsList.add(u); vertsList.add(v)
            }
        }
        val stride = minorSegs + 1
        for (i in 0 until majorSegs) {
            for (j in 0 until minorSegs) {
                val a = (i * stride + j).toShort()
                val b = ((i + 1) * stride + j).toShort()
                val c = ((i + 1) * stride + j + 1).toShort()
                val d = (i * stride + j + 1).toShort()
                idxList.add(a); idxList.add(b); idxList.add(c)
                idxList.add(a); idxList.add(c); idxList.add(d)
            }
        }
        return Mesh(vertsList.toFloatArray(), idxList.toShortArray())
    }

    /**
     * Flat horizontal disc in XZ plane at y=0, radius 1.
     */
    fun createDisc(segments: Int = 18): Mesh {
        val vertsList = ArrayList<Float>()
        val idxList = ArrayList<Short>()
        vertsList.add(0f); vertsList.add(0f); vertsList.add(0f)
        vertsList.add(0f); vertsList.add(1f); vertsList.add(0f)
        vertsList.add(0.5f); vertsList.add(0.5f)
        for (i in 0..segments) {
            val theta = i.toFloat() / segments * (2.0 * PI).toFloat()
            val c = cos(theta)
            val s = sin(theta)
            vertsList.add(c); vertsList.add(0f); vertsList.add(s)
            vertsList.add(0f); vertsList.add(1f); vertsList.add(0f)
            vertsList.add(c * 0.5f + 0.5f); vertsList.add(s * 0.5f + 0.5f)
        }
        for (i in 0 until segments) {
            idxList.add(0)
            idxList.add((1 + i + 1).toShort())
            idxList.add((1 + i).toShort())
        }
        return Mesh(vertsList.toFloatArray(), idxList.toShortArray())
    }

    /**
     * Open cylinder tube for light beacon pillars (vertical Y 0..1, radius 1).
     */
    fun createBeaconTube(segments: Int = 14): Mesh {
        val vertsList = ArrayList<Float>()
        val idxList = ArrayList<Short>()
        for (i in 0..segments) {
            val u = i.toFloat() / segments
            val theta = u * (2.0 * PI).toFloat()
            val c = cos(theta)
            val s = sin(theta)
            vertsList.add(c); vertsList.add(0f); vertsList.add(s)
            vertsList.add(c); vertsList.add(0f); vertsList.add(s)
            vertsList.add(u); vertsList.add(0f)

            vertsList.add(c); vertsList.add(1f); vertsList.add(s)
            vertsList.add(c); vertsList.add(0f); vertsList.add(s)
            vertsList.add(u); vertsList.add(1f)
        }
        for (i in 0 until segments) {
            val a = (i * 2).toShort()
            val b = (i * 2 + 1).toShort()
            val c = (i * 2 + 3).toShort()
            val d = (i * 2 + 2).toShort()
            idxList.add(a); idxList.add(b); idxList.add(c)
            idxList.add(a); idxList.add(c); idxList.add(d)
        }
        return Mesh(vertsList.toFloatArray(), idxList.toShortArray())
    }

    /**
     * Screen-aligned sky backdrop quad (-1..1 in NDC).
     */
    fun createScreenQuad(): Mesh {
        val verts = floatArrayOf(
            -1f, -1f, 0f,  0f, 0f, 1f,  0f, 0f,
             1f, -1f, 0f,  0f, 0f, 1f,  1f, 0f,
             1f,  1f, 0f,  0f, 0f, 1f,  1f, 1f,
            -1f,  1f, 0f,  0f, 0f, 1f,  0f, 1f
        )
        val idx = shortArrayOf(0, 1, 2, 0, 2, 3)
        return Mesh(verts, idx)
    }
}
