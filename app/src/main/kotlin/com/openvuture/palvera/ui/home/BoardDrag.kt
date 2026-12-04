package com.openvuture.palvera.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector2D
import androidx.compose.animation.core.VectorConverter
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.round
import com.openvuture.palvera.launcher.home.CellRect
import com.openvuture.palvera.launcher.home.GridItem
import com.openvuture.palvera.launcher.home.HomeGrid
import com.openvuture.palvera.launcher.home.HomeItem
import com.openvuture.palvera.launcher.home.moveToNearest
import com.openvuture.palvera.ui.BoardRaster
import com.openvuture.palvera.ui.components.Feedback
import com.openvuture.palvera.ui.theme.Motion
import kotlin.math.roundToInt

/** Square cells of cellPx; the slack of less than a cell is split round the edges. */
@Immutable
internal data class BoardMetrics(
    val columns: Int,
    val rows: Int,
    val cellPx: Float,
    val originXPx: Int,
    val originYPx: Int,
    /** Kept clear inside a widget's cells, so two widgets side by side never touch. */
    val gutterPx: Float,
) {
    fun originOf(column: Int, row: Int): IntOffset =
        IntOffset(originXPx + (column * cellPx).roundToInt(), originYPx + (row * cellPx).roundToInt())

    fun spanWidthPx(width: Int): Float = width * cellPx

    fun spanHeightPx(height: Int): Float = height * cellPx

    fun positionOf(placed: GridItem): IntOffset {
        val origin = originOf(placed.x, placed.y)
        val widget = placed.item as? HomeItem.Widget ?: return origin
        val inset = (gutterPx / 2).roundToInt()
        val shift = halfCellShift(placed.rect, widget.halfCellRight, widget.halfCellDown)
        return IntOffset(origin.x + inset + shift.x, origin.y + inset + shift.y)
    }

    fun halfCellShift(rect: CellRect, right: Boolean, down: Boolean): IntOffset = IntOffset(
        if (halfCellApplies(right, rect.x, rect.width, columns)) (cellPx / 2).roundToInt() else 0,
        if (halfCellApplies(down, rect.y, rect.height, rows)) (cellPx / 2).roundToInt() else 0,
    )

    fun guideXPx(guide: Guide): Float = originXPx + guide.at * cellPx + guideInset(guide)

    fun guideYPx(guide: Guide): Float = originYPx + guide.at * cellPx + guideInset(guide)

    // On the drawn edge, which sits half a gutter inside the cells.
    private fun guideInset(guide: Guide): Float = when (guide.edge) {
        GuideEdge.Start -> gutterPx / 2
        GuideEdge.Centre -> 0f
        GuideEdge.End -> -gutterPx / 2
    }

    // Never below nothing: a widget scaled down to one cell is narrower than the gutter.
    fun drawnWidthPx(placed: GridItem): Float =
        (spanWidthPx(placed.item.width) - if (placed.item is HomeItem.Widget) gutterPx else 0f).coerceAtLeast(0f)

    fun drawnHeightPx(placed: GridItem): Float =
        (spanHeightPx(placed.item.height) - if (placed.item is HomeItem.Widget) gutterPx else 0f).coerceAtLeast(0f)
}

/** Read in the layout phase so a drag does not recompose the board; preview rebuilds on cell change. */
@Stable
internal class BoardDrag(private val feedback: Feedback, private val noRoomMessage: String) {
    var carriedId by mutableStateOf<String?>(null)
        private set

    var offset by mutableStateOf(Offset.Zero)
        private set

    /** Held past the release until the store's answer arrives, so nothing jumps back meanwhile. */
    var preview by mutableStateOf<HomeGrid?>(null)
        private set

    var landing by mutableStateOf<Landing?>(null)
        private set

    var guides by mutableStateOf(Guides.NONE)
        private set

    private var awaitingWrite by mutableStateOf(false)

    var pickup: GridItem? = null
        private set
    private var pickupPosition = IntOffset.Zero
    /** Where the item lands: the finger's place, or the nearest open cell to it. */
    private var landingX = AxisPlace(-1, false)
    private var landingY = AxisPlace(-1, false)

    /** The place under the finger, which can be closed; the guard and the haptic step read it. */
    private var fingerX = AxisPlace(-1, false)
    private var fingerY = AxisPlace(-1, false)
    private var releasedId: String? = null
    private var releasedAt = IntOffset.Zero

    fun carriedPosition(): IntOffset = pickupPosition + offset.round()

    fun pickUp(placed: GridItem, drawnAt: IntOffset) {
        // A previous release may still await its write; it must not drop this drag's preview midway.
        beginAdjusting()
        pickup = placed
        pickupPosition = drawnAt
        val widget = placed.item as? HomeItem.Widget
        landingX = AxisPlace(placed.x, widget?.halfCellRight == true)
        landingY = AxisPlace(placed.y, widget?.halfCellDown == true)
        fingerX = landingX
        fingerY = landingY
        offset = Offset.Zero
        carriedId = placed.id
        landing = Landing(placed.rect, fits = true, landingX.half, landingY.half)
        feedback.tick()
    }

    fun showGuides(shown: Guides) {
        guides = shown
    }

