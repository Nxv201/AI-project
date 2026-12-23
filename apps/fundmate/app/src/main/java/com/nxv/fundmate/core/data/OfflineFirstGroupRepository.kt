package com.nxv.fundmate.core.data

import androidx.room.withTransaction
import com.nxv.fundmate.core.database.FundMateDatabase
import com.nxv.fundmate.core.database.dao.ContributionDao
import com.nxv.fundmate.core.database.dao.ContributionWithEntry
import com.nxv.fundmate.core.database.dao.GroupDao
import com.nxv.fundmate.core.database.dao.GroupExpenseDao
import com.nxv.fundmate.core.database.entity.ContributionEntity
import com.nxv.fundmate.core.database.entity.ExpenseShareEntity
import com.nxv.fundmate.core.database.entity.GroupEntity
import com.nxv.fundmate.core.database.entity.GroupExpenseEntity
import com.nxv.fundmate.core.database.entity.GuestPaymentEntity
import com.nxv.fundmate.core.database.entity.MemberEntity
import com.nxv.fundmate.core.domain.SplitCalculator
import com.nxv.fundmate.core.model.Contribution
import com.nxv.fundmate.core.model.ExpenseShare
import com.nxv.fundmate.core.model.Group
import com.nxv.fundmate.core.model.GroupExpense
import com.nxv.fundmate.core.model.GroupExpenseKind
import com.nxv.fundmate.core.model.GroupSummary
import com.nxv.fundmate.core.model.GuestPayment
import com.nxv.fundmate.core.model.LinkedEntry
import com.nxv.fundmate.core.model.Member
import com.nxv.fundmate.core.model.MemberRole
import com.nxv.fundmate.core.model.NewContribution
import com.nxv.fundmate.core.model.NewGroup
import com.nxv.fundmate.core.model.NewGroupExpense
import java.time.LocalDate
import java.time.YearMonth
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map

