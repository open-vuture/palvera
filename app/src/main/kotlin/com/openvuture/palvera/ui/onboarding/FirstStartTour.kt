package com.openvuture.palvera.ui.onboarding

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateOffsetAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.openvuture.palvera.R
import com.openvuture.palvera.ui.settings.SettingsColors
import com.openvuture.palvera.ui.theme.GridMetrics
import com.openvuture.palvera.ui.theme.Palvera

class TourActions(
    val onNext: () -> Unit,
    val onSkip: () -> Unit,
    val onTurnOnAlphabet: () -> Unit,
    val onOpenGestures: () -> Unit,
    val onDone: () -> Unit,
)

/** Where the tour's demos act on the real home screen. */
class TourScene(
    /** The closed corner button, in window coordinates; null while it is not drawn. */
    val cornerButton: Rect?,
    val leftHanded: Boolean,
    val isAlphabetOn: Boolean,
    /** Pulls the real app drawer out by a share of its travel, for the swipe demo. */
    val previewDrawer: (Float) -> Unit,
)

/** Only the spotlight moves; the text stays centred for every card. */
@Composable
fun FirstStartTour(step: TourStep, scene: TourScene, actions: TourActions) {
    var windowOrigin by remember { mutableStateOf(Offset.Zero) }
    val density = LocalDensity.current

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { windowOrigin = it.boundsInWindow().topLeft }
            .swallowTouches(),
    ) {
        val size = with(density) { Offset(maxWidth.toPx(), maxHeight.toPx()) }
        val target = spotlightFor(step, scene, size, windowOrigin, density)
        val center by animateOffsetAsState(target.center, tween(SPOT_MOVE_MS), label = "spot centre")
        val radius by animateFloatAsState(target.radius, tween(SPOT_MOVE_MS), label = "spot radius")

        val scrim = MaterialTheme.colorScheme.scrim
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen },
        ) {
            drawRect(scrim.copy(alpha = TOUR_SCRIM))
            if (radius > 0f) drawCircle(scrim, radius = radius, center = center, blendMode = BlendMode.Clear)
        }

        // The corner button is answered where it stands: a tap in its light goes on.
        if (step == TourStep.CornerButton && target.radius > 0f) {
            val side = with(density) { (target.radius * 2).toDp() }
            Box(
                modifier = Modifier
                    .padding(
                        start = with(density) { (target.center.x - target.radius).toDp() },
                        top = with(density) { (target.center.y - target.radius).toDp() },
                    )
                    .widthIn(min = side, max = side)
                    .heightIn(min = side, max = side)
                    .pointerInput(Unit) { detectTapGestures { actions.onNext() } },
            )
        }

        TourDemo(step, scene, target, size)
        TourText(step, scene.isAlphabetOn, actions, Modifier.align(Alignment.Center))
    }
}

@Composable
private fun TourText(step: TourStep, isAlphabetOn: Boolean, actions: TourActions, modifier: Modifier) {
    val offersAlphabet = step == TourStep.Alphabet && !isAlphabetOn
    val skip = stringResource(R.string.first_start_skip_tour)
    val next = stringResource(R.string.first_start_next)
    val (title, body, buttons) = when (step) {
        TourStep.CornerButton -> Triple(R.string.tour_corner_title, R.string.tour_corner_text, skip to actions.onSkip)
        TourStep.SwipeUp -> Triple(R.string.tour_swipe_title, R.string.tour_swipe_text, skip to actions.onSkip)
        TourStep.HoldToEdit -> Triple(R.string.tour_hold_title, R.string.tour_hold_text, skip to actions.onSkip)
        TourStep.Alphabet -> if (offersAlphabet) {
            Triple(R.string.tour_alphabet_title, R.string.tour_alphabet_text_off, stringResource(R.string.first_start_not_now) to actions.onNext)
        } else {
            Triple(R.string.tour_alphabet_title, R.string.tour_alphabet_text, skip to actions.onSkip)
        }
        TourStep.Gestures -> Triple(R.string.tour_gestures_title, R.string.tour_gestures_text, stringResource(R.string.tour_open_gestures) to actions.onOpenGestures)
    }
    val main = when (step) {
        TourStep.Alphabet -> if (offersAlphabet) stringResource(R.string.first_start_turn_on) to actions.onTurnOnAlphabet else next to actions.onNext
        TourStep.Gestures -> stringResource(R.string.tour_done) to actions.onDone
        else -> next to actions.onNext
    }

    val ink = Palvera.wallpaper.onWallpaper
    SettingsColors(alwaysDark = true) {
        Column(
            modifier = modifier.fillMaxWidth().padding(horizontal = Palvera.space.xl),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Palvera.space.md),
        ) {
            Wordmark(Modifier.fillMaxWidth().padding(bottom = Palvera.space.md))
            Text(
                text = stringResource(title),
                style = MaterialTheme.typography.headlineSmall,
                color = ink,
                textAlign = TextAlign.Center,
            )
            Text(
                text = stringResource(body),
                style = MaterialTheme.typography.bodyLarge,
                color = ink.copy(alpha = BODY_ALPHA),
                textAlign = TextAlign.Center,
            )
            Row(
                modifier = Modifier.padding(top = Palvera.space.sm),
                horizontalArrangement = Arrangement.spacedBy(Palvera.space.sm),
            ) {
                TourButton(buttons.first, buttons.second, isMain = false)
                TourButton(main.first, main.second, isMain = true)
            }
        }
    }
}

/** As big as its word; the quiet one is a lifted plate, so it stands off the dark (P01). */
@Composable
private fun TourButton(label: String, onClick: () -> Unit, isMain: Boolean) {
    Button(
        onClick = onClick,
        shape = MaterialTheme.shapes.small,
        colors = if (isMain) ButtonDefaults.buttonColors() else ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
        modifier = Modifier.heightIn(min = GridMetrics.controlHeight),
    ) { Text(label) }
}

/** Where the light falls for a card, in this layer's pixels; a radius of 0 is no light at all. */
class Spotlight(val center: Offset, val radius: Float)

private fun spotlightFor(step: TourStep, scene: TourScene, size: Offset, origin: Offset, density: Density): Spotlight =
    with(density) {
        val edgeX = if (scene.leftHanded) EDGE_INSET.toPx() else size.x - EDGE_INSET.toPx()
        when (step) {
            TourStep.CornerButton -> scene.cornerButton
                ?.let { Spotlight(it.center - origin, BUTTON_SPOT.toPx() / 2) }
                ?: Spotlight(Offset(size.x / 2, size.y / 2), 0f)
            TourStep.HoldToEdit -> Spotlight(Offset(size.x / 2, size.y * HOLD_HEIGHT_SHARE), HOLD_SPOT.toPx() / 2)
            TourStep.Alphabet -> Spotlight(Offset(edgeX, size.y * EDGE_HEIGHT_SHARE), EDGE_SPOT.toPx() / 2)
            TourStep.SwipeUp, TourStep.Gestures -> Spotlight(Offset(size.x / 2, size.y / 2), 0f)
        }
    }

/** 0.84 was too bright on the phone to read the text. */
private const val TOUR_SCRIM = 0.92f
private const val BODY_ALPHA = 0.86f
private const val SPOT_MOVE_MS = 420
/** Below the centred text and above the edit strip that appears in the corner. */
private const val HOLD_HEIGHT_SHARE = 0.755f
private const val EDGE_HEIGHT_SHARE = 0.7f
private val BUTTON_SPOT = 92.dp
private val HOLD_SPOT = 112.dp
private val EDGE_SPOT = 150.dp
private val EDGE_INSET = 20.dp
