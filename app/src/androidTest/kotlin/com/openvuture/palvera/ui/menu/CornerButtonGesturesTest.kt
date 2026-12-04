package com.openvuture.palvera.ui.menu

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.click
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.openvuture.palvera.ui.home.HomeGesture
import com.openvuture.palvera.ui.home.HomeGestureConfig
import com.openvuture.palvera.ui.home.HomeGestureEvent
import com.openvuture.palvera.ui.home.homeGestures
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** A bound gesture belongs to the button; unbound leaves a plain button and a swipe home. */
@RunWith(AndroidJUnit4::class)
class CornerButtonGesturesTest {

    @get:Rule
    val compose = createComposeRule()

    private val buttonGestures = mutableListOf<HomeGesture>()
    private val homeGestures = mutableListOf<HomeGesture>()
    private var taps = 0

    private fun setUp(config: CornerButtonGestureConfig) {
        compose.setContent {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .homeGestures(
                        HomeGestureConfig(
                            widthPx = 1000f,
                            verticalTravelPx = 600f,
                            edgeTravelPx = 300f,
                            edgeBandPx = 0f,
                            edgeExclusionPx = 0f,
                            cutout = null,
                        ),
                    ) { event ->
                        when (event) {
                            is HomeGestureEvent.Fired -> homeGestures += event.gesture
                            is HomeGestureEvent.DragEnd -> if (event.committed) homeGestures += event.gesture
                            else -> Unit
                        }
                    },
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(64.dp)
                        .testTag(BUTTON)
                        .cornerButtonGestures(
                            config,
                            remember { MutableInteractionSource() },
                            onTap = { taps++ },
                            onGesture = { buttonGestures += it },
                        ),
                )
            }
        }
    }

    private fun settle() {
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(1000)
    }

    @Test
    fun unboundTapOpensAtOnceAndNothingElse() {
        setUp(CornerButtonGestureConfig.None)
        compose.onNodeWithTag(BUTTON).performTouchInput { click() }
        settle()

        assertEquals(1, taps)
        assertEquals(emptyList<HomeGesture>(), buttonGestures)
        assertEquals(emptyList<HomeGesture>(), homeGestures)
    }

    @Test
    fun doubleTapIsTheButtonsAndOpensNothing() {
        setUp(CornerButtonGestureConfig(doubleTap = true))
        compose.onNodeWithTag(BUTTON).performTouchInput { doubleClick() }
        settle()

        assertEquals(0, taps)
        assertEquals(listOf(HomeGesture.ButtonDoubleTap), buttonGestures)
        assertEquals(emptyList<HomeGesture>(), homeGestures)
    }

    @Test
    fun singleTapStillOpensOnceTheRepeatWindowHasPassed() {
        setUp(CornerButtonGestureConfig(doubleTap = true, tripleTap = true))
        compose.onNodeWithTag(BUTTON).performTouchInput { click() }
        settle()

        assertEquals(1, taps)
        assertEquals(emptyList<HomeGesture>(), buttonGestures)
        assertEquals(emptyList<HomeGesture>(), homeGestures)
    }

    @Test
    fun threeTapsAreATripleTap() {
        setUp(CornerButtonGestureConfig(doubleTap = true, tripleTap = true))
        compose.onNodeWithTag(BUTTON).performTouchInput {
            click()
            advanceEventTime(100)
            click()
            advanceEventTime(100)
            click()
        }
        settle()

        assertEquals(0, taps)
        assertEquals(listOf(HomeGesture.ButtonTripleTap), buttonGestures)
    }

    @Test
    fun boundHoldFiresAndIsNotATapOrTheHomeLongPress() {
        setUp(CornerButtonGestureConfig(hold = true))
        compose.onNodeWithTag(BUTTON).performTouchInput { longClick() }
        settle()

        assertEquals(0, taps)
        assertEquals(listOf(HomeGesture.ButtonHold), buttonGestures)
        assertEquals(emptyList<HomeGesture>(), homeGestures)
    }

    @Test
    fun boundVerticalSwipeIsTheButtonsNotTheDrawers() {
        setUp(CornerButtonGestureConfig(swipeVertical = true))
        compose.onNodeWithTag(BUTTON).performTouchInput {
            swipeUp(startY = center.y, endY = center.y - 400f, durationMillis = 200)
        }
        settle()

        assertEquals(listOf(HomeGesture.ButtonSwipeVertical), buttonGestures)
        assertEquals(emptyList<HomeGesture>(), homeGestures)
        assertEquals(0, taps)
    }

    @Test
    fun unboundVerticalSwipeStillReachesTheHomeScreen() {
        setUp(CornerButtonGestureConfig(swipeHorizontal = true))
        compose.onNodeWithTag(BUTTON).performTouchInput {
            swipeUp(startY = center.y, endY = center.y - 400f, durationMillis = 200)
        }
        settle()

        assertEquals(emptyList<HomeGesture>(), buttonGestures)
        assertEquals(listOf(HomeGesture.SwipeUp), homeGestures)
    }

    @Test
    fun tapThenSwipeIsTheTapAloneAndNoDrawer() {
        setUp(CornerButtonGestureConfig(doubleTap = true))
        compose.onNodeWithTag(BUTTON).performTouchInput {
            click()
            advanceEventTime(80)
            swipeUp(startY = center.y, endY = center.y - 400f, durationMillis = 200)
        }
        settle()

        assertEquals(1, taps)
        assertEquals(emptyList<HomeGesture>(), buttonGestures)
        assertEquals(emptyList<HomeGesture>(), homeGestures)
    }

    @Test
    fun twoTapsThenAHoldSettleTheDoubleTap() {
        setUp(CornerButtonGestureConfig(doubleTap = true, tripleTap = true))
        compose.onNodeWithTag(BUTTON).performTouchInput {
            click()
            advanceEventTime(100)
            click()
            advanceEventTime(100)
            longClick()
        }
        settle()

        assertEquals(0, taps)
        assertEquals(listOf(HomeGesture.ButtonDoubleTap), buttonGestures)
        assertEquals(emptyList<HomeGesture>(), homeGestures)
    }

    @Test
    fun horizontalSwipeFiresOnce() {
        setUp(CornerButtonGestureConfig(swipeHorizontal = true))
        compose.onNodeWithTag(BUTTON).performTouchInput {
            swipeLeft(startX = center.x, endX = center.x - 400f, durationMillis = 200)
        }
        settle()

        assertEquals(listOf(HomeGesture.ButtonSwipeHorizontal), buttonGestures)
        assertEquals(0, taps)
    }

    private companion object {
        const val BUTTON = "button"
    }
}