class OfflineFirstGroupRepository @Inject constructor(
    private val database: FundMateDatabase,
    private val groupDao: GroupDao,
    private val contributionDao: ContributionDao,
    private val expenseDao: GroupExpenseDao,
    private val timeProvider: TimeProvider
) : GroupRepository {

    override fun observeGroups(): Flow<List<GroupSummary>> = groupDao.observeGroupsWithFund()
        .map { rows -> rows.map { GroupSummary(it.group.toModel(), it.fund) } }

    override fun observeGroup(groupId: String): Flow<Group?> = groupDao.observeGroup(groupId).map { it?.toModel() }

    override fun observeMembers(groupId: String): Flow<List<Member>> =
        groupDao.observeMembers(groupId).map { rows -> rows.map { it.toModel() } }

    override fun observeContributions(groupId: String, month: YearMonth?): Flow<List<Contribution>> =
        contributionDao.observeByGroup(
            groupId,
            startEpochDay = month?.atDay(1)?.toEpochDay() ?: Long.MIN_VALUE,
            endEpochDay = month?.atEndOfMonth()?.toEpochDay() ?: Long.MAX_VALUE
        ).map { rows -> rows.map { it.toModel() } }

    override fun observeExpenses(groupId: String): Flow<List<GroupExpense>> = combine(
        expenseDao.observeByGroup(groupId),
        expenseDao.observeSharesByGroup(groupId),
        expenseDao.observeGuestPaymentsByGroup(groupId)
    ) { expenses, shares, guests ->
        val sharesByExpense = shares.groupBy { it.expenseId }
        val guestsByExpense = guests.groupBy { it.expenseId }
        expenses.map { expense ->
            expense.toModel(sharesByExpense[expense.id].orEmpty(), guestsByExpense[expense.id].orEmpty())
        }
    }.flowOn(Dispatchers.Default) // Joins years of expenses with their shares: keep that off the main thread.

    override suspend fun createGroup(input: NewGroup): String {
        val name = input.name.trim()
        require(name.isNotEmpty()) { "Group name is empty" }
        require(input.members.count { it.isMe } == 1) { "Exactly one member must be me" }
        require(input.members.count { it.role == MemberRole.TREASURER } == 1) { "Exactly one treasurer" }
        require(input.members.all { it.name.isNotBlank() }) { "Member name is empty" }
        val now = timeProvider.nowMillis()
        val groupId = newId()
        // "Me" always comes first, so the split rule gives the extra đồng to me before others.
        val ordered = input.members.sortedByDescending { it.isMe }
        database.withTransaction {
            groupDao.insertGroup(GroupEntity(groupId, name, now, now))
            groupDao.insertMembers(
                ordered.mapIndexed { index, member ->
                    MemberEntity(newId(), groupId, member.name.trim(), member.role.name, member.isMe, index, now, now)
                }
            )
        }
        return groupId
    }

    override suspend fun addContributions(inputs: List<NewContribution>): List<String> {
        val groupId = requireNotNull(inputs.map { it.groupId }.distinct().singleOrNull()) {
            "Contributions must be for one group"
        }
        require(inputs.all { it.amount > 0 } || (inputs.size == 1 && inputs.single().amount < 0)) {
            "Amounts must be positive, except for one payout on its own"
        }
        // Read once: contributions saved together share it.
        val now = timeProvider.nowMillis()
        val contributions = inputs.map { input ->
            ContributionEntity(
                id = newId(),
                groupId = groupId,
                memberId = input.memberId,
                amount = input.amount,
                epochDay = input.date.toEpochDay(),
                note = input.note.trim(),
                createdAt = now,
                updatedAt = now
            )
        }
        database.withTransaction {
            val group = requireNotNull(groupDao.getGroup(groupId)) { "Unknown group" }
            val members = groupDao.getMembers(groupId).associateBy { it.id }
            require(contributions.all { it.memberId in members }) { "Member is not in this group" }
            contributionDao.insertAll(contributions)
            contributions.zip(inputs).forEach { (contribution, input) ->
                val member = members.getValue(contribution.memberId)
                // A new contribution of someone else has no personal entry to look for.
                if (member.isMe) database.syncPersonalEntry(contribution, member, group.name, input.personal, now)
            }
        }
        return contributions.map { it.id }
    }

    override suspend fun updateContribution(id: String, input: NewContribution) {
        require(input.amount != 0L) { "Amount is 0" }
        val now = timeProvider.nowMillis()
        database.withTransaction {
            val existing = requireNotNull(contributionDao.getById(id)) { "Unknown contribution" }.contribution
            require(existing.groupId == input.groupId) { "Contribution is in another group" }
            val group = requireNotNull(groupDao.getGroup(existing.groupId)) { "Unknown group" }
            val member = groupDao.getMembers(existing.groupId).find { it.id == input.memberId }
            requireNotNull(member) { "Member is not in this group" }
            val isPayout = input.amount < 0
            require(isPayout == (existing.amount < 0)) { "Money paid in and money given back are not swapped" }
            require(!isPayout || member.id == existing.memberId) { "The money was given back to somebody else" }
            val updated = existing.copy(
                memberId = member.id,
                amount = input.amount,
                epochDay = input.date.toEpochDay(),
                note = input.note.trim(),
                updatedAt = now
            )
            contributionDao.update(updated)
            database.syncPersonalEntry(updated, member, group.name, input.personal, now)
        }
    }

    override suspend fun addExpense(input: NewGroupExpense): String {
        val expense = input.checked()
        val id = newId()
        val now = timeProvider.nowMillis()
        database.withTransaction {
            expense.requireMembers(groupDao.getMembers(expense.groupId))
            expenseDao.insertExpense(
                GroupExpenseEntity(
                    id = id,
                    groupId = expense.groupId,
                    title = expense.title,
                    amount = expense.signedAmount,
                    paidByMemberId = expense.paidByMemberId,
                    epochDay = expense.date.toEpochDay(),
                    note = expense.note,
                    createdAt = now,
                    updatedAt = now,
                    kind = expense.kind.name
                )
            )
            expenseDao.insertParts(id, expense)
        }
        return id
    }

    override suspend fun updateExpense(id: String, input: NewGroupExpense) {
        val expense = input.checked()
        val now = timeProvider.nowMillis()
        database.withTransaction {
            val existing = requireNotNull(expenseDao.getById(id)) { "Unknown expense" }
            require(existing.groupId == expense.groupId) { "Expense is in another group" }
            require(existing.kind == expense.kind.name) { "Money spent and money that came in are not swapped" }
            expense.requireMembers(groupDao.getMembers(expense.groupId))
            expenseDao.update(
                existing.copy(
                    title = expense.title,
                    amount = expense.signedAmount,
                    paidByMemberId = expense.paidByMemberId,
                    epochDay = expense.date.toEpochDay(),
                    note = expense.note,
                    updatedAt = now
                )
            )
            expenseDao.deleteShares(id)
            expenseDao.deleteGuestPayments(id)
            expenseDao.insertParts(id, expense)
        }
    }

    override suspend fun getContribution(id: String): Contribution? = contributionDao.getById(id)?.toModel()

    override suspend fun getExpense(id: String): GroupExpense? =
        expenseDao.getById(id)?.toModel(expenseDao.getShares(id), expenseDao.getGuestPayments(id))

    override suspend fun deleteContributions(ids: List<String>) = contributionDao.deleteByIds(ids)

    override suspend fun deleteExpense(id: String) = expenseDao.deleteById(id)
}

