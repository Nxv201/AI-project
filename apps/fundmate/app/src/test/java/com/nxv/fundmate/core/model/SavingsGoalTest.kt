package com.nxv.fundmate.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SavingsGoalTest {
    private fun goal(vararg moves: Long) = SavingsGoal(
        "g",
        "Mua xe",
        20_000_000,
        0,
        moves.mapIndexed { i, amount -> SavingsMove("m$i", "g", amount, 0, i.toLong()) }
    )

    @Test fun progressAndLeft() {
        val g = goal(5_000_000, 1_000_000, -2_000_000)
        assertEquals(4_000_000L, g.saved)
        assertEquals(16_000_000L, g.left)
        assertEquals(20, g.percent)
        assertFalse(g.isReached)
    }

    @Test fun almostThere_isNotRoundedUpTo100() {
        assertEquals(99, goal(19_999_999).percent)
    }

    @Test fun overTarget_isReached_andCapped() {
        val g = goal(25_000_000)
        assertTrue(g.isReached)
        assertEquals(0L, g.left)
        assertEquals(100, g.percent)
        assertEquals(1f, g.progress)
    }
}
