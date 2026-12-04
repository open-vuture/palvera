package com.openvuture.palvera.ui.widgets

import com.openvuture.palvera.data.WidgetPart
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime
import java.util.Locale

class TimeRunsTest {

    private val at = LocalDateTime.of(2026, 11, 9, 21, 4, 7)

    @Test
    fun `a 24-hour time splits into hours, minutes and seconds, only the hours colon a separator`() {
        val parts = TimeRuns("HH:mm:ss", Locale.GERMANY).format(at)

        assertEquals("21:04:07", parts.joinToString("") { it.text })
        assertEquals(
            listOf(WidgetPart.Hours, WidgetPart.Separator, WidgetPart.Minutes, WidgetPart.Minutes, WidgetPart.Seconds),
            parts.map { it.part },
        )
    }

    @Test
    fun `the am-pm marker and a quoted word stay with the hours`() {
        val parts = TimeRuns("h:mm a 'Uhr'", Locale.US).format(at)

        assertEquals("9:04 PM Uhr", parts.joinToString("") { it.text })
        assertEquals(WidgetPart.Minutes, parts.first { it.text == "04" }.part)
        assertEquals(WidgetPart.Hours, parts.first { it.text == "PM" }.part)
        assertEquals(WidgetPart.Hours, parts.first { it.text == "Uhr" }.part)
    }

    @Test
    fun `a unit after the minutes stays with the minutes, and a doubled quote is one quote`() {
        val korean = TimeRuns("H시 m분", Locale.KOREA).format(at)
        val quoted = TimeRuns("h 'o''clock'", Locale.US).format(at)

        assertEquals(WidgetPart.Minutes, korean.last().part)
        assertEquals("9 o'clock", quoted.joinToString("") { it.text })
    }
}
