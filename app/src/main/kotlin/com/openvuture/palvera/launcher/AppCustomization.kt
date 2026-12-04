package com.openvuture.palvera.launcher

/** Keyed by componentKey and stored apart from the app list, so it survives updates and reinstalls. */
data class AppCustomization(
    val componentKey: String,
    val customLabel: String? = null,
    /** Borrowed by key, not stored as a bitmap, so it stays current with the source app. */
    val borrowedIconFrom: String? = null,
    val tags: Set<String> = emptySet(),
    /** Hidden apps stay installed and launchable, they just leave the list. */
    val hidden: Boolean = false,
) {
    val isDefault: Boolean
        get() = customLabel == null && borrowedIconFrom == null && tags.isEmpty() && !hidden

    /** `key|label|iconSource|hidden|tag,tag`. Fields are escaped so a `|` in a name survives. */
    fun encode(): String = listOf(
        componentKey,
        customLabel.orEmpty(),
        borrowedIconFrom.orEmpty(),
        if (hidden) "1" else "0",
        tags.joinToString(",") { it.escape() },
    ).joinToString("|") { it.escape() }

    companion object {
        fun decode(entry: String): AppCustomization? {
            val fields = entry.splitUnescaped('|')
            if (fields.size != 5) return null

            val key = fields[0]
            if (key.isEmpty()) return null

            return AppCustomization(
                componentKey = key,
                customLabel = fields[1].ifEmpty { null },
                borrowedIconFrom = fields[2].ifEmpty { null },
                hidden = fields[3] == "1",
                tags = fields[4].splitUnescaped(',').filter { it.isNotEmpty() }.toSet(),
            )
        }
    }
}

/** A map, because every screen asks about one app and a scan per icon is wasted work. */
data class AppCustomizations(private val byKey: Map<String, AppCustomization> = emptyMap()) {

    operator fun get(componentKey: String): AppCustomization? = byKey[componentKey]

    val hiddenKeys: Set<String> = byKey.values.filter { it.hidden }.map { it.componentKey }.toSet()

    val allTags: List<String> = byKey.values.flatMap { it.tags }.distinct().sorted()

    fun labelFor(app: InstalledApp): String = byKey[app.componentKey]?.customLabel ?: app.label

    fun isHidden(componentKey: String): Boolean = byKey[componentKey]?.hidden == true

    fun keysTagged(tag: String): Set<String> =
        byKey.values.filter { tag in it.tags }.map { it.componentKey }.toSet()

    /** Drops the entry entirely when nothing is customised. */
    fun with(componentKey: String, change: (AppCustomization) -> AppCustomization): AppCustomizations {
        val current = byKey[componentKey] ?: AppCustomization(componentKey)
        val updated = change(current)
        val next = byKey.toMutableMap()

        if (updated.isDefault) next.remove(componentKey) else next[componentKey] = updated
        return AppCustomizations(next)
    }

    fun encode(): Set<String> = byKey.values.map { it.encode() }.toSet()

    companion object {
        fun decode(entries: Set<String>): AppCustomizations = AppCustomizations(
            entries.mapNotNull { AppCustomization.decode(it) }.associateBy { it.componentKey },
        )
    }
}

// Escaped, because a custom label is free text and will contain the separators eventually.

private const val ESCAPE = '\\'

private fun String.escape(): String = buildString(length) {
    for (character in this@escape) {
        if (character == ESCAPE || character == '|' || character == ',') append(ESCAPE)
        append(character)
    }
}

private fun String.splitUnescaped(separator: Char): List<String> {
    val parts = mutableListOf<String>()
    val current = StringBuilder()
    var escaped = false

    for (character in this) {
        when {
            escaped -> {
                current.append(character)
                escaped = false
            }
            character == ESCAPE -> escaped = true
            character == separator -> {
                parts += current.toString()
                current.clear()
            }
            else -> current.append(character)
        }
    }
    parts += current.toString()
    return parts
}
