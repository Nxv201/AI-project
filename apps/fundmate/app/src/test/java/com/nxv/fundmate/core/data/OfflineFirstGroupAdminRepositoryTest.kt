package com.nxv.fundmate.core.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.nxv.fundmate.core.database.FundMateDatabase
import com.nxv.fundmate.core.database.SEED_DEFAULT_WALLET
import com.nxv.fundmate.core.model.EditedMember
import com.nxv.fundmate.core.model.GroupEdit
import com.nxv.fundmate.core.model.GroupExpenseKind
import com.nxv.fundmate.core.model.Member
import com.nxv.fundmate.core.model.MemberRole
import com.nxv.fundmate.core.model.NewContribution
import com.nxv.fundmate.core.model.NewGroup
import com.nxv.fundmate.core.model.NewGroupExpense
import com.nxv.fundmate.core.model.NewMember
import com.nxv.fundmate.core.model.PayoutInfo
import com.nxv.fundmate.core.model.Wallet
import com.nxv.fundmate.testing.FakeTimeProvider
import com.nxv.fundmate.testing.addContribution
import com.nxv.fundmate.testing.newIncome
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Who is in a group, on a real database: the money must not move when people do. */
@RunWith(AndroidJUnit4::class)
class OfflineFirstGroupAdminRepositoryTest {
    private lateinit var db: FundMateDatabase
    private lateinit var groups: OfflineFirstGroupRepository
    private lateinit var admin: OfflineFirstGroupAdminRepository
    private lateinit var groupId: String
    private val today = LocalDate.of(2026, 12, 17)

