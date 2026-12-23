package com.nxv.fundmate.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.nxv.fundmate.core.database.entity.ExpenseShareEntity
import com.nxv.fundmate.core.database.entity.GroupExpenseEntity
import com.nxv.fundmate.core.database.entity.GuestPaymentEntity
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

    @Query(
        """
        SELECT guest_payments.* FROM guest_payments
        JOIN group_expenses ON group_expenses.id = guest_payments.expenseId
        WHERE group_expenses.groupId = :groupId
        ORDER BY guest_payments.position
        """
    )
    fun observeGuestPaymentsByGroup(groupId: String): Flow<List<GuestPaymentEntity>>

    @Query("SELECT * FROM group_expenses WHERE id = :id")
    suspend fun getById(id: String): GroupExpenseEntity?

    @Query("SELECT * FROM expense_shares WHERE expenseId = :expenseId ORDER BY position")
    suspend fun getShares(expenseId: String): List<ExpenseShareEntity>

    @Query("SELECT * FROM guest_payments WHERE expenseId = :expenseId ORDER BY position")
    suspend fun getGuestPayments(expenseId: String): List<GuestPaymentEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertGuestPayments(payments: List<GuestPaymentEntity>)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertExpense(expense: GroupExpenseEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertShares(shares: List<ExpenseShareEntity>)

    // Never REPLACE: it deletes the row first and would cascade to its shares and guest payments.
    @Update
    suspend fun update(expense: GroupExpenseEntity)

    @Query("DELETE FROM expense_shares WHERE expenseId = :expenseId")
    suspend fun deleteShares(expenseId: String)

    @Query("DELETE FROM guest_payments WHERE expenseId = :expenseId")
    suspend fun deleteGuestPayments(expenseId: String)

    /** Shares and guest payments are removed by CASCADE. */
    @Query("DELETE FROM group_expenses WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM group_expenses WHERE groupId = :groupId")
    suspend fun deleteByGroup(groupId: String)
}
