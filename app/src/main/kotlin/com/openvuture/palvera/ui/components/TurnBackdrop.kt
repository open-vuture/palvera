package com.openvuture.palvera.ui.components

import android.content.res.Configuration
import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.openvuture.palvera.launcher.live.DisplayUpright
import com.openvuture.palvera.launcher.live.TiltAngle
import com.openvuture.palvera.launcher.live.TurnAngle
import com.openvuture.palvera.ui.theme.DrawerMetrics
import kotlinx.coroutines.flow.combine
import kotlin.math.roundToInt

/** Both orientations' stills, fitted as the live wallpaper fits them, for [TurnBackdrop]. */
class TurnBackdropPictures(val portrait: ImageBitmap, val landscape: ImageBitmap)

/** Blurred stills crossing on [TurnAngle.overlayMix]; drawn here because engine frames flickered. */
@Composable
fun <K : Any> TurnBackdrop(
    stills: K?,
    load: suspend (stills: K, shortSide: Int, longSide: Int, shrink: Int) -> TurnBackdropPictures?,
    blurAvailable: Boolean,
    progress: () -> Float,
) {
    val available by TurnAngle.available.collectAsState()
    var windowSize by remember { mutableStateOf(IntSize.Zero) }
    val shortSide = minOf(windowSize.width, windowSize.height)
    val longSide = maxOf(windowSize.width, windowSize.height)

    var pictures by remember { mutableStateOf<TurnBackdropPictures?>(null) }
    LaunchedEffect(available, stills, shortSide, longSide) {
        pictures = null
        if (available && stills != null && shortSide > 0) pictures = load(stills, shortSide, longSide, SHRINK)
    }

    // Where the leaning hand began and heads: kept past the switch, which clears the engine's.
    var swap by remember { mutableStateOf<Swap?>(null) }
    LaunchedEffect(Unit) {
        combine(TurnAngle.sheetLeavingFrom, TurnAngle.sheetLeavingTowards) { from, towards ->
            if (from != null && towards != null) Swap(from, towards) else null
        }.collect { leaving -> if (leaving != null) swap = leaving }
    }
    // Compose state read only in derived state and draw, so each frame redraws without recomposing.
    val mix = TurnAngle.overlayMix.collectAsState()
    val active by remember { derivedStateOf { mix.value != null && swap != null && pictures != null } }
    val shown = remember { Animatable(0f) }
    LaunchedEffect(active) {
        if (active) {
            shown.animateTo(1f, tween(EDGE_FADE_MS))
            return@LaunchedEffect
        }
        val ending = swap
        shown.animateTo(0f, tween(EDGE_FADE_MS))
        // A new lean during the fade out keeps its own swap.
        if (swap === ending) swap = null
    }

    val view = LocalView.current
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    var origin by remember { mutableStateOf(Offset.Zero) }
    // Keeps the last mix for the fade out after the turn; not state, it is written while drawing.
    val lastMix = remember { FloatArray(1) }
    Canvas(
        modifier = Modifier
            // Sized from the configuration: right after a switch the root view still reports the old shape.
            .layout { measurable, constraints ->
                // Before the root's first layout its size is 0; the parent's constraints are the window then.
                val root = view.rootView
                val window = if (root.width > 0 && root.height > 0) {
                    windowFor(root.width, root.height, landscape)
                } else {
                    IntSize(constraints.maxWidth, constraints.maxHeight)
                }
                val placeable = measurable.measure(Constraints.fixed(maxOf(window.width, 1), maxOf(window.height, 1)))
                layout(constraints.maxWidth, constraints.maxHeight) { placeable.place(0, 0) }
            }
            .onGloballyPositioned {
                origin = it.positionInWindow()
                windowSize = it.findRootCoordinates().size
            }
            .clearAndSetSemantics {}
            .graphicsLayer {
                alpha = shown.value
                val step = (progress() * DrawerMetrics.BLUR_STEPS).roundToInt()
                renderEffect = if (!blurAvailable || step == 0 || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
                    null
                } else {
                    val radius = (step * DrawerMetrics.BLUR_RADIUS_PX / DrawerMetrics.BLUR_STEPS).toFloat()
                    BlurEffect(radius, radius, TileMode.Clamp)
                }
            },
    ) {
        val current = pictures ?: return@Canvas
        val leaning = swap ?: return@Canvas
        if (shown.value <= 0f) return@Canvas
        val published = mix.value?.also { lastMix[0] = it } ?: lastMix[0]
        // Window as laid out this frame; the state above lags the switch by one frame.
        val window = windowFor(view.rootView.width, view.rootView.height, landscape)
        if (window == IntSize.Zero) return@Canvas
        val (width, height) = window
        val upright = DisplayUpright.of(width, height, view.display?.rotation, leaning.to) ?: return@Canvas
        val crossed = when (upright) {
            // Before the switch at most a half: more is the end of the last turn, not yet replaced.
            leaning.from -> if (published > HALF) 0f else published
            else -> maxOf(published, HALF)
        }
        val towardsNew = TiltAngle.paintingSwap(crossed)
        val landscapeWeight = if (leaning.from == 0f) towardsNew else 1f - towardsNew
        val side = if (leaning.from == 0f) leaning.to else leaning.from
        val centre = Offset(width / 2f - origin.x, height / 2f - origin.y)
        if (landscapeWeight < 1f) drawFixed(current.portrait, -upright, 1f, centre, window)
        if (landscapeWeight > 0f) drawFixed(current.landscape, side - upright, landscapeWeight, centre, window)
    }
}

/** The window's size in the [landscape] or portrait shape, from its sides alone, which a turn does not change. */
private fun windowFor(width: Int, height: Int, landscape: Boolean): IntSize {
    val long = maxOf(width, height)
    val short = minOf(width, height)
    return if (landscape) IntSize(long, short) else IntSize(short, long)
}

private data class Swap(val from: Float, val to: Float)

/** [image] turned [degrees] CCW about [centre] and grown to cover [window], as TiltLayer draws it. */
private fun DrawScope.drawFixed(image: ImageBitmap, degrees: Float, alpha: Float, centre: Offset, window: IntSize) {
    val scale = TiltAngle.cover(image.width.toFloat(), image.height.toFloat(), window.width.toFloat(), window.height.toFloat(), degrees)
    val size = IntSize((image.width * scale).roundToInt(), (image.height * scale).roundToInt())
    // DrawScope turns clockwise, the engine's angles count counter-clockwise.
    rotate(-degrees, pivot = centre) {
        drawImage(
            image = image,
            dstOffset = IntOffset((centre.x - size.width / 2f).roundToInt(), (centre.y - size.height / 2f).roundToInt()),
            dstSize = size,
            alpha = alpha,
        )
    }
}

/** Under a blur of 150 px a half-size picture looks the same, at a quarter of the memory. */
private const val SHRINK = 2

/** The overlay mix at the switch: fully faded out. */
private const val HALF = 0.5f

private const val EDGE_FADE_MS = 150
