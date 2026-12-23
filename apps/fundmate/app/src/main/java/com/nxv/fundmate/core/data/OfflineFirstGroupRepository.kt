package com.nxv.fundmate.core.data

import androidx.room.withTransaction
import com.nxv.fundmate.core.database.FundMateDatabase
import com.nxv.fundmate.core.database.dao.ContributionDao
import com.nxv.fundmate.core.database.dao.GroupDao
import com.nxv.fundmate.core.database.dao.GroupExpenseDao
import com.nxv.fundmate.core.database.dao.TransactionDao
import com.nxv.fundmate.core.database.dao.defaultWalletId
import com.nxv.fundmate.core.database.entity.ContributionEntity
import com.nxv.fundmate.core.database.entity.ExpenseShareEntity
import com.nxv.fundmate.core.database.entity.GroupEntity
import com.nxv.fundmate.core.database.entity.GroupExpenseEntity
import com.nxv.fundmate.core.database.entity.GuestPaymentEntity
import com.nxv.fundmate.core.database.entity.MemberEntity
import com.nxv.fundmate.core.database.entity.TransactionEntity
import com.nxv.fundmate.core.domain.SplitCalculator
import com.nxv.fundmate.core.model.Category
import com.nxv.fundmate.core.model.Contribution
import com.nxv.fundmate.core.model.ExpenseShare
import com.nxv.fundmate.core.model.Group
import com.nxv.fundmate.core.model.GroupExpense
import com.nxv.fundmate.core.model.GroupSummary
import com.nxv.fundmate.core.model.GuestPayment
import com.nxv.fundmate.core.model.Member
import com.nxv.fundmate.core.model.MemberRole
import com.nxv.fundmate.core.model.NewContribution
import com.nxv.fundmate.core.model.NewGroup
import com.nxv.fundmate.core.model.NewGroupExpense
import com.nxv.fundmate.core.model.TransactionType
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
    private val transactionDao: TransactionDao,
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
            expense.toModel(
                shares = sharesByExpense[expense.id].orEmpty().map { ExpenseShare(it.memberId, it.shareAmount) },
                guests = guestsByExpense[expense.id].orEmpty().map { GuestPayment(it.name, it.amount) }
            )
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
        require(inputs.all { it.amount > 0 }) { "Amount must be positive" }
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
            contributions.filter { members.getValue(it.memberId).isMe }.forEach { contribution ->
                transactionDao.upsert(
                    TransactionEntity(
                        id = newId(),
                        type = TransactionType.EXPENSE.name,
                        amount = contribution.amount,
                        category = Category.GROUP_FUND.id,
                        note = "Đóng quỹ ${group.name}",
                        epochDay = contribution.epochDay,
                        sourceContributionId = contribution.id,
                        walletId = database.walletDao().defaultWalletId(),
                        createdAt = now,
                        updatedAt = now
                    )
                )
            }
        }
        return contributions.map { it.id }
    }

    override suspend fun addExpense(input: NewGroupExpense): String {
        val title = input.title.trim()
        require(title.isNotEmpty()) { "Title is empty" }
        val guestNames = input.guestNames.map { it.trim() }
        require(guestNames.none { it.isEmpty() }) { "Guest name is empty" }
        require(guestNames.map { it.lowercase() }.toSet().size == guestNames.size) { "Duplicate guest names" }
        require(guestNames.size <= NewGroupExpense.MAX_GUESTS) { "Too many guests" }
        val id = newId()
        val now = timeProvider.nowMillis()
        database.withTransaction {
            val memberIds = groupDao.getMembers(input.groupId).map { it.id }.toSet()
            require(input.participantIds.all { it in memberIds }) { "Participant is not in this group" }
            require(input.paidByMemberId == null || input.paidByMemberId in memberIds) { "Payer is not in this group" }
            require(input.participantIds.toSet().size == input.participantIds.size) { "Duplicate participants" }
            // Members first (in the order given), then guests: the extra đồng goes to members first.
            val parts = SplitCalculator.amounts(input.amount, input.participantIds.size + guestNames.size)
            expenseDao.insertExpense(
                GroupExpenseEntity(
                    id = id,
                    groupId = input.groupId,
                    title = title,
                    amount = input.amount,
                    paidByMemberId = input.paidByMemberId,
                    epochDay = input.date.toEpochDay(),
                    note = input.note.trim(),
                    createdAt = now,
                    updatedAt = now
                )
            )
            expenseDao.insertShares(
                input.participantIds.mapIndexed { index, memberId ->
                    ExpenseShareEntity(id, memberId, index, parts[index])
                }
            )
            expenseDao.insertGuestPayments(
                guestNames.mapIndexed { index, name ->
                    GuestPaymentEntity(id, index, name, parts[input.participantIds.size + index])
                }
            )
        }
        return id
    }

    override suspend fun deleteContributions(ids: List<String>) = contributionDao.deleteByIds(ids)

    override suspend fun deleteExpense(id: String) = expenseDao.deleteById(id)
}

private fun newId() = UUID.randomUUID().toString()

private fun GroupEntity.toModel() = Group(id, name, createdAt)

private fun MemberEntity.toModel() = Member(id, groupId, name, MemberRole.valueOf(role), isMe, position)

private fun ContributionEntity.toModel() =
    Contribution(id, groupId, memberId, amount, LocalDate.ofEpochDay(epochDay), note, createdAt)

private fun GroupExpenseEntity.toModel(shares: List<ExpenseShare>, guests: List<GuestPayment>) = GroupExpense(
    id = id,
    groupId = groupId,
    title = title,
    amount = amount,
    paidByMemberId = paidByMemberId,
    date = LocalDate.ofEpochDay(epochDay),
    note = note,
    createdAt = createdAt,
    shares = shares,
    guests = guests
)
