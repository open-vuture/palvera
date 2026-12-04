package com.openvuture.palvera.ui.home

import androidx.compose.runtime.Immutable
import com.openvuture.palvera.launcher.home.GridItem
import com.openvuture.palvera.launcher.home.HomeItem
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt

/** A start on one axis in half cells: a guide can sit on a half cell, the grid cannot. */
@Immutable
internal data class AxisPlace(val cell: Int, val half: Boolean) {
    val start: Float get() = cell + if (half) HALF else 0f
}

internal enum class GuideEdge { Start, Centre, End }

/** A line in cells from the board's origin; [edge] decides which side of the gutter it is drawn on. */
@Immutable
internal data class Guide(val at: Float, val edge: GuideEdge)

@Immutable
internal data class Guides(val vertical: List<Guide>, val horizontal: List<Guide>) {
    companion object {
        val NONE = Guides(emptyList(), emptyList())
    }
}

/** Everything a carried widget can line up with on one axis: other widgets' edges and middles, and the board's middle. */
internal class AxisLines(val starts: List<Float>, val centres: List<Float>, val ends: List<Float>)

internal fun axisLines(others: List<GridItem>, count: Int, horizontal: Boolean): AxisLines {
    val starts = mutableListOf<Float>()
    val centres = mutableListOf(count / 2f)
    val ends = mutableListOf<Float>()
    for (placed in others) {
        val widget = placed.item as? HomeItem.Widget ?: continue
        val length = if (horizontal) widget.width else widget.height
        val cell = if (horizontal) placed.x else placed.y
        val half = if (horizontal) widget.halfCellRight else widget.halfCellDown
        val start = cell + if (halfCellApplies(half, cell, length, count)) HALF else 0f
        starts += start
        centres += start + length / 2f
        ends += start + length
    }
    return AxisLines(starts, centres, ends)
}

/** The nearest line within [reach] wins; with none in reach the start rounds to a whole cell. */
internal fun snapAxis(exactStart: Float, length: Int, count: Int, lines: AxisLines, reach: Float): AxisPlace {
    val candidates = lines.starts + lines.centres.map { it - length / 2f } + lines.ends.map { it - length }
    val snapped = candidates
        .filter { it >= 0f && it + length <= count && abs(it - exactStart) <= reach }
        .minByOrNull { abs(it - exactStart) }
    if (snapped != null) {
        val cell = floor(snapped + EPSILON).toInt()
        return AxisPlace(cell, snapped - cell > HALF / 2)
    }
    val last = (count - length).coerceAtLeast(0)
    return AxisPlace(exactStart.roundToInt().coerceIn(0, last), half = false)
}

/** Every line the span at [start] shares with [lines], start with start, middle with middle, end with end. */
internal fun matchedGuides(start: Float, length: Int, lines: AxisLines): List<Guide> {
    fun on(value: Float, among: List<Float>) = among.any { abs(it - value) < EPSILON }
    val end = start + length
    val centre = start + length / 2f
    return buildList {
        if (on(start, lines.starts)) add(Guide(start, GuideEdge.Start))
        if (on(centre, lines.centres)) add(Guide(centre, GuideEdge.Centre))
        if (on(end, lines.ends)) add(Guide(end, GuideEdge.End))
    }
}

internal fun guidesFor(
    x: AxisPlace,
    y: AxisPlace,
    width: Int,
    height: Int,
    others: List<GridItem>,
    columns: Int,
    rows: Int,
): Guides = Guides(
    vertical = matchedGuides(x.start, width, axisLines(others, columns, horizontal = true)),
    horizontal = matchedGuides(y.start, height, axisLines(others, rows, horizontal = false)),
)

/** A half cell at the board's edge would push the widget past it, so there it is not drawn. */
internal fun halfCellApplies(half: Boolean, cell: Int, length: Int, count: Int): Boolean = half && cell + length < count

private const val HALF = 0.5f
private const val EPSILON = 0.01f
