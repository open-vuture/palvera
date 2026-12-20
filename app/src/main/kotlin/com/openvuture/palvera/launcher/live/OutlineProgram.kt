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

/** The outline's stroke, the same in the wallpaper and its preview. */
internal const val LINE_WIDTH_DP = 1.25f

/** The outline shader (assets/shaders/outline.frag). Needs a GLES 3 context. */
internal class OutlineProgram(fragmentSource: String) {

    private val quad = ShaderQuad(fragmentSource)

    fun draw(old: Int, new: Int, field: Int, order: Int, plan: OutlinePlan, progress: Float) {
        quad.use()
        quad.bind(0, old, "uOld")
        quad.bind(1, new, "uNew")
        quad.bind(2, field, "uField")
        quad.bind(3, order, "uOrder")
        GLES20.glUniform1f(quad.at("progress"), progress)
        GLES20.glUniform1f(quad.at("sw"), plan.width.toFloat())
        GLES20.glUniform1f(quad.at("sh"), plan.height.toFloat())
        GLES20.glUniform1f(quad.at("fw"), plan.mapWidth.toFloat())
        GLES20.glUniform1f(quad.at("fh"), plan.mapHeight.toFloat())
        GLES20.glUniform1f(quad.at("lineW"), plan.lineWidth)
        GLES20.glUniform1f(quad.at("sdRange"), TransitionMaps.SD_RANGE)
        GLES20.glUniform3f(quad.at("ink"), plan.ink[0], plan.ink[1], plan.ink[2])
        GLES20.glUniform2f(quad.at("subject"), plan.subjectX, plan.subjectY)
        GLES20.glUniform1f(quad.at("style"), plan.style.toFloat())
        GLES20.glUniform1f(quad.at("reveal"), plan.reveal.toFloat())
        quad.draw()
    }

    fun release() = quad.release()

    companion object {
        const val FRAGMENT_ASSET = "shaders/outline.frag"
    }
}
