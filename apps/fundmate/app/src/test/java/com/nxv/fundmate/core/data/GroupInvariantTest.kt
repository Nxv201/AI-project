package com.nxv.fundmate.core.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.nxv.fundmate.core.database.FundMateDatabase
import com.nxv.fundmate.core.database.SEED_DEFAULT_WALLET
import com.nxv.fundmate.core.domain.GroupBalanceCalculator
import com.nxv.fundmate.core.model.EditedMember
import com.nxv.fundmate.core.model.GroupEdit
import com.nxv.fundmate.core.model.GroupExpenseKind
import com.nxv.fundmate.core.model.GroupHistoryItem
import com.nxv.fundmate.core.model.Member
import com.nxv.fundmate.core.model.MemberRole
import com.nxv.fundmate.core.model.NewContribution
import com.nxv.fundmate.core.model.NewGroup
import com.nxv.fundmate.core.model.NewGroupExpense
import com.nxv.fundmate.core.model.NewMember
import com.nxv.fundmate.core.model.TransactionType
import com.nxv.fundmate.core.model.Wallet
import com.nxv.fundmate.testing.FakeTimeProvider
import com.nxv.fundmate.testing.newIncome
import java.time.LocalDate
import kotlin.random.Random
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Hundreds of random changes to one group in a real database, and the rules that must hold after each of them. The seed
 * is fixed, so a failure happens again at the same step.
 */
@RunWith(AndroidJUnit4::class)
class GroupInvariantTest {
    private lateinit var db: FundMateDatabase
    private lateinit var groups: OfflineFirstGroupRepository
    private lateinit var admin: OfflineFirstGroupAdminRepository
    private lateinit var ledger: OfflineFirstLedgerRepository
    private lateinit var groupId: String
    private lateinit var members: List<Member>
    private var newNames = 0
    private val kindsSeen = mutableSetOf<GroupExpenseKind>()
    private val today = LocalDate.of(2026, 12, 17)
    private val random = Random(SEED)

