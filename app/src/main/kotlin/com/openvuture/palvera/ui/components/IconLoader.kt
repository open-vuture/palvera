package com.openvuture.palvera.ui.components

import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import com.openvuture.palvera.launcher.IconColors
import com.openvuture.palvera.ui.IconController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Keeps ui away from PackageManager/Drawable; [cached] is a lookup, [render] too slow for scrolling. */
@Stable
interface IconLoader {
    /** The bitmap if it has already been drawn. Never does work. */
    fun cached(componentKey: String, sizePx: Int): Bitmap?

    /** Draws the icon if it is not cached. Null when the app is gone. Not for the main thread. */
    fun render(componentKey: String, sizePx: Int): Bitmap?

    /** Single-colour glyph to tint, or null. Not for the main thread. */
    fun glyph(componentKey: String, sizePx: Int, filled: Boolean): Bitmap? = null

    /** [glyph]'s result if it has already been drawn. Never does work. */
    fun cachedGlyph(componentKey: String, sizePx: Int, filled: Boolean): Bitmap? = null
}

val LocalIconLoader = staticCompositionLocalOf<IconLoader> {
    error("No IconLoader provided. HomeActivity provides it.")
}

/** The [IconLoader] the home screen provides: [icons] drawing in [iconColors]. */
@Composable
fun rememberIconLoader(icons: IconController, iconColors: IconColors): IconLoader =
    remember(iconColors) {
        object : IconLoader {
            override fun cached(componentKey: String, sizePx: Int) =
                icons.cachedIcon(componentKey, sizePx, iconColors)

            override fun render(componentKey: String, sizePx: Int) =
                icons.renderIcon(componentKey, sizePx, iconColors)

            override fun glyph(componentKey: String, sizePx: Int, filled: Boolean) =
                icons.renderGlyph(componentKey, sizePx, filled)

            override fun cachedGlyph(componentKey: String, sizePx: Int, filled: Boolean) =
                icons.cachedGlyph(componentKey, sizePx, filled)
        }
    }

/** Hit returns in the same frame, a miss renders off-thread; [appearanceKey] busts stale artwork. */
@Composable
fun rememberAppIcon(componentKey: String, size: Dp, appearanceKey: Any): Bitmap? {
    val loader = LocalIconLoader.current
    val sizePx = with(LocalDensity.current) { size.roundToPx() }

    // `remember` with keys, not produceState: its value survived key changes and kept old artwork.
    val icon = remember(loader, componentKey, sizePx, appearanceKey) {
        mutableStateOf(loader.cached(componentKey, sizePx))
    }
    if (icon.value == null) {
        LaunchedEffect(loader, componentKey, sizePx, appearanceKey) {
            icon.value = withContext(Dispatchers.Default) { loader.render(componentKey, sizePx) }
        }
    }
    return icon.value
}

/** One app's glyph in one style: [bitmap] is null either while [isReady] is false or when there is none. */
class AppGlyph(val bitmap: Bitmap?, val isReady: Boolean)

/** Never another app's glyph: not ready while the asked-for one is drawing. */
@Composable
fun rememberAppGlyph(componentKey: String, size: Dp, appearanceKey: Any, filled: Boolean): AppGlyph {
    val loader = LocalIconLoader.current
    val sizePx = with(LocalDensity.current) { size.roundToPx() }
    val request = Triple(componentKey, filled, sizePx)
    val drawn = remember(loader, appearanceKey) { mutableStateOf<Pair<Triple<String, Boolean, Int>, Bitmap?>?>(null) }
    // A map lookup, cheap enough for every composition, and right in the first frame.
    val cached = loader.cachedGlyph(componentKey, sizePx, filled)
    if (cached == null) {
        LaunchedEffect(loader, appearanceKey, request) {
            drawn.value = request to withContext(Dispatchers.Default) { loader.glyph(componentKey, sizePx, filled) }
        }
    }
    if (cached != null) return AppGlyph(cached, isReady = true)
    val held = drawn.value
    return if (held?.first == request) AppGlyph(held.second, isReady = true) else AppGlyph(null, isReady = false)
}
