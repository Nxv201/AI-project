package com.nxv.fundmate.feature.ledger

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.nxv.fundmate.core.designsystem.FundMateTheme
import com.nxv.fundmate.core.model.Category
import com.nxv.fundmate.core.model.MonthSummary
import com.nxv.fundmate.core.model.Transaction
import com.nxv.fundmate.core.model.TransactionType
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LedgerScreenTest {
    @get:Rule val composeRule = createComposeRule()

    private val today = LocalDate.of(2026, 12, 17)

    private fun setContent(items: List<Transaction>, onDelete: (Transaction) -> Unit = {}) {
        composeRule.setContent {
            FundMateTheme(dynamicColor = false) {
                LedgerScreen(
                    uiState = LedgerUiState.Success(YearMonth.from(today), MonthSummary.from(items), items),
                    onAddClick = {},
                    onDelete = onDelete
                )
            }
        }
    }

    @Test fun emptyMonth_showsEmptyMessage() {
        setContent(emptyList())
        composeRule.onNodeWithTag(LedgerTestTags.EMPTY).assertIsDisplayed()
        composeRule.onNodeWithText("Tháng 12/2026").assertIsDisplayed()
    }

    @Test fun ac1_expenseRowAndNegativeBalance() {
        val expense = Transaction("a", TransactionType.EXPENSE, 50_000, Category.FOOD, "Phở", today, 1)
        var deleted: Transaction? = null
        setContent(listOf(expense)) { deleted = it }

        composeRule.onNodeWithText("Ăn uống").assertIsDisplayed()
        // Balance, the expense total and the row amount all read −50.000đ.
        val minus50k = composeRule.onAllNodes(hasText("\u221250.000đ")).fetchSemanticsNodes()
        assertEquals(3, minus50k.size)

        composeRule.onNodeWithContentDescription("Xoá Ăn uống").performClick()
        assertEquals(expense, deleted)
    }
}
