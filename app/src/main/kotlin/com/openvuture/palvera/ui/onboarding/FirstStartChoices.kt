package com.openvuture.palvera.ui.onboarding

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.openvuture.palvera.R
import com.openvuture.palvera.data.Hand
import com.openvuture.palvera.data.ThemeMode
import com.openvuture.palvera.ui.components.PackRow
import com.openvuture.palvera.ui.settings.OptionRow
import com.openvuture.palvera.ui.theme.Palvera
import kotlinx.coroutines.flow.StateFlow

/** How the app icons are drawn, as the first start offers it: Palvera's own set or each app's. */
enum class IconLook { Palicons, Own }

/** Each card holds its pick until Next writes it; Back leaves the setting untouched. */
class SetupChoices(
    val theme: () -> ThemeMode,
    val iconLook: () -> IconLook,
    val hand: () -> Hand,
    /** The colours icons are drawn in; the samples are drawn again when they change (a new theme). */
    val iconColors: () -> StateFlow<Any?>,
    /** A few of the user's apps drawn in [IconLook]; empty until the colours are known. Not for the main thread. */
    val iconSamples: suspend (IconLook, sizePx: Int) -> List<Bitmap>,
    val onTheme: (ThemeMode) -> Unit,
    val onIconLook: (IconLook) -> Unit,
    val onHand: (Hand) -> Unit,
    val onBack: () -> Unit,
)

@Composable
fun ThemeCard(choices: SetupChoices) {
    var inHand by rememberSaveable { mutableStateOf(choices.theme()) }
    ChoiceCard(
        title = stringResource(R.string.first_start_theme_title),
        text = stringResource(R.string.first_start_theme_text),
        onBack = choices.onBack,
        onNext = { choices.onTheme(inHand) },
    ) {
        ThemeMode.entries.forEach { mode ->
            OptionRow(stringResource(mode.shortRes), MaterialTheme.typography.bodyLarge, mode == inHand) { inHand = mode }
        }
    }
}

@Composable
fun IconsCard(choices: SetupChoices) {
    var inHand by rememberSaveable { mutableStateOf(choices.iconLook()) }
    val samples = remember { mutableStateMapOf<IconLook, List<ImageBitmap>>() }
    val sampleEdge = with(LocalDensity.current) { SAMPLE_EDGE.roundToPx() }
    val colors by remember { choices.iconColors() }.collectAsState()
    LaunchedEffect(colors) {
        if (colors == null) return@LaunchedEffect
        IconLook.entries.forEach { look ->
            // Empty means nothing to draw yet: the row keeps its height and waits for the next colours.
            choices.iconSamples(look, sampleEdge).takeIf { it.isNotEmpty() }?.let { samples[look] = it.map(Bitmap::asImageBitmap) }
        }
    }
    ChoiceCard(
        title = stringResource(R.string.first_start_icons_title),
        text = stringResource(R.string.first_start_icons_text),
        onBack = choices.onBack,
        onNext = { choices.onIconLook(inHand) },
    ) {
        IconLook.entries.forEach { look ->
            val label = stringResource(if (look == IconLook.Palicons) R.string.first_start_icons_palicons else R.string.settings_icon_pack_none)
            PackRow(label, samples[look], look == inHand) { inHand = look }
        }
    }
}

@Composable
fun HandCard(choices: SetupChoices) {
    var inHand by rememberSaveable { mutableStateOf(choices.hand()) }
    ChoiceCard(
        title = stringResource(R.string.first_start_hand_title),
        text = stringResource(R.string.first_start_hand_text),
        onBack = choices.onBack,
        onNext = { choices.onHand(inHand) },
    ) {
        Hand.entries.forEach { hand ->
            OptionRow(stringResource(hand.labelRes), MaterialTheme.typography.bodyLarge, hand == inHand) { inHand = hand }
        }
    }
}

@Composable
private fun ChoiceCard(title: String, text: String, onBack: () -> Unit, onNext: () -> Unit, options: @Composable () -> Unit) {
    FirstStartCard(
        title = title,
        paragraphs = listOf(text),
        actions = CardActions(stringResource(R.string.common_back), onBack, stringResource(R.string.first_start_next), onNext),
        options = {
            // The popout list's gap between options.
            Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(Palvera.space.sm)) { options() }
        },
    )
}

/** The icon pack popout's sample size, so the two read alike. */
private val SAMPLE_EDGE = 36.dp
