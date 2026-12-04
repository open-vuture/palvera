package com.openvuture.palvera.launcher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Parsing an `appfilter.xml` component; no spec exists, so this must be forgiving. */
class IconPackFilterTest {

    @Test
    fun `the shape every pack writes`() {
        assertEquals(
            "com.example/com.example.MainActivity",
            componentKeyOf("ComponentInfo{com.example/com.example.MainActivity}"),
        )
    }

    @Test
    fun `a bare pair is read too`() {
        assertEquals(
            "com.example/com.example.MainActivity",
            componentKeyOf("com.example/com.example.MainActivity"),
        )
    }

    @Test
    fun `an activity abbreviated to its own package is expanded`() {
        // `.Main` is an activity in the app's own package; launcher keys are fully qualified.
        assertEquals(
            "com.example/com.example.Main",
            componentKeyOf("ComponentInfo{com.example/.Main}"),
        )
    }

    @Test
    fun `the launcher's own key drops the profile before a pack sees it`() {
        // Keys carry a profile serial packs never use; looking up with it matched nothing at all.
        assertEquals(
            "com.example/com.example.Main",
            packKeyOf("com.example/com.example.Main@0"),
        )
        assertEquals(
            "com.example/com.example.Main",
            packKeyOf("com.example/com.example.Main@1234567890"),
        )
    }

    @Test
    fun `a key with no profile on it is left alone`() {
        assertEquals("com.example/com.example.Main", packKeyOf("com.example/com.example.Main"))
    }

    @Test
    fun `entries that name no activity are dropped`() {
        assertNull(componentKeyOf("ComponentInfo{com.example}"))
        assertNull(componentKeyOf("com.example"))
        assertNull(componentKeyOf(""))
        assertNull(componentKeyOf("ComponentInfo{/com.example.Main}"))
        assertNull(componentKeyOf("ComponentInfo{com.example/}"))
    }
}
