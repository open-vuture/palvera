package com.openvuture.palvera.ui.home

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import com.openvuture.palvera.data.GestureAction
import com.openvuture.palvera.ui.components.rememberAppGlyph
import com.openvuture.palvera.ui.menu.MenuIcons
import com.openvuture.palvera.ui.settings.SettingsIcons
import com.openvuture.palvera.ui.theme.GestureMetrics

data class BulgeColors(val plate: Color, val ink: Color, val accent: Color)

/** The pulled edge bulges toward the finger with the action's glyph; turns accent past the threshold. */
@Composable
fun SwipeBulge(state: SwipeFeedbackState, colors: BulgeColors, appearanceKey: Any, modifier: Modifier = Modifier) {
    // Reset, not fade: a rotation restarts the pointer loop and cancels the drag without a release.
    DisposableEffect(state) {
        onDispose { state.reset() }
    }

    val binding = state.binding
    val appKey = binding.appKey?.takeIf { binding.action == GestureAction.OpenApp }
    // Drawn larger and trimmed: each app pads its symbol differently, so untrimmed glyphs differed in size.
    val glyph = appKey?.let { rememberAppGlyph(it, ICON * GLYPH_OVERSAMPLE, appearanceKey, filled = true) }
    val appGlyph = remember(glyph?.bitmap) { glyph?.bitmap?.let(::trimmedGlyph) }
    // No Palicon or monochrome layer: the grid line icon; a glyph still drawing shows nothing briefly.
    val vector = binding.action.glyph() ?: MenuIcons.Grid.takeIf { glyph?.isReady == true && appGlyph == null }
    val painter = vector?.let { rememberVectorPainter(it) }

    Spacer(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer()
            .drawWithCache {
                // One path, rewound per frame: a drag must not allocate.
                val path = Path()
                onDrawBehind {
                    drawRings(state, colors)
                    val edge = state.edge ?: return@onDrawBehind
                    if (state.strength <= 0f) return@onDrawBehind
                    drawBulge(state, edge, path, colors, painter, appGlyph)
                }
            },
    )
}

private fun DrawScope.drawBulge(
    state: SwipeFeedbackState,
    edge: SwipeEdge,
    path: Path,
    colors: BulgeColors,
    painter: Painter?,
    appGlyph: TrimmedGlyph?,
) {
    val committed = state.strength >= GestureMetrics.COMMIT_FRACTION
    val reach = (state.strength / GestureMetrics.COMMIT_FRACTION).coerceIn(0f, 1f)
    val depth = (BASE_DEPTH + GROW_DEPTH * reach + if (committed) COMMIT_JUMP else 0f).dp.toPx()
    val half = (BASE_HALF + GROW_HALF * reach).dp.toPx()

    val length = if (edge.runsVertically) size.height else size.width
    val at = state.at
    val along = when {
        !at.isSpecified() -> length / 2f
        edge.runsVertically -> at.y
        else -> at.x
    }.coerceIn(half, length - half)

    // Built in the edge's own frame - x away from the edge, y along it - and mapped onto the screen.
    val point = { x: Float, y: Float -> edge.toScreen(x, along + y, size) }
    path.rewind()
    point(0f, -half).let { path.moveTo(it.x, it.y) }
    cubic(path, point(0f, -half * CURVE_NEAR), point(depth, -half * CURVE_FAR), point(depth, 0f))
    cubic(path, point(depth, half * CURVE_FAR), point(0f, half * CURVE_NEAR), point(0f, half))
    path.close()
    drawPath(path, colors.plate)

    // Halfway out: centred in the shape rather than pressed against its tip.
    val iconCentre = point(depth * ICON_CENTRE, 0f)
    val ink = if (committed) colors.accent else colors.ink
    val iconPx = ICON.toPx()
    val iconTopLeft = iconCentre - Offset(iconPx / 2f, iconPx / 2f)
    when {
        appGlyph != null -> {
            val bounds = appGlyph.bounds
            val scale = iconPx * GLYPH_FILL / maxOf(bounds.width, bounds.height)
            val drawn = IntSize((bounds.width * scale).roundToInt(), (bounds.height * scale).roundToInt())
            drawImage(
                appGlyph.image,
                srcOffset = bounds.topLeft,
                srcSize = bounds.size,
                dstOffset = IntOffset((iconCentre.x - drawn.width / 2f).roundToInt(), (iconCentre.y - drawn.height / 2f).roundToInt()),
                dstSize = drawn,
                colorFilter = ColorFilter.tint(ink),
                // Drawn at half the oversampled size; the default filter left thin strokes jagged.
                filterQuality = FilterQuality.Medium,
            )
        }
        painter != null -> translate(iconTopLeft.x, iconTopLeft.y) {
            with(painter) { draw(Size(iconPx, iconPx), colorFilter = ColorFilter.tint(ink)) }
        }
    }
}

/** One ring per counted tap around the finger; the last in the accent once it is a repeat. */
private fun DrawScope.drawRings(state: SwipeFeedbackState, colors: BulgeColors) {
    val at = state.tapAt ?: return
    val count = state.taps
    val strength = state.tapStrength
    if (count <= 0 || strength <= 0f) return
    repeat(count) { index ->
        val radius = (RING_RADIUS + RING_STEP * index).dp.toPx()
        drawCircle(colors.plate, radius, at, alpha = strength, style = Stroke(RING_UNDER.dp.toPx()))
        val ink = if (index == count - 1 && count >= 2) colors.accent else colors.ink
        drawCircle(ink, radius, at, alpha = strength, style = Stroke(RING_LINE.dp.toPx()))
    }
}

private fun cubic(path: Path, c1: Offset, c2: Offset, end: Offset) =
    path.cubicTo(c1.x, c1.y, c2.x, c2.y, end.x, end.y)

private fun Offset.isSpecified() = x.isFinite() && y.isFinite()

private val SwipeEdge.runsVertically: Boolean
    get() = this == SwipeEdge.Left || this == SwipeEdge.Right

internal fun SwipeEdge.toScreen(away: Float, along: Float, size: Size): Offset = when (this) {
    SwipeEdge.Left -> Offset(away, along)
    SwipeEdge.Right -> Offset(size.width - away, along)
    SwipeEdge.Top -> Offset(along, away)
    SwipeEdge.Bottom -> Offset(along, size.height - away)
}

/** The line icon for an action; an app shows its own filled glyph instead, or the grid icon without one. */
private fun GestureAction.glyph(): ImageVector? = when (this) {
    GestureAction.None, GestureAction.OpenApp -> null
    GestureAction.OpenAppList -> SettingsIcons.Drawer
    GestureAction.OpenSearch -> SettingsIcons.Search
    GestureAction.OpenSettings -> MenuIcons.Gear
    GestureAction.EditMode -> MenuIcons.Pencil
}

// The mockup's measures, in dp.
private const val BASE_DEPTH = 24f
private const val GROW_DEPTH = 52f
private const val COMMIT_JUMP = 8f
private const val BASE_HALF = 92f
private const val GROW_HALF = 28f
private const val CURVE_NEAR = 0.45f
private const val CURVE_FAR = 0.55f
private const val ICON_CENTRE = 0.5f
private val ICON = 38.dp
private const val GLYPH_OVERSAMPLE = 2

/** A Lucide line icon's drawing spans about 20 of its 24 units; app glyphs are trimmed and drawn to match. */
private const val GLYPH_FILL = 0.84f
private const val RING_RADIUS = 22f
private const val RING_STEP = 12f
private const val RING_UNDER = 6f
private const val RING_LINE = 2.5f
