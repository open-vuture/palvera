package com.openvuture.palvera.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.zIndex
import com.openvuture.palvera.R
import com.openvuture.palvera.ui.theme.GridMetrics

/** Order handed over once on release: writing each swap pulls the row from under the finger. */
@Composable
fun <T> ReorderableColumn(
    items: List<T>,
    keyOf: (T) -> Any,
    onReorder: (List<T>) -> Unit,
    row: @Composable (item: T, handle: Modifier) -> Unit,
) {
    var dragging by remember { mutableStateOf<Any?>(null) }
    var draft by remember { mutableStateOf(items) }
    var offset by remember { mutableFloatStateOf(0f) }
    val heights = remember { mutableStateMapOf<Any, Int>() }
    // True until the store returns the new order, so the row does not jump back meanwhile.
    var settling by remember { mutableStateOf(false) }
    LaunchedEffect(items) { settling = false }
    val shown = if (dragging != null || settling) draft else items
    val currentItems by rememberUpdatedState(items)
    val currentReorder by rememberUpdatedState(onReorder)

    Column {
        for (item in shown) {
            val key = keyOf(item)
            // Keyed, or a swap hands the running drag to the neighbour's slot and cancels it.
            key(key) {
                val lifted = key == dragging
                val reorderLabel = stringResource(R.string.settings_reorder)
                val moveUpLabel = stringResource(R.string.settings_move_up)
                val moveDownLabel = stringResource(R.string.settings_move_down)
                val handle = Modifier
                    .size(GridMetrics.minimumTouchTarget)
                    // Accessibility actions reorder one place at a time without a finger.
                    .semantics {
                        contentDescription = reorderLabel
                        customActions = listOfNotNull(
                            CustomAccessibilityAction(moveUpLabel) { moveByOne(currentItems, key, -1, keyOf, currentReorder) }
                                .takeIf { currentItems.indexOfFirst { keyOf(it) == key } > 0 },
                            CustomAccessibilityAction(moveDownLabel) { moveByOne(currentItems, key, 1, keyOf, currentReorder) }
                                .takeIf { currentItems.indexOfFirst { keyOf(it) == key } < currentItems.lastIndex },
                        )
                    }
                    .pointerInput(key) {
                        detectDragGestures(
                            onDragStart = {
                                draft = currentItems
                                dragging = key
                                offset = 0f
                            },
                            onDrag = { change, amount ->
                                change.consume()
                                offset += amount.y
                                val index = draft.indexOfFirst { keyOf(it) == key }
                                val below = draft.getOrNull(index + 1)?.let { heights[keyOf(it)] }
                                val above = draft.getOrNull(index - 1)?.let { heights[keyOf(it)] }
                                // Swap past half the neighbour's height, carrying the offset so the row stays under the finger.
                                if (below != null && offset > below / 2f) {
                                    draft = draft.swapped(index, index + 1)
                                    offset -= below
                                } else if (above != null && offset < -above / 2f) {
                                    draft = draft.swapped(index, index - 1)
                                    offset += above
                                }
                            },
                            onDragEnd = {
                                if (draft.map(keyOf) != currentItems.map(keyOf)) {
                                    settling = true
                                    currentReorder(draft)
                                }
                                dragging = null
                                offset = 0f
                            },
                            onDragCancel = {
                                dragging = null
                                offset = 0f
                            },
                        )
                    }

                Column(
                    modifier = Modifier
                        .onSizeChanged { heights[key] = it.height }
                        .zIndex(if (lifted) 1f else 0f)
                        .graphicsLayer { translationY = if (lifted) offset else 0f }
                        .clip(MaterialTheme.shapes.small)
                        // The lifted row takes the card's highest step, so it reads as picked up.
                        .background(if (lifted) MaterialTheme.colorScheme.surfaceContainerHighest else Color.Transparent),
                ) {
                    row(item, handle)
                }
            }
        }
    }
}

/** The grip a row is dragged by; [modifier] is the handle [ReorderableColumn] hands the row. */
@Composable
fun DragHandle(modifier: Modifier) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Icon(
            imageVector = SettingsIcons.Grip,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun <T> moveByOne(items: List<T>, key: Any, by: Int, keyOf: (T) -> Any, onReorder: (List<T>) -> Unit): Boolean {
    val index = items.indexOfFirst { keyOf(it) == key }
    if (index < 0 || index + by !in items.indices) return false
    onReorder(items.swapped(index, index + by))
    return true
}

private fun <T> List<T>.swapped(from: Int, to: Int): List<T> {
    val result = toMutableList()
    result[from] = this[to]
    result[to] = this[from]
    return result
}
