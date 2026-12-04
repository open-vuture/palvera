package com.openvuture.palvera.launcher.live

import android.os.SystemClock
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** In-process channel between the wallpaper's level turn and the home screen. */
object TurnAngle {
    /** Home-side turn trace: `adb shell setprop log.tag.PalveraTurnTrace DEBUG`. */
    fun trace(message: () -> String) {
        if (android.util.Log.isLoggable(TRACE_TAG, android.util.Log.DEBUG)) android.util.Log.d(TRACE_TAG, message())
    }

    private const val TRACE_TAG = "PalveraTurnTrace"

    private val _available = MutableStateFlow(false)

    /** True when a turn will be drawn level; only then does the home screen drop the system animation. */
    val available: StateFlow<Boolean> = _available.asStateFlow()

    internal fun publishAvailable(available: Boolean) {
        _available.value = available
    }

    private val _holdOrientation = MutableStateFlow(false)

    /** Holds the display while the picture turns: Android's switch stalls 100 ms+ and freezes it mid-turn. */
    val holdOrientation: StateFlow<Boolean> = _holdOrientation.asStateFlow()

    internal fun publishHold(hold: Boolean) {
        _holdOrientation.value = hold
    }

    private val _openSheets = MutableStateFlow(emptySet<String>())

    /** Overlays open over home; while any is, the whole screen turns with the phone, no level turn. */
    val openSheets: StateFlow<Set<String>> = _openSheets.asStateFlow()

    fun setSheetOpen(name: String, open: Boolean) {
        _openSheets.update { if (open) it + name else it - name }
    }

    private val _sheetLeavingFrom = MutableStateFlow<Float?>(null)

    /** Display angle when an overlay began fading with the lean (0 upright, 90 or -90 sideways). */
    val sheetLeavingFrom: StateFlow<Float?> = _sheetLeavingFrom.asStateFlow()

    private val _sheetLeavingTowards = MutableStateFlow<Float?>(null)

    /** Where the leaning hand heads (0, 90 or -90); home switches there once content is gone. */
    val sheetLeavingTowards: StateFlow<Float?> = _sheetLeavingTowards.asStateFlow()

    internal fun publishSheetLeaving(from: Float?, towards: Float?) {
        // Cleared first, so a "hidden" left from the last fade never lets the display go early.
        if (from != null) _overlayHidden.value = false
        _sheetLeavingTowards.value = towards
        _sheetLeavingFrom.value = from
    }

    private val _keptUpright = MutableStateFlow<Float?>(null)

    /** Side the launcher switched to under an overlay, kept so Android's late listener cannot undo it. */
    val keptUpright: StateFlow<Float?> = _keptUpright.asStateFlow()

    internal fun keepUpright(upright: Float?) {
        _keptUpright.value = upright
    }

    /** The home screen went to the background: whatever comes back, Android decides again. */
    fun forgetKeptUpright() {
        _keptUpright.value = null
    }

    private val _androidDecides = MutableStateFlow(false)

    /** Android decides the switch when the phone is upside down or the launcher's switch never came. */
    val androidDecides: StateFlow<Boolean> = _androidDecides.asStateFlow()

    internal fun publishAndroidDecides(decides: Boolean) {
        _androidDecides.value = decides
    }

    private val _sheetFade = MutableStateFlow(0f)

    /** How far the hand has faded the leaving overlay aside, 0 to 1 ([TiltAngle.sheetFade]). */
    val sheetFade: StateFlow<Float> = _sheetFade.asStateFlow()

    internal fun publishSheetFade(fade: Float) {
        if (fade >= 1f && _sheetFade.value < 1f) trace { "engine: fade reached 1" }
        _sheetFade.value = fade
    }

    private val _sheetTurnSpeed = MutableStateFlow(0f)

    /** Hand's top speed through the overlay turn in deg/s; the turned layout comes in faster after it. */
    val sheetTurnSpeed: StateFlow<Float> = _sheetTurnSpeed.asStateFlow()

    internal fun publishSheetTurnSpeed(degreesPerSecond: Float) {
        _sheetTurnSpeed.value = degreesPerSecond
    }

    private val _overlayHidden = MutableStateFlow(false)

    /** Overlay content fully faded; the switch waits for it so it cuts between two empty veils. */
    val overlayHidden: StateFlow<Boolean> = _overlayHidden.asStateFlow()

    fun setOverlayHidden(hidden: Boolean) {
        _overlayHidden.value = hidden
    }

    private val _overlayMix = MutableStateFlow<Float?>(null)

    /** Overlay turn progress 0..1 (fade out, then in); the backdrop crosses over mid-gap. Null when idle. */
    val overlayMix: StateFlow<Float?> = _overlayMix.asStateFlow()

    fun setOverlayMix(mix: Float?) {
        _overlayMix.value = mix
    }

    data class HomeFrame(val landscape: Boolean, val atMs: Long)

    private val _homeFrame = MutableStateFlow<HomeFrame?>(null)

    /** Home's first committed frame after a switch; until then the wallpaper draws only the switch frame. */
    val homeFrame: StateFlow<HomeFrame?> = _homeFrame.asStateFlow()

    fun publishHomeFrame(landscape: Boolean?) {
        _homeFrame.value = landscape?.let { HomeFrame(it, SystemClock.uptimeMillis()) }
    }

    /** A [landscape] surface may draw after the home frame plus [SWITCH_APPLY_MS], or after [HOME_WAIT_MS]. */
    fun mayDrawAfterSwitch(landscape: Boolean, shapeChangedMs: Long): Boolean {
        val now = SystemClock.uptimeMillis()
        if (now - shapeChangedMs > HOME_WAIT_MS) return true
        val frame = _homeFrame.value ?: return false
        return frame.landscape == landscape && now - frame.atMs >= SWITCH_APPLY_MS
    }

    suspend fun awaitDrawAfterSwitch(landscape: Boolean, shapeChangedMs: Long) {
        while (!mayDrawAfterSwitch(landscape, shapeChangedMs)) delay(FRAME_MS)
    }

    /** The home's commit to the system applying the switch took 25 ms on the Pixel; two frames' margin. */
    private const val SWITCH_APPLY_MS = 40L
    private const val HOME_WAIT_MS = 300L
    private const val FRAME_MS = 8L
}
