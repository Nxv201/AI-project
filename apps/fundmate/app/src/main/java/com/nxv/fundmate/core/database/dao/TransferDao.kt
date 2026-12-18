package com.nxv.fundmate.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.nxv.fundmate.core.database.entity.TransferEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TransferDao {
    /** Transfers with [startEpochDay] <= epochDay <= [endEpochDay], newest first. */
    @Query(
        """
        SELECT * FROM transfers WHERE epochDay BETWEEN :startEpochDay AND :endEpochDay
        ORDER BY epochDay DESC, createdAt DESC
        """
    )
    fun observeTransfersBetween(startEpochDay: Long, endEpochDay: Long): Flow<List<TransferEntity>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertTransfer(entity: TransferEntity)

    @Query("DELETE FROM transfers WHERE id = :id")
    suspend fun deleteTransfer(id: String)
}
