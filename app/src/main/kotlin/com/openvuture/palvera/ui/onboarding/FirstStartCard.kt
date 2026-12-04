package com.openvuture.palvera.ui.onboarding

import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.openvuture.palvera.R
import com.openvuture.palvera.ui.components.PopoutButton
import com.openvuture.palvera.ui.components.PopoutCard
import com.openvuture.palvera.ui.components.PopoutSecondaryButton
import com.openvuture.palvera.ui.theme.Palvera

/** A card's two actions: the quiet one first, the main one in the accent. */
class CardActions(
    val secondaryLabel: String,
    val onSecondary: () -> Unit,
    val mainLabel: String,
    val onMain: () -> Unit,
)

/** The home screen is dimmed behind the card, and everything under it takes no touch. */
@Composable
fun FirstStartCard(
    title: String,
    paragraphs: List<String>,
    actions: CardActions,
    titleEnd: (@Composable () -> Unit)? = null,
    /** What the card lets the user pick, under its sentences. */
    options: (@Composable () -> Unit)? = null,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.scrim.copy(alpha = CARD_SCRIM))
            .swallowTouches(),
        contentAlignment = Alignment.Center,
    ) {
        PopoutCard(
            header = { Wordmark(Modifier.fillMaxWidth().padding(top = Palvera.space.sm)) },
            title = { Text(title) },
            titleEnd = titleEnd,
            titleStyle = MaterialTheme.typography.headlineSmall,
            // Sentences stand aside; on a sideways phone the options take the right side at full height.
            aside = options?.let { { Sentences(paragraphs) } },
            text = {
                if (options == null) {
                    Sentences(paragraphs)
                } else {
                    Box(Modifier.verticalScroll(rememberScrollState())) { options() }
                }
            },
            dismissButton = { PopoutSecondaryButton(actions.secondaryLabel, actions.onSecondary) },
            confirmButton = { PopoutButton(actions.mainLabel, actions.onMain) },
            sideBySideWhenLow = options != null,
        )
    }
}

@Composable
private fun Sentences(paragraphs: List<String>) {
    Column(verticalArrangement = Arrangement.spacedBy(Palvera.space.lg)) { paragraphs.forEach { Text(it) } }
}

@Composable
fun Wordmark(modifier: Modifier = Modifier) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Image(
            painter = painterResource(R.drawable.palvera_logo),
            contentDescription = stringResource(R.string.app_name),
            colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.onSurface),
            modifier = Modifier.width(WORDMARK_WIDTH),
        )
    }
}

/** "1 of 3" at the end of an asking card's title. */
@Composable
fun StepCount(position: Int, total: Int) {
    Text(
        text = stringResource(R.string.first_start_count, position, total),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = Palvera.space.sm),
    )
}

@Composable
fun paragraphs(@StringRes vararg ids: Int): List<String> = ids.map { stringResource(it) }

/** The card is the only thing to answer; a touch beside it must not reach the home screen. */
internal fun Modifier.swallowTouches(): Modifier = pointerInput(Unit) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false).consume()
        do {
            val event = awaitPointerEvent()
            event.changes.forEach { it.consume() }
        } while (event.changes.any { it.pressed })
    }
}

/** Dark enough to read on any wallpaper; 0.62 was too bright on the phone. */
private const val CARD_SCRIM = 0.85f
private val WORDMARK_WIDTH = 240.dp
