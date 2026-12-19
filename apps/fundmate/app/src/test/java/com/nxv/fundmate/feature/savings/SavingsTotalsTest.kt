package com.nxv.fundmate.feature.savings

import com.nxv.fundmate.core.model.SavingsGoal
import com.nxv.fundmate.core.model.SavingsMove
import org.junit.Assert.assertEquals
import org.junit.Test

class SavingsTotalsTest {
    private fun goal(id: String, target: Long, saved: Long) = SavingsGoal(
        id = id,
        name = id,
        target = target,
        createdAt = 0,
        moves = listOf(SavingsMove("m-$id", id, saved, 0, 0))
    )

    @Test fun totalsAddUpAllGoals() {
        val totals = SavingsTotals.of(
            listOf(goal("a", 20_000_000, 13_000_000), goal("b", 5_000_000, 5_000_000), goal("c", 30_000_000, 9_000_000))
        )
        assertEquals(27_000_000L, totals.saved)
        assertEquals(55_000_000L, totals.target)
        assertEquals(49, totals.percent)
        assertEquals(3, totals.goalCount)
    }

    @Test fun overSavedGoalDoesNotHideALaggingOne() {
        val totals = SavingsTotals.of(listOf(goal("a", 1_000_000, 3_000_000), goal("b", 1_000_000, 0)))
        assertEquals(3_000_000L, totals.saved)
        assertEquals(50, totals.percent)
    }

    @Test fun noGoalsIsAllZero() {
        assertEquals(SavingsTotals(0, 0, 0, 0), SavingsTotals.of(emptyList()))
    }

    @Test fun percentIsFlooredSoAlmostDoneIsNotDone() {
        assertEquals(99, SavingsTotals.of(listOf(goal("a", 1_000, 999))).percent)
    }
}
