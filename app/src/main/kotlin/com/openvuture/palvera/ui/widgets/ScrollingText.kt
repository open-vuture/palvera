package com.openvuture.palvera.ui.widgets

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.MarqueeSpacing
import androidx.compose.foundation.basicMarquee
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp

/** Marquee only when overflowing; a third of default speed so it reads as text. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ScrollingText(
    text: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        style = style,
        color = color,
        maxLines = 1,
        softWrap = false,
        // Width comes from the caller; filling here pushes the icon out of the title row.
        modifier = modifier
            .basicMarquee(
                iterations = Int.MAX_VALUE,
                repeatDelayMillis = REPEAT_DELAY_MS,
                initialDelayMillis = INITIAL_DELAY_MS,
                spacing = MarqueeSpacing(GAP),
                velocity = VELOCITY,
            ),
    )
}

/** A third of the platform's 30dp per second. */
private val VELOCITY = 10.dp

/** Long enough to read the beginning before it moves, and before it comes round again. */
private const val INITIAL_DELAY_MS = 2_000
private const val REPEAT_DELAY_MS = 2_000

/** Clear separation between the end of the line and its next pass. */
private val GAP = 48.dp
