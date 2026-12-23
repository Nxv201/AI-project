package com.nxv.fundmate.feature.groups

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.nxv.fundmate.core.designsystem.FundMateTheme
import com.nxv.fundmate.core.domain.GroupBalanceCalculator
import com.nxv.fundmate.core.model.Contribution
import com.nxv.fundmate.core.model.Group
import com.nxv.fundmate.core.model.GroupHistoryItem
import com.nxv.fundmate.core.model.Member
import com.nxv.fundmate.core.model.MemberRole
import java.time.LocalDate
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w360dp-h1200dp")
class GroupRedesignTest {
    @get:Rule val composeRule = createComposeRule()

    @Test fun memberBalancesAreSignedAndHistoryHasKind() {
        val members = listOf("Tôi", "An").mapIndexed { i, name ->
            Member("m$i", "g", name, if (i == 0) MemberRole.TREASURER else MemberRole.MEMBER, i == 0, i)
        }
        val day = LocalDate.of(2026, 12, 17)
        val contributions = listOf(Contribution("c1", "g", "m1", 200_000, day, "", 1))
        composeRule.setContent {
            FundMateTheme(dynamicColor = false) {
                GroupDetailScreen(
                    uiState = GroupDetailUiState.Success(
                        group = Group("g", "CLB", 0),
                        members = members,
                        balance = GroupBalanceCalculator.calculate(members, contributions, emptyList()),
                        history = GroupHistoryItem.merge(contributions, emptyList()),
                        today = day
                    ),
                    onBack = {},
                    onContribute = {},
                    onAddExpense = {},
                    onDelete = {}
                )
            }
        }
        // Once in the member balances and once in the history.
        composeRule.onAllNodesWithText("+200.000đ", substring = true).assertCountEquals(2)
        composeRule.onNodeWithText("2 thành viên").assertIsDisplayed()
        composeRule.onNodeWithText("Đóng quỹ").assertIsDisplayed()
    }
}
