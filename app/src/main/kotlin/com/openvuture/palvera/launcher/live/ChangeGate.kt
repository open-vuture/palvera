package com.openvuture.palvera.launcher.live

/** What decides whether a wallpaper change may be animated at all; read before anything is loaded. */
internal data class ChangeFacts(
    val canAnimate: Boolean,
    /** A slideshow or any other change the user did not pick cuts. */
    val userPicked: Boolean,
    val visible: Boolean,
    val outgoingId: String?,
    val outgoingIsVideo: Boolean,
    val outgoingVideoHasFrame: Boolean,
    val incomingId: String,
    val sameShape: Boolean,
)

/** Why this change must be a plain cut, for the log; null when it may be animated. Videos go either way. */
@Suppress("ReturnCount")
internal fun changeBlocker(facts: ChangeFacts): String? {
    if (!facts.canAnimate) return "no GLES 3 change program"
    if (!facts.userPicked) return "not picked by the user"
    if (!facts.visible) return "the wallpaper is not visible"
    if (facts.outgoingId == null) return "nothing was shown before"
    if (facts.outgoingId == facts.incomingId) return "same picture"
    if (!facts.sameShape) return "the surface changed shape"
    // Its frozen frame is the change's old picture; before the first frame there is nothing to freeze.
    if (facts.outgoingIsVideo && !facts.outgoingVideoHasFrame) return "the outgoing video has not drawn yet"
    return null
}
