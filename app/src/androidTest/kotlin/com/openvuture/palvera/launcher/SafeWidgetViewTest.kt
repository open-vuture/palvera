package com.openvuture.palvera.launcher

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.View.MeasureSpec
import android.widget.TextView
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SafeWidgetViewTest {

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context: Context = instrumentation.targetContext

    @Test
    fun a_widget_that_throws_while_drawing_does_not_crash() {
        instrumentation.runOnMainSync {
            val view = SafeWidgetView(context)
            view.addView(Throwing(context, onDrawFails = true))
            renderOnce(view)
        }
    }

    @Test
    fun a_widget_that_throws_while_measuring_becomes_a_notice() = assertBecomesNotice(Throwing(context, onMeasureFails = true))

    private fun assertBecomesNotice(child: View) {
        lateinit var view: SafeWidgetView
        instrumentation.runOnMainSync {
            view = SafeWidgetView(context)
            view.addView(child)
            renderOnce(view)
        }
        // The notice replaces the children on the next main-thread turn.
        instrumentation.waitForIdleSync()
        instrumentation.runOnMainSync {
            renderOnce(view)
            assertEquals(1, view.childCount)
            assertTrue(view.getChildAt(0) is TextView)
        }
    }

    private fun renderOnce(view: View) {
        val spec = MeasureSpec.makeMeasureSpec(SIZE, MeasureSpec.EXACTLY)
        view.measure(spec, spec)
        view.layout(0, 0, SIZE, SIZE)
        view.draw(Canvas(Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)))
    }

    /** Stands in for a provider layout that breaks inside Palvera's process. */
    private class Throwing(context: Context, val onDrawFails: Boolean = false, val onMeasureFails: Boolean = false) : View(context) {
        override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
            if (onMeasureFails) throw IllegalStateException("provider layout cannot be measured")
            super.onMeasure(widthMeasureSpec, heightMeasureSpec)
        }

        override fun onDraw(canvas: Canvas) {
            if (onDrawFails) throw RuntimeException("Canvas: trying to draw too large bitmap")
        }
    }

    private companion object {
        const val SIZE = 200
    }
}
