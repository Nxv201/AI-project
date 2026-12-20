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
 * for each. [rollover] adds what was left of the month before to each month's limit. [period] is a
 * `BudgetPeriodKind` name; for kinds other than MONTH, [fromMonth] holds a `BudgetSpan` key.
 */
@Entity(tableName = "budgets")
data class BudgetEntity(
    @PrimaryKey val id: String,
    val categoryId: String,
    val fromMonth: Int,
    val amount: Long,
    val updatedAt: Long,
    val walletId: String? = null,
    @ColumnInfo(defaultValue = "0") val rollover: Boolean = false,
    @ColumnInfo(defaultValue = "MONTH") val period: String = MONTH
) {
    companion object {
        const val MONTH = "MONTH"

        fun idFor(categoryId: String, fromMonth: Int, walletId: String? = null, period: String = MONTH): String {
            val base = if (walletId == null) "$categoryId@$fromMonth" else "$categoryId@$fromMonth@$walletId"
            return if (period == MONTH) base else "$base#$period"
        }

        fun of(
            categoryId: String,
            fromMonth: Int,
            amount: Long,
            updatedAt: Long,
            walletId: String? = null,
            rollover: Boolean = false,
            period: String = MONTH
        ) = BudgetEntity(
            idFor(categoryId, fromMonth, walletId, period),
            categoryId,
            fromMonth,
            amount,
            updatedAt,
            walletId,
            rollover,
            period
        )
    }
}
