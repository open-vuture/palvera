package com.openvuture.palvera.launcher.live

import android.opengl.GLES20

/** A change shader over a full-screen quad, uv (0, 0) at the top left. Needs a GLES 3 context. */
internal class ShaderQuad(fragmentSource: String) {

    private val program = GlShaders.link(VERTEX, fragmentSource)
    private val positions = GlShaders.buffer(floatArrayOf(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f))

    // A bitmap's first row is its top: the top edge samples v = 0.
    private val coordinates = GlShaders.buffer(floatArrayOf(0f, 1f, 1f, 1f, 0f, 0f, 1f, 0f))

    fun use() = GLES20.glUseProgram(program)

    fun bind(unit: Int, texture: Int, name: String) {
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0 + unit)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texture)
        GLES20.glUniform1i(at(name), unit)
    }

    fun at(name: String) = GLES20.glGetUniformLocation(program, name)

    fun draw() {
        val position = GLES20.glGetAttribLocation(program, "aPosition")
        val coordinate = GLES20.glGetAttribLocation(program, "aCoordinate")
        GLES20.glEnableVertexAttribArray(position)
        GLES20.glVertexAttribPointer(position, 2, GLES20.GL_FLOAT, false, 0, positions)
        GLES20.glEnableVertexAttribArray(coordinate)
        GLES20.glVertexAttribPointer(coordinate, 2, GLES20.GL_FLOAT, false, 0, coordinates)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        GLES20.glDisableVertexAttribArray(position)
        GLES20.glDisableVertexAttribArray(coordinate)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
    }

    fun release() = GLES20.glDeleteProgram(program)

    private companion object {
        const val VERTEX = """#version 300 es
            in vec4 aPosition;
            in vec2 aCoordinate;
            out vec2 vUv;
            void main() {
                gl_Position = aPosition;
                vUv = aCoordinate;
            }
        """
    }
}
