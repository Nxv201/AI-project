package com.nxv.fundmate.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.nxv.fundmate.core.database.entity.ExpenseShareEntity
import com.nxv.fundmate.core.database.entity.GroupExpenseEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface GroupExpenseDao {
    @Query("SELECT * FROM group_expenses WHERE groupId = :groupId ORDER BY epochDay DESC, createdAt DESC")
    fun observeByGroup(groupId: String): Flow<List<GroupExpenseEntity>>

    @Query(
        """
        SELECT expense_shares.* FROM expense_shares
        JOIN group_expenses ON group_expenses.id = expense_shares.expenseId
        WHERE group_expenses.groupId = :groupId
        ORDER BY expense_shares.position
        """
    )
    fun observeSharesByGroup(groupId: String): Flow<List<ExpenseShareEntity>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertExpense(expense: GroupExpenseEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertShares(shares: List<ExpenseShareEntity>)

    /** Shares are removed by CASCADE. */
    @Query("DELETE FROM group_expenses WHERE id = :id")
    suspend fun deleteById(id: String)
}
