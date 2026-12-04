package com.openvuture.palvera.ui.search

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import com.openvuture.palvera.R
import com.openvuture.palvera.launcher.SearchResult
import com.openvuture.palvera.ui.components.rememberAppIcon
import com.openvuture.palvera.ui.theme.GridMetrics
import com.openvuture.palvera.ui.theme.Palvera

/** One row shape for every kind, so results read as one list wherever they appear. */
@Composable
fun SearchResultRow(
    result: SearchResult,
    appearanceKey: Any,
    /** Only read for an app; a contact and the web fallback carry their own text. */
    label: String = "",
    onOpen: () -> Unit,
    onLongPress: (() -> Unit)? = null,
) {
    when (result) {
        is SearchResult.App -> {
            val icon = rememberAppIcon(result.app.componentKey, GridMetrics.icon, appearanceKey)
            ResultRow(
                text = label,
                onClick = onOpen,
                onLongClick = onLongPress,
                leading = {
                    if (icon != null) {
                        Image(
                            bitmap = icon.asImageBitmap(),
                            contentDescription = null,
                            modifier = Modifier.size(GridMetrics.icon),
                        )
                    }
                },
            )
        }

        is SearchResult.Contact -> ResultRow(
            text = result.name,
            onClick = onOpen,
            leading = {
                Icon(
                    Icons.Default.Person,
                    contentDescription = null,
                    modifier = Modifier.size(GridMetrics.icon),
                    tint = MaterialTheme.colorScheme.primary,
                )
            },
        )

        is SearchResult.WebSearch -> ResultRow(
            text = stringResource(R.string.search_web_for, result.query),
            onClick = onOpen,
            leading = {
                Icon(
                    Icons.Default.Search,
                    contentDescription = null,
                    modifier = Modifier.size(GridMetrics.icon),
                    tint = MaterialTheme.colorScheme.secondary,
                )
            },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ResultRow(
    text: String,
    onClick: () -> Unit,
    leading: @Composable () -> Unit,
    onLongClick: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = GridMetrics.minimumTouchTarget)
            .clip(MaterialTheme.shapes.small)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = Palvera.space.md, vertical = Palvera.space.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Palvera.space.lg),
    ) {
        leading()
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            // Named, not inherited: outside a Surface LocalContentColor is black on the dark panel.
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Stable across recompositions so a result list does not rebuild on every keystroke. */
fun SearchResult.resultKey(): String = when (this) {
    is SearchResult.App -> "app:${app.componentKey}"
    is SearchResult.Contact -> "contact:$id"
    is SearchResult.WebSearch -> "web"
}
