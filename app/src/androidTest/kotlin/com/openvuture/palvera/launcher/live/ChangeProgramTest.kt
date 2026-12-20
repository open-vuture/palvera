package com.openvuture.palvera.launcher.live

import android.graphics.Bitmap
import android.graphics.Color
import android.opengl.EGL14
import android.opengl.EGLExt
import android.opengl.GLES20
import android.opengl.GLUtils
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.openvuture.palvera.data.TransitionEffect
import com.openvuture.palvera.data.TransitionKind
import com.openvuture.palvera.data.TransitionSpeed
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.nio.ByteBuffer
import kotlin.random.Random

/** Compiles the plain change shader on a real GLES 3 driver and checks both ends of every effect. */
@RunWith(AndroidJUnit4::class)
class ChangeProgramTest {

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
    fun every_effect_starts_on_the_old_picture_and_ends_on_the_new_one() {
        val source = InstrumentationRegistry.getInstrumentation().targetContext.assets
            .open(ChangeProgram.FRAGMENT_ASSET).bufferedReader().use { it.readText() }
        val program = ChangeProgram(source)
        val textures = IntArray(2).also { GLES20.glGenTextures(2, it, 0) }
        upload(textures[0], Color.BLACK)
        upload(textures[1], Color.RED)
        GLES20.glViewport(0, 0, size, size)

        for (effect in TransitionEffect.of(TransitionKind.Normal) - TransitionEffect.Cut) {
            val plan = plainChangePlan(effect, TransitionSpeed.Normal, size, size, floatArrayOf(1f, 1f, 1f), Random(2))
            // A tube changing channel starts on its first beat: the new picture.
            if (effect != TransitionEffect.Flicker) {
                program.draw(textures[0], textures[1], plan, plan.easing.apply(0f))
                assertTrue("$effect starts on the old picture", red(1, 1) < 30 && red(size / 2, size / 2) < 30)
            }
            program.draw(textures[0], textures[1], plan, plan.easing.apply(1f))
            assertTrue("$effect ends on the new picture", red(1, 1) > 220 && red(size / 2, size / 2) > 220)
            program.draw(textures[0], textures[1], plan, plan.easing.apply(0.5f))
            assertEquals("$effect draws without a GL error", GLES20.GL_NO_ERROR, GLES20.glGetError())
        }
    }

    private fun red(x: Int, y: Int): Int {
        val pixel = ByteBuffer.allocateDirect(4)
        GLES20.glReadPixels(x, y, 1, 1, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, pixel)
        return pixel.get(0).toInt() and 0xFF
    }

    private fun upload(texture: Int, colour: Int) {
        val bitmap = Bitmap.createBitmap(IntArray(size * size) { colour }, size, size, Bitmap.Config.ARGB_8888)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texture)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bitmap, 0)
        bitmap.recycle()
    }
}
