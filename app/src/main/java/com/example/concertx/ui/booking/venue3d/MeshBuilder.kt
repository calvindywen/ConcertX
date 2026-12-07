package com.example.concertx.ui.booking.venue3d

import android.graphics.Color
import android.opengl.GLES20
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer

class MeshBuilder {

    private val data = ArrayList<Float>()

    val vertexCount: Int get() = data.size / FLOATS_PER_VERTEX

    fun box(minX: Float, minY: Float, minZ: Float, maxX: Float, maxY: Float, maxZ: Float, color: Int): MeshBuilder {
        val r = Color.red(color) / 255f
        val g = Color.green(color) / 255f
        val b = Color.blue(color) / 255f
        quad(minX, maxY, minZ, maxX, maxY, minZ, maxX, maxY, maxZ, minX, maxY, maxZ, 0f, 1f, 0f, r, g, b)
        quad(minX, minY, maxZ, maxX, minY, maxZ, maxX, minY, minZ, minX, minY, minZ, 0f, -1f, 0f, r, g, b)
        quad(minX, minY, maxZ, minX, maxY, maxZ, maxX, maxY, maxZ, maxX, minY, maxZ, 0f, 0f, 1f, r, g, b)
        quad(maxX, minY, minZ, maxX, maxY, minZ, minX, maxY, minZ, minX, minY, minZ, 0f, 0f, -1f, r, g, b)
        quad(minX, minY, minZ, minX, maxY, minZ, minX, maxY, maxZ, minX, minY, maxZ, -1f, 0f, 0f, r, g, b)
        quad(maxX, minY, maxZ, maxX, maxY, maxZ, maxX, maxY, minZ, maxX, minY, minZ, 1f, 0f, 0f, r, g, b)
        return this
    }

    fun beam(length: Float, radius: Float, color: Int): MeshBuilder {
        val r = Color.red(color) / 255f
        val g = Color.green(color) / 255f
        val b = Color.blue(color) / 255f
        val corners = listOf(-radius to -radius, radius to -radius, radius to radius, -radius to radius)
        for (i in corners.indices) {
            val (x1, z1) = corners[i]
            val (x2, z2) = corners[(i + 1) % corners.size]
            vertex(0f, 0f, 0f, 0f, 1f, 0f, r, g, b)
            vertex(x1, -length, z1, 0f, 1f, 0f, r, g, b)
            vertex(x2, -length, z2, 0f, 1f, 0f, r, g, b)
        }
        return this
    }

    private fun quad(
        x1: Float, y1: Float, z1: Float,
        x2: Float, y2: Float, z2: Float,
        x3: Float, y3: Float, z3: Float,
        x4: Float, y4: Float, z4: Float,
        nx: Float, ny: Float, nz: Float,
        r: Float, g: Float, b: Float
    ) {
        vertex(x1, y1, z1, nx, ny, nz, r, g, b)
        vertex(x2, y2, z2, nx, ny, nz, r, g, b)
        vertex(x3, y3, z3, nx, ny, nz, r, g, b)
        vertex(x1, y1, z1, nx, ny, nz, r, g, b)
        vertex(x3, y3, z3, nx, ny, nz, r, g, b)
        vertex(x4, y4, z4, nx, ny, nz, r, g, b)
    }

    private fun vertex(x: Float, y: Float, z: Float, nx: Float, ny: Float, nz: Float, r: Float, g: Float, b: Float) {
        data.add(x); data.add(y); data.add(z)
        data.add(nx); data.add(ny); data.add(nz)
        data.add(r); data.add(g); data.add(b)
    }

    fun build(): Mesh {
        val buffer = ByteBuffer.allocateDirect(data.size * BYTES_PER_FLOAT)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
        data.forEach { buffer.put(it) }
        buffer.position(0)
        return Mesh(buffer, vertexCount)
    }

    companion object {
        const val FLOATS_PER_VERTEX = 9
        const val BYTES_PER_FLOAT = 4
        const val STRIDE = FLOATS_PER_VERTEX * BYTES_PER_FLOAT
    }
}

class Mesh(private val buffer: FloatBuffer, val vertexCount: Int) {

    private var bufferId = 0

    fun upload() {
        val ids = IntArray(1)
        GLES20.glGenBuffers(1, ids, 0)
        bufferId = ids[0]
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, bufferId)
        GLES20.glBufferData(
            GLES20.GL_ARRAY_BUFFER,
            vertexCount * MeshBuilder.STRIDE,
            buffer,
            GLES20.GL_STATIC_DRAW
        )
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
    }

    fun draw(positionHandle: Int, normalHandle: Int, colorHandle: Int) {
        if (vertexCount == 0) return
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, bufferId)
        GLES20.glEnableVertexAttribArray(positionHandle)
        GLES20.glVertexAttribPointer(positionHandle, 3, GLES20.GL_FLOAT, false, MeshBuilder.STRIDE, 0)
        GLES20.glEnableVertexAttribArray(normalHandle)
        GLES20.glVertexAttribPointer(normalHandle, 3, GLES20.GL_FLOAT, false, MeshBuilder.STRIDE, 3 * MeshBuilder.BYTES_PER_FLOAT)
        GLES20.glEnableVertexAttribArray(colorHandle)
        GLES20.glVertexAttribPointer(colorHandle, 3, GLES20.GL_FLOAT, false, MeshBuilder.STRIDE, 6 * MeshBuilder.BYTES_PER_FLOAT)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, vertexCount)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
    }
}
