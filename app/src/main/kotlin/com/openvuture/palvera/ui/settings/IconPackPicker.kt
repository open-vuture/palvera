package com.openvuture.palvera.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.openvuture.palvera.launcher.IconPack
import com.openvuture.palvera.ui.components.IconPackDialog

/** Opens over settings, so settings is still there once a pack is picked. */
@Composable
fun IconPackPicker(setup: IconSetup, selected: String?, onDismiss: () -> Unit) {
    var packs by remember { mutableStateOf(emptyList<IconPack>()) }
    val samples = remember { mutableStateMapOf<String?, List<ImageBitmap>>() }
    val sampleEdge = with(LocalDensity.current) { SAMPLE_EDGE.roundToPx() }

    LaunchedEffect(Unit) {
        packs = setup.packs()
        // One pack at a time: a filter takes up to a second, rows fill in as each finishes.
        for (pack in listOf<String?>(null) + packs.map { it.packageName }) {
            samples[pack] = setup.packSamples(pack, sampleEdge).map { it.asImageBitmap() }
        }
    }

    IconPackDialog(
        packs = packs,
        samples = samples,
        selected = selected,
        onPick = { pack ->
            setup.onPickPack(pack)
            onDismiss()
        },
        onDismiss = onDismiss,
    )
}

private val SAMPLE_EDGE = 36.dp
