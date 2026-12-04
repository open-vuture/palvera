package com.openvuture.palvera.launcher.live

import android.opengl.GLES20
import com.openvuture.palvera.launcher.outline.TransitionMaps

/** Everything one outline transition draws with that does not change from frame to frame. */
internal class OutlinePlan(
    val mapWidth: Int,
    val mapHeight: Int,
    val lineWidth: Float,
    val ink: FloatArray,
    val subjectX: Float,
    val subjectY: Float,
    val style: Int,
    val reveal: Int,
    val width: Int,
    val height: Int,
)

/** The outline shader (assets/shaders/outline.frag) over a full-screen quad. Needs a GLES 3 context. */
internal class OutlineProgram(fragmentSource: String) {

    private val program = GlShaders.link(VERTEX, fragmentSource)
    private val positions = GlShaders.buffer(floatArrayOf(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f))

    // A bitmap's first row is its top: the top edge samples v = 0, as Qt's texture coordinates do.
    private val coordinates = GlShaders.buffer(floatArrayOf(0f, 1f, 1f, 1f, 0f, 0f, 1f, 0f))

    fun draw(old: Int, new: Int, field: Int, order: Int, plan: OutlinePlan, progress: Float) {
        GLES20.glUseProgram(program)
        bind(0, old, "uOld")
        bind(1, new, "uNew")
        bind(2, field, "uField")
        bind(3, order, "uOrder")
        GLES20.glUniform1f(at("progress"), progress)
        GLES20.glUniform1f(at("sw"), plan.width.toFloat())
        GLES20.glUniform1f(at("sh"), plan.height.toFloat())
        GLES20.glUniform1f(at("fw"), plan.mapWidth.toFloat())
        GLES20.glUniform1f(at("fh"), plan.mapHeight.toFloat())
        GLES20.glUniform1f(at("lineW"), plan.lineWidth)
        GLES20.glUniform1f(at("sdRange"), TransitionMaps.SD_RANGE)
        GLES20.glUniform3f(at("ink"), plan.ink[0], plan.ink[1], plan.ink[2])
        GLES20.glUniform2f(at("subject"), plan.subjectX, plan.subjectY)
        GLES20.glUniform1f(at("style"), plan.style.toFloat())
        GLES20.glUniform1f(at("reveal"), plan.reveal.toFloat())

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

    private fun bind(unit: Int, texture: Int, name: String) {
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0 + unit)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texture)
        GLES20.glUniform1i(at(name), unit)
    }

    private fun at(name: String) = GLES20.glGetUniformLocation(program, name)

    companion object {
        const val FRAGMENT_ASSET = "shaders/outline.frag"

        private const val VERTEX = """#version 300 es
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
