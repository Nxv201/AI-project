package com.nxv.fundmate.feature.debts

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.nxv.fundmate.core.designsystem.FundMateTheme
import com.nxv.fundmate.core.model.DebtTotals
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
                        totals = DebtTotals(owedToMe = 30_000_000, iOwe = 2_500_000)
                    ),
                    onAddClick = {},
                    onSelect = {}
                )
            }
        }
        composeRule.onNodeWithText("30 tr").assertIsDisplayed()
        composeRule.onNodeWithText("30.000.000đ").assertIsDisplayed()
        // Under ten million the full amount fits.
        composeRule.onNodeWithText("\u22122.500.000đ").assertIsDisplayed()
    }
}
