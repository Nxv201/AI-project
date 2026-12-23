package com.nxv.fundmate.core.database.dao

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.nxv.fundmate.core.database.entity.GroupEntity
import com.nxv.fundmate.core.database.entity.MemberEntity
import kotlinx.coroutines.flow.Flow

data class GroupWithFund(@Embedded val group: GroupEntity, val fund: Long)

@Dao
interface GroupDao {
    /** Groups newest first, each with fund = contributions − expenses paid from the fund + guest payments. */
    @Query(
        """
        SELECT fund_groups.*,
            COALESCE((SELECT SUM(amount) FROM contributions WHERE contributions.groupId = fund_groups.id), 0)
            - COALESCE((SELECT SUM(amount) FROM group_expenses
                WHERE group_expenses.groupId = fund_groups.id AND paidByMemberId IS NULL), 0)
            + COALESCE((SELECT SUM(guest_payments.amount) FROM guest_payments
                JOIN group_expenses ON group_expenses.id = guest_payments.expenseId
                WHERE group_expenses.groupId = fund_groups.id), 0) AS fund
        FROM fund_groups
        ORDER BY createdAt DESC
        """
    )
    fun observeGroupsWithFund(): Flow<List<GroupWithFund>>

    @Query("SELECT * FROM fund_groups WHERE id = :id")
    fun observeGroup(id: String): Flow<GroupEntity?>

    @Query("SELECT * FROM fund_groups WHERE id = :id")
    suspend fun getGroup(id: String): GroupEntity?

    @Query("SELECT * FROM members WHERE groupId = :groupId ORDER BY position")
    fun observeMembers(groupId: String): Flow<List<MemberEntity>>

    @Query("SELECT * FROM members WHERE groupId = :groupId ORDER BY position")
    suspend fun getMembers(groupId: String): List<MemberEntity>

    // ABORT, never REPLACE: REPLACE deletes the row first and would cascade to its children.
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertGroup(group: GroupEntity)

    @Update
    suspend fun updateGroup(group: GroupEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertMembers(members: List<MemberEntity>)

    /** Only once nothing is left in it: the CASCADE would also take my personal entries. */
    @Query("DELETE FROM fund_groups WHERE id = :id")
    suspend fun deleteGroup(id: String)
}
