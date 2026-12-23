package com.nxv.fundmate.core.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.nxv.fundmate.core.database.FundMateDatabase
import com.nxv.fundmate.core.database.SEED_DEFAULT_WALLET
import com.nxv.fundmate.core.domain.GroupBalanceCalculator
import com.nxv.fundmate.core.model.Category
import com.nxv.fundmate.core.model.GuestPayment
import com.nxv.fundmate.core.model.Member
import com.nxv.fundmate.core.model.MemberRole
import com.nxv.fundmate.core.model.NewContribution
import com.nxv.fundmate.core.model.NewGroup
import com.nxv.fundmate.core.model.NewGroupExpense
import com.nxv.fundmate.core.model.NewMember
import com.nxv.fundmate.testing.FakeTimeProvider
import com.nxv.fundmate.testing.addContribution
import com.nxv.fundmate.testing.deleteContribution
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Repository + Room together: the group fund rules and the link to the personal ledger. */
@RunWith(AndroidJUnit4::class)
class OfflineFirstGroupRepositoryTest {
    private lateinit var db: FundMateDatabase
    private lateinit var groups: OfflineFirstGroupRepository
    private lateinit var ledger: OfflineFirstLedgerRepository
    private val today = LocalDate.of(2026, 12, 17)
    private val month = YearMonth.of(2026, 12)

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), FundMateDatabase::class.java)
            .addCallback(SEED_DEFAULT_WALLET)
            .allowMainThreadQueries()
            .build()
        val time = FakeTimeProvider(today)
        groups = OfflineFirstGroupRepository(
            db,
            db.groupDao(),
            db.contributionDao(),
            db.groupExpenseDao(),
            db.transactionDao(),
            time
        )
        ledger =
            OfflineFirstLedgerRepository(db.transactionDao(), db.categoryDao(), db.budgetDao(), db.walletDao(), time)
    }

    @After fun tearDown() = db.close()

    private suspend fun badmintonClub(): String = groups.createGroup(
        NewGroup(
            name = "CLB cầu lông",
            members = listOf(
                NewMember("An", MemberRole.MEMBER, isMe = false),
                NewMember("Tôi", MemberRole.TREASURER, isMe = true),
                NewMember("Bình", MemberRole.MEMBER, isMe = false),
                NewMember("Chi", MemberRole.MEMBER, isMe = false)
            )
        )
    )

    @Test fun ac1_createGroup_meFirst_zeroFund() = runTest {
        val id = badmintonClub()

        val summary = groups.observeGroups().first().single()
        assertEquals("CLB cầu lông", summary.group.name)
        assertEquals(0L, summary.fund)
        val members = groups.observeMembers(id).first()
        assertEquals(listOf("Tôi", "An", "Bình", "Chi"), members.map { it.name })
        assertEquals(listOf(0, 1, 2, 3), members.map { it.position })
        assertEquals(1, members.count { it.isMe })
    }

    @Test fun ac3_specExample_fundInList() = runTest {
        val id = badmintonClub()
        val members = groups.observeMembers(id).first()
        members.forEach { groups.addContribution(NewContribution(id, it.id, 200_000, today, "")) }
        groups.addExpense(NewGroupExpense(id, "Thuê sân", 300_000, null, members.take(3).map { it.id }, today, ""))

        assertEquals(500_000L, groups.observeGroups().first().single().fund)
        val shares = groups.observeExpenses(id).first().single().shares
        assertEquals(300_000L, shares.sumOf { it.amount })
    }

    @Test fun ac6_myContributionGoesToPersonalLedger_andIsRemovedWithIt() = runTest {
        val id = badmintonClub()
        val members = groups.observeMembers(id).first()
        val me = members.first { it.isMe }
        val an = members.first { it.name == "An" }

        val myContribution = groups.addContribution(NewContribution(id, me.id, 200_000, today, ""))
        groups.addContribution(NewContribution(id, an.id, 200_000, today, ""))

        val personal = ledger.observeMonth(month).first().single()
        assertEquals(200_000L, personal.amount)
        assertEquals(Category.GROUP_FUND, personal.category)
        assertEquals("Đóng quỹ CLB cầu lông", personal.note)
        assertTrue(personal.isLinkedToGroup)

        groups.deleteContribution(myContribution)
        assertTrue(ledger.observeMonth(month).first().isEmpty())
        assertEquals(200_000L, groups.observeGroups().first().single().fund)
    }

    @Test fun ac5_mePayingAnExpense_writesNoPersonalEntry() = runTest {
        val id = badmintonClub()
        val members = groups.observeMembers(id).first()
        groups.addExpense(NewGroupExpense(id, "Cầu", 90_000, members.first().id, members.map { it.id }, today, ""))

        assertTrue(ledger.observeMonth(month).first().isEmpty())
        assertEquals(0L, groups.observeGroups().first().single().fund)
    }

    @Test fun ac7_deleteExpenseRemovesShares() = runTest {
        val id = badmintonClub()
        val members = groups.observeMembers(id).first()
        val expense = groups.addExpense(NewGroupExpense(id, "Sân", 100_000, null, members.map { it.id }, today, ""))

        groups.deleteExpense(expense)

        assertTrue(groups.observeExpenses(id).first().isEmpty())
        db.query("SELECT COUNT(*) FROM expense_shares", null).use { cursor ->
            cursor.moveToFirst()
            assertEquals(0, cursor.getInt(0))
        }
    }

    @Test(expected = IllegalArgumentException::class)
    fun createGroup_needsExactlyOneMe() = runTest {
        groups.createGroup(NewGroup("X", listOf(NewMember("A", MemberRole.TREASURER, isMe = false))))
    }

    @Test(expected = IllegalArgumentException::class)
    fun addContribution_rejectsMemberOfAnotherGroup() = runTest {
        val first = badmintonClub()
        val second = badmintonClub()
        val outsider = groups.observeMembers(second).first().first()
        groups.addContribution(NewContribution(first, outsider.id, 1, today, ""))
    }

    /** The example of docs/SPEC.md: everyone paid 200.000 yesterday, today 300.000 from the fund for all but Chi. */
    private suspend fun clubWithEntries(): Pair<String, List<Member>> {
        val id = badmintonClub()
        val members = groups.observeMembers(id).first()
        val yesterday = today.minusDays(1)
        members.forEach { groups.addContribution(NewContribution(id, it.id, 200_000, yesterday, "")) }
        groups.addExpense(NewGroupExpense(id, "Thuê sân", 300_000, null, members.take(3).map { it.id }, today, ""))
        return id to members
    }

    private suspend fun fund() = groups.observeGroups().first().single().fund

    private suspend fun balances(id: String, members: List<Member>): List<Long> {
        val balance = GroupBalanceCalculator.calculate(
            members,
            groups.observeContributions(id).first(),
            groups.observeExpenses(id).first()
        )
        return members.map { balance.perMember.getValue(it.id) }
    }

    @Test fun ac98_severalPeoplePayInAtOnce() = runTest {
        val (id, members) = clubWithEntries()
        val before = groups.observeContributions(id).first().map { it.id }.toSet()

        val ids = groups.addContributions(members.drop(1).map { NewContribution(id, it.id, 200_000, today, "") })

        val added = groups.observeContributions(id).first().filterNot { it.id in before }
        assertEquals(ids.toSet(), added.map { it.id }.toSet())
        assertEquals(members.drop(1).map { it.id }.toSet(), added.map { it.memberId }.toSet())
        assertEquals(1, added.map { it.createdAt }.distinct().size)
        assertEquals(1_100_000L, fund())
        assertEquals(listOf(100_000L, 300_000L, 300_000L, 400_000L), balances(id, members))
        assertEquals(1, ledger.observeMonth(month).first().size)

        groups.addContributions(members.map { NewContribution(id, it.id, 50_000, today, "") })
        assertEquals(listOf(50_000L, 200_000L), ledger.observeMonth(month).first().map { it.amount })
    }

    @Test fun ac98_oneStrangerInTheList_savesNothing() = runTest {
        val (id, members) = clubWithEntries()
        val stranger = NewContribution(id, "nobody", 200_000, today, "")

        val result = runCatching {
            groups.addContributions(members.map { stranger.copy(memberId = it.id) } + stranger)
        }

        assertTrue(result.exceptionOrNull() is IllegalArgumentException)
        assertEquals(500_000L, fund())
        assertEquals(1, ledger.observeMonth(month).first().size)
    }

    @Test fun ac100_contributionsOfOneMonth() = runTest {
        val id = badmintonClub()
        val me = groups.observeMembers(id).first().first()
        listOf("2026-11-30", "2026-12-01", "2026-12-31", "2027-01-01").forEach {
            groups.addContribution(NewContribution(id, me.id, 1_000, LocalDate.parse(it), ""))
        }

        val days = groups.observeContributions(id, month).first().map { it.date.toString() }

        assertEquals(listOf("2026-12-31", "2026-12-01"), days)
        assertEquals(4, groups.observeContributions(id).first().size)
    }

    @Test fun ac102_deletingEverythingSavedTogether_leavesTheRest() = runTest {
        val (id, members) = clubWithEntries()
        val wrong = groups.addContributions(members.take(3).map { NewContribution(id, it.id, 250_000, today, "") })
        assertEquals(2, ledger.observeMonth(month).first().size)

        groups.deleteContributions(wrong)

        assertEquals(500_000L, fund())
        assertEquals(4, groups.observeContributions(id).first().size)
        assertEquals(200_000L, ledger.observeMonth(month).first().single().amount)
    }

    @Test fun ac102_deletingOneOfThem_leavesTheOthers() = runTest {
        val (id, members) = clubWithEntries()
        val wrong = groups.addContributions(members.take(3).map { NewContribution(id, it.id, 250_000, today, "") })

        groups.deleteContributions(listOf(wrong[1]))

        assertEquals(1_000_000L, fund())
        assertEquals(listOf(350_000L, 100_000L, 350_000L, 200_000L), balances(id, members))
        assertEquals(2, ledger.observeMonth(month).first().size)
    }

    @Test fun guests_ac1_ac3_ac4_splitPayIntoFund_andAreDeletedWithExpense() = runTest {
        val id = badmintonClub()
        val members = groups.observeMembers(id).first()
        members.forEach { groups.addContribution(NewContribution(id, it.id, 200_000, today, "")) }
        val expense = groups.addExpense(
            NewGroupExpense(id, "Thuê sân", 400_000, null, members.take(3).map { it.id }, today, "", listOf(" Dũng "))
        )

        assertEquals(500_000L, groups.observeGroups().first().single().fund)
        val saved = groups.observeExpenses(id).first().single()
        assertEquals(listOf(GuestPayment("Dũng", 100_000)), saved.guests)
        assertEquals(listOf(100_000L, 100_000L, 100_000L), saved.shares.map { it.amount })

        groups.deleteExpense(expense)
        assertEquals(800_000L, groups.observeGroups().first().single().fund)
        db.query("SELECT COUNT(*) FROM guest_payments", null).use { cursor ->
            cursor.moveToFirst()
            assertEquals(0, cursor.getInt(0))
        }
    }

    @Test fun guests_remainderGoesToMembersFirst_andGuestOnlyIsAllowed() = runTest {
        val id = badmintonClub()
        val members = groups.observeMembers(id).first()
        groups.addExpense(
            NewGroupExpense(
                id,
                "Sân",
                100_000,
                null,
                members.take(2).map {
                    it.id
                },
                today,
                "",
                listOf("Dũng")
            )
        )
        groups.addExpense(NewGroupExpense(id, "Cầu", 50_000, null, emptyList(), today, "", listOf("Em")))

        val expenses = groups.observeExpenses(id).first().associateBy { it.title }
        assertEquals(listOf(33_334L, 33_333L), expenses.getValue("Sân").shares.map { it.amount })
        assertEquals(33_333L, expenses.getValue("Sân").guestTotal)
        assertEquals(50_000L, expenses.getValue("Cầu").guestTotal)
    }

    @Test(expected = IllegalArgumentException::class)
    fun guests_duplicateNamesRejected() = runTest {
        val id = badmintonClub()
        val me = groups.observeMembers(id).first().first()
        groups.addExpense(NewGroupExpense(id, "Sân", 100_000, null, listOf(me.id), today, "", listOf("Dũng", "dũng ")))
    }
}
