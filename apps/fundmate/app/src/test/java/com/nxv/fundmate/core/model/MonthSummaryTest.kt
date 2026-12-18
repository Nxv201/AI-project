package com.nxv.fundmate.core.model

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MonthSummaryTest {
    private fun tx(type: TransactionType, amount: Long) = Transaction(
        id = amount.toString(),
        type = type,
        amount = amount,
        category = Category.defaultFor(type),
        note = "",
        date = LocalDate.of(2026, 12, 17),
        createdAt = 0
    )

    @Test fun emptyIsZero() = assertEquals(MonthSummary.EMPTY, MonthSummary.from(emptyList()))

    @Test fun singleExpenseGivesNegativeBalance() {
        val summary = MonthSummary.from(listOf(tx(TransactionType.EXPENSE, 50_000)))
        assertEquals(0L, summary.income)
        assertEquals(50_000L, summary.expense)
        assertEquals(-50_000L, summary.balance)
    }

    @Test fun incomeMinusExpense() {
        val summary = MonthSummary.from(
            listOf(tx(TransactionType.INCOME, 100_000), tx(TransactionType.EXPENSE, 50_000))
        )
        assertEquals(50_000L, summary.balance)
    }

    @Test fun ac4_1_incomeExpenseAndDifference() {
        val summary = MonthSummary.from(
            listOf(tx(TransactionType.INCOME, 10_000_000), tx(TransactionType.EXPENSE, 3_000_000))
        )
        assertEquals(10_000_000L, summary.income)
        assertEquals(3_000_000L, summary.expense)
        assertEquals(7_000_000L, summary.balance)
    }

    @Test fun ac4_2_expensesByCategory_highestFirst() {
        val transport = Category.of(DefaultCategory.TRANSPORT)
        val badminton = Category("c1", TransactionType.EXPENSE, "Cầu lông")
        val items = listOf(
            tx(TransactionType.EXPENSE, 50_000),
            tx(TransactionType.EXPENSE, 30_000).copy(id = "f2"),
            tx(TransactionType.EXPENSE, 200_000).copy(id = "t", category = transport),
            tx(TransactionType.EXPENSE, 60_000).copy(id = "b", category = badminton),
            tx(TransactionType.INCOME, 1_000_000)
        )

        val totals = MonthSummary.from(items).expenseByCategory

        assertEquals(
            listOf(
                CategoryTotal(transport, 200_000),
                CategoryTotal(Category.FOOD, 80_000),
                CategoryTotal(badminton, 60_000)
            ),
            totals
        )
    }

    @Test fun balanceAdjustments_areLeftOut() {
        val day = LocalDate.of(2026, 12, 18)
        val items = listOf(
            Transaction("a", TransactionType.EXPENSE, 50_000, Category.FOOD, "", day, 1),
            Transaction("b", TransactionType.EXPENSE, 20_000, Category.ADJUSTMENT_OUT, "", day, 2),
            Transaction("c", TransactionType.INCOME, 30_000, Category.ADJUSTMENT_IN, "", day, 3)
        )

        val summary = MonthSummary.from(items)

        assertEquals(0L, summary.income)
        assertEquals(50_000L, summary.expense)
        assertEquals(listOf(CategoryTotal(Category.FOOD, 50_000)), summary.expenseByCategory)
    }

    @Test fun adjustmentCategories_areNotPickable() {
        assertTrue(Category.defaults.none { it.isAdjustment })
        assertTrue(Category.ADJUSTMENT_IN in Category.builtIn && Category.ADJUSTMENT_OUT in Category.builtIn)
    }
}
