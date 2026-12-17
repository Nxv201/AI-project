package com.nxv.fundmate.core.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.nxv.fundmate.core.database.entity.TransactionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TransactionDao {
    /** Entries with [startEpochDay] <= epochDay <= [endEpochDay], newest first. */
    @Query(
        """
        SELECT * FROM transactions
        WHERE epochDay BETWEEN :startEpochDay AND :endEpochDay
        ORDER BY epochDay DESC, createdAt DESC
        """
    )
    fun observeBetween(startEpochDay: Long, endEpochDay: Long): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE id = :id")
    suspend fun getById(id: String): TransactionEntity?

    @Upsert
    suspend fun upsert(entity: TransactionEntity)

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun deleteById(id: String)
}
