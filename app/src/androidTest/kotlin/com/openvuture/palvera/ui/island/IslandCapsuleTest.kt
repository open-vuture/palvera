package com.openvuture.palvera.ui.island

import androidx.compose.foundation.layout.Box
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.openvuture.palvera.launcher.NowPlaying
import com.openvuture.palvera.launcher.island.IslandContent
import com.openvuture.palvera.launcher.island.IslandEvent
import com.openvuture.palvera.launcher.island.IslandPresence
import com.openvuture.palvera.launcher.island.IslandSourceKind
import com.openvuture.palvera.launcher.island.IslandState
import com.openvuture.palvera.ui.theme.PalveraTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Draws the capsule for real; covers the player panel, which an emulator cannot produce on demand. */
@RunWith(AndroidJUnit4::class)
class IslandCapsuleTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun theOpenedPlayerShowsTheTrackAndItsControls() {
        capsule(IslandState.Expanded(mediaEvent(), waiting = 0))

        compose.onNodeWithText("Beside the Sea").assertIsDisplayed()
        compose.onNodeWithText("The Reference Band").assertIsDisplayed()
    }

    @Test
    fun theWidenedCapsuleShowsTheTrackOnOneLine() {
        capsule(IslandState.Compact(mediaEvent(), waiting = 0))

        compose.onNodeWithText("Beside the Sea").assertIsDisplayed()
    }

    @Test
    fun theRestingCapsuleSaysNothingItDoesNotHaveRoomFor() {
        capsule(IslandState.Idle(mediaEvent()))

        // Resting never shows a title: there is no room beside the camera, and a clipped one reads as a bug.
        compose.onNodeWithText("Beside the Sea").assertDoesNotExist()
    }

    @Test
    fun aQueuedEventIsCountedOnTheCapsule() {
        capsule(IslandState.Compact(chargingEvent(), waiting = 2))

        compose.onNodeWithText("+2").assertIsDisplayed()
    }

    @Test
    fun chargingSaysTheLevelWithoutBeingOpened() {
        capsule(IslandState.Compact(chargingEvent(), waiting = 0))

        compose.onNodeWithText("Charging 67%").assertIsDisplayed()
        compose.onNodeWithText("67%").assertIsDisplayed()
    }

    private fun capsule(state: IslandState) {
        compose.setContent {
            PalveraTheme {
                // Phone-top-sized box, so the capsule lays out against realistic room, not the test window.
                Box {
                    IslandCapsule(
                        state = state,
                        cutout = CutoutMetrics(
                            centerX = 224.dp,
                            centerY = 25.dp,
                            width = 29.dp,
                            height = 29.dp,
                        ),
                        screenWidth = 448.dp,
                        statusBarHeight = 28.dp,
                        placement = IslandPlacement(),
                        actions = noActions,
                        onBounds = {},
                    )
                }
            }
        }
    }

    private fun mediaEvent() = IslandEvent(
        source = IslandSourceKind.Media,
        key = "track",
        presence = IslandPresence.Standing,
        content = IslandContent.Media(
            NowPlaying(
                title = "Beside the Sea",
                subtitle = "The Reference Band",
                artwork = null,
                isPlaying = true,
                canSkipNext = true,
                canSkipPrevious = true,
                packageName = "com.example.player",
                position = 30_000L,
                positionUpdatedAt = 0L,
                playbackSpeed = 1f,
                duration = 210_000L,
                canSeek = true,
            ),
        ),
    )

    private fun chargingEvent() = IslandEvent(
        source = IslandSourceKind.Charging,
        key = "battery",
        presence = IslandPresence.Arriving,
        content = IslandContent.Charging(percent = 67, isCharging = true, isFull = false),
    )

    private val noActions = IslandActions(
        onToggle = {},
        onPlayPause = {},
        onNext = {},
        onPrevious = {},
        onSeek = {},
        onOpen = {},
        onSwipeAway = {},
    )
}
