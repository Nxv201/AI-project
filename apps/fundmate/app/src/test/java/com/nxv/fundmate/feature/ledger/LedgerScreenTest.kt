package com.nxv.fundmate.feature.ledger

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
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

        // The category appears once in "Chi theo danh mục" and once on the row.
        assertEquals(2, composeRule.onAllNodes(hasText("Ăn uống")).fetchSemanticsNodes().size)
        composeRule.onNodeWithTag(LedgerTestTags.CATEGORY_TOTAL).assertIsDisplayed()
        // Balance, the expense total, the category total and the row amount all read −50.000đ.
        val minus50k = composeRule.onAllNodes(hasText("\u221250.000đ")).fetchSemanticsNodes()
        assertEquals(4, minus50k.size)

        // Scroll to the end so the row is above the "+" button on this small test screen.
        composeRule.onNodeWithTag(LedgerTestTags.LIST).performScrollToIndex(LAST_ITEM_INDEX)
        composeRule.onNodeWithContentDescription("Xoá Ăn uống").performClick()
        assertEquals(expense, deleted)
    }

    @Test fun ac2_1_tappingRowOpensEdit() {
        val expense = Transaction("a", TransactionType.EXPENSE, 50_000, Category.FOOD, "Phở", today, 1)
        var edited: Transaction? = null
        composeRule.setContent {
            FundMateTheme(dynamicColor = false) {
                LedgerScreen(
                    uiState = LedgerUiState.Success(
                        YearMonth.from(today),
                        MonthSummary.from(listOf(expense)),
                        listOf(expense)
                    ),
                    onAddClick = {},
                    onDelete = {},
                    onEdit = { edited = it }
                )
            }
        }

        composeRule.onNodeWithText("17/12 · Phở").performClick()
        assertEquals(expense, edited)
    }

    private companion object {
        /** Summary, "by category" title, one category total, divider, the entry. */
        const val LAST_ITEM_INDEX = 4
    }
}
