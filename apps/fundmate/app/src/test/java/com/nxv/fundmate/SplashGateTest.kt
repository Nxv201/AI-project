package com.nxv.fundmate

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SplashGateTest {
    private var time = 1_000L
    private val gate = SplashGate(maxMillis = 1_500) { time }

    @Test
    fun `ac53 stays until the first screen has loaded`() {
        time += 400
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
