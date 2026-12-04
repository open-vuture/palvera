package com.openvuture.palvera.launcher

/** No Drawable or UserHandle: keeps equals meaningful and ranking testable; identity is componentKey. */
data class InstalledApp(
    val packageName: String,
    val activityName: String,
    /** `UserManager.getSerialNumberForUser`, stable across reboots unlike a `UserHandle`. */
    val profileSerial: Long,
    val label: String,
) {
    val componentKey: String = "$packageName/$activityName@$profileSerial"

    /** Lowercased once at construction; matching runs on every keystroke. */
    val searchLabel: String = label.lowercase()
}
