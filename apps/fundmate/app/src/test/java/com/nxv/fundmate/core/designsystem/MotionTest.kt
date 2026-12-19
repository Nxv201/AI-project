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
    fun `count up starts at from and ends exactly at to`() {
        assertEquals(100L, countUpValue(100L, 900L, 0f))
        assertEquals(900L, countUpValue(100L, 900L, 1f))
        assertEquals(500L, countUpValue(100L, 900L, 0.5f))
    }

    @Test
    fun `count up has no rounding drift on huge amounts`() {
        val big = 9_999_999_999_999L
        assertEquals(big, countUpValue(0L, big, 1f))
    }

    @Test
    fun `count up can go down`() {
        assertEquals(700L, countUpValue(900L, 500L, 0.5f))
        assertEquals(500L, countUpValue(900L, 500L, 1f))
    }

    @Test
    fun `confetti is deterministic and has the requested count`() {
        val a = confettiParticles(seed = 7, count = 20)
        assertEquals(20, a.size)
        assertEquals(a, confettiParticles(seed = 7, count = 20))
        assertTrue(a != confettiParticles(seed = 8, count = 20))
    }
}
