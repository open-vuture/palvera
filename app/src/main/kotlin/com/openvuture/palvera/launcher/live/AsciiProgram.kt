package com.openvuture.palvera.launcher.live

import android.opengl.GLES20

/** Everything one ASCII change draws with; [mode] is ascii.frag's. */
internal class AsciiPlan(
    val mode: Int,
    val width: Int,
    val height: Int,
    val levels: List<AsciiLevel>,
    val centerX: Float,
    val centerY: Float,
)

/** The ASCII change shader (assets/shaders/ascii.frag). Needs a GLES 3 context. */
internal class AsciiProgram(fragmentSource: String) {

    private val quad = ShaderQuad(fragmentSource)

    @Suppress("LongParameterList")
    fun draw(old: Int, new: Int, cells: Int, atlas: Int, plan: AsciiPlan, progress: Float) {
        quad.use()
        quad.bind(0, old, "uOld")
        quad.bind(1, new, "uNew")
        quad.bind(2, cells, "uCells")
        quad.bind(3, atlas, "uAtlas")
        GLES20.glUniform1f(quad.at("mode"), plan.mode.toFloat())
        GLES20.glUniform1f(quad.at("progress"), progress)
        GLES20.glUniform2f(quad.at("dev"), plan.width.toFloat(), plan.height.toFloat())
        plan.levels.forEachIndexed { index, level ->
            GLES20.glUniform4f(quad.at("lv$index"), level.cellWidth.toFloat(), level.cellHeight.toFloat(), level.columns.toFloat(), level.rows.toFloat())
        }
        GLES20.glUniform2f(quad.at("center"), plan.centerX, plan.centerY)
        quad.draw()
    }

    fun release() = quad.release()

    companion object {
        const val FRAGMENT_ASSET = "shaders/ascii.frag"
    }
}
