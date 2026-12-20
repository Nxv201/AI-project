package com.nxv.fundmate.core.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.nxv.fundmate.core.database.entity.BudgetEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BudgetDao {
    @Query("SELECT * FROM budgets ORDER BY categoryId, fromMonth")
    fun observeAll(): Flow<List<BudgetEntity>>

    @Upsert
    suspend fun upsert(entity: BudgetEntity)

    /** The limits of a wallet that is being deleted. */
    @Query("DELETE FROM budgets WHERE walletId = :walletId")
    suspend fun deleteForWallet(walletId: String)

    /** Rows of [categoryId] for [walletId] (null = every wallet) that start in [fromMonth] or later. */
    @Query(
        "DELETE FROM budgets WHERE categoryId = :categoryId AND walletId IS :walletId AND period = :period " +
            "AND fromMonth >= :fromMonth"
    )
    suspend fun deleteFrom(categoryId: String, walletId: String?, period: String, fromMonth: Int)

    /** The row of [categoryId] for [walletId] in force just before [month], if any. */
    @Query(
        "SELECT * FROM budgets WHERE categoryId = :categoryId AND walletId IS :walletId AND period = :period " +
            "AND fromMonth < :month ORDER BY fromMonth DESC LIMIT 1"
    )
    suspend fun latestBefore(categoryId: String, walletId: String?, period: String, month: Int): BudgetEntity?

    /** Sets [entity]'s limit from its month on: later rows of the same category and wallet go. */
    @Transaction
    suspend fun replaceFrom(entity: BudgetEntity) {
        deleteFrom(entity.categoryId, entity.walletId, entity.period, entity.fromMonth)
        upsert(entity)
    }

    /**
     * Ends the limit of [categoryId] from [fromMonth] on; earlier months keep theirs. A zero row marks the end
     * when an earlier limit would otherwise carry on.
     */
    @Transaction
    suspend fun removeFrom(categoryId: String, walletId: String?, period: String, fromMonth: Int, now: Long) {
        deleteFrom(categoryId, walletId, period, fromMonth)
        val before = latestBefore(categoryId, walletId, period, fromMonth)
        if (before != null && before.amount > 0) {
            upsert(BudgetEntity.of(categoryId, fromMonth, 0, now, walletId, period = period))
        }
    }
}
