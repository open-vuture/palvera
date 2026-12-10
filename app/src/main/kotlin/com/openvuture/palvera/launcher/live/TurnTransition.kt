package com.openvuture.palvera.launcher.live

import android.app.KeyguardManager
import android.content.Context
import android.database.ContentObserver
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import android.view.Choreographer
import com.openvuture.palvera.data.TurnSensitivity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs

/** Keeps the wallpaper level through a turn; runs only on [handler]'s GL thread. */
internal class TurnTransition(context: Context, private val handler: Handler, private val host: Host) {

    interface Host {
        fun canvas(): WallpaperGl?

        /** Whether a turn may draw now: the home screen shows its picture, not a preview or an outline. */
        fun mayTurn(): Boolean

        /** Before the first turned frame: anything else drawing on the surface stops here. */
        fun turnBegins()

        /** The surface is back to its plain picture. */
        fun turnEnded()

        fun surfaceSize(): Pair<Int, Int>?

        /** The display's `Surface.ROTATION_*`, or null when it cannot be read. */
        fun displayRotation(): Int?

        /** Read from the display alone: the surface's size lags its rotation mid-switch. */
        fun isNaturallyPortrait(): Boolean?

        /** The system's wallpaper preview: it never turns, and never speaks for the home screen's engine. */
        fun isPreview(): Boolean
    }

    private val resolver = context.contentResolver
    private val keyguard = context.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
    private val sensors = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val gravity: Sensor? = sensors.getDefaultSensor(Sensor.TYPE_GRAVITY)
        ?: sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    /** How far the phone leans from rest before the picture moves; set from the settings. */
    var engageDegrees = TurnSensitivity.Normal.engageDegrees

    /** Both pictures are on the GPU, and the home screen shows them. */
    private var ready = false
    private var visible = false
    private var listeningDelay: Int? = null
    private var framePending = false
    private var lastFrameNanos = 0L

    /** Kept through a turn: mid-switch, size and rotation disagree and would read as not portrait. */
    private var naturallyPortrait = false

    /** Where the picture rests (0 or a quarter either way), null until the first reading. */
    private var rest: Float? = null
    private var engaged = false

    /** Whether [TurnAngle.sheetLeavingFrom] was last told a side. */
    private var sheetLeaving = false

    /** Where the display stood when the overlay began to leave. */
    private var sheetLeanFrom: Float? = null

    /** Where the lean that began at [sheetLeanFrom] heads: the side the hand leans to, or upright. */
    private var sheetLeanTowards: Float? = null

    /** Where the hand last stood still under a leaving overlay, and since when. */
    private var stillRoll = 0f
    private var stillSinceMs = 0L

    /** Android did not switch under a faded overlay: it stays shown until the hand returns. */
    private var sheetLeanDeclined = false

    /** Since when the picture has rested at a side the display has not switched to; 0 when not. */
    private var awaitingSwitchSinceMs = 0L

    /** A side Android would not switch to: no turn engages towards it until the hand comes back. */
    private var declinedSide: Float? = null

    /** The engaged turn has gone far enough to finish into the side once the hand slows. */
    private var committed = false

    /** The rest an engaged turn is headed for, fixed when it engages. */
    private var towards = 0f

    /** Keeps the spring and its speed; a separate glide from standstill stuttered. */
    private var finishing = false

    private val _turning = MutableStateFlow(false)

    /** Whether a turned frame is up; the engine waits for its end before drawing a plain still. */
    val turningNow: StateFlow<Boolean> = _turning.asStateFlow()

    /** The latest roll: which way the hand leans, when the display has not said yet. */
    private var lastRoll = 0f

    /** The display's upright angle at the last frame: a switch while not engaged turns the picture to it. */
    private var lastUpright: Float? = null

    /** Where the pictures should be turned, and where they are drawn now. */
    private var target = 0f
    private var shown = 0f

    /** How fast [shown] moves while it follows the hand, in degrees per second. */
    private var velocity = 0f
    private var turning = false