    fun dragBy(delta: Offset, grid: HomeGrid, metrics: BoardMetrics) {
        val picked = pickup ?: return
        offset += delta

        val width = picked.item.width
        val height = picked.item.height
        val others = grid.items.filterNot { it.id == picked.id }
        // Measured on the exact finger offset, so every cell beyond a guide stays reachable.
        val pickedX = AxisPlace(picked.x, (picked.item as? HomeItem.Widget)?.halfCellRight == true)
        val pickedY = AxisPlace(picked.y, (picked.item as? HomeItem.Widget)?.halfCellDown == true)
        val targetX = snapAxis(
            pickedX.start + offset.x / metrics.cellPx, width, metrics.columns,
            axisLines(others, metrics.columns, horizontal = true), GUIDE_SNAP_CELLS,
        )
        val targetY = snapAxis(
            pickedY.start + offset.y / metrics.cellPx, height, metrics.rows,
            axisLines(others, metrics.rows, horizontal = false), GUIDE_SNAP_CELLS,
        )
        if (targetX == fingerX && targetY == fingerY) return

        // Felt per step of several cells: a tick on every fine cell would be a buzz.
        val crossedCell = targetX.cell / BoardRaster.STEP_CELLS != fingerX.cell / BoardRaster.STEP_CELLS ||
            targetY.cell / BoardRaster.STEP_CELLS != fingerY.cell / BoardRaster.STEP_CELLS
        fingerX = targetX
        fingerY = targetY
        landingX = targetX
        landingY = targetY
        // A closed cell under the finger lands the item on the nearest open cell instead of refusing.
        var fit = grid.moveToNearest(picked.item.withHalfCells(targetX.half, targetY.half), targetX.cell, targetY.cell, SNAP_RADIUS_CELLS)
        if (fit != null && (fit.x != targetX.cell || fit.y != targetY.cell)) {
            // Pushed off the guide's cell, the half cell would line up with nothing.
            fit = grid.moveToNearest(picked.item.withHalfCells(false, false), fit.x, fit.y, SNAP_RADIUS_CELLS)
        }
        if (fit != null) {
            landingX = AxisPlace(fit.x, landingX.half && fit.x == targetX.cell && fit.y == targetY.cell)
            landingY = AxisPlace(fit.y, landingY.half && fit.x == targetX.cell && fit.y == targetY.cell)
        }
        preview = fit?.grid
        landing = Landing(CellRect(landingX.cell, landingY.cell, width, height), fits = fit != null, landingX.half, landingY.half)
        val hadGuides = guides != Guides.NONE
        guides = if (fit == null) Guides.NONE else guidesFor(landingX, landingY, width, height, others, metrics.columns, metrics.rows)
        if (crossedCell || (!hadGuides && guides != Guides.NONE)) feedback.threshold()
    }

    /** Null when the item never left its cell or there was no room; it then goes back. */
    fun release(): Triple<HomeItem, Int, Int>? {
        val picked = pickup ?: return null
        releasedId = carriedId
        releasedAt = carriedPosition()
        val widget = picked.item as? HomeItem.Widget
        val moved = landingX.cell != picked.x || landingY.cell != picked.y ||
            (widget != null && (landingX.half != widget.halfCellRight || landingY.half != widget.halfCellDown))
        val fits = landing?.fits != false
        if (moved && fits) awaitingWrite = true else preview = null
        if (moved && !fits) feedback.fail(noRoomMessage) else feedback.gestureEnd()
        val placed = picked.item.withHalfCells(landingX.half, landingY.half)
        clearCarry()
        return if (moved && fits) Triple(placed, landingX.cell, landingY.cell) else null
    }

    fun cancel() {
        preview = null
        awaitingWrite = false
        clearCarry()
    }

    /** A drag or a resize starts: whatever an earlier release was waiting for no longer matters. */
    fun beginAdjusting() {
        awaitingWrite = false
        preview = null
    }

    fun showPreview(grid: HomeGrid?) {
        preview = grid
    }

    fun awaitWrite() {
        awaitingWrite = true
    }

    val isAwaitingWrite: Boolean get() = awaitingWrite

    /** The stored grid caught up with what was let go, or the write never came. */
    fun settle() {
        if (!awaitingWrite || carriedId != null) return
        awaitingWrite = false
        preview = null
    }

    /** Where [id] was let go, once: the item settles from there instead of jumping. */
    fun takeRelease(id: String): IntOffset? {
        if (id != releasedId) return null
        releasedId = null
        return releasedAt
    }

    private fun clearCarry() {
        guides = Guides.NONE
        carriedId = null
        offset = Offset.Zero
        pickup = null
        landing = null
    }
}

/** 128dp: clears the menu corner and gap, small enough that items never jump far from the finger. */
private const val SNAP_RADIUS_CELLS = 16

/** 12dp of finger travel; cells two beside a line stay reachable. */
private const val GUIDE_SNAP_CELLS = 1.5f

private fun HomeItem.withHalfCells(right: Boolean, down: Boolean): HomeItem =
    (this as? HomeItem.Widget)?.copy(halfCellRight = right, halfCellDown = down) ?: this

@Immutable
internal data class Landing(val rect: CellRect, val fits: Boolean, val halfRight: Boolean = false, val halfDown: Boolean = false)

/** Only edits glide; other target changes jump, or widgets slid down from above after a turn. */
@Composable
internal fun rememberSlotPosition(
    id: String,
    target: IntOffset,
    metrics: BoardMetrics,
    carried: Boolean,
    editing: Boolean,
    drag: BoardDrag,
): Animatable<IntOffset, AnimationVector2D> {
    val position = remember { Animatable(target, IntOffset.VectorConverter) }
    val placedIn = remember { arrayOf(metrics) }
    LaunchedEffect(target, carried, metrics) {
        if (carried) return@LaunchedEffect
        if (placedIn[0] != metrics || !editing) {
            placedIn[0] = metrics
            // A release from the old raster is in its pixels; left standing it would be used later.
            drag.takeRelease(id)
            position.snapTo(target)
            return@LaunchedEffect
        }
        drag.takeRelease(id)?.let { position.snapTo(it) }
        position.animateTo(target, Motion.quick())
    }
    return position
}
