package com.openvuture.palvera.launcher

/** One string field: pack drawables use a prefix the older component-key form never produces. */
sealed interface IconSource {

    /** Another installed app's icon. It updates when that app does, which is the point. */
    data class BorrowedApp(val componentKey: String) : IconSource

    data class PackDrawable(val packPackage: String, val drawableName: String) : IconSource

    fun encode(): String = when (this) {
        is BorrowedApp -> componentKey
        is PackDrawable -> "$PACK_PREFIX$packPackage$SEPARATOR$drawableName"
    }

    companion object {
        private const val PACK_PREFIX = "pack:"

        /** A component key contains one of these, so the drawable name is the last part. */
        private const val SEPARATOR = '/'

        fun decode(stored: String?): IconSource? {
            if (stored.isNullOrEmpty()) return null
            if (!stored.startsWith(PACK_PREFIX)) return BorrowedApp(stored)

            val body = stored.removePrefix(PACK_PREFIX)
            val slash = body.lastIndexOf(SEPARATOR)
            if (slash <= 0 || slash == body.lastIndex) return null

            return PackDrawable(
                packPackage = body.substring(0, slash),
                drawableName = body.substring(slash + 1),
            )
        }
    }
}
