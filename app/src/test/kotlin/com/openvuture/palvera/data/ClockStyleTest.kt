package com.openvuture.palvera.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Skeleton choice is plain Kotlin; getBestDateTimePattern returns nothing in a JVM test. */
class ClockStyleTest {

    @Test
    fun `the hour skeleton follows the system unless the user overrode it`() {
        val followSystem = ClockSettings(hourFormat = HourFormat.FollowSystem)

        assertEquals("Hm", followSystem.timeSkeleton(systemIs24Hour = true))
        assertEquals("hm", followSystem.timeSkeleton(systemIs24Hour = false))

        assertEquals(
            "Hm",
            ClockSettings(hourFormat = HourFormat.TwentyFour).timeSkeleton(systemIs24Hour = false),
        )
        assertEquals(
            "hm",
            ClockSettings(hourFormat = HourFormat.Twelve).timeSkeleton(systemIs24Hour = true),
        )
    }

    @Test
    fun `seconds are asked for only when they are switched on`() {
        assertEquals("Hm", ClockSettings(showSeconds = false).timeSkeleton(true))
        assertEquals("Hms", ClockSettings(showSeconds = true).timeSkeleton(true))
    }

    @Test
    fun `the hours block is a literal pattern, so the platform cannot add an am pm marker`() {
        // getBestDateTimePattern(locale, "h") returns `h a`, which put `5 PM` over the minutes.
        assertEquals("hh", ClockSettings(hourFormat = HourFormat.Twelve).hourPattern(false))
        assertEquals("HH", ClockSettings(hourFormat = HourFormat.TwentyFour).hourPattern(false))
    }

    @Test
    fun `the minutes block keeps both digits`() {
        // getBestDateTimePattern(locale, "mm") narrows to `m`.
        assertEquals("mm", MINUTE_PATTERN)
    }

    @Test
    fun `every preset but the custom one names a skeleton`() {
        for (preset in DatePreset.entries) {
            if (preset == DatePreset.Custom) {
                assertNull(preset.name, preset.skeleton)
            } else {
                assertNotNull(preset.name, preset.skeleton)
            }
        }
    }

    @Test
    fun `a preset becomes a skeleton the platform still has to localise`() {
        val settings = ClockSettings(datePreset = DatePreset.Numeric)

        assertEquals(DateSource.Skeleton("ddMMyyyy"), settings.dateSource())
    }

    @Test
    fun `a valid custom pattern is used exactly as it was typed`() {
        val settings = ClockSettings(
            datePreset = DatePreset.Custom,
            customDatePattern = "EEEE '·' d. MMMM",
        )

        assertEquals(DateSource.Pattern("EEEE '·' d. MMMM"), settings.dateSource())
    }

    @Test
    fun `a custom pattern that java time cannot parse falls back rather than throwing`() {
        // Typed a character at a time, so it is invalid most of the time it is being written.
        val settings = ClockSettings(datePreset = DatePreset.Custom, customDatePattern = "EEEE '")

        assertEquals(DateSource.Skeleton(DatePreset.FullWeekday.skeleton!!), settings.dateSource())
    }

    @Test
    fun `an empty custom pattern is rejected, because turning the date off is its own switch`() {
        assertFalse(isValidDatePattern(""))
        assertFalse(isValidDatePattern("   "))
        assertEquals(DatePatternError.Empty, datePatternError(""))
    }

    @Test
    fun `the reason a pattern was rejected is reported, not just that it was`() {
        val error = datePatternError("EEEE bbbb")

        assertTrue(error is DatePatternError.Invalid)
        assertTrue((error as DatePatternError.Invalid).detail.orEmpty().isNotBlank())
    }

    @Test
    fun `the date is off when the user says so and when the face has nowhere to put it`() {
        assertEquals(DateSource.None, ClockSettings(showDate = false).dateSource())

        for (face in ClockFace.entries.filterNot { it.hasDate }) {
            assertEquals(face.name, DateSource.None, ClockSettings(face = face).dateSource())
        }
    }

    @Test
    fun `only the two stacked faces separate hours from minutes`() {
        assertTrue(ClockFace.Split.splitsHoursAndMinutes)
        assertTrue(ClockFace.VerticalDigits.splitsHoursAndMinutes)

        assertFalse(ClockFace.Stacked.splitsHoursAndMinutes)
        assertFalse(ClockFace.Inline.splitsHoursAndMinutes)
        assertFalse(ClockFace.TimeOnly.splitsHoursAndMinutes)
    }

    @Test
    fun `a time scale outside the range is refused at construction`() {
        val tooLarge = runCatching { ClockSettings(timeScale = 4f) }

        assertTrue(tooLarge.exceptionOrNull() is IllegalArgumentException)
    }
}
