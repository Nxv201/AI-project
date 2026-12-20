package com.nxv.fundmate.core.model

import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Test

/** Spec release 2, criterion 7 (cảnh báo). Since 1.2.0 there is no "gần vượt" level: only within or over. */
class BudgetStatusTest {
    private val food = Budget(Category.FOOD, 1_000_000)

    private fun status(spent: Long) = BudgetStatus(food, spent)

    @Test fun spendingUpToTheLimit_isOk() {
        assertEquals(BudgetLevel.OK, status(800_000).level)
        assertEquals(BudgetLevel.OK, status(1_000_000).level)
        assertEquals(0L, status(1_000_000).remaining)
        assertEquals(200_000L, status(800_000).remaining)
    }

    @Test fun ac7_2_oneDongOver_isOverByOne() {
        val over = status(1_000_001)
        assertEquals(BudgetLevel.OVER, over.level)
        assertEquals(1L, over.overBy)
        assertEquals(0L, over.remaining)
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
        assertEquals(BudgetLevel.OK, status.level)
    }

    @Test fun limitsIn_takesTheLatestEntryNotAfterTheMonth_andDropsEndedOnes() {
        val entries = listOf(
            BudgetEntry("FOOD", 0, 1_000_000),
            BudgetEntry("FOOD", 202612, 1_500_000),
            BudgetEntry("BILLS", 202611, 500_000),
            BudgetEntry("BILLS", 202612, 0)
        )

        assertEquals(
            mapOf("FOOD" to 1_000_000L, "BILLS" to 500_000L),
            BudgetEntry.limitsIn(entries, YearMonth.of(2026, 11))
        )
        assertEquals(mapOf("FOOD" to 1_500_000L), BudgetEntry.limitsIn(entries, YearMonth.of(2027, 3)))
        assertEquals(202612, BudgetEntry.key(YearMonth.of(2026, 12)))
    }
}
