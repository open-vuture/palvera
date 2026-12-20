package com.openvuture.palvera.data

import com.openvuture.palvera.launcher.palicons.PaliconsPack
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Key-by-key mapping is where one line silently drops a setting; no Android needed. */
class SettingsPreferencesTest {

    private fun roundTrip(settings: Settings): Settings =
        mutablePreferencesOf().apply { putSettings(settings) }.toSettings()

    @Test
    fun `the retired drawer blur switch is dropped on the next write`() {
        val retired = booleanPreferencesKey("drawer_blur")
        val stored = mutablePreferencesOf(retired to true).apply { putSettings(Settings()) }
        assertFalse(retired in stored)
    }

    @Test
    fun `the old drawer sliders become the nearest presets`() {
        assertEquals(5, columnsForLegacyScale(1f))
        assertEquals(3, columnsForLegacyScale(2f))
        assertEquals(7, columnsForLegacyScale(0.75f))
        assertEquals(DrawerSpacing.Tight, spacingForLegacyFactor(0.5f))
        assertEquals(DrawerSpacing.Normal, spacingForLegacyFactor(1f))
        assertEquals(DrawerSpacing.Relaxed, spacingForLegacyFactor(2.5f))
    }

    @Test
    fun `a fresh install starts on Palicons, and choosing each app's own icon sticks`() {
        assertEquals(PaliconsPack.PACKAGE, mutablePreferencesOf().toSettings().appearance.iconPack)
        val ownIcons = Settings().let { it.copy(appearance = it.appearance.copy(iconPack = null)) }
        assertEquals(null, roundTrip(ownIcons).appearance.iconPack)
    }

    @Test
    fun `defaults survive a round trip`() {
        assertEquals(Settings(), roundTrip(Settings()))
    }

    @Test
    fun `an empty store reads back exactly the defaults`() {
        // Round trips miss fallbacks; a fresh install reads an empty store.
        assertEquals(Settings(), mutablePreferencesOf().toSettings())
    }

    @Test
    fun `every clock setting survives, including the one that colours it`() {
        val clock = ClockSettings(
            face = ClockFace.VerticalDigits,
            timeScale = 0.8f,
            alignment = ClockAlignment.End,
            hourFormat = HourFormat.TwentyFour,
            showSeconds = true,
            showDate = false,
            datePreset = DatePreset.Numeric,
            customDatePattern = "d MMM",
            dateUppercase = true,
            accent = ClockAccent.Time,
        )

        assertEquals(clock, roundTrip(Settings(widgets = WidgetSettings(clock = clock))).widgets.clock)
    }

    @Test
    fun `every corner button gesture survives with its own binding`() {
        val gestures = GestureSettings(
            buttonDoubleTap = GestureBinding(GestureAction.OpenSearch),
            buttonTripleTap = GestureBinding(GestureAction.OpenSettings),
            buttonHold = GestureBinding(GestureAction.EditMode),
            buttonSwipeVertical = GestureBinding(GestureAction.OpenAppList),
            buttonSwipeHorizontal = GestureBinding(GestureAction.OpenApp, "com.example/.Main"),
        )

        assertEquals(gestures, roundTrip(Settings(gestures = gestures)).gestures)
    }

    @Test
    fun `every accent choice survives on its own`() {
        for (accent in ClockAccent.entries) {
            val settings = Settings(
                widgets = WidgetSettings(clock = ClockSettings(accent = accent)),
            )
            assertEquals(accent, roundTrip(settings).widgets.clock.accent)
        }
    }

    @Test
    fun `fonts, icon shape, hand, button shape, Lucide glyph and drawer spacing survive`() {
        val settings = Settings(
            appearance = Appearance(
                iconShape = IconShape.Round,
                headingFont = FontChoice.Uploaded("abc-123"),
                bodyFont = FontChoice.Builtin(ClockFont.Fraunces),
            ),
            homeScreen = HomeScreenSettings(hand = Hand.Left),
            menu = MenuSettings(glyph = MenuGlyph.Lucide, glyphLucide = "house", buttonShape = ButtonShape.Round),
            drawer = DrawerSettings(spacing = DrawerSpacing.Relaxed),
        )
        val back = roundTrip(settings)

        assertEquals(settings.appearance, back.appearance)
        assertEquals(settings.homeScreen, back.homeScreen)
        assertEquals(settings.menu, back.menu)
        assertEquals(settings.drawer, back.drawer)
    }

