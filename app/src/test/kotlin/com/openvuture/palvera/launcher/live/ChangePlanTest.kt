package com.openvuture.palvera.launcher.live

import com.openvuture.palvera.data.TransitionEffect
import com.openvuture.palvera.data.TransitionKind
import com.openvuture.palvera.data.TransitionSpeed
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class ChangePlanTest {

    @Test
    fun `every easing starts at 0 and ends at 1`() {
        ChangeEasing.entries.forEach {
            assertEquals(0f, it.apply(0f), 1e-6f)
            assertEquals(1f, it.apply(1f), 1e-6f)
            assertEquals(1f, it.apply(2f), 1e-6f)
        }
        assertEquals(0.5f, ChangeEasing.InOutQuad.apply(0.5f), 1e-6f)
    }

    @Test
    fun `every normal effect but the cut has a distinct shader mode`() {
        val modes = (TransitionEffect.of(TransitionKind.Normal) - TransitionEffect.Cut)
            .map { plainChangePlan(it, TransitionSpeed.Normal, 100, 200, FloatArray(3)).mode }
        assertEquals((0..8).toList(), modes.sorted())
    }

    @Test
    fun `lengths follow the speed, load takes longer`() {
        assertEquals(700f, ChangeTiming.plainMs(TransitionEffect.Fade, TransitionSpeed.Normal), 0.1f)
        assertEquals(420f, ChangeTiming.plainMs(TransitionEffect.Slide, TransitionSpeed.Fast), 0.1f)
        assertEquals(4160f, ChangeTiming.plainMs(TransitionEffect.Load, TransitionSpeed.Slow), 0.1f)
        assertEquals(3000f, ChangeTiming.depthMs(TransitionSpeed.Normal), 0.1f)
    }

    @Test
    fun `circles open away from the edges, slides come from one side`() {
        val random = Random(5)
        repeat(200) {
            val plan = plainChangePlan(TransitionEffect.Grow, TransitionSpeed.Normal, 100, 200, FloatArray(3), random)
            assertTrue(plan.centerX in 0.2f..0.8f && plan.centerY in 0.2f..0.8f)
            assertEquals(1f, kotlin.math.abs(plan.slideX) + kotlin.math.abs(plan.slideY), 0f)
        }
    }
}
