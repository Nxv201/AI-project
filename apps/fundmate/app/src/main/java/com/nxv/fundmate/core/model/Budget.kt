package com.nxv.fundmate.core.model

/** A monthly spending limit for one expense category, in VND đồng. */
data class Budget(val category: Category, val amount: Long)

enum class BudgetLevel { OK, NEAR, OVER }

/** How a month's spending in [budget]'s category compares with the limit. */
data class BudgetStatus(val budget: Budget, val spent: Long) {
    val level: BudgetLevel
        get() = when {
            spent > budget.amount -> BudgetLevel.OVER
            spent * PERCENT >= budget.amount * NEAR_PERCENT -> BudgetLevel.NEAR
            else -> BudgetLevel.OK
        }

    /** How much over the limit; 0 unless [level] is [BudgetLevel.OVER]. */
    val overBy: Long get() = (spent - budget.amount).coerceAtLeast(0)

    /** Share of the limit spent, 0..1 (capped), for a progress bar. */
    val progress: Float get() = (spent.toFloat() / budget.amount).coerceIn(0f, 1f)

    companion object {
        /** "Gần vượt" from 80 % of the limit. */
        const val NEAR_PERCENT = 80
        private const val PERCENT = 100

        /** One status per budget, using only [summary]'s month, in the order of [budgets]. */
        fun of(budgets: List<Budget>, summary: MonthSummary): List<BudgetStatus> {
            val spent = summary.expenseByCategory.associate { it.category.id to it.amount }
            return budgets.map { BudgetStatus(it, spent[it.category.id] ?: 0L) }
        }
    }
}
