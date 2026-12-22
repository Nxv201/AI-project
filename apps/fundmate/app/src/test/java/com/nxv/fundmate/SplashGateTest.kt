package com.nxv.fundmate

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SplashGateTest {
    private var time = 5_000L
    private val gate = SplashGate(minMillis = 1_000, maxMillis = 1_500) { time }

    @Test
    fun `ac53 stays for the minimum time when the first screen loads fast`() {
        gate.open()
        time += 999
        assertTrue(gate.isClosed)
        time += 1
        assertFalse(gate.isClosed)
    }

    @Test
    fun `ac53 leaves as soon as the first screen loads after the minimum time`() {
        time += 1_200
        assertTrue(gate.isClosed)
        gate.open()
        assertFalse(gate.isClosed)
    }

    @Test
    fun `ac54 leaves after the time limit even when nothing has loaded`() {
        time += 1_499
        assertTrue(gate.isClosed)
        time += 1
        assertFalse(gate.isClosed)
    }
}
