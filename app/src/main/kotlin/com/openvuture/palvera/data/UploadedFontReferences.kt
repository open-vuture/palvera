package com.openvuture.palvera.data

/** Clears references to a deleted font so each slot falls back to its own default face. */
object UploadedFontReferences {

    /** Empties plain (u:<id>) and URL-encoded (u%3A<id>) mentions; null when nothing changes. */
    fun cleared(stored: Any, id: String): Any? {
        val plain = Regex.escape(FontChoice.Uploaded(id).encode())
        val encoded = Regex.escape(FontChoice.Uploaded(id).encode().replace(":", "%3A"))
        // Whole fields only, so a longer id with this prefix or free text is left alone.
        val mention = Regex("(?:$plain|$encoded)(?=[\t\n;]|$)")
        fun clear(text: String) = mention.replace(text, "")
        val changed = when (stored) {
            is String -> clear(stored)
            is Set<*> -> stored.map { if (it is String) clear(it) else it }.toSet()
            else -> return null
        }
        return changed.takeIf { it != stored }
    }
}
