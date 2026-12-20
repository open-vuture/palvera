package com.openvuture.palvera.launcher.island

import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Whether the home screen is in front: the island stands only there, over apps it keeps to the camera. */
object HomePresence {

    // Per instance: a recreated home starts the new activity before the old one stops.
    private val started = mutableSetOf<Any>()
    private val resumed = mutableSetOf<Any>()
    private val blurred = mutableSetOf<Any>()
    private var statusBarShown = false

    private val inFront = MutableStateFlow(false)
    private val covered = MutableStateFlow(false)

    /** Set by the home activity itself, so the island service needs to read no windows to know it. */
    val atHome: StateFlow<Boolean> = inFront.asStateFlow()

    /** The status bar, the notification shade or quick settings is over home: the island keeps to the camera. */
    val systemUiOver: StateFlow<Boolean> = covered.asStateFlow()

    fun onHomeShown(home: Any) {
        started += home
        inFront.value = true
        update()
        log("home shown")
    }

    fun onHomeHidden(home: Any) {
        started -= home
        resumed -= home
        blurred -= home
        inFront.value = started.isNotEmpty()
        update()
        log(if (inFront.value) "old home stopped, new one in front" else "home hidden")
    }

    fun onHomeResumed(home: Any) {
        resumed += home
    }

    /** Leaving home also takes the focus first; only a home that stays resumed is covered. */
    fun onHomePaused(home: Any) {
        resumed -= home
        blurred -= home
        update()
    }

    /** The shade and quick settings take the window focus from home; Android says nothing else about them. */
    fun onHomeFocus(home: Any, hasFocus: Boolean) {
        if (hasFocus || home !in resumed) blurred -= home else blurred += home
        update()
    }

    fun onStatusBarShown(shown: Boolean) {
        statusBarShown = shown
        update()
    }

    private fun update() {
        val over = blurred.isNotEmpty() || (started.isNotEmpty() && statusBarShown)
        if (over != covered.value) log(if (over) "system ui over home" else "system ui gone")
        covered.value = over
    }

    /** Swapped in unit tests, where android.util.Log is a stub that throws. */
    internal var log: (String) -> Unit = { Log.i(TAG, it) }

    private const val TAG = "PalveraHome"
}
