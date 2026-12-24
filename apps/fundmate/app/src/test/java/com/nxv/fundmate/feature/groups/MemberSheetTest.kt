package com.nxv.fundmate.feature.groups

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.nxv.fundmate.core.designsystem.FundMateTheme
import com.nxv.fundmate.core.domain.GroupBalanceCalculator
import com.nxv.fundmate.core.domain.SplitCalculator
import com.nxv.fundmate.core.model.Contribution
import com.nxv.fundmate.core.model.ExpenseShare
import com.nxv.fundmate.core.model.Group
import com.nxv.fundmate.core.model.GroupExpense
import com.nxv.fundmate.core.model.GroupExpenseKind
import com.nxv.fundmate.core.model.GroupHistoryItem
import com.nxv.fundmate.core.model.Member
import com.nxv.fundmate.core.model.MemberRole
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w360dp-h1200dp")
class MemberSheetTest {
    @get:Rule val composeRule = createComposeRule()

    private val day = LocalDate.of(2026, 12, 17)
    private val done = mutableListOf<String>()

    /** The sheet of a member who paid in [contributed], got 50.000 back, paid 90.000 for the group and used 280.000. */
    private fun show(
        contributed: Long,
        leftOn: LocalDate? = null,
        isMe: Boolean = false,
        others: Int = 0,
        income: Long = 0
    ) {
        val member = Member("m1", "g", if (isMe) "Tôi" else "An", MemberRole.MEMBER, isMe, 0, leftOn)
        val contributions = listOf(contributed, -50_000L).map { Contribution("c$it", "g", "m1", it, day, "", 1) }
        val shares = SplitCalculator.split(280_000, listOf("m1"))
        val expenses = listOf(
            GroupExpense("e1", "g", "Sân", 280_000, null, day, "", 2, shares),
            GroupExpense("e2", "g", "Cầu", 90_000, "m1", day, "", 3, SplitCalculator.split(90_000, listOf("m2"))),
            GroupExpense(
                "e3", "g", "Thu khác", -income, null, day, "", 4, listOf(ExpenseShare("m1", -income)),
                kind = GroupExpenseKind.INCOME
            )
        )
        val state = GroupDetailUiState.Success(
            group = Group("g", "CLB", 0),
            members = listOf(member) + List(others) { i ->
                Member("o$i", "g", "Người ${i + 1}", MemberRole.MEMBER, isMe = false, position = i + 1)
            },
            balance = GroupBalanceCalculator.calculate(listOf(member), contributions, expenses),
            history = GroupHistoryItem.merge(contributions, expenses),
            today = day
        )
        val actions = GroupDetailActions(
            onContributeFor = { who, owed -> done += "contribute ${who.id} $owed" },
            onPayOut = { done += "pay out ${it.id}" },
            onRename = { done += "rename ${it.id}" },
            onLeave = { done += "leave ${it.id}" },
            onBringBack = { done += "bring back ${it.id}" }
        )
        composeRule.setContent {
            FundMateTheme(dynamicColor = false) {
                MemberSheet(
                    member,
                    state,
                    actions,
                    onShareOut = { done += "share out to $it" },
                    onDismiss = { done += "close" }
                )
            }
        }
    }

    private fun assertLine(label: String, amount: String) =
        composeRule.onNodeWithText(label).assertIsDisplayed().assertTextEquals(label, amount)

    private fun assertNothingCalled(vararg texts: String) =
        texts.forEach { composeRule.onNodeWithText(it, substring = true).assertDoesNotExist() }

    @Test fun ac124_showsWhereTheBalanceComesFrom_withoutTheLinesThatAreZero() {
        show(contributed = 400_000)

        composeRule.onNodeWithText("+160.000đ").assertIsDisplayed()
        assertLine("Đã đóng", "400.000đ")
        assertLine("Đã ứng", "90.000đ")
        assertLine("Phần chia", "−280.000đ")
        assertLine("Đã nhận lại", "−50.000đ")
        assertNothingCalled("Được chia từ thu khác", "Khi có người nghỉ", "Đã nghỉ từ")
    }

    @Test fun ac152_income_hasALineOfItsOwn() {
        show(contributed = 400_000, income = 125_000)

        composeRule.onNodeWithText("+285.000đ").assertIsDisplayed()
        assertLine("Được chia từ thu khác", "125.000đ")
        assertLine("Phần chia", "−280.000đ")
    }

    @Test fun ac126_ac128_whoTakesPart_canPayWhatTheyOwe_beRenamed_orLeave() {
        show(contributed = 190_000)
        assertNothingCalled("Thu nợ", "Trả lại tiền", "Cho tham gia lại")

        listOf("Đóng quỹ", "Đổi tên", "Cho nghỉ").forEach { composeRule.onNodeWithText(it).performClick() }

        assertEquals(listOf("close", "contribute m1 50000", "close", "rename m1", "close", "leave m1"), done)
    }

