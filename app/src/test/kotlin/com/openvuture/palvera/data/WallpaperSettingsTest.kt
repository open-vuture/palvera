package com.openvuture.palvera.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** Hand-fitted shapes must survive updates; missing files must not stop the slideshow. */
class WallpaperSettingsTest {

    private fun entry(id: String, fit: WallpaperFit = WallpaperFit.Fill) =
        WallpaperEntry(id = id, fit = fit)

    @Test
    fun `an entry survives a round trip through storage`() {
        val original = WallpaperEntry(
            id = "abc123",
            fit = WallpaperFit.Fit,
            zoom = 1.4f,
            offsetX = -0.5f,
            offsetY = 0.25f,
        )

        val (position, decoded) = WallpaperEntry.decodePositioned(original.encode(3))!!

        assertEquals(3, position)
        assertEquals(original.id, decoded.id)
        assertEquals(original.fit, decoded.fit)
        assertEquals(original.zoom, decoded.zoom, 0.01f)
        assertEquals(original.offsetX, decoded.offsetX, 0.01f)
        assertEquals(original.offsetY, decoded.offsetY, 0.01f)
    }

    @Test
    fun `the library keeps its order, which a preference set does not`() {
        val settings = WallpaperSettings(entries = listOf(entry("a"), entry("b"), entry("c")))

        val decoded = WallpaperSettings.decode(settings.encode())

        assertEquals(listOf("a", "b", "c"), decoded.map { it.id })
    }

    @Test
    fun `junk entries are dropped one at a time, not by losing the library`() {
        val stored = setOf(
            "0|good@Fill,100,0,0",
            "not a number|bad@Fill,100,0,0",
            "1|missing-fields@Fill,100",
            "2|unknown-fit@Diagonal,100,0,0",
            "3|alsogood@Fit,150,-50,0",
        )

        assertEquals(listOf("good", "alsogood"), WallpaperSettings.decode(stored).map { it.id })
    }

    @Test
    fun `a stored value outside its range is clamped rather than losing the picture`() {
        val decoded = WallpaperEntry.decodePositioned("0|x@Fill,900,-400,400")!!.second

        assertEquals(WallpaperEntry.MAX_ZOOM, decoded.zoom, 0.01f)
        assertEquals(-1f, decoded.offsetX, 0.01f)
        assertEquals(1f, decoded.offsetY, 0.01f)
    }

    @Test
    fun `an id carrying a separator is refused, because it would not decode back`() {
        for (id in listOf("a@b", "a,b", "a|b", "")) {
            val attempt = runCatching { WallpaperEntry(id = id) }
            assertTrue(id, attempt.exceptionOrNull() is IllegalArgumentException)
        }
    }

    @Test
    fun `the sequential rotation wraps`() {
        val settings = WallpaperSettings(
            entries = listOf(entry("a"), entry("b"), entry("c")),
            currentId = "c",
        )

        assertEquals("a", settings.advanced(WallpaperOrientation.Portrait, canPlayVideo = false).currentId)
    }

    @Test
    fun `an unknown current picture starts the sequence rather than skipping to the second`() {
        val settings = WallpaperSettings(
            entries = listOf(entry("a"), entry("b")),
            currentId = "gone",
        )

        assertEquals("a", settings.advanced(WallpaperOrientation.Portrait, canPlayVideo = false).currentId)
    }

    @Test
    fun `shuffle never hands back the picture already showing`() {
        val settings = WallpaperSettings(
            entries = listOf(entry("a"), entry("b"), entry("c")),
            currentId = "b",
            shuffle = true,
        )

        // A shuffle that repeats looks like a stopped slideshow, so every seed has to move.
        for (seed in 0 until 200) {
            assertNotEquals(seed.toString(), "b", settings.advanced(WallpaperOrientation.Portrait, canPlayVideo = false, Random(seed)).currentId)
        }
    }

    private fun sided(id: String, orientation: WallpaperOrientation) = WallpaperEntry(id = id, orientation = orientation)

