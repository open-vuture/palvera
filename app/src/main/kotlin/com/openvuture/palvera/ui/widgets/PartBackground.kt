package com.openvuture.palvera.ui.widgets

import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.annotation.RequiresApi
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.openvuture.palvera.data.BackgroundStyle
import com.openvuture.palvera.data.WidgetBackground
import com.openvuture.palvera.ui.components.FrostSource
import com.openvuture.palvera.ui.components.LocalFrostSource
import com.openvuture.palvera.ui.components.windowRect
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** Drawn content, not a text shadow: the platform drops text shadows blurred past 25 px. */
@Composable
fun GlyphShadow(fontSize: TextUnit, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val background = LocalWidgetLook.current.background
    if (background.style == BackgroundStyle.Shadow && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        Box(modifier) { Box(Modifier.underGlyphs(background, fontSize)) { content() } }
        return
    }
    if (background.style == BackgroundStyle.Border) {
        Box(modifier) { Box(Modifier.roundGlyphs(background, fontSize)) { content() } }
        return
    }
    Box(modifier) { content() }
}

/** Drawn copies on a circle rather than a stroked style, so every face and tabular cell gets it. */
@Composable
private fun Modifier.roundGlyphs(background: WidgetBackground, fontSize: TextUnit): Modifier {
    val color = inkColor(background.inkOrDefault)
    val width = with(LocalDensity.current) { fontSize.toPx() } * BORDER_WIDTH
    val layer = rememberGraphicsLayer()
    val tint = remember(color) { ColorFilter.tint(color, BlendMode.SrcIn) }
    return drawWithContent {
        layer.record { this@drawWithContent.drawContent() }
        layer.colorFilter = tint
        for (step in 0 until BORDER_STEPS) {
            val angle = step * 2.0 * PI / BORDER_STEPS
            translate(left = (cos(angle) * width).toFloat(), top = (sin(angle) * width).toFloat()) { drawLayer(layer) }
        }
        drawContent()
    }
}

/** Below Android 12: this style with the widget's shadow, if it has one. */
@Composable
fun TextStyle.withFallbackShadow(): TextStyle {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) return this
    val background = LocalWidgetLook.current.background
    if (background.style != BackgroundStyle.Shadow) return this
    val color = inkColor(background.inkOrDefault)
    val size = with(LocalDensity.current) { fontSize.toPx() }
    return copy(shadow = Shadow(color.copy(alpha = SHADOW_ALPHA), Offset(0f, size * SHADOW_DROP), (size * SHADOW_BLUR).coerceAtMost(TEXT_SHADOW_LIMIT)))
}

/** The block fills the widget edge to edge with [content] on it. */
@Composable
fun WidgetBlock(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val background = LocalWidgetLook.current.background
    Box(modifier) {
        if (background.style == BackgroundStyle.Block) Block(background, Modifier.matchParentSize())
        content()
    }
}

/** Draws what this box draws once more underneath, in [background]'s colour, blurred. */
@RequiresApi(Build.VERSION_CODES.S)
@Composable
private fun Modifier.underGlyphs(background: WidgetBackground, fontSize: TextUnit): Modifier {
    val color = inkColor(background.inkOrDefault)
    val size = with(LocalDensity.current) { fontSize.toPx() }
    val layer = rememberGraphicsLayer()
    // Kept across draws: a new effect each tick made the renderer blur again from scratch.
    val radius = size * SHADOW_BLUR
    val blur = remember(radius) { BlurEffect(radius, radius, TileMode.Decal) }
    val tint = remember(color) { ColorFilter.tint(color, BlendMode.SrcIn) }
    return drawWithContent {
        layer.record { this@drawWithContent.drawContent() }
        layer.colorFilter = tint
        layer.alpha = SHADOW_ALPHA
        layer.renderEffect = blur
        translate(top = size * SHADOW_DROP) { drawLayer(layer) }
        drawContent()
    }
}

@Composable
private fun Block(background: WidgetBackground, modifier: Modifier) {
    val color = inkColor(background.inkOrDefault)
    val shape = MaterialTheme.shapes.small
    // RenderEffect is Android 12 and up; below it the block is its colour alone.
    val frost = LocalFrostSource.current.takeIf { background.blur > 0f && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S }
    val layer = rememberGraphicsLayer()
    var window by remember { mutableStateOf(Rect.Zero) }
    val radius = with(LocalDensity.current) { (MAX_FROST_BLUR * background.blur).toPx() }
    // Kept across draws, like the glyphs' blur.
    val frostBlur = remember(radius) { BlurEffect(radius, radius, TileMode.Clamp) }
    Canvas(
        modifier = modifier.onGloballyPositioned { window = it.windowRect() },
    ) {
        val outline = shape.createOutline(size, layoutDirection, this)
        clipPath(Path().apply { addOutline(outline) }) {
            if (frost != null) drawFrost(frost, window, layer, frostBlur)
            drawRect(color, alpha = background.opacity)
        }
    }
}

/** Recorded one blur radius larger per side, so edges blur from the picture, not a clamped edge. */
private fun DrawScope.drawFrost(frost: FrostSource, window: Rect, layer: GraphicsLayer, blur: BlurEffect) {
    val picture = frost.placementInWindow()
    if (window.width <= 0f || size.width <= 0f || picture == Rect.Zero) return
    // Window pixels per local pixel: a miniature in the editor is a scaled layer.
    val scale = window.width / size.width
    val margin = MAX_FROST_BLUR.toPx().roundToInt()
    layer.renderEffect = blur
    layer.topLeft = IntOffset(-margin, -margin)
    layer.record(IntSize(size.width.roundToInt() + margin * 2, size.height.roundToInt() + margin * 2)) {
        translate(margin.toFloat(), margin.toFloat()) {
            drawImage(
                image = frost.image,
                dstOffset = IntOffset(
                    ((picture.left - window.left) / scale).roundToInt(),
                    ((picture.top - window.top) / scale).roundToInt(),
                ),
                dstSize = IntSize((picture.width / scale).roundToInt(), (picture.height / scale).roundToInt()),
            )
        }
    }
    drawLayer(layer)
}

/** The shadow is dull: dimmed, dropped below the glyphs and kept tight, so it reads as depth. */
private const val SHADOW_ALPHA = 0.75f

/** How far the shadow drops below the glyphs, as a share of the type size. */
private const val SHADOW_DROP = 0.04f

/** The shadow's blur radius, as a share of the type size. */
private const val SHADOW_BLUR = 0.1f

/** The border's width, as a share of the type size. */
private const val BORDER_WIDTH = 0.035f

/** Copies round the circle: enough that a curve shows no steps at home-screen sizes. */
private const val BORDER_STEPS = 16

/** The largest text-shadow blur the platform still draws, in px. */
private const val TEXT_SHADOW_LIMIT = 25f

/** The blur at the slider's end: enough to turn any picture into soft colour fields. */
private val MAX_FROST_BLUR = 32.dp
