package com.nxv.fundmate.feature.groups

import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher.Companion.keyIsDefined
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToIndex
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.nxv.fundmate.core.designsystem.FundMateTheme
import com.nxv.fundmate.core.designsystem.groupedRowShape
import com.nxv.fundmate.core.model.Contribution
import com.nxv.fundmate.core.model.GroupExpense
import com.nxv.fundmate.core.model.GroupHistoryItem
import com.nxv.fundmate.core.model.Member
import com.nxv.fundmate.core.model.MemberRole
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GroupHistoryTest {
    @get:Rule val composeRule = createComposeRule()

    @Test fun ac131_onlyTheRowsOnScreenAreBuilt_andTheyLookLikeOneCard() {
        val day = LocalDate.of(2026, 12, 17)
        val history = (1..300).map {
            GroupHistoryItem.ExpenseItem(GroupExpense("e$it", "g", "Khoản $it", 1_000, null, day, "", 0, emptyList()))
        }
        composeRule.setContent {
            FundMateTheme(dynamicColor = false) {
                LazyColumn { groupHistory(history, emptyMap(), onEdit = {}, onDeleteClick = {}) }
            }
        }

        /** One for each row that was built, top to bottom. */
        fun shapes() = composeRule.onAllNodes(keyIsDefined(SemanticsProperties.IsContainer))
            .fetchSemanticsNodes().map { it.config[SemanticsProperties.Shape] }

        assertTrue(shapes().size < 30)
        assertEquals(groupedRowShape(0, 300), shapes().first())
        assertEquals(listOf(groupedRowShape(1, 300)), shapes().drop(1).distinct())

        composeRule.onNode(hasScrollToIndexAction()).performScrollToIndex(299)

        composeRule.onNodeWithText("Khoản 300").assertIsDisplayed()
        assertTrue(shapes().size < 30)
        assertEquals(groupedRowShape(299, 300), shapes().last())
    }

    @Test fun ac141_moneyGivenBack_isNamedAndTakenOffTheFund() {
        val an = Member("m1", "g", "An", MemberRole.MEMBER, isMe = false, position = 1)
        val payout = Contribution("c", "g", "m1", -100_000, LocalDate.of(2026, 12, 17), "", 0)
        val history = listOf(GroupHistoryItem.ContributionItem(payout))
        composeRule.setContent {
            FundMateTheme(dynamicColor = false) {
                LazyColumn { groupHistory(history, mapOf("m1" to an), onEdit = {}, onDeleteClick = {}) }
            }
        }

        composeRule.onNodeWithText("Trả lại An").assertIsDisplayed()
        composeRule.onNodeWithText("−100.000đ").assertIsDisplayed()
        composeRule.onNodeWithText("Chi · 17/12").assertIsDisplayed()
    }
}
