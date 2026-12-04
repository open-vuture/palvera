package com.openvuture.palvera.launcher.home

import com.openvuture.palvera.data.ClockFace
import com.openvuture.palvera.data.NativeWidget
import com.openvuture.palvera.data.WidgetKind
import org.junit.Assert.assertEquals
import org.junit.Test

class WidgetFrameTest {

    private val app = WidgetKind.App(7)

    @Test
    fun `an app widget's plate survives encoding`() {
        val widget = HomeItem.Widget(app, 4, 2, showBorder = false, backgroundOpacity = 0.6f)
        assertEquals(widget, HomeItem.decode(widget.encode()))
    }

    @Test
    fun `a widget stored with a plate colour and hue keeps its frame and opacity`() {
        val old = HomeItem.decode("w|4,2,1,0,100,60,3,210|${app.encode()}") as HomeItem.Widget
        assertEquals(HomeItem.Widget(app, 4, 2, showBackground = true, showBorder = false, backgroundOpacity = 0.6f), old)
    }

    @Test
    fun `a widget stored before backgrounds had an opacity reads as opaque`() {
        val old = HomeItem.decode("w|4,2,1,0,100|${app.encode()}") as HomeItem.Widget
        assertEquals(1f, old.backgroundOpacity)
    }

    @Test
    fun `a native widget stored with a plate colour, hue and a look keeps its look`() {
        val clock = WidgetKind.Native(NativeWidget.Clock)
        val old = HomeItem.decode("w|16,8,1,1,100,60,2,0|${clock.encode()}|face=Split") as HomeItem.Widget
        assertEquals(clock, old.kind)
        assertEquals(ClockFace.Split, old.look?.clock?.face)
        assertEquals(0.6f, old.backgroundOpacity)
    }

    @Test
    fun `a half cell from a guide survives encoding`() {
        val widget = HomeItem.Widget(app, 5, 3, halfCellRight = true, halfCellDown = false)
        assertEquals(widget, HomeItem.decode(widget.encode()))
        val down = widget.copy(halfCellRight = false, halfCellDown = true)
        assertEquals(down, HomeItem.decode(down.encode()))
    }

    @Test
    fun `a widget stored before half cells sits on whole cells`() {
        val old = HomeItem.decode("w|4,2,1,0,100,60|${app.encode()}") as HomeItem.Widget
        assertEquals(false, old.halfCellRight)
        assertEquals(false, old.halfCellDown)
    }

    @Test
    fun `a widget without a half cell is stored in the six-field form older builds read`() {
        val fields = HomeItem.Widget(app, 4, 2).encode().split('|')[1].split(',')
        assertEquals(6, fields.size)
    }
}
