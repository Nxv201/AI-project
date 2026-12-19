package com.nxv.fundmate.core.designsystem

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MotionTest {
    @Test
    fun `animations are off only when the duration scale is zero`() {
        assertFalse(shouldAnimate(0f))
        assertTrue(shouldAnimate(1f))
        assertTrue(shouldAnimate(0.5f))
    }

    @Test
    fun `confetti is deterministic and has the requested count`() {
        val a = confettiParticles(seed = 7, count = 20)
        assertEquals(20, a.size)
        assertEquals(a, confettiParticles(seed = 7, count = 20))
        assertTrue(a != confettiParticles(seed = 8, count = 20))
    }
}