    /** The example of docs/SPEC.md: 200.000 from everyone yesterday, today 300.000 from the fund for all but Chi. */
    @Before fun setUp() = runTest {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), FundMateDatabase::class.java)
            .addCallback(SEED_DEFAULT_WALLET)
            .allowMainThreadQueries()
            .build()
        val time = FakeTimeProvider(today)
        groups = OfflineFirstGroupRepository(db, db.groupDao(), db.contributionDao(), db.groupExpenseDao(), time)
        admin = OfflineFirstGroupAdminRepository(db, time)
        groupId = groups.createGroup(
            NewGroup(
                "CLB cầu lông",
                listOf("Tôi", "An", "Bình", "Chi").mapIndexed { i, name ->
                    NewMember(name, if (i == 0) MemberRole.TREASURER else MemberRole.MEMBER, isMe = i == 0)
                }
            )
        )
        val everyone = members()
        groups.addContributions(
            everyone.map { NewContribution(groupId, it.id, 200_000, today.minusDays(1), "") }
        )
        groups.addExpense(
            NewGroupExpense(groupId, "Thuê sân", 300_000, null, everyone.take(3).map { it.id }, today, "")
        )
    }

    @After fun tearDown() = db.close()

    private suspend fun members(): List<Member> = groups.observeMembers(groupId).first()

    private suspend fun member(name: String): Member = members().single { it.name == name }

    private suspend fun balances(): Map<String, Long> =
        admin.memberBalances(groupId).associate { it.member.name to it.balance }

    private suspend fun fund(): Long = groups.observeGroups().first().single().fund

    private fun Member.edited() = EditedMember(id, name, role)

    /** Saves the group with [change] made to the list of people who take part. */
    private suspend fun edit(name: String = "CLB cầu lông", change: (List<EditedMember>) -> List<EditedMember>) =
        admin.updateGroup(GroupEdit(groupId, name, change(members().filter { it.isActive }.map { it.edited() })))

    private suspend fun leave(name: String) = edit { list -> list.filterNot { it.name == name } }

    private suspend fun join(name: String) = edit { it + EditedMember(null, name, MemberRole.MEMBER) }

    private suspend fun assertRefused(change: (List<EditedMember>) -> List<EditedMember>) {
        val before = members()
        try {
            edit(name = "Tên khác", change)
            fail("Expected IllegalArgumentException")
        } catch (_: IllegalArgumentException) {
        }
        assertEquals(before, members())
        assertEquals("CLB cầu lông", groups.observeGroup(groupId).first()?.name)
    }

    @Test fun ac113_someoneNewStartsAtZero_andOldEntriesDoNotChange() = runTest {
        val expense = groups.observeExpenses(groupId).first()

        join("Dũng")

        assertEquals(
            listOf("Tôi" to 100_000L, "An" to 100_000L, "Bình" to 100_000L, "Chi" to 200_000L, "Dũng" to 0L),
            balances().toList()
        )
        assertEquals(500_000L, fund())
        assertEquals(expense, groups.observeExpenses(groupId).first())
        with(member("Dũng")) {
            assertEquals(4, position)
            assertTrue(isActive && !isMe)
        }
    }

    @Test fun ac114_newNamesShowEverywhere_andNoMoneyMoves() = runTest {
        val before = admin.memberBalances(groupId)
        val an = member("An").id

        edit(name = " CLB Q7 ") { list -> list.map { if (it.id == an) it.copy(name = " An Lê ") else it } }

        assertEquals("CLB Q7", groups.observeGroups().first().single().group.name)
        assertEquals("CLB Q7", groups.observeGroup(groupId).first()?.name)
        assertEquals(
            before.map { if (it.member.id == an) it.copy(member = it.member.copy(name = "An Lê")) else it },
            admin.memberBalances(groupId)
        )
        val personal = db.transactionDao().observeBetween(0, Long.MAX_VALUE).first().single()
        assertEquals("Đóng quỹ CLB cầu lông", personal.note)
    }

    @Test fun ac115_whoLeaves_keepsTheirBalance_whateverItIs() = runTest {
        val binh = member("Bình").id
        val an = member("An").id
        groups.addExpense(NewGroupExpense(groupId, "Cầu", 100_000, null, listOf(binh), today, ""))
        groups.addExpense(NewGroupExpense(groupId, "Nước", 150_000, null, listOf(an), today, ""))
        val before = balances()
        assertEquals(listOf(100_000L, -50_000L, 0L, 200_000L), before.values.toList())

        edit { list -> list.take(1) }

        assertEquals(before, balances())
        assertEquals(250_000L, fund())
        assertEquals(listOf(null, today, today, today), members().map { it.leftOn })
    }

    @Test fun ac116_whoHasNoEntries_isDeleted_andTheNameIsFree() = runTest {
        join("Dũng")
        val first = member("Dũng").id

        leave("Dũng")
        assertEquals(listOf("Tôi", "An", "Bình", "Chi"), members().map { it.name })

        join("Dũng")
        assertTrue(member("Dũng").id != first)
    }

    @Test fun whoLeft_staysSo_evenOnceTheirEntriesAreDeleted() = runTest {
        val chi = member("Chi").id
        leave("Chi")
        val paid = groups.observeContributions(groupId).first().single { it.memberId == chi }
        groups.deleteContributions(listOf(paid.id))

        edit(name = "CLB Q7") { it }

        assertEquals(today, member("Chi").leftOn)
        assertEquals(0L, balances()["Chi"])
    }

    @Test fun ac117_whoComesBack_isTheSamePerson() = runTest {
        val chi = member("Chi")
        leave("Chi")
        join("Dũng")
        assertEquals(4, member("Dũng").position)

        edit { it + chi.edited() }

        assertEquals(chi, member("Chi"))
        assertEquals(200_000L, balances()["Chi"])
        assertEquals(listOf("Tôi", "An", "Bình", "Chi", "Dũng"), members().map { it.name })
    }

    @Test fun ac118_aNameIsTaken_alsoByWhoLeft() = runTest {
        leave("Chi")

        assertRefused { it + EditedMember(null, " AN ", MemberRole.MEMBER) }
        assertRefused { it + EditedMember(null, "chi", MemberRole.MEMBER) }
        // Leaving and being replaced under the same name in one go would do the same.
        assertRefused { list -> list.filterNot { it.name == "Bình" } + EditedMember(null, "Bình", MemberRole.MEMBER) }
    }

    @Test fun ac119_oneTreasurerWhoTakesPart_andMeAlways() = runTest {
        val binh = member("Bình").id
        fun role(isTreasurer: Boolean) = if (isTreasurer) MemberRole.TREASURER else MemberRole.MEMBER
        edit { list -> list.map { it.copy(role = role(it.id == binh)) } }
        assertEquals("Bình", members().single { it.role == MemberRole.TREASURER }.name)

        edit { list -> list.filterNot { it.id == binh }.map { it.copy(role = role(it.name == "Tôi")) } }
        assertEquals("Tôi", members().single { it.role == MemberRole.TREASURER }.name)

        assertRefused { list -> list.drop(1).mapIndexed { i, member -> member.copy(role = role(i == 0)) } }
        assertRefused { list -> list.map { it.copy(role = MemberRole.MEMBER) } }
        assertRefused { list -> list.map { it.copy(role = MemberRole.TREASURER) } }
    }

    @Test fun updateGroup_refusesPeopleItDoesNotKnow_andEmptyNames() = runTest {
        assertRefused { it + EditedMember("somebody", "Em", MemberRole.MEMBER) }
        assertRefused { it + it.last().copy(name = "Chi hai") }
        assertRefused { it + EditedMember(null, "  ", MemberRole.MEMBER) }
        try {
            edit(name = " ") { it }
            fail("Expected IllegalArgumentException")
        } catch (_: IllegalArgumentException) {
        }
    }

    @Test fun payoutInfo_isAsIfThePayoutBeingEditedWasNotThere() = runTest {
        val (me, an) = members()
        groups.addExpense(NewGroupExpense(groupId, "Cầu", 30_000, me.id, listOf(an.id), today, ""))
        assertEquals(PayoutInfo(130_000, 500_000, 30_000), admin.payoutInfo(groupId, me.id, null))
        assertEquals(PayoutInfo(70_000, 500_000, 0), admin.payoutInfo(groupId, an.id, null))

        val payout = groups.addContribution(NewContribution(groupId, me.id, -100_000, today, ""))

        assertEquals(PayoutInfo(130_000, 500_000, 30_000), admin.payoutInfo(groupId, me.id, payout))
        assertEquals(PayoutInfo(30_000, 400_000, 0), admin.payoutInfo(groupId, me.id, null))
    }

    private suspend fun shareOut(name: String, vararg to: String) =
        admin.shareOutBalance(groupId, member(name).id, to.map { member(it).id })

    @Test fun ac148_whoLeft_canLeaveTheirMoneyToTheGroup() = runTest {
        leave("Chi")
        val ledger = db.transactionDao().observeBetween(0, Long.MAX_VALUE).first()

        // The first members take the extra đồng, whatever order they were picked in.
        shareOut("Chi", "Bình", "An", "Tôi")

        assertEquals(mapOf("Tôi" to 166_667L, "An" to 166_667L, "Bình" to 166_666L, "Chi" to 0L), balances())
        assertEquals(500_000L, fund())
        assertEquals(ledger, db.transactionDao().observeBetween(0, Long.MAX_VALUE).first())
        with(groups.observeExpenses(groupId).first().first()) {
            assertEquals(GroupExpenseKind.SHARE_OUT, kind)
            assertEquals("Để lại cho nhóm", title)
            assertEquals(today, date)
            assertFalse(coversDebt)
        }
    }

    /** An used 150.000 more than An had, and left. */
    private suspend fun anLeavesOwing() {
        groups.addExpense(NewGroupExpense(groupId, "Nước", 150_000, null, listOf(member("An").id), today, ""))
        leave("An")
    }

    @Test fun ac149_theGroupCanCoverWhatSomebodyOwed_withoutWhoIsNew() = runTest {
        anLeavesOwing()
        join("Em")
        assertEquals(-50_000L, balances()["An"])

        shareOut("An", "Tôi", "Bình", "Chi")

        assertEquals(
            mapOf("Tôi" to 83_333L, "An" to 0L, "Bình" to 83_333L, "Chi" to 183_334L, "Em" to 0L),
            balances()
        )
        assertEquals(350_000L, fund())
        with(groups.observeExpenses(groupId).first().first()) {
            assertEquals("Nhóm gánh phần nợ", title)
            assertTrue(coversDebt)
        }
    }

    @Test fun ac150_oneDong_goesToTheFirstOne() = runTest {
        groups.addExpense(NewGroupExpense(groupId, "Nước", 99_999, null, listOf(member("An").id), today, ""))
        leave("An")
        assertEquals(1L, balances()["An"])

        shareOut("An", "Tôi", "Bình", "Chi")

        assertEquals(mapOf("Tôi" to 100_001L, "An" to 0L, "Bình" to 100_000L, "Chi" to 200_000L), balances())
        assertEquals(listOf(-1L, 0L, 0L), groups.observeExpenses(groupId).first().first().shares.map { it.amount })
    }

    @Test fun ac151_deletingTheEntry_bringsEveryBalanceBack_andItCannotBeEdited() = runTest {
        anLeavesOwing()
        val before = balances()
        shareOut("An", "Tôi", "Chi")
        val entry = groups.observeExpenses(groupId).first().first()
        val asExpense = NewGroupExpense(groupId, "Khác", 1, null, entry.shares.map { it.memberId }, today, "")
        GroupExpenseKind.entries.forEach { kind ->
            val edited = runCatching { groups.updateExpense(entry.id, asExpense.copy(kind = kind)) }
            assertTrue("$kind", edited.exceptionOrNull() is IllegalArgumentException)
        }
        assertEquals(entry, groups.getExpense(entry.id))

        groups.deleteExpense(entry.id)

        assertEquals(before, balances())
        assertEquals(350_000L, fund())
    }

    @Test fun ac153_onlyTheBalanceOfWhoLeft_andOnlyToPeopleWhoTakePart() = runTest {
        anLeavesOwing()
        leave("Chi")
        val even = member("Bình").id
        groups.addContribution(NewContribution(groupId, even, -100_000, today, ""))
        leave("Bình")
        join("Em")
        val other = groups.createGroup(NewGroup("Lớp", listOf(NewMember("Tôi", MemberRole.TREASURER, isMe = true))))
        val stranger = groups.observeMembers(other).first().single().id
        val (an, chi) = listOf("An", "Chi").map { member(it).id }
        val (me, em) = listOf("Tôi", "Em").map { member(it).id }
        val before = groups.observeExpenses(groupId).first()

        val refused = mapOf(
            "takes part" to (me to listOf(em)),
            "is even" to (even to listOf(me)),
            "nobody picked" to (an to emptyList()),
            "to somebody who left" to (an to listOf(me, chi)),
            "to themselves" to (an to listOf(an)),
            "to somebody twice" to (an to listOf(me, me)),
            "to a stranger" to (an to listOf(me, stranger)),
            "of a stranger" to (stranger to listOf(me))
        )
        refused.forEach { (case, input) ->
            val result = runCatching { admin.shareOutBalance(groupId, input.first, input.second) }
            assertTrue(case, result.exceptionOrNull() is IllegalArgumentException)
        }
        assertEquals(before, groups.observeExpenses(groupId).first())

        admin.shareOutBalance(groupId, an, listOf(me, em))
        val again = runCatching { admin.shareOutBalance(groupId, an, listOf(me, em)) }
        assertTrue("a second time", again.exceptionOrNull() is IllegalArgumentException)
        assertEquals(before.size + 1, groups.observeExpenses(groupId).first().size)
    }

    @Test fun ac143_deletingAGroup_leavesTheOthers_andMyPersonalEntries() = runTest {
        val time = FakeTimeProvider(today, now = 5_000)
        val ledger =
            OfflineFirstLedgerRepository(db.transactionDao(), db.categoryDao(), db.budgetDao(), db.walletDao(), time)
        val (me, an) = members()
        val chi = member("Chi")
        groups.addContribution(NewContribution(groupId, me.id, 50_000, today, ""))
        groups.addContribution(NewContribution(groupId, me.id, -20_000, today, ""))
        groups.addExpense(
            NewGroupExpense(groupId, "Cầu", 90_000, an.id, listOf(an.id, chi.id), today, "", listOf("Dũng"))
        )
        groups.addExpense(newIncome(groupId, 40_000, listOf(an.id), today))
        leave("Chi")
        admin.shareOutBalance(groupId, chi.id, listOf(an.id))
        val other = groups.createGroup(NewGroup("Lớp", listOf(NewMember("Tôi", MemberRole.TREASURER, isMe = true))))
        val myself = groups.observeMembers(other).first().single()
        groups.addContribution(NewContribution(other, myself.id, 70_000, today, ""))
        groups.addExpense(NewGroupExpense(other, "Hoa", 10_000, null, listOf(myself.id), today, "", listOf("Em")))
        val entries = ledger.observeBetween(today.minusDays(1), today).first()
        val cash = db.walletDao().sumOf(Wallet.DEFAULT_ID)
        assertEquals(4, entries.size)

        admin.deleteGroup(groupId)

        assertEquals(listOf("Lớp" to 65_000L), groups.observeGroups().first().map { it.group.name to it.fund })
        val rows = listOf("members", "contributions", "group_expenses", "expense_shares", "guest_payments")
            .map { count("SELECT COUNT(*) FROM $it") }
        assertEquals(listOf(1, 1, 1, 1, 1), rows)
        val after = ledger.observeBetween(today.minusDays(1), today).first()
        val (linked, ordinary) = after.partition { it.isLinkedToGroup }
        assertEquals(1, linked.size)
        assertEquals(
            entries.toSet(),
            linked.toSet() + ordinary.map { now ->
                now.copy(sourceContributionId = entries.single { it.id == now.id }.sourceContributionId)
            }
        )
        assertEquals(cash, db.walletDao().sumOf(Wallet.DEFAULT_ID))
        assertTrue(ordinary.all { it.isEditable })
        ordinary.forEach { ledger.delete(it.id) }
        assertEquals(linked, ledger.observeBetween(today.minusDays(1), today).first())
    }

    private fun count(sql: String): Int = db.query(sql, null).use {
        it.moveToFirst()
        it.getInt(0)
    }

    @Test fun whoLeftBefore_isNotTouchedByALaterEdit() = runTest {
        leave("Chi")
        val before = db.memberDao().balances(groupId)
        val later = OfflineFirstGroupAdminRepository(db, FakeTimeProvider(today.plusDays(10), now = 50_000))

        later.updateGroup(GroupEdit(groupId, "CLB", members().take(3).map { it.edited() }))

        assertEquals(before, db.memberDao().balances(groupId))
        assertEquals(today, member("Chi").leftOn)
    }
}
