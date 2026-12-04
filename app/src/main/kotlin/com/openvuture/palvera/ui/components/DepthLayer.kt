package com.openvuture.palvera.ui.components

import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.openvuture.palvera.ui.theme.DrawerMetrics
import kotlin.math.max
import kotlin.math.roundToInt

/** Wallpaper subject placed against the window; no input or semantics, so touches pass through. */
@Composable
fun DepthLayer(cutout: ImageBitmap, background: ImageBitmap, modifier: Modifier = Modifier) {
    // Background seen through the cutout's alpha: the cutout's own pixels left a 1 px seam scaled.
    val root = LocalView.current.rootView
    var origin by remember { mutableStateOf(Offset.Zero) }
    Canvas(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .onGloballyPositioned { origin = it.positionInWindow() }
            .clearAndSetSemantics {},
    ) {
        drawWindowAligned(background, root.width, root.height, origin)
        drawWindowAligned(cutout, root.width, root.height, origin, BlendMode.DstIn)
    }
}

/** Palvera draws the wallpaper itself so the cutout lines up; it applies the window blur too. */
@Composable
fun DepthBackground(background: ImageBitmap, blurAvailable: Boolean, progress: () -> Float, modifier: Modifier = Modifier) {
    WindowAlignedImage(
        image = background,
        modifier = modifier.graphicsLayer {
            val step = (progress() * DrawerMetrics.BLUR_STEPS).roundToInt()
            renderEffect = if (!blurAvailable || step == 0 || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
                null
            } else {
                val radius = (step * DrawerMetrics.BLUR_RADIUS_PX / DrawerMetrics.BLUR_STEPS).toFloat()
                BlurEffect(radius, radius, TileMode.Clamp)
            }
        },
    )
}

@Composable
private fun WindowAlignedImage(image: ImageBitmap, modifier: Modifier = Modifier) {
    // The window's root view: both layers measure against it, so both land in the same place.
    val root = LocalView.current.rootView
    var origin by remember { mutableStateOf(Offset.Zero) }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { origin = it.positionInWindow() }
            .clearAndSetSemantics {},
    ) {
        drawWindowAligned(image, root.width, root.height, origin)
    }
}

private fun DrawScope.drawWindowAligned(
    image: ImageBitmap,
    windowWidth: Int,
    windowHeight: Int,
    origin: Offset,
    blendMode: BlendMode = BlendMode.SrcOver,
) {
    val placement = wallpaperPlacement(windowWidth, windowHeight, image.width, image.height) ?: return
    drawImage(
        image = image,
        dstOffset = placement.offset - IntOffset(origin.x.roundToInt(), origin.y.roundToInt()),
        dstSize = placement.size,
        blendMode = blendMode,
    )
}

/** Where a picture lands when it covers the window and is centred, in window pixels. */
data class WallpaperPlacement(val offset: IntOffset, val size: IntSize)

/** Null while the window has no size yet. Shared, so cutout and background cannot disagree. */
fun wallpaperPlacement(windowWidth: Int, windowHeight: Int, imageWidth: Int, imageHeight: Int): WallpaperPlacement? {
    if (windowWidth <= 0 || windowHeight <= 0 || imageWidth <= 0 || imageHeight <= 0) return null
    val scale = max(windowWidth.toFloat() / imageWidth, windowHeight.toFloat() / imageHeight)
    val size = IntSize((imageWidth * scale).roundToInt(), (imageHeight * scale).roundToInt())
    val offset = IntOffset(((windowWidth - size.width) / 2f).roundToInt(), ((windowHeight - size.height) / 2f).roundToInt())
    return WallpaperPlacement(offset, size)
}
