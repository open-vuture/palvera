package com.openvuture.palvera.launcher.home

import com.openvuture.palvera.data.NativeWidget
import com.openvuture.palvera.data.WidgetKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LegacyLayoutTest {

    @Test
    fun `nothing stored converts to nothing`() {
        assertNull(LegacyLayout.convert(null, null, null, null))
    }

    @Test
    fun `a free grid keeps its holes as gaps`() {
        val converted = LegacyLayout.convert("FreeGrid", setOf("a@0,0", "b@2,0", "c@1,1"), null, null)!!

        // Three columns (the largest column plus one): a, gap, b / gap, c.
        assertEquals(
            listOf(HomeItem.Icon("a"), null, HomeItem.Icon("b"), null, HomeItem.Icon("c")),
            converted.items,
        )
    }

    @Test
    fun `a widget wall becomes its widgets in row order, then the rail`() {
        val converted = LegacyLayout.convert(
            preset = "WidgetWall",
            freeIcons = setOf("x@3,3"),
            railIcons = setOf("r2@0,1", "r1@0,0"),
            widgets = setOf("app:7@2,2,1,0,100", "native:Clock@0,2,0,0,100"),
        )!!

        assertEquals(
            listOf(
                HomeItem.Widget(WidgetKind.Native(NativeWidget.Clock), 4, 2, false, false, 1f),
                HomeItem.Widget(WidgetKind.App(7), 4, 2, true, false, 1f),
                HomeItem.Icon("r1"),
                HomeItem.Icon("r2"),
            ),
            converted.items,
        )
    }

    @Test
    fun `no preset stored means the old default, the widget wall`() {
        val converted = LegacyLayout.convert(null, null, setOf("r@0,0"), null)!!

        assertEquals(listOf(HomeItem.Icon("r")), converted.items)
    }

    @Test
    fun `damaged entries are skipped`() {
        val converted = LegacyLayout.convert("FreeGrid", setOf("a@0,0", "broken", "b@x,1"), null, null)!!

        assertEquals(listOf(HomeItem.Icon("a")), converted.items)
    }

    @Test
    fun `an app placed twice keeps its first place`() {
        val free = LegacyLayout.convert("FreeGrid", setOf("a@1,0", "a@0,1", "b@0,0"), null, null)!!
        val rail = LegacyLayout.convert("WidgetWall", null, setOf("r@0,2", "r@0,0", "s@0,1"), null)!!

        assertEquals(listOf(HomeItem.Icon("b"), HomeItem.Icon("a")), free.items)
        assertEquals(listOf(HomeItem.Icon("r"), HomeItem.Icon("s")), rail.items)
    }

    @Test
    fun `the five-field widget format carries its image scale`() {
        val converted = LegacyLayout.convert("WidgetWall", null, null, setOf("native:Clock@0,3,1,1,150"))!!

        assertEquals(
            listOf(HomeItem.Widget(WidgetKind.Native(NativeWidget.Clock), 4, 3, true, true, 1.5f)),
            converted.items,
        )
    }

    @Test
    fun `the six-field widget format reads its row and height and drops column and width`() {
        // kind@column,row,width,height,background,border
        val converted = LegacyLayout.convert(
            preset = "WidgetWall",
            freeIcons = null,
            railIcons = null,
            widgets = setOf("native:Clock@1,4,3,2,0,1", "app:7@0,0,4,3,1,0"),
        )!!

        assertEquals(
            listOf(
                HomeItem.Widget(WidgetKind.App(7), 4, 3, true, false, 1f),
                HomeItem.Widget(WidgetKind.Native(NativeWidget.Clock), 4, 2, false, true, 1f),
            ),
            converted.items,
        )
    }
}