    private val turning = WallpaperSettings(
        entries = listOf(
            sided("p1", WallpaperOrientation.Portrait),
            sided("l1", WallpaperOrientation.Landscape),
            sided("l2", WallpaperOrientation.Landscape),
            sided("l3", WallpaperOrientation.Landscape),
        ),
        currentId = "p1",
        landscapeId = "l2",
        trigger = SlideshowTrigger.OnHomeReturn,
        newOnTurn = true,
    )

    @Test
    fun `a turn picks the other side's next picture at random, never the current one`() {
        val picked = (0 until 200).map { seed ->
            turning.pickedForNextTurn(WallpaperOrientation.Portrait, canPlayVideo = false, Random(seed))!!
        }

        picked.forEach {
            assertNotEquals("l2", it.landscapeId)
            assertEquals("p1", it.currentId)
            assertEquals(turning.lastChangedAt, it.lastChangedAt)
        }
        assertEquals(setOf("l1", "l3"), picked.map { it.landscapeId }.toSet())
    }

    @Test
    fun `a turn picks nothing when the switch or the slideshow is off`() {
        assertNull(turning.copy(newOnTurn = false).pickedForNextTurn(WallpaperOrientation.Portrait, canPlayVideo = false))
        assertNull(turning.copy(trigger = SlideshowTrigger.Off).pickedForNextTurn(WallpaperOrientation.Portrait, canPlayVideo = false))
    }

    @Test
    fun `a turn picks nothing when the other side has no second picture`() {
        // Arrived in landscape: portrait has only p1, which is already its choice.
        assertNull(turning.pickedForNextTurn(WallpaperOrientation.Landscape, canPlayVideo = false))
    }

    @Test
    fun `every picture comes up once before any comes up again`() {
        val many = WallpaperSettings(
            entries = (1..7).map { sided("p$it", WallpaperOrientation.Portrait) } + (1..5).map { sided("l$it", WallpaperOrientation.Landscape) },
            currentId = "p1",
            landscapeId = "l1",
            trigger = SlideshowTrigger.Interval,
            shuffle = true,
            newOnTurn = true,
        )
        for (seed in 0 until 50) {
            val random = Random(seed)
            // Shuffle: six steps show p2..p7, each once.
            var shuffled = many
            val portraitSeen = (1..6).map {
                shuffled = shuffled.advanced(WallpaperOrientation.Portrait, canPlayVideo = false, random)
                shuffled.currentId
            }
            assertEquals(seed.toString(), (2..7).map { "p$it" }.toSet(), portraitSeen.toSet())

            // Turn picks: four picks show l2..l5, each once, then the round starts over without a repeat.
            var turned = many
            val landscapeSeen = (1..4).map {
                turned = turned.pickedForNextTurn(WallpaperOrientation.Portrait, canPlayVideo = false, random)!!
                turned.landscapeId
            }
            assertEquals(seed.toString(), (2..5).map { "l$it" }.toSet(), landscapeSeen.toSet())
            val next = turned.pickedForNextTurn(WallpaperOrientation.Portrait, canPlayVideo = false, random)!!
            assertNotEquals(seed.toString(), turned.landscapeId, next.landscapeId)
        }
    }

    @Test
    fun `a side left without a choice is not given one`() {
        assertNull(turning.copy(landscapeId = null).pickedForNextTurn(WallpaperOrientation.Portrait, canPlayVideo = false))
    }

    @Test
    fun `a side without its own picture keeps the borrowed one`() {
        // Portrait shows the landscape choice, so changing it would swap the picture under the eye.
        val borrowed = turning.copy(currentId = null)
        assertNull(borrowed.pickedForNextTurn(WallpaperOrientation.Portrait, canPlayVideo = false))
    }

    @Test
    fun `one picture stays put, whatever the trigger says`() {
        val single = WallpaperSettings(entries = listOf(entry("a")), currentId = "a", shuffle = true)

        assertEquals("a", single.advanced(WallpaperOrientation.Portrait, canPlayVideo = false).currentId)
        assertFalse(single.isSlideshow)
    }

    @Test
    fun `removing the picture on the wall moves to another one`() {
        val settings = WallpaperSettings(
            entries = listOf(entry("a"), entry("b")),
            currentId = "b",
        )

        val after = settings.without("b")

        assertEquals(listOf("a"), after.entries.map { it.id })
        assertEquals("a", after.currentId)
    }

