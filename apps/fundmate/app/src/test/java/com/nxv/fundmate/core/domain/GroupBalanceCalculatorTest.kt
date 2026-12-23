package com.nxv.fundmate.core.domain

import com.nxv.fundmate.core.model.Contribution
import com.nxv.fundmate.core.model.ExpenseShare
import com.nxv.fundmate.core.model.GroupExpense
import com.nxv.fundmate.core.model.GroupExpenseKind
import com.nxv.fundmate.core.model.GroupHistoryItem
import com.nxv.fundmate.core.model.GuestPayment
import com.nxv.fundmate.core.model.Member
import com.nxv.fundmate.core.model.MemberRole
import com.nxv.fundmate.core.model.MemberStatement
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class GroupBalanceCalculatorTest {
    private val day = LocalDate.of(2026, 12, 17)
    private val members = listOf("me", "an", "binh", "chi").mapIndexed { i, id ->
        Member(id, "g", id, if (i == 0) MemberRole.TREASURER else MemberRole.MEMBER, isMe = i == 0, position = i)
    }

    private fun contribution(memberId: String, amount: Long) =
        Contribution("c-$memberId", "g", memberId, amount, day, "", 0)

    private fun expense(
        amount: Long,
        paidBy: String?,
        participants: List<String>,
        guests: List<String> = emptyList()
    ): GroupExpense {
        val parts = SplitCalculator.amounts(amount, participants.size + guests.size)
        return GroupExpense(
            id = "e",
            groupId = "g",
            title = "Sân",
            amount = amount,
            paidByMemberId = paidBy,
            date = day,
            note = "",
            createdAt = 0,
            shares = participants.mapIndexed { i, id -> ExpenseShare(id, parts[i]) },
            guests = guests.mapIndexed { i, name -> GuestPayment(name, parts[participants.size + i]) }
        )
    }

    @Test fun noRecordsIsZero() {
        val balance = GroupBalanceCalculator.calculate(members, emptyList(), emptyList())
        assertEquals(0L, balance.fund)
        assertEquals(members.associate { it.id to 0L }, balance.perMember)
    }

    @Test fun ac3_specExample() {
        val balance = GroupBalanceCalculator.calculate(
            members,
            members.map { contribution(it.id, 200_000) },
            listOf(expense(300_000, paidBy = null, participants = listOf("me", "an", "binh")))
        )
        assertEquals(500_000L, balance.fund)
        assertEquals(
            mapOf("me" to 100_000L, "an" to 100_000L, "binh" to 100_000L, "chi" to 200_000L),
            balance.perMember
        )
        assertEquals(balance.fund, balance.perMember.values.sum())
    }

    @Test fun ac5_memberPaysOutOfPocket() {
        val balance = GroupBalanceCalculator.calculate(
            members,
            emptyList(),
            listOf(expense(90_000, paidBy = "an", participants = listOf("an", "binh", "chi")))
        )
        assertEquals(0L, balance.fund)
        assertEquals(mapOf("me" to 0L, "an" to 60_000L, "binh" to -30_000L, "chi" to -30_000L), balance.perMember)
        assertEquals(balance.fund, balance.perMember.values.sum())
    }

    @Test fun guests_ac1_payIntoFund_andHaveNoBalance() {
        val balance = GroupBalanceCalculator.calculate(
            members,
            members.map { contribution(it.id, 200_000) },
            listOf(expense(400_000, paidBy = null, participants = listOf("me", "an", "binh"), guests = listOf("Dũng")))
        )
        assertEquals(500_000L, balance.fund)
        assertEquals(
            mapOf("me" to 100_000L, "an" to 100_000L, "binh" to 100_000L, "chi" to 200_000L),
            balance.perMember
        )
        assertEquals(balance.fund, balance.perMember.values.sum())
    }

    @Test fun guests_ac2_twoGuests() {
        val balance = GroupBalanceCalculator.calculate(
            members,
            emptyList(),
            listOf(expense(300_000, paidBy = null, participants = listOf("an"), guests = listOf("Dũng", "Em")))
        )
        assertEquals(-100_000L, balance.fund)
        assertEquals(-100_000L, balance.perMember["an"])
        assertEquals(balance.fund, balance.perMember.values.sum())
    }

    @Test fun guests_withMemberPaying_invariantHolds() {
        val balance = GroupBalanceCalculator.calculate(
            members,
            emptyList(),
            listOf(expense(90_000, paidBy = "an", participants = listOf("an", "binh"), guests = listOf("Dũng")))
        )
        assertEquals(30_000L, balance.fund)
        assertEquals(60_000L, balance.perMember["an"])
        assertEquals(balance.fund, balance.perMember.values.sum())
    }

    @Test fun ac124_statement_saysWhereABalanceComesFrom() {
        val contributions = listOf(400_000L, -50_000L).map { contribution("an", it) } + contribution("chi", 70_000)
        val expenses = listOf(
            expense(90_000, paidBy = "an", participants = listOf("an", "binh", "chi")),
            expense(750_000, paidBy = null, participants = listOf("me", "an", "binh")),
            // Money that was nobody's, then Chi's balance of 40.000 handed to the others.
            expense(120_000, paidBy = null, participants = listOf("an", "binh"))
                .let { it.copy(kind = GroupExpenseKind.INCOME, amount = -it.amount, shares = it.shares.negated()) },
            expense(40_000, paidBy = "chi", participants = listOf("me", "an"))
                .let { it.copy(kind = GroupExpenseKind.SHARE_OUT, amount = -it.amount, shares = it.shares.negated()) }
        )
        val history = GroupHistoryItem.merge(contributions, expenses)

        val statements = members.associate { it.id to GroupBalanceCalculator.statement(it.id, history) }

        assertEquals(MemberStatement(400_000, 50_000, 90_000, 280_000, 60_000, 20_000), statements["an"])
        assertEquals(MemberStatement(contributed = 70_000, shares = 30_000, settled = -40_000), statements["chi"])
        assertEquals(
            GroupBalanceCalculator.calculate(members, contributions, expenses).perMember,
            statements.mapValues { it.value.balance }
        )
    }

    @Test fun ac152_income_isALineOfItsOwn_notPartOfWhatTheyCarry() {
        val contributions = members.map { contribution(it.id, 200_000) }
        val court = expense(300_000, paidBy = null, participants = listOf("me", "an", "binh"))
        val donation = expense(500_000, paidBy = null, participants = members.map { it.id })
            .let { it.copy(kind = GroupExpenseKind.INCOME, amount = -it.amount, shares = it.shares.negated()) }
        val history = GroupHistoryItem.merge(contributions, listOf(court, donation))

        val ofAn = GroupBalanceCalculator.statement("an", history)

        assertEquals(MemberStatement(contributed = 200_000, shares = 100_000, income = 125_000), ofAn)
        assertEquals(225_000L, ofAn.balance)
    }

    private fun List<ExpenseShare>.negated() = map { it.copy(amount = -it.amount) }
}
