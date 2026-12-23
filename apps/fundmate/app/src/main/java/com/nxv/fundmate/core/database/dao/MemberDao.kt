package com.nxv.fundmate.core.database.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Embedded
import androidx.room.Query
import androidx.room.Update
import com.nxv.fundmate.core.database.entity.MemberEntity

data class MemberWithBalance(@Embedded val member: MemberEntity, val balance: Long, val hasEntries: Boolean)

/**
 * Balance of the member `m`: paid in + paid out of pocket − own shares. The same rule as
 * [com.nxv.fundmate.core.domain.GroupBalanceCalculator], without reading the group's history into memory.
 */
private const val MEMBER_BALANCE_SQL = """
    COALESCE((SELECT SUM(amount) FROM contributions WHERE memberId = m.id), 0)
    + COALESCE((SELECT SUM(amount) FROM group_expenses WHERE paidByMemberId = m.id), 0)
    - COALESCE((SELECT SUM(shareAmount) FROM expense_shares WHERE memberId = m.id), 0)
"""

@Dao
interface MemberDao {
    /** Everyone the group ever had, also those who left, in [MemberEntity.position] order. */
    @Query(
        """
        SELECT m.*, ($MEMBER_BALANCE_SQL) AS balance,
            (EXISTS(SELECT 1 FROM contributions WHERE memberId = m.id)
            OR EXISTS(SELECT 1 FROM group_expenses WHERE paidByMemberId = m.id)
            OR EXISTS(SELECT 1 FROM expense_shares WHERE memberId = m.id)) AS hasEntries
        FROM members m WHERE m.groupId = :groupId ORDER BY m.position
        """
    )
    suspend fun balances(groupId: String): List<MemberWithBalance>

    @Update
    suspend fun update(members: List<MemberEntity>)

    /** Refused by the database (RESTRICT) for anyone who has entries. */
    @Delete
    suspend fun delete(members: List<MemberEntity>)
}
