package com.nxv.fundmate.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.nxv.fundmate.core.database.entity.DebtEntity
import com.nxv.fundmate.core.database.entity.DebtPaymentEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface DebtDao {
    @Query("SELECT * FROM debts ORDER BY epochDay DESC, createdAt DESC")
    fun observeDebts(): Flow<List<DebtEntity>>

    @Query("SELECT * FROM debt_payments ORDER BY epochDay, createdAt")
    fun observePayments(): Flow<List<DebtPaymentEntity>>

    @Query("SELECT * FROM debts WHERE id = :id")
    suspend fun getDebt(id: String): DebtEntity?

    @Query("SELECT COALESCE(SUM(amount), 0) FROM debt_payments WHERE debtId = :debtId")
    suspend fun paidFor(debtId: String): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertDebt(entity: DebtEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertPayment(entity: DebtPaymentEntity)

    @Query("DELETE FROM debts WHERE id = :id")
    suspend fun deleteDebt(id: String)
}
