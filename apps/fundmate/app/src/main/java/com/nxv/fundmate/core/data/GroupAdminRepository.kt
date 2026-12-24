package com.nxv.fundmate.core.data

import androidx.room.withTransaction
import com.nxv.fundmate.core.database.FundMateDatabase
import com.nxv.fundmate.core.database.entity.MemberEntity
import com.nxv.fundmate.core.model.EditedMember
import com.nxv.fundmate.core.model.GroupEdit
import com.nxv.fundmate.core.model.MemberBalance
import com.nxv.fundmate.core.model.MemberRole
import javax.inject.Inject

/** Changes to a group itself: its name and who is in it. Money goes through [GroupRepository]. */
interface GroupAdminRepository {
    /** Everyone the group ever had, also those who left, in member order. */
    suspend fun memberBalances(groupId: String): List<MemberBalance>

    /**
     * Makes the group look like [input], or changes nothing. Members with an id keep their entries, position and
     * balance, and are back if they had left. Whoever is not in the list leaves today, or is deleted when they have no
     * entries. Needs "me", exactly one treasurer, and names nobody else in the group has or had.
     */
    suspend fun updateGroup(input: GroupEdit)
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
}

private fun EditedMember.toEntity(groupId: String, position: Int, now: Long) =
    MemberEntity(newId(), groupId, name, role.name, isMe = false, position, now, now)
