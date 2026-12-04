package com.openvuture.palvera.data

sealed interface FontChoice {
    data class Builtin(val font: ClockFont) : FontChoice

    /** An uploaded file, by the id `FontLibrary` gave it. A missing file draws as the system face. */
    data class Uploaded(val id: String) : FontChoice

    /** `b:<ClockFont name>` or `u:<id>`. */
    fun encode(): String = when (this) {
        is Builtin -> "$BUILTIN_PREFIX${font.name}"
        is Uploaded -> "$UPLOADED_PREFIX$id"
    }

    companion object {
        /** The platform's own face. Not what a fresh install starts with; that is [DefaultFonts]. */
        val Default: FontChoice = Builtin(ClockFont.System)

        private const val BUILTIN_PREFIX = "b:"
        private const val UPLOADED_PREFIX = "u:"

        /** A bare enum name is the pre-upload clock font format and still reads as that face. */
        fun decode(stored: String?, fallback: FontChoice): FontChoice {
            if (stored.isNullOrEmpty()) return fallback

            if (stored.startsWith(UPLOADED_PREFIX)) {
                val id = stored.removePrefix(UPLOADED_PREFIX)
                return if (isValidFontId(id)) Uploaded(id) else fallback
            }

            val name = stored.removePrefix(BUILTIN_PREFIX).let { RETIRED[it] ?: it }
            return ClockFont.entries.firstOrNull { it.name == name }?.let(::Builtin) ?: fallback
        }

        /** Retired bundled faces map to the face now in their slot, not to the system font. */
        private val RETIRED = mapOf(
            "Anton" to "BagelFatOne",
            "OutfitHeavy" to "BagelFatOne",
            "JetBrainsMono" to "SpaceMono",
            "InstrumentSerif" to "Fraunces",
            "SpaceGrotesk" to "Syne",
            "Outfit" to "Comfortaa",
            // Bodoni Moda's hairlines were unreadable at settings sizes.
            "BodoniModa" to "Federo",
        )
    }
}

/** The id is a directory name, so it must not be able to walk out of that directory. */
fun isValidFontId(id: String): Boolean =
    id.length in 1..MAX_FONT_ID_LENGTH && id.all { (it.isLetterOrDigit() && it.code < ASCII_LIMIT) || it == '-' }

/** Id of the single own font from builds before the library; migration v3 points at it. */
const val LEGACY_FONT_ID = "own-font-legacy"

private const val MAX_FONT_ID_LENGTH = 64
private const val ASCII_LIMIT = 128
