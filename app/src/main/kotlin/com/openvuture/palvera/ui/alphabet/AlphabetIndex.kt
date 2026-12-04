package com.openvuture.palvera.ui.alphabet

import java.text.Normalizer

/** Pure so the label-to-letter mapping is testable; umlauts, digits and emoji must land somewhere. */
object AlphabetIndex {
    /** A to Z, then one bucket for every name that does not start with a Latin letter. */
    const val OTHER = '#'
    val letters: List<Char> = ('A'..'Z').toList() + OTHER

    /** `Ärzte` is under A, `Österreich` under O, `1Password` and `日本` under [OTHER]. */
    fun letterOf(label: String): Char {
        val first = label.trim().firstOrNull { it.isLetterOrDigit() } ?: return OTHER
        val base = Normalizer.normalize(first.toString(), Normalizer.Form.NFD).first().uppercaseChar()
        return if (base in 'A'..'Z') base else OTHER
    }

    /** The letter of [shown] under [fraction] of the strip's height, clamped to the strip; null when none is shown. */
    fun letterAt(fraction: Float, shown: List<Char> = letters): Char? {
        if (shown.isEmpty()) return null
        val index = (fraction * shown.size).toInt().coerceIn(0, shown.lastIndex)
        return shown[index]
    }

    /** The letters that have apps, in strip order: a letter with nothing under it is not shown. */
    fun lettersWithApps(groups: Map<Char, List<*>>): List<Char> = letters.filter { !groups[it].isNullOrEmpty() }

    /** Each letter's entries, sorted by label without regard to case. */
    fun <T> group(entries: List<T>, labelOf: (T) -> String): Map<Char, List<T>> =
        entries.sortedBy { labelOf(it).lowercase() }.groupBy { letterOf(labelOf(it)) }
}
