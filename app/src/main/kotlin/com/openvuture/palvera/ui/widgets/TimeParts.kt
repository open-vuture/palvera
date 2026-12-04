package com.openvuture.palvera.ui.widgets

import com.openvuture.palvera.data.WidgetPart
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

data class TimePart(val part: WidgetPart, val text: String)

/** Uses the locale's pattern so order and separators survive the colouring. */
internal class TimeRuns(pattern: String, private val locale: Locale) {
    private sealed interface Run {
        val part: WidgetPart

        /** A field: formatted on its own, which for these letters is what the whole pattern writes. */
        data class Field(override val part: WidgetPart, val formatter: DateTimeFormatter) : Run

        /** A separator or a quoted word; it belongs to the part before it. */
        data class Literal(override val part: WidgetPart, val text: String) : Run
    }

    private val runs: List<Run> = parse(pattern)

    fun format(now: LocalDateTime): List<TimePart> = runs.map { run ->
        when (run) {
            is Run.Field -> TimePart(run.part, now.format(run.formatter))
            is Run.Literal -> TimePart(run.part, run.text)
        }
    }

    private fun parse(pattern: String): List<Run> {
        val result = mutableListOf<Run>()
        var previous = WidgetPart.Hours
        var index = 0
        while (index < pattern.length) {
            val char = pattern[index]
            when {
                char == QUOTE -> {
                    // Quoted text up to the closing quote; a doubled quote inside is one quote.
                    val text = StringBuilder()
                    var at = index + 1
                    while (at < pattern.length) {
                        if (pattern[at] == QUOTE) {
                            if (at + 1 < pattern.length && pattern[at + 1] == QUOTE) {
                                text.append(QUOTE)
                                at += 2
                                continue
                            }
                            break
                        }
                        text.append(pattern[at])
                        at++
                    }
                    result += Run.Literal(previous, if (at == index + 1) QUOTE.toString() else text.toString())
                    index = at + 1
                }
                // Only ASCII letters are pattern fields; a unit like Korean "분" is text of its part.
                char in 'A'..'Z' || char in 'a'..'z' -> {
                    var end = index
                    while (end < pattern.length && pattern[end] == char) end++
                    // The am/pm marker and anything else belong with the hours they qualify.
                    val part = when (char) {
                        'm' -> WidgetPart.Minutes
                        's' -> WidgetPart.Seconds
                        else -> WidgetPart.Hours
                    }
                    result += Run.Field(part, DateTimeFormatter.ofPattern(pattern.substring(index, end), locale))
                    previous = part
                    index = end
                }
                else -> {
                    // The colon gets its own colour; spaces, unit words and the seconds mark stay with the part before.
                    val isHourMark = previous == WidgetPart.Hours && !char.isWhitespace() && !char.isLetter()
                    val part = if (isHourMark) WidgetPart.Separator else previous
                    result += Run.Literal(part, char.toString())
                    index++
                }
            }
        }
        return result
    }

    private companion object {
        const val QUOTE = '\''
    }
}
