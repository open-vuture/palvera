package com.openvuture.palvera.launcher

import com.openvuture.palvera.data.IconShape
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin

/** Icon outlines on a unit square, shared by renderer, previews and probe; testable. */
object IconGeometry {

    /** Closed polygon in 0..1; null for rounded squares, drawn by corner radius instead. */
    fun polygonOf(shape: IconShape): FloatArray? = polygons.getOrPut(shape) { sample(shape) ?: return null }

    /** [cornerFraction] only applies to the rounded squares. */
    fun contains(shape: IconShape, cornerFraction: Float, x: Float, y: Float): Boolean {
        val polygon = polygonOf(shape) ?: return insideRoundedSquare(x, y, 1f, cornerFraction.coerceIn(0f, 0.5f))
        return insidePolygon(polygon, x, y)
    }

    private val polygons = java.util.concurrent.ConcurrentHashMap<IconShape, FloatArray>()

    private fun sample(shape: IconShape): FloatArray? = when (shape) {
        IconShape.Block, IconShape.Rounded, IconShape.Round -> null
        IconShape.Squircle -> superellipse(SQUIRCLE_EXPONENT, SQUIRCLE_EXPONENT)
        IconShape.Cylinder -> superellipse(CYLINDER_SIDE_EXPONENT, CYLINDER_TOP_EXPONENT)
        IconShape.Teardrop -> roundedCorners(topLeft = 0.5f, topRight = 0.5f, bottomRight = TEARDROP_TIP, bottomLeft = 0.5f)
        IconShape.Arch -> roundedCorners(topLeft = 0.5f, topRight = 0.5f, bottomRight = ARCH_FOOT, bottomLeft = ARCH_FOOT)
        IconShape.Pebble -> polar { angle -> 1f + 0.06f * cos(2 * (angle - PI.toFloat() / 4)) + 0.025f * cos(3 * angle) }
        IconShape.Clover -> polar { angle -> 1f - 0.09f * cos(4 * angle) }
        IconShape.Cookie -> polar { angle -> 1f + 0.055f * cos(7 * (angle + PI.toFloat() / 2)) }
        IconShape.Hexagon -> roundedPolygon(sides = 6, rotation = 0f)
        IconShape.Octagon -> roundedPolygon(sides = 8, rotation = PI.toFloat() / 8)
    }?.let(::fitToUnit)

    /** |x|^a + |y|^b = 1: a = b is a squircle, a large a with a small b flattens the sides. */
    private fun superellipse(sideExponent: Float, topExponent: Float): FloatArray {
        val points = FloatArray(SAMPLES * 2)
        for (i in 0 until SAMPLES) {
            val t = 2 * PI.toFloat() * i / SAMPLES
            val c = cos(t)
            val s = sin(t)
            points[2 * i] = sign(c) * abs(c).pow(2f / sideExponent)
            points[2 * i + 1] = sign(s) * abs(s).pow(2f / topExponent)
        }
        return points
    }

    /** A radius per angle around the centre, as a share of the shape's own size. */
    private fun polar(radius: (Float) -> Float): FloatArray {
        val points = FloatArray(SAMPLES * 2)
        for (i in 0 until SAMPLES) {
            val t = 2 * PI.toFloat() * i / SAMPLES
            val r = radius(t)
            points[2 * i] = r * cos(t)
            points[2 * i + 1] = r * sin(t)
        }
        return points
    }

    /** A square with its own radius per corner, each a share of the side (0.5 is a full quarter circle). */
    private fun roundedCorners(topLeft: Float, topRight: Float, bottomRight: Float, bottomLeft: Float): FloatArray {
        val perCorner = SAMPLES / 4
        val points = ArrayList<Float>(SAMPLES * 2)
        // Clockwise in screen space from the top-right corner; each corner sweeps a quarter turn.
        val corners = listOf(
            Triple(1f - topRight, topRight, topRight) to -PI / 2,
            Triple(1f - bottomRight, 1f - bottomRight, bottomRight) to 0.0,
            Triple(bottomLeft, 1f - bottomLeft, bottomLeft) to PI / 2,
            Triple(topLeft, topLeft, topLeft) to PI,
        )
        for ((corner, start) in corners) {
            val (cx, cy, r) = corner
            for (i in 0..perCorner) {
                val t = start + (PI / 2) * i / perCorner
                points += cx + r * cos(t).toFloat()
                points += cy + r * sin(t).toFloat()
            }
        }
        return points.toFloatArray()
    }

    /** A regular polygon whose corners are filleted, so it reads as a shape and not as a cut. */
    private fun roundedPolygon(sides: Int, rotation: Float): FloatArray {
        val vertices = List(sides) { i ->
            val t = rotation + 2 * PI.toFloat() * i / sides
            cos(t) to sin(t)
        }
        val perCorner = SAMPLES / sides
        val points = ArrayList<Float>(SAMPLES * 2)
        for (i in vertices.indices) {
            val (px, py) = vertices[(i - 1 + sides) % sides]
            val (vx, vy) = vertices[i]
            val (nx, ny) = vertices[(i + 1) % sides]
            // Enter and leave the corner a share of the edge away from it, bend through the vertex.
            val ax = vx + (px - vx) * POLYGON_FILLET
            val ay = vy + (py - vy) * POLYGON_FILLET
            val bx = vx + (nx - vx) * POLYGON_FILLET
            val by = vy + (ny - vy) * POLYGON_FILLET
            for (step in 0..perCorner) {
                val u = step.toFloat() / perCorner
                val inv = 1 - u
                points += inv * inv * ax + 2 * inv * u * vx + u * u * bx
                points += inv * inv * ay + 2 * inv * u * vy + u * u * by
            }
        }
        return points.toFloatArray()
    }

    private fun fitToUnit(points: FloatArray): FloatArray {
        var minX = Float.MAX_VALUE
        var minY = Float.MAX_VALUE
        var maxX = -Float.MAX_VALUE
        var maxY = -Float.MAX_VALUE
        for (i in points.indices step 2) {
            minX = min(minX, points[i]); maxX = max(maxX, points[i])
            minY = min(minY, points[i + 1]); maxY = max(maxY, points[i + 1])
        }
        val width = maxX - minX
        val height = maxY - minY
        return FloatArray(points.size) { i ->
            if (i % 2 == 0) (points[i] - minX) / width else (points[i] - minY) / height
        }
    }

    private fun insidePolygon(polygon: FloatArray, x: Float, y: Float): Boolean {
        var inside = false
        var j = polygon.size - 2
        for (i in polygon.indices step 2) {
            val xi = polygon[i]
            val yi = polygon[i + 1]
            val xj = polygon[j]
            val yj = polygon[j + 1]
            if ((yi > y) != (yj > y) && x < (xj - xi) * (y - yi) / (yj - yi) + xi) inside = !inside
            j = i
        }
        return inside
    }

    /** Enough points that no edge shows a facet at the largest icon size. */
    private const val SAMPLES = 144

    private const val SQUIRCLE_EXPONENT = 4.2f
    private const val CYLINDER_SIDE_EXPONENT = 12f
    private const val CYLINDER_TOP_EXPONENT = 2.4f
    private const val TEARDROP_TIP = 0.14f
    private const val ARCH_FOOT = 0.12f

    /** Share of an edge each fillet takes from both ends of it. */
    private const val POLYGON_FILLET = 0.22f
}
