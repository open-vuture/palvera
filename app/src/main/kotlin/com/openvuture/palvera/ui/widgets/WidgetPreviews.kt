package com.openvuture.palvera.ui.widgets

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import kotlinx.coroutines.delay
import java.time.LocalDateTime

/** The shared preview time: previews run no ticker and take no tap. */
val LocalPreviewTime = compositionLocalOf<LocalDateTime?> { null }

/** One minute ticker for every preview inside [content]. */
@Composable
fun ProvidePreviewTime(content: @Composable () -> Unit) {
    val now by produceState(LocalDateTime.now()) {
        while (true) {
            delay(millisUntilNext(perSecond = false))
            value = LocalDateTime.now()
        }
    }
    CompositionLocalProvider(LocalPreviewTime provides now) { content() }
}