    @Test
    fun `the information widgets' settings survive, an unset place and date included`() {
        val info = InfoWidgetSettings(
            weather = WeatherSettings(WeatherPlace("Berlin", 52.52, 13.41), TemperatureUnit.Fahrenheit),
            timer = TimerSettings(durationSeconds = 25 * 60, endsAt = 1_700_000_000_000L),
            countdown = CountdownSettings("Trip", java.time.LocalDate.of(2026, 12, 24)),
        )
        assertEquals(info, roundTrip(Settings(widgets = WidgetSettings(info = info))).widgets.info)

        val cleared = info.copy(weather = WeatherSettings(), timer = TimerSettings(), countdown = CountdownSettings())
        assertEquals(cleared, roundTrip(Settings(widgets = WidgetSettings(info = cleared))).widgets.info)
    }

    @Test
    fun `widget fonts survive per wallpaper, and a removed picture's go with it`() {
        val wallpaper = WallpaperSettings(entries = listOf(WallpaperEntry("a")), currentId = "a")
        val fonts = WidgetFontBook(
            default = WidgetFonts(FontChoice.Builtin(ClockFont.Syne), FontChoice.Uploaded("x-1")),
            byWall = mapOf(
                "a" to WidgetFonts(FontChoice.Builtin(ClockFont.SpaceMono), FontChoice.Default),
                "gone" to WidgetFonts(),
            ),
        )
        val back = roundTrip(Settings(wallpaper = wallpaper, widgets = WidgetSettings(fonts = fonts))).widgets.fonts

        assertEquals(fonts.default, back.default)
        assertEquals(mapOf("a" to fonts.byWall.getValue("a")), back.byWall)
        assertEquals(fonts.byWall.getValue("a"), back.fontsFor("a"))
        assertEquals(fonts.default, back.fontsFor("other"))
    }

    @Test
    fun `the clock's old font becomes the default numbers font`() {
        val stored = mutablePreferencesOf().apply {
            this[androidx.datastore.preferences.core.stringPreferencesKey("clock_font")] = "Fraunces"
        }
        assertEquals(FontChoice.Builtin(ClockFont.Fraunces), stored.toSettings().widgets.fonts.default.figure)

        val untouched = mutablePreferencesOf().apply {
            this[androidx.datastore.preferences.core.stringPreferencesKey("clock_font")] = "b:System"
        }
        assertEquals(WidgetFonts().figure, untouched.toSettings().widgets.fonts.default.figure)
    }

    @Test
    fun `the wallpaper library and its slideshow survive`() {
        val wallpaper = WallpaperSettings(
            entries = listOf(
                WallpaperEntry("one", WallpaperFit.Fit, zoom = 1.5f, offsetX = -0.4f),
                WallpaperEntry("two"),
            ),
            currentId = "two",
            target = WallpaperTarget.Both,
            trigger = SlideshowTrigger.Interval,
            interval = SlideshowInterval.SixHourly,
            shuffle = true,
            newOnTurn = true,
            shownPortrait = setOf("one"),
            lastChangedAt = 1_700_000_000_000L,
            depthEffect = true,
            transitions = TransitionChoice(
                effectsOff = setOf(TransitionEffect.Zoom, TransitionEffect.Ink),
                speed = TransitionSpeed.Fast,
            ),
            homeWallpaperId = 42,
        )

        val back = roundTrip(Settings(wallpaper = wallpaper)).wallpaper

        assertEquals(wallpaper.entries.map { it.id }, back.entries.map { it.id })
        assertEquals(wallpaper.currentId, back.currentId)
        assertEquals(wallpaper.target, back.target)
        assertEquals(wallpaper.trigger, back.trigger)
        assertEquals(wallpaper.interval, back.interval)
        assertEquals(wallpaper.shuffle, back.shuffle)
        assertEquals(wallpaper.newOnTurn, back.newOnTurn)
        assertEquals(wallpaper.shownPortrait, back.shownPortrait)
        assertEquals(wallpaper.lastChangedAt, back.lastChangedAt)
        assertEquals(true, back.depthEffect)
        assertEquals(true, back.outline)
        assertEquals(wallpaper.transitions, back.transitions)
        assertEquals(42, back.homeWallpaperId)
        assertEquals(WallpaperFit.Fit, back.entries.first().fit)
        assertEquals(1.5f, back.entries.first().zoom, 0.01f)
    }