/** The input with its texts trimmed, once it is known to make sense whatever the group is. */
private fun NewGroupExpense.checked(): NewGroupExpense {
    val checked = copy(title = title.trim(), note = note.trim(), guestNames = guestNames.map { it.trim() })
    require(checked.title.isNotEmpty()) { "Title is empty" }
    require(amount > 0) { "Amount must be positive" }
    require(checked.guestNames.none { it.isEmpty() }) { "Guest name is empty" }
    require(checked.guestNames.map { it.lowercase() }.toSet().size == guestNames.size) { "Duplicate guest names" }
    require(guestNames.size <= NewGroupExpense.MAX_GUESTS) { "Too many guests" }
    require(participantIds.toSet().size == participantIds.size) { "Duplicate participants" }
    when (kind) {
        GroupExpenseKind.EXPENSE -> Unit

        GroupExpenseKind.INCOME ->
            require(paidByMemberId == null && guestNames.isEmpty()) { "Money that is nobody's has no payer, no guests" }

        GroupExpenseKind.SHARE_OUT ->
            throw IllegalArgumentException("Only GroupAdminRepository.shareOutBalance makes these")
    }
    return checked
}

/** As it is saved: money that comes in is an expense below 0, so the fund and the balances just add up. */
private val NewGroupExpense.signedAmount: Long get() = if (kind == GroupExpenseKind.INCOME) -amount else amount

private fun NewGroupExpense.requireMembers(members: List<MemberEntity>) {
    val memberIds = members.map { it.id }.toSet()
    require(participantIds.all { it in memberIds }) { "Participant is not in this group" }
    require(paidByMemberId == null || paidByMemberId in memberIds) { "Payer is not in this group" }
}

/** Splits the expense [id] equally and saves what each participant carries and what each guest pays. */
private suspend fun GroupExpenseDao.insertParts(id: String, input: NewGroupExpense) {
    // Members first (in the order given), then guests: the extra đồng goes to members first.
    val parts = SplitCalculator.signedAmounts(input.signedAmount, input.participantIds.size + input.guestNames.size)
    insertShares(
        input.participantIds.mapIndexed { index, memberId -> ExpenseShareEntity(id, memberId, index, parts[index]) }
    )
    insertGuestPayments(
        input.guestNames.mapIndexed { index, name ->
            GuestPaymentEntity(id, index, name, parts[input.participantIds.size + index])
        }
    )
}

internal fun newId() = UUID.randomUUID().toString()

internal fun GroupEntity.toModel() = Group(id, name, createdAt)

internal fun MemberEntity.toModel() =
    Member(id, groupId, name, MemberRole.valueOf(role), isMe, position, leftEpochDay?.let(LocalDate::ofEpochDay))

private fun ContributionWithEntry.toModel() = with(contribution) {
    val personal = if (bookedAmount != null && walletId != null) LinkedEntry(bookedAmount, walletId) else null
    Contribution(id, groupId, memberId, amount, LocalDate.ofEpochDay(epochDay), note, createdAt, personal)
}

private fun GroupExpenseEntity.toModel(shares: List<ExpenseShareEntity>, guests: List<GuestPaymentEntity>) =
    GroupExpense(
        id = id,
        groupId = groupId,
        title = title,
        amount = amount,
        paidByMemberId = paidByMemberId,
        date = LocalDate.ofEpochDay(epochDay),
        note = note,
        createdAt = createdAt,
        shares = shares.map { ExpenseShare(it.memberId, it.shareAmount) },
        guests = guests.map { GuestPayment(it.name, it.amount) },
        kind = GroupExpenseKind.valueOf(kind)
    )
