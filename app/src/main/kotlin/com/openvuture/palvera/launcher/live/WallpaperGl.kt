package com.openvuture.palvera.launcher.live

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.SurfaceTexture
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLExt
import android.opengl.EGLSurface
import android.opengl.GLES11Ext
import android.opengl.GLES20
import android.opengl.GLUtils
import android.opengl.Matrix
import android.util.Log
import android.view.Surface
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** The change shaders' sources from the APK; a missing one leaves its changes a plain cut. */
internal class ChangeShaderSources(val outline: String?, val change: String?, val ascii: String?)

/** GL producer for stills and video, one thread only; a canvas would lock out the video decoder. */
internal class WallpaperGl(surface: Surface, sources: ChangeShaderSources) {

    private val display: EGLDisplay = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
    private val context: EGLContext
    private val window: EGLSurface
    private val stillProgram: Int
    private val videoProgram: Int
    private val outline: OutlineProgram?
    private val change: ChangeProgram?
    private val ascii: AsciiProgram?

    val tilt: TiltLayer
    private val textures = IntArray(TEXTURES)

    /** Renders a paused video's frame into a still texture, for an outline that starts from a video. */
    private val freezeBuffer = IntArray(1)
    private val videoTexture get() = textures[VIDEO]

    /** The still on screen; the other one, `1 - front`, takes the next picture of a change. */
    private var front = STILL_A

    val canOutline: Boolean get() = outline != null
    val canAnimatePlain: Boolean get() = change != null
    val canAscii: Boolean get() = ascii != null

    /** The longest texture edge this GPU takes; the glyph atlas is sized to stay within it. */
    val maxTextureSize: Int
    val canAnimate: Boolean get() = change != null || outline != null || ascii != null

    init {
        val version = IntArray(2)
        check(EGL14.eglInitialize(display, version, 0, version, 1)) { "eglInitialize failed: ${EGL14.eglGetError()}" }
        // ES 3 for the change shaders; if a window surface is refused, ES 2 is tried once.
        val es3 = createOn(surface, EGLExt.EGL_OPENGL_ES3_BIT_KHR, 3)
        val chosen = es3 ?: checkNotNull(createOn(surface, EGL14.EGL_OPENGL_ES2_BIT, 2)) {
            "no EGL config, context or window surface for the wallpaper: ${EGL14.eglGetError()}"
        }
        context = chosen.context
        window = chosen.window
        val contextVersion = chosen.version
        EGL14.eglMakeCurrent(display, window, window, context)

        stillProgram = GlShaders.link(VERTEX_SHADER, STILL_FRAGMENT)
        videoProgram = GlShaders.link(VERTEX_SHADER, VIDEO_FRAGMENT)
        outline = buildIf(contextVersion, sources.outline, "outline", ::OutlineProgram)
        change = buildIf(contextVersion, sources.change, "change", ::ChangeProgram)
        ascii = buildIf(contextVersion, sources.ascii, "ascii", ::AsciiProgram)
        tilt = TiltLayer()
        maxTextureSize = IntArray(1).also { GLES20.glGetIntegerv(GLES20.GL_MAX_TEXTURE_SIZE, it, 0) }[0]
        GLES20.glGenTextures(TEXTURES, textures, 0)
        for (index in listOf(STILL_A, STILL_A + 1, FIELD, ORDER)) configure(GLES20.GL_TEXTURE_2D, textures[index])
        configure(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, textures[VIDEO])
        // Read texel by texel: a filter would blend glyph indices and neighbouring glyphs.
        for (index in listOf(CELLS, ATLAS)) configure(GLES20.GL_TEXTURE_2D, textures[index], GLES20.GL_NEAREST)
        GLES20.glGenFramebuffers(1, freezeBuffer, 0)
    }

    private fun <T> buildIf(contextVersion: Int, source: String?, name: String, build: (String) -> T): T? {
        if (contextVersion < 3 || source == null) return null
        return try {
            build(source)
        } catch (e: IllegalStateException) {
            Log.w(TAG, "the $name shader does not build on this device", e)
            null
        }
    }

    private class Chosen(val context: EGLContext, val window: EGLSurface, val version: Int)

