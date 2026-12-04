package com.openvuture.palvera.launcher.live

/** What decides whether a wallpaper change may run as an outline; read before anything is loaded. */
internal data class ChangeFacts(
    val outlineOn: Boolean,
    val canOutline: Boolean,
    val visible: Boolean,
    val outgoingId: String?,
    val outgoingIsVideo: Boolean,
    val outgoingVideoHasFrame: Boolean,
    val incomingId: String,
    val sameShape: Boolean,
)

/** Why this change cannot be an outline, for the log; null when it can. Videos go either way. */
@Suppress("ReturnCount")
internal fun outlineBlocker(facts: ChangeFacts): String? {
    if (!facts.outlineOn) return "the setting is off"
    if (!facts.canOutline) return "no GLES 3 outline program"
    if (!facts.visible) return "the wallpaper is not visible"
    if (facts.outgoingId == null) return "nothing was shown before"
    if (facts.outgoingId == facts.incomingId) return "same picture"
    if (!facts.sameShape) return "the surface changed shape"
    // Its frozen frame is the outline's old picture; before the first frame there is nothing to freeze.
    if (facts.outgoingIsVideo && !facts.outgoingVideoHasFrame) return "the outgoing video has not drawn yet"
    return null
}
