package com.nxv.fundmate.core.data

import androidx.room.withTransaction
import com.nxv.fundmate.core.database.FundMateDatabase
import com.nxv.fundmate.core.database.entity.ExpenseShareEntity
import com.nxv.fundmate.core.database.entity.GroupExpenseEntity
import com.nxv.fundmate.core.database.entity.MemberEntity
import com.nxv.fundmate.core.domain.SplitCalculator
import com.nxv.fundmate.core.model.EditedMember
import com.nxv.fundmate.core.model.GroupEdit
import com.nxv.fundmate.core.model.GroupExpenseKind
import com.nxv.fundmate.core.model.MemberBalance
import com.nxv.fundmate.core.model.MemberRole
import com.nxv.fundmate.core.model.MyGroupBalance
import com.nxv.fundmate.core.model.PayoutInfo
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** A group itself: its name, who is in it, and what they have in the fund. Money moves through [GroupRepository]. */
interface GroupAdminRepository {
    /** Everyone the group ever had, also those who left, in member order. */
    suspend fun memberBalances(groupId: String): List<MemberBalance>

    /**
     * Makes the group look like [input], or changes nothing. Members with an id keep their entries, position and
     * balance, and are back if they had left. Whoever is not in the list leaves today, or is deleted when they have no
     * entries. Needs "me", exactly one treasurer, and names nobody else in the group has or had.
     */
    suspend fun updateGroup(input: GroupEdit)

    /** With [editingId], everything is as if that payout had not been recorded yet. */
    suspend fun payoutInfo(groupId: String, memberId: String, editingId: String?): PayoutInfo

    /**
     * Hands what [memberId], who left, still has in the fund or owes it to [toIds], who take part, in equal parts. They
     * end at 0 and the fund does not change. Deleting the entry this makes undoes it. Refused when the balance is 0.
     */
    suspend fun shareOutBalance(groupId: String, memberId: String, toIds: List<String>)

    /** What I have in, or owe, each group, newest group first. The same as on the group's own screen. */
    fun observeMyBalances(): Flow<List<MyGroupBalance>>

    /**
     * Deletes the group with everyone and every entry in it. What it wrote in my personal ledger stays, as ordinary
     * entries, so no wallet changes.
     */
    suspend fun deleteGroup(groupId: String)
}

