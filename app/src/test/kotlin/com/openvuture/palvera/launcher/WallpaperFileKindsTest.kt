package com.openvuture.palvera.launcher

import com.openvuture.palvera.data.WallpaperKind
import org.junit.Assert.assertEquals
import org.junit.Test

class WallpaperFileKindsTest {

    @Test
    fun `pictures and videos are told apart by extension, in any case`() {
        assertEquals(WallpaperKind.Static, WallpaperFileKinds.kindOf("Sea.JPG"))
        assertEquals(WallpaperKind.Live, WallpaperFileKinds.kindOf("Waves.WEBM"))
        assertEquals(WallpaperKind.Live, WallpaperFileKinds.kindOf("Waves.mp4"))
    }

    @Test
    fun `other files, hidden files and names with a line break are neither`() {
        assertEquals(null, WallpaperFileKinds.kindOf("Waves.mkv"))
        assertEquals(null, WallpaperFileKinds.kindOf("Inter.ttf"))
        assertEquals(null, WallpaperFileKinds.kindOf(".pending-sea.jpg"))
        assertEquals(null, WallpaperFileKinds.kindOf("two\nlines.jpg"))
    }
}