    @Test fun ac126_ac127_whoLeft_canPayWhatTheyOwe_orComeBack() {
        show(contributed = 190_000, leftOn = LocalDate.of(2026, 10, 12))
        composeRule.onNodeWithText("Đã nghỉ từ 12/10/2026").assertIsDisplayed()
        assertNothingCalled("Đóng quỹ", "Trả lại tiền", "Đổi tên", "Cho nghỉ")

        listOf("Thu nợ 50.000đ", "Cho tham gia lại").forEach { composeRule.onNodeWithText(it).performClick() }

        assertEquals(listOf("close", "contribute m1 50000", "close", "bring back m1"), done)
    }

    @Test fun ac127_whoLeftWithMoneyInTheFund_canOnlyGetItBack() {
        show(contributed = 400_000, leftOn = day)
        assertNothingCalled("Đóng quỹ", "Thu nợ")

        composeRule.onNodeWithText("Trả lại tiền").performClick()

        assertEquals(listOf("close", "pay out m1"), done)
    }

    @Test fun ac128_iCannotLeave_andPayInWithoutAnAmountWhenIOweNothing() {
        show(contributed = 400_000, isMe = true)
        assertNothingCalled("Cho nghỉ")

        composeRule.onNodeWithText("Đóng quỹ").performClick()

        assertEquals(listOf("close", "contribute m1 0"), done)
    }

    @Test fun ac148_whoLeftWithMoney_canLeaveItToThePeoplePicked() {
        show(contributed = 400_000, leftOn = day, others = 3)
        assertNothingCalled("Nhóm gánh phần nợ")

        composeRule.onNodeWithText("Để lại cho nhóm").performClick()

        // In the same sheet, instead of what was there.
        assertNothingCalled("Phần chia", "Trả lại tiền", "Cho tham gia lại")
        composeRule.onNodeWithText("160.000đ của An sẽ chia đều cho 3 người. Tiền trong quỹ không đổi.")
            .assertIsDisplayed()
        composeRule.onNodeWithText("Người 2").assertIsSelected().performClick()
        composeRule.onNodeWithText("160.000đ của An sẽ chia đều cho 2 người. Tiền trong quỹ không đổi.")
            .assertIsDisplayed()
        assertTrue(done.isEmpty())

        composeRule.onNodeWithText("Để lại cho nhóm").performClick()

        assertEquals(listOf("close", "share out to [o0, o2]"), done)
    }

    @Test fun ac149_aDebt_isCoveredOnce_andOnlyBySomebody() {
        show(contributed = 190_000, leftOn = day, others = 3)
        assertNothingCalled("Để lại cho nhóm")
        composeRule.onNodeWithText("Nhóm gánh phần nợ").performClick()
        composeRule.onNodeWithText("50.000đ An còn nợ sẽ chia đều cho 3 người gánh. Tiền trong quỹ không đổi.")
            .assertIsDisplayed()

        composeRule.onNodeWithText("Bỏ chọn hết").performClick()
        composeRule.onNodeWithText("Nhóm gánh phần nợ").assertIsNotEnabled()
        composeRule.onNodeWithText("Chọn hết").performClick()
        repeat(2) { composeRule.onNodeWithText("Nhóm gánh phần nợ").performClick() }

        assertEquals(listOf("close", "share out to [o0, o1, o2]"), done)
    }

    @Test
    @Config(qualifiers = "w320dp-h480dp")
    fun ac149_in35People_theButtonIsInViewWithoutScrolling() {
        show(contributed = 190_000, leftOn = day, others = 35)
        composeRule.onNodeWithText("Nhóm gánh phần nợ").performClick()

        composeRule.onNodeWithText("Người 35").assertIsNotDisplayed()
        composeRule.onNodeWithText("Nhóm gánh phần nợ").assertIsDisplayed().assertIsEnabled().performClick()

        assertEquals("share out to " + List(35) { "o$it" }, done.last())
    }

    @Test fun ac153_onlyWhoLeft_andIsNotEven_canHandTheirBalanceOn() {
        show(contributed = 240_000, leftOn = day, others = 3)

        assertNothingCalled("Để lại cho nhóm", "Nhóm gánh phần nợ")
        composeRule.onNodeWithText("Cho tham gia lại").assertIsDisplayed()
    }

    @Test fun ac153_whoTakesPart_cannotHandTheirBalanceOn() {
        show(contributed = 400_000, others = 3)

        assertNothingCalled("Để lại cho nhóm", "Nhóm gánh phần nợ")
    }
}
