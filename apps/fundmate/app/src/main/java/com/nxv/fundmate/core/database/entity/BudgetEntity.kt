package com.nxv.fundmate.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * A spending limit for one expense category, or for all spending when [categoryId] is
 * `Budget.ALL_EXPENSES_ID`. It applies from [fromMonth] (yyyyMM, 0 = every month) until a row of the same
 * category with a later [fromMonth]. [amount] 0 means "no limit from this month on".
 * [walletId] narrows the limit to spending from one wallet; null (the default) counts every wallet. Each
 * wallet keeps its own limits. [id] is [idFor] of the category, month and wallet, so there is at most one row
 * for each. [rollover] adds what was left of the month before to each month's limit.
 */
@Entity(tableName = "budgets")
data class BudgetEntity(
    @PrimaryKey val id: String,
    val categoryId: String,
    val fromMonth: Int,
    val amount: Long,
    val updatedAt: Long,
    val walletId: String? = null,
    @ColumnInfo(defaultValue = "0") val rollover: Boolean = false
) {
    companion object {
        fun idFor(categoryId: String, fromMonth: Int, walletId: String? = null) =
            if (walletId == null) "$categoryId@$fromMonth" else "$categoryId@$fromMonth@$walletId"

        fun of(
            categoryId: String,
            fromMonth: Int,
            amount: Long,
            updatedAt: Long,
            walletId: String? = null,
            rollover: Boolean = false
        ) = BudgetEntity(
            idFor(categoryId, fromMonth, walletId),
            categoryId,
            fromMonth,
            amount,
            updatedAt,
            walletId,
            rollover
        )
    }
}
