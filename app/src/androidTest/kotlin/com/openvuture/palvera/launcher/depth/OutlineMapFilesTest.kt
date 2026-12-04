package com.openvuture.palvera.launcher.depth

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.openvuture.palvera.launcher.outline.TransitionMaps
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class OutlineMapFilesTest {

    @Test
    fun maps_read_back_bit_for_bit() {
        val dir = File(InstrumentationRegistry.getInstrumentation().targetContext.cacheDir, "outline-test").apply { deleteRecursively(); mkdirs() }
        val files = OutlineMapFiles(dir)
        val w = 7; val h = 5
        val field = IntArray(w * h) { (0xFF shl 24) or (it * 37 and 0xFFFFFF) }
        val order = IntArray(w * h) { (0xFF shl 24) or (it * 911 and 0xFFFF) }
        assertNull(files.read("k"))
        files.write("k", TransitionMaps(w, h, field, order, 0.25f, 0.75f))
        val stored = files.read("k")!!
        val back = IntArray(w * h)
        stored.field.getPixels(back, 0, w, 0, 0, w, h); assertArrayEquals(field, back)
        stored.order.getPixels(back, 0, w, 0, 0, w, h); assertArrayEquals(order, back)
        assertEquals(0.25f, stored.centerX, 1e-6f)
        assertEquals(0.75f, stored.centerY, 1e-6f)
        stored.recycle()
    }
}
