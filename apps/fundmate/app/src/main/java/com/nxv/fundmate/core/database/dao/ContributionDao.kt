package com.nxv.fundmate.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.nxv.fundmate.core.database.entity.ContributionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ContributionDao {
    @Query(
        """
        SELECT * FROM contributions
        WHERE groupId = :groupId AND epochDay BETWEEN :startEpochDay AND :endEpochDay
        ORDER BY epochDay DESC, createdAt DESC
        """
    )
    fun observeByGroup(groupId: String, startEpochDay: Long, endEpochDay: Long): Flow<List<ContributionEntity>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAll(contributions: List<ContributionEntity>)

    /** Also deletes the linked personal entries (foreign key CASCADE). */
    @Query("DELETE FROM contributions WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<String>)
}
