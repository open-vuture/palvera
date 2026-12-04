package com.openvuture.palvera.ui.settings

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Shape
import com.openvuture.palvera.data.IconShape
import com.openvuture.palvera.launcher.IconGeometry

/** Icon outline shape for previews; same [IconGeometry] points as the renderer, so they match. */
@Composable
fun IconShape.composeShape(): Shape = when (this) {
    IconShape.Block -> MaterialTheme.shapes.small
    IconShape.Rounded -> RoundedCornerShape(percent = ROUNDED_PERCENT)
    IconShape.Round -> CircleShape
    else -> polygonShapes.getOrPut(this) { polygonShape(this) }
}

private fun polygonShape(shape: IconShape): Shape {
    val polygon = requireNotNull(IconGeometry.polygonOf(shape)) { "$shape has no polygon" }
    return GenericShape { size, _ ->
        for (i in polygon.indices step 2) {
            val x = polygon[i] * size.width
            val y = polygon[i + 1] * size.height
            if (i == 0) moveTo(x, y) else lineTo(x, y)
        }
        close()
    }
}

private val polygonShapes = java.util.concurrent.ConcurrentHashMap<IconShape, Shape>()

private const val ROUNDED_PERCENT = 25
