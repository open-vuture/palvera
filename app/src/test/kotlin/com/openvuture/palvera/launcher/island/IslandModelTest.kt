package com.openvuture.palvera.launcher.island

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IslandModelTest {

    @Test
    fun `nothing at all is hidden`() {
        assertEquals(IslandState.Hidden, IslandModel().toState())
    }

    @Test
    fun `the first page to arrive is shown`() {
        val model = IslandModel().accept(IslandSourceKind.Media, standing(IslandSourceKind.Media, "track"))

        assertEquals("track", model.showing?.key)
    }

    @Test
    fun `a new page never takes over the one on show`() {
        val model = IslandModel()
            .accept(IslandSourceKind.Media, standing(IslandSourceKind.Media, "track"))
            .acceptNotifications(listOf(notification("chat", posted = "m1")))

        assertEquals("track", model.showing?.key)
        assertEquals(2, model.pages.size)
    }

    @Test
    fun `a new page counts as an arrival so the line runs`() {
        val before = IslandModel().accept(IslandSourceKind.Media, standing(IslandSourceKind.Media, "track"))
        val after = before.acceptNotifications(listOf(notification("chat", posted = "m1")))

        assertEquals(before.arrivals + 1, after.arrivals)
    }

    @Test
    fun `a new message from an app already there renews its page and counts as an arrival`() {
        val before = IslandModel().acceptNotifications(listOf(notification("chat", posted = "m1")))
        val after = before.acceptNotifications(listOf(notification("chat", posted = "m2", at = 5L)))

        assertEquals(1, after.pages.size)
        assertEquals(before.arrivals + 1, after.arrivals)
    }

    @Test
    fun `pages run player, alarm, charging, then notifications in arrival order`() {
        val model = IslandModel()
            .acceptNotifications(listOf(notification("chat", posted = "m1"), notification("mail", posted = "e1")))
            .accept(IslandSourceKind.Charging, standing(IslandSourceKind.Charging, "battery"))
            .accept(IslandSourceKind.Media, standing(IslandSourceKind.Media, "track"))

        assertEquals(listOf("track", "battery", "chat", "mail"), model.pages.map { it.key })
    }

    @Test
    fun `turning moves one page and stops at the ends`() {
        val model = threePages()

        val second = model.turned(1)
        assertEquals("chat", second.showing?.key)
        assertEquals("mail", second.turned(1).showing?.key)
        assertEquals("mail", second.turned(1).turned(1).showing?.key)
        assertEquals("track", model.turned(-1).showing?.key)
    }

    @Test
    fun `turning keeps an open panel open`() {
        val model = threePages().toggled().turned(1)

        assertTrue(model.expanded)
        assertEquals(IslandState.Expanded(model.showing!!, 1, 3, 0L), model.toState())
    }

    @Test
    fun `a page that leaves hands over to the one now in its place`() {
        val onChat = threePages().turned(1)
        val chatGone = onChat.acceptNotifications(listOf(notification("mail", posted = "e1")))

        assertEquals("mail", chatGone.showing?.key)
    }

    @Test
    fun `the last page leaving hands over to the one before it`() {
        val onMail = threePages().turned(2)
        val mailGone = onMail.acceptNotifications(listOf(notification("chat", posted = "m1")))

        assertEquals("chat", mailGone.showing?.key)
    }

    @Test
    fun `a notification swiped up goes until a new one comes from that app`() {
        val open = threePages().turned(1).toggled()
        val swiped = open.swipedAway("chat")

        assertFalse(swiped.pages.any { it.key == "chat" })
        assertFalse(swiped.expanded)

        val sameAgain = swiped.acceptNotifications(listOf(notification("chat", posted = "m1"), notification("mail", posted = "e1")))
        assertFalse(sameAgain.pages.any { it.key == "chat" })

        // Messengers repost under the same platform key; a later post time is what makes it new.
        val newMessage = swiped.acceptNotifications(listOf(notification("chat", posted = "m1", at = 9L), notification("mail", posted = "e1")))
        assertTrue(newMessage.pages.any { it.key == "chat" })
    }

    @Test
    fun `a standing page swiped up is muted until unlock`() {
        val open = threePages().toggled()
        val swiped = open.swipedAway("track")

        assertFalse(swiped.pages.any { it.key == "track" })
        assertTrue(swiped.unmuted().pages.any { it.key == "track" })
    }

    @Test
    fun `swiping a page that is no longer on show does nothing`() {
        val open = threePages().toggled()

        assertEquals(open, open.swipedAway("mail"))
    }

    @Test
    fun `a passing notice from a standing source takes its page away`() {
        val charging = IslandModel().accept(IslandSourceKind.Charging, standing(IslandSourceKind.Charging, "battery"))
        val unplugged = charging.accept(
            IslandSourceKind.Charging,
            standing(IslandSourceKind.Charging, "battery").copy(presence = IslandPresence.Passing),
        )

        assertNull(unplugged.showing)
        assertEquals(IslandState.Hidden, unplugged.toState())
    }

    @Test
    fun `an open panel whose page leaves closes`() {
        val open = IslandModel().accept(IslandSourceKind.Media, standing(IslandSourceKind.Media, "track")).toggled()
        val withNews = open.acceptNotifications(listOf(notification("chat", posted = "m1")))
        val trackGone = withNews.accept(IslandSourceKind.Media, null)

        assertFalse(trackGone.expanded)
        assertEquals("chat", trackGone.showing?.key)
    }

    @Test
    fun `a source switched off takes its pages with it`() {
        val model = threePages().retaining(setOf(IslandSourceKind.Media))

        assertEquals(listOf("track"), model.pages.map { it.key })
    }

    @Test
    fun `an app falling back to an older notification is no arrival`() {
        val newer = IslandModel().acceptNotifications(listOf(notification("chat", posted = "m2", at = 9L)))
        val older = newer.acceptNotifications(listOf(notification("chat", posted = "m1", at = 3L)))

        assertEquals(newer.arrivals, older.arrivals)
    }

    @Test
    fun `a page back from a mute is no arrival`() {
        val muted = threePages().toggled().swipedAway("track")

        assertEquals(muted.arrivals, muted.unmuted().arrivals)
    }

    private fun threePages() = IslandModel()
        .accept(IslandSourceKind.Media, standing(IslandSourceKind.Media, "track"))
        .acceptNotifications(listOf(notification("chat", posted = "m1"), notification("mail", posted = "e1")))

    private fun standing(source: IslandSourceKind, key: String) = IslandEvent(
        source = source,
        key = key,
        presence = IslandPresence.Standing,
        content = IslandContent.Charging(percent = 50, isCharging = true, isFull = false),
    )

    private fun notification(app: String, posted: String, at: Long = 0L) = IslandEvent(
        source = IslandSourceKind.Notification,
        key = app,
        presence = IslandPresence.Standing,
        content = IslandContent.Notification(
            postedKey = posted,
            postedAt = at,
            packageName = app,
            appLabel = app,
            title = "Hello",
            text = "",
            icon = null,
            open = null,
        ),
    )
}
