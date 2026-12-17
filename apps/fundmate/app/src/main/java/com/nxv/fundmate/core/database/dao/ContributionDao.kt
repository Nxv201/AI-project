package com.nxv.fundmate.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.nxv.fundmate.core.database.entity.ContributionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ContributionDao {
    @Query("SELECT * FROM contributions WHERE groupId = :groupId ORDER BY epochDay DESC, createdAt DESC")
    fun observeByGroup(groupId: String): Flow<List<ContributionEntity>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(contribution: ContributionEntity)

    /** Also deletes the linked personal entry (foreign key CASCADE). */
    @Query("DELETE FROM contributions WHERE id = :id")
    suspend fun deleteById(id: String)
}
