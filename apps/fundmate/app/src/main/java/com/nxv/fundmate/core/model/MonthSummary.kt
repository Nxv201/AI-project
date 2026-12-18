package com.nxv.fundmate.core.model

/** How much was spent in one category. */
data class CategoryTotal(val category: Category, val amount: Long)

/**
 * Totals of one month. [expenseByCategory] lists expense categories with spending, highest first
 * (ties by category id, so the order is stable).
 */
data class MonthSummary(val income: Long, val expense: Long, val expenseByCategory: List<CategoryTotal> = emptyList()) {
    val balance: Long get() = income - expense

    companion object {
        val EMPTY = MonthSummary(0, 0)

        /** Balance adjustments are left out: they fix a wallet's balance, they are not income or spending. */
        fun from(transactions: List<Transaction>): MonthSummary {
            val counted = transactions.filterNot { it.category.isAdjustment }
            val expenses = counted.filter { it.type == TransactionType.EXPENSE }
            return MonthSummary(
                income = counted.filter { it.type == TransactionType.INCOME }.sumOf { it.amount },
                expense = expenses.sumOf { it.amount },
                expenseByCategory = expenses.groupBy { it.category }
                    .map { (category, items) -> CategoryTotal(category, items.sumOf { it.amount }) }
                    .sortedWith(compareByDescending<CategoryTotal> { it.amount }.thenBy { it.category.id })
            )
        }
    }
}