    /** A context of [version] with a window surface on [surface], or null with nothing left behind. */
    private fun createOn(surface: Surface, renderable: Int, version: Int): Chosen? {
        val config = chooseConfig(renderable) ?: return null
        val created = EGL14.eglCreateContext(display, config, EGL14.EGL_NO_CONTEXT, intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, version, EGL14.EGL_NONE), 0)
        if (created == null || created == EGL14.EGL_NO_CONTEXT) {
            Log.w(TAG, "no ES $version context: ${EGL14.eglGetError()}")
            return null
        }
        val window = EGL14.eglCreateWindowSurface(display, config, surface, intArrayOf(EGL14.EGL_NONE), 0)
        if (window == null || window == EGL14.EGL_NO_SURFACE) {
            Log.w(TAG, "no window surface for ES $version: ${EGL14.eglGetError()}")
            EGL14.eglDestroyContext(display, created)
            return null
        }
        return Chosen(created, window, version)
    }

    /** A texture the video decoder writes into; its frames are drawn with [drawVideo]. */
    fun videoTexture(): SurfaceTexture = SurfaceTexture(videoTexture)

    /** [still] is pre-fitted; drawn again after a resize, since EGL takes a new size only at a swap. */
    fun drawStill(still: Bitmap, width: Int, height: Int) {
        upload(textures[front], still)
        drawFront(width, height)
    }

    private fun drawFront(width: Int, height: Int) {
        repeat(if (hasSize(width, height)) 1 else 2) {
            GLES20.glViewport(0, 0, width, height)
            // A bitmap's first row is its top, so the top edge samples t = 0.
            draw(stillProgram, GLES20.GL_TEXTURE_2D, textures[front], FULL_SCREEN, STILL_COORDINATES, IDENTITY)
            swap()
        }
    }

    /** A frame of the turn, drawn twice into buffers of a shape the surface just left, like [drawFront]. */
    fun drawTilt(frame: TiltFrame, width: Int, height: Int) {
        repeat(if (hasSize(width, height)) 1 else 2) {
            tilt.draw(frame, width, height)
            swap()
        }
    }

    private fun upload(texture: Int, bitmap: Bitmap) {
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texture)
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bitmap, 0)
    }

    /** The next picture goes into the still that is not on screen; the old one stays where it is. */
    fun beginOutline(next: Bitmap, field: Bitmap, order: Bitmap) {
        upload(textures[1 - front], next)
        upload(textures[FIELD], field)
        upload(textures[ORDER], order)
    }

    /** The next picture goes into the still that is not on screen, for a plain change. */
    fun beginChange(next: Bitmap) = upload(textures[1 - front], next)

    /** The next picture goes into the still that is not on screen, with the cells and glyphs of an ASCII change. */
    fun beginAscii(next: Bitmap, cells: Bitmap, atlas: Bitmap) {
        upload(textures[1 - front], next)
        upload(textures[CELLS], cells)
        upload(textures[ATLAS], atlas)
    }

    fun drawAscii(plan: AsciiPlan, progress: Float) {
        GLES20.glViewport(0, 0, plan.width, plan.height)
        checkNotNull(ascii).draw(textures[front], textures[1 - front], textures[CELLS], textures[ATLAS], plan, progress)
        swap()
    }

    fun drawPlainChange(plan: PlainChangePlan, easedProgress: Float) {
        GLES20.glViewport(0, 0, plan.width, plan.height)
        checkNotNull(change).draw(textures[front], textures[1 - front], plan, easedProgress)
        swap()
    }

    fun drawOutline(plan: OutlinePlan, progress: Float) {
        GLES20.glViewport(0, 0, plan.width, plan.height)
        checkNotNull(outline).draw(textures[front], textures[1 - front], textures[FIELD], textures[ORDER], plan, progress)
        swap()
    }

    /** Shows the new picture plainly and shrinks the old textures to 1 px to free graphics memory. */
    fun endChange(width: Int, height: Int) {
        front = 1 - front
        drawFront(width, height)
        for (texture in intArrayOf(textures[1 - front], textures[FIELD], textures[ORDER], textures[CELLS], textures[ATLAS])) shrink(texture)
    }

    private fun shrink(texture: Int) {
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texture)
        GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, 1, 1, 0, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, ONE_PIXEL)
    }

    private fun hasSize(width: Int, height: Int): Boolean {
        val size = IntArray(2)
        EGL14.eglQuerySurface(display, window, EGL14.EGL_WIDTH, size, 0)
        EGL14.eglQuerySurface(display, window, EGL14.EGL_HEIGHT, size, 1)
        return size[0] == width && size[1] == height
    }

    /** The video's latest frame through its crop, on its band where the fit leaves the screen uncovered. */
    fun drawVideo(texture: SurfaceTexture, frame: VideoFrame) {
        texture.updateTexImage()
        GLES20.glViewport(0, 0, frame.width, frame.height)
        renderVideo(texture, frame, topRowFirst = false)
        swap()
    }

    /** The paused video's frame becomes the still on screen, the old picture of the outline that follows. */
    fun freezeVideo(texture: SurfaceTexture, frame: VideoFrame) {
        texture.updateTexImage()
        renderVideoInto(textures[front], texture, frame)
    }

    /** The frame on screen becomes each turn picture it plays in, so a turn starts and ends on it. */
    fun freezeVideoForTurn(texture: SurfaceTexture, portrait: VideoFrame?, landscape: VideoFrame?) {
        texture.updateTexImage()
        portrait?.let { renderVideoInto(tilt.captureTarget(landscape = false, it.width, it.height), texture, it) }
        landscape?.let { renderVideoInto(tilt.captureTarget(landscape = true, it.width, it.height), texture, it) }
    }

    private fun renderVideoInto(still: Int, texture: SurfaceTexture, frame: VideoFrame) {
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, still)
        GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, frame.width, frame.height, 0, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, null)
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, freezeBuffer[0])
        try {
            GLES20.glFramebufferTexture2D(GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0, GLES20.GL_TEXTURE_2D, still, 0)
            val status = GLES20.glCheckFramebufferStatus(GLES20.GL_FRAMEBUFFER)
            check(status == GLES20.GL_FRAMEBUFFER_COMPLETE) { "cannot render the video frame into a texture: status $status" }
            GLES20.glViewport(0, 0, frame.width, frame.height)
            renderVideo(texture, frame, topRowFirst = true)
        } finally {
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
        }
    }

    /** [topRowFirst] for a texture: its first row must be the picture's top, as an uploaded bitmap's is. */
    private fun renderVideo(texture: SurfaceTexture, frame: VideoFrame, topRowFirst: Boolean) {
        val transform = FloatArray(MATRIX_SIZE).also(texture::getTransformMatrix)
        val band = frame.band
        GLES20.glClearColor(Color.red(band) / CHANNEL, Color.green(band) / CHANNEL, Color.blue(band) / CHANNEL, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)

        val destination = frame.crop.destination
        fun x(pixel: Int) = pixel * 2f / frame.width - 1f
        fun y(pixel: Int) = if (topRowFirst) pixel * 2f / frame.height - 1f else 1f - pixel * 2f / frame.height
        val positions = floatArrayOf(
            x(destination.left), y(destination.bottom), x(destination.right), y(destination.bottom),
            x(destination.left), y(destination.top), x(destination.right), y(destination.top),
        )
        // The texture transform expects the frame's bottom at t = 0.
        val source = frame.crop.source
        val left = source.left.toFloat() / frame.videoWidth
        val right = source.right.toFloat() / frame.videoWidth
        val top = 1f - source.top.toFloat() / frame.videoHeight
        val bottom = 1f - source.bottom.toFloat() / frame.videoHeight
        draw(videoProgram, GLES11Ext.GL_TEXTURE_EXTERNAL_OES, videoTexture, positions, floatArrayOf(left, bottom, right, bottom, left, top, right, top), transform)
    }

    fun release() {
        outline?.release()
        change?.release()
        ascii?.release()
        tilt.release()
        GLES20.glDeleteTextures(TEXTURES, textures, 0)
        GLES20.glDeleteFramebuffers(1, freezeBuffer, 0)
        GLES20.glDeleteProgram(stillProgram)
        GLES20.glDeleteProgram(videoProgram)
        EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
        EGL14.eglDestroySurface(display, window)
        EGL14.eglDestroyContext(display, context)
        EGL14.eglTerminate(display)
    }

    private fun draw(program: Int, target: Int, texture: Int, positions: FloatArray, coordinates: FloatArray, transform: FloatArray) {
        GLES20.glUseProgram(program)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(target, texture)
        val position = GLES20.glGetAttribLocation(program, "aPosition")
        val coordinate = GLES20.glGetAttribLocation(program, "aCoordinate")
        GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(program, "uTransform"), 1, false, transform, 0)
        GLES20.glEnableVertexAttribArray(position)
        GLES20.glVertexAttribPointer(position, 2, GLES20.GL_FLOAT, false, 0, GlShaders.buffer(positions))
        GLES20.glEnableVertexAttribArray(coordinate)
        GLES20.glVertexAttribPointer(coordinate, 2, GLES20.GL_FLOAT, false, 0, GlShaders.buffer(coordinates))
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        GLES20.glDisableVertexAttribArray(position)
        GLES20.glDisableVertexAttribArray(coordinate)
    }

    private fun swap() {
        EGL14.eglSwapBuffers(display, window)
    }

    private fun chooseConfig(renderable: Int): EGLConfig? {
        val attributes = intArrayOf(
            EGL14.EGL_RED_SIZE, 8, EGL14.EGL_GREEN_SIZE, 8, EGL14.EGL_BLUE_SIZE, 8, EGL14.EGL_ALPHA_SIZE, 8,
            EGL14.EGL_RENDERABLE_TYPE, renderable, EGL14.EGL_SURFACE_TYPE, EGL14.EGL_WINDOW_BIT, EGL14.EGL_NONE,
        )
        val configs = arrayOfNulls<EGLConfig>(1)
        val count = IntArray(1)
        return if (EGL14.eglChooseConfig(display, attributes, 0, configs, 0, 1, count, 0) && count[0] > 0) configs[0] else null
    }

    private fun configure(target: Int, texture: Int, filter: Int = GLES20.GL_LINEAR) {
        GLES20.glBindTexture(target, texture)
        GLES20.glTexParameteri(target, GLES20.GL_TEXTURE_MIN_FILTER, filter)
        GLES20.glTexParameteri(target, GLES20.GL_TEXTURE_MAG_FILTER, filter)
        GLES20.glTexParameteri(target, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(target, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
    }

    private companion object {
        const val TAG = "WallpaperGl"
        const val TEXTURES = 7
        const val STILL_A = 0
        const val VIDEO = 2
        const val FIELD = 3
        const val ORDER = 4
        const val CELLS = 5
        const val ATLAS = 6
        const val MATRIX_SIZE = 16
        const val CHANNEL = 255f
        val FULL_SCREEN = floatArrayOf(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f)
        val STILL_COORDINATES = floatArrayOf(0f, 1f, 1f, 1f, 0f, 0f, 1f, 0f)
        val IDENTITY = FloatArray(MATRIX_SIZE).also { Matrix.setIdentityM(it, 0) }
        /** One transparent RGBA pixel, what a texture no longer needed is shrunk to. */
        val ONE_PIXEL: ByteBuffer = ByteBuffer.allocateDirect(4).order(ByteOrder.nativeOrder())

        const val VERTEX_SHADER = """
            attribute vec4 aPosition;
            attribute vec4 aCoordinate;
            uniform mat4 uTransform;
            varying vec2 vCoordinate;
            void main() {
                gl_Position = aPosition;
                vCoordinate = (uTransform * aCoordinate).xy;
            }
        """
        const val STILL_FRAGMENT = """
            precision mediump float;
            varying vec2 vCoordinate;
            uniform sampler2D uTexture;
            void main() { gl_FragColor = texture2D(uTexture, vCoordinate); }
        """
        const val VIDEO_FRAGMENT = """
            #extension GL_OES_EGL_image_external : require
            precision mediump float;
            varying vec2 vCoordinate;
            uniform samplerExternalOES uTexture;
            void main() { gl_FragColor = texture2D(uTexture, vCoordinate); }
        """
    }
}
