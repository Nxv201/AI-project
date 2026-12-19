package com.nxv.fundmate.feature.wallets

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.nxv.fundmate.core.designsystem.FundMateTheme
import com.nxv.fundmate.core.model.CreditCardTerms
import com.nxv.fundmate.core.model.Wallet
import com.nxv.fundmate.core.model.WalletBalance
import com.nxv.fundmate.core.model.WalletType
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w360dp-h1200dp")
class WalletListTest {
    @get:Rule val composeRule = createComposeRule()

    @Test fun cardsShowBalancesCreditTermsAndOpenOnClick() {
        val cash = Wallet("cash", "Tiền mặt", WalletType.CASH, 0)
        val card = Wallet(
            "card",
            "Visa",
            WalletType.CREDIT_CARD,
            0,
            creditCard = CreditCardTerms(creditLimit = 10_000_000, statementDay = 5, dueDay = 25)
        )
        val state = WalletsUiState(
            isLoading = false,
            active = listOf(WalletBalance(cash, 500_000), WalletBalance(card, -2_000_000)),
            total = -1_500_000,
            today = LocalDate.of(2026, 12, 19)
        )
        var opened: String? = null
        composeRule.setContent {
            FundMateTheme(dynamicColor = false) { WalletList(state, onSelect = { opened = it.id }) }
        }
        composeRule.onNodeWithText("Tổng các ví").assertIsDisplayed()
        composeRule.onNodeWithText("Tiền mặt").assertIsDisplayed()
        composeRule.onNodeWithText("Dư nợ: 2.000.000đ").assertIsDisplayed()
        composeRule.onNodeWithTag(WalletsTestTags.wallet("card")).performClick()
        assertEquals("card", opened)
    }
}
