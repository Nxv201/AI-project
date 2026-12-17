package com.nxv.fundmate.core.model

data class MonthSummary(val income: Long, val expense: Long) {
    val balance: Long get() = income - expense

    companion object {
        val EMPTY = MonthSummary(0, 0)

        fun from(transactions: List<Transaction>): MonthSummary = MonthSummary(
            income = transactions.filter { it.type == TransactionType.INCOME }.sumOf { it.amount },
            expense = transactions.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount }
        )
    }
}
