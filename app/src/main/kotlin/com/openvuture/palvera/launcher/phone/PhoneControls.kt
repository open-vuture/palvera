package com.openvuture.palvera.launcher.phone

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraAccessException
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.AlarmClock
import android.util.Log
import android.view.KeyEvent
import com.openvuture.palvera.data.GestureAction
import com.openvuture.palvera.data.GestureBinding
import com.openvuture.palvera.launcher.island.IslandAccessibilityService

/** Why a phone action did nothing; the screen turns it into a message. */
enum class PhoneControlProblem { NoTorch, NoClockApp, NeedsAccessibility, RingerBlocked }

/** Torch, ringer, volume, media keys, the clock app and the screen lock, for gestures and widget taps. */
class PhoneControls(context: Context) {

    private val appContext = context.applicationContext
    private val audio = appContext.getSystemService(AudioManager::class.java)
    private val cameras = appContext.getSystemService(CameraManager::class.java)

    private val torchCamera: String? = findTorchCamera()

    // The system's own state: the torch may have been switched in quick settings meanwhile.
    @Volatile private var torchOn = false

    init {
        torchCamera?.let { camera ->
            cameras.registerTorchCallback(object : CameraManager.TorchCallback() {
                override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
                    if (cameraId == camera) torchOn = enabled
                }
            }, Handler(Looper.getMainLooper()))
        }
    }

    /** Null when it worked. Slider actions given a plain trigger toggle the torch or show the volume panel. */
    fun perform(binding: GestureBinding): PhoneControlProblem? = when (val action = binding.action) {
        GestureAction.ToggleTorch, GestureAction.TorchStrength -> setTorch(!torchOn)
        GestureAction.Volume -> {
            audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_SAME, AudioManager.FLAG_SHOW_UI)
            null
        }
        GestureAction.ToggleRinger -> toggleRinger()
        GestureAction.PlayPause -> mediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
        GestureAction.NextTrack -> mediaKey(KeyEvent.KEYCODE_MEDIA_NEXT)
        GestureAction.PreviousTrack -> mediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
        GestureAction.OpenAlarms -> openClock(AlarmClock.ACTION_SHOW_ALARMS)
        GestureAction.OpenTimers -> openClock(AlarmClock.ACTION_SHOW_TIMERS)
        GestureAction.StartTimer -> binding.timerMinutes?.let(::startTimer)
        GestureAction.LockScreen -> lockScreen()
        GestureAction.None, GestureAction.OpenAppList, GestureAction.OpenSearch, GestureAction.OpenSettings,
        GestureAction.EditMode, GestureAction.RandomWallpaper, GestureAction.OpenApp,
        -> null
    }

    /** Android 8 has no lock action; the picker hides it there, a restored backup may still carry it. */
    private fun lockScreen(): PhoneControlProblem? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            Log.w(TAG, "lock screen needs Android 9, this is API ${Build.VERSION.SDK_INT}")
            return null
        }
        return if (IslandAccessibilityService.lockScreen()) null else PhoneControlProblem.NeedsAccessibility
    }

    /** A level the finger moves through, read once at the start so the drag is relative to it. */
    fun beginSlider(action: GestureAction): PhoneSlider? = when (action) {
        GestureAction.Volume -> PhoneSlider(
            start = audio.getStreamVolume(AudioManager.STREAM_MUSIC),
            max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC),
            minimum = audio.minVolume(),
        ) { level ->
            audio.setStreamVolume(AudioManager.STREAM_MUSIC, level, AudioManager.FLAG_SHOW_UI)
            true
        }

        GestureAction.TorchStrength -> torchCamera?.let { camera ->
            val max = torchLevels(camera)
            PhoneSlider(start = currentTorchLevel(camera, max), max = max, minimum = 0) { level -> setTorchLevel(camera, level, max) }
        }

        else -> null
    }

    private fun AudioManager.minVolume(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) getStreamMinVolume(AudioManager.STREAM_MUSIC) else 0

    private fun findTorchCamera(): String? = try {
        cameras.cameraIdList.firstOrNull { id ->
            cameras.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        }
    } catch (error: CameraAccessException) {
        Log.w(TAG, "camera list unavailable, no torch", error)
        null
    } catch (error: IllegalArgumentException) {
        // A camera id vanished between the list and its characteristics.
        Log.w(TAG, "camera gone while looking for a torch", error)
        null
    }

    /** 1 on devices without dimming: the slider is then off and on. */
    private fun torchLevels(camera: String): Int {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return 1
        val max = try {
            cameras.getCameraCharacteristics(camera).get(CameraCharacteristics.FLASH_INFO_STRENGTH_MAXIMUM_LEVEL)
        } catch (error: CameraAccessException) {
            Log.w(TAG, "torch levels of camera $camera unreadable, using on and off", error)
            null
        } catch (error: IllegalArgumentException) {
            Log.w(TAG, "torch levels of camera $camera unreadable, using on and off", error)
            null
        }
        return (max ?: 1).coerceAtLeast(1)
    }

    private fun currentTorchLevel(camera: String, max: Int): Int {
        if (!torchOn) return 0
        if (max <= 1 || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return max
        return runCatching { cameras.getTorchStrengthLevel(camera) }.getOrDefault(max)
    }

    private fun setTorchLevel(camera: String, level: Int, max: Int): Boolean = try {
        when {
            level <= 0 -> cameras.setTorchMode(camera, false)
            max > 1 && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU ->
                cameras.turnOnTorchWithStrengthLevel(camera, level)
            else -> cameras.setTorchMode(camera, true)
        }
        true
    } catch (error: CameraAccessException) {
        // The camera app holds the flash while it runs.
        Log.w(TAG, "torch level $level refused on camera $camera", error)
        false
    }

    private fun setTorch(on: Boolean): PhoneControlProblem? {
        val camera = torchCamera ?: return PhoneControlProblem.NoTorch
        return try {
            cameras.setTorchMode(camera, on)
            null
        } catch (error: CameraAccessException) {
            Log.w(TAG, "torch ${if (on) "on" else "off"} refused on camera $camera", error)
            PhoneControlProblem.NoTorch
        }
    }

    /** Sound and vibration only: silent needs Do Not Disturb access, which Palvera does not ask for. */
    private fun toggleRinger(): PhoneControlProblem? {
        val next = if (audio.ringerMode == AudioManager.RINGER_MODE_NORMAL) {
            AudioManager.RINGER_MODE_VIBRATE
        } else {
            AudioManager.RINGER_MODE_NORMAL
        }
        return try {
            audio.ringerMode = next
            null
        } catch (error: SecurityException) {
            // Leaving silent while Do Not Disturb is on is refused without that access.
            Log.w(TAG, "ringer mode $next refused", error)
            PhoneControlProblem.RingerBlocked
        }
    }

    /** Goes to whichever player last held the media session, without notification access. */
    private fun mediaKey(code: Int): PhoneControlProblem? {
        val now = SystemClock.uptimeMillis()
        audio.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, code, 0))
        audio.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, code, 0))
        return null
    }

    private fun openClock(action: String): PhoneControlProblem? = launchClock(Intent(action))

    /** Runs in the clock app without opening it, so it rings and shows like any timer set there. */
    private fun startTimer(minutes: Int): PhoneControlProblem? = launchClock(
        Intent(AlarmClock.ACTION_SET_TIMER)
            .putExtra(AlarmClock.EXTRA_LENGTH, minutes * SECONDS_PER_MINUTE)
            .putExtra(AlarmClock.EXTRA_SKIP_UI, true),
    )

    private fun launchClock(intent: Intent): PhoneControlProblem? = try {
        appContext.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        null
    } catch (error: ActivityNotFoundException) {
        Log.w(TAG, "no app handles ${intent.action}", error)
        PhoneControlProblem.NoClockApp
    }

    private companion object {
        const val TAG = "PhoneControls"
        const val SECONDS_PER_MINUTE = 60
    }
}

/** One drag's worth of a level: [start] is where the finger took hold, [apply] sets a new level. */
class PhoneSlider(
    val start: Int,
    val max: Int,
    val minimum: Int,
    private val apply: (Int) -> Boolean,
) {
    private var current = start

    /** [fraction] of the full range moved since the start, positive is louder or brighter. True when a new level took. */
    fun moveBy(fraction: Float): Boolean {
        val level = levelAfter(start, max, minimum, fraction)
        if (level == current || !apply(level)) return false
        current = level
        return true
    }

    companion object {
        fun levelAfter(start: Int, max: Int, minimum: Int, fraction: Float): Int =
            (start + Math.round(fraction * max)).coerceIn(minimum, max)
    }
}
