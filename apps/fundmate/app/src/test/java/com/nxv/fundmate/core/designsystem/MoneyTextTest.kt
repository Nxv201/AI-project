package com.nxv.fundmate.core.designsystem

import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MoneyTextTest {
    @get:Rule val composeRule = createComposeRule()

    private fun show(amount: Long, showSign: Boolean = false, showArrow: Boolean = false) {
        composeRule.setContent {
            FundMateTheme(dynamicColor = false) {
                MoneyText(amount, Modifier.testTag(TAG), showSign = showSign, showArrow = showArrow)
            }
        }
    }

    @Test fun default_keepsPlainFormatterText() {
        show(-50_000)
        composeRule.onNodeWithTag(TAG).assertTextEquals("\u221250.000đ")
        composeRule.onAllNodesWithContentDescription("Thu").assertCountEquals(0)
        composeRule.onAllNodesWithContentDescription("Chi").assertCountEquals(0)
    }

    @Test fun showSign_prefixesPlus() {
        show(50_000, showSign = true)
        composeRule.onNodeWithTag(TAG).assertTextEquals("+50.000đ")
    }

    @Test fun showArrow_incomeIsDescribedAsThu() {
        show(50_000, showArrow = true)
        composeRule.onNodeWithContentDescription("Thu").assertExists()
    }

    @Test fun showArrow_expenseIsDescribedAsChi() {
        show(-50_000, showArrow = true)
        composeRule.onNodeWithContentDescription("Chi").assertExists()
    }

    private companion object {
        const val TAG = "money"
    }
}
