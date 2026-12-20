package com.nxv.fundmate.core.model

import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Budget detail: what counts, the pace and the day-by-day totals (AC38). */
class BudgetDetailTest {
    private val dec = YearMonth.of(2026, 12)
    private val period = BudgetPeriod.month(dec)
    private val today = LocalDate.of(2026, 12, 20)

    private fun tx(
        id: String,
        amount: Long,
        day: Int,
        category: Category = Category.FOOD,
        type: TransactionType = TransactionType.EXPENSE,
        createdAt: Long = 1
    ) = Transaction(id, type, amount, category, "", dec.atDay(day), createdAt)

    @Test fun ac38_dailySafeAndProjection() {
        val detail = BudgetDetail.of(
            Category.FOOD.id,
            5_000_000,
            listOf(tx("a", 1_000_000, 3), tx("b", 2_100_000, 15)),
            period,
            today
        )

        assertEquals(3_100_000L, detail.spent)
        assertEquals(1_900_000L, detail.remaining)
        assertEquals(158_333L, detail.pace.dailySafe)
        assertEquals(155_000L, detail.pace.dailySpent)
        assertEquals(4_805_000L, detail.pace.projected)
        assertEquals(12, detail.daysLeft)
        assertTrue(detail.isCurrent)
    }

    @Test fun onlyExpensesOfTheCategoryCount_newestFirst() {
        val detail = BudgetDetail.of(
            Category.FOOD.id,
            1_000_000,
            listOf(
                tx("old", 100_000, 2),
                tx("other", 500_000, 5, category = Category.GROUP_FUND),
                tx("income", 900_000, 6, category = Category.SALARY, type = TransactionType.INCOME),
                tx("new", 200_000, 10),
                tx("same-day-later", 50_000, 10, createdAt = 2)
            ),
            period,
            today
        )

        assertEquals(listOf("same-day-later", "new", "old"), detail.items.map { it.id })
        assertEquals(350_000L, detail.spent)
    }

    @Test fun allExpenses_countsEveryCategoryButNotAdjustments() {
        val detail = BudgetDetail.of(
            Budget.ALL_EXPENSES_ID,
            2_000_000,
            listOf(
                tx("a", 100_000, 2),
                tx("b", 500_000, 5, category = Category.GROUP_FUND),
                tx("fix", 700_000, 6, category = Category.ADJUSTMENT_OUT)
            ),
            period,
            today
        )

        assertEquals(600_000L, detail.spent)
        assertEquals(listOf("b", "a"), detail.items.map { it.id })
    }

    @Test fun cumulative_hasOneTotalPerDayUpToToday() {
        val detail = BudgetDetail.of(
            Category.FOOD.id,
            1_000_000,
            listOf(tx("a", 100_000, 1), tx("b", 50_000, 3), tx("c", 25_000, 3)),
            period,
            LocalDate.of(2026, 12, 4)
        )

        assertEquals(listOf(100_000L, 100_000L, 175_000L, 175_000L), detail.cumulative)
    }

    @Test fun pastMonth_coversEveryDay_andHasNoProjectionRole() {
        val detail = BudgetDetail.of(
            Category.FOOD.id,
            1_000_000,
            listOf(tx("a", 1_200_000, 31)),
            period,
            LocalDate.of(2027, 1, 5)
        )

        assertEquals(31, detail.cumulative.size)
        assertEquals(1_200_000L, detail.cumulative.last())
        assertEquals(BudgetLevel.OVER, detail.level)
        assertEquals(0, detail.daysLeft)
        assertFalse(detail.isCurrent)
        assertNull(detail.pace.dailySafe)
    }

    @Test fun futureMonth_hasNoDaysYet() {
        val detail = BudgetDetail.of(
            Category.FOOD.id,
            1_000_000,
            emptyList(),
            BudgetPeriod.month(dec.plusMonths(1)),
            today
        )

        assertTrue(detail.cumulative.isEmpty())
        assertEquals(31, detail.daysLeft)
        assertNull(detail.pace.projected)
    }

    @Test fun noLimit_isNeverOver() {
        val detail = BudgetDetail.of(Category.FOOD.id, null, listOf(tx("a", 100_000, 2)), period, today)

        assertEquals(BudgetLevel.OK, detail.level)
        assertEquals(0f, detail.progress)
    }
}
