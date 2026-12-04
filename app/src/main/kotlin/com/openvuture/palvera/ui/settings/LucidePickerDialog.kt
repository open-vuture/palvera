package com.openvuture.palvera.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Icon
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.openvuture.palvera.R
import com.openvuture.palvera.launcher.svg.LucideIcon
import com.openvuture.palvera.ui.theme.GridMetrics
import com.openvuture.palvera.ui.theme.OverlayMetrics
import com.openvuture.palvera.ui.theme.Palvera
import kotlinx.coroutines.delay
import com.openvuture.palvera.ui.components.PopoutSecondaryButton
import com.openvuture.palvera.ui.components.PopoutButton
import com.openvuture.palvera.ui.components.PopoutDialog

/** Search is debounced and off the main thread; tiles build vectors off-thread on first view. */
@Composable
fun LucidePickerDialog(lucide: LucideAccess, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var icons by remember { mutableStateOf<List<LucideIcon>>(emptyList()) }
    var inHand by rememberSaveable { mutableStateOf<String?>(null) }

    LaunchedEffect(query) {
        if (query.isNotEmpty()) delay(SEARCH_PAUSE_MS)
        icons = lucide.search(query)
    }

    PopoutDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.menu_glyph_lucide)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Palvera.space.lg)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(stringResource(R.string.menu_search_icons)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = GridMetrics.minimumTouchTarget + Palvera.space.sm),
                    modifier = Modifier.fillMaxWidth().height(OverlayMetrics.maxListHeight),
                    contentPadding = PaddingValues(vertical = Palvera.space.xs),
                    horizontalArrangement = Arrangement.spacedBy(Palvera.space.sm),
                    verticalArrangement = Arrangement.spacedBy(Palvera.space.sm),
                ) {
                    items(icons, key = { it.name }) { icon ->
                        LucideTile(icon, lucide.vectorOf, isChosen = icon.name == inHand, onClick = { inHand = icon.name })
                    }
                }
            }
        },
        confirmButton = {
            // Only an icon still in the list: a search that hid the marked one leaves nothing to save.
            val chosen = inHand?.takeIf { name -> icons.any { it.name == name } }
            PopoutButton(stringResource(R.string.common_save), { chosen?.let(onPick) }, enabled = chosen != null)
        },
        dismissButton = { PopoutSecondaryButton(stringResource(R.string.common_cancel), onDismiss) },
        // A list that wants the height: split beside its title and actions on a phone held sideways.
        splitWhenLow = true,
    )
}

@Composable
private fun LucideTile(icon: LucideIcon, vectorOf: suspend (LucideIcon) -> ImageVector?, isChosen: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    var vector by remember(icon.name) { mutableStateOf<ImageVector?>(null) }
    LaunchedEffect(icon.name) { vector = vectorOf(icon) }

    Box(
        modifier = Modifier
            .aspectRatio(1f)
            .clip(MaterialTheme.shapes.small)
            .background(if (isChosen) colors.primary else colors.surface)
            .clickable(onClick = onClick)
            .semantics { contentDescription = icon.name },
        contentAlignment = Alignment.Center,
    ) {
        vector?.let {
            Icon(it, contentDescription = null, tint = if (isChosen) colors.onPrimary else colors.onSurface, modifier = Modifier.size(ICON_SIZE))
        }
    }
}

private const val SEARCH_PAUSE_MS = 150L
private val ICON_SIZE = 24.dp
