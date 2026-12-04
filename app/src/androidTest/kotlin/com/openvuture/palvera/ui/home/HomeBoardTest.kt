package com.openvuture.palvera.ui.home

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.openvuture.palvera.data.NativeWidget
import com.openvuture.palvera.data.WidgetKind
import com.openvuture.palvera.launcher.home.GridItem
import com.openvuture.palvera.launcher.home.HomeGrid
import com.openvuture.palvera.launcher.home.HomeItem
import com.openvuture.palvera.ui.BoardRaster
import com.openvuture.palvera.ui.WidgetCells
import com.openvuture.palvera.ui.components.Feedback
import com.openvuture.palvera.ui.components.IconLoader
import com.openvuture.palvera.ui.components.LocalFeedback
import com.openvuture.palvera.ui.components.LocalIconLoader
import com.openvuture.palvera.ui.theme.PalveraTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.abs

/** Board under real pointer input: a 400 x 600dp board holds 50 x 75 square cells of 8dp. */
@RunWith(AndroidJUnit4::class)
class HomeBoardTest {

    @get:Rule
    val compose = createComposeRule()

    private val drops = mutableListOf<Triple<HomeItem, Int, Int>>()
    private val resizes = mutableListOf<Triple<WidgetKind, Int, Int>>()
    private val edited = mutableListOf<WidgetKind>()
    private val editing = mutableStateOf(false)

    private val clock = HomeItem.Widget(WidgetKind.Native(NativeWidget.Clock), width = 20, height = 10)

    private fun setBoard(grid: HomeGrid, editing: Boolean = false) {
        this.editing.value = editing
        compose.setContent {
            PalveraTheme {
                CompositionLocalProvider(
                    LocalFeedback provides Feedback(showMessage = {}, vibrate = {}),
                    LocalIconLoader provides NoIcons,
                ) {
                    val density = LocalDensity.current
                    val raster = with(density) {
                        BoardRaster.fitting(BOARD_WIDTH.roundToPx(), BOARD_HEIGHT.roundToPx(), density.density)
                    }
                    HomeBoard(
                        grid = grid,
                        raster = raster,
                        editing = this.editing.value,
                        actions = HomeBoardActions(
                            onDrop = { item, column, row -> drops += Triple(item, column, row) },
                            onResize = { kind, bounds -> resizes += Triple(kind, bounds.width, bounds.height) },
                            minimumCells = { WidgetCells(1, 1) },
                            onWidgetOptions = { edited += it },
                        ),
                        widgetContent = { widget, modifier -> Box(modifier.testTag("content:${widget.id}")) },
                        modifier = Modifier
                            .requiredSize(BOARD_WIDTH, BOARD_HEIGHT)
                            .testTag(BOARD),
                    )
                }
            }
        }
    }

    private fun grid(vararg items: GridItem) = HomeGrid(COLUMNS, ROWS, items.toList())

    @Test
    fun aWidgetKeepsHalfAGutter() {
        setBoard(grid(GridItem(clock, 30, 0)))

        val board = compose.onNodeWithTag(BOARD).getUnclippedBoundsInRoot()
        val widget = compose.onNodeWithTag("content:${clock.id}").getUnclippedBoundsInRoot()
        assertNear(CELL * 30 + GUTTER / 2, widget.left - board.left)
        assertNear(CELL * 20 - GUTTER, widget.right - widget.left)
        // Square: as many dp per cell down as across.
        assertNear(CELL * 10 - GUTTER, widget.bottom - widget.top)
    }

    @Test
    fun draggingAWidgetReportsTheCellItWasReleasedOver() {
        setBoard(grid(GridItem(clock, 20, 0)), editing = true)

        compose.onNodeWithTag("content:${clock.id}").performTouchInput {
            down(center)
            advanceEventTime(viewConfiguration.longPressTimeoutMillis + LONG_PRESS_MARGIN_MS)
            // In steps, as a finger would: the preview is rebuilt as each cell is crossed.
            repeat(DRAG_STEPS) { moveBy(Offset(-(CELL * 20).toPx() / DRAG_STEPS, 0f)) }
            up()
        }

        compose.runOnIdle { assertEquals(listOf(Triple<HomeItem, Int, Int>(clock, 0, 0)), drops) }
    }

    @Test
    fun aTapInEditModeOpensTheWidgetsEditorAtOnce() {
        setBoard(grid(GridItem(clock, 0, 0)), editing = true)

        compose.onNodeWithTag("content:${clock.id}").performTouchInput { click() }

        compose.runOnIdle { assertEquals(listOf(clock.kind), edited) }
    }

    @Test
    fun editModeDrawsNoPlatesUntilSomethingIsCarried() {
        setBoard(grid(GridItem(clock, 0, 0)))
        editing.value = true

        compose.onNodeWithTag(DROP_TARGET_TAG).assertDoesNotExist()
    }

    @Test
    fun growingAWidgetStopsAtTheLastRow() {
        val player = HomeItem.Widget(WidgetKind.App(APP_WIDGET_ID), width = 30, height = 10)
        setBoard(grid(GridItem(player, 0, 55)), editing = true)
        compose.onNodeWithTag("content:${player.id}").performTouchInput { click() }

        compose.onNodeWithContentDescription("Resize from the bottom").performTouchInput {
            down(center)
            // Forty rows down from row 65: only ten are there.
            repeat(DRAG_STEPS) { moveBy(Offset(0f, (CELL * 40).toPx() / DRAG_STEPS)) }
            up()
        }

        compose.runOnIdle { assertEquals(listOf(Triple(player.kind, 30, 20)), resizes) }
        compose.onNodeWithTag("content:${player.id}").assertExists()
    }

    private fun assertNear(expected: Dp, actual: Dp) {
        if (abs(expected.value - actual.value) > TOLERANCE_DP) {
            throw AssertionError("expected $expected, was $actual")
        }
    }

    private object NoIcons : IconLoader {
        override fun cached(componentKey: String, sizePx: Int): Bitmap? = null
        override fun render(componentKey: String, sizePx: Int): Bitmap? = null
    }

    private companion object {
        const val BOARD = "board"
        const val COLUMNS = 50
        const val ROWS = 75
        val BOARD_WIDTH = 400.dp
        val BOARD_HEIGHT = 600.dp
        val CELL = 8.dp
        val GUTTER = 8.dp
        const val TOLERANCE_DP = 1f
        const val LONG_PRESS_MARGIN_MS = 100L
        const val DRAG_STEPS = 8
        const val APP_WIDGET_ID = 42
    }
}
