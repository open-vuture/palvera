package com.openvuture.palvera.ui.menu

import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.vector.ImageVector
import com.openvuture.palvera.ui.theme.Motion
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** Open state and progress, held above home for the blurs; read [progress] only in draw or layer. */
@Stable
class CornerMenuState internal constructor(private val scope: CoroutineScope) {
    private val animation = Animatable(0f)

    var isOpen by mutableStateOf(false)
        private set

    val progress: Float get() = animation.value

    /** Imported SVG glyph, converted once; file content, not a stored setting. */
    var ownGlyph by mutableStateOf<ImageVector?>(null)

    var lucideGlyph by mutableStateOf<ImageVector?>(null)

    /** The closed button's place in the window, for the tour's spotlight; null while it is not drawn. */
    var buttonBounds by mutableStateOf<Rect?>(null)

    /** Home presses while in front; open overlays read it and close, so Home lands on a clean screen. */
    var homePresses by mutableIntStateOf(0)
        private set

    fun onHomePressed() {
        homePresses++
        close()
    }

    /** Open from first opening frame to last closing frame; derived so readers recompose twice per cycle. */
    val isVisible: Boolean by derivedStateOf { isOpen || animation.value > 0f }

    fun open() {
        isOpen = true
        scope.launch { animation.animateTo(1f, Motion.entering()) }
    }

    fun close() {
        isOpen = false
        scope.launch { animation.animateTo(0f, Motion.leaving()) }
    }

    fun toggle() = if (isOpen) close() else open()
}

@Composable
fun rememberCornerMenuState(): CornerMenuState {
    val scope = rememberCoroutineScope()
    return remember(scope) { CornerMenuState(scope) }
}
