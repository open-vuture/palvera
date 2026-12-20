package com.openvuture.palvera.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GestureBindingTest {

    @Test
    fun `a plain action survives a round trip`() {
        val binding = GestureBinding(GestureAction.OpenSearch)
        assertEquals(binding, GestureBinding.decode(binding.encode(), GestureBinding()))
    }

    @Test
    fun `an app binding keeps its component key`() {
        val binding = GestureBinding(GestureAction.OpenApp, "com.example/.Main@0")
        assertEquals(binding, GestureBinding.decode(binding.encode(), GestureBinding()))
    }

    @Test
    fun `a component key containing a slash and an at sign survives`() {
        // The stored form separates on the first bar only, and a component key has none.
        val binding = GestureBinding(GestureAction.OpenApp, "a.b.c/a.b.c.MainActivity@10")
        assertEquals("OpenApp|a.b.c/a.b.c.MainActivity@10", binding.encode())
        assertEquals(binding, GestureBinding.decode(binding.encode(), GestureBinding()))
    }

    @Test
    fun `nothing stored falls back`() {
        val fallback = GestureBinding(GestureAction.OpenAppList)
        assertEquals(fallback, GestureBinding.decode(null, fallback))
        assertEquals(fallback, GestureBinding.decode("", fallback))
    }

    @Test
    fun `an action name from another build falls back rather than crashing`() {
        val fallback = GestureBinding(GestureAction.OpenAppList)
        assertEquals(fallback, GestureBinding.decode("LockTheScreen", fallback))
    }

    @Test
    fun `an app binding with no app is incomplete`() {
        assertFalse(GestureBinding(GestureAction.OpenApp).isComplete)
        assertFalse(GestureBinding(GestureAction.OpenApp, "").isComplete)
        assertTrue(GestureBinding(GestureAction.OpenApp, "a/b@0").isComplete)
    }

    @Test
    fun `every action without an app or a length is complete on its own`() {
        GestureAction.entries
            .filterNot { it == GestureAction.OpenApp || it == GestureAction.StartTimer }
            .forEach { assertTrue(it.name, GestureBinding(it).isComplete) }
    }

    @Test
    fun `a timer binding keeps its minutes through storage`() {
        val binding = GestureBinding(GestureAction.StartTimer, timerMinutes = 15)

        assertEquals("StartTimer|15", binding.encode())
        assertEquals(binding, GestureBinding.decode(binding.encode(), GestureBinding()))
    }

    @Test
    fun `a timer without a length is not complete`() {
        assertEquals(false, GestureBinding(GestureAction.StartTimer).isComplete)
        assertEquals(false, GestureBinding.decode("StartTimer|x", GestureBinding()).isComplete)
    }
}