class OfflineFirstGroupAdminRepository @Inject constructor(
    private val database: FundMateDatabase,
    private val timeProvider: TimeProvider
) : GroupAdminRepository {
    private val groupDao = database.groupDao()
    private val memberDao = database.memberDao()

    override suspend fun memberBalances(groupId: String): List<MemberBalance> =
        memberDao.balances(groupId).map { MemberBalance(it.member.toModel(), it.balance, it.hasEntries) }

    override suspend fun updateGroup(input: GroupEdit) {
        val name = input.name.trim()
        val edited = input.members.map { it.copy(name = it.name.trim()) }
        require(name.isNotEmpty()) { "Group name is empty" }
        require(edited.all { it.name.isNotEmpty() }) { "Member name is empty" }
        require(edited.count { it.role == MemberRole.TREASURER } == 1) { "Exactly one treasurer" }
        val now = timeProvider.nowMillis()
        val today = timeProvider.today().toEpochDay()
        database.withTransaction {
            val group = requireNotNull(groupDao.getGroup(input.groupId)) { "Unknown group" }
            val saved = memberDao.balances(group.id)
            val (staying, others) = saved.partition { row -> edited.any { it.id == row.member.id } }
            require(staying.size == edited.count { it.id != null }) { "Unknown or repeated member" }
            require(staying.any { it.member.isMe }) { "I cannot leave the group" }

            val editedById = edited.associateBy { it.id }
            val kept = staying.map { row ->
                val edit = editedById.getValue(row.member.id)
                row.member.copy(name = edit.name, role = edit.role.name, leftEpochDay = null)
            }
            val (gone, unused) = others.partition { it.hasEntries || it.member.leftEpochDay != null }
            val left = gone.map { (member) ->
                member.copy(role = MemberRole.MEMBER.name, leftEpochDay = member.leftEpochDay ?: today)
            }
            val firstPosition = saved.maxOf { it.member.position } + 1
            val added = edited.filter { it.id == null }.mapIndexed { index, member ->
                member.toEntity(group.id, firstPosition + index, now)
            }
            val names = (kept + left + added).map { it.name.trim().lowercase() }
            require(names.toSet().size == names.size) { "Duplicate member names" }

            groupDao.updateGroup(group.copy(name = name, updatedAt = now))
            memberDao.delete(unused.map { it.member })
            val unchanged = saved.map { it.member }.toSet()
            memberDao.update((kept + left).filter { it !in unchanged }.map { it.copy(updatedAt = now) })
            groupDao.insertMembers(added)
        }
    }

    override suspend fun payoutInfo(groupId: String, memberId: String, editingId: String?): PayoutInfo {
        val balances = memberDao.balances(groupId)
        val row = requireNotNull(balances.find { it.member.id == memberId }) { "Member is not in this group" }
        val editing = editingId?.let { database.contributionDao().getById(it) }?.contribution?.amount ?: 0L
        return PayoutInfo(
            balance = row.balance - editing,
            // The balances of everyone, also of who left, always add up to the fund.
            fund = balances.sumOf { it.balance } - editing,
            openAdvance = if (row.member.isMe) memberDao.advanceMoves(memberId).openAdvance(editingId) else 0L
        )
    }

    override suspend fun shareOutBalance(groupId: String, memberId: String, toIds: List<String>) {
        val now = timeProvider.nowMillis()
        val today = timeProvider.today().toEpochDay()
        database.withTransaction {
            val rows = memberDao.balances(groupId)
            val from = requireNotNull(rows.find { it.member.id == memberId }) { "Member is not in this group" }
            require(from.member.leftEpochDay != null) { "Only for somebody who left" }
            require(from.balance != 0L) { "There is nothing to share out" }
            // In member order, like every split: the first ones take the extra đồng.
            val takers = rows.map { it.member }.filter { it.leftEpochDay == null && it.id in toIds }
            require(takers.isNotEmpty() && takers.size == toIds.size) { "Only to people who take part, each once" }

            val id = newId()
            val amount = -from.balance
            val title = if (from.balance > 0) TITLE_BALANCE_LEFT else TITLE_DEBT_COVERED
            val kind = GroupExpenseKind.SHARE_OUT.name
            database.groupExpenseDao().insertExpense(
                GroupExpenseEntity(id, groupId, title, amount, memberId, today, note = "", now, now, kind)
            )
            val parts = SplitCalculator.signedAmounts(amount, takers.size)
            database.groupExpenseDao().insertShares(
                takers.mapIndexed { index, member -> ExpenseShareEntity(id, member.id, index, parts[index]) }
            )
        }
    }

    override fun observeMyBalances(): Flow<List<MyGroupBalance>> =
        memberDao.observeMine().map { rows -> rows.map { MyGroupBalance(it.group.toModel(), it.balance) } }

    override suspend fun deleteGroup(groupId: String) = database.withTransaction {
        // In this order: nothing may still point to what is deleted, and no CASCADE may reach my personal ledger.
        database.transactionDao().unlinkGroup(groupId, timeProvider.nowMillis())
        database.groupExpenseDao().deleteByGroup(groupId)
        database.contributionDao().deleteByGroup(groupId)
        memberDao.deleteByGroup(groupId)
        groupDao.deleteGroup(groupId)
    }

    private companion object {
        /** Only backup files show these: a screen goes by the kind of the entry. */
        const val TITLE_BALANCE_LEFT = "Để lại cho nhóm"
        const val TITLE_DEBT_COVERED = "Nhóm gánh phần nợ"
    }
}

private fun EditedMember.toEntity(groupId: String, position: Int, now: Long) =
    MemberEntity(newId(), groupId, name, role.name, isMe = false, position, now, now)
