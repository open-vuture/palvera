package com.openvuture.palvera.launcher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Icon source as one stored string; the prefix lets packs share the old field without migration. */
class IconSourceTest {

    @Test
    fun `a bare component key is still another app's icon`() {
        val stored = "com.example/com.example.Main"
        assertEquals(IconSource.BorrowedApp(stored), IconSource.decode(stored))
    }

    @Test
    fun `a pack drawable survives a round trip`() {
        val source = IconSource.PackDrawable("com.pack.icons", "calendar_alt")
        assertEquals(source, IconSource.decode(source.encode()))
    }

    @Test
    fun `a borrowed app survives a round trip`() {
        val source = IconSource.BorrowedApp("com.example/com.example.Main")
        assertEquals(source, IconSource.decode(source.encode()))
    }

    @Test
    fun `nothing stored is nothing chosen`() {
        assertNull(IconSource.decode(null))
        assertNull(IconSource.decode(""))
    }

    @Test
    fun `a half-written pack entry is dropped rather than guessed at`() {
        assertNull(IconSource.decode("pack:"))
        assertNull(IconSource.decode("pack:com.pack.icons"))
        assertNull(IconSource.decode("pack:com.pack.icons/"))
    }

    @Test
    fun `a pack package containing a slash keeps the last part as the drawable`() {
        // The last separator wins: a component key itself contains one.
        val source = IconSource.decode("pack:com.pack/icons/moon")
        assertEquals(IconSource.PackDrawable("com.pack/icons", "moon"), source)
    }
}
