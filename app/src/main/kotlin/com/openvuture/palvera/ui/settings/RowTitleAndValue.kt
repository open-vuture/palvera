package com.openvuture.palvera.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.openvuture.palvera.R
import com.openvuture.palvera.ui.theme.Palvera

/** The value shows only if it fits whole; otherwise the popout shows it. */
@Composable
fun RowTitleAndValue(
    title: String,
    value: String?,
    titleStyle: TextStyle,
    modifier: Modifier = Modifier,
    experimental: Boolean = false,
) {
    val gap = Palvera.space.md
    Layout(
        modifier = modifier,
        content = {
            // A long name wraps rather than being cut; the value then has no room and stays out.
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Palvera.space.sm),
            ) {
                Text(title, style = titleStyle, modifier = Modifier.weight(1f, fill = false))
                if (experimental) {
                    Icon(
                        imageVector = SettingsIcons.Experimental,
                        contentDescription = stringResource(R.string.settings_badge_experimental),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(EXPERIMENTAL_ICON),
                    )
                }
            }
            if (value != null) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        },
    ) { measurables, constraints ->
        val width = constraints.maxWidth
        val gapPx = gap.roundToPx()
        val titleMeasurable = measurables[0]
        val valueMeasurable = measurables.getOrNull(1)
        val titleWidth = titleMeasurable.maxIntrinsicWidth(Constraints.Infinity)
        val valueWidth = valueMeasurable?.maxIntrinsicWidth(Constraints.Infinity) ?: 0
        val showsValue = valueMeasurable != null && titleWidth + gapPx + valueWidth <= width

        val loose = constraints.copy(minWidth = 0)
        val titlePlaceable = titleMeasurable.measure(loose.copy(maxWidth = if (showsValue) width - gapPx - valueWidth else width))
        val valuePlaceable = if (showsValue) valueMeasurable?.measure(loose.copy(maxWidth = valueWidth)) else null
        val height = maxOf(titlePlaceable.height, valuePlaceable?.height ?: 0)

        layout(width, height) {
            titlePlaceable.placeRelative(0, (height - titlePlaceable.height) / 2)
            valuePlaceable?.placeRelative(width - valuePlaceable.width, (height - valuePlaceable.height) / 2)
        }
    }
}

/** About the height of the row text's capitals, so the flask reads as part of the name. */
private val EXPERIMENTAL_ICON = 18.dp
