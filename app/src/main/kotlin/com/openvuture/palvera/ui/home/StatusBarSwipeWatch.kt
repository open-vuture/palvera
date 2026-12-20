package com.openvuture.palvera.ui.home

import android.os.Handler
import android.os.Looper
import android.view.MotionEvent

/** Android tells no app when a swipe brings its hidden status bar back, so home watches for that swipe itself. */
class StatusBarSwipeWatch(
    private val slopPx: Float,
    private val onShownChanged: (Boolean) -> Unit,
) {

    private val handler = Handler(Looper.getMainLooper())
    private val hide = Runnable { setRevealed(false) }

    private var barHidden = true
    private var revealed = false
    private var startY = Float.NaN

    fun onBarHidden(hidden: Boolean) {
        barHidden = hidden
        if (!hidden) handler.removeCallbacks(hide)
        revealed = false
        onShownChanged(!hidden)
    }

    /** [edgePx] is how far down a swipe may start and still pull the bar; asked only on a touch down. */
    fun onTouch(event: MotionEvent, edgePx: () -> Float) {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> startY = if (barHidden && event.y <= edgePx()) event.y else Float.NaN
            MotionEvent.ACTION_MOVE -> if (!startY.isNaN() && event.y - startY > slopPx) {
                startY = Float.NaN
                setRevealed(true)
                // SystemUI hides the swiped-in bar by itself after this long and tells nobody.
                handler.removeCallbacks(hide)
                handler.postDelayed(hide, BAR_SHOWN_MS)
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> startY = Float.NaN
        }
    }

    fun release() {
        handler.removeCallbacks(hide)
        setRevealed(false)
    }

    private fun setRevealed(shown: Boolean) {
        if (revealed == shown) return
        revealed = shown
        onShownChanged(!barHidden || shown)
    }

    private companion object {
        const val BAR_SHOWN_MS = 2_250L
    }
}
