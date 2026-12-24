package com.nxv.fundmate.core.database.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Embedded
import androidx.room.Query
import androidx.room.Update
import com.nxv.fundmate.core.database.entity.GroupEntity
import com.nxv.fundmate.core.database.entity.MemberEntity
import kotlinx.coroutines.flow.Flow

data class MemberWithBalance(@Embedded val member: MemberEntity, val balance: Long, val hasEntries: Boolean)

/** [balance] is mine in [group]. */
data class GroupWithMyBalance(@Embedded val group: GroupEntity, val balance: Long)

/**
 * A group entry that changes what I paid out of pocket and have not got back: what I paid for the group, or minus the
 * part of a payout that is not in my personal ledger. [id] is that of the expense or the contribution.
 */
data class AdvanceMove(val id: String, val delta: Long)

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

    /** My balance in every group, newest group first. Reads my own rows only, never the history of a group. */
    @Query(
        """
        SELECT g.*, ($MEMBER_BALANCE_SQL) AS balance FROM members m JOIN fund_groups g ON g.id = m.groupId
        WHERE m.isMe = 1 ORDER BY g.createdAt DESC
        """
    )
    fun observeMine(): Flow<List<GroupWithMyBalance>>

    /** Oldest first, by when they were recorded: a payout can be dated before the expense it pays back. */
    @Query(
        """
        SELECT id, delta FROM (
            SELECT id, createdAt, amount AS delta FROM group_expenses
            WHERE paidByMemberId = :memberId AND kind = 'EXPENSE'
            UNION ALL
            SELECT c.id, c.createdAt, c.amount + COALESCE(t.amount, 0) AS delta FROM contributions c
            LEFT JOIN transactions t ON t.sourceContributionId = c.id
            WHERE c.memberId = :memberId AND c.amount < 0
        ) ORDER BY createdAt
        """
    )
    suspend fun advanceMoves(memberId: String): List<AdvanceMove>

    @Update
    suspend fun update(members: List<MemberEntity>)

    /** Refused by the database (RESTRICT) for anyone who has entries. */
    @Delete
    suspend fun delete(members: List<MemberEntity>)

    /** Refused like [delete], so the entries of the group have to go first. */
    @Query("DELETE FROM members WHERE groupId = :groupId")
    suspend fun deleteByGroup(groupId: String)
}
