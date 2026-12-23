package com.nxv.fundmate.feature.groups

import android.content.res.Resources
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.nxv.fundmate.core.domain.GroupBalanceCalculator
import com.nxv.fundmate.core.domain.SplitCalculator
import com.nxv.fundmate.core.model.Contribution
import com.nxv.fundmate.core.model.Group
import com.nxv.fundmate.core.model.GroupExpense
import com.nxv.fundmate.core.model.GroupExpenseKind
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

    private fun state(
        contributions: List<Contribution>,
        expenses: List<GroupExpense>,
        members: List<Member> = this.members
    ) = GroupDetailUiState.Success(
        group = Group("g", "CLB cầu lông", 0),
        members = members,
        balance = GroupBalanceCalculator.calculate(members, contributions, expenses),
        history = GroupHistoryItem.merge(contributions, expenses),
        today = day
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
        assertTrue(report, "- 16/12 4 người đóng quỹ: +200.000đ/người" in lines)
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

        assertTrue(report, report.contains("Các khoản gần đây:"))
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

    @Test fun ac101_peoplePayingTheSameShareALine_andEveryPayerIsNamed() {
        val people = (0..11).map { Member("p$it", "g", "Người $it", MemberRole.MEMBER, it == 0, it) }
        val paid = people.map { Contribution("c-${it.id}", "g", it.id, 200_000, LocalDate.of(2026, 12, 3), "", 1) }
        val expenses = (1..5).map { expense("e$it", 1_000, listOf("p0"), createdAt = 10L + it) }
        val state = state(paid, expenses, people)

        val report = FundReportFormatter.format(resources, state, day)
        val lines = report.lines()

        assertEquals(report, 1, lines.count { "đóng quỹ" in it })
        assertTrue(report, "- 03/12 12 người đóng quỹ: +200.000đ/người" in lines)
        assertEquals(report, 5, lines.count { it.startsWith("- 17/12 Thuê sân") })
        assertTrue(report, "Đã đóng trong tháng 12: " + people.joinToString { it.name } in lines)

        val nextMonth = FundReportFormatter.format(resources, state, LocalDate.of(2027, 1, 5))
        assertFalse(nextMonth, nextMonth.contains("Đã đóng trong tháng"))
    }

    @Test fun ac101_onlyTheSameDayAmountAndNoteShareALine_andOnePersonIsNeverCountedTwice() {
        val an = Contribution("c1", "g", "m1", 200_000, day, "", 1)
        val paid = listOf(
            an,
            an.copy(id = "c2", memberId = "m2"),
            an.copy(id = "c3", createdAt = 2),
            an.copy(id = "c4", memberId = "m3", note = "Tháng 11", createdAt = 3),
            an.copy(id = "c5", memberId = "m3", amount = 50_000, createdAt = 4)
        )
        val report = FundReportFormatter.format(resources, state(paid, emptyList()), day)

        assertEquals(
            report,
            listOf(
                "- 17/12 Chi đóng quỹ: +50.000đ",
                "- 17/12 Chi đóng quỹ: +200.000đ",
                "- 17/12 2 người đóng quỹ: +200.000đ/người",
                "- 17/12 An đóng quỹ: +200.000đ"
            ),
            report.lines().filter { "đóng quỹ" in it }
        )
        assertTrue(report, "Đã đóng trong tháng 12: An, Bình, Chi" in report.lines())
    }

    @Test fun ac120_whoLeft_isListedWhileNotEven_andStillNamedInOldEntries() {
        // Chi has 200.000 in the fund, An is even.
        val people = members.map { if (it.name in setOf("An", "Chi")) it.copy(leftOn = day) else it }
        val expenses = listOf(expense("e", 200_000, listOf("m1"), 2).copy(paidByMemberId = "m1"))
        val paid = listOf(contributions[0], contributions[3])
        val report = FundReportFormatter.format(resources, state(paid, expenses, people), day)
        val lines = report.lines()

        assertTrue(report, "- Chi (đã nghỉ): 200.000đ (đang dư)" in lines)
        assertTrue(report, "- Bình: 0đ" in lines)
        assertFalse(report, lines.any { it.startsWith("- An") })
        assertTrue(report, "- 17/12 Thuê sân: \u2212200.000đ (An trả · 1 người)" in lines)
        assertTrue(report, "Đã đóng trong tháng 12: Tôi, Chi" in lines)
    }

    @Test fun ac141_moneyGivenBack_hasALineForEachPerson_andIsNotPayingIn() {
        val back = listOf("m1", "m2").map { Contribution("c-$it", "g", it, -100_000, day, "", 1) }
        val report = FundReportFormatter.format(resources, state(back, emptyList()), day)

        assertEquals(
            report,
            listOf("- 17/12 Trả lại An: \u2212100.000đ", "- 17/12 Trả lại Bình: \u2212100.000đ"),
            report.lines().filter { it.startsWith("- 17/12") }
        )
        assertFalse(report, "đóng quỹ" in report || "Đã đóng" in report)
    }

    @Test fun ac145_ac151_income_andWhatPeopleWhoLeftHandedOn_haveTheirOwnLines() {
        fun signed(entry: GroupExpense, kind: GroupExpenseKind) =
            entry.copy(kind = kind, amount = -entry.amount, shares = entry.shares.map { it.copy(amount = -it.amount) })
        val income = signed(expense("i1", 500_000, listOf("m0", "m1"), 5), GroupExpenseKind.INCOME)
        val entries = listOf(
            income.copy(note = "Tài trợ"),
            income.copy(id = "i2", createdAt = 4),
            signed(expense("left", 80_000, listOf("m0", "m1"), 3), GroupExpenseKind.SHARE_OUT)
                .copy(paidByMemberId = "m3"),
            expense("debt", 50_000, listOf("m0", "m1"), 2)
                .copy(kind = GroupExpenseKind.SHARE_OUT, paidByMemberId = "m2")
        )
        val report = FundReportFormatter.format(resources, state(emptyList(), entries), day)

        assertEquals(
            report,
            listOf(
                "- 17/12 Thu khác: +500.000đ (Tài trợ)",
                "- 17/12 Thu khác: +500.000đ",
                "- 17/12 Chi để lại phần dư cho nhóm: 80.000đ",
                "- 17/12 Nhóm gánh phần nợ của Bình: 50.000đ"
            ),
            report.lines().filter { it.startsWith("- 17/12") }
        )
        assertTrue(report, "Quỹ còn: 1.000.000đ" in report.lines())
        assertFalse("nobody paid in", "Đã đóng" in report)
    }

    @Test fun emptyHistory_saysSo() {
        val report = FundReportFormatter.format(resources, state(emptyList(), emptyList()), day)

        assertTrue(report, report.contains("Chưa có khoản đóng quỹ hay chi tiêu nào."))
    }
}