    @Test
    fun `emptying the library leaves nothing on the wall rather than a dangling id`() {
        val settings = WallpaperSettings(entries = listOf(entry("a")), currentId = "a")

        assertNull(settings.without("a").currentId)
    }

    @Test
    fun `adding the same id again refits it instead of duplicating it`() {
        val settings = WallpaperSettings(entries = listOf(entry("a", WallpaperFit.Fill)))

        val after = settings.withEntry(entry("a", WallpaperFit.Stretch))

        assertEquals(1, after.entries.size)
        assertEquals(WallpaperFit.Stretch, after.entries.single().fit)
    }

    @Test
    fun `the library has no cap`() {
        val many = WallpaperSettings(entries = (0 until 500).map { entry("p$it") })

        assertEquals(501, many.withEntry(entry("one-more")).entries.size)
    }

    @Test
    fun `an interval is only due once its own time has passed`() {
        val settings = WallpaperSettings(
            trigger = SlideshowTrigger.Interval,
            interval = SlideshowInterval.Hourly,
            lastChangedAt = 1_000_000L,
        )

        assertFalse(settings.isDue(1_000_000L + SlideshowInterval.Hourly.millis - 1))
        assertTrue(settings.isDue(1_000_000L + SlideshowInterval.Hourly.millis))
    }

    @Test
    fun `nothing is ever due while the slideshow is off`() {
        val off = WallpaperSettings(trigger = SlideshowTrigger.Off, lastChangedAt = 0L)

        assertFalse(off.isDue(Long.MAX_VALUE))
    }

    @Test
    fun `the alarm is counted from the last change, not from now`() {
        // Rescheduling on every home visit must not push the alarm past every visit.
        val period = SlideshowInterval.Hourly.millis
        val settings = WallpaperSettings(
            trigger = SlideshowTrigger.Interval,
            interval = SlideshowInterval.Hourly,
            lastChangedAt = 1_000_000L,
        )

        // Coming home a minute later must not move the alarm.
        val cameHomeAt = 1_000_000L + 60_000L
        assertEquals(1_000_000L + period, settings.nextAlarmAt(cameHomeAt, minLead = 5_000L))
    }

    @Test
    fun `an overdue alarm gets a lead rather than a time already past`() {
        val settings = WallpaperSettings(
            trigger = SlideshowTrigger.Interval,
            interval = SlideshowInterval.Hourly,
            lastChangedAt = 0L,
        )
        val now = 10_000_000L

        assertEquals(now + 5_000L, settings.nextAlarmAt(now, minLead = 5_000L))
    }

    @Test
    fun `our own restart after a change does not count as coming home`() {
        // Applying a wallpaper restarts the activity; one visit must not cause a run of changes.
        val settings = WallpaperSettings(
            trigger = SlideshowTrigger.OnHomeReturn,
            lastChangedAt = 1_000_000L,
        )

        assertFalse(settings.shouldAdvanceOnReturn(1_000_500L, selfRestartWindow = 3_000L))
        assertTrue(settings.shouldAdvanceOnReturn(1_004_000L, selfRestartWindow = 3_000L))
    }

    @Test
    fun `coming home changes nothing on the other triggers`() {
        val interval = WallpaperSettings(trigger = SlideshowTrigger.Interval, lastChangedAt = 0L)
        val off = WallpaperSettings(trigger = SlideshowTrigger.Off, lastChangedAt = 0L)

        assertFalse(interval.shouldAdvanceOnReturn(Long.MAX_VALUE, selfRestartWindow = 3_000L))
        assertFalse(off.shouldAdvanceOnReturn(Long.MAX_VALUE, selfRestartWindow = 3_000L))
    }

    @Test
    fun `the depth effect follows the picture on the home screen, not one set for the lock screen`() {
        val home = WallpaperEntry("home")
        val lock = WallpaperEntry("lock")
        val settings = WallpaperSettings(
            entries = listOf(home, lock),
            currentId = "lock",
            target = WallpaperTarget.Lock,
            homeEntryId = "home",
        )
        assertEquals(home, settings.onHome)
    }

    @Test
    fun `a home picture removed from the library is no home picture`() {
        val settings = WallpaperSettings(entries = listOf(WallpaperEntry("b")), currentId = "b", homeEntryId = "gone")
        assertNull(settings.onHome)
    }

