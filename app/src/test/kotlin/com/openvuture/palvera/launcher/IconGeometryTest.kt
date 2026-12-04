package com.openvuture.palvera.launcher

import com.openvuture.palvera.data.IconShape
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IconGeometryTest {

    @Test
    fun `rounded squares are drawn by radius, not as a polygon`() {
        for (shape in listOf(IconShape.Block, IconShape.Rounded, IconShape.Round)) {
            assertNull(shape.name, IconGeometry.polygonOf(shape))
        }
    }

    @Test
    fun `every polygon spans the unit square edge to edge`() {
        for (shape in IconShape.entries) {
            val polygon = IconGeometry.polygonOf(shape) ?: continue
            val xs = polygon.filterIndexed { i, _ -> i % 2 == 0 }
            val ys = polygon.filterIndexed { i, _ -> i % 2 == 1 }
            assertEquals(shape.name, 0f, xs.min(), 1e-4f)
            assertEquals(shape.name, 1f, xs.max(), 1e-4f)
            assertEquals(shape.name, 0f, ys.min(), 1e-4f)
            assertEquals(shape.name, 1f, ys.max(), 1e-4f)
        }
    }

    @Test
    fun `the centre is inside and the corner outside every non-square shape`() {
        for (shape in IconShape.entries) {
            if (shape == IconShape.Block) continue
            val corner = shape.cornerRadiusPx(1f, 0f)
            assertTrue(shape.name, IconGeometry.contains(shape, corner, 0.5f, 0.5f))
            assertFalse(shape.name, IconGeometry.contains(shape, corner, 0.01f, 0.01f))
        }
    }

    @Test
    fun `a teardrop keeps its one tight corner at the bottom right`() {
        assertTrue(IconGeometry.contains(IconShape.Teardrop, 0.5f, 0.93f, 0.93f))
        assertFalse(IconGeometry.contains(IconShape.Teardrop, 0.5f, 0.03f, 0.97f))
    }
}
