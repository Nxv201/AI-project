package com.nxv.fundmate.feature.ledger

import com.nxv.fundmate.core.model.Category
import com.nxv.fundmate.core.model.DefaultCategory
import com.nxv.fundmate.core.model.Transaction
import com.nxv.fundmate.core.model.TransactionType
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LedgerCalendarTest {
    private val december = YearMonth.of(2026, 12)

    private fun entry(id: String, type: TransactionType, amount: Long, day: Int, category: Category = Category.FOOD) =
        Transaction(id, type, amount, category, "", december.atDay(day), 1)

    @Test fun weeksRunMondayToSundayAndCoverTheMonth() {
        val weeks = calendarWeeks(december, emptyList())
        // 1/12/2026 is a Tuesday and 31/12 a Thursday: 30/11 opens the grid, 3/1/2027 closes it.
        assertEquals(5, weeks.size)
        assertTrue(weeks.all { it.size == 7 })
        assertEquals(LocalDate.of(2026, 11, 30), weeks.first().first().date)
        assertEquals(LocalDate.of(2027, 1, 3), weeks.last().last().date)
        assertTrue(weeks.all { it.first().date.dayOfWeek == DayOfWeek.MONDAY })
        assertFalse(weeks.first().first().inMonth)
        assertEquals(31, weeks.flatten().count { it.inMonth })
    }

    @Test fun ac49_dayCarriesItsIncomeAndExpense() {
        val items = listOf(
            entry("1", TransactionType.INCOME, 7_000_000, 20, Category.SALARY),
            entry("2", TransactionType.INCOME, 190_000, 20, Category.SALARY),
            entry("3", TransactionType.EXPENSE, 355_000, 20),
            entry("4", TransactionType.EXPENSE, 50_000, 21)
        )
        val day = calendarWeeks(december, items).flatten().single { it.date == december.atDay(20) }
        assertEquals(7_190_000, day.income)
        assertEquals(355_000, day.expense)
    }

    @Test fun balanceAdjustmentsAreLeftOut() {
        val adjustment = Transaction(
            "a",
            TransactionType.INCOME,
            1_000_000,
            Category.of(DefaultCategory.ADJUSTMENT_IN),
            "",
            december.atDay(3),
            1
        )
        val day = calendarWeeks(december, listOf(adjustment)).flatten().single { it.date == december.atDay(3) }
        assertEquals(0, day.income)
    }

    @Test fun ac48_defaultDayIsTodayOnTheCurrentMonth() {
        val today = december.atDay(21)
        assertEquals(today, defaultCalendarDay(december, listOf(entry("1", TransactionType.EXPENSE, 1, 5)), today))
    }

    @Test fun defaultDayOnAPastMonthIsTheLatestDayWithAnEntry() {
        val today = LocalDate.of(2027, 1, 4)
        val items = listOf(entry("1", TransactionType.EXPENSE, 1, 5), entry("2", TransactionType.EXPENSE, 1, 18))
        assertEquals(december.atDay(18), defaultCalendarDay(december, items, today))
        assertEquals(december.atDay(1), defaultCalendarDay(december, emptyList(), today))
    }
}
