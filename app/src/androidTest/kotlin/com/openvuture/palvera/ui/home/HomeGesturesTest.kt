package com.openvuture.palvera.ui.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.click
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.openvuture.palvera.ui.widgets.LocalHomeRepeatTap
import com.openvuture.palvera.ui.widgets.sharedTap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Home loop tap counting with real pointer input: swipe after tap, double tap on a widget target. */
@RunWith(AndroidJUnit4::class)
class HomeGesturesTest {

    @get:Rule
    val compose = createComposeRule()

    private val fired = mutableListOf<HomeGesture>()
    private var widgetTaps = 0

    private fun setUpHome(tripleTap: Boolean = false) {
        compose.setContent {
            CompositionLocalProvider(LocalHomeRepeatTap provides true) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag(HOME)
                        .homeGestures(
                            HomeGestureConfig(
                                widthPx = 1000f,
                                verticalTravelPx = 1000f,
                                edgeTravelPx = 300f,
                                edgeBandPx = 0f,
                                edgeExclusionPx = 0f,
                                cutout = null,
                                tripleTap = tripleTap,
                            ),
                        ) { event ->
                            when (event) {
                                is HomeGestureEvent.Fired -> fired += event.gesture
                                is HomeGestureEvent.DragEnd -> if (event.committed) fired += event.gesture
                                else -> Unit
                            }
                        },
                ) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(120.dp)
                            .testTag(WIDGET)
                            .sharedTap(label = "Widget", onTap = { widgetTaps++ }),
                    )
                }
            }
        }
    }

    @Test
    fun swipeAfterATapIsASwipeNotADoubleTap() {
        setUpHome()
        compose.onNodeWithTag(HOME).performTouchInput {
            click(topCenter.copy(y = height * 0.2f))
            advanceEventTime(80)
            swipeUp(startY = bottom * 0.9f, endY = top + 10f, durationMillis = 150)
        }
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(1000)

        assertFalse("double tap fired for a swipe: $fired", HomeGesture.DoubleTap in fired)
        assertTrue("swipe lost: $fired", HomeGesture.SwipeUp in fired)
    }

    @Test
    fun twoTapsOnEmptySpaceAreADoubleTap() {
        setUpHome()
        compose.onNodeWithTag(HOME).performTouchInput { doubleClick(topCenter.copy(y = height * 0.2f)) }
        compose.mainClock.advanceTimeBy(1000)

        assertEquals(listOf(HomeGesture.DoubleTap), fired)
    }

    @Test
    fun doubleTapOnAWidgetReachesTheHomeScreenAndNotTheWidget() {
        setUpHome()
        compose.onNodeWithTag(WIDGET).performTouchInput { doubleClick() }
        compose.mainClock.advanceTimeBy(1000)

        assertEquals(listOf(HomeGesture.DoubleTap), fired)
        assertEquals(0, widgetTaps)
    }

    @Test
    fun singleTapOnAWidgetIsTheWidgetsOnceTheWindowHasPassed() {
        setUpHome()
        compose.onNodeWithTag(WIDGET).performTouchInput { click() }
        compose.mainClock.advanceTimeBy(1000)

        assertEquals(1, widgetTaps)
        assertTrue(fired.isEmpty())
    }

    @Test
    fun tripleTapOnAWidgetIsTheHomeScreensOnly() {
        setUpHome(tripleTap = true)
        compose.onNodeWithTag(WIDGET).performTouchInput {
            click()
            advanceEventTime(100)
            click()
            advanceEventTime(100)
            click()
        }
        compose.mainClock.advanceTimeBy(1000)

        assertEquals(listOf(HomeGesture.TripleTap), fired)
        assertEquals(0, widgetTaps)
    }

    @Test
    fun aFlickStartingOnAWidgetIsASwipeAndNotAWidgetTap() {
        setUpHome()
        compose.onNodeWithTag(WIDGET).performTouchInput {
            swipeUp(startY = centerY, endY = centerY - 40.dp.toPx(), durationMillis = 20)
        }
        compose.mainClock.advanceTimeBy(1000)

        assertEquals(0, widgetTaps)
    }

    @Test
    fun aLongPressJustAfterATapIsStillALongPress() {
        setUpHome()
        compose.onNodeWithTag(HOME).performTouchInput {
            val spot = topCenter.copy(y = height * 0.2f)
            click(spot)
            advanceEventTime(80)
            down(spot)
            advanceEventTime(viewConfiguration.longPressTimeoutMillis + 100)
            up()
        }
        compose.mainClock.advanceTimeBy(1000)

        assertEquals(listOf(HomeGesture.LongPress), fired)
    }

    @Test
    fun aSwipeAfterTwoTapsComesAfterTheDoubleTap() {
        setUpHome(tripleTap = true)
        compose.onNodeWithTag(HOME).performTouchInput {
            val spot = topCenter.copy(y = height * 0.2f)
            click(spot)
            advanceEventTime(80)
            click(spot)
            advanceEventTime(80)
            swipeUp(startY = bottom * 0.9f, endY = top + 10f, durationMillis = 150)
        }
        compose.mainClock.advanceTimeBy(1000)

        assertEquals(listOf(HomeGesture.DoubleTap, HomeGesture.SwipeUp), fired)
    }

    private companion object {
        const val HOME = "home"
        const val WIDGET = "widget"
    }
}
