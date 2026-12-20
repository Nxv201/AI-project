package com.nxv.fundmate.feature.debts

import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.nxv.fundmate.core.designsystem.FundMateTheme
import com.nxv.fundmate.core.model.Debt
import com.nxv.fundmate.core.model.DebtDirection
import com.nxv.fundmate.core.model.DebtTotals
import java.time.LocalDate
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DebtsScreenTest {
    @get:Rule val composeRule = createComposeRule()

    @Test fun totalsShowLendingAndBorrowingSideBySide() {
        composeRule.setContent {
            FundMateTheme(dynamicColor = false) {
                DebtsScreen(
                    uiState = DebtsUiState(isLoading = false, totals = DebtTotals(owedToMe = 300_000, iOwe = 100_000)),
                    onAddClick = {},
                    onSelect = {}
                )
            }
        }
        composeRule.onNodeWithText("Tôi cho vay").assertIsDisplayed()
        composeRule.onNodeWithText("Tôi đang nợ").assertIsDisplayed()
        composeRule.onNodeWithTag(DebtsTestTags.OWED_TO_ME).assertIsDisplayed()
        composeRule.onNodeWithTag(DebtsTestTags.I_OWE).assertIsDisplayed()
        composeRule.onNodeWithTag(DebtsTestTags.EMPTY).assertIsDisplayed()
    }

    @Test fun bigTotalsAreWrittenShortWithTheExactAmountBelow() {
        composeRule.setContent {
            FundMateTheme(dynamicColor = false) {
                DebtsScreen(
                    uiState = DebtsUiState(
                        isLoading = false,
                        totals = DebtTotals(owedToMe = 30_000_000, iOwe = 6_455_555)
                    ),
                    onAddClick = {},
                    onSelect = {}
                )
            }
        }
        composeRule.onNodeWithText("30 tr").assertIsDisplayed()
        composeRule.onNodeWithText("30.000.000đ").assertIsDisplayed()
        // From one million the short form is used too, so "−6.455.555đ" does not wrap in the half-width card.
        composeRule.onNodeWithText("\u22126,46 tr").assertIsDisplayed()
        composeRule.onNodeWithText("6.455.555đ").assertIsDisplayed()
    }

    @Test fun smallTotalsShowTheFullAmount() {
        composeRule.setContent {
            FundMateTheme(dynamicColor = false) {
                DebtsScreen(
                    uiState = DebtsUiState(isLoading = false, totals = DebtTotals(owedToMe = 0, iOwe = 999_999)),
                    onAddClick = {},
                    onSelect = {}
                )
            }
        }
        composeRule.onNodeWithText("\u2212999.999đ").assertIsDisplayed()
    }

    @Test fun openDebtsAreSplitIntoLentAndBorrowedSections() {
        val lent = debt("1", "Hà", DebtDirection.LENT, 300_000)
        val borrowed = debt("2", "Minh", DebtDirection.BORROWED, 200_000)
        composeRule.setContent {
            FundMateTheme(dynamicColor = false) {
                DebtsScreen(
                    uiState = DebtsUiState(isLoading = false, open = listOf(borrowed, lent)),
                    onAddClick = {},
                    onSelect = {}
                )
            }
        }
        val lentHeader = composeRule.onNodeWithText("Cho vay").assertIsDisplayed().boundsTop()
        val lentRow = composeRule.onNodeWithText("Hà nợ tôi").assertIsDisplayed().boundsTop()
        val borrowedHeader = composeRule.onNodeWithText("Đang nợ").assertIsDisplayed().boundsTop()
        val borrowedRow = composeRule.onNodeWithText("Tôi nợ Minh").assertIsDisplayed().boundsTop()
        assertTrue(lentHeader < lentRow)
        assertTrue(lentRow < borrowedHeader)
        assertTrue(borrowedHeader < borrowedRow)
    }

    @Test fun onlyBorrowedDebts_showNoLentSection() {
        composeRule.setContent {
            FundMateTheme(dynamicColor = false) {
                DebtsScreen(
                    uiState = DebtsUiState(
                        isLoading = false,
                        open = listOf(debt("2", "Minh", DebtDirection.BORROWED, 200_000))
                    ),
                    onAddClick = {},
                    onSelect = {}
                )
            }
        }
        composeRule.onNodeWithText("Đang nợ").assertIsDisplayed()
        composeRule.onNodeWithText("Cho vay").assertDoesNotExist()
    }

    private fun SemanticsNodeInteraction.boundsTop() = fetchSemanticsNode().boundsInRoot.top

    private fun debt(id: String, person: String, direction: DebtDirection, amount: Long) =
        Debt(id, person, direction, amount, LocalDate.of(2026, 12, 20), "", createdAt = 0)
}
