package com.openvuture.palvera.data

import com.openvuture.palvera.launcher.home.HomeItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WidgetLookTest {

    private val look = WidgetLook(
        clock = ClockSettings(
            face = ClockFace.Split,
            showSeconds = true,
            customDatePattern = "EEEE; d=MMMM|x",
            tap = GestureBinding(GestureAction.OpenApp, "com.example/.Main@0"),
            doubleTap = GestureBinding(GestureAction.OpenSearch),
        ),
        fonts = WidgetFonts(figure = FontChoice.Builtin(ClockFont.Syne), label = FontChoice.Uploaded("abc")),
        inks = mapOf(WidgetPart.Minutes to WidgetInk.Soft, WidgetPart.Date to WidgetInk.Dark),
        background = WidgetBackground(BackgroundStyle.Border, WidgetInk.Light, opacity = 0.4f, blur = 0.75f),
        alignment = ClockAlignment.Start,
        showLabels = false,
    )

    @Test
    fun `a look survives storing, separators in its values included`() {
        assertEquals(look, WidgetLook.decode(look.encode()))
    }

    @Test
    fun `a widget keeps its look on the grid, and an app widget has none`() {
        val clock = HomeItem.Widget(WidgetKind.Native(NativeWidget.Clock), 16, 8, look = look)
        val app = HomeItem.Widget(WidgetKind.App(7), 8, 8)

        assertEquals(clock, HomeItem.decode(clock.encode()))
        assertNull((HomeItem.decode(app.encode()) as HomeItem.Widget).look)
    }

    @Test
    fun `junk in a stored look costs that field only`() {
        val read = WidgetLook.decode("face=Nope;seconds=maybe;ink.Hours=Light;ink.Bogus=Accent")

        assertEquals(ClockFace.Stacked, read.clock.face)
        assertEquals(false, read.clock.showSeconds)
        assertEquals(mapOf(WidgetPart.Hours to WidgetInk.Light), read.inks)
    }

    @Test
    fun `the old shared accent becomes the colours it drew`() {
        val fonts = WidgetFonts()
        val date = WidgetLook.fromShared(ClockSettings(accent = ClockAccent.Date), PosterType.Condensed, fonts)
        val none = WidgetLook.fromShared(ClockSettings(accent = ClockAccent.None), PosterType.Condensed, fonts)

        assertEquals(WidgetInk.Accent, date.inkOf(WidgetPart.Date))
        assertEquals(WidgetInk.Text, date.inkOf(WidgetPart.Hours))
        WidgetPart.clockTime.forEach { assertEquals(WidgetInk.Text, none.inkOf(it)) }
    }

    @Test
    fun `a widget without a stored background has none, and a style starts dark`() {
        val plain = WidgetLook()

        assertEquals(BackgroundStyle.None, plain.background.style)
        assertEquals(WidgetInk.Dark, WidgetBackground(BackgroundStyle.Shadow).inkOrDefault)
    }

    @Test
    fun `the old per-part backgrounds become one, the block winning over a shadow`() {
        val read = WidgetLook.decode("bg.Figure=Shadow,Accent,60,0;bg.Label=Block,Light,50,20")

        assertEquals(WidgetBackground(BackgroundStyle.Block, WidgetInk.Light, 0.5f, 0.2f), read.background)
    }

    @Test
    fun `a broken background costs the background only`() {
        val read = WidgetLook.decode("bg=Glow,,50,0;seconds=true")

        assertEquals(WidgetBackground(), read.background)
        assertEquals(true, read.clock.showSeconds)
    }

    @Test
    fun `the colon follows the hours until it is set on its own`() {
        val hoursLight = WidgetLook().withInk(WidgetPart.Hours, WidgetInk.Light)

        assertEquals(WidgetInk.Light, hoursLight.inkOf(WidgetPart.Separator))
        assertEquals(WidgetInk.Dark, hoursLight.withInk(WidgetPart.Separator, WidgetInk.Dark).inkOf(WidgetPart.Separator))
    }

    @Test
    fun `an information widget stored before alignments keeps standing on the left`() {
        val old = "align=Center;face=Stacked"
        val battery = WidgetKind.Native(NativeWidget.Battery)

        assertEquals(ClockAlignment.Start, WidgetLook.decode(old).keepingOldAlignment(battery, old).alignment)
        assertEquals(ClockAlignment.Center, WidgetLook.decode(old).keepingOldAlignment(WidgetKind.Native(NativeWidget.Clock), old).alignment)
        val new = WidgetLook().encode()
        assertEquals(ClockAlignment.Center, WidgetLook.decode(new).keepingOldAlignment(battery, new).alignment)
    }

    @Test
    fun `a clock that could only open an app keeps that app as its tap`() {
        val read = WidgetLook.decode("tap=com.example%2F.Main%400")

        assertEquals(GestureBinding(GestureAction.OpenApp, "com.example/.Main@0"), read.clock.tap)
        assertEquals(GestureBinding(), read.clock.doubleTap)
    }
}
