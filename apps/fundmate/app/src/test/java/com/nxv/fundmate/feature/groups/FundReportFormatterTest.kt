package com.nxv.fundmate.feature.groups

import android.content.res.Resources
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.nxv.fundmate.core.domain.GroupBalanceCalculator
import com.nxv.fundmate.core.domain.SplitCalculator
import com.nxv.fundmate.core.model.Contribution
import com.nxv.fundmate.core.model.Group
import com.nxv.fundmate.core.model.GroupExpense
import com.nxv.fundmate.core.model.GroupHistoryItem
import com.nxv.fundmate.core.model.GuestPayment
import com.nxv.fundmate.core.model.Member
import com.nxv.fundmate.core.model.MemberRole
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FundReportFormatterTest {
    private val resources: Resources = ApplicationProvider.getApplicationContext<android.content.Context>().resources
    private val day = LocalDate.of(2026, 12, 17)
    private val members = listOf("Tôi", "An", "Bình", "Chi").mapIndexed { i, name ->
        Member("m$i", "g", name, if (i == 0) MemberRole.TREASURER else MemberRole.MEMBER, i == 0, i)
    }

    private fun state(contributions: List<Contribution>, expenses: List<GroupExpense>) = GroupDetailUiState.Success(
        group = Group("g", "CLB cầu lông", 0),
        members = members,
        balance = GroupBalanceCalculator.calculate(members, contributions, expenses),
        history = GroupHistoryItem.merge(contributions, expenses)
    )

    private fun expense(
        id: String,
        amount: Long,
        participants: List<String>,
        createdAt: Long,
        guests: List<GuestPayment> = emptyList()
    ) = GroupExpense(
        id, "g", "Thuê sân", amount, null, day, "", createdAt,
        SplitCalculator.split(amount, participants), guests
    )

    private val contributions = members.map { Contribution("c-${it.id}", "g", it.id, 200_000, day.minusDays(1), "", 1) }

    @Test fun ac1_specExample() {
        val report = FundReportFormatter.format(
            resources,
            state(contributions, listOf(expense("e", 300_000, listOf("m0", "m1", "m2"), 2))),
            day
        )
        val lines = report.lines()

        assertEquals("Quỹ CLB cầu lông (17/12/2026)", lines.first())
        assertTrue(report, "Quỹ còn: 500.000đ" in lines)
        assertTrue(report, "- Tôi (thủ quỹ): 100.000đ (đang dư)" in lines)
        assertTrue(report, "- Chi: 200.000đ (đang dư)" in lines)
        assertTrue(report, "- 17/12 Thuê sân: \u2212300.000đ (Trả từ quỹ · 3 người)" in lines)
        assertTrue(report, "- 16/12 An đóng quỹ: +200.000đ" in lines)
        assertEquals("Gửi từ FundMate", lines.last())
        assertFalse("no (tôi) suffix for other readers", report.contains("(tôi)"))
    }

    @Test fun ac2_owingMemberIsMarked_zeroHasNoNote() {
        val only = listOf(contributions[0])
        val expenses = listOf(expense("e", 200_000, listOf("m0", "m1"), 2))
        val lines = FundReportFormatter.format(resources, state(only, expenses), day).lines()

        assertTrue(lines.toString(), "- An: \u2212100.000đ (đang nợ)" in lines)
        assertTrue(lines.toString(), "- Bình: 0đ" in lines)
    }

    @Test fun ac3_onlyTenNewestItems() {
        val expenses = (1..12).map { expense("e$it", 1_000, listOf("m0"), createdAt = 10L + it) }
        val report = FundReportFormatter.format(resources, state(emptyList(), expenses), day)

        assertTrue(report, report.contains("10 khoản gần nhất:"))
        assertEquals(10, report.lines().count { it.startsWith("- 17/12 Thuê sân") })
    }

    @Test fun ac4_guestsAreShown() {
        val guests = listOf(GuestPayment("Dũng", 100_000), GuestPayment("Em", 100_000))
        val expenses = listOf(
            expense("e", 300_000, listOf("m1"), 2, guests).copy(shares = SplitCalculator.split(100_000, listOf("m1")))
        )
        val report = FundReportFormatter.format(resources, state(contributions, expenses), day)

        assertTrue(report, report.contains("+2 khách, khách trả 200.000đ vào quỹ"))
    }

    @Test fun emptyHistory_saysSo() {
        val report = FundReportFormatter.format(resources, state(emptyList(), emptyList()), day)

        assertTrue(report, report.contains("Chưa có khoản đóng quỹ hay chi tiêu nào."))
    }
}
