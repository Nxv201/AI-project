package com.nxv.fundmate.core.designsystem

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HeroBalanceCardTest {
    @get:Rule val composeRule = createComposeRule()

    private fun setContent(hidden: Boolean, onToggle: () -> Unit = {}) {
        composeRule.setContent {
            FundMateTheme(dynamicColor = false) {
                HeroBalanceCard(
                    label = "Tổng các ví",
                    balance = 1_250_000,
                    income = 3_000_000,
                    expense = 1_750_000,
                    balanceHidden = hidden,
                    onToggleHidden = onToggle
                )
            }
        }
    }

    @Test fun visible_showsBalanceAndFlows() {
        setContent(hidden = false)
        composeRule.onNodeWithText("1.250.000đ").assertIsDisplayed()
        // The month's income carries a "+" in its pill, as in the mockup ("+15.000.000").
        composeRule.onNodeWithText("+3.000.000đ").assertIsDisplayed()
        composeRule.onNodeWithText("\u22121.750.000đ").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Ẩn số dư").assertIsDisplayed()
    }

    @Test fun hidden_showsDotsInsteadOfAmounts() {
        setContent(hidden = true)
        composeRule.onNodeWithText("1.250.000đ").assertDoesNotExist()
        composeRule.onNodeWithText("3.000.000đ").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Hiện số dư").assertIsDisplayed()
    }

    @Test fun eyeButton_callsOnToggleHidden() {
        var toggled = 0
        setContent(hidden = false) { toggled++ }
        composeRule.onNodeWithContentDescription("Ẩn số dư").performClick()
        assertEquals(1, toggled)
    }
}
