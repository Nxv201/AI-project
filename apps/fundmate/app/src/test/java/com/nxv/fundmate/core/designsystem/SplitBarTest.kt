package com.nxv.fundmate.core.designsystem

import org.junit.Assert.assertEquals
import org.junit.Test

class SplitBarTest {
    @Test fun surplusGrowsRight() {
        assertEquals(SplitBar(0f, 2f / 3f), splitBar(200_000, 300_000))
    }

    @Test fun shortfallGrowsLeft() {
        assertEquals(SplitBar(1f, 0f), splitBar(-300_000, 300_000))
    }

    @Test fun zeroBalanceOrZeroMaxIsEmpty() {
        assertEquals(SplitBar(0f, 0f), splitBar(0, 300_000))
        assertEquals(SplitBar(0f, 0f), splitBar(50_000, 0))
    }

    @Test fun neverExceedsFullHalf() {
        assertEquals(SplitBar(0f, 1f), splitBar(500_000, 300_000))
    }
}