    @Test
    fun `a stored built-in colour source reads back as wallpaper`() {
        // "Built in" is no longer a choice.
        val stored = mutablePreferencesOf().apply {
            this[androidx.datastore.preferences.core.stringPreferencesKey("color_source")] = "Builtin"
        }
        assertEquals(ColorSource.Wallpaper, stored.toSettings().appearance.colorSource)
    }

    @Test
    fun `appearance, drawer and search survive`() {
        val settings = Settings(
            appearance = Appearance(
                colorSource = ColorSource.Custom,
                customAccent = 0xFF3E9E8F.toInt(),
                wallpaperStrength = WallpaperColourStrength.Soft,
                theme = ThemeMode.Dark,
                themedIcons = true,
                tintUnthemedIcons = false,
                iconPack = "com.example.pack",
            ),
            drawer = DrawerSettings(showSearchField = false, columns = 3),
            search = SearchSettings(searchWeb = false, webSearchEngine = WebSearchEngine.Ecosia),
        )

        val back = roundTrip(settings)

        assertEquals(settings.appearance, back.appearance)
        assertEquals(settings.drawer, back.drawer)
        assertEquals(settings.search, back.search)
    }

    @Test
    fun `every island setting survives, each off its default`() {
        val island = IslandSettings(
            enabled = true,
            showMedia = false,
            showCharging = false,
            showAlarms = false,
            showNotifications = true,
            onLockScreen = false,
            hideInLandscape = false,
            widthDp = 200,
            heightDp = 40,
            offsetXDp = -24,
            offsetYDp = 12,
        )

        assertEquals(island, roundTrip(Settings(island = island)).island)
    }

    @Test
    fun `an old single outline choice turns every other effect of its group off`() {
        val old = mutablePreferencesOf(
            stringPreferencesKey("wallpaper_outline_style") to "Ink",
            stringPreferencesKey("wallpaper_outline_reveal") to "Random",
        )
        val transitions = old.toSettings().wallpaper.transitions
        assertEquals(setOf(TransitionEffect.Cut, TransitionEffect.Pen, TransitionEffect.Cutout, TransitionEffect.Silhouette), transitions.effectsOff)
    }

    @Test
    fun `an old outline switch that was off beside the depth effect keeps outline changes off`() {
        val old = mutablePreferencesOf(
            booleanPreferencesKey("wallpaper_depth_effect") to true,
            booleanPreferencesKey("wallpaper_outline") to false,
        )
        val wallpaper = old.toSettings().wallpaper
        assertTrue(TransitionEffect.of(TransitionKind.Depth).none(wallpaper.transitions::isOn))
        assertTrue(TransitionEffect.of(TransitionKind.Special).none(wallpaper.transitions::isOn))
    }

    @Test
    fun `an old outline switch that was off stays off even with the depth effect off`() {
        val old = mutablePreferencesOf(booleanPreferencesKey("wallpaper_outline") to false)
        val transitions = old.toSettings().wallpaper.transitions
        assertTrue(TransitionEffect.of(TransitionKind.Depth).none(transitions::isOn))
    }

    @Test
    fun `an old outline switch that was on keeps its changes and is dropped on the next write`() {
        val old = mutablePreferencesOf(
            booleanPreferencesKey("wallpaper_depth_effect") to true,
            booleanPreferencesKey("wallpaper_outline") to true,
        )
        assertTrue(old.toSettings().wallpaper.outline)
        old.putSettings(old.toSettings())
        assertEquals(null, old[booleanPreferencesKey("wallpaper_outline")])
    }

    @Test
    fun `nothing stored keeps only the cut off`() =
        assertEquals(TransitionChoice(), mutablePreferencesOf().toSettings().wallpaper.transitions)

    @Test
    fun `corner gestures, drawer order and the alphabet list sizes survive a round trip`() {
        val settings = Settings().let {
            it.copy(
                gestures = it.gestures.copy(
                    cornerTopLeft = GestureBinding(GestureAction.OpenSearch),
                    cornerBottomRight = GestureBinding(GestureAction.OpenApp, appKey = "a/b@0"),
                ),
                drawer = it.drawer.copy(order = DrawerOrder.Custom, customOrder = listOf("b/c@0", "a/b@0")),
                alphabet = it.alphabet.copy(iconSize = AlphabetIconSize.Large, spacing = DrawerSpacing.Relaxed),
            )
        }
        assertEquals(settings, roundTrip(settings))
    }
}

