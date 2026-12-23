package com.nxv.fundmate.core.domain

import com.nxv.fundmate.core.model.ExpenseShare
import org.junit.Assert.assertEquals
import org.junit.Test

class SplitCalculatorTest {
    @Test fun evenSplit() = assertEquals(
        listOf(ExpenseShare("a", 100_000), ExpenseShare("b", 100_000), ExpenseShare("c", 100_000)),
        SplitCalculator.split(300_000, listOf("a", "b", "c"))
    )

    @Test fun ac4_remainderGoesToFirstParticipants() {
        val shares = SplitCalculator.split(100_000, listOf("a", "b", "c"))
        assertEquals(listOf(33_334L, 33_333L, 33_333L), shares.map { it.amount })
        assertEquals(100_000L, shares.sumOf { it.amount })
    }

    @Test fun singleParticipantTakesAll() = assertEquals(
        listOf(ExpenseShare("a", 7)),
        SplitCalculator.split(7, listOf("a"))
    )

    @Test fun amountSmallerThanParticipants() =
        assertEquals(listOf(1L, 1L, 0L), SplitCalculator.split(2, listOf("a", "b", "c")).map { it.amount })

    @Test(expected = IllegalArgumentException::class)
    fun noParticipantsRejected() {
        SplitCalculator.split(10, emptyList())
    }

    @Test(expected = IllegalArgumentException::class)
    fun duplicateParticipantsRejected() {
        SplitCalculator.split(10, listOf("a", "a"))
    }

    @Test fun ac148_belowZero_theFirstOnesTakeTheExtraDongToo() {
        assertEquals(listOf(-34L, -33L, -33L), SplitCalculator.signedAmounts(-100, 3))
        assertEquals(listOf(-1L, 0L, 0L), SplitCalculator.signedAmounts(-1, 3))
        assertEquals(listOf(34L, 33L, 33L), SplitCalculator.signedAmounts(100, 3))
    }

    @Test(expected = IllegalArgumentException::class)
    fun signedAmounts_ofNothing_isRejected() {
        SplitCalculator.signedAmounts(0, 3)
    }

    @Test fun amounts_byCount() = assertEquals(listOf(34L, 33L, 33L), SplitCalculator.amounts(100, 3))
}
