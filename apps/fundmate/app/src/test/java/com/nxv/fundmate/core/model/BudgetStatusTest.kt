package com.nxv.fundmate.core.model

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

/** Spec release 2, criterion 7 (cảnh báo). */
class BudgetStatusTest {
    private val food = Budget(Category.FOOD, 1_000_000)

    private fun status(spent: Long) = BudgetStatus(food, spent)

    @Test fun ac7_1_eightyPercent_isNear() {
        assertEquals(BudgetLevel.NEAR, status(800_000).level)
        assertEquals(BudgetLevel.OK, status(799_999).level)
        assertEquals(BudgetLevel.NEAR, status(1_000_000).level)
    }

    @Test fun ac7_2_oneDongOver_isOverByOne() {
        val over = status(1_000_001)
        assertEquals(BudgetLevel.OVER, over.level)
        assertEquals(1L, over.overBy)
        assertEquals(1f, over.progress)
    }

    @Test fun ac6_1_and_7_3_budgetWithNothingSpentThisMonth_isOkAndListed() {
        // Only last month's spending was given to MonthSummary of this month: nothing here.
        val thisMonth = MonthSummary.from(emptyList())

        val statuses = BudgetStatus.of(listOf(food), thisMonth)

        assertEquals(listOf(BudgetStatus(food, 0)), statuses)
        assertEquals(BudgetLevel.OK, statuses.single().level)
    }

    @Test fun spentComesFromThatMonthsCategoryTotal() {
        val tx = Transaction("a", TransactionType.EXPENSE, 900_000, Category.FOOD, "", LocalDate.of(2026, 12, 1), 1)

        val status = BudgetStatus.of(listOf(food), MonthSummary.from(listOf(tx))).single()

        assertEquals(900_000L, status.spent)
        assertEquals(BudgetLevel.NEAR, status.level)
    }
}
