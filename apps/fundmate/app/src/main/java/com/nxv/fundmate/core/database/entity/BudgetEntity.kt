package com.nxv.fundmate.core.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * A spending limit for one expense category, or for all spending when [categoryId] is
 * `Budget.ALL_EXPENSES_ID`. It applies from [fromMonth] (yyyyMM, 0 = every month) until a row of the same
 * category with a later [fromMonth]. [amount] 0 means "no limit from this month on".
 * [id] is [idFor] of the category and month, so a category has at most one row per month.
 */
@Entity(tableName = "budgets")
data class BudgetEntity(
    @PrimaryKey val id: String,
    val categoryId: String,
    val fromMonth: Int,
    val amount: Long,
    val updatedAt: Long
) {
    companion object {
        fun idFor(categoryId: String, fromMonth: Int) = "$categoryId@$fromMonth"

        fun of(categoryId: String, fromMonth: Int, amount: Long, updatedAt: Long) =
            BudgetEntity(idFor(categoryId, fromMonth), categoryId, fromMonth, amount, updatedAt)
    }
}
