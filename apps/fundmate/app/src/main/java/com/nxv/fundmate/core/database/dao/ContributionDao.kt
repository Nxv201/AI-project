package com.nxv.fundmate.core.database.dao

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.nxv.fundmate.core.database.entity.ContributionEntity
import kotlinx.coroutines.flow.Flow

/** [bookedAmount] and [walletId] are those of the linked personal entry; both are null when there is none. */
data class ContributionWithEntry(
    @Embedded val contribution: ContributionEntity,
    val bookedAmount: Long?,
    val walletId: String?
)

@Dao
interface ContributionDao {
    @Query(
        """
        SELECT c.*, t.amount AS bookedAmount, t.walletId AS walletId FROM contributions c
        LEFT JOIN transactions t ON t.sourceContributionId = c.id
        WHERE c.groupId = :groupId AND c.epochDay BETWEEN :startEpochDay AND :endEpochDay
        ORDER BY c.epochDay DESC, c.createdAt DESC
        """
    )
    fun observeByGroup(groupId: String, startEpochDay: Long, endEpochDay: Long): Flow<List<ContributionWithEntry>>

    @Query(
        """
        SELECT c.*, t.amount AS bookedAmount, t.walletId AS walletId FROM contributions c
        LEFT JOIN transactions t ON t.sourceContributionId = c.id
        WHERE c.id = :id
        """
    )
    suspend fun getById(id: String): ContributionWithEntry?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAll(contributions: List<ContributionEntity>)

    // Never REPLACE: it deletes the row first and would cascade to the linked personal entry.
    @Update
    suspend fun update(contribution: ContributionEntity)

    /** Also deletes the linked personal entries (foreign key CASCADE). */
    @Query("DELETE FROM contributions WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<String>)

    /** The same for a whole group: unlink the personal entries that must stay first. */
    @Query("DELETE FROM contributions WHERE groupId = :groupId")
    suspend fun deleteByGroup(groupId: String)
}