    @Test
    fun `the per-picture depth switch survives, and the older four-field format reads as on`() {
        val off = WallpaperEntry("pic", depth = false)
        assertEquals(off, WallpaperEntry.decodePositioned(off.encode(0))?.second)
        assertEquals(true, WallpaperEntry.decodePositioned("0|pic@Fill,100,0,0")?.second?.depth)
    }

    @Test
    fun `an entry keeps its orientation and kind, and the five-field format reads as a portrait picture`() {
        val video = WallpaperEntry("clip", orientation = WallpaperOrientation.Landscape, kind = WallpaperKind.Live)
        assertEquals(video, WallpaperEntry.decodePositioned(video.encode(0))?.second)
        val old = WallpaperEntry.decodePositioned("0|pic@Fill,100,0,0,1")?.second
        assertEquals(WallpaperOrientation.Portrait, old?.orientation)
        assertEquals(WallpaperKind.Static, old?.kind)
        assertNull(WallpaperEntry.decodePositioned("0|pic@Fill,100,0,0,1,Sideways,Static"))
    }

    @Test
    fun `each orientation keeps its own choice`() {
        val portrait = WallpaperEntry("p")
        val landscape = WallpaperEntry("l", orientation = WallpaperOrientation.Landscape)
        val settings = WallpaperSettings(entries = listOf(portrait, landscape), currentId = "p")
            .withCurrent(landscape)

        assertEquals(portrait, settings.currentFor(WallpaperOrientation.Portrait))
        assertEquals(landscape, settings.currentFor(WallpaperOrientation.Landscape))
    }

    @Test
    fun `a choice of the other orientation is no choice for this one`() {
        val settings = WallpaperSettings(entries = listOf(WallpaperEntry("p")), landscapeId = "p")
        assertNull(settings.currentFor(WallpaperOrientation.Landscape))
    }

    @Test
    fun `the slideshow turns through one orientation and leaves the other alone`() {
        val settings = WallpaperSettings(
            entries = listOf(
                WallpaperEntry("p1"),
                WallpaperEntry("l1", orientation = WallpaperOrientation.Landscape),
                WallpaperEntry("p2"),
                WallpaperEntry("l2", orientation = WallpaperOrientation.Landscape),
            ),
            currentId = "p1",
            landscapeId = "l1",
        )
        val advanced = settings.advanced(WallpaperOrientation.Landscape, canPlayVideo = false)
        assertEquals("l2", advanced.landscapeId)
        assertEquals("p1", advanced.currentId)
    }

    @Test
    fun `videos join the slideshow only when included and playable`() {
        val settings = WallpaperSettings(
            entries = listOf(WallpaperEntry("a"), WallpaperEntry("clip", kind = WallpaperKind.Live), WallpaperEntry("b")),
            currentId = "a",
        )
        assertEquals("b", settings.advanced(WallpaperOrientation.Portrait, canPlayVideo = true).currentId)
        val included = settings.copy(includeLive = true)
        assertEquals("b", included.advanced(WallpaperOrientation.Portrait, canPlayVideo = false).currentId)
        assertEquals("clip", included.advanced(WallpaperOrientation.Portrait, canPlayVideo = true).currentId)
    }

    @Test
    fun `a video left out of the slideshow is moved off even with one picture to go to`() {
        val settings = WallpaperSettings(
            entries = listOf(WallpaperEntry("clip", kind = WallpaperKind.Live), WallpaperEntry("a")),
            currentId = "clip",
        )
        assertEquals("a", settings.advanced(WallpaperOrientation.Portrait, canPlayVideo = false).currentId)
    }

    @Test
    fun `removing the landscape choice moves to another landscape picture, never a portrait one`() {
        val settings = WallpaperSettings(
            entries = listOf(
                WallpaperEntry("p"),
                WallpaperEntry("l1", orientation = WallpaperOrientation.Landscape),
                WallpaperEntry("l2", orientation = WallpaperOrientation.Landscape),
            ),
            currentId = "p",
            landscapeId = "l1",
        ).without("l1")
        assertEquals("l2", settings.landscapeId)
        assertEquals("p", settings.currentId)
    }
}
