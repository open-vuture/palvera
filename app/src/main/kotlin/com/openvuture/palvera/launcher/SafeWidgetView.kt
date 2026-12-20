package com.openvuture.palvera.launcher

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.Gravity
import android.widget.RemoteViews
import android.widget.TextView
import com.openvuture.palvera.R

/** Hands out [SafeWidgetView]s, so another app's broken widget never takes the home screen down. */
internal class SafeWidgetHost(context: Context, hostId: Int) : AppWidgetHost(context, hostId) {
    override fun onCreateView(context: Context, appWidgetId: Int, appWidget: AppWidgetProviderInfo?): AppWidgetHostView =
        SafeWidgetView(context)
}

/** A provider's views throwing while they update, measure, lay out or draw: a notice instead of a crash loop. */
internal class SafeWidgetView(context: Context) : AppWidgetHostView(context) {

    /** The provider's views threw; until the notice replaces them they are neither measured nor drawn. */
    var broken = false
        private set
    private var noticeShown = false

    private val waitingForNotice get() = broken && !noticeShown

    override fun updateAppWidget(remoteViews: RemoteViews?) {
        if (broken) return
        guard("update") { super.updateAppWidget(remoteViews) }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        if (!waitingForNotice && guard("measure") { super.onMeasure(widthMeasureSpec, heightMeasureSpec) }) return
        setMeasuredDimension(getDefaultSize(0, widthMeasureSpec), getDefaultSize(0, heightMeasureSpec))
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        if (waitingForNotice) return
        guard("layout") { super.onLayout(changed, left, top, right, bottom) }
    }

    override fun dispatchDraw(canvas: Canvas) {
        if (waitingForNotice) return
        guard("draw") { super.dispatchDraw(canvas) }
    }

    /** True when [block] ran; false when it threw and the widget is being replaced by a notice. */
    private inline fun guard(stage: String, block: () -> Unit): Boolean = try {
        block()
        true
    } catch (e: RuntimeException) {
        failed(stage, e)
    } catch (e: StackOverflowError) {
        failed(stage, e)
    } catch (e: OutOfMemoryError) {
        // A provider's oversized bitmap: dropping its views frees it, so the launcher can go on.
        failed(stage, e)
    }

    private fun failed(stage: String, error: Throwable): Boolean {
        Log.w(TAG, "widget $appWidgetId (${appWidgetInfo?.provider}) failed to $stage; showing a notice instead", error)
        showNotice()
        return false
    }

    private fun showNotice() {
        if (broken) return
        broken = true
        // Posted: a view tree cannot be swapped out from inside its own measure or draw pass.
        Handler(Looper.getMainLooper()).post {
            removeAllViews()
            addView(
                TextView(context).apply {
                    setText(R.string.widget_cannot_show)
                    gravity = Gravity.CENTER
                    setTextColor(Color.WHITE)
                    setShadowLayer(NOTICE_SHADOW_RADIUS, 0f, 0f, Color.BLACK)
                },
                LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT),
            )
            noticeShown = true
            requestLayout()
        }
    }

    private companion object {
        const val TAG = "SafeWidgetView"
        const val NOTICE_SHADOW_RADIUS = 6f
    }
}
