package com.nxv.fundmate.feature.groups

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.nxv.fundmate.core.designsystem.FundMateTheme
import com.nxv.fundmate.core.domain.GroupBalanceCalculator
import com.nxv.fundmate.core.domain.SplitCalculator
import com.nxv.fundmate.core.model.Contribution
import com.nxv.fundmate.core.model.Group
import com.nxv.fundmate.core.model.GroupExpense
import com.nxv.fundmate.core.model.GroupHistoryItem
import com.nxv.fundmate.core.model.Member
import com.nxv.fundmate.core.model.MemberRole
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
class GroupDetailScreenTest {
    @get:Rule val composeRule = createComposeRule()

    private val day = LocalDate.of(2026, 12, 17)

    /** The example of docs/SPEC.md. */
    private fun show(onShare: (GroupDetailUiState.Success) -> Unit = {}, onEdit: (GroupHistoryItem) -> Unit = {}) {
        val members = listOf("Tôi", "An", "Bình", "Chi").mapIndexed { i, name ->
            Member("m$i", "g", name, if (i == 0) MemberRole.TREASURER else MemberRole.MEMBER, i == 0, i)
        }
        val contributions = members.map { Contribution("c-${it.id}", "g", it.id, 200_000, day, "", 1) }
        val expenses = listOf(
            GroupExpense(
                "e", "g", "Thuê sân", 300_000, null, day, "", 2,
                SplitCalculator.split(300_000, listOf("m0", "m1", "m2"))
            )
        )
        composeRule.setContent {
            FundMateTheme(dynamicColor = false) {
                GroupDetailScreen(
                    uiState = GroupDetailUiState.Success(
                        group = Group("g", "CLB cầu lông", 0),
                        members = members,
                        balance = GroupBalanceCalculator.calculate(members, contributions, expenses),
                        history = GroupHistoryItem.merge(contributions, expenses),
                        today = day
                    ),
                    onBack = {},
                    onContribute = {},
                    onAddExpense = {},
                    onDelete = {},
                    onShare = onShare,
                    actions = GroupDetailActions(onEdit = onEdit)
                )
            }
        }
    }

    @Test fun ac3_showsFundAndMemberBalances() {
        var shared: String? = null
        show(onShare = { shared = it.group.name })

        composeRule.onNodeWithTag(GroupTestTags.FUND).assertTextEquals("500.000đ")
        composeRule.onNodeWithText("Tôi").assertIsDisplayed()

        // Fund report: AC5
        composeRule.onNodeWithContentDescription("Chia sẻ báo cáo quỹ").performClick()
        assertEquals("CLB cầu lông", shared)
    }

    @Config(qualifiers = "w360dp-h1200dp")
    @Test
    fun tappingAnEntry_editsIt() {
        val edited = mutableListOf<String>()
        show(onEdit = { edited += it.id })

        composeRule.onNodeWithText("Thuê sân").performClick()
        composeRule.onNodeWithText("An đóng quỹ").performClick()

        assertEquals(listOf("e", "c-m1"), edited)
    }

    @Test fun ac124_tappingAMember_saysWhereTheirBalanceComesFrom() {
        show()

        composeRule.onNodeWithText("An").performClick()

        composeRule.onNodeWithText("Phần chia").assertIsDisplayed().assertTextEquals("Phần chia", "−100.000đ")
    }

    /** Chi left with 200.000 in the fund. Dũng left even: he paid 60.000 for something only he took part in. */
    @Config(qualifiers = "w360dp-h1400dp")
    @Test
    fun ac120_whoLeft_isShownWhileNotEven_andKeepsTheirNameInTheHistory() {
        val left = LocalDate.of(2026, 12, 10)
        val members = listOf("Tôi", "Chi", "Dũng").mapIndexed { i, name ->
            val role = if (i == 0) MemberRole.TREASURER else MemberRole.MEMBER
            Member("m$i", "g", name, role, i == 0, i, leftOn = left.takeIf { i > 0 })
        }
        val contributions = listOf(Contribution("c", "g", "m1", 200_000, day, "", 1))
        val share = SplitCalculator.split(60_000, listOf("m2"))
        val expenses = listOf(GroupExpense("e", "g", "Nước", 60_000, "m2", day, "", 2, share))
        val opened = mutableListOf<Boolean>()
        composeRule.setContent {
            FundMateTheme(dynamicColor = false) {
                GroupDetailScreen(
                    uiState = GroupDetailUiState.Success(
                        group = Group("g", "CLB", 0),
                        members = members,
                        balance = GroupBalanceCalculator.calculate(members, contributions, expenses),
                        history = GroupHistoryItem.merge(contributions, expenses),
                        today = day
                    ),
                    onBack = {},
                    onContribute = {},
                    onAddExpense = {},
                    onDelete = {},
                    actions = GroupDetailActions(onEditGroup = { _, addRow -> opened += addRow })
                )
            }
        }

        composeRule.onNodeWithText("1 thành viên").assertIsDisplayed()
        composeRule.onNodeWithText("Chi").assertIsDisplayed()
        composeRule.onNodeWithText("Đã nghỉ").assertIsDisplayed()
        composeRule.onNodeWithText("Dũng").assertDoesNotExist()
        composeRule.onNode(hasText("Dũng trả", substring = true)).assertIsDisplayed()

        composeRule.onNodeWithText("Đã nghỉ (1)").performClick()
        composeRule.onNodeWithText("Dũng").assertIsDisplayed()

        composeRule.onNodeWithText("Thêm thành viên").performClick()
        composeRule.onNodeWithContentDescription("Sửa nhóm").performClick()
        assertEquals(listOf(true, false), opened)
    }

    @Test fun emptyGroupList_showsHint() {
        composeRule.setContent {
            FundMateTheme(dynamicColor = false) {
                GroupListScreen(GroupListUiState.Success(emptyList()), onGroupClick = {}, onCreateClick = {})
            }
        }
        composeRule.onNodeWithTag(GroupTestTags.EMPTY).assertIsDisplayed()
    }
}
