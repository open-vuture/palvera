package com.openvuture.palvera.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import com.openvuture.palvera.R
import com.openvuture.palvera.data.WeatherPlace
import com.openvuture.palvera.launcher.widgets.PlaceSuggestion
import com.openvuture.palvera.ui.components.PopoutDialog
import com.openvuture.palvera.ui.components.PopoutSecondaryButton
import com.openvuture.palvera.ui.settings.NavigationRow
import com.openvuture.palvera.ui.theme.GridMetrics
import com.openvuture.palvera.ui.theme.Palvera
import kotlinx.coroutines.delay

private sealed interface PlaceSearch {
    data object Waiting : PlaceSearch
    data object Searching : PlaceSearch
    data object NoneFound : PlaceSearch
    data object Offline : PlaceSearch
    data class Found(val places: List<PlaceSuggestion>) : PlaceSearch
}

@Composable
internal fun PlacePopoutRow(
    title: String,
    value: String,
    placeholder: String,
    search: suspend (String) -> List<PlaceSuggestion>?,
    onPick: (WeatherPlace) -> Unit,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    NavigationRow(title = title, value = value.ifEmpty { placeholder }, onClick = { open = true })
    if (!open) return

    var text by rememberSaveable { mutableStateOf("") }
    var state by remember { mutableStateOf<PlaceSearch>(PlaceSearch.Waiting) }
    LaunchedEffect(text) {
        val query = text.trim()
        if (query.length < MIN_LETTERS) {
            state = PlaceSearch.Waiting
            return@LaunchedEffect
        }
        // Asked once the typing pauses, not for every letter.
        delay(TYPING_PAUSE_MS)
        state = PlaceSearch.Searching
        val places = search(query)
        state = when {
            places == null -> PlaceSearch.Offline
            places.isEmpty() -> PlaceSearch.NoneFound
            else -> PlaceSearch.Found(places)
        }
    }
    val pick = { place: WeatherPlace ->
        open = false
        onPick(place)
    }
    PopoutDialog(
        onDismissRequest = { open = false },
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Palvera.space.sm)) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    placeholder = { Text(placeholder) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    // Enter takes the best match, as a tap on the first row would.
                    keyboardActions = KeyboardActions(onSearch = { (state as? PlaceSearch.Found)?.places?.first()?.let { pick(it.place) } }),
                    modifier = Modifier.fillMaxWidth(),
                )
                when (val shown = state) {
                    PlaceSearch.Waiting -> Unit
                    PlaceSearch.Searching -> StatusLine(stringResource(R.string.widget_weather_searching))
                    PlaceSearch.NoneFound -> StatusLine(stringResource(R.string.widget_weather_no_place, text.trim()))
                    PlaceSearch.Offline -> StatusLine(stringResource(R.string.widget_weather_offline))
                    is PlaceSearch.Found -> shown.places.forEach { suggestion -> PlaceRow(suggestion) { pick(suggestion.place) } }
                }
            }
        },
        confirmButton = {},
        dismissButton = { PopoutSecondaryButton(stringResource(R.string.common_cancel), { open = false }) },
    )
}

/** Filled like a choice popout's option, so it reads as something to tap. */
@Composable
private fun PlaceRow(suggestion: PlaceSuggestion, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = GridMetrics.minimumTouchTarget)
            .clip(MaterialTheme.shapes.small)
            .background(colors.surface)
            .clickable(onClick = onClick)
            .padding(horizontal = Palvera.space.lg, vertical = Palvera.space.sm),
        verticalArrangement = Arrangement.Center,
    ) {
        Text(suggestion.place.name, style = MaterialTheme.typography.bodyLarge, color = colors.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (suggestion.region.isNotEmpty()) {
            Text(suggestion.region, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun StatusLine(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

private const val MIN_LETTERS = 2
private const val TYPING_PAUSE_MS = 350L