    @Before fun setUp() = runTest {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), FundMateDatabase::class.java)
            .addCallback(SEED_DEFAULT_WALLET)
            .allowMainThreadQueries()
            .build()
        val time = FakeTimeProvider(today)
        groups = OfflineFirstGroupRepository(db, db.groupDao(), db.contributionDao(), db.groupExpenseDao(), time)
        admin = OfflineFirstGroupAdminRepository(db, time)
        ledger =
            OfflineFirstLedgerRepository(db.transactionDao(), db.categoryDao(), db.budgetDao(), db.walletDao(), time)
        createGroup()
    }

    /** From here on, everything that changes is in this group. */
    private suspend fun createGroup() {
        groupId = groups.createGroup(
            NewGroup(
                "CLB cầu lông",
                listOf("Tôi", "An", "Bình", "Chi", "Em").mapIndexed { i, name ->
                    NewMember(name, if (i == 0) MemberRole.TREASURER else MemberRole.MEMBER, isMe = i == 0)
                }
            )
        )
        members = groups.observeMembers(groupId).first()
    }

    @After fun tearDown() = db.close()

    @Test fun ac112_balancesAddUpToTheFund_afterEveryChange() = runTest(timeout = 3.minutes) {
        repeat(STEPS) { step -> assertRules("step $step: ${changeSomething()}") }
        // Every kind of entry was there, so the rules were put to the test with all of them.
        assertEquals(GroupExpenseKind.entries.toSet(), kindsSeen)
    }

    @Test fun ac154_myBalances_areTheOnesOnTheScreenOfEachGroup() = runTest(timeout = 3.minutes) {
        val expected = List(2) {
            if (it > 0) createGroup()
            var steps = 0
            // Until the group has every kind of entry, also money given back.
            while (steps++ < STEPS / 2 || !hasEveryKindOfEntry()) changeSomething()
            val history = groups.observeContributions(groupId).first() to groups.observeExpenses(groupId).first()
            groupId to GroupBalanceCalculator.calculate(members, history.first, history.second)
                .perMember.getValue(members.first().id)
        }

        // Newest group first, like in the list of groups.
        val mine = admin.observeMyBalances().first()
        assertEquals(expected.reversed(), mine.map { it.group.id to it.balance })
        assertEquals(groups.observeGroups().first().map { it.group }, mine.map { it.group })
    }

    private suspend fun hasEveryKindOfEntry(): Boolean =
        groups.observeExpenses(groupId).first().map { it.kind }.toSet() == GroupExpenseKind.entries.toSet() &&
            groups.observeContributions(groupId).first().any { it.isPayout }

    /**
     * What I paid out of pocket is all that my ledger does not know about. That holds as long as I let it write down
     * everything, and change nothing that a later payout already counted with.
     */
    @Test fun ac112_myWallets_areOffByWhatIPaidOutOfPocket() = runTest(timeout = 3.minutes) {
        val me = members.first()
        fun expense() = newExpense().copy(paidByMemberId = me.id)
        repeat(STEPS) { step ->
            val moves = db.memberDao().advanceMoves(me.id)
            val changeable = moves.drop(maxOf(0, moves.indexOfLast { it.delta <= 0 })).randomOrNull(random)
            val what = random.nextInt(6)
            when {
                what == 0 -> groups.addContributions(listOf(newContribution(me)))
                what <= 2 -> groups.addContributions(listOf(newPayout(me)))
                what == 3 || changeable == null -> groups.addExpense(expense())
                changeable.delta > 0 && what == 4 -> groups.deleteExpense(changeable.id)
                changeable.delta > 0 -> groups.updateExpense(changeable.id, expense())
                what == 4 -> groups.deleteContributions(listOf(changeable.id))
                else -> groups.updateContribution(changeable.id, newPayout(me))
            }

            val paidIn = groups.observeContributions(groupId).first().sumOf { it.amount }
            val advanced = groups.observeExpenses(groupId).first().sumOf { it.amount }
            val real = -paidIn - advanced
            val open = admin.payoutInfo(groupId, me.id, null).openAdvance
            assertEquals("step $step", open, db.walletDao().sumOf(Wallet.DEFAULT_ID) - real)
        }
    }

    /** Adds, changes or deletes something at random. Returns what it did, for the message of a failure. */
    private suspend fun changeSomething(): String = when (random.nextInt(5)) {
        0 -> changeMembers()
        1, 2 -> changeContributions()
        else -> changeExpenses()
    }

    /** People leave, come back, join and get other names, and somebody becomes the treasurer. No money may move. */
    private suspend fun changeMembers(): String {
        val before = admin.memberBalances(groupId)
        val staying = before.map { it.member }.filter { it.isMe || random.nextInt(4) > 0 }
        val people = staying.map { it.id to if (random.nextInt(5) == 0) newName() else it.name } +
            List(if (before.size < MAX_MEMBERS) random.nextInt(2) else 0) { null to newName() }
        val treasurer = random.nextInt(people.size)
        val edit = GroupEdit(
            groupId,
            newName(),
            people.mapIndexed { i, (id, name) ->
                EditedMember(id, name, if (i == treasurer) MemberRole.TREASURER else MemberRole.MEMBER)
            }
        )
        admin.updateGroup(edit)

        members = groups.observeMembers(groupId).first()
        val after = admin.memberBalances(groupId).associate { it.member.id to it.balance }
        before.forEach { assertEquals("$edit", it.balance, after[it.member.id] ?: 0L) }
        assertEquals("$edit", people.map { it.second }, members.filter { it.isActive }.map { it.name })
        assertEquals("$edit", people[treasurer].second, members.single { it.role == MemberRole.TREASURER }.name)
        return "$edit"
    }

    private fun newName() = "Tên ${newNames++}"

    /** Somebody who left and is not even leaves that to the others. Returns null when there is nobody like that. */
    private suspend fun shareOutSomething(): String? {
        val before = admin.memberBalances(groupId).filter { !it.member.isActive && it.balance != 0L }
        val from = before.randomOrNull(random) ?: return null
        val to = members.filter { it.isActive }.shuffled(random).run { take(random.nextInt(1, size + 1)) }
        admin.shareOutBalance(groupId, from.member.id, to.map { it.id })

        val after = admin.memberBalances(groupId).associate { it.member.id to it.balance }
        val what = "share out $from to $to"
        assertEquals(what, 0L, after[from.member.id])
        return what
    }

    private suspend fun changeContributions(): String {
        val saved = groups.observeContributions(groupId).first().randomOrNull(random)
        return when {
            saved == null || random.nextInt(3) == 0 -> {
                val people = somePeople()
                val payout = random.nextInt(3) == 0
                val inputs = if (payout) listOf(newPayout(people.first())) else people.map { newContribution(it) }
                groups.addContributions(inputs)
                "add $inputs"
            }

            random.nextBoolean() -> {
                val input = if (saved.isPayout) {
                    newPayout(members.single { it.id == saved.memberId })
                } else {
                    newContribution(members.random(random))
                }
                groups.updateContribution(saved.id, input)
                "change $saved to $input"
            }

            else -> {
                groups.deleteContributions(listOf(saved.id))
                "delete contribution $saved"
            }
        }
    }

    private suspend fun changeExpenses(): String {
        if (random.nextInt(4) == 0) shareOutSomething()?.let { return it }
        val saved = groups.observeExpenses(groupId).first().randomOrNull(random)
        return when {
            saved == null || random.nextInt(3) == 0 -> {
                val input = if (random.nextInt(3) == 0) newIncome() else newExpense()
                groups.addExpense(input)
                "add $input"
            }

            // What was handed on can only be deleted.
            random.nextInt(3) > 0 && saved.kind != GroupExpenseKind.SHARE_OUT -> {
                val input = if (saved.kind == GroupExpenseKind.INCOME) newIncome() else newExpense()
                groups.updateExpense(saved.id, input)
                "change $saved to $input"
            }

            else -> {
                groups.deleteExpense(saved.id)
                "delete expense $saved"
            }
        }
    }

    private suspend fun assertRules(after: String) {
        val contributions = groups.observeContributions(groupId).first()
        val expenses = groups.observeExpenses(groupId).first()
        val balance = GroupBalanceCalculator.calculate(members, contributions, expenses)
        assertEquals(after, balance.fund, balance.perMember.values.sum())
        assertEquals(after, balance.fund, groups.observeGroups().first().single().fund)
        // The same balances whether SQL or Kotlin adds them up.
        assertEquals(after, balance.perMember, admin.memberBalances(groupId).associate { it.member.id to it.balance })
        val mine = admin.observeMyBalances().first().single()
        assertEquals(after, balance.perMember[members.first().id], mine.balance)
        val history = GroupHistoryItem.merge(contributions, expenses)
        members.forEach {
            assertEquals(after, balance.perMember[it.id], GroupBalanceCalculator.statement(it.id, history).balance)
        }
        expenses.forEach { expense ->
            assertEquals(after, expense.amount, expense.shares.sumOf { it.amount } + expense.guestTotal)
            // The screens and the backup file go by the kind for this.
            val isBelowZero = expense.kind == GroupExpenseKind.INCOME ||
                (expense.kind == GroupExpenseKind.SHARE_OUT && !expense.coversDebt)
            assertEquals(after, isBelowZero, expense.amount < 0)
            assertTrue(after, expense.shares.all { if (isBelowZero) it.amount <= 0 else it.amount >= 0 })
        }
        kindsSeen += expenses.map { it.kind }

        // My personal ledger has exactly what I paid in, and nothing else but money I got back.
        val (back, paidIn) = contributions.filter { it.memberId == members.first().id }.partition { it.isPayout }
        val (income, expense) = ledger.observeBetween(today.minusDays(DAYS), today).first()
            .partition { it.type == TransactionType.INCOME }
        assertEquals(after, paidIn.size, expense.size)
        assertEquals(
            after,
            paidIn.map { Triple(it.id, it.amount, it.date) }.toSet(),
            expense.map { Triple(it.sourceContributionId, it.amount, it.date) }.toSet()
        )
        income.forEach { entry ->
            val payout = back.single { it.id == entry.sourceContributionId }
            assertTrue(after, entry.amount in 1..-payout.amount && entry.date == payout.date)
        }
    }

    private fun newContribution(member: Member) = NewContribution(groupId, member.id, amount(), day(), "")

    private fun newPayout(member: Member) = newContribution(member).let { it.copy(amount = -it.amount) }

    private fun newExpense() = NewGroupExpense(
        groupId = groupId,
        title = "Khoản",
        amount = amount(),
        paidByMemberId = if (random.nextBoolean()) null else members.random(random).id,
        participantIds = somePeople().map { it.id },
        date = day(),
        note = "",
        guestNames = List(random.nextInt(3)) { "Khách $it" }
    )

    private fun newIncome() = newIncome(groupId, amount(), somePeople().map { it.id }, day())

    /** At least one member, in member order. */
    private fun somePeople(): List<Member> =
        members.filter { random.nextBoolean() }.ifEmpty { listOf(members.random(random)) }

    private fun amount() = random.nextLong(1, 1_000_000)

    private fun day() = today.minusDays(random.nextLong(DAYS))

    private companion object {
        const val SEED = 1_122_026
        const val STEPS = 300
        const val DAYS = 60L
        const val MAX_MEMBERS = 12
    }
}