    /** A turned frame is on the surface: whatever stops the turn has to put the rest frame back. */
    private var tiltOnSurface = false

    private var timing: FrameTiming? = null
    private var lastDrawNanos = 0L

    /** When the hand last moved the picture on after Android's switch; 0 before the switch. */
    private var lastHandProgressMs = 0L

    /** The hand's roll two readings back and its sensor time, for [handSpeed]. */
    private var olderRoll = 0f
    private var olderRollNanos = 0L
    private var previousRoll = 0f
    private var previousRollNanos = 0L

    /** How fast the hand rolls, in degrees per second, over its last two readings; and its peak in this turn. */
    private var handSpeed = 0f
    private var handPeakSpeed = 0f

    /** Ease-out into the rest after Android's switch; null while the spring drives. */
    private var glideFrom: TiltAngle.Motion? = null
    private var glideSeconds = 0f
    private var glideElapsedMs = 0.0

    private var tracing = false

    /** Sensor timestamp of the previous reading, for the trace. */
    private var lastReadingNanos = 0L

    /** Registers and unregisters the sensor, which blocks; see [listen]. */
    private val sensorControlThread = HandlerThread("PalveraTurnSensor").apply { start() }
    private val sensorControl = Handler(sensorControlThread.looper)

    private val listener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            if (tracing && (turning || engaged || TurnAngle.openSheets.value.isNotEmpty())) trace("reading +${ms(event.timestamp - lastReadingNanos)} roll ${"%.1f".format(java.util.Locale.ROOT, TiltAngle.roll(event.values[0], event.values[1]) ?: Float.NaN)}")
            lastReadingNanos = event.timestamp
            val roll = TiltAngle.roll(event.values[0], event.values[1])
            if (roll != null) onRoll(roll, event.timestamp) else onFlat()
        }

        override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) = Unit
    }

    /** Auto-rotate switched in Quick Settings takes effect at once, not at the next return home. */
    private val autoRotateObserver = object : ContentObserver(handler) {
        override fun onChange(selfChange: Boolean) = update()
    }

    private val frameCallback = Choreographer.FrameCallback { frameNanos -> onFrame(frameNanos) }

    init {
        resolver.registerContentObserver(Settings.System.getUriFor(Settings.System.ACCELEROMETER_ROTATION), false, autoRotateObserver)
    }

    /** Whether a turn has its pictures, and whether the wallpaper is seen; the sensor runs only with both. */
    fun setState(ready: Boolean, visible: Boolean) {
        this.ready = ready
        this.visible = visible
        update()
    }

    fun onSurfaceChanged() {
        val landscape = host.surfaceSize()?.let { (width, height) -> width > height }
        if (landscape != null && landscape != surfaceLandscape) {
            surfaceLandscape = landscape
            shapeChangedMs = SystemClock.uptimeMillis()
        }
        if (!turning && host.isNaturallyPortrait()?.let { it != naturallyPortrait } == true) update()
        if (listeningDelay != null) requestFrame()
    }

    /** The surface's shape and when it last changed: frames wait for the switch to be applied. */
    private var surfaceLandscape: Boolean? = null
    private var shapeChangedMs = 0L

    /** Suspends until a still may go up on a reshaped surface. */
    suspend fun awaitSwitchApplied() {
        surfaceLandscape?.let { TurnAngle.awaitDrawAfterSwitch(it, shapeChangedMs) }
    }

    /** Whether frames beyond the switch's own may go up yet ([TurnAngle.mayDrawAfterSwitch]). */
    private fun switchApplied(): Boolean = surfaceLandscape?.let { TurnAngle.mayDrawAfterSwitch(it, shapeChangedMs) } ?: true

    /** The engine drew a plain still; mid-turn, the turn's own frame goes back up on the next vsync. */
    fun redrawIfTurning() {
        if (turning) requestFrame()
    }

    fun release() {
        setState(ready = false, visible = false)
        resolver.unregisterContentObserver(autoRotateObserver)
        sensorControlThread.quitSafely()
    }

    private fun onRoll(roll: Float, nanos: Long) {
        // A reading already queued when the sensor was let go.
        if (listeningDelay == null) return
        lastRoll = roll
        measureHand(roll, nanos)
        val resting = rest ?: startAt(roll)
        val displayUpright = host.surfaceSize()?.let { (width, height) -> DisplayUpright.of(width, height, host.displayRotation(), roll) }
        val sheetOpen = TurnAngle.openSheets.value.isNotEmpty()
        // Fast readings before engaging; at 60 ms a quick turn was half over too early.
        if (!turning) {
            when {
                sheetOpen -> listen(SensorManager.SENSOR_DELAY_GAME)
                TiltAngle.nearsEngage(roll, resting, engageDegrees) -> listen(SensorManager.SENSOR_DELAY_GAME)
                TiltAngle.backFromEngage(roll, resting, engageDegrees) -> listen(SensorManager.SENSOR_DELAY_UI)
            }
        }
        if (!engaged) {
            // A switch with no size change (side to side) sends no surface change: seen here instead.
            if (displayUpright != lastUpright) requestFrame()
            // Back to where the display stands, or the switch turns a turned picture again.
            if (sheetOpen && finishing && displayUpright != null && displayUpright != rest) finishInto(displayUpright)
            returnIfNoSwitch(displayUpright)
            // With an overlay open the picture is not turned level: the overlay fades aside instead.
            followSheetLean(roll, displayUpright ?: resting, sheetOpen)
            declinedSide = TiltAngle.stillDeclined(declinedSide, roll, displayUpright, engageDegrees)
            if (sheetOpen || finishing || !TiltAngle.engages(roll, resting, engageDegrees)) return
            if (TiltAngle.towards(roll, resting) == declinedSide) return
            engaged = true
            towards = TiltAngle.towards(roll, resting)
            handPeakSpeed = 0f
            glideFrom = null
            committed = false
        }
        when {
            // A sheet opened mid-turn: the screen turns with the phone from now on, so the turn ends now.
            sheetOpen -> finishInto(displayUpright ?: resting)
            // Finishes only once the hand slows; finishing at Android's switch popped too early.
            committed || displayUpright == towards || TiltAngle.commits(roll, resting) -> {
                committed = true
                followUntilStill(TiltAngle.turned(roll, resting, towards, engageDegrees))
            }
            // Back within reach of where the display still stands: the turn is called off.
            displayUpright != null && TiltAngle.releases(roll, displayUpright, engageDegrees) -> finishInto(displayUpright)
            else -> target = TiltAngle.turned(roll, resting, towards, engageDegrees)
        }
        // Every reading while engaged, unchanged or not: the display may have switched meanwhile.
        requestFrame()
        publishHold()
    }

    /** Overlay content fades with the lean; a still hand brings it back so it can be closed. */
    private fun followSheetLean(roll: Float, displayUpright: Float, sheetOpen: Boolean) {
        if (!sheetOpen) {
            sheetLeanDeclined = false
            setSheetLeaving(false)
            TurnAngle.keepUpright(null)
            TurnAngle.publishAndroidDecides(false)
            return
        }
        if (sheetLeaving && displayUpright != sheetLeanFrom) {
            // The switch the launcher asked for: kept until the overlay closes.
            if (displayUpright == sheetLeanTowards) TurnAngle.keepUpright(displayUpright)
            TurnAngle.publishAndroidDecides(false)
            setSheetLeaving(false)
            return
        }
        // Upside down or after a decline, Android decides instead of a locked display.
        TurnAngle.publishAndroidDecides(TiltAngle.overUpsideDown(roll, displayUpright) || sheetLeanDeclined)
        TurnAngle.keptUpright.value?.let { kept ->
            // Over upside down, or the display moved on: Android decides again.
            if (TiltAngle.overUpsideDown(roll, kept) || (!sheetLeaving && displayUpright != kept)) TurnAngle.keepUpright(null)
        }
        val fade = TiltAngle.sheetFade(roll, displayUpright)
        if (sheetLeanDeclined) {
            if (fade == 0f) sheetLeanDeclined = false
            return
        }
        if (sheetLeaving) {
            when {
                fade == 0f -> setSheetLeaving(false)
                fade >= 1f && handStillFor(roll) > SHEET_STILL_MS -> {
                    Log.i(TAG, "turn: display stayed at ${displayUpright.toInt()}° under an overlay, it comes back")
                    sheetLeanDeclined = true
                    TurnAngle.publishAndroidDecides(true)
                    setSheetLeaving(false)
                }
                else -> {
                    // Stillness counts only once the content is gone.
                    if (fade < 1f) stillSinceMs = SystemClock.uptimeMillis()
                    TurnAngle.publishSheetFade(fade)
                    TurnAngle.publishSheetTurnSpeed(maxOf(TurnAngle.sheetTurnSpeed.value, abs(handSpeed)))
                }
            }
            return
        }
        // A little past the start, so a hand trembling at the line does not hold and free the display.
        if (fade < SHEET_LEAVE_START) return
        sheetLeanFrom = displayUpright
        sheetLeanTowards = TiltAngle.towards(roll, displayUpright)
        stillRoll = roll
        stillSinceMs = SystemClock.uptimeMillis()
        // A glide into the rest still running would hold the display with nothing left to move it.
        if (finishing) adoptUpright(displayUpright)
        TurnAngle.publishSheetFade(fade)
        TurnAngle.publishSheetTurnSpeed(abs(handSpeed))
        setSheetLeaving(true)
    }

    /** How long the hand has stayed within [STILL_DEGREES] of where it last stood, in ms. */
    private fun handStillFor(roll: Float): Long {
        val now = SystemClock.uptimeMillis()
        if (abs(roll - stillRoll) > STILL_DEGREES) {
            stillRoll = roll
            stillSinceMs = now
        }
        return now - stillSinceMs
    }

    private fun setSheetLeaving(leaving: Boolean) {
        if (sheetLeaving == leaving) return
        sheetLeaving = leaving
        if (!leaving) TurnAngle.publishSheetFade(0f)
        if (tracing) trace("overlay ${if (leaving) "leaves" else "returns"} at roll ${"%.1f".format(java.util.Locale.ROOT, lastRoll)}")
        TurnAngle.publishSheetLeaving(if (leaving) sheetLeanFrom else null, if (leaving) sheetLeanTowards else null)
    }

    /** Holds the display while the picture moves; let go, Android switches under a resting picture. */
    private fun publishHold() = TurnAngle.publishHold(engaged || finishing)

    /** After [SWITCH_WAIT_MS] without a switch, the picture turns back to the display. */
    private fun returnIfNoSwitch(displayUpright: Float?) {
        val waiting = !finishing && displayUpright != null && rest != null && rest != displayUpright
        if (!waiting) {
            awaitingSwitchSinceMs = 0L
            return
        }
        val now = SystemClock.uptimeMillis()
        if (awaitingSwitchSinceMs == 0L) awaitingSwitchSinceMs = now
        if (now - awaitingSwitchSinceMs < SWITCH_WAIT_MS) return
        awaitingSwitchSinceMs = 0L
        Log.i(TAG, "turn: display stayed at ${displayUpright?.toInt()}°, picture turns back")
        declinedSide = rest
        displayUpright?.let(::finishInto)
        requestFrame()
    }

    /** Draws before reporting; waiting for vsync showed the old frame stretched. */
    fun drawForNewSurface() {
        if (!tiltOnSurface || rest == null) return
        followDisplaySwitch()
        if (draw() && shown != target) requestFrame()
        publishHold()
    }

    /** Glides in once the hand slows; waiting for standstill caused a stutter. */
    private fun followUntilStill(handTarget: Float) {
        val now = SystemClock.uptimeMillis()
        if (abs(towards - handTarget) < abs(towards - target) - HAND_PROGRESS_DEGREES || lastHandProgressMs == 0L) {
            lastHandProgressMs = now
        }
        // Never back: the display has switched, the picture only moves on.
        if (abs(towards - handTarget) < abs(towards - target)) target = handTarget
        // Rolling back counts as slow: only speed towards the side keeps the hand in charge.
        val speedTowards = if (towards > (rest ?: 0f)) handSpeed else -handSpeed
        val handSlowing = handPeakSpeed > 0f && speedTowards < handPeakSpeed * HAND_SLOW_SHARE
        if (handTarget == towards || handSlowing || now - lastHandProgressMs > HAND_STILL_MS) {
            lastHandProgressMs = 0L
            finishInto(towards)
            startGlide()
        }
    }

    private fun measureHand(roll: Float, nanos: Long) {
        if (olderRollNanos != 0L && nanos > olderRollNanos) {
            handSpeed = (roll - olderRoll) / ((nanos - olderRollNanos) / NANOS_PER_SECOND).toFloat()
            if (engaged) handPeakSpeed = maxOf(handPeakSpeed, abs(handSpeed))
        }
        olderRoll = previousRoll
        olderRollNanos = previousRollNanos
        previousRoll = roll
        previousRollNanos = nanos
    }

    /** Hands the rest of the way to an ease-out, which neither pulls the picture on again nor past the side. */
    private fun startGlide() {
        val (from, seconds) = TiltAngle.glideFrom(TiltAngle.Motion(shown, velocity), target)
        glideFrom = from
        glideSeconds = seconds
        glideElapsedMs = 0.0
    }

    /** Flat mid-turn: end where the display stands instead of staying tilted. */
    private fun onFlat() {
        if (listeningDelay == null) return
        // Laid flat, the phone will not switch: an overlay faded aside comes back.
        setSheetLeaving(false)
        TurnAngle.keepUpright(null)
        TurnAngle.publishAndroidDecides(false)
        if (!engaged) return
        val (width, height) = host.surfaceSize() ?: return
        DisplayUpright.of(width, height, host.displayRotation(), lastRoll)?.let(::finishInto)
        requestFrame()
    }

    private fun finishInto(upright: Float) {
        engaged = false
        committed = false
        glideFrom = null
        lastHandProgressMs = 0L
        rest = upright
        target = upright
        finishing = shown != upright
    }

    /** The first reading after showing: the picture rests where the display stands, nothing to animate from. */
    private fun startAt(roll: Float): Float {
        val upright = host.surfaceSize()?.let { (width, height) -> DisplayUpright.of(width, height, host.displayRotation(), roll) } ?: 0f
        rest = upright
        target = upright
        shown = upright
        velocity = 0f
        glideFrom = null
        lastUpright = upright
        return upright
    }

    /** Only on portrait-natural devices with auto-rotate; roll uses portrait axes. */
    private fun update() {
        if (host.isPreview()) return
        val autoRotate = Settings.System.getInt(resolver, Settings.System.ACCELEROMETER_ROTATION, 0) == 1
        // An unreadable display keeps the last answer: false would silence a portrait phone.
        if (!turning) host.isNaturallyPortrait()?.let { naturallyPortrait = it }
        val canTurn = ready && autoRotate && gravity != null && naturallyPortrait
        // Told whether hidden or not: the launcher picks its rotation animation before it shows.
        TurnAngle.publishAvailable(canTurn)
        if (canTurn && visible) listen(SensorManager.SENSOR_DELAY_UI) else silence()
    }

    /** Registering blocks 20-30 ms, so it runs on [sensorControl], never the draw thread. */
    private fun listen(delay: Int) {
        if (listeningDelay == delay) return
        tracing = Log.isLoggable(TRACE_TAG, Log.DEBUG)
        val wasListening = listeningDelay != null
        listeningDelay = delay
        sensorControl.post {
            if (wasListening) sensors.unregisterListener(listener)
            if (!sensors.registerListener(listener, gravity, delay, handler)) {
                handler.post {
                    if (listeningDelay == delay) {
                        Log.w(TAG, "turn: the gravity sensor refused rate $delay, turn ends")
                        listeningDelay = null
                        silence()
                        // Nothing reads the hand now: an open overlay must not keep the display locked.
                        TurnAngle.publishAvailable(false)
                    }
                }
            }
        }
    }

    private fun silence() {
        if (listeningDelay != null) sensorControl.post { sensors.unregisterListener(listener) }
        listeningDelay = null
        if (framePending) Choreographer.getInstance().removeFrameCallback(frameCallback)
        framePending = false
        lastFrameNanos = 0L
        restoreRest()
        settle()
        // Shown again, the picture rests wherever the display then stands.
        rest = null
        engaged = false
        committed = false
        finishing = false
        glideFrom = null
        lastUpright = null
        declinedSide = null
        sheetLeanDeclined = false
        setSheetLeaving(false)
        TurnAngle.publishAndroidDecides(false)
        publishHold()
    }

    /** Puts the plain picture of the surface's own orientation back after a turn cut short. */
    private fun restoreRest() {
        if (!tiltOnSurface) return
        tiltOnSurface = false
        drawRest()
        host.turnEnded()
    }

    private fun drawRest() {
        val canvas = host.canvas()?.takeIf { it.tilt.isLoaded } ?: return
        val (width, height) = host.surfaceSize() ?: return
        val upright = DisplayUpright.of(width, height, host.displayRotation(), shown) ?: 0f
        shown = upright
        velocity = 0f
        canvas.drawTilt(TiltFrame(screenDegrees = 0f, landscapeWeight = TiltAngle.landscapeWeight(upright)), width, height)
    }

    private fun requestFrame() {
        if (framePending) return
        framePending = true
        Choreographer.getInstance().postFrameCallback(frameCallback)
    }

    private fun onFrame(frameNanos: Long) {
        framePending = false
        if (!switchApplied()) {
            requestFrame()
            return
        }
        if (rest == null) return
        val elapsedMs = if (lastFrameNanos == 0L) FRAME_MS else (frameNanos - lastFrameNanos) / NANOS_PER_MS
        if (lastFrameNanos != 0L) timing?.add(frameNanos - lastFrameNanos, lastDrawNanos)
        lastFrameNanos = frameNanos
        followDisplaySwitch()
        // Late frames advance one short step; a 33 ms step jumped 9 degrees.
        val springMs = minOf(elapsedMs, MAX_SPRING_STEP_MS)
        val moved = glideFrom?.let { from ->
            // On the same capped clock as the spring, so a late frame does not jump the picture either.
            glideElapsedMs += springMs
            val glided = TiltAngle.glide(from, target, glideSeconds, (glideElapsedMs / MS_PER_SECOND).toFloat())
            if (glided.degrees == target) glideFrom = null
            glided
        } ?: TiltAngle.follow(TiltAngle.Motion(shown, velocity), target, (springMs / MS_PER_SECOND).toFloat())
        shown = moved.degrees
        velocity = moved.velocity
        if (tracing && (turning || engaged || finishing)) {
            trace("frame +${"%.1f".format(java.util.Locale.ROOT, elapsedMs)} target ${target.toInt()} shown ${"%.1f".format(java.util.Locale.ROOT, shown)} v ${velocity.toInt()} upright $lastUpright engaged $engaged finishing $finishing")
        }
        if (abs(target - shown) < SNAP_DEGREES && abs(velocity) < SNAP_VELOCITY) {
            shown = target
            velocity = 0f
            finishing = false
            glideFrom = null
        }

        if (draw() && shown != target) requestFrame() else lastFrameNanos = 0L
        publishHold()
    }

    /** Android switched without an engaged turn: turn into it, not a quarter off. */
    private fun followDisplaySwitch() {
        val (width, height) = host.surfaceSize() ?: return
        val upright = DisplayUpright.of(width, height, host.displayRotation(), lastRoll) ?: return
        if (upright == lastUpright) return
        lastUpright = upright
        if (engaged) return
        if (TurnAngle.openSheets.value.isNotEmpty()) {
            // The screen turned with the phone under the overlay: the picture takes the new side as it stands.
            adoptUpright(upright)
            return
        }
        finishInto(upright)
    }

    private fun adoptUpright(upright: Float) {
        lastUpright = upright
        rest = upright
        target = upright
        shown = upright
        velocity = 0f
        finishing = false
        glideFrom = null
    }

    private fun draw(): Boolean {
        lastDrawNanos = 0L
        val canvas = host.canvas()
        val size = host.surfaceSize()
        val upright = size?.let { DisplayUpright.of(it.first, it.second, host.displayRotation(), shown) }
        // The lock screen does not turn, and a preview is not the home screen.
        if (upright == null || canvas == null || !canvas.tilt.isLoaded || !host.mayTurn() || keyguard.isKeyguardLocked) {
            // No frame follows: a finish left standing would keep every later turn from engaging.
            finishing = false
            shown = target
            velocity = 0f
            restoreRest()
            settle()
            return false
        }
        val frame = TiltFrame(screenDegrees = shown - upright, landscapeWeight = TiltAngle.landscapeWeight(shown))
        val atRest = frame.screenDegrees == 0f
        // Off rest, or the frame that comes back to it: a resting phone redraws nothing.
        if (!atRest && !tiltOnSurface) host.turnBegins()
        if (!atRest || tiltOnSurface) {
            val started = System.nanoTime()
            canvas.drawTilt(frame, size.first, size.second)
            lastDrawNanos = System.nanoTime() - started
        }
        if (atRest && tiltOnSurface) host.turnEnded()
        tiltOnSurface = !atRest
        if (atRest) settle() else raise()
        return true
    }

    /** While turning, the launcher hides its widgets and its depth cutout, which belong to one orientation. */
    private fun raise() {
        if (turning) return
        turning = true
        tracing = Log.isLoggable(TRACE_TAG, Log.DEBUG)
        if (listeningDelay != null) listen(SensorManager.SENSOR_DELAY_GAME)
        timing = FrameTiming()
        Log.i(TAG, "turn: started at ${shown.toInt()}°, engage ${engageDegrees.toInt()}°")
        _turning.value = true
        WallpaperTransitionClock.beginTurn()
    }

    private fun settle() {
        if (!turning) return
        turning = false
        // The rate is left to the next reading: the hand may still lean near a turn.
        Log.i(TAG, "turn: settled at ${shown.toInt()}°, ${timing?.summary()}")
        timing = null
        _turning.value = false
        WallpaperTransitionClock.endTurn()
    }

    /** Enable: `adb shell setprop log.tag.PalveraTurnTrace DEBUG`; off in release. */
    private fun trace(message: String) = Log.d(TRACE_TAG, message)

    private fun ms(nanos: Long) = "%.1f".format(java.util.Locale.ROOT, nanos / NANOS_PER_MS)

    private companion object {
        const val TRACE_TAG = "PalveraTurnTrace"
        const val TAG = "PalveraTurn"
        const val SNAP_VELOCITY = 2f
        const val MS_PER_SECOND = 1000.0
        const val SNAP_DEGREES = 0.15f
        const val FRAME_MS = 8.3
        const val MAX_SPRING_STEP_MS = 12.0
        const val HAND_STILL_MS = 160L
        const val HAND_PROGRESS_DEGREES = 0.5f
        const val HAND_SLOW_SHARE = 0.5f
        const val SWITCH_WAIT_MS = 1_000L

        /** A hand this still this long under a faded overlay has stopped short of Android's switch. */
        const val SHEET_STILL_MS = 1_500L

        /** The fade at which an overlay counts as leaving and the display is held. */
        const val SHEET_LEAVE_START = 0.02f
        const val STILL_DEGREES = 4f

        const val NANOS_PER_SECOND = 1_000_000_000.0
        const val NANOS_PER_MS = 1_000_000.0
    }
}
