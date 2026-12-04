package com.openvuture.palvera.ui.settings

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.openvuture.palvera.ui.theme.Palvera

/** Options as real renders of the first app; placeholder until a render lands. */
@Composable
fun <T> SampleStrip(
    title: String,
    options: List<T>,
    selected: T,
    labelOf: @Composable (T) -> String,
    sampleOf: suspend (T, sizePx: Int) -> Bitmap?,
    refreshKey: Any,
    placeholder: @Composable (T) -> Unit,
    onSelect: (T) -> Unit,
) {
    val edge = with(LocalDensity.current) { SAMPLE_ICON.roundToPx() }
    var samples by remember { mutableStateOf<Map<T, ImageBitmap>>(emptyMap()) }
    LaunchedEffect(refreshKey) {
        for (option in options) {
            val sample = sampleOf(option, edge) ?: continue
            samples = samples + (option to sample.asImageBitmap())
        }
    }
    val lift = MaterialTheme.colorScheme.surfaceContainerHighest
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = options.indexOf(selected).coerceAtLeast(0))

    // The title and its strip are one setting, so one tile.
    Column {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge.copy(fontSize = ROW_TEXT),
            modifier = Modifier.padding(start = Palvera.space.lg, end = Palvera.space.lg, top = Palvera.space.md),
        )
        LazyRow(
            state = listState,
            modifier = Modifier.fillMaxWidth().selectableGroup(),
            contentPadding = PaddingValues(horizontal = Palvera.space.lg, vertical = Palvera.space.md),
            horizontalArrangement = Arrangement.spacedBy(Palvera.space.sm),
        ) {
            items(options) { option ->
                val isChosen = option == selected
                val label = labelOf(option)
                Box(
                    modifier = Modifier
                        .size(SAMPLE_TILE)
                        .clip(MaterialTheme.shapes.small)
                        // Only the chosen tile is lifted; accent or ink fills broke colours or icons.
                        .background(if (isChosen) lift else Color.Transparent)
                        .selectable(selected = isChosen, role = Role.RadioButton, onClick = { onSelect(option) })
                        .semantics { contentDescription = label },
                    contentAlignment = Alignment.Center,
                ) {
                    val sample = samples[option]
                    if (sample != null) {
                        Image(sample, contentDescription = null, modifier = Modifier.size(SAMPLE_ICON))
                    } else {
                        placeholder(option)
                    }
                }
            }
        }
    }
}

@Composable
fun OutlinePlaceholder(shape: Shape) {
    Box(modifier = Modifier.size(SAMPLE_ICON).background(MaterialTheme.colorScheme.surface, shape))
}

private val SAMPLE_TILE = 64.dp
private val SAMPLE_ICON = 44.dp
