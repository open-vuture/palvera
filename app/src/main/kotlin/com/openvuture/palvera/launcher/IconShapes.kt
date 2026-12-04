package com.openvuture.palvera.launcher

import android.graphics.Path
import android.graphics.RectF
import com.openvuture.palvera.data.IconShape

/** One outline for every icon, never the pack's own, so the grid does not mix shapes. */
object IconShapes {
    fun pathFor(shape: IconShape, bounds: RectF, blockRadiusPx: Float): Path {
        val polygon = IconGeometry.polygonOf(shape)
            ?: return Path().apply {
                val radius = shape.cornerRadiusPx(bounds.width(), blockRadiusPx)
                addRoundRect(bounds, radius, radius, Path.Direction.CW)
            }
        return Path().apply {
            for (i in polygon.indices step 2) {
                val x = bounds.left + polygon[i] * bounds.width()
                val y = bounds.top + polygon[i + 1] * bounds.height()
                if (i == 0) moveTo(x, y) else lineTo(x, y)
            }
            close()
        }
    }
}
