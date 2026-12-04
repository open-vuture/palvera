package com.openvuture.palvera.ui.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.dp
import com.openvuture.palvera.data.WallpaperFit

/** What a picture fit looks like, as a drawing, so nobody has to read a sentence per option. */

@Composable
fun WallpaperFitTile(fit: WallpaperFit) {
    val frame = MaterialTheme.colorScheme.outline
    val picture = MaterialTheme.colorScheme.primary.copy(alpha = PICTURE_ALPHA)

    Canvas(modifier = Modifier.fillMaxWidth().height(TILE_HEIGHT)) {
        val frameWidth = size.height * SCREEN_RATIO
        val left = (size.width - frameWidth) / 2f
        val outline = Size(frameWidth, size.height)

        drawRoundRect(
            color = frame,
            topLeft = Offset(left, 0f),
            size = outline,
            cornerRadius = CornerRadius(CORNER_PX),
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = FRAME_STROKE_PX),
        )

        when (fit) {
            // Covers the frame; the picture's own edges are outside it.
            WallpaperFit.Fill -> drawRoundRect(
                color = picture,
                topLeft = Offset(left, 0f),
                size = outline,
                cornerRadius = CornerRadius(CORNER_PX),
            )
            // The whole picture, with a band above and below it.
            WallpaperFit.Fit -> drawRect(
                color = picture,
                topLeft = Offset(left, size.height * 0.28f),
                size = Size(frameWidth, size.height * 0.44f),
            )
            // Pulled to the frame's shape: same coverage, drawn as a squeezed grid.
            WallpaperFit.Stretch -> {
                drawRoundRect(
                    color = picture,
                    topLeft = Offset(left, 0f),
                    size = outline,
                    cornerRadius = CornerRadius(CORNER_PX),
                )
                for (fraction in listOf(0.3f, 0.5f, 0.7f)) {
                    drawRect(
                        color = frame,
                        topLeft = Offset(left, size.height * fraction),
                        size = Size(frameWidth, FRAME_STROKE_PX),
                    )
                }
            }
        }
    }
}

private val TILE_HEIGHT = 46.dp

/** Roughly a phone, so a fit tile is judged against the shape it will really be applied to. */
private const val SCREEN_RATIO = 0.5f
private const val CORNER_PX = 6f
private const val FRAME_STROKE_PX = 2f

private const val PICTURE_ALPHA = 0.55f

