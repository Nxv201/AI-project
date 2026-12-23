package com.nxv.fundmate.feature.ledger

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.nxv.fundmate.core.designsystem.FundMateTheme
import com.nxv.fundmate.core.payment.PaymentQr
import com.nxv.fundmate.core.payment.SampleCodes
import java.time.LocalDate
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w360dp-h1200dp")
class AddTransactionScreenTest {
    @get:Rule val composeRule = createComposeRule()

    private val today = LocalDate.of(2026, 12, 23)

    private fun show(code: String?) {
        val payee = code?.let { PaymentQr.parse(it) } as? PaymentQr.Payable
        composeRule.setContent {
            FundMateTheme(dynamicColor = false) {
                AddTransactionScreen(
                    uiState = AddTransactionUiState(date = today, maxDate = today, payee = payee),
                    onBack = {},
                    onTypeChange = {},
                    onAmountChange = {},
                    onCategoryChange = {},
                    onNoteChange = {},
                    onDateChange = {},
                    onSave = {}
                )
            }
        }
    }

    @Test fun payeeCard_takesThePlaceOfTheTypeSwitch() {
        show(SampleCodes.TRANSFER_NO_AMOUNT)

        composeRule.onNode(hasText("Sacombank") and hasText("0011 0123 4567 8")).assertIsDisplayed()
        composeRule.onNodeWithText("Khoản thu", substring = true).assertDoesNotExist()
    }

    @Test fun payeeCard_showsAShopByItsName() {
        show(SampleCodes.shop("COM TAM CO BA"))

        composeRule.onNode(hasText("COM TAM CO BA") and hasText("Mã không có số tài khoản")).assertIsDisplayed()
    }

    @Test fun withoutACode_theTypeSwitchStays() {
        show(null)

        composeRule.onNodeWithText("Khoản thu", substring = true).assertIsDisplayed()
    }
}
