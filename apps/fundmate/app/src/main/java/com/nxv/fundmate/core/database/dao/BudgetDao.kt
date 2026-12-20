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

    /** Rows of [categoryId] that start in [fromMonth] or later. */
    @Query("DELETE FROM budgets WHERE categoryId = :categoryId AND fromMonth >= :fromMonth")
    suspend fun deleteFrom(categoryId: String, fromMonth: Int)

    /** The row of [categoryId] in force just before [month], if any. */
    @Query(
        "SELECT * FROM budgets WHERE categoryId = :categoryId AND fromMonth < :month ORDER BY fromMonth DESC LIMIT 1"
    )
    suspend fun latestBefore(categoryId: String, month: Int): BudgetEntity?

    /** Sets [entity]'s limit from its month on: later rows of the same category go. */
    @Transaction
    suspend fun replaceFrom(entity: BudgetEntity) {
        deleteFrom(entity.categoryId, entity.fromMonth)
        upsert(entity)
    }

    /**
     * Ends the limit of [categoryId] from [fromMonth] on; earlier months keep theirs. A zero row marks the end
     * when an earlier limit would otherwise carry on.
     */
    @Transaction
    suspend fun removeFrom(categoryId: String, fromMonth: Int, now: Long) {
        deleteFrom(categoryId, fromMonth)
        val before = latestBefore(categoryId, fromMonth)
        if (before != null && before.amount > 0) upsert(BudgetEntity.of(categoryId, fromMonth, 0, now))
    }
}
