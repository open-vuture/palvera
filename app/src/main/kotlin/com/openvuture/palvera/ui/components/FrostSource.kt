package com.openvuture.palvera.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import kotlin.math.max

/** The system wallpaper is out of reach, so each host names its picture and rect for blocks to blur. */
class FrostSource(val image: ImageBitmap, private val bounds: () -> Rect) {
    /** The rectangle the whole picture covers, in window pixels. Read while drawing only. */
    fun placementInWindow(): Rect {
        val area = bounds()
        if (area.isEmpty || image.width <= 0 || image.height <= 0) return Rect.Zero
        val scale = max(area.width / image.width, area.height / image.height)
        val width = image.width * scale
        val height = image.height * scale
        return Rect(Offset(area.center.x - width / 2, area.center.y - height / 2), Size(width, height))
    }
}

/** Null where widgets stand on a live wallpaper or before the picture is read: blocks stay clear. */
val LocalFrostSource = staticCompositionLocalOf<FrostSource?> { null }

/** [image] filling this box, cropped, with everything in [content] able to frost it. */
@Composable
fun FrostedGround(image: ImageBitmap?, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    var bounds by remember { mutableStateOf(Rect.Zero) }
    val source = remember(image) { image?.let { FrostSource(it) { bounds } } }
    Box(modifier = modifier.onGloballyPositioned { bounds = it.windowRect() }) {
        image?.let { Image(it, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
        CompositionLocalProvider(LocalFrostSource provides source) { content() }
    }
}

/** Where this layout lands in the window, scaled layers included. */
fun LayoutCoordinates.windowRect(): Rect = Rect(
    localToWindow(Offset.Zero),
    localToWindow(Offset(size.width.toFloat(), size.height.toFloat())),
)
