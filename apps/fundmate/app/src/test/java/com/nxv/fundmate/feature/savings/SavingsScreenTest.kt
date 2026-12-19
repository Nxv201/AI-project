package com.nxv.fundmate.feature.savings

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.nxv.fundmate.core.designsystem.FundMateTheme
import com.nxv.fundmate.core.model.SavingsGoal
import com.nxv.fundmate.core.model.SavingsMove
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w360dp-h1200dp")
class SavingsScreenTest {
    @get:Rule val composeRule = createComposeRule()

    private fun goal(id: String, name: String, target: Long, saved: Long) =
        SavingsGoal(id, name, target, 0, listOf(SavingsMove("m-$id", id, saved, 0, 0)))

    @Test fun reachedGoalShowsBadgeAndOpenGoalShowsWhatIsLeft() {
        var selected: String? = null
        var created = 0
        composeRule.setContent {
            FundMateTheme(dynamicColor = false) {
                GoalList(
                    goals = listOf(
                        goal("a", "Mua laptop", 20_000_000, 13_000_000),
                        goal("b", "Đà Lạt", 5_000_000, 5_000_000)
                    ),
                    onSelect = { selected = it.id },
                    onCreate = { created++ }
                )
            }
        }
        composeRule.onNodeWithText("Hoàn thành").assertIsDisplayed()
        composeRule.onNodeWithText("Còn 7.000.000đ").assertIsDisplayed()
        composeRule.onNodeWithTag(SavingsTestTags.goal("a")).performClick()
        assertEquals("a", selected)
        composeRule.onNodeWithText("+ Thêm mục tiêu mới").performClick()
        assertEquals(1, created)
    }

    @Test fun emptyListStillOffersToAddAGoal() {
        composeRule.setContent {
            FundMateTheme(dynamicColor = false) { GoalList(emptyList(), onSelect = {}, onCreate = {}) }
        }
        composeRule.onNodeWithText("Chưa có mục tiêu nào").assertIsDisplayed()
        composeRule.onNodeWithText("+ Thêm mục tiêu mới").assertIsDisplayed()
    }
}
