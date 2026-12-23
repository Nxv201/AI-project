package com.nxv.fundmate.core.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.nxv.fundmate.core.database.FundMateDatabase
import com.nxv.fundmate.core.database.SEED_DEFAULT_WALLET
import com.nxv.fundmate.core.domain.GroupBalanceCalculator
import com.nxv.fundmate.core.model.EditedMember
import com.nxv.fundmate.core.model.GroupEdit
import com.nxv.fundmate.core.model.GroupHistoryItem
import com.nxv.fundmate.core.model.Member
import com.nxv.fundmate.core.model.MemberRole
import com.nxv.fundmate.core.model.NewContribution
import com.nxv.fundmate.core.model.NewGroup
import com.nxv.fundmate.core.model.NewGroupExpense
import com.nxv.fundmate.core.model.NewMember
import com.nxv.fundmate.testing.FakeTimeProvider
import java.time.LocalDate
import kotlin.random.Random
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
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

    private suspend fun changeContributions(): String {
        val saved = groups.observeContributions(groupId).first().randomOrNull(random)?.id
        val inputs = somePeople().map { newContribution(it) }
        return when {
            saved == null || random.nextInt(3) == 0 -> {
                groups.addContributions(inputs)
                "add $inputs"
            }

            random.nextBoolean() -> {
                groups.updateContribution(saved, inputs.first())
                "change $saved to ${inputs.first()}"
            }

            else -> {
                groups.deleteContributions(listOf(saved))
                "delete contribution $saved"
            }
        }
    }

    private suspend fun changeExpenses(): String {
        val saved = groups.observeExpenses(groupId).first().randomOrNull(random)?.id
        val input = newExpense()
        return when {
            saved == null || random.nextInt(3) == 0 -> {
                groups.addExpense(input)
                "add $input"
            }

            random.nextInt(3) > 0 -> {
                groups.updateExpense(saved, input)
                "change $saved to $input"
            }

            else -> {
                groups.deleteExpense(saved)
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
        val history = GroupHistoryItem.merge(contributions, expenses)
        members.forEach {
            assertEquals(after, balance.perMember[it.id], GroupBalanceCalculator.statement(it.id, history).balance)
        }
        expenses.forEach { expense ->
            assertEquals(after, expense.amount, expense.shares.sumOf { it.amount } + expense.guestTotal)
        }

        // My personal ledger has exactly what I paid in.
        val mine = contributions.filter { it.memberId == members.first().id }.map { Triple(it.id, it.amount, it.date) }
        val booked = ledger.observeBetween(today.minusDays(DAYS), today).first()
            .map { Triple(it.sourceContributionId, it.amount, it.date) }
        assertEquals(after, mine.size, booked.size)
        assertEquals(after, mine.toSet(), booked.toSet())
    }

    private fun newContribution(member: Member) = NewContribution(groupId, member.id, amount(), day(), "")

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
