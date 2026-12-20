package com.nxv.fundmate.core.model

import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The budgets screen's numbers: "có thể chi", totals, days left, today marker and daily pace. */
class BudgetOverviewTest {
    private val dec = YearMonth.of(2026, 12)
    private val today = LocalDate.of(2026, 12, 20)
    private val shopping = Category.of(DefaultCategory.SHOPPING)
    private val health = Category.of(DefaultCategory.HEALTH)
    private val transport = Category.of(DefaultCategory.TRANSPORT)
    private val bills = Category.of(DefaultCategory.BILLS)

    private fun spend(vararg byCategory: Pair<Category, Long>) = MonthSummary.from(
        byCategory.mapIndexed { i, (category, amount) ->
            Transaction("t$i", TransactionType.EXPENSE, amount, category, "", today, i.toLong())
        }
    )

    /** AC34: two category limits, 6.000.000 spent in them, on 20/12. */
    @Test fun ac34_categoryLimits_addUpToTheTotal() {
        val budgets = MonthBudgets(null, listOf(Budget(Category.FOOD, 5_000_000), Budget(shopping, 3_000_000)))
        val summary = spend(Category.FOOD to 3_500_000, shopping to 2_500_000, health to 900_000)

        val overview = BudgetOverview.of(budgets, summary, dec, today)

        assertEquals(8_000_000L, overview.total)
        assertEquals(6_000_000L, overview.spent) // HEALTH has no limit, so it is not counted
        assertEquals(2_000_000L, overview.canSpend)
        assertEquals(12, overview.daysLeft)
        assertEquals(20f / 31, overview.todayFraction!!, 0.0001f)
        assertEquals(BudgetLevel.OK, overview.level)
    }

    /** AC35: over the total shows a negative amount. */
    @Test fun ac35_overTheTotal_isNegative() {
        val budgets = MonthBudgets(null, listOf(Budget(Category.FOOD, 1_000_000)))

        val overview = BudgetOverview.of(budgets, spend(Category.FOOD to 2_200_000), dec, today)

        assertEquals(-1_200_000L, overview.canSpend)
        assertEquals(BudgetLevel.OVER, overview.level)
        assertEquals(1f, overview.progress)
        assertNull(overview.pace.dailySafe)
    }

    @Test fun overallLimit_countsAllSpending() {
        val budgets = MonthBudgets(10_000_000, listOf(Budget(Category.FOOD, 5_000_000)))
        val summary = spend(Category.FOOD to 3_000_000, health to 1_000_000)

        val overview = BudgetOverview.of(budgets, summary, dec, today)

        assertEquals(10_000_000L, overview.total)
        assertEquals(4_000_000L, overview.spent)
        assertEquals(BudgetStatusTotal(10_000_000, 4_000_000), overview.overall)
    }

    /** AC38: 5.000.000 limit, 3.100.000 spent by 20/12 in a 31-day month. */
    @Test fun ac38_pace() {
        val pace = BudgetPace.of(5_000_000, 3_100_000, BudgetPeriod.month(dec), today)

        assertEquals(158_333L, pace.dailySafe)
        assertEquals(155_000L, pace.dailySpent)
        assertEquals(4_805_000L, pace.projected)
    }

    @Test fun rows_putTheLargestShareSpentFirst() {
        val budgets = MonthBudgets(
            null,
            listOf(
                Budget(Category.FOOD, 5_000_000),
                Budget(transport, 1_500_000),
                Budget(bills, 2_500_000)
            )
        )
        val summary = spend(Category.FOOD to 3_100_000, transport to 1_720_000, bills to 1_200_000)

        val rows = BudgetOverview.of(budgets, summary, dec, today).rows

        assertEquals(listOf(transport, Category.FOOD, bills), rows.map { it.budget.category })
    }

    @Test fun otherMonths_haveNoTodayMarker() {
        val past = BudgetOverview.of(MonthBudgets.EMPTY, MonthSummary.EMPTY, YearMonth.of(2026, 11), today)
        val next = BudgetOverview.of(MonthBudgets.EMPTY, MonthSummary.EMPTY, YearMonth.of(2027, 1), today)

        assertNull(past.todayFraction)
        assertEquals(0, past.daysLeft)
        assertNull(next.todayFraction)
        assertEquals(31, next.daysLeft)
        assertTrue(past.isEmpty)
    }

    @Test fun period_canStartOnAnotherDay() {
        val period = BudgetPeriod.month(dec, startDay = 5)

        assertEquals(LocalDate.of(2026, 12, 5), period.start)
        assertEquals(LocalDate.of(2027, 1, 4), period.end)
        assertEquals(31, period.days)
        assertEquals(1, period.daysLeft(LocalDate.of(2027, 1, 4)))
        assertEquals(1f, period.todayFraction(LocalDate.of(2027, 1, 4))!!, 0f)
    }

    @Test fun budgetMonthOf_movesDaysBeforeTheStartDayToTheMonthBefore() {
        assertEquals(YearMonth.of(2026, 11), BudgetPeriod.budgetMonthOf(LocalDate.of(2026, 12, 4), 5))
        assertEquals(YearMonth.of(2026, 12), BudgetPeriod.budgetMonthOf(LocalDate.of(2026, 12, 5), 5))
        assertEquals(YearMonth.of(2026, 12), BudgetPeriod.budgetMonthOf(LocalDate.of(2026, 12, 1)))
        assertEquals(YearMonth.of(2026, 12), BudgetPeriod.budgetMonthOf(LocalDate.of(2027, 1, 27), 28))
    }
}
