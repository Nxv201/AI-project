package com.nxv.fundmate.core.model

import java.time.LocalDate
import org.junit.Assert.assertEquals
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
}
