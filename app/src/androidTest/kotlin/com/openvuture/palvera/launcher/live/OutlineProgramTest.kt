package com.openvuture.palvera.launcher.live

import android.graphics.Bitmap
import android.graphics.Color
import android.opengl.EGL14
import android.opengl.EGLExt
import android.opengl.GLES20
import android.opengl.GLUtils
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.openvuture.palvera.launcher.outline.TransitionMaps
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.nio.ByteBuffer
import kotlin.math.hypot

/** Compiles the outline shader on a real GLES 3 driver and checks both ends of a transition. */
@RunWith(AndroidJUnit4::class)
class OutlineProgramTest {

    private val size = 64
    private val display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
    private lateinit var surface: android.opengl.EGLSurface
    private lateinit var context: android.opengl.EGLContext

    @Before
    fun egl() {
        val version = IntArray(2)
        EGL14.eglInitialize(display, version, 0, version, 1)
        val configs = arrayOfNulls<android.opengl.EGLConfig>(1)
        val count = IntArray(1)
        EGL14.eglChooseConfig(
            display,
            intArrayOf(EGL14.EGL_RENDERABLE_TYPE, EGLExt.EGL_OPENGL_ES3_BIT_KHR, EGL14.EGL_SURFACE_TYPE, EGL14.EGL_PBUFFER_BIT,
                EGL14.EGL_RED_SIZE, 8, EGL14.EGL_GREEN_SIZE, 8, EGL14.EGL_BLUE_SIZE, 8, EGL14.EGL_ALPHA_SIZE, 8, EGL14.EGL_NONE),
            0, configs, 0, 1, count, 0,
        )
        context = EGL14.eglCreateContext(display, configs[0], EGL14.EGL_NO_CONTEXT, intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 3, EGL14.EGL_NONE), 0)
        surface = EGL14.eglCreatePbufferSurface(display, configs[0], intArrayOf(EGL14.EGL_WIDTH, size, EGL14.EGL_HEIGHT, size, EGL14.EGL_NONE), 0)
        EGL14.eglMakeCurrent(display, surface, surface, context)
    }

    @After
    fun release() {
        EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
        EGL14.eglDestroySurface(display, surface)
        EGL14.eglDestroyContext(display, context)
    }

    @Test
    fun every_style_starts_on_the_old_picture_and_ends_on_the_new_one() {
        val source = InstrumentationRegistry.getInstrumentation().targetContext.assets
            .open(OutlineProgram.FRAGMENT_ASSET).bufferedReader().use { it.readText() }
        val program = OutlineProgram(source)
        val disc = FloatArray(size * size) { i -> if (hypot((i % size - 32).toFloat(), (i / size - 32).toFloat()) < 18f) 1f else 0f }
        val maps = TransitionMaps.build(disc, size, size, seed = 1L)!!
        val textures = IntArray(4).also { GLES20.glGenTextures(4, it, 0) }
        upload(textures[0], Bitmap.createBitmap(IntArray(size * size) { Color.BLACK }, size, size, Bitmap.Config.ARGB_8888))
        upload(textures[1], Bitmap.createBitmap(IntArray(size * size) { Color.RED }, size, size, Bitmap.Config.ARGB_8888))
        upload(textures[2], Bitmap.createBitmap(maps.field, size, size, Bitmap.Config.ARGB_8888))
        upload(textures[3], Bitmap.createBitmap(maps.order, size, size, Bitmap.Config.ARGB_8888))
        GLES20.glViewport(0, 0, size, size)
        // Styles 0-3 with a background reveal, 4-7 the mechanics that bring their own.
        for (style in 0..7) {
            val plan = OutlinePlan(size, size, 2f, floatArrayOf(1f, 1f, 1f), maps.centerX, maps.centerY, style = style, reveal = style % 5, width = size, height = size)
            program.draw(textures[0], textures[1], textures[2], textures[3], plan, progress = 0f)
            assertTrue("style $style starts on the old picture", centre()[0] < 30)
            program.draw(textures[0], textures[1], textures[2], textures[3], plan, progress = 0.5f)
            program.draw(textures[0], textures[1], textures[2], textures[3], plan, progress = 1f)
            assertTrue("style $style ends on the new picture", centre()[0] > 220)
            assertTrue("style $style draws without a GL error", GLES20.glGetError() == GLES20.GL_NO_ERROR)
        }
    }

    private fun centre(): IntArray {
        val pixel = ByteBuffer.allocateDirect(4)
        GLES20.glReadPixels(32, 32, 1, 1, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, pixel)
        return IntArray(4) { pixel.get(it).toInt() and 0xFF }
    }

    private fun upload(texture: Int, bitmap: Bitmap) {
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texture)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bitmap, 0)
        bitmap.recycle()
    }
}
