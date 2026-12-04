package com.openvuture.palvera.launcher.live

import android.graphics.Bitmap
import android.opengl.GLES20
import android.opengl.GLUtils
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.cos
import kotlin.math.sin

internal data class TiltFrame(
    /** Counter-clockwise on screen, in degrees: what keeps the pictures level while the screen tilts. */
    val screenDegrees: Float,
    val landscapeWeight: Float,
)

/** Owned by [WallpaperGl]; call only on its thread, where its GL context is current. */
internal class TiltLayer {
    private val program = GlShaders.link(VERTEX_SHADER, FRAGMENT_SHADER)
    private val textures = IntArray(2)
    private var portraitSize = 0 to 0
    private var landscapeSize = 0 to 0

    var isLoaded = false
        private set

    init {
        GLES20.glGenTextures(2, textures, 0)
        for (texture in textures) {
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texture)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        }
    }

    /** [portrait] is fitted to the screen held upright, [landscape] to it on its side. */
    fun load(portrait: Bitmap, landscape: Bitmap) {
        upload(textures[PORTRAIT], portrait)
        upload(textures[LANDSCAPE], landscape)
        portraitSize = portrait.width to portrait.height
        landscapeSize = landscape.width to landscape.height
        isLoaded = true
    }

    /** The texture a video frame is rendered into, taking that frame's size. */
    fun captureTarget(landscape: Boolean, width: Int, height: Int): Int {
        if (landscape) landscapeSize = width to height else portraitSize = width to height
        return textures[if (landscape) LANDSCAPE else PORTRAIT]
    }

    /** Both textures shrink to a pixel: two screen-sized pictures are not kept for a turn that cannot come. */
    fun unload() {
        for (texture in textures) {
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texture)
            GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, 1, 1, 0, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, ONE_PIXEL)
        }
        isLoaded = false
    }

    fun draw(frame: TiltFrame, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        GLES20.glClearColor(0f, 0f, 0f, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_ONE, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        if (frame.landscapeWeight < 1f) drawPicture(PORTRAIT, portraitSize, 1f, frame.screenDegrees, width, height)
        if (frame.landscapeWeight > 0f) drawPicture(LANDSCAPE, landscapeSize, frame.landscapeWeight, frame.screenDegrees, width, height)
        GLES20.glDisable(GLES20.GL_BLEND)
    }

    @Suppress("LongParameterList")
    private fun drawPicture(which: Int, size: Pair<Int, Int>, alpha: Float, degrees: Float, width: Int, height: Int) {
        val (boxWidth, boxHeight) = size.first.toFloat() to size.second.toFloat()
        val scale = TiltAngle.cover(boxWidth, boxHeight, width.toFloat(), height.toFloat(), degrees)
        val radians = Math.toRadians(degrees.toDouble())
        val c = cos(radians).toFloat()
        val s = sin(radians).toFloat()
        val halfWidth = boxWidth * scale / 2f
        val halfHeight = boxHeight * scale / 2f
        // Order: bottom-left, bottom-right, top-left, top-right; y down, then mapped to clip space.
        val corners = floatArrayOf(-halfWidth, halfHeight, halfWidth, halfHeight, -halfWidth, -halfHeight, halfWidth, -halfHeight)
        val positions = FloatArray(corners.size)
        for (index in 0 until corners.size / 2) {
            val x = corners[index * 2]
            val y = corners[index * 2 + 1]
            positions[index * 2] = (x * c + y * s) / (width / 2f)
            positions[index * 2 + 1] = -(-x * s + y * c) / (height / 2f)
        }

        GLES20.glUseProgram(program)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textures[which])
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uAlpha"), alpha)
        val position = GLES20.glGetAttribLocation(program, "aPosition")
        val coordinate = GLES20.glGetAttribLocation(program, "aCoordinate")
        GLES20.glEnableVertexAttribArray(position)
        GLES20.glVertexAttribPointer(position, 2, GLES20.GL_FLOAT, false, 0, GlShaders.buffer(positions))
        GLES20.glEnableVertexAttribArray(coordinate)
        GLES20.glVertexAttribPointer(coordinate, 2, GLES20.GL_FLOAT, false, 0, GlShaders.buffer(COORDINATES))
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        GLES20.glDisableVertexAttribArray(position)
        GLES20.glDisableVertexAttribArray(coordinate)
    }

    private fun upload(texture: Int, bitmap: Bitmap) {
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texture)
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bitmap, 0)
    }

    fun release() {
        GLES20.glDeleteTextures(2, textures, 0)
        GLES20.glDeleteProgram(program)
    }

    private companion object {
        const val PORTRAIT = 0
        const val LANDSCAPE = 1

        /** A bitmap's first row is its top, so the top corners sample t = 0. */
        val COORDINATES = floatArrayOf(0f, 1f, 1f, 1f, 0f, 0f, 1f, 0f)
        val ONE_PIXEL: ByteBuffer = ByteBuffer.allocateDirect(4).order(ByteOrder.nativeOrder())

        const val VERTEX_SHADER = """
            attribute vec4 aPosition;
            attribute vec2 aCoordinate;
            varying vec2 vCoordinate;
            void main() {
                gl_Position = aPosition;
                vCoordinate = aCoordinate;
            }
        """

        // Premultiplied: the picture is opaque, so its colour times alpha is all the blend needs.
        const val FRAGMENT_SHADER = """
            precision mediump float;
            varying vec2 vCoordinate;
            uniform sampler2D uTexture;
            uniform float uAlpha;
            void main() { gl_FragColor = vec4(texture2D(uTexture, vCoordinate).rgb, 1.0) * uAlpha; }
        """
    }
}
