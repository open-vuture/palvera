package com.openvuture.palvera.launcher.live

import android.opengl.GLES20

/** The plain change shader (assets/shaders/change.frag). Needs a GLES 3 context. */
internal class ChangeProgram(fragmentSource: String) {

    private val quad = ShaderQuad(fragmentSource)

    fun draw(old: Int, new: Int, plan: PlainChangePlan, easedProgress: Float) {
        quad.use()
        quad.bind(0, old, "uOld")
        quad.bind(1, new, "uNew")
        GLES20.glUniform1f(quad.at("mode"), plan.mode.toFloat())
        GLES20.glUniform1f(quad.at("progress"), easedProgress)
        GLES20.glUniform1f(quad.at("sw"), plan.width.toFloat())
        GLES20.glUniform1f(quad.at("sh"), plan.height.toFloat())
        GLES20.glUniform2f(quad.at("dir"), plan.slideX, plan.slideY)
        GLES20.glUniform1f(quad.at("wipeDir"), plan.wipeSide.toFloat())
        GLES20.glUniform2f(quad.at("center"), plan.centerX, plan.centerY)
        GLES20.glUniform3f(quad.at("ink"), plan.ink[0], plan.ink[1], plan.ink[2])
        quad.draw()
    }

    fun release() = quad.release()

    companion object {
        const val FRAGMENT_ASSET = "shaders/change.frag"
    }
}
