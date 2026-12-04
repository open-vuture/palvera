package com.openvuture.palvera.data

/** The island capsule round the camera cutout; never touches the system status bar. */
data class IslandSettings(
    /** Off by default; needs SYSTEM_ALERT_WINDOW, so the settings row opens the system grant screen. */
    val enabled: Boolean = false,
    val showMedia: Boolean = true,
    val showCharging: Boolean = true,
    val showAlarms: Boolean = true,
    /** Needs notification access; off by default because it reads every notification's text. */
    val showNotifications: Boolean = false,
    /** Off hides the capsule while locked, so titles and message text are not readable without unlock. */
    val onLockScreen: Boolean = true,
    /** On queues an arriving event behind the shown one with a count; off drops the lower priority. */
    val queueEvents: Boolean = true,
    /** Landscape puts the cutout on a short edge, so a top capsule is off-centre or in the way. */
    val hideInLandscape: Boolean = true,
    /** How long a passing event stays readable before the capsule shrinks back. */
    val compactSeconds: Int = DEFAULT_COMPACT_SECONDS,

    /** In dp, not px, so the size is physical on every screen; AUTOMATIC derives it from the cutout. */
    val widthDp: Int = AUTOMATIC,

    /** The capsule's height, or [AUTOMATIC] to hug the camera. */
    val heightDp: Int = AUTOMATIC,

    /** Nudges the capsule sideways from where the camera puts it. Negative is left. */
    val offsetXDp: Int = 0,

    /** Nudges the capsule up or down. Negative is up. */
    val offsetYDp: Int = 0,
) {
    init {
        require(compactSeconds in MIN_COMPACT_SECONDS..MAX_COMPACT_SECONDS) {
            "compactSeconds out of range: $compactSeconds"
        }
    }

    /** True when nothing has been overruled, so the settings row can offer to reset. */
    val isPlacementAutomatic: Boolean
        get() = widthDp == AUTOMATIC && heightDp == AUTOMATIC && offsetXDp == 0 && offsetYDp == 0

    /** False when nothing would ever be shown, so the service can decline to start at all. */
    val hasAnySource: Boolean
        get() = showMedia || showCharging || showAlarms || showNotifications

    companion object {
        /** Not a size: the marker that says "work it out from the camera". */
        const val AUTOMATIC = 0

        val WIDTH_RANGE = 72..420
        val HEIGHT_RANGE = 24..160
        val OFFSET_RANGE = -160..160

        /** One press of a stepper button. Small enough to nudge, large enough to be felt. */
        const val STEP_DP = 4

        const val MIN_COMPACT_SECONDS = 2

        /** Past ten seconds a capsule that stays reads as broken, not as a notice. */
        const val MAX_COMPACT_SECONDS = 10

        const val DEFAULT_COMPACT_SECONDS = 4
    }
}
