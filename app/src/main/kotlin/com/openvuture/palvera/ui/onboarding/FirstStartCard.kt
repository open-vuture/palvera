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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.openvuture.palvera.R
import com.openvuture.palvera.ui.components.PopoutBrightButton
import com.openvuture.palvera.ui.components.PopoutButton
import com.openvuture.palvera.ui.components.PopoutCard
import com.openvuture.palvera.ui.components.PopoutLeadButton
import com.openvuture.palvera.ui.components.PopoutSecondaryButton
import com.openvuture.palvera.ui.components.isLowScreen
import com.openvuture.palvera.ui.theme.Palvera
import com.openvuture.palvera.ui.theme.GridMetrics
import androidx.compose.ui.semantics.Role
import com.openvuture.palvera.ui.settings.SettingsIcons
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.clickable
import androidx.compose.ui.graphics.vector.ImageVector

/** A card's actions: the quiet one first, the main one in the accent. With a lead, that one takes the accent. */
class CardActions(
    val secondaryLabel: String?,
    val onSecondary: () -> Unit,
    val mainLabel: String,
    val onMain: () -> Unit,
    val secondaryIcon: ImageVector? = null,
    val mainIcon: ImageVector? = null,
    val lead: LeadAction? = null,
)

/** [shortLabel] is for a low screen, where all buttons share one row. */
class LeadAction(val label: String, val shortLabel: String, val icon: ImageVector, val onClick: () -> Unit)

/** The home screen is dimmed behind the card, and everything under it takes no touch. */
@Composable
fun FirstStartCard(
    title: String,
    paragraphs: List<String>,
    actions: CardActions,
    titleEnd: (@Composable () -> Unit)? = null,
    /** What the card lets the user pick, under its sentences. */
    options: (@Composable () -> Unit)? = null,
    /** An X in the card's top corner, for a card whose buttons are all ways onward. */
    onClose: (() -> Unit)? = null,
    /** The X counts these seconds down before it closes. */
    closeLockedSeconds: Int = 0,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.scrim.copy(alpha = CARD_SCRIM))
            .swallowTouches(),
        contentAlignment = Alignment.Center,
    ) {
        PopoutCard(
            header = {
                Box(Modifier.fillMaxWidth()) {
                    // Narrowed by the X on both sides, so it stays centred and never runs under it.
                    val beside = if (onClose != null) GridMetrics.minimumTouchTarget else 0.dp
                    Wordmark(Modifier.fillMaxWidth().padding(top = Palvera.space.sm, start = beside, end = beside))
                    onClose?.let { CornerClose(it, closeLockedSeconds, Modifier.align(Alignment.TopEnd)) }
                }
            },
            title = { Text(title) },
            titleEnd = titleEnd,
            titleStyle = MaterialTheme.typography.headlineSmall,
            // Sentences stand aside; on a sideways phone the options take the right side at full height.
            aside = options?.let { { Sentences(paragraphs) } },
            text = {
                if (options == null) {
                    // Three stacked buttons on a low screen at a large font leave the sentences less room.
                    Box(Modifier.verticalScroll(rememberScrollState())) { Sentences(paragraphs) }
                } else {
                    Box(Modifier.verticalScroll(rememberScrollState())) { options() }
                }
            },
            dismissButton = actions.secondaryLabel?.let { label ->
                {
                    if (actions.lead == null) {
                        PopoutSecondaryButton(label, actions.onSecondary, icon = actions.secondaryIcon)
                    } else {
                        PopoutBrightButton(label, actions.onSecondary, actions.secondaryIcon)
                    }
                }
            },
            confirmButton = {
                if (actions.lead == null) {
                    PopoutButton(actions.mainLabel, actions.onMain, icon = actions.mainIcon)
                } else {
                    PopoutBrightButton(actions.mainLabel, actions.onMain, actions.mainIcon)
                }
            },
            leadButton = actions.lead?.let { lead ->
                { PopoutLeadButton(if (isLowScreen()) lead.shortLabel else lead.label, lead.onClick, lead.icon) }
            },
            sideBySideWhenLow = options != null,
        )
    }
}

/** Filled like the card's other buttons (never a bare glyph on the plate), 40dp inside a 48dp touch area. */
@Composable
private fun CornerClose(onClose: () -> Unit, lockedSeconds: Int, modifier: Modifier = Modifier) {
    var secondsLeft by rememberSaveable { mutableIntStateOf(lockedSeconds) }
    // Counts only while Palvera is in front, so a page opened from the card does not eat the wait.
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (secondsLeft > 0) {
                delay(ONE_SECOND_MS)
                secondsLeft--
            }
        }
    }
    val locked = secondsLeft > 0
    val label = if (locked) pluralStringResource(R.plurals.support_note_close_in, secondsLeft, secondsLeft) else stringResource(R.string.common_close)
    Box(
        modifier = modifier
            .size(GridMetrics.minimumTouchTarget)
            .clip(MaterialTheme.shapes.small)
            .clickable(enabled = !locked, role = Role.Button, onClickLabel = label, onClick = onClose)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier.size(CLOSE_SIZE).clip(MaterialTheme.shapes.small).background(MaterialTheme.colorScheme.surface),
            contentAlignment = Alignment.Center,
        ) {
            if (locked) {
                Text(secondsLeft.toString(), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                Icon(SettingsIcons.Close, contentDescription = null, modifier = Modifier.size(CLOSE_GLYPH))
            }
        }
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
private val CLOSE_SIZE = 40.dp
private val CLOSE_GLYPH = 20.dp
private const val ONE_SECOND_MS = 1_000L
